package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.markup.dsl.letterMarkup
import no.nav.brev.brevbaker.markup.dsl.paragraph
import no.nav.brev.brevbaker.markup.dsl.saksinformasjon
import no.nav.brev.brevbaker.markup.dsl.signatur
import no.nav.brev.brevbaker.markup.dsl.title1
import no.nav.brev.brevbaker.pdfbygger.api.letterPDFRequest
import no.nav.brev.skjema.Enhetsnummer
import no.nav.brev.skjema.Foedselsnummer
import no.nav.brev.skjema.Leveattest
import no.nav.brev.skjema.Skjema
import no.nav.pensjon.brev.pdfbygger.PdfByggerTestData

internal class Skjemaeksempel(
    val navn: String,
    val side: Skjemaside<*>,
    val verdier: Map<String, String>,
    val spraak: Markup.Spraak = Markup.Spraak.BOKMAL,
) {
    constructor(navn: String, skjema: Skjema) : this(navn, sideFor(skjema), sideFor(skjema).modell.verdier(skjema))

    override fun toString() = navn
}

internal val leveattest = Leveattest(
    navn = "Ola Nordmann",
    foedselsnummer = Foedselsnummer("01019878910"),
    adresse = "Calle Mayor 1\n28013 Madrid\nSPANIA",
    enhet = Enhetsnummer("4815"),
)

internal val skjemaeksempler: List<Skjemaeksempel> = listOf(
    Skjemaeksempel("LEVEATTEST", leveattest),
    Skjemaeksempel(
        "LEVEATTEST_mye_tekst",
        Leveattest(
            navn = "Aleksander Bartholomeus Christoffersen-Nordmann\nvon Hohenzollern",
            foedselsnummer = leveattest.foedselsnummer,
            adresse = (1..7).joinToString("\n") { "Adresselinje $it" },
            enhet = leveattest.enhet,
        ),
    ),
)

internal fun bestillingV2(vararg skjemaer: Skjema) = letterPDFRequest(
    spraak = Markup.Spraak.ENGLISH,
    brevtype = Markup.Brevtype.VEDTAKSBREV,
    letterMarkup = letterMarkup(
        saksinformasjon = saksinformasjon(
            gjelderNavn = PdfByggerTestData.gjelderNavn,
            gjelderPersonidentifikator = PdfByggerTestData.gjelderPersonidentifikator,
            saksnummer = PdfByggerTestData.saksnummer,
            dokumentDato = PdfByggerTestData.dokumentDato,
        ),
        signatur = signatur(navAvsenderEnhet = PdfByggerTestData.navAvsenderEnhet),
    ) {
        title1("En fin tittel")
        outline { paragraph("Hei") }
    },
    skjemaer = skjemaer.toList(),
)
