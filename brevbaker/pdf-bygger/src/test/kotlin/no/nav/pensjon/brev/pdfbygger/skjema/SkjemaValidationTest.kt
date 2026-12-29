package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.LeveattestSkjema
import no.nav.brev.skjema.SkjemaFields
import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjema
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class SkjemaValidationTest {

    private fun errors(model: SkjemaFields) = model.validate().map { it.path to it.message }.toSet()

    private fun pensjonist(
        navn: String? = "Ola Nordmann",
        foedselsnummer: String? = "01019878910",
        adresse: String? = "Testveien 1\n0000 Testby",
    ) = LeveattestSkjema.Pensjonist(navn, foedselsnummer, adresse)

    @Test
    fun `gyldig modell gir ingen feil`() {
        assertEquals(emptySet<Pair<String, String>>(), errors(LeveattestSkjema(pensjonist(), enhet = "4815")))
    }

    @Test
    fun `paakrevde felter`() {
        assertEquals(
            setOf("pensjonist.navn", "pensjonist.foedselsnummer", "pensjonist.adresse").map { it to "Feltet er påkrevd" }.toSet(),
            errors(LeveattestSkjema()),
        )
    }

    @Test
    fun `tom tekst regnes som manglende og valideres ikke mot moenster`() {
        assertEquals(
            setOf("pensjonist.foedselsnummer" to "Feltet er påkrevd"),
            errors(LeveattestSkjema(pensjonist(foedselsnummer = ""), enhet = "")),
        )
    }

    @Test
    fun `lengde, linjer og moenster`() {
        val model = LeveattestSkjema(
            pensjonist(navn = "a\nb\nc", foedselsnummer = "123", adresse = "x".repeat(116) + "\nkort"),
            enhet = "12345",
        )
        assertEquals(
            setOf(
                "pensjonist.navn" to "Maks 2 linjer",
                "pensjonist.foedselsnummer" to "Fødselsnummer må være 11 siffer",
                "pensjonist.adresse" to "Maks 115 tegn per linje",
                "enhet" to "Maks 4 tegn",
                "enhet" to "Enhet må være 4 siffer",
            ),
            errors(model),
        )
    }

    @Test
    fun `flerlinjefelt har maks lengde utledet fra linjer og linjelengde`() {
        val navn = List(2) { "x".repeat(115) }.joinToString("\n")
        assertEquals(emptySet<Pair<String, String>>(), errors(LeveattestSkjema(pensjonist(navn = navn))))
    }

    @Test
    fun `felter i lister valideres per rad`() {
        val model = TestSkjema(navn = "Ola", perioder = listOf(TestSkjema.Periode(LocalDate.of(2020, 1, 1)), TestSkjema.Periode()))
        assertEquals(setOf("perioder[1].fra" to "Feltet er påkrevd"), errors(model))
    }

    @Test
    fun `tall med for mange siffer er ugyldig`() {
        val model = TestSkjema(
            navn = "Ola",
            perioder = listOf(TestSkjema.Periode(LocalDate.of(2020, 1, 1), BigDecimal("1e30"))),
        )
        assertEquals(setOf("perioder[0].beloep" to "Ugyldig tall"), errors(model))
    }

    @Test
    fun `leveattest krever adresse som ikke er blank`() {
        assertEquals(setOf("pensjonist.adresse" to "Feltet er påkrevd"), errors(LeveattestSkjema(pensjonist(adresse = null))))
        assertEquals(
            setOf("pensjonist.adresse" to "Adressen kan ikke være blank"),
            errors(LeveattestSkjema(pensjonist(adresse = " \n\t "))),
        )
    }
}
