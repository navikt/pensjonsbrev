package no.nav.pensjon.brev.pdfbygger.skjema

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
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.setUp
import no.nav.pensjon.brev.pdfbygger.typst.TypstCompileService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SkjemaRoutesTest {
    private val falskPdf = object : WeasyPrintService("finnes-ikke") {
        var html: String? = null
        override suspend fun lagPdf(html: String): PDFCompilationResponse {
            this.html = html
            return PDFCompilationResponse.Success(PDFCompilationOutput("%PDF".toByteArray()))
        }
    }

    private fun test(block: suspend io.ktor.server.testing.ApplicationTestBuilder.() -> Unit) = testApplication {
        environment { config = MapApplicationConfig() }
        application { setUp(TypstCompileService(), falskPdf, SkjemaRegistry(listOf(TestSkjemaDefinisjon))) }
        block()
    }

    @Test
    fun `lister skjema`() = test {
        assertEquals("""[{"id":"TEST","tittel":"Testskjema"}]""", client.get("/skjema").bodyAsText())
    }

    @Test
    fun `html i fill- og display-modus`() = test {
        listOf("fill" to "<input", "display" to "skjema-value").forEach { (mode, forventet) ->
            val svar = client.post("/skjema/TEST/html?mode=$mode") {
                contentType(ContentType.Application.Json)
                setBody("""{"navn":"Ola"}""")
            }
            assertEquals(HttpStatusCode.OK, svar.status)
            assertTrue(svar.bodyAsText().contains(forventet))
        }
    }

    @Test
    fun `pdf validerer modellen`() = test {
        val svar = client.post("/skjema/TEST/pdf") {
            contentType(ContentType.Application.Json)
            setBody("""{"navn":"altforlangtnavn"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, svar.status)
        assertEquals("""{"feil":[{"path":"navn","melding":"Maks 10 tegn"}]}""", svar.bodyAsText())
    }

    @Test
    fun `pdf rendres fra display-html`() = test {
        val svar = client.post("/skjema/TEST/pdf") {
            contentType(ContentType.Application.Json)
            setBody("""{"navn":"Ola","perioder":[{"fra":"2020-01-01"}]}""")
        }
        assertEquals(HttpStatusCode.OK, svar.status)
        assertEquals("%PDF", String(svar.bodyAsBytes()))
        assertTrue(falskPdf.html!!.contains("skjema-display"))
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
}
