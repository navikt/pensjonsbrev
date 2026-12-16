package no.nav.pensjon.brev.pdfbygger

import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjemaType
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.*
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.document.DocumentPDFRequest
import no.nav.brev.brevbaker.document.dsl.document
import no.nav.brev.brevbaker.document.dsl.documentPDFRequest
import no.nav.brev.brevbaker.document.dsl.documentSaksnummer
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.markup.dsl.letterMarkup
import no.nav.brev.brevbaker.pdfbygger.api.letterPDFRequest
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.dsl.saksinformasjon
import no.nav.brev.brevbaker.markup.dsl.signatur
import no.nav.brev.brevbaker.markup.dsl.title1
import no.nav.brev.brevbaker.PDFRequest
import no.nav.pensjon.brev.pdfbygger.typst.TypstCompileService
import no.nav.pensjon.brev.pdfbygger.typst.TypstFileWriter
import no.nav.pensjon.brevbaker.api.model.LanguageCode
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import no.nav.brev.brevbaker.pdfbygger.api.Foersteside
import no.nav.pensjon.brev.pdfbygger.foersteside.FoerstesideException
import no.nav.brev.brevbaker.pdfbygger.api.Skjemabestilling
import no.nav.pensjon.brev.pdfbygger.foersteside.FoerstesideSource
import no.nav.pensjon.brev.pdfbygger.skjema.PdfResult
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.WeasyPrintService
import org.apache.pdfbox.Loader
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter

class PdfByggerAppTest {

    private val mapper = internalObjectMapper()

    @Test
    fun appRuns() {
        testApplication {
            environment {
                config = ApplicationConfig(null)
            }

            val response = client.get("/isAlive")
            assertEquals(HttpStatusCode.OK, response.status)
        }
    }

    @Test
    fun `ugyldig json gir 400 paa alle produser-endepunktene`() {
        testApplication {
            environment {
                config = MapApplicationConfig()
            }
            application {
                setUp(TypstCompileService())
            }

            listOf("/produserBrev", "/v2/produserBrev", "/produserDokument").forEach { path ->
                val response = client.post(path) {
                    contentType(ContentType.Application.Json)
                    setBody("""{"letterMarkup": "ikke et objekt"}""")
                }
                assertEquals(HttpStatusCode.BadRequest, response.status, "$path skal svare 400 paa ugyldig json")
            }
        }
    }

    /**
     * Happy-path-test for `/produserBrev` som verifiserer at routing, JSON-deserialisering av [PDFRequest]
     * og kall til [no.nav.pensjon.brev.pdfbygger.typst.documentrender.TypstLetterRenderer] er korrekt
     * koblet sammen, uten å kreve at faktisk `typst`-binær er tilgjengelig (slik integrasjonstestene
     * mot pdf-bygger-containeren krever).
     */
    @Test
    fun `produserBrev happy path returnerer PDFCompilationOutput`() {
        val expectedPdfBytes = byteArrayOf(0x25, 0x50, 0x44, 0x46) // "%PDF"
        val rendererCalled = ArrayList<Int>()

        val fakeCompileService = object : TypstCompileService() {
            override suspend fun createLetter(writeLetter: (TypstFileWriter) -> Unit): PDFCompilationResponse {
                // Driver renderer-kallbacken slik at TypstDocumentRenderer faktisk produserer Typst-innhold,
                // men hopper over det eksterne `typst`-prosesskallet.
                val captured = ByteArrayOutputStream()
                OutputStreamWriter(captured, Charsets.UTF_8).use { writer ->
                    writeLetter(TypstFileWriter(writer))
                }
                rendererCalled.add(captured.size())
                return PDFCompilationResponse.Success(PDFCompilationOutput(expectedPdfBytes))
            }
        }

        val request = PDFRequest(
            letterMarkup = letterMarkup {
                title { text("En fin tittel") }
                outline {
                    paragraph { text("Hei, dette er et brev.") }
                }
            },
            attachments = emptyList(),
            language = LanguageCode.BOKMAL,
            brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
        )

        testApplication {
            environment {
                // Tom config slik at module-en fra application.conf ikke auto-lastes parallelt med vår testoppsett.
                config = MapApplicationConfig()
            }
            application {
                setUp(fakeCompileService)
            }

            val response = client.post("/produserBrev") {
                contentType(ContentType.Application.Json)
                setBody(mapper.writeValueAsBytes(request))
            }

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(1, rendererCalled.size, "TypstDocumentRenderer skal være kalt nøyaktig én gang")
            assertTrue(rendererCalled.single() > 0, "TypstDocumentRenderer skal ha skrevet Typst-innhold")

            val output = mapper.readValue(response.bodyAsText(), PDFCompilationOutput::class.java)
            assertTrue(expectedPdfBytes.contentEquals(output.bytes), "PDF-bytes skal returneres uendret til klienten")
        }
    }

    /**
     * Happy-path-test for `/v2/produserBrev` som verifiserer at routing, Jackson-deserialisering av
     * [LetterPDFRequest] og kall til [no.nav.pensjon.brev.pdfbygger.typst.documentrender.TypstLetterRendererV2]
     * er korrekt koblet sammen, uten å kreve at faktisk `typst`-binær er tilgjengelig.
     */
    @Test
    fun `v2 produserBrev happy path returnerer PDFCompilationOutput`() {
        val expectedPdfBytes = byteArrayOf(0x25, 0x50, 0x44, 0x46) // "%PDF"
        val rendererCalled = ArrayList<Int>()

        val fakeCompileService = object : TypstCompileService() {
            override suspend fun createLetter(writeLetter: (TypstFileWriter) -> Unit): PDFCompilationResponse {
                val captured = ByteArrayOutputStream()
                OutputStreamWriter(captured, Charsets.UTF_8).use { writer ->
                    writeLetter(TypstFileWriter(writer))
                }
                rendererCalled.add(captured.size())
                return PDFCompilationResponse.Success(PDFCompilationOutput(expectedPdfBytes))
            }
        }

        val request = letterPDFRequest(
            spraak = Markup.Spraak.BOKMAL,
            brevtype = Markup.Brevtype.VEDTAKSBREV,
            letterMarkup = letterMarkup(
                saksinformasjon = saksinformasjon(
                    gjelderNavn = PdfByggerTestData.gjelderNavn,
                    gjelderPersonidentifikator = PdfByggerTestData.gjelderPersonidentifikator,
                    saksnummer = PdfByggerTestData.saksnummer,
                    dokumentDato = PdfByggerTestData.dokumentDato,
                ),
                signatur = signatur(navAvsenderEnhet = PdfByggerTestData.navAvsenderEnhet),
            ) {
                title1("En fin tittel")
                outline {
                    paragraph("Hei, dette er et brev.")
                }
            },
        )

        testApplication {
            environment {
                config = MapApplicationConfig()
            }
            application {
                setUp(fakeCompileService)
            }

            val response = client.post("/v2/produserBrev") {
                contentType(ContentType.Application.Json)
                setBody(mapper.writeValueAsString(request))
            }

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(1, rendererCalled.size, "TypstDocumentRendererV2 skal være kalt nøyaktig én gang")
            assertTrue(rendererCalled.single() > 0, "TypstDocumentRendererV2 skal ha skrevet Typst-innhold")

            val output = mapper.readValue(response.bodyAsText(), PDFCompilationOutput::class.java)
            assertTrue(expectedPdfBytes.contentEquals(output.bytes), "PDF-bytes skal returneres uendret til klienten")
        }
    }

    /**
     * Happy-path-test for `/produserDokument` som verifiserer routing, Jackson-deserialisering av
     * [DocumentPDFRequest] og kall til [no.nav.pensjon.brev.pdfbygger.typst.documentrender.TypstDocumentRenderer].
     */
    @Test
    fun `produserDokument happy path returnerer PDFCompilationOutput`() {
        val expectedPdfBytes = byteArrayOf(0x25, 0x50, 0x44, 0x46) // "%PDF"
        val rendererCalled = ArrayList<Int>()

        val fakeCompileService = object : TypstCompileService() {
            override suspend fun createLetter(writeLetter: (TypstFileWriter) -> Unit): PDFCompilationResponse {
                val captured = ByteArrayOutputStream()
                OutputStreamWriter(captured, Charsets.UTF_8).use { writer ->
                    writeLetter(TypstFileWriter(writer))
                }
                rendererCalled.add(captured.size())
                return PDFCompilationResponse.Success(PDFCompilationOutput(expectedPdfBytes))
            }
        }

        val request = documentPDFRequest(
            document(
                tittel = "Et dokument",
                gjelderNavn = PdfByggerTestData.gjelderNavn,
                gjelderPersonidentifikator = PdfByggerTestData.gjelderPersonidentifikator,
                saksnummer = documentSaksnummer(PdfByggerTestData.saksnummer, visFooter = true),
                dokumentDato = PdfByggerTestData.dokumentDato,
            ) {
                paragraph("Hei, dette er et dokument.")
            },
            Markup.Spraak.BOKMAL,
        )

        testApplication {
            environment {
                config = MapApplicationConfig()
            }
            application {
                setUp(fakeCompileService)
            }

            val response = client.post("/produserDokument") {
                contentType(ContentType.Application.Json)
                setBody(mapper.writeValueAsString(request))
            }

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(1, rendererCalled.size, "TypstDokumentRenderer skal være kalt nøyaktig én gang")
            assertTrue(rendererCalled.single() > 0, "TypstDokumentRenderer skal ha skrevet Typst-innhold")

            val output = mapper.readValue(response.bodyAsText(), PDFCompilationOutput::class.java)
            assertTrue(expectedPdfBytes.contentEquals(output.bytes), "PDF-bytes skal returneres uendret til klienten")
        }
    }

    private fun v2Request(skjema: Skjemabestilling) = letterPDFRequest(
        spraak = Markup.Spraak.BOKMAL,
        brevtype = Markup.Brevtype.INFORMASJONSBREV,
        letterMarkup = letterMarkup(
            saksinformasjon = saksinformasjon(
                gjelderNavn = PdfByggerTestData.gjelderNavn,
                gjelderPersonidentifikator = PdfByggerTestData.gjelderPersonidentifikator,
                saksnummer = PdfByggerTestData.saksnummer,
                dokumentDato = PdfByggerTestData.dokumentDato,
            ),
            signatur = signatur(navAvsenderEnhet = PdfByggerTestData.navAvsenderEnhet),
        ) {
            title1("En fin tittel")
            outline { paragraph("Hei, dette er et brev.") }
        },
        skjemaer = listOf(skjema),
        foersteside = Foersteside("PEN", "0000", "En fin tittel", "00000000000", "123"),
    )

    private fun skjemabestilling(navn: String) = Skjemabestilling("TEST", mapOf("navn" to navn))

    private class TypstSpion : TypstCompileService() {
        val innhold = mutableListOf<String>()
        override suspend fun createLetter(writeLetter: (TypstFileWriter) -> Unit): PDFCompilationResponse {
            val captured = ByteArrayOutputStream()
            OutputStreamWriter(captured, Charsets.UTF_8).use { writeLetter(TypstFileWriter(it)) }
            innhold += captured.toString(Charsets.UTF_8)
            return PDFCompilationResponse.Success(PDFCompilationOutput(testPdf(1)))
        }
    }

    private val fakeWeasyPrint = object : WeasyPrintService("finnes-ikke") {
        override suspend fun createPdf(html: String) = PdfResult.Ok(testPdf(2))
    }

    @Test
    fun `v2 produserBrev med ugyldig skjemabestilling gir 422 uten aa kompilere brevet`() {
        val typst = TypstSpion()
        testApplication {
            environment { config = MapApplicationConfig() }
            application { setUp(typst, fakeWeasyPrint, FoerstesideSource { testPdf(1) }, SkjemaRegistry(listOf(TestSkjemaType))) }

            val response = client.post("/v2/produserBrev") {
                contentType(ContentType.Application.Json)
                setBody(mapper.writeValueAsString(v2Request(skjemabestilling("altforlangtnavn"))))
            }

            assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
            assertTrue(response.bodyAsText().contains("Maks 10 tegn"), response.bodyAsText())
            assertTrue(typst.innhold.isEmpty())
        }
    }

    @Test
    fun `v2 produserBrev med skjemabestilling legger til foersteside og skjema og lister skjemaet som vedlegg`() {
        val typst = TypstSpion()
        testApplication {
            environment { config = MapApplicationConfig() }
            application { setUp(typst, fakeWeasyPrint, FoerstesideSource { testPdf(1) }, SkjemaRegistry(listOf(TestSkjemaType))) }

            val response = client.post("/v2/produserBrev") {
                contentType(ContentType.Application.Json)
                setBody(mapper.writeValueAsString(v2Request(skjemabestilling("Ola"))))
            }

            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(typst.innhold.single().contains("Testskjema"))
            val output = mapper.readValue(response.bodyAsText(), PDFCompilationOutput::class.java)
            assertEquals(6, Loader.loadPDF(output.bytes).use { it.numberOfPages })
        }
    }

    @Test
    fun `v2 produserBrev svarer 502 med kode naar foerstesiden feiler`() {
        testApplication {
            environment { config = MapApplicationConfig() }
            application {
                setUp(TypstSpion(), fakeWeasyPrint, FoerstesideSource { throw FoerstesideException("nede") }, SkjemaRegistry(listOf(TestSkjemaType)))
            }

            val response = client.post("/v2/produserBrev") {
                contentType(ContentType.Application.Json)
                setBody(mapper.writeValueAsString(v2Request(skjemabestilling("Ola"))))
            }

            assertEquals(HttpStatusCode.BadGateway, response.status)
            assertTrue(response.bodyAsText().contains("\"kode\":\"FOERSTESIDE\""), response.bodyAsText())
        }
    }
}
