package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.SkjemaField
import no.nav.brev.skjema.SkjemaValidationError
import no.nav.pensjon.brev.pdfbygger.skjema.render.RenderMode
import no.nav.pensjon.brev.pdfbygger.skjema.render.SkjemaRenderer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

class SkjemaVisualTestCasesTest {
    private val mapper = internalObjectMapper()

    @Test
    fun `visuelle testmodeller er gyldige`() {
        SkjemaVisualTestCases.allCases.forEach { testCase ->
            assertEquals(emptyList<SkjemaValidationError>(), testCase.definition.read(mapper, testCase.model).validate(), testCase.name)
        }
    }

    @Test
    fun `eksemplene fyller ut alle redigerbare felt`() {
        SkjemaVisualTestCases.examples.forEach { testCase ->
            val model = testCase.definition.read(mapper, testCase.model)
            val empty = model.scalarPaths().keys
                .map { it.replace("[]", "[0]") }
                .filter { path -> (model.field(path) as SkjemaField.Scalar<*>).value.let { it == null || it == "" || it == false } }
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
                    .writeText(renderer.render(testCase.definition, testCase.definition.read(mapper, testCase.model), mode))
            }
        }
    }
}
