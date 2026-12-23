package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.brevbaker.markup.Markup

/**
 * The language of a piece of text in a skjema, written to the HTML `lang` attribute.
 *
 * Many skjemaer have text in several languages on the same page. Marking each part with its language
 * gives correct hyphenation and lets screen readers pronounce it right.
 *
 * ```kotlin
 * p { lang = Tekstspraak.TYSK.kode; +"Lebensbescheinigung" }
 * ```
 *
 * @property kode the BCP 47 language code.
 */
internal enum class Tekstspraak(val kode: String) {
    BOKMAL("nb"),
    NYNORSK("nn"),
    ENGELSK("en"),
    TYSK("de"),
    FRANSK("fr"),
    SPANSK("es"),
}

internal val Markup.Spraak.tekstspraak: Tekstspraak
    get() = when (this) {
        Markup.Spraak.BOKMAL -> Tekstspraak.BOKMAL
        Markup.Spraak.NYNORSK -> Tekstspraak.NYNORSK
        Markup.Spraak.ENGLISH -> Tekstspraak.ENGELSK
    }
