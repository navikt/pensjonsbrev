package no.nav.brev.brevbaker.pdfbygger.api

import no.nav.brev.brevbaker.markup.Attachment
import no.nav.brev.brevbaker.markup.LetterMarkup
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.markup.PDFTittel

/**
 * En ferdig bestilling som pdf-bygger kan rendre til PDF: hovedbrevet, eventuelle brevvedlegg,
 * frittstående PDF-vedlegg-titler, skjema som skal legges ved og eventuell førsteside, sammen med språk og brevtype.
 */
@ConsistentCopyVisibility
data class LetterPDFRequest internal constructor(
    val letterMarkup: LetterMarkup,
    val attachments: List<Attachment>,
    val pdfVedlegg: List<PDFTittel>,
    val spraak: Markup.Spraak,
    val brevtype: Markup.Brevtype,
    val skjemaer: List<Skjemabestilling> = emptyList(),
    val foersteside: Foersteside? = null,
)

/**
 * Et skjema som pdf-bygger skal rendre og legge ved etter brevet, på brevets språk.
 * [data] er skjemaets modell slik den er definert i `skjema-model`.
 */
data class Skjemabestilling(val id: String, val data: Any)

/**
 * Førsteside som pdf-bygger skal hente fra foerstesidegenerator og legge sist i dokumentet.
 */
data class Foersteside(
    val tema: String,
    val enhetsnummer: String,
    val tittel: String,
    val brukerId: String,
    val saksnummer: String,
)

/**
 * Konstruerer en [LetterPDFRequest].
 *
 * Konstruktøren er `internal` slik at `copy()` forblir skjult, og denne fabrikken er den eneste veien inn
 * utenfra. Vedlegg og PDF-vedlegg-titler bygges med `attachment`- og `pdfTittel`-DSL-ene i
 * `brevbaker:markup:dsl` og sendes inn som lister.
 */
fun letterPDFRequest(
    letterMarkup: LetterMarkup,
    spraak: Markup.Spraak,
    brevtype: Markup.Brevtype,
    attachments: List<Attachment> = emptyList(),
    pdfVedlegg: List<PDFTittel> = emptyList(),
    skjemaer: List<Skjemabestilling> = emptyList(),
    foersteside: Foersteside? = null,
): LetterPDFRequest = LetterPDFRequest(
    letterMarkup = letterMarkup,
    attachments = attachments,
    pdfVedlegg = pdfVedlegg,
    spraak = spraak,
    brevtype = brevtype,
    skjemaer = skjemaer,
    foersteside = foersteside,
)
