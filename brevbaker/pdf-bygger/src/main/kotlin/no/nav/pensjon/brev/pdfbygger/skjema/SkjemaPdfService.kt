package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.brevbaker.markup.Markup

internal class SkjemaPdfService(private val weasyPrintService: WeasyPrintService) {
    sealed interface Resultat {
        class Ok(val pdf: ByteArray) : Resultat
        data class Ugyldig(val feil: List<SkjemaFeil>) : Resultat
        data class Feilet(val aarsak: String) : Resultat
    }

    suspend fun lagPdf(mal: Skjemamal<*>, verdier: Map<String, String>, spraak: Markup.Spraak): Resultat {
        if (!mal.stoetter(spraak)) return Resultat.Ugyldig(listOf(mal.stoetterIkke(spraak)))
        val lest = mal.les(verdier)
        if (lest is Lest.Ugyldig) return Resultat.Ugyldig(mal.skjemafeil(lest.feil))

        val html = Skjemarenderer.render(mal, verdier, spraak, Visningsmodus.VISNING, fonter = "")
        return when (val pdf = weasyPrintService.createPdf(html)) {
            is PdfResult.Ok -> Resultat.Ok(pdf.pdf)
            is PdfResult.Overflow -> Resultat.Ugyldig(pdf.paths.map { SkjemaFeil(mal.type, it, "Teksten får ikke plass i feltet") })
            is PdfResult.Failure -> Resultat.Feilet("${mal.type}: ${pdf.reason} ${pdf.details.orEmpty()}".trim())
        }
    }

    suspend fun lagVisning(mal: Skjemamal<*>, verdier: Map<String, String>, spraak: Markup.Spraak): String {
        val utenFonter = Skjemarenderer.render(mal, verdier, spraak, Visningsmodus.VISNING, fonter = "")
        val reservefonter = if (utenFonter.all(::finnesISourceSans3)) "" else weasyPrintService.createFallbackFonts(utenFonter)
        return Skjemarenderer.render(mal, verdier, spraak, Visningsmodus.VISNING, "${Skjemarenderer.sourceSans3}\n$reservefonter")
    }

    private fun finnesISourceSans3(tegn: Char) = tegn < '\u0180' || tegn in '\u2010'..'\u201E' || tegn in "†‡•…€"
}

internal fun Skjemamal<*>.stoetterIkke(spraak: Markup.Spraak) = SkjemaFeil(type, null, "Skjemaet finnes ikke på $spraak")
