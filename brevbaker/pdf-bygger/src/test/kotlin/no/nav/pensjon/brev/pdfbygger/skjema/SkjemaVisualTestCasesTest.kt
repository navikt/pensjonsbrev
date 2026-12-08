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
}
