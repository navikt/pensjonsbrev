package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.node.ObjectNode
import kotlinx.coroutines.runBlocking
import no.nav.pensjon.brev.pdfbygger.TestTags
import no.nav.pensjon.brev.pdfbygger.writeTestPDF
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.nio.file.Path

@Tag(TestTags.INTEGRATION_TEST)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.CONCURRENT)
class SkjemaVisualITest {
    private val client by lazy { SkjemaTestClient() }

    @ParameterizedTest(name = "{0}")
    @MethodSource("visualTestCases")
    fun `render visual skjema-PDF`(testCase: SkjemaVisualTestCase) {
        val response = runBlocking { client.pdf(testCase.definition.id, testCase.definition.spraak, testCase.model) }
        assertEquals(200, response.status, response.text)
        writeTestPDF(
            pdfFileName = "skjema_${testCase.name}",
            pdf = response.body,
            path = Path.of("build/test_visual/pdf"),
        )
    }

    @Test
    fun `tekst som ikke faar plass selv med minste skriftstoerrelse gir feil med sti`() {
        val model = SkjemaVisualTestCases.examples.first { it.definition.id == "LEVEATTEST" }.model.deepCopy<ObjectNode>()
        (model["pensjonist"] as ObjectNode).put("navn", "W".repeat(LeveattestDefinition.spec.spec("pensjonist.navn")!!.maxLength!!))
        val response = runBlocking { client.pdf(LeveattestDefinition.id, LeveattestDefinition.spraak, model) }
        assertEquals(400, response.status, response.text)
        assertEquals(
            SkjemaValidationErrorResponse(listOf(ValidationError("pensjonist.navn", SkjemaPdfProducer.OVERFLOW_MESSAGE))),
            client.readJson(response, SkjemaValidationErrorResponse::class.java),
        )
    }

    @ParameterizedTest
    @MethodSource("eksterneRessurser")
    fun `eksterne ressurser blokkeres`(html: String) {
        val response = runBlocking { client.weasyprint("<html><head>$html</head><body><p>x</p></body></html>") }
        assertEquals(500, response.status, "Forventet feil, fikk ${response.status}")
    }

    @Test
    fun `data-url er tillatt`() {
        val svg = "data:image/svg+xml,%3Csvg xmlns=%22http://www.w3.org/2000/svg%22/%3E"
        val response = runBlocking { client.weasyprint("""<html><body><img alt="" src="$svg"></body></html>""") }
        assertEquals(200, response.status, response.text)
    }

    fun eksterneRessurser() = listOf(
        """<link rel="stylesheet" href="file:///etc/hostname">""",
        """<link rel="stylesheet" href="http://127.0.0.1:1/x.css">""",
        """<link rel="stylesheet" href="relativ.css">""",
        """<style>p { background: url(file:///etc/passwd) }</style>""",
    )

    fun visualTestCases(): List<SkjemaVisualTestCase> = SkjemaVisualTestCases.allCases
}
