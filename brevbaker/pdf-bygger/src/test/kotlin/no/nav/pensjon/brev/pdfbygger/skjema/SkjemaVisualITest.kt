package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.node.ObjectNode
import kotlinx.coroutines.runBlocking
import no.nav.pensjon.brev.pdfbygger.TestTags
import no.nav.pensjon.brev.pdfbygger.writeTestPDF
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeAll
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
    private val renderer = SkjemaRenderer()
    private val weasyPrint = WeasyPrintService()

    @BeforeAll
    fun requireWeasyPrint() {
        val inCi = System.getenv("CI")?.toBoolean() == true
        assumeTrue(inCi || System.getenv("WEASYPRINT_CMD") != null, "Krever WEASYPRINT_CMD")
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("visualTestCases")
    fun `render visual skjema-PDF`(testCase: SkjemaVisualTestCase) {
        if (testCase.shouldValidate) {
            assertEquals(emptyList<ValidationError>(), SkjemaValidator.validate(testCase.definition.spec, testCase.model))
        }
        val result = runBlocking { weasyPrint.createPdf(renderer.render(testCase.definition, testCase.model, RenderMode.DISPLAY)) }
        assertTrue(result is PdfResult.Ok, result.toString())
        writeTestPDF(
            pdfFileName = "skjema_${testCase.name}",
            pdf = (result as PdfResult.Ok).pdf,
            path = Path.of("build/test_visual/pdf"),
        )
    }

    @Test
    fun `tekst som ikke faar plass selv med minste skriftstoerrelse gir feil med sti`() {
        val model = SkjemaVisualTestCases.examples.first { it.definition.id == "LEVEATTEST" }.model.deepCopy<ObjectNode>()
        (model["pensjonist"] as ObjectNode).put("navn", "W".repeat(LeveattestDefinition.spec.spec("pensjonist.navn")!!.maxLength!!))
        val result = runBlocking { weasyPrint.createPdf(renderer.render(LeveattestDefinition, model, RenderMode.DISPLAY)) }
        assertEquals(PdfResult.Overflow(listOf("pensjonist.navn")), result)
    }

    @ParameterizedTest
    @MethodSource("eksterneRessurser")
    fun `eksterne ressurser blokkeres`(html: String) {
        val result = runBlocking { weasyPrint.createPdf("<html><head>$html</head><body><p>x</p></body></html>") }
        assertTrue(result is PdfResult.Failure, "Forventet Failure, fikk $result")
    }

    @Test
    fun `data-url er tillatt`() {
        val svg = "data:image/svg+xml,%3Csvg xmlns=%22http://www.w3.org/2000/svg%22/%3E"
        val result = runBlocking { weasyPrint.createPdf("""<html><body><img alt="" src="$svg"></body></html>""") }
        assertTrue(result is PdfResult.Ok, "Forventet Ok, fikk $result")
    }

    fun eksterneRessurser() = listOf(
        """<link rel="stylesheet" href="file:///etc/hostname">""",
        """<link rel="stylesheet" href="http://127.0.0.1:1/x.css">""",
        """<link rel="stylesheet" href="relativ.css">""",
        """<style>p { background: url(file:///etc/passwd) }</style>""",
    )

    fun visualTestCases(): List<SkjemaVisualTestCase> = SkjemaVisualTestCases.allCases
}
