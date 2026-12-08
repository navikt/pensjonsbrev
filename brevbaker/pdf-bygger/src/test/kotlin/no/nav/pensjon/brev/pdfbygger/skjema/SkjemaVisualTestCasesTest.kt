package no.nav.pensjon.brev.pdfbygger.skjema

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SkjemaVisualTestCasesTest {
    @Test
    fun `visuelle testmodeller er gyldige`() {
        SkjemaVisualTestCases.allCases.filter { it.skalValideres }.forEach { testCase ->
            assertEquals(emptyList<Valideringsfeil>(), SkjemaValidator.valider(testCase.definisjon.spec, testCase.modell), testCase.navn)
        }
    }

    @Test
    fun `eksemplene fyller ut alle redigerbare felt`() {
        SkjemaVisualTestCases.eksempler.forEach { testCase ->
            val tomme = testCase.definisjon.spec.bladfelter()
                .filterNot { it.readonly }
                .map { it.path.replace("[]", "[0]") }
                .filter { path -> SkjemaVerdier.hent(testCase.modell, path).let { it == null || it.asText().isEmpty() || it.asText() == "false" } }
            assertEquals(emptyList<String>(), tomme, testCase.navn)
        }
    }
}
