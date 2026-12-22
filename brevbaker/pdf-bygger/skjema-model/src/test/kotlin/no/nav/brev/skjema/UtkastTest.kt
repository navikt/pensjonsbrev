package no.nav.brev.skjema

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UtkastTest {
    private data class Broek(val teller: String, val nevner: String)
    private data class MedGruppe(val navn: String, val ufoeregrad: Broek?)

    @Test
    fun `utkast tar vare paa ugyldige verdier`() {
        val utkast = utkast<Leveattest> {
            sett(Leveattest::navn, "Kari")
            sett(Leveattest::foedselsnummer, "123")
            sett(Leveattest::adresse, null)
        }

        assertEquals(mapOf("navn" to "Kari", "foedselsnummer" to "123"), utkast.verdier)
    }

    @Test
    fun `felter i grupper faar punktum i navnet`() {
        val utkast = utkast<MedGruppe> {
            gruppe(MedGruppe::ufoeregrad) { sett(Broek::teller, "1") }
        }

        assertEquals(mapOf("ufoeregrad.teller" to "1"), utkast.verdier)
    }
}
