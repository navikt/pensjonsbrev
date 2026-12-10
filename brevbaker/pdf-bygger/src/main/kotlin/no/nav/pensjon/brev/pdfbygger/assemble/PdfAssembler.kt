package no.nav.pensjon.brev.pdfbygger.assemble

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import no.nav.pensjon.brev.pdfbygger.foersteside.FoerstesideSource
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaDefinition
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaPdfProducer
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaValidator
import no.nav.pensjon.brev.pdfbygger.skjema.toSafeError
import org.apache.pdfbox.Loader
import java.io.IOException

private const val STANDARD_NETS_POSTBOKS = "1400"

class PdfAssembler(
    private val registry: SkjemaRegistry,
    private val skjemaPdfProducer: SkjemaPdfProducer,
    private val foerstesideSource: FoerstesideSource,
    private val mapper: ObjectMapper,
) {
    sealed interface Result {
        class Ok(val pdf: ByteArray) : Result
        data class Invalid(val errors: List<PartError>) : Result
        data class Failure(val reason: String) : Result
    }

    private sealed interface PreparedPart {
        data class Foersteside(val bestilling: Part.Foersteside) : PreparedPart
        data class Skjema(val definition: SkjemaDefinition<*>, val model: JsonNode) : PreparedPart
        class Pdf(val pdf: ByteArray) : PreparedPart
    }

    suspend fun assemble(parts: List<Part>): Result {
        val errors = mutableListOf<PartError>()
        val prepared = prepareAll(parts, errors)
        if (errors.isNotEmpty()) return Result.Invalid(errors)

        val skjema = prepared.filterIsInstance<PreparedPart.Skjema>().map { it.definition }
        val pdfs = prepared.mapIndexed { index, part ->
            when (part) {
                is PreparedPart.Pdf -> part.pdf
                is PreparedPart.Foersteside -> foerstesideSource.createFoersteside(foerstesideRequest(part.bestilling, skjema))
                is PreparedPart.Skjema -> when (val result = skjemaPdfProducer.createPdf(part.definition, part.model)) {
                    is SkjemaPdfProducer.Result.Ok -> result.pdf
                    is SkjemaPdfProducer.Result.Invalid -> return Result.Invalid(result.errors.map { PartError(index, it.message, it.path) })
                    is SkjemaPdfProducer.Result.Failure -> return Result.Failure("Skjema ${part.definition.id}: ${result.reason} ${result.details.orEmpty()}")
                }
            }
        }
        return Result.Ok(PdfMerger.merge(pdfs))
    }

    private fun prepareAll(parts: List<Part>, errors: MutableList<PartError>): List<PreparedPart> {
        if (parts.isEmpty()) errors += PartError(-1, "Forespørselen må ha minst én del")
        if (parts.count { it is Part.Foersteside } > 1) errors += PartError(-1, "Maks én forside per forsendelse")
        return parts.mapIndexedNotNull { index, part -> prepare(index, part, errors) }
    }

    private fun prepare(index: Int, part: Part, errors: MutableList<PartError>): PreparedPart? =
        when (part) {
            is Part.Foersteside -> PreparedPart.Foersteside(part)
            is Part.Pdf -> if (isPdf(part.pdf)) PreparedPart.Pdf(part.pdf) else null.also { errors += PartError(index, "Ugyldig PDF") }
            is Part.Skjema -> {
                val definition = registry.get(part.id)
                if (definition == null) {
                    errors += PartError(index, "Ukjent skjema ${part.id}")
                    null
                } else {
                    try {
                        val model = definition.normalize(mapper, part.model)
                        val validationErrors = SkjemaValidator.validate(definition.spec, model)
                        errors += validationErrors.map { PartError(index, it.message, it.path) }
                        PreparedPart.Skjema(definition, model)
                    } catch (e: JacksonException) {
                        val error = e.toSafeError()
                        errors += PartError(index, "Ugyldig modell for skjema ${part.id}: ${error.message}", error.path)
                        null
                    }
                }
            }
        }

    private fun isPdf(bytes: ByteArray): Boolean =
        try {
            Loader.loadPDF(bytes).use { it.numberOfPages > 0 }
        } catch (_: IOException) {
            false
        }

    private fun foerstesideRequest(bestilling: Part.Foersteside, skjema: List<SkjemaDefinition<*>>) =
        GenererFoerstesideRequest(
            spraakkode = bestilling.spraak,
            netsPostboks = STANDARD_NETS_POSTBOKS,
            bruker = GenererFoerstesideRequest.Bruker(bestilling.brukerId),
            tema = bestilling.tema,
            arkivtittel = bestilling.title,
            vedleggsliste = emptyList(),
            navSkjemaId = skjema.firstNotNullOfOrNull { it.navSkjemaId },
            overskriftstittel = bestilling.title,
            dokumentlisteFoersteside = skjema.map { it.title }.ifEmpty { listOf(bestilling.title) },
            foerstesidetype = GenererFoerstesideRequest.Foerstesidetype.SKJEMA,
            enhetsnummer = bestilling.enhetsnummer,
            arkivsak = GenererFoerstesideRequest.Arkivsak(bestilling.saksnummer),
        )
}
