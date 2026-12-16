package no.nav.pensjon.brev.pdfbygger.assemble

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import no.nav.brev.brevbaker.pdfbygger.api.Foersteside
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.brevbaker.pdfbygger.api.Skjemabestilling
import no.nav.brev.skjema.SkjemaSpraak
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

class SkjemabestillingHandler(
    private val registry: SkjemaRegistry,
    private val skjemaPdfProducer: SkjemaPdfProducer,
    private val foerstesideSource: FoerstesideSource,
    private val mapper: ObjectMapper,
) {
    data class InvalidPart(val part: String, val message: String, val path: String? = null)

    data class ErrorResponse(val errors: List<InvalidPart>)

    sealed interface Prepared {
        val attachmentTitles: List<String>

        data object None : Prepared {
            override val attachmentTitles = emptyList<String>()
        }

        class Ready(val pdfs: List<ByteArray>, override val attachmentTitles: List<String>) : Prepared

        data class Invalid(val errors: List<InvalidPart>) : Prepared {
            override val attachmentTitles = emptyList<String>()
        }

        data class Failed(val reason: String) : Prepared {
            override val attachmentTitles = emptyList<String>()
        }
    }

    private class ValidSkjema(val definition: SkjemaDefinition, val model: JsonNode)

    suspend fun prepare(skjemaer: List<Skjemabestilling>, foersteside: Foersteside?, spraak: SkjemaSpraak): Prepared {
        if (skjemaer.isEmpty() && foersteside == null) return Prepared.None

        val errors = mutableListOf<InvalidPart>()
        val gyldige = skjemaer.mapNotNull { validate(it, spraak, errors) }
        if (errors.isNotEmpty()) return Prepared.Invalid(errors)

        val pdfs = buildList {
            for (skjema in gyldige) {
                when (val result = skjemaPdfProducer.createPdf(skjema.definition, skjema.model)) {
                    is SkjemaPdfProducer.Result.Ok -> add(result.pdf)
                    is SkjemaPdfProducer.Result.Invalid ->
                        return Prepared.Invalid(result.errors.map { InvalidPart(part(skjema.definition.id), it.message, it.path) })
                    is SkjemaPdfProducer.Result.Failure ->
                        return Prepared.Failed("Skjema ${skjema.definition.id}: ${result.reason} ${result.details.orEmpty()}")
                }
            }
            foersteside?.let { add(foerstesideSource.createFoersteside(foerstesideRequest(it, spraak, gyldige.map { s -> s.definition.title }))) }
        }
        return Prepared.Ready(pdfs, gyldige.map { it.definition.title })
    }

    fun append(letter: PDFCompilationResponse, prepared: Prepared): PDFCompilationResponse {
        if (letter !is PDFCompilationResponse.Success || prepared !is Prepared.Ready) return letter
        return PDFCompilationResponse.Success(PDFCompilationOutput(PdfMerger.merge(listOf(letter.pdfCompilationOutput.bytes) + prepared.pdfs)))
    }

    private fun validate(skjema: Skjemabestilling, spraak: SkjemaSpraak, errors: MutableList<InvalidPart>): ValidSkjema? {
        val type = registry.type(skjema.id)
        if (type == null) {
            errors += InvalidPart(part(skjema.id), "Ukjent skjema")
            return null
        }
        val definition = registry.get(skjema.id, spraak)
        if (definition == null) {
            errors += InvalidPart(part(skjema.id), "Skjemaet støtter ikke språk $spraak")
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
        } catch (e: IllegalArgumentException) {
            errors += InvalidPart(part(skjema.id), "Ugyldig modell")
            null
        }
    }

    private fun part(id: String) = "skjema $id"

    private fun foerstesideRequest(foersteside: Foersteside, spraak: SkjemaSpraak, skjemaTitler: List<String>) =
        GenererFoerstesideRequest(
            spraakkode = spraak.spraakkode,
            netsPostboks = STANDARD_NETS_POSTBOKS,
            bruker = GenererFoerstesideRequest.Bruker(foersteside.brukerId),
            tema = foersteside.tema,
            arkivtittel = foersteside.tittel,
            vedleggsliste = emptyList(),
            navSkjemaId = null,
            overskriftstittel = foersteside.tittel,
            dokumentlisteFoersteside = skjemaTitler.ifEmpty { listOf(seBrevForDetaljer(spraak)) },
            foerstesidetype = GenererFoerstesideRequest.Foerstesidetype.SKJEMA,
            enhetsnummer = foersteside.enhetsnummer,
            arkivsak = GenererFoerstesideRequest.Arkivsak(foersteside.saksnummer),
        )

    companion object {
        fun seBrevForDetaljer(spraak: SkjemaSpraak) = when (spraak) {
            SkjemaSpraak.BOKMAL -> "Se brev for detaljer"
            SkjemaSpraak.NYNORSK -> "Sjå brev for detaljar"
            SkjemaSpraak.ENGELSK -> "See letter for details"
        }
    }
}

private val SkjemaSpraak.spraakkode: Spraakkode
    get() = when (this) {
        SkjemaSpraak.BOKMAL -> Spraakkode.NB
        SkjemaSpraak.NYNORSK -> Spraakkode.NN
        SkjemaSpraak.ENGELSK -> Spraakkode.EN
    }
