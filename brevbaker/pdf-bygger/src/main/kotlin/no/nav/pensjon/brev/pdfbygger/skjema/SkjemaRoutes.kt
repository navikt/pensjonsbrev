package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.plugins.BadRequestException
import com.fasterxml.jackson.core.JacksonException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse

data class SkjemaValideringsfeilResponse(val feil: List<Valideringsfeil>)

fun Route.skjemaRoutes(
    registry: SkjemaRegistry,
    renderer: SkjemaRenderer,
    weasyPrintService: WeasyPrintService,
    mapper: ObjectMapper,
) {
    route("/skjema") {
        get {
            call.respond(registry.alle())
        }

        route("/{skjemaId}") {
            post("/html") {
                val definisjon = call.definisjon(registry) ?: return@post
                val modell = call.modell(definisjon, mapper)
                val visning = when (call.request.queryParameters["mode"]) {
                    "fill" -> Visning.FILL
                    "display", null -> Visning.DISPLAY
                    else -> return@post call.respond(HttpStatusCode.BadRequest, "mode må være fill eller display")
                }
                call.respondText(renderer.render(definisjon, modell, visning), ContentType.Text.Html)
            }

            post("/pdf") {
                val definisjon = call.definisjon(registry) ?: return@post
                val modell = call.modell(definisjon, mapper)
                val feil = SkjemaValidator.valider(definisjon.spec, modell)
                if (feil.isNotEmpty()) {
                    return@post call.respond(HttpStatusCode.BadRequest, SkjemaValideringsfeilResponse(feil))
                }
                when (val resultat = weasyPrintService.lagPdf(renderer.render(definisjon, modell, Visning.DISPLAY))) {
                    is PDFCompilationResponse.Success -> call.respondBytes(resultat.pdfCompilationOutput.bytes, ContentType.Application.Pdf)
                    is PDFCompilationResponse.Failure.Client -> {
                        call.application.environment.log.warn("Skjema-PDF feilet: ${resultat.error}")
                        call.respond(HttpStatusCode.InternalServerError, resultat)
                    }
                    is PDFCompilationResponse.Failure.Server -> call.respond(HttpStatusCode.InternalServerError, resultat)
                }
            }
        }
    }
}

private suspend fun RoutingCall.definisjon(registry: SkjemaRegistry): SkjemaDefinisjon<*>? {
    val id = parameters["skjemaId"]
    val definisjon = id?.let { registry.hent(it) }
    if (definisjon == null) respond(HttpStatusCode.NotFound, "Fant ikke skjema $id")
    return definisjon
}

private suspend fun RoutingCall.modell(definisjon: SkjemaDefinisjon<*>, mapper: ObjectMapper): JsonNode =
    try {
        definisjon.normaliser(mapper, receive<JsonNode>())
    } catch (e: JacksonException) {
        throw BadRequestException("Ugyldig modell for skjema ${definisjon.id}", e)
    }
