package no.nav.pensjon.brev.routing

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.Routing
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import no.nav.brev.brevbaker.AllTemplates
import no.nav.brev.brevbaker.PDFByggerService
import no.nav.pensjon.brev.api.AutobrevTemplateResource
import no.nav.pensjon.brev.api.RedigerbarTemplateResource
import no.nav.pensjon.brev.api.model.maler.BestillBrevRequest
import no.nav.pensjon.brev.api.model.maler.Brevkode
import no.nav.pensjon.etterlatte.EtterlatteMaler

fun Application.brevRouting(
    authenticationNames: Array<String>?,
    pdfByggerService: PDFByggerService,
    brevProvider: AllTemplates,
    skjemaProxy: SkjemaProxy? = null,
) =
    routing {
        val autobrev = AutobrevTemplateResource("autobrev", brevProvider.hentAutobrevmaler(), pdfByggerService)
        val redigerbareBrev = RedigerbarTemplateResource("redigerbar", brevProvider.hentRedigerbareMaler(), pdfByggerService, brevProvider.hentAlltidValgbareVedlegg())

        route("/templates") {
            templateRoutes(autobrev)
            templateRoutes(redigerbareBrev)
        }

        authenticate(authenticationNames) {
            route("/letter") {
                autobrevRoutes(autobrev)
                redigerbarRoutes(redigerbareBrev)
            }

            route("/v2/letter") {
                autobrevRoutesV2(autobrev)
                redigerbarRoutesV2(redigerbareBrev)
            }

            route("etterlatte") {
                val etterlatteResource = AutobrevTemplateResource(
                    "",
                    EtterlatteMaler.hentAutobrevmaler(),
                    pdfByggerService
                )
                autobrevRoutes(etterlatteResource)

                post<BestillBrevRequest<Brevkode.Automatisk>>("/json/slate") { request ->
                    call.respond(etterlatteResource.renderLetterMarkup(request).let { EtterlatteMaler.somSlate(it) })
                }
            }
            skjemaProxy?.let { skjemaProxyRoutes(it) }

            get("/ping_authorized") {
                val principal = call.authentication.principal<JWTPrincipal>()
                call.respondText("Authorized as: ${principal?.subject}")
            }
        }

        get("/isAlive") {
            call.respondText("Alive!", ContentType.Text.Plain, HttpStatusCode.OK)
        }

        get("/isReady") {
            if (call.application.attributes[OppvarmingKey].ferdig) {
                call.respondText("Ready!", ContentType.Text.Plain, HttpStatusCode.OK)
            } else {
                call.respondText("Varmer opp", ContentType.Text.Plain, HttpStatusCode.ServiceUnavailable)
            }
        }

        swaggerUI(path = "swagger", swaggerFile = "openapi/documentation.yaml")
    }

fun Routing.authenticate(names: Array<String>?, build: Route.() -> Unit) {
    if (names != null) {
        authenticate(*names, optional = false, build = build)
    } else {
        build()
    }
}