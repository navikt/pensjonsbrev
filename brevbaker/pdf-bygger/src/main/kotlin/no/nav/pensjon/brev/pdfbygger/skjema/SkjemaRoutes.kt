package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.plugins.BadRequestException
import com.fasterxml.jackson.core.JacksonException
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import no.nav.brev.skjema.SkjemaSpraak

data class SkjemaValidationErrorResponse(val errors: List<ValidationError>)

fun Route.skjemaRoutes(
    registry: SkjemaRegistry,
    renderer: SkjemaRenderer,
    pdfProducer: SkjemaPdfProducer,
    mapper: ObjectMapper,
) {
    route("/skjema") {
        get {
            call.respond(registry.all())
        }

        route("/{skjemaId}") {
            post("/validate") {
                val definition = call.definition(registry) ?: return@post
                val model = call.model(definition, mapper)
                call.respond(SkjemaValidationErrorResponse(SkjemaValidator.validate(definition.spec, model)))
            }

            post("/html") {
                val definition = call.definition(registry) ?: return@post
                val model = call.model(definition, mapper)
                val mode = when (call.request.queryParameters["mode"]) {
                    "fill" -> RenderMode.FILL
                    "display", null -> RenderMode.DISPLAY
                    else -> return@post call.respond(HttpStatusCode.BadRequest, "mode må være fill eller display")
                }
                call.response.header("Content-Security-Policy", "${renderer.contentSecurityPolicy(mode)}; frame-ancestors 'none'")
                call.respondText(renderer.render(definition, model, mode), ContentType.Text.Html)
            }

            post("/pdf") {
                val definition = call.definition(registry) ?: return@post
                val model = call.model(definition, mapper)
                when (val result = pdfProducer.createPdf(definition, model)) {
                    is SkjemaPdfProducer.Result.Ok -> call.respondBytes(result.pdf, ContentType.Application.Pdf)
                    is SkjemaPdfProducer.Result.Invalid -> call.respond(HttpStatusCode.BadRequest, SkjemaValidationErrorResponse(result.errors))
                    is SkjemaPdfProducer.Result.Failure -> {
                        call.application.environment.log.warn("Skjema-PDF feilet: ${result.reason} ${result.details.orEmpty()}")
                        call.respond(HttpStatusCode.InternalServerError, result.reason)
                    }
                }
            }
        }
    }
}

private suspend fun RoutingCall.definition(registry: SkjemaRegistry): SkjemaDefinition? {
    val id = parameters["skjemaId"]
    val type = id?.let { registry.type(it) }
    if (type == null) {
        respond(HttpStatusCode.NotFound, "Fant ikke skjema $id")
        return null
    }
    val spraakParameter = request.queryParameters["spraak"]
    val spraak = if (spraakParameter == null) {
        type.spraak.first()
    } else {
        SkjemaSpraak.entries.firstOrNull { it.name == spraakParameter }
            ?: return null.also { respond(HttpStatusCode.BadRequest, "Ukjent språk $spraakParameter") }
    }
    return registry.get(type.id, spraak)
        ?: null.also { respond(HttpStatusCode.NotFound, "Skjema ${type.id} finnes ikke på språk $spraak") }
}

private suspend fun RoutingCall.model(definition: SkjemaDefinition, mapper: ObjectMapper): JsonNode =
    try {
        definition.normalize(mapper, receive<JsonNode>())
    } catch (e: BadRequestException) {
        throw BadRequestException("Ugyldig modell for skjema ${definition.id}: ${(e.findJackson()?.toSafeError() ?: "ugyldig innhold")}")
    } catch (e: JacksonException) {
        throw BadRequestException("Ugyldig modell for skjema ${definition.id}: ${e.toSafeError()}")
    }

private fun Throwable.findJackson(): JacksonException? = generateSequence(this) { it.cause }.filterIsInstance<JacksonException>().firstOrNull()
