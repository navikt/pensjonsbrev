package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Definisjon
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Skjema
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class SkjemaValidatorTest {
    private val mapper = internalObjectMapper()

    private fun feil(modell: Any, definisjon: SkjemaDefinisjon<*> = E001Definisjon) =
        SkjemaValidator.valider(definisjon.spec, mapper.valueToTree(modell)).map { it.path to it.melding }.toSet()

    private val gyldig = E001Skjema(
        formaal = E001Skjema.Formaal.ANMODNING_OM_OPPLYSNINGER,
        angaaende = E001Skjema.Personkategori.PENSJONIST,
        trygdede = E001Skjema.Trygdede(etternavn = "Agent", fornavn = "Opprett"),
        foedsel = E001Skjema.Foedsel(foedselsdato = LocalDate.of(1961, 2, 23)),
    )

    @Test
    fun `gyldig modell gir ingen feil`() {
        assertEquals(emptySet<Pair<String, String>>(), feil(gyldig))
    }

    @Test
    fun `paakrevde felter`() {
        assertEquals(
            setOf("formaal", "angaaende", "trygdede.etternavn", "trygdede.fornavn", "foedsel.foedselsdato").map { it to "Feltet er påkrevd" }.toSet(),
            feil(E001Skjema()),
        )
    }

    @Test
    fun `lengde, linjer og moenster`() {
        val modell = gyldig.copy(
            trygdede = gyldig.trygdede.copy(etternavn = "x".repeat(61)),
            personnummer = E001Skjema.Personnummer(senderInstitusjon = "123"),
            diverse = "a\nb\nc\nd",
            mottakerInstitusjon = E001Skjema.Institusjon(adresse = "x".repeat(71) + "\nkort"),
        )
        assertEquals(
            setOf(
                "trygdede.etternavn" to "Maks 60 tegn",
                "personnummer.senderInstitusjon" to "Fødselsnummer må være 11 siffer",
                "diverse" to "Maks 3 linjer",
                "mottakerInstitusjon.adresse" to "Maks 70 tegn per linje",
            ),
            feil(modell),
        )
    }

    @Test
    fun `felter som ikke skal fylles ut av Nav maa vaere tomme`() {
        val modell = gyldig.copy(delB = E001Skjema.DelB(diverse = "nei", svar = E001Skjema.Svar(blanketter = true)))
        assertEquals(
            setOf("delB.diverse", "delB.svar.blanketter").map { it to "Feltet skal ikke fylles ut av Nav" }.toSet(),
            feil(modell),
        )
    }

    @Test
    fun `felter i lister valideres per rad`() {
        val modell = TestSkjema(navn = "Ola", perioder = listOf(TestSkjema.Periode(LocalDate.of(2020, 1, 1)), TestSkjema.Periode()))
        assertEquals(setOf("perioder[1].fra" to "Feltet er påkrevd"), feil(modell, TestSkjemaDefinisjon))
    }
}
