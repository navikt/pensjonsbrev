package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.brevbaker.markup.Markup

internal class SkjemaPdfService(private val weasyPrintService: WeasyPrintService) {
    sealed interface Resultat {
        class Ok(val pdf: ByteArray) : Resultat
        data class Ugyldig(val feil: List<SkjemaFeil>) : Resultat
        data class Feilet(val aarsak: String) : Resultat
    }

    suspend fun lagPdf(side: Skjemaside<*>, verdier: Map<String, String>, spraak: Markup.Spraak): Resultat {
        if (spraak !in side.titler) return Resultat.Ugyldig(listOf(side.stoetterIkke(spraak)))
        val lest = side.modell.les(verdier)
        if (lest is Lest.Ugyldig) return Resultat.Ugyldig(side.skjemafeil(lest.feil))

        return when (val pdf = weasyPrintService.createPdf(Skjemarenderer.render(side, verdier, spraak, Visningsmodus.VISNING))) {
            is PdfResult.Ok -> Resultat.Ok(pdf.pdf)
            is PdfResult.Overflow -> Resultat.Ugyldig(pdf.paths.map { SkjemaFeil(side.type, it, "Teksten får ikke plass i feltet") })
            is PdfResult.Failure -> Resultat.Feilet("${side.type}: ${pdf.reason} ${pdf.details.orEmpty()}".trim())
        }
    }
}

internal fun Skjemaside<*>.stoetterIkke(spraak: Markup.Spraak) = SkjemaFeil(type, null, "Skjemaet finnes ikke på $spraak")
