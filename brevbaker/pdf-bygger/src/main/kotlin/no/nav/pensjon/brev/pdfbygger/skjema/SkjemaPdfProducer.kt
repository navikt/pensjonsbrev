package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.SkjemaModell
import no.nav.brev.skjema.SkjemaValidationError
import no.nav.pensjon.brev.pdfbygger.skjema.render.RenderMode
import no.nav.pensjon.brev.pdfbygger.skjema.render.SkjemaRenderer

class SkjemaPdfProducer(
    private val renderer: SkjemaRenderer,
    private val weasyPrintService: WeasyPrintService,
) {
    sealed interface Result {
        class Ok(val pdf: ByteArray) : Result
        data class Invalid(val errors: List<SkjemaValidationError>) : Result
        data class Failure(val reason: String, val details: String?) : Result
    }

    suspend fun createPdf(definition: SkjemaDefinition, model: SkjemaModell): Result {
        val errors = model.validate()
        if (errors.isNotEmpty()) return Result.Invalid(errors)
        return when (val result = weasyPrintService.createPdf(renderer.render(definition, model, RenderMode.DISPLAY))) {
            is PdfResult.Ok -> Result.Ok(result.pdf)
            is PdfResult.Overflow -> Result.Invalid(result.paths.map { SkjemaValidationError(it, OVERFLOW_MESSAGE) })
            is PdfResult.Failure -> Result.Failure(result.reason, result.details)
        }
    }

    companion object {
        const val OVERFLOW_MESSAGE = "Teksten får ikke plass i feltet"
    }
}
