package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjemaType
import io.ktor.client.request.post
import io.ktor.client.request.get
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import no.nav.pensjon.brev.pdfbygger.skjema.PdfResult
import no.nav.pensjon.brev.pdfbygger.setUp
import no.nav.pensjon.brev.pdfbygger.typst.TypstCompileService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.jsoup.Jsoup
import java.security.MessageDigest
import java.util.Base64

class SkjemaRoutesTest {
    private val fakeWeasyPrint = object : WeasyPrintService("finnes-ikke") {
        var html: String? = null
        var result: PdfResult = PdfResult.Ok("%PDF".toByteArray())
        override suspend fun createPdf(html: String): PdfResult {
            this.html = html
            return result
        }
    }

    private fun test(block: suspend io.ktor.server.testing.ApplicationTestBuilder.() -> Unit) = testApplication {
        environment { config = MapApplicationConfig() }
        application { setUp(TypstCompileService(), fakeWeasyPrint, SkjemaRegistry(listOf(TestSkjemaType))) }
        block()
    }

    @Test
    fun `lister skjema`() = test {
        assertEquals(
            """[{"id":"TEST","tittel":{"BOKMAL":"Testskjema","NYNORSK":"Testskjema nynorsk"},"spraak":["BOKMAL","NYNORSK"]}]""",
            client.get("/skjema").bodyAsText(),
        )
    }

    @Test
    fun `html rendres paa valgt spraak`() = test {
        suspend fun html(spraak: String?) = client.post("/skjema/TEST/html?mode=display" + (spraak?.let { "&spraak=$it" } ?: "")) {
            contentType(ContentType.Application.Json)
            setBody("""{"navn":"Ola"}""")
        }
        val nynorsk = Jsoup.parse(html("NYNORSK").bodyAsText())
        assertEquals("nn", nynorsk.selectFirst("html")!!.attr("lang"))
        assertTrue(nynorsk.text().contains("Namn:"))
        val standard = Jsoup.parse(html(null).bodyAsText())
        assertEquals("nb", standard.selectFirst("html")!!.attr("lang"))
        assertTrue(standard.text().contains("Navn:"))
        assertEquals(HttpStatusCode.NotFound, html("ENGELSK").status)
        assertEquals(HttpStatusCode.BadRequest, html("TULL").status)
    }


    @Test
    fun `html i fill- og display-modus`() = test {
        listOf("fill" to "<input", "display" to "skjema-value").forEach { (mode, forventet) ->
            val response = client.post("/skjema/TEST/html?mode=$mode") {
                contentType(ContentType.Application.Json)
                setBody("""{"navn":"Ola"}""")
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(response.bodyAsText().contains(forventet))
        }
    }

    @Test
    fun `html har content security policy som kun tillater eget fill-script`() = test {
        listOf("fill", "display").forEach { mode ->
            val response = client.post("/skjema/TEST/html?mode=$mode") {
                contentType(ContentType.Application.Json)
                setBody("""{"navn":"Ola"}""")
            }
            val document = Jsoup.parse(response.bodyAsText())
            val csp = response.headers["Content-Security-Policy"]!!
            assertTrue(csp.startsWith("default-src 'none'"))
            assertTrue(csp.endsWith("frame-ancestors 'none'"))
            val meta = document.head().selectFirst("meta[http-equiv=Content-Security-Policy]")!!
            assertEquals(csp.removeSuffix("; frame-ancestors 'none'"), meta.attr("content"))
            assertTrue(meta.elementSiblingIndex() < document.head().select("style, script").first()!!.elementSiblingIndex())

            val scripts = document.select("script").map { it.data() }
            val tillatt = Regex("script-src ([^;]+)").find(csp)!!.groupValues[1]
            if (mode == "fill") {
                val hash = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(scripts.single().toByteArray()))
                assertEquals("'sha256-$hash'", tillatt)
            } else {
                assertEquals(emptyList<String>(), scripts)
                assertEquals("'none'", tillatt)
            }
        }
    }

    @Test
    fun `pdf validerer modellen`() = test {
        val response = client.post("/skjema/TEST/pdf") {
            contentType(ContentType.Application.Json)
            setBody("""{"navn":"altforlangtnavn"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals("""{"errors":[{"path":"navn","message":"Maks 10 tegn"}]}""", response.bodyAsText())
    }

    @Test
    fun `validate gir valideringsfeil uten aa rendre pdf`() = test {
        val response = client.post("/skjema/TEST/validate") {
            contentType(ContentType.Application.Json)
            setBody("""{"navn":"altforlangtnavn"}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("""{"errors":[{"path":"navn","message":"Maks 10 tegn"}]}""", response.bodyAsText())
        assertEquals(null, fakeWeasyPrint.html)
    }

    @Test
    fun `ukjente felt i modellen avvises`() = test {
        val response = client.post("/skjema/TEST/validate") {
            contentType(ContentType.Application.Json)
            setBody("""{"navnn":"Ola"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `ugyldig modell gjengir ikke innsendte verdier`() = test {
        listOf("""{"navn":"Ola","perioder":[{"fra":"12345678901"}]}""", """{"navn":"Ola", 12345678901}""").forEach { body ->
            val response = client.post("/skjema/TEST/pdf") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertFalse(response.bodyAsText().contains("12345678901"), response.bodyAsText())
        }
    }

    @Test
    fun `pdf rendres fra display-html`() = test {
        val response = client.post("/skjema/TEST/pdf") {
            contentType(ContentType.Application.Json)
            setBody("""{"navn":"Ola","perioder":[{"fra":"2020-01-01"}]}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("%PDF", String(response.bodyAsBytes()))
        assertTrue(fakeWeasyPrint.html!!.contains("skjema-display"))
    }

    @Test
    fun `tekst som ikke faar plass i pdf gir valideringsfeil med sti`() = test {
        fakeWeasyPrint.result = PdfResult.Overflow(listOf("navn"))
        val response = client.post("/skjema/TEST/pdf") {
            contentType(ContentType.Application.Json)
            setBody("""{"navn":"Ola"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals("""{"errors":[{"path":"navn","message":"Teksten får ikke plass i feltet"}]}""", response.bodyAsText())
    }

    @Test
    fun `ugyldig type og ukjent skjema`() = test {
        assertEquals(HttpStatusCode.BadRequest, client.post("/skjema/TEST/pdf") {
            contentType(ContentType.Application.Json)
            setBody("""{"status":"UKJENT"}""")
        }.status)
        assertEquals(HttpStatusCode.NotFound, client.post("/skjema/FINNES_IKKE/pdf") {
            contentType(ContentType.Application.Json)
            setBody("{}")
        }.status)
    }

    @Test
    fun `store og dype forespoersler avvises`() = test {
        listOf(
            """{"navn":"${"a".repeat(MAX_SKJEMA_BODY_BYTES.toInt())}"}""",
            """{"navn":"${"a".repeat(20_000)}"}""",
            "[".repeat(40) + "]".repeat(40),
            """{"perioder":[{"fra":"2020-01-01","beloep":${"1".repeat(100)}}]}""",
        ).forEach { body ->
            val response = client.post("/skjema/TEST/validate") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            assertTrue(response.status == HttpStatusCode.BadRequest || response.status == HttpStatusCode.PayloadTooLarge, "${response.status}")
        }
        assertEquals(null, fakeWeasyPrint.html)
    }

    @Test
    fun `tall med ekstrem eksponent rendres ikke ut`() = test {
        fun model(beloep: String) = """{"navn":"Ola","perioder":[{"fra":"2020-01-01","beloep":$beloep}]}"""
        listOf("1e999999999", "\"1e999999999\"").forEach { beloep ->
            val html = client.post("/skjema/TEST/html?mode=display") {
                contentType(ContentType.Application.Json)
                setBody(model(beloep))
            }
            assertTrue(html.status == HttpStatusCode.BadRequest || html.bodyAsText().length < 100_000, "${html.status}")
        }
        val validate = client.post("/skjema/TEST/validate") {
            contentType(ContentType.Application.Json)
            setBody(model("1e30"))
        }
        assertEquals("""{"errors":[{"path":"perioder[0].beloep","message":"Ugyldig tall"}]}""", validate.bodyAsText())
    }
}
