package no.nav.pensjon.brev.pdfbygger.skjema

import kotlinx.coroutines.runBlocking
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.TestTags
import no.nav.pensjon.brev.pdfbygger.writeTestPDF
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.nio.file.Files
import java.nio.file.Path

@Tag(TestTags.INTEGRATION_TEST)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.CONCURRENT)
class SkjemaVisualITest {
    private val renderer = SkjemaRenderer()
    private val weasyPrint = WeasyPrintService()

    @BeforeAll
    fun krevWeasyPrint() {
        val iCi = System.getenv("CI")?.toBoolean() == true
        assumeTrue(iCi || System.getenv("WEASYPRINT_CMD") != null, "Krever WEASYPRINT_CMD")
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("visualTestCases")
    fun `render visual skjema-PDF`(testCase: SkjemaVisualTestCase) {
        if (testCase.skalValideres) {
            assertEquals(emptyList<Valideringsfeil>(), SkjemaValidator.valider(testCase.definisjon.spec, testCase.modell))
        }
        Visning.entries.forEach { visning ->
            Path.of("build", "test_html").also { Files.createDirectories(it) }
                .resolve("skjema_${testCase.navn}-${visning.name.lowercase()}.html").toFile()
                .writeText(renderer.render(testCase.definisjon, testCase.modell, visning))
        }
        val resultat = runBlocking { weasyPrint.lagPdf(renderer.render(testCase.definisjon, testCase.modell, Visning.DISPLAY)) }
        assertTrue(resultat is PDFCompilationResponse.Success, resultat.toString())
        writeTestPDF(
            pdfFileName = "skjema_${testCase.navn}",
            pdf = (resultat as PDFCompilationResponse.Success).pdfCompilationOutput.bytes,
            path = Path.of("build/test_visual/pdf"),
        )
    }

    fun visualTestCases(): List<SkjemaVisualTestCase> = SkjemaVisualTestCases.allCases
}
