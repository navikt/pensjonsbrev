package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.bodylimit.RequestBodyLimit
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import no.nav.brev.brevbaker.markup.Markup

private const val MAX_BODY_BYTES = 1024L * 1024

internal fun Route.skjemaRoutes(pdfService: SkjemaPdfService) {
    route("/skjema/{type}") {
        install(RequestBodyLimit) { bodyLimit { MAX_BODY_BYTES } }

        post("/editor") { call.respondHtml { mal, verdier, spraak -> Skjemarenderer.render(mal, verdier, spraak, Visningsmodus.EDITOR) } }
        post("/visning") { call.respondHtml(pdfService::lagVisning) }
        post("/valider") { call.respondPdfResult(pdfService) { call.respond(SkjemaFeilrespons(emptyList())) } }
        post("/pdf") { call.respondPdfResult(pdfService) { call.respondBytes(it, ContentType.Application.Pdf) } }
    }
}

private suspend fun RoutingCall.respondHtml(lagHtml: suspend (Skjemamal<*>, Map<String, String>, Markup.Spraak) -> String) =
    withSkjema { mal, verdier, spraak ->
        if (mal.stoetter(spraak)) {
            respondText(lagHtml(mal, verdier, spraak), ContentType.Text.Html)
        } else {
            respondUgyldigSkjema(listOf(mal.stoetterIkke(spraak)))
        }
    }

private suspend fun RoutingCall.respondPdfResult(pdfService: SkjemaPdfService, respondOk: suspend (ByteArray) -> Unit) =
    withSkjema { mal, verdier, spraak ->
        when (val resultat = pdfService.lagPdf(mal, verdier, spraak)) {
            is SkjemaPdfService.Resultat.Ok -> respondOk(resultat.pdf)
            is SkjemaPdfService.Resultat.Ugyldig -> respondUgyldigSkjema(resultat.feil)
            is SkjemaPdfService.Resultat.Feilet -> {
                application.log.error("Failed to render skjema ${resultat.aarsak}")
                respond(HttpStatusCode.InternalServerError, "Kunne ikke lage PDF av skjemaet")
            }
        }
    }

private suspend fun RoutingCall.withSkjema(handle: suspend (Skjemamal<*>, Map<String, String>, Markup.Spraak) -> Unit) {
    val mal = skjemamaler.find { it.type == pathParameters["type"] }
        ?: return respond(HttpStatusCode.NotFound, "Ukjent skjema")
    val spraak = queryParameters["spraak"]?.let { navn ->
        Markup.Spraak.entries.find { it.name == navn } ?: throw BadRequestException("Ugyldig spraak")
    } ?: Markup.Spraak.BOKMAL
    val json = receive<JsonNode>() as? ObjectNode ?: throw BadRequestException("Forventet et JSON-objekt")
    handle(mal, mal.verdier(json), spraak)
}

internal suspend fun ApplicationCall.respondUgyldigSkjema(feil: List<SkjemaFeil>) =
    respond(HttpStatusCode.UnprocessableEntity, SkjemaFeilrespons(feil))
