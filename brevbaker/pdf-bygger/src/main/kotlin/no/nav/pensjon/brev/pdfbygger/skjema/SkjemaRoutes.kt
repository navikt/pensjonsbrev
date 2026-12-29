package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.core.StreamReadConstraints
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import io.ktor.http.HttpStatusCode
import io.ktor.server.plugins.bodylimit.RequestBodyLimit
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.brev.skjema.SkjemaModell
import no.nav.brev.skjema.SkjemaValidationError
import no.nav.pensjon.brev.pdfbygger.skjema.render.RenderMode
import no.nav.pensjon.brev.pdfbygger.skjema.render.SkjemaRenderer

const val MAX_SKJEMA_BODY_BYTES = 5L * 1024 * 1024

val SKJEMA_READ_CONSTRAINTS: StreamReadConstraints = StreamReadConstraints.builder()
    .maxDocumentLength(MAX_SKJEMA_BODY_BYTES)
    .maxNestingDepth(32)
    .maxStringLength(16 * 1024)
    .maxNumberLength(64)
    .maxNameLength(256)
    .build()

data class SkjemaRequest(
    val skjemaId: String,
    val spraak: SkjemaSpraak? = null,
    val modell: JsonNode,
)

data class SkjemaValidationErrorResponse(val errors: List<SkjemaValidationError>)

data class SkjemaHtmlResponse(val html: String)

class SkjemaPdfResponse(val pdf: ByteArray)

fun Route.skjemaRoutes(
    registry: SkjemaRegistry,
    renderer: SkjemaRenderer,
    pdfProducer: SkjemaPdfProducer,
    mapper: ObjectMapper,
) {
    val skjemaMapper = mapper.copy().apply { factory.setStreamReadConstraints(SKJEMA_READ_CONSTRAINTS) }

    suspend fun RoutingCall.withSkjema(handle: suspend (SkjemaDefinition, SkjemaModell) -> Unit) =
        when (val input = readSkjemaInput(receiveText(), registry, skjemaMapper)) {
            is SkjemaInput.Valid -> handle(input.definition, input.model)
            is SkjemaInput.NotFound -> respond(HttpStatusCode.NotFound, input.message)
            is SkjemaInput.BadRequest -> respond(HttpStatusCode.BadRequest, input.message)
        }

    suspend fun RoutingCall.respondHtml(mode: RenderMode) =
        withSkjema { definition, model ->
            respond(SkjemaHtmlResponse(renderer.render(definition, model, mode)))
        }

    route("/skjema") {
        install(RequestBodyLimit) { bodyLimit { MAX_SKJEMA_BODY_BYTES } }

        get {
            call.respond(registry.all())
        }

        post("/validate") {
            call.withSkjema { _, model ->
                call.respond(SkjemaValidationErrorResponse(model.validate()))
            }
        }

        post("/html/fill") { call.respondHtml(RenderMode.FILL) }

        post("/html/display") { call.respondHtml(RenderMode.DISPLAY) }

        post("/pdf") {
            call.withSkjema { definition, model ->
                when (val result = pdfProducer.createPdf(definition, model)) {
                    is SkjemaPdfProducer.Result.Ok -> call.respond(SkjemaPdfResponse(result.pdf))
                    is SkjemaPdfProducer.Result.Invalid ->
                        call.respond(HttpStatusCode.BadRequest, SkjemaValidationErrorResponse(result.errors))
                    is SkjemaPdfProducer.Result.Failure -> {
                        call.application.environment.log.warn("Skjema-PDF feilet: ${result.reason} ${result.details.orEmpty()}")
                        call.respond(HttpStatusCode.InternalServerError, result.reason)
                    }
                }
            }
        }
    }
}

internal sealed interface SkjemaInput {
    data class Valid(val definition: SkjemaDefinition, val model: SkjemaModell) : SkjemaInput
    data class NotFound(val message: String) : SkjemaInput
    data class BadRequest(val message: String) : SkjemaInput
}

internal fun readSkjemaInput(body: String, registry: SkjemaRegistry, mapper: ObjectMapper): SkjemaInput {
    val request = readJson({ mapper.readValue<SkjemaRequest>(body) }) { error ->
        return SkjemaInput.BadRequest("Ugyldig forespørsel: $error")
    }
    val type = registry.type(request.skjemaId)
        ?: return SkjemaInput.NotFound("Fant ikke skjema ${request.skjemaId}")
    val spraak = request.spraak ?: type.spraak.first()
    val definition = registry.get(type.id, spraak)
        ?: return SkjemaInput.NotFound("Skjema ${type.id} finnes ikke på språk $spraak")
    val model = readJson({ definition.read(mapper, request.modell) }) { error ->
        return SkjemaInput.BadRequest("Ugyldig modell for skjema ${definition.id}: $error")
    }
    return SkjemaInput.Valid(definition, model)
}

private inline fun <T> readJson(read: () -> T, onError: (SafeJacksonError) -> Nothing): T =
    try {
        read()
    } catch (e: JacksonException) {
        onError(e.toSafeError())
    }
