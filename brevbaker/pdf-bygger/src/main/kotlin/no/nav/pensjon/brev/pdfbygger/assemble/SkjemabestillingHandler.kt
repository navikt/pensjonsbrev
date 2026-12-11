package no.nav.pensjon.brev.pdfbygger.assemble

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.skjema.Skjemabestilling
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.foersteside.FoerstesideSource
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest.Spraakkode
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaDefinition
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaPdfProducer
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaValidator
import no.nav.pensjon.brev.pdfbygger.skjema.toSafeError

private const val STANDARD_NETS_POSTBOKS = "1400"
private const val BESTILLING = "skjemabestilling"

class SkjemabestillingHandler(
    private val registry: SkjemaRegistry,
    private val skjemaPdfProducer: SkjemaPdfProducer,
    private val foerstesideSource: FoerstesideSource,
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

    private class ValidSkjema(val definition: SkjemaDefinition, val model: JsonNode)

    private val reader = mapper.readerFor(Skjemabestilling::class.java)
        .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
        .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)

    suspend fun prepare(skjemabestilling: Any?, sak: Sak): Prepared {
        if (skjemabestilling == null) return Prepared.None
        val bestilling = try {
            reader.readValue<Skjemabestilling>(mapper.valueToTree<JsonNode>(skjemabestilling)) ?: return Prepared.None
        } catch (e: JacksonException) {
            val error = e.toSafeError()
            return Prepared.Invalid(listOf(InvalidPart(BESTILLING, "Ugyldig skjemabestilling: ${error.message}", error.path)))
        }
        if (bestilling.foersteside == null && bestilling.skjemaer.isEmpty()) return Prepared.None

        val errors = mutableListOf<InvalidPart>()
        val skjemaer = bestilling.skjemaer.mapNotNull { validate(it, errors) }
        if (errors.isNotEmpty()) return Prepared.Invalid(errors)

        val pdfs = buildList {
            bestilling.foersteside?.let { add(foerstesideSource.createFoersteside(foerstesideRequest(it, sak, skjemaer.map { s -> s.definition }))) }
            for (skjema in skjemaer) {
                when (val result = skjemaPdfProducer.createPdf(skjema.definition, skjema.model)) {
                    is SkjemaPdfProducer.Result.Ok -> add(result.pdf)
                    is SkjemaPdfProducer.Result.Invalid ->
                        return Prepared.Invalid(result.errors.map { InvalidPart(part(skjema.definition.id), it.message, it.path) })
                    is SkjemaPdfProducer.Result.Failure ->
                        return Prepared.Failed("Skjema ${skjema.definition.id}: ${result.reason} ${result.details.orEmpty()}")
                }
            }
        }
        return Prepared.Ready(PdfMerger.merge(pdfs), skjemaer.map { it.definition.title })
    }

    fun append(letter: PDFCompilationResponse, prepared: Prepared): PDFCompilationResponse {
        if (letter !is PDFCompilationResponse.Success || prepared !is Prepared.Ready) return letter
        return PDFCompilationResponse.Success(PDFCompilationOutput(PdfMerger.merge(listOf(letter.pdfCompilationOutput.bytes, prepared.pdf))))
    }

    private fun validate(skjema: Skjemabestilling.Skjema, errors: MutableList<InvalidPart>): ValidSkjema? {
        val definition = registry.get(skjema.id)
        if (definition == null) {
            errors += InvalidPart(part(skjema.id), "Ukjent skjema")
            return null
        }
        return try {
            val model = definition.normalize(mapper, mapper.valueToTree(skjema.data))
            errors += SkjemaValidator.validate(definition.spec, model).map { InvalidPart(part(skjema.id), it.message, it.path) }
            ValidSkjema(definition, model)
        } catch (e: JacksonException) {
            val error = e.toSafeError()
            errors += InvalidPart(part(skjema.id), "Ugyldig modell: ${error.message}", error.path)
            null
        }
    }

    private fun part(id: String) = "skjema $id"

    private fun foerstesideRequest(foersteside: Skjemabestilling.Foersteside, sak: Sak, skjema: List<SkjemaDefinition>) =
        GenererFoerstesideRequest(
            spraakkode = sak.spraak,
            netsPostboks = STANDARD_NETS_POSTBOKS,
            bruker = GenererFoerstesideRequest.Bruker(sak.brukerId),
            tema = foersteside.tema,
            arkivtittel = foersteside.tittel,
            vedleggsliste = emptyList(),
            navSkjemaId = null,
            overskriftstittel = foersteside.tittel,
            dokumentlisteFoersteside = skjema.map { it.title }.ifEmpty { listOf(foersteside.tittel) },
            foerstesidetype = GenererFoerstesideRequest.Foerstesidetype.SKJEMA,
            enhetsnummer = foersteside.enhetsnummer,
            arkivsak = GenererFoerstesideRequest.Arkivsak(sak.saksnummer),
        )
}
