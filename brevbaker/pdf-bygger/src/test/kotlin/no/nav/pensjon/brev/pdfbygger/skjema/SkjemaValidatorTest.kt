package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Definition
import no.nav.brev.skjema.E001Skjema
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class SkjemaValidatorTest {
    private val mapper = internalObjectMapper()

    private fun errors(model: Any, definition: SkjemaDefinition<*> = E001Definition) =
        SkjemaValidator.validate(definition.spec, mapper.valueToTree(model)).map { it.path to it.message }.toSet()

    private val valid = E001Skjema(
        formaal = E001Skjema.Formaal.ANMODNING_OM_OPPLYSNINGER,
        angaaende = E001Skjema.Personkategori.PENSJONIST,
        trygdede = E001Skjema.Trygdede(etternavn = "Agent", fornavn = "Opprett"),
        foedsel = E001Skjema.Foedsel(foedselsdato = LocalDate.of(1961, 2, 23)),
    )

    @Test
    fun `gyldig modell gir ingen feil`() {
        assertEquals(emptySet<Pair<String, String>>(), errors(valid))
    }

    @Test
    fun `paakrevde felter`() {
        assertEquals(
            setOf("formaal", "angaaende", "trygdede.etternavn", "trygdede.fornavn", "foedsel.foedselsdato").map { it to "Feltet er påkrevd" }.toSet(),
            errors(E001Skjema()),
        )
    }

    @Test
    fun `lengde, linjer og moenster`() {
        val model = valid.copy(
            trygdede = valid.trygdede.copy(etternavn = "x".repeat(294)),
            personnummer = E001Skjema.Personnummer(senderInstitusjon = "123"),
            diverse = "a\nb\nc\nd",
            mottakerInstitusjon = E001Skjema.Institusjon(adresse = "x".repeat(234) + "\nkort"),
        )
        assertEquals(
            setOf(
                "trygdede.etternavn" to "Maks 293 tegn",
                "personnummer.senderInstitusjon" to "Fødselsnummer må være 11 siffer",
                "diverse" to "Maks 3 linjer",
                "mottakerInstitusjon.adresse" to "Maks 233 tegn per linje",
            ),
            errors(model),
        )
    }

    @Test
    fun `felter som ikke skal fylles ut av Nav maa vaere tomme`() {
        val model = valid.copy(delB = E001Skjema.DelB(diverse = "nei", svar = E001Skjema.Svar(blanketter = true)))
        assertEquals(
            setOf("delB.diverse", "delB.svar.blanketter").map { it to "Feltet skal ikke fylles ut av Nav" }.toSet(),
            errors(model),
        )
    }

    @Test
    fun `felter i lister valideres per rad`() {
        val model = TestSkjema(navn = "Ola", perioder = listOf(TestSkjema.Periode(LocalDate.of(2020, 1, 1)), TestSkjema.Periode()))
        assertEquals(setOf("perioder[1].fra" to "Feltet er påkrevd"), errors(model, TestSkjemaDefinition))
    }
}
