package no.nav.pensjon.brev.skribenten.eksterntApi

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import no.nav.pensjon.brev.skribenten.auth.ADGroups
import no.nav.pensjon.brev.skribenten.auth.AUTHENTICATION_REALM_NAME
import no.nav.pensjon.brev.skribenten.auth.PrincipalHasGroup
import no.nav.pensjon.brev.skribenten.auth.PrincipalInContext
import no.nav.pensjon.brev.skribenten.auth.validerTilgangTilSak
import no.nav.pensjon.brev.skribenten.brevredigering.domain.OpprettBrevPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.OrganisasjonsmottakerFeil
import no.nav.pensjon.brev.skribenten.common.Cache
import no.nav.pensjon.brev.skribenten.fagsystem.FagsakService
import no.nav.pensjon.brev.skribenten.model.SaksId
import no.nav.pensjon.brev.skribenten.routes.respondOrganisasjonsmottakerFeil
import no.nav.pensjon.brev.skribenten.services.PdlService
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("ExternalApi")

context(app: Application)
fun Route.externalAPI() =
    authenticate(AUTHENTICATION_REALM_NAME) {
        install(PrincipalInContext)
        install(PrincipalHasGroup) {
            requireOneOf(ADGroups.alleBrukergrupper)
            onRejection { respond(emptyList<String>()) }
        }
        route("/external/api/v1") {
            val externalAPIService: ExternalAPIService by app.dependencies
            val pdlService: PdlService by app.dependencies
            val fagsakService: FagsakService by app.dependencies
            val cache: Cache by app.dependencies

            route("/brev") {
                get {
                    val saksIder = call.queryParameters.getAll("saksId")
                        ?.flatMap { it.split(",") }
                        ?.mapNotNull { it.toLongOrNull() }
                        ?.map { SaksId(it) }
                        ?: return@get call.respond(HttpStatusCode.BadRequest, "Mangler saksId")
                    if (saksIder.any { validerTilgangTilSak(fagsakService, it, pdlService, cache) == null }) {
                        return@get call.respond(HttpStatusCode.NotFound, "Minst én sak ikke funnet")
                    }

                    call.respond(externalAPIService.hentAlleBrevForSaker(saksIder.toSet()))
                }
                post<ExternalAPI.OpprettBrevRequest> { request ->
                    if (validerTilgangTilSak(fagsakService, request.saksId, pdlService, cache) == null) {
                        return@post call.respond(HttpStatusCode.NotFound, "Sak ikke funnet")
                    }
                    externalAPIService.opprettBrev(request).onSuccess {
                        call.respond(HttpStatusCode.Created, ExternalAPI.OpprettetBrev(brevId = it.info.id, sakId = it.info.saksId))
                    }.onError { error ->
                        when (error) {
                            is OpprettBrevPolicy.KanIkkeOppretteBrev.BrevmalKreverVedtaksId ->
                                call.respond(HttpStatusCode.BadRequest, "Brevmal krever vedtaksId: ${error.brevkode}")

                            is OpprettBrevPolicy.KanIkkeOppretteBrev.IkkeTilgangTilEnhet ->
                                call.respond(HttpStatusCode.BadRequest, "Ikke tilgang til enhet: ${error.enhetsId}")

                            is OrganisasjonsmottakerFeil -> call.respondOrganisasjonsmottakerFeil(error)

                            else -> {
                                logger.warn("Feil ved opprettelse av brev: {}", error)
                                call.respond(HttpStatusCode.InternalServerError, "Feil ved opprettelse av brev")
                            }
                        }
                    }
                }
            }
        }
    }
