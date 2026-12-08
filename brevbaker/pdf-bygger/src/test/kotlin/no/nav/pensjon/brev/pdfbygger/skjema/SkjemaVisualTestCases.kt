package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Definisjon
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Skjema
import java.math.BigDecimal
import java.time.LocalDate

data class SkjemaVisualTestCase(
    val navn: String,
    val definisjon: SkjemaDefinisjon<*>,
    val modell: JsonNode,
    val skalValideres: Boolean = true,
) {
    override fun toString(): String = navn
}

object SkjemaVisualTestCases {
    private val mapper = internalObjectMapper()

    private val alleSkjema: List<SkjemaDefinisjon<*>> = standardSkjemaRegistry.definisjoner + TestSkjemaDefinisjon

    val eksempler: List<SkjemaVisualTestCase> = listOf(
        SkjemaVisualTestCase(
            navn = "E001_eksempel",
            definisjon = E001Definisjon,
            modell = mapper.valueToTree(
                E001Skjema(
                    landkode = "N",
                    formaal = E001Skjema.Formaal.ANMODNING_OM_OPPLYSNINGER,
                    angaaende = E001Skjema.Personkategori.PENSJONSSOEKER,
                    mottakerInstitusjon = E001Skjema.Institusjon(
                        navn = "Testinstitusjon Mottaker",
                        nummer = "XX:0000-TEST",
                        adresse = "Eksempelgata 1\n0000 Testby, Testland",
                    ),
                    trygdede = E001Skjema.Trygdede(
                        etternavn = "Testesen",
                        fornavn = "Test Testperson",
                        tidligereNavn = "Tidligere Testesen",
                        kjoenn = E001Skjema.Kjoenn.F,
                    ),
                    statsborgerskap = "Testland",
                    foedsel = E001Skjema.Foedsel(
                        foedselsdato = LocalDate.of(1900, 1, 1),
                        foedested = "Testby",
                        provins = "Testfylke",
                        land = "XX",
                    ),
                    personnummer = E001Skjema.Personnummer(
                        senderInstitusjon = "00000000001",
                        mottakerInstitusjon = "TEST-00000001",
                    ),
                    adresse = E001Skjema.Adresse(
                        adresse = "Testveien 1, 0000 Testby, Testland",
                        telefon = "+00 00 00 00 00",
                    ),
                    journal = E001Skjema.Journal(
                        stoenadstype = "Teststønad",
                        journalnummerSender = "TEST-JOURNAL-0001",
                        journalnummerMottaker = "TEST-JOURNAL-0002",
                    ),
                    forsoergede = E001Skjema.Forsoerget(
                        etternavn = "Testesen",
                        fornavn = "Forsørget Testperson",
                        tidligereNavn = "Tidligere Forsørget",
                        foedested = "Testby",
                        foedselsdato = LocalDate.of(1900, 1, 2),
                        kjoenn = E001Skjema.Kjoenn.M,
                        statsborgerskap = "Testland",
                        personnummerSender = "00000000002",
                        personnummerMottaker = "TEST-00000002",
                        adresse = "Testveien 1, 0000 Testby, Testland",
                    ),
                    anmodning = E001Skjema.Anmodning(
                        type = E001Skjema.Anmodningstype.ANMODNING,
                        gjelderFelt2 = true,
                        gjelderFelt8 = true,
                        blanketter = true,
                        blankettListe = "Testblankett A",
                        dokumenter = true,
                        dokumentListe = "Testdokument B",
                        opplysninger = true,
                        opplysningListe = "Testopplysning C",
                        aarsak = "Testårsak for anmodningen",
                    ),
                    endredeForutsetninger = E001Skjema.EndredeForutsetninger(
                        totalBeloepFoerSkatt = BigDecimal("12345"),
                        endringFraDato = LocalDate.of(2026, 5, 1),
                        beskrivelse = "Testbeskrivelse av endring",
                    ),
                    diverse = "Testlinje 1\nTestlinje 2\nTestlinje 3",
                    utfyllendeInstitusjon = E001Skjema.UtfyllendeInstitusjon(
                        betegnelse = "Testinstitusjon Avsender",
                        nummer = "XX:0000-TEST-2",
                        adresse = "Testpostboks 1\n0000 Testby, Testland",
                        dato = LocalDate.of(2026, 12, 8),
                    ),
                ),
            ),
        ),
        SkjemaVisualTestCase(
            navn = "TEST_tabell_flere_sider",
            definisjon = TestSkjemaDefinisjon,
            modell = mapper.valueToTree(
                TestSkjema(
                    navn = "Test",
                    status = TestSkjema.Status.AVSLUTTET,
                    perioder = List(7) {
                        TestSkjema.Periode(
                            fra = LocalDate.of(2026, 1, 1).plusMonths(it.toLong()),
                            beloep = BigDecimal(12_500 + it * 250),
                            land = TestSkjema.Land.entries[it % TestSkjema.Land.entries.size],
                        )
                    },
                ),
            ),
        ),
    )

    val allCases: List<SkjemaVisualTestCase> =
        alleSkjema.flatMap { definisjon ->
            listOf(
                SkjemaVisualTestCase(
                    navn = "${definisjon.id}_tom",
                    definisjon = definisjon,
                    modell = mapper.valueToTree(definisjon.modellKlasse.getDeclaredConstructor().newInstance()),
                    skalValideres = false,
                ),
                SkjemaVisualTestCase("${definisjon.id}_maks", definisjon, MaksutfyltModell.lag(definisjon.spec)),
            )
        } + eksempler
}
