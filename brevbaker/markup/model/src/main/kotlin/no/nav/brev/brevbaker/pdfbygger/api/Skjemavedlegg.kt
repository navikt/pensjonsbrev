package no.nav.brev.brevbaker.pdfbygger.api

/**
 * A skjema attached to a letter in [LetterPDFRequest.skjemaer].
 *
 * The skjemaer themselves live in `skjema-model`, which implements this interface. Keeping only this interface here
 * means that changing or adding a skjema never requires a new version of `markup-model`.
 *
 * pdf-bygger finds the skjema by [type] and rejects unknown types.
 */
interface Skjemavedlegg {
    /** The JSON type name of the skjema, for example `LEVEATTEST`. */
    val type: String
}
