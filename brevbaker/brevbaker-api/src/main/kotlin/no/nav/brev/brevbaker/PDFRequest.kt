package no.nav.brev.brevbaker

import no.nav.brev.brevbaker.pdfbygger.api.Foersteside
import no.nav.brev.brevbaker.pdfbygger.api.Skjemabestilling
import no.nav.pensjon.brevbaker.api.model.LanguageCode
import no.nav.pensjon.brevbaker.api.model.LetterMarkup
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import no.nav.pensjon.brevbaker.api.model.PDFTittel
import java.util.Objects

@Suppress("unused")
class PDFRequest(
    val letterMarkup: LetterMarkup,
    val attachments: List<LetterMarkup.Attachment>,
    val language: LanguageCode,
    val brevtype: LetterMetadata.Brevtype,
    val pdfVedlegg: List<PDFTittel> = emptyList(),
    val skjemaer: List<Skjemabestilling> = emptyList(),
    val foersteside: Foersteside? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (other !is PDFRequest) return false
        return letterMarkup == other.letterMarkup
                && attachments == other.attachments
                && language == other.language
                && brevtype == other.brevtype
                && pdfVedlegg == other.pdfVedlegg
                && skjemaer == other.skjemaer
                && foersteside == other.foersteside
    }

    override fun hashCode() = Objects.hash(letterMarkup, language, attachments, language, brevtype, pdfVedlegg, skjemaer, foersteside)
    override fun toString(): String {
        return "PDFRequest(letterMarkup=$letterMarkup, attachments=$attachments, language=$language, brevtype=$brevtype, pdfVedlegg=$pdfVedlegg, skjemaer=$skjemaer, foersteside=$foersteside)"
    }
}
