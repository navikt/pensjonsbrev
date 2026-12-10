package no.nav.pensjon.brev.pdfbygger.assemble

import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.skjema.Skjemabestilling
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest.Spraakkode
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.toSafeError

class SkjemabestillingHandler(
    private val assembler: PdfAssembler,
    private val registry: SkjemaRegistry,
    private val mapper: ObjectMapper,
) {
    data class Sak(val brukerId: String, val saksnummer: String, val spraak: Spraakkode)

    data class InvalidPart(val part: String, val message: String, val path: String? = null)

    data class ErrorResponse(val errors: List<InvalidPart>)

    sealed interface Prepared {
        val attachmentTitles: List<String>

        data object None : Prepared {
            override val attachmentTitles = emptyList<String>()
        }

        class Ready(val pdf: ByteArray, override val attachmentTitles: List<String>) : Prepared

        data class Invalid(val errors: List<InvalidPart>) : Prepared {
            override val attachmentTitles = emptyList<String>()
        }

        data class Failed(val reason: String) : Prepared {
            override val attachmentTitles = emptyList<String>()
        }
    }

    private val reader = mapper.readerFor(Skjemabestilling::class.java)
        .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
        .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)

    suspend fun prepare(json: String?, sak: Sak): Prepared {
        if (json.isNullOrBlank()) return Prepared.None
        val bestilling = try {
            reader.readValue<Skjemabestilling>(json) ?: return Prepared.None
        } catch (e: JsonProcessingException) {
            val error = e.toSafeError()
            return Prepared.Invalid(listOf(InvalidPart("skjemabestilling", "Ugyldig skjemabestilling: ${error.message}", error.path)))
        }
        if (bestilling.foersteside == null && bestilling.skjemaer.isEmpty()) return Prepared.None

        val labeled = buildList {
            bestilling.foersteside?.let {
                add("førsteside" to Part.Foersteside(sak.brukerId, it.tema, it.enhetsnummer, sak.saksnummer, it.tittel, sak.spraak))
            }
            bestilling.skjemaer.forEach { add("skjema ${it.id}" to Part.Skjema(it.id, mapper.valueToTree(it.data))) }
        }
        val parts = labeled.map { it.second }
        return when (val result = assembler.assemble(parts)) {
            is PdfAssembler.Result.Ok -> Prepared.Ready(result.pdf, bestilling.skjemaer.mapNotNull { registry.get(it.id)?.title })
            is PdfAssembler.Result.Invalid -> Prepared.Invalid(
                result.errors.map { InvalidPart(labeled.getOrNull(it.part)?.first ?: "skjemabestilling", it.message, it.path) },
            )
            is PdfAssembler.Result.Failure -> Prepared.Failed(result.reason)
        }
    }

    fun append(letter: PDFCompilationResponse, prepared: Prepared): PDFCompilationResponse {
        if (letter !is PDFCompilationResponse.Success || prepared !is Prepared.Ready) return letter
        return PDFCompilationResponse.Success(PDFCompilationOutput(PdfMerger.merge(listOf(letter.pdfCompilationOutput.bytes, prepared.pdf))))
    }
}
