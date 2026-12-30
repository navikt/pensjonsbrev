package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.module.kotlin.readValue
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import no.nav.brev.brevbaker.PDFRequest
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.Skjemaverdi
import no.nav.brev.skjema.Leveattest
import no.nav.brev.skjema.Skjema
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.setUp
import no.nav.pensjon.brev.pdfbygger.testPdf
import no.nav.pensjon.brev.pdfbygger.typst.TypstCompileService
import no.nav.pensjon.brev.pdfbygger.typst.TypstFileWriter
import no.nav.pensjon.brevbaker.api.model.LanguageCode
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.apache.pdfbox.Loader
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import no.nav.pensjon.brev.pdfbygger.letterMarkup as letterMarkupV1

class SkjemaApiTest {
    private val mapper = internalObjectMapper()
    private val hemmelig = "hemmelig-verdi"
    private val gyldigUtkast = LeveattestVerdier.gyldige

    private class Weasyprint(var resultat: PdfResult = PdfResult.Ok(testPdf(2))) : WeasyPrintService("finnes-ikke") {
        var kall = 0
        var reservefontkall = 0
        override suspend fun createPdf(html: String): PdfResult = resultat.also { kall++ }
        override suspend fun createFallbackFonts(html: String): String = "@font-face { /* noto */ }".also { reservefontkall++ }
    }

    private class Typst : TypstCompileService() {
        var innhold: String? = null
        override suspend fun createLetter(writeLetter: (TypstFileWriter) -> Unit): PDFCompilationResponse {
            val output = ByteArrayOutputStream()
            OutputStreamWriter(output, Charsets.UTF_8).use { writeLetter(TypstFileWriter(it)) }
            innhold = output.toString(Charsets.UTF_8)
            return PDFCompilationResponse.Success(PDFCompilationOutput(testPdf(1)))
        }
    }

    private val weasyprint = Weasyprint()
    private val typst = Typst()

    private fun test(block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        environment { config = MapApplicationConfig() }
        application { setUp(typst, weasyprint) }
        block()
    }

    private suspend fun ApplicationTestBuilder.send(path: String, body: Any): HttpResponse =
        client.post(path) {
            contentType(ContentType.Application.Json)
            setBody(body as? String ?: mapper.writeValueAsString(body))
        }

    private suspend fun assertUgyldig(response: HttpResponse, vararg feil: SkjemaFeil) {
        val body = response.bodyAsText()
        assertEquals(HttpStatusCode.UnprocessableEntity, response.status, body)
        assertEquals(SkjemaFeilrespons(feil.toList()), mapper.readValue<SkjemaFeilrespons>(body))
    }

    private fun feil(felt: String?, melding: String, skjema: String = "LEVEATTEST") = SkjemaFeil(skjema, felt, melding)

    private fun bestillingV1(vararg skjemaer: Skjema) = PDFRequest(
        letterMarkup = letterMarkupV1 {
            title { text("En fin tittel") }
            outline { paragraph { text("Hei") } }
        },
        attachments = emptyList(),
        language = LanguageCode.ENGLISH,
        brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
        skjemaer = skjemaer.toList(),
    )

    private fun bestillingMed(endre: ObjectNode.() -> Unit): String =
        mapper.valueToTree<ObjectNode>(bestillingV2(leveattest)).apply {
            ((this["skjemaer"] as ArrayNode)[0] as ObjectNode).endre()
        }.toString()

    @Test
    fun `editor viser utkast med ugyldige verdier`() = test {
        val response = send("/skjema/LEVEATTEST/editor?spraak=ENGLISH", Leveattest(navn = null, foedselsnummer = Skjemaverdi.Foedselsnummer(hemmelig), adresse = null, enhet = null))
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Text.Html, response.contentType()?.withoutParameters())
        val html = response.bodyAsText()
        assertTrue(html.contains(hemmelig))
        assertTrue(html.contains("<title>Life certificate</title>"))
        assertEquals(0, weasyprint.kall)
    }

    @Test
    fun `visning henter reservefonter bare for tegn som kan mangle i Source Sans 3`() = test {
        val vanlig = send("/skjema/LEVEATTEST/visning", """{"navn": "Åse Žižek – «test»"}""").bodyAsText()
        assertEquals(0, weasyprint.reservefontkall)
        assertFalse("noto" in vanlig)

        val hebraisk = send("/skjema/LEVEATTEST/visning", """{"navn": "עברית"}""").bodyAsText()
        assertEquals(1, weasyprint.reservefontkall)
        assertTrue("noto" in hebraisk)

        send("/skjema/LEVEATTEST/editor", """{"navn": "עברית"}""")
        assertEquals(1, weasyprint.reservefontkall)
    }

    @Test
    fun `visning av tomt utkast`() = test {
        val html = send("/skjema/LEVEATTEST/visning", "{}").bodyAsText()
        assertFalse(html.contains("<input"))
        assertTrue(html.contains("""data-path="navn""""))
    }

    @Test
    fun `valider og pdf svarer med feltfeil uten verdier`() = test {
        listOf("valider", "pdf").forEach { operasjon ->
            assertUgyldig(
                send("/skjema/LEVEATTEST/$operasjon", gyldigUtkast + mapOf("navn" to null, "enhet" to hemmelig)),
                feil("navn", "Må fylles ut"),
                feil("enhet", Felttyper.enhetsnummer.melding!!),
            )
        }
        assertEquals(0, weasyprint.kall)
    }

    @Test
    fun `valider melder tekst uten plass`() = test {
        weasyprint.resultat = PdfResult.Overflow(listOf("navn"))
        assertUgyldig(send("/skjema/LEVEATTEST/valider", gyldigUtkast), feil("navn", "Teksten får ikke plass i feltet"))
    }

    @Test
    fun `gyldig skjema`() = test {
        assertEquals("""{"feil":[]}""", send("/skjema/LEVEATTEST/valider", gyldigUtkast).bodyAsText().filterNot { it.isWhitespace() })
        val pdf = send("/skjema/LEVEATTEST/pdf", gyldigUtkast)
        assertEquals(HttpStatusCode.OK, pdf.status)
        assertEquals(ContentType.Application.Pdf, pdf.contentType()?.withoutParameters())
    }

    @Test
    fun `ukjent type, spraak og body`() = test {
        assertEquals(HttpStatusCode.NotFound, send("/skjema/FINNES_IKKE/editor", "{}").status)
        assertEquals(HttpStatusCode.BadRequest, send("/skjema/LEVEATTEST/editor?spraak=TYSK", "{}").status)
        val ugyldigBody = send("/skjema/LEVEATTEST/editor", "\"$hemmelig\"")
        assertEquals(HttpStatusCode.BadRequest, ugyldigBody.status)
        assertFalse(ugyldigBody.bodyAsText().contains(hemmelig))
        val forStor = send("/skjema/LEVEATTEST/editor", mapOf("navn" to "a".repeat(1024 * 1024)))
        assertEquals(HttpStatusCode.PayloadTooLarge, forStor.status)
    }

    @Test
    fun `skjema legges ved brevet i begge versjoner av bestillingen`() = test {
        mapOf("/produserBrev" to bestillingV1(leveattest), "/v2/produserBrev" to bestillingV2(leveattest)).forEach { (path, bestilling) ->
            typst.innhold = null
            val response = send(path, bestilling)
            assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
            val pdf = mapper.readValue<PDFCompilationOutput>(response.bodyAsText()).bytes
            assertEquals(4, Loader.loadPDF(pdf).use { it.numberOfPages }, path)
            assertTrue(typst.innhold!!.contains("Life certificate"), path)
        }
    }

    @Test
    fun `brev uten skjema er uendret`() = test {
        val response = send("/v2/produserBrev", bestillingV2())
        val pdf = mapper.readValue<PDFCompilationOutput>(response.bodyAsText()).bytes
        assertEquals(1, Loader.loadPDF(pdf).use { it.numberOfPages })
        assertEquals(0, weasyprint.kall)
    }

    @Test
    fun `ugyldig skjema stopper hele brevet`() = test {
        val response = send("/v2/produserBrev", bestillingMed {
            put("foedselsnummer", hemmelig)
            putNull("navn")
            putObject("adresse").put("gate", hemmelig)
        })
        assertUgyldig(
            response,
            feil("navn", "Må fylles ut"),
            feil("foedselsnummer", Felttyper.foedselsnummer.melding!!),
            feil("adresse", "Må fylles ut"),
        )
        assertEquals(null, typst.innhold)
    }

    @Test
    fun `tekst uten plass stopper hele brevet`() = test {
        weasyprint.resultat = PdfResult.Overflow(listOf("adresse"))
        assertUgyldig(send("/v2/produserBrev", bestillingV2(leveattest)), feil("adresse", "Teksten får ikke plass i feltet"))
        assertEquals(null, typst.innhold)
    }

    @Test
    fun `ukjente felter ignoreres, ukjent skjema avvises`() = test {
        assertEquals(HttpStatusCode.OK, send("/v2/produserBrev", bestillingMed { put("nyttFelt", hemmelig) }).status)
        assertUgyldig(send("/v2/produserBrev", bestillingMed { put("type", hemmelig) }), feil(null, "Ukjent skjema", skjema = "ukjent"))
        assertUgyldig(
            send("/v2/produserBrev", mapper.writeValueAsString(bestillingV2()).replace(Regex(""""skjemaer"\s*:\s*\[\s*]"""), """"skjemaer":[null]""")),
            feil(null, "Ukjent skjema", skjema = "ukjent"),
        )
    }

    @Test
    fun `for mange skjemaer avvises`() = test {
        assertUgyldig(
            send("/v2/produserBrev", bestillingV2(*Array(11) { leveattest })),
            feil(null, "Et brev kan ha høyst 10 skjemaer", skjema = "alle"),
        )
        assertEquals(0, weasyprint.kall)
    }

    private object LeveattestVerdier {
        val gyldige: Map<String, String?> = malFor(leveattest).modell.verdier(leveattest)
    }
}
