package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjema
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.LeveattestSkjema
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class SkjemaValidatorTest {
    private val mapper = internalObjectMapper()

    private fun errors(model: Any, definition: SkjemaDefinition = LeveattestDefinition) =
        SkjemaValidator.validate(definition.spec, mapper.valueToTree(model)).map { it.path to it.message }.toSet()

    private val valid = LeveattestSkjema(
        LeveattestSkjema.Pensjonist(navn = "Ola Nordmann", foedselsnummer = "01019878910", adresse = "Testveien 1\n0000 Testby"),
    )

    @Test
    fun `gyldig modell gir ingen feil`() {
        assertEquals(emptySet<Pair<String, String>>(), errors(valid))
    }

    @Test
    fun `paakrevde felter`() {
        assertEquals(
            setOf("pensjonist.navn", "pensjonist.foedselsnummer", "pensjonist.adresse").map { it to "Feltet er påkrevd" }.toSet(),
            errors(LeveattestSkjema()),
        )
    }

    @Test
    fun `lengde, linjer og moenster`() {
        val model = LeveattestSkjema(
            valid.pensjonist.copy(
                navn = "a\nb\nc",
                foedselsnummer = "123",
                adresse = "x".repeat(116) + "\nkort",
            ),
        )
        assertEquals(
            setOf(
                "pensjonist.navn" to "Maks 2 linjer",
                "pensjonist.foedselsnummer" to "Fødselsnummer må være 11 siffer",
                "pensjonist.adresse" to "Maks 115 tegn per linje",
            ),
            errors(model),
        )
    }

    @Test
    fun `felter som ikke skal fylles ut av Nav maa vaere tomme`() {
        val model = TestSkjema(navn = "Ola", nav = TestSkjema.NavFelt(kommentar = "nei", godkjent = true))
        assertEquals(
            setOf("nav.kommentar", "nav.godkjent").map { it to "Feltet skal ikke fylles ut av Nav" }.toSet(),
            errors(model, TestSkjemaDefinition),
        )
    }

    @Test
    fun `felter i lister valideres per rad`() {
        val model = TestSkjema(navn = "Ola", perioder = listOf(TestSkjema.Periode(LocalDate.of(2020, 1, 1)), TestSkjema.Periode()))
        assertEquals(setOf("perioder[1].fra" to "Feltet er påkrevd"), errors(model, TestSkjemaDefinition))
    }

    @Test
    fun `leveattest krever adresse som ikke er blank`() {
        val pensjonist = LeveattestSkjema.Pensjonist(navn = "Ola", foedselsnummer = "01019878910")
        val gyldig = LeveattestSkjema(pensjonist.copy(adresse = "Testveien 1\n0000 Testby"))
        assertEquals(emptySet<Pair<String, String>>(), errors(gyldig, LeveattestDefinition))
        assertEquals(setOf("pensjonist.adresse" to "Feltet er påkrevd"), errors(LeveattestSkjema(pensjonist), LeveattestDefinition))
        assertEquals(
            setOf("pensjonist.adresse" to "Adressen kan ikke være blank"),
            errors(LeveattestSkjema(pensjonist.copy(adresse = " \n\t ")), LeveattestDefinition),
        )
    }
}
