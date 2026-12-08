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
                        navn = "Pensionsmyndigheten",
                        nummer = "SE:202100-5521",
                        adresse = "Box 38190\n100 64 Stockholm, Sverige",
                    ),
                    trygdede = E001Skjema.Trygdede(
                        etternavn = "Lindqvist Haugen",
                        fornavn = "Marte Sofie",
                        tidligereNavn = "Marte Sofie Lindqvist",
                        kjoenn = E001Skjema.Kjoenn.F,
                    ),
                    statsborgerskap = "Norsk",
                    foedsel = E001Skjema.Foedsel(
                        foedselsdato = LocalDate.of(1959, 4, 17),
                        foedested = "Kiruna",
                        provins = "Norrbottens län",
                        land = "SE",
                    ),
                    personnummer = E001Skjema.Personnummer(
                        senderInstitusjon = "17845998231",
                        mottakerInstitusjon = "19590417-4428",
                    ),
                    adresse = E001Skjema.Adresse(
                        adresse = "Storgata 14 B, 9008 Tromsø, Norge",
                        telefon = "+47 77 60 12 34",
                    ),
                    journal = E001Skjema.Journal(
                        stoenadstype = "Alderspensjon",
                        journalnummerSender = "PE-2026-0048213",
                        journalnummerMottaker = "FK 4471-26",
                    ),
                    forsoergede = E001Skjema.Forsoerget(
                        etternavn = "Haugen",
                        fornavn = "Ivar Johan",
                        tidligereNavn = "Ivar Johan Pettersen",
                        foedested = "Narvik",
                        foedselsdato = LocalDate.of(1957, 11, 2),
                        kjoenn = E001Skjema.Kjoenn.M,
                        statsborgerskap = "Norsk",
                        personnummerSender = "02915794512",
                        personnummerMottaker = "19571102-3315",
                        adresse = "Storgata 14 B, 9008 Tromsø, Norge",
                    ),
                    anmodning = E001Skjema.Anmodning(
                        type = E001Skjema.Anmodningstype.ANMODNING,
                        gjelderFelt2 = true,
                        gjelderFelt8 = true,
                        blanketter = true,
                        blankettListe = "E205 SE (trygdehistorikk)",
                        dokumenter = true,
                        dokumentListe = "Kopi av arbeidsavtaler 1978-1991",
                        opplysninger = true,
                        opplysningListe = "Perioder med arbeid og bosted i Sverige",
                        aarsak = "Behandling av søknad om alderspensjon fra 01.05.2026",
                    ),
                    endredeForutsetninger = E001Skjema.EndredeForutsetninger(
                        totalBeloepFoerSkatt = BigDecimal("312480"),
                        endringFraDato = LocalDate.of(2026, 5, 1),
                        beskrivelse = "Ektefelle har fått innvilget uføretrygd",
                    ),
                    diverse = "Søker har bodd i Sverige 1977-1992.\nVi ber om svar innen 8 uker.\nKontakt saksbehandler ved spørsmål.",
                    utfyllendeInstitusjon = E001Skjema.UtfyllendeInstitusjon(
                        betegnelse = "Nav familie- og pensjonsytelser",
                        nummer = "NO:889640782",
                        adresse = "Postboks 6600 Etterstad\n0607 Oslo, Norge",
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
                    navn = "Tabell",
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
