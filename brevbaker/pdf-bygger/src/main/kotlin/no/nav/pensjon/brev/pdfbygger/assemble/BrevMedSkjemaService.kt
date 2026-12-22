package no.nav.pensjon.brev.pdfbygger.assemble

import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.skjema.Skjema
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaFeil
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaPdfService
import no.nav.pensjon.brev.pdfbygger.skjema.sideFor
import no.nav.pensjon.brev.pdfbygger.typst.TypstCompileService
import no.nav.pensjon.brev.pdfbygger.typst.TypstFileWriter

private const val MAX_SKJEMAER = 10

internal class BrevMedSkjemaService(
    private val skjemaPdfService: SkjemaPdfService,
    private val typstCompileService: TypstCompileService,
) {
    sealed interface Resultat {
        data class Ferdig(val respons: PDFCompilationResponse) : Resultat
        data class UgyldigeSkjemaer(val feil: List<SkjemaFeil>) : Resultat
    }

    suspend fun produser(
        skjemaer: List<Skjema>,
        spraak: Markup.Spraak,
        render: (TypstFileWriter, skjematitler: List<String>) -> Unit,
    ): Resultat {
        if (skjemaer.size > MAX_SKJEMAER) {
            return Resultat.UgyldigeSkjemaer(listOf(SkjemaFeil("alle", null, "Et brev kan ha høyst $MAX_SKJEMAER skjemaer")))
        }

        val sider = skjemaer.map { sideFor(it) }
        val pdfer = mutableListOf<ByteArray>()
        val feil = mutableListOf<SkjemaFeil>()
        for ((skjema, side) in skjemaer.zip(sider)) {
            when (val resultat = skjemaPdfService.lagPdf(side, side.modell.verdier(skjema), spraak)) {
                is SkjemaPdfService.Resultat.Ok -> pdfer += resultat.pdf
                is SkjemaPdfService.Resultat.Ugyldig -> feil += resultat.feil
                is SkjemaPdfService.Resultat.Feilet ->
                    return Resultat.Ferdig(PDFCompilationResponse.Failure.Server("Failed to render skjema ${resultat.aarsak}"))
            }
        }
        if (feil.isNotEmpty()) return Resultat.UgyldigeSkjemaer(feil)

        val brev = typstCompileService.createLetter { writer -> render(writer, sider.map { it.titler.getValue(spraak) }) }
        return Resultat.Ferdig(if (pdfer.isEmpty()) brev else leggVed(brev, pdfer))
    }

    private fun leggVed(brev: PDFCompilationResponse, pdfer: List<ByteArray>): PDFCompilationResponse =
        when (brev) {
            is PDFCompilationResponse.Success ->
                PDFCompilationResponse.Success(PDFCompilationOutput(PdfMerger.merge(listOf(brev.pdfCompilationOutput.bytes) + pdfer)))

            is PDFCompilationResponse.Failure -> brev
        }
}
