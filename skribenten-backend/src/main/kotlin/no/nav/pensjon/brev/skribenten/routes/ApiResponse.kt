package no.nav.pensjon.brev.skribenten.routes

import io.ktor.http.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import no.nav.brev.BrevExceptionDto
import no.nav.pensjon.brev.skribenten.brevredigering.domain.*
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.observability.BrevoppdateringObservability.Companion.fase
import no.nav.pensjon.brev.skribenten.observability.BrevoppdateringObservability.Fase
import no.nav.pensjon.brev.skribenten.services.Dto2ApiService
import org.slf4j.Logger
import org.slf4j.LoggerFactory

@JvmName("apiRespondBrevredigering")
suspend inline fun RoutingContext.apiRespond(
    dto2ApiService: Dto2ApiService,
    outcome: Outcome<Dto.Brevredigering, BrevredigeringError>?,
    successStatus: HttpStatusCode = HttpStatusCode.OK,
) {
    respondOutcome(dto2ApiService, outcome) { brevredigering ->
        val response = fase(Fase.API) { dto2ApiService.toApi(brevredigering) }
        fase(Fase.RESPONS) { respond(status = successStatus, response) }
    }
}

suspend inline fun RoutingContext.apiRespondV2(
    dto2ApiService: Dto2ApiService,
    outcome: Outcome<Dto.Brevredigering, BrevredigeringError>?,
    successStatus: HttpStatusCode = HttpStatusCode.OK,
) {
    respondOutcome(dto2ApiService, outcome) { brevredigering ->
        respond(status = successStatus, dto2ApiService.toApiV2(brevredigering))
    }
}

@JvmName("apiRespondBrevInfo")
suspend inline fun RoutingContext.apiRespond(
    dto2ApiService: Dto2ApiService,
    outcome: Outcome<Dto.BrevInfo, BrevredigeringError>?,
    successStatus: HttpStatusCode = HttpStatusCode.OK,
) {
    respondOutcome(dto2ApiService, outcome) { brevInfo ->
        respond(status = successStatus, dto2ApiService.toApi(brevInfo))
    }
}

@JvmName("apiRespondHentDocumentResult")
suspend inline fun RoutingContext.apiRespond(
    dto2ApiService: Dto2ApiService,
    outcome: Outcome<Dto.HentDocumentResult, BrevredigeringError>?,
    successStatus: HttpStatusCode = HttpStatusCode.OK,
) {
    respondOutcome(dto2ApiService, outcome) {
        respond(status = successStatus, dto2ApiService.toApi(it))
    }
}

@JvmName("apiRespondReservasjon")
suspend inline fun RoutingContext.apiRespond(
    dto2ApiService: Dto2ApiService,
    outcome: Outcome<Reservasjon, BrevredigeringError>?,
    successStatus: HttpStatusCode = HttpStatusCode.OK,
) {
    respondOutcome(dto2ApiService, outcome) {
        respond(status = successStatus, dto2ApiService.toApi(it))
    }
}

@JvmName("apiRespondSendBrevResult")
suspend inline fun RoutingContext.apiRespond(
    dto2ApiService: Dto2ApiService,
    outcome: Outcome<Dto.SendBrevResult, BrevredigeringError>?,
    successStatus: HttpStatusCode = HttpStatusCode.OK,
) {
    respondOutcome(dto2ApiService, outcome) {
        respond(status = successStatus, dto2ApiService.toApi(it))
    }
}

@JvmName("apiRespondNoContent")
suspend inline fun RoutingContext.apiRespond(
    dto2ApiService: Dto2ApiService,
    outcome: Outcome<Unit, BrevredigeringError>?
) {
    respondOutcome(dto2ApiService, outcome) {
        respond(HttpStatusCode.NoContent)
    }
}

val apiRespondLogger: Logger = LoggerFactory.getLogger("ApiResponse")

suspend inline fun <T> RoutingContext.respondSuccess(
    outcome: Outcome.Success<T>?,
    successResponse: suspend RoutingCall.(T) -> Unit,
) {
    when (outcome) {
        is Outcome.Success -> call.successResponse(outcome.value)
        null -> call.respond(HttpStatusCode.NotFound)
    }
}

suspend inline fun <T> RoutingContext.respondOutcome(
    dto2ApiService: Dto2ApiService,
    outcome: Outcome<T, BrevredigeringError>?,
    successResponse: suspend RoutingCall.(T) -> Unit
) {
    when (outcome) {
        is Outcome.Success -> call.successResponse(outcome.value)

        is Outcome.Failure -> {
            apiRespondLogger.info("Outcome failure: $outcome")

            when (outcome.error) {
                is BrevreservasjonPolicy.ReservertAvAnnen ->
                    call.respond(HttpStatusCode.Locked, dto2ApiService.toApi(outcome.error.eksisterende))

                is RedigerBrevPolicy.KanIkkeRedigere.ArkivertBrev ->
                    call.respond(HttpStatusCode.Conflict, "Brev er arkivert med journalpostId: ${outcome.error.journalpostId}")

                // TODO: Muligens burde dette være internal server error siden det burde indikere at koden ikke forsøkte å reserver eller at feil fra reservasjon ble ignorert
                is RedigerBrevPolicy.KanIkkeRedigere.IkkeReservert ->
                    call.respond(HttpStatusCode.Conflict, "Brev er ikke reservert for redigering av deg")

                is SlettBrevPolicy.KanIkkeSlette.ArkivertBrev ->
                    call.respond(
                        HttpStatusCode.Conflict,
                        "Dette brevet er arkivert (journalpostId: ${outcome.error.journalpostId}), men består i Skribenten fordi vi ikke klarte å sende brevet. For å fjerne dette brevet fra skribenten så må du forsøke å sende brevet på nytt."
                    )

                is RedigerBrevPolicy.KanIkkeRedigere.LaastBrev ->
                    call.respond(HttpStatusCode.Locked, "Brev er låst for redigering")

                is BrevmalFinnesIkke ->
                    call.respond(HttpStatusCode.BadRequest, "Brevmal finnes ikke: ${outcome.error.brevkode.kode()}")

                is OrganisasjonsmottakerFeil -> call.respondOrganisasjonsmottakerFeil(outcome.error)

                is UgyldigModelspesifikasjon ->
                    call.respond(
                        status = HttpStatusCode.InternalServerError,
                        message = "Ugyldig modellspesifikasjon for brevmal ${outcome.error.brevkode.kode()}"
                    )

                is OpprettBrevPolicy.KanIkkeOppretteBrev.BrevmalKreverVedtaksId ->
                    call.respond(HttpStatusCode.BadRequest, "Brevmal krever vedtaksId: ${outcome.error.brevkode.kode()}")

                is OpprettBrevPolicy.KanIkkeOppretteBrev.IkkeTilgangTilEnhet ->
                    call.respond(HttpStatusCode.BadRequest, "Ikke tilgang til enhet: ${outcome.error.enhetsId}")

                is FerdigRedigertPolicy.IkkeFerdigRedigert.FritekstFelterUredigert ->
                    call.respond(
                        status = HttpStatusCode.UnprocessableEntity,
                        message = BrevExceptionDto(
                            tittel = "Brev ikke klart",
                            melding = "Brevet inneholder fritekst-felter som ikke er endret. Det gjelder følgende felt: " +
                                outcome.error.ikkeredigerteFritekstfelter.joinToString(", ") { field ->
                                    val makslengde = 20
                                    val tekst = field.let { if (it.length > makslengde) it.take(makslengde) + "..." else it }
                                    "\"$tekst\""
                                }
                        )
                    )

                is FerdigRedigertPolicy.IkkeFerdigRedigert.DuplikatAvsnittUhaandtert ->
                    call.respond(
                        status = HttpStatusCode.UnprocessableEntity,
                        message = BrevExceptionDto(tittel = "Brev ikke klart", melding = "Brevet inneholder potensielt duplikate avsnitt som ikke er håndtert")
                    )

                is FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart ->
                    call.respond(
                        status = HttpStatusCode.UnprocessableEntity,
                        message = BrevExceptionDto(
                            tittel = "Brev ikke klart",
                            melding = "Brevet har tekstvalg som ikke er besvart: " +
                                outcome.error.tekstvalg.joinToString(", ") { "\"${it.verdi}\"" }
                        )
                    )

                is AttesterBrevPolicy.KanIkkeAttestere.HarIkkeAttestantrolle ->
                    call.respond(HttpStatusCode.Forbidden, "Bruker ${outcome.error.navIdent} har ikke attestantrolle")

                is AttesterBrevPolicy.KanIkkeAttestere.KanIkkeAttestereInformasjonsbrev ->
                    call.respond(HttpStatusCode.BadRequest, "Kan ikke attestere informasjonsbrev ${outcome.error.brevId}")

                is AttesterBrevPolicy.KanIkkeAttestere.KanIkkeAttestereEgetBrev ->
                    call.respond(HttpStatusCode.Forbidden, "Bruker ${outcome.error.navIdent} kan ikke attestere sitt eget brev ${outcome.error.brevId}")

                is AttesterBrevPolicy.KanIkkeAttestere.AlleredeAttestertAvAnnen ->
                    call.respond(HttpStatusCode.Conflict, "Brev ${outcome.error.brevId} er allerede attestert av ${outcome.error.attestertAv}")

                is SendBrevPolicy.KanIkkeSende.IkkeLaastForRedigering ->
                    call.respond(
                        status = HttpStatusCode.UnprocessableEntity,
                        message = BrevExceptionDto(tittel = "Brev ikke klart til sending", melding = "Brev ${outcome.error.brevId} må være markert som klar til sending")
                    )

                is SendBrevPolicy.KanIkkeSende.DocumentIkkeForGjeldendeRedigertBrev ->
                    call.respond(
                        status = HttpStatusCode.Conflict,
                        message = BrevExceptionDto(tittel = "Nyere versjon finnes", melding = "Det finnes en nyere versjon av brevet enn den som er generert til PDF")
                    )

                is SendBrevPolicy.KanIkkeSende.DokumentrevisjonEndret ->
                    call.respond(
                        status = HttpStatusCode.Conflict,
                        message = BrevExceptionDto(
                            tittel = "Brevet er endret",
                            melding = "Brevet er endret etter at du åpnet forhåndsvisningen. Kontroller forhåndsvisningen og prøv igjen."
                        )
                    )

                is SendBrevPolicy.KanIkkeSende.VedtaksbrevIkkeAttestert ->
                    call.respond(
                        status = HttpStatusCode.UnprocessableEntity,
                        message = BrevExceptionDto(tittel = "Brev ikke klart til sending", melding = "Vedtaksbrev ${outcome.error.brevId} er ikke attestert")
                    )

                is IngenFoersteside -> call.respond(
                    status = HttpStatusCode.InternalServerError,
                    message = "Klarte ikke generere førsteside for ${outcome.error.brevId}"
                )

                is VedleggFinnesIkkeIMal -> call.respond(
                    status = HttpStatusCode.Conflict,
                    message = BrevExceptionDto(
                        tittel = "Vedlegget finnes ikke lenger",
                        melding = "Vedlegget du redigerer er ikke lenger en del av brevet. Last inn siden på nytt."
                    )
                )
            }
        }

        null -> call.respond(HttpStatusCode.NotFound, "Fant ikke brev")
    }
}