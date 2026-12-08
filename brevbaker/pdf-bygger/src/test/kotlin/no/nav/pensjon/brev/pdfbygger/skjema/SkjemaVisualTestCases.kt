package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Definisjon
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Skjema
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

    private val eksempler: List<SkjemaVisualTestCase> = listOf(
        SkjemaVisualTestCase(
            navn = "E001_eksempel",
            definisjon = E001Definisjon,
            modell = mapper.valueToTree(
                E001Skjema(
                    formaal = E001Skjema.Formaal.ANMODNING_OM_OPPLYSNINGER,
                    angaaende = E001Skjema.Personkategori.PENSJONIST,
                    trygdede = E001Skjema.Trygdede(etternavn = "Agent", fornavn = "Opprett"),
                    foedsel = E001Skjema.Foedsel(foedselsdato = LocalDate.of(1961, 2, 23)),
                    personnummer = E001Skjema.Personnummer(senderInstitusjon = "23426147394"),
                    adresse = E001Skjema.Adresse(adresse = "1kolejowa 6/5 3000 Capital West, 18-500 Kolno, Thailand"),
                    journal = E001Skjema.Journal(stoenadstype = "alder", journalnummerSender = "23022751"),
                    utfyllendeInstitusjon = E001Skjema.UtfyllendeInstitusjon(
                        betegnelse = "NAV",
                        adresse = "Postboks 4120, 2307 HAMAR",
                        dato = LocalDate.of(2026, 12, 1),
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
                    status = TestSkjema.Status.AKTIV,
                    perioder = List(7) { TestSkjema.Periode(fra = LocalDate.of(2026, 1, 1).plusMonths(it.toLong())) },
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
