package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.pensjon.brev.pdfbygger.skjema.render.RenderMode
import no.nav.pensjon.brev.pdfbygger.skjema.render.SkjemaRenderer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

class SkjemaVisualTestCasesTest {
    @Test
    fun `visuelle testmodeller er gyldige`() {
        SkjemaVisualTestCases.allCases.forEach { testCase ->
            assertEquals(emptyList<ValidationError>(), SkjemaValidator.validate(testCase.definition.spec, testCase.model), testCase.name)
        }
    }

    @Test
    fun `eksemplene fyller ut alle redigerbare felt`() {
        SkjemaVisualTestCases.examples.forEach { testCase ->
            val empty = testCase.definition.spec.leafFields()
                .map { it.path.replace("[]", "[0]") }
                .filter { path -> SkjemaValues.get(testCase.model, path).let { it == null || it.asText().isEmpty() || it.asText() == "false" } }
            assertEquals(emptyList<String>(), empty, testCase.name)
        }
    }

    @Test
    fun `skriver HTML for alle testtilfeller`() {
        val renderer = SkjemaRenderer()
        val dir = Files.createDirectories(Path.of("build", "test_html"))
        SkjemaVisualTestCases.allCases.forEach { testCase ->
            RenderMode.entries.forEach { mode ->
                dir.resolve("skjema_${testCase.name}-${mode.name.lowercase()}.html").toFile()
                    .writeText(renderer.render(testCase.definition, testCase.model, mode))
            }
        }
    }
}
