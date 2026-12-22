package no.nav.pensjon.brev.skribenten.routes

import io.ktor.http.*
import io.ktor.server.application.Application
import io.ktor.server.plugins.*
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*
import no.nav.pensjon.brev.skribenten.auth.SakKey
import no.nav.pensjon.brev.skribenten.brevredigering.application.attestering.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.livssyklus.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.oppslag.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.p1.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.pdf.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.redigering.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.redigering.fletting.HentBrevFlettHandler
import no.nav.pensjon.brev.skribenten.brevredigering.application.reservasjon.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.vedlegg.*
import no.nav.pensjon.brev.skribenten.vedlegg.P1RedigerbarDto
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MarkupVersjon
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertBrev
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertVedlegg
import no.nav.pensjon.brev.skribenten.common.asSuccess
import no.nav.pensjon.brev.skribenten.fagsystem.Fagsak
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.SpraakKode
import no.nav.pensjon.brev.skribenten.letter.Edit
import no.nav.pensjon.brev.skribenten.model.Api
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.toDto
import no.nav.pensjon.brev.skribenten.observability.BrevoppdateringObservability
import no.nav.pensjon.brev.skribenten.observability.BrevoppdateringObservability.Companion.fase
import no.nav.pensjon.brev.skribenten.observability.BrevoppdateringObservability.Fase
import no.nav.pensjon.brev.skribenten.services.Dto2ApiService
import no.nav.pensjon.brevbaker.api.model.LanguageCode

context(app: Application)
fun Route.sakBrev() =
    route("/brev") {
        val dto2ApiService: Dto2ApiService by app.dependencies
        val hentBrevForSak: HentBrevForSakHandler by app.dependencies

        get {
            val sak: Fagsak = call.attributes[SakKey]
            respondSuccess(hentBrevForSak(HentBrevForSakHandler.Request(sak.saksId)).asSuccess()) {
                respond(HttpStatusCode.OK, it.map { brev -> dto2ApiService.toApi(brev) })
            }
        }

        val opprettBrev: OpprettBrevHandler by app.dependencies
        post {
            val request = call.receive<Api.OpprettBrevRequest>()
            val sak: Fagsak = call.attributes[SakKey]
            val spraak = request.spraak.toLanguageCode()
            val avsenderEnhetsId = request.avsenderEnhetsId

            val brev = opprettBrev(
                OpprettBrevHandler.Request(
                    saksId = sak.saksId,
                    vedtaksId = request.vedtaksId,
                    brevkode = request.brevkode,
                    spraak = spraak,
                    avsenderEnhetsId = avsenderEnhetsId,
                    saksbehandlerValg = request.saksbehandlerValg,
                    reserverForRedigering = true,
                    mottaker = request.mottaker?.toDto(),
                )
            )

            apiRespond(dto2ApiService, brev, successStatus = HttpStatusCode.Created)
        }

        route("/{brevId}") {
            val hentBrev: HentBrevHandler by app.dependencies

            get {
                val brevId = call.parameters.brevId()
                val reserver = call.request.queryParameters["reserver"].toBoolean()
                val sak: Fagsak = call.attributes[SakKey]

                val brev = hentBrev(
                    HentBrevHandler.Request(
                        brevId = brevId,
                        saksId = sak.saksId,
                        reserverForRedigering = reserver,
                    )
                )

                apiRespond(dto2ApiService, brev)
            }.kreverMarkupVersjon(MarkupVersjon.V1)

            val hentBrevFlett: HentBrevFlettHandler by app.dependencies
            get("/flett") {
                val brevId = call.parameters.brevId()
                val sak: Fagsak = call.attributes[SakKey]

                val brev = hentBrevFlett(
                    HentBrevFlettHandler.Request(
                        brevId = brevId,
                        saksId = sak.saksId,
                    )
                )

                apiRespond(dto2ApiService, brev)
            }.kreverMarkupVersjon(MarkupVersjon.V1)

            val oppdaterBrev: OppdaterBrevHandler by app.dependencies
            val observability: BrevoppdateringObservability by app.dependencies
            put {
                val frigiReservasjon = call.request.queryParameters["frigiReservasjon"].toBoolean()
                observability.observer(frigiReservasjon) {
                    val request = fase(Fase.REQUEST) { call.receive<Api.OppdaterBrevRequest>() }
                    val brevId = call.parameters.brevId()
                    val sak: Fagsak = call.attributes[SakKey]
                    val result = oppdaterBrev(
                        OppdaterBrevHandler.Request(
                            brevId = brevId,
                            saksId = sak.saksId,
                            nyeSaksbehandlerValg = request.saksbehandlerValg,
                            nyttRedigertbrev = VersjonertBrev.V1(request.redigertBrev),
                            frigiReservasjon = frigiReservasjon,
                        )
                    )
                    apiRespond(dto2ApiService, result)
                    result
                }
            }.kreverMarkupVersjon(MarkupVersjon.V1)

            // TODO: fjern når frontend er oppdatert til å bruke endreValgteVedlegg-endepunktet
            val endreValgteVedlegg: EndreValgteVedleggHandler by app.dependencies
            patch {
                val request = call.receive<Api.DelvisOppdaterBrevRequest>()
                val brevId = call.parameters.brevId()
                val sak: Fagsak = call.attributes[SakKey]

                if (request.alltidValgbareVedlegg != null) {
                    val brev = endreValgteVedlegg(
                        EndreValgteVedleggHandler.Request(
                            brevId = brevId,
                            saksId = sak.saksId,
                            alltidValgbareVedlegg = request.alltidValgbareVedlegg,
                        )
                    )
                    apiRespond(dto2ApiService, brev)
                } else {
                    val brev = hentBrev(HentBrevHandler.Request(brevId = brevId, saksId = sak.saksId, reserverForRedigering = false))
                    apiRespond(dto2ApiService, brev)
                }
            }.kreverMarkupVersjon(MarkupVersjon.V1)

            val endreDistribusjonstype: EndreDistribusjonstypeHandler by app.dependencies
            put("/distribusjon") {
                val request = call.receive<Api.DistribusjonstypeRequest>()
                val brevId = call.parameters.brevId()
                val sak: Fagsak = call.attributes[SakKey]

                val brevInfo = endreDistribusjonstype(
                    EndreDistribusjonstypeHandler.Request(
                        brevId = brevId,
                        saksId = sak.saksId,
                        type = request.distribusjon,
                    )
                )

                apiRespond(dto2ApiService, brevInfo)
            }

            put("/valgteVedlegg") {
                val request = call.receive<Api.ValgteVedleggRequest>()
                val brevId = call.parameters.brevId()
                val sak: Fagsak = call.attributes[SakKey]

                val brev = endreValgteVedlegg(
                    EndreValgteVedleggHandler.Request(
                        brevId = brevId,
                        saksId = sak.saksId,
                        alltidValgbareVedlegg = request.valgteVedlegg,
                    )
                )

                apiRespond(dto2ApiService, brev)
            }.kreverMarkupVersjon(MarkupVersjon.V1)

            route("/redigerbareVedlegg") {
                val hentRedigerbareVedlegg: HentRedigerbareVedleggHandler by app.dependencies
                get {
                    val brevId = call.parameters.brevId()
                    val sak: Fagsak = call.attributes[SakKey]

                    val result = hentRedigerbareVedlegg(
                        HentRedigerbareVedleggHandler.Request(brevId = brevId, saksId = sak.saksId)
                    )

                    respondSuccess(result?.asSuccess()) { respond(it) }
                }
                route("{vedleggId}") {
                    val hentRedigertVedlegg: HentRedigertVedleggHandler by app.dependencies
                    get {
                        val brevId = call.parameters.brevId()
                        val vedleggId = call.parameters.vedleggId()
                        val sak: Fagsak = call.attributes[SakKey]

                        val result = hentRedigertVedlegg(
                            HentRedigertVedleggHandler.Request(brevId = brevId, saksId = sak.saksId, vedleggId = vedleggId)
                        )

                        respondOutcome(dto2ApiService, result) { respond(it.asV1()) }
                    }.kreverMarkupVersjon(MarkupVersjon.V1)

                    val endreRedigertVedlegg: EndreRedigertVedleggHandler by app.dependencies
                    put {
                        val request = call.receive<Api.RedigertVedleggRequest>()
                        val brevId = call.parameters.brevId()
                        val vedleggId = call.parameters.vedleggId()
                        val sak: Fagsak = call.attributes[SakKey]

                        val result = endreRedigertVedlegg(
                            EndreRedigertVedleggHandler.Request(
                                brevId = brevId,
                                saksId = sak.saksId,
                                vedleggId = vedleggId,
                                redigertVedlegg = VersjonertVedlegg.V1(request.redigertVedlegg),
                            )
                        )

                        respondOutcome(dto2ApiService, result) { respond(it.asV1()) }
                    }.kreverMarkupVersjon(MarkupVersjon.V1)

                    val tilbakestillRedigertVedlegg: TilbakestillRedigertVedleggHandler by app.dependencies
                    delete {
                        val brevId = call.parameters.brevId()
                        val vedleggId = call.parameters.vedleggId()
                        val sak: Fagsak = call.attributes[SakKey]

                        val result = tilbakestillRedigertVedlegg(
                            TilbakestillRedigertVedleggHandler.Request(brevId = brevId, saksId = sak.saksId, vedleggId = vedleggId)
                        )

                        respondOutcome(dto2ApiService, result) { respond(it.asV1()) }
                    }.kreverMarkupVersjon(MarkupVersjon.V1)
                }
            }

            val veksleKlarStatus: VeksleKlarStatusHandler by app.dependencies
            put("/status") {
                val request = call.receive<Api.OppdaterKlarStatusRequest>()
                val brevId = call.parameters.brevId()
                val sak: Fagsak = call.attributes[SakKey]

                val brevInfo = veksleKlarStatus(
                    VeksleKlarStatusHandler.Request(
                        brevId = brevId,
                        saksId = sak.saksId,
                        klar = request.klar,
                    )
                )

                apiRespond(dto2ApiService, brevInfo)
            }

            val kontrollerTekstvalg: KontrollerTekstvalgHandler by app.dependencies
            get("/tekstvalgkontroll") {
                call.response.header(HttpHeaders.CacheControl, "no-store")
                val brevId = call.parameters.brevId()
                val sak: Fagsak = call.attributes[SakKey]

                val result = kontrollerTekstvalg(KontrollerTekstvalgHandler.Request(brevId = brevId, saksId = sak.saksId))

                respondOutcome(dto2ApiService, result) {
                    respond(HttpStatusCode.OK, Api.TekstvalgKontrollResponse(ubesvarteTekstvalg = it.map { navn -> navn.verdi }))
                }
            }

            val slettBrev: SlettBrevHandler by app.dependencies
            delete {
                val brevId = call.parameters.brevId()
                val sak: Fagsak = call.attributes[SakKey]

                val result = slettBrev(
                    SlettBrevHandler.Request(
                        brevId = brevId,
                        saksId = sak.saksId,
                        pid = sak.pid,
                        behandlingsnumre = sak.behandlingsnumre
                    )
                )
                apiRespond(dto2ApiService, result)
            }

            route("/mottaker") {
                val endreMottaker: EndreMottakerHandler by app.dependencies

                put {
                    val request = call.receive<Api.OppdaterMottakerRequest>()
                    val brevId = call.parameters.brevId()
                    val sak: Fagsak = call.attributes[SakKey]
                    val brevInfo = endreMottaker(
                        EndreMottakerHandler.Request(brevId = brevId, saksId = sak.saksId, mottaker = request.mottaker.toDto())
                    )

                    apiRespond(dto2ApiService, brevInfo)
                }

                delete {
                    val brevId = call.parameters.brevId()
                    val sak: Fagsak = call.attributes[SakKey]
                    val brevInfo = endreMottaker(
                        EndreMottakerHandler.Request(brevId = brevId, saksId = sak.saksId, mottaker = null)
                    )

                    apiRespond(dto2ApiService, brevInfo)
                }
            }

            route("/pdf") {
                val hentEllerOpprettPdf: HentEllerOpprettPdfHandler by app.dependencies
                get {
                    val brevId = call.parameters.brevId()
                    val sak: Fagsak = call.attributes[SakKey]

                    val result = hentEllerOpprettPdf(HentEllerOpprettPdfHandler.Request(brevId = brevId, saksId = sak.saksId, fagsak = sak))
                    apiRespond(dto2ApiService, result)
                }

                val sendBrev: SendBrevHandler by app.dependencies
                post("/send") {
                    val brevId = call.parameters.brevId()
                    val sak: Fagsak = call.attributes[SakKey]
                    val dokumentrevisjon = call.request.queryParameters["dokumentrevisjon"]?.let { Dto.Dokumentrevisjon(it) }

                    val resultat = sendBrev(SendBrevHandler.Request(brevId = brevId, saksId = sak.saksId, dokumentrevisjon = dokumentrevisjon))
                    apiRespond(dto2ApiService, resultat)
                }
            }

            route("/attestering") {
                val hentBrevAttestering: HentBrevAttesteringHandler by app.dependencies

                get {
                    val brevId = call.parameters.brevId()
                    val reserver = call.request.queryParameters["reserver"].toBoolean()
                    val sak: Fagsak = call.attributes[SakKey]

                    val resultat = hentBrevAttestering(
                        HentBrevAttesteringHandler.Request(
                            brevId = brevId,
                            saksId = sak.saksId,
                            reserverForRedigering = reserver,
                        )
                    )

                    apiRespond(dto2ApiService, resultat)
                }.kreverMarkupVersjon(MarkupVersjon.V1)

                val attesterBrev: AttesterBrevHandler by app.dependencies
                put {
                    val request = call.receive<Api.OppdaterAttesteringRequest>()
                    val brevId = call.parameters.brevId()
                    val frigiReservasjon = call.request.queryParameters["frigiReservasjon"].toBoolean()
                    val sak: Fagsak = call.attributes[SakKey]

                    val resultat = attesterBrev(
                        AttesterBrevHandler.Request(
                            brevId = brevId,
                            saksId = sak.saksId,
                            nyttRedigertbrev = VersjonertBrev.V1(request.redigertBrev),
                            frigiReservasjon = frigiReservasjon,
                        )
                    )

                    apiRespond(dto2ApiService, resultat)
                }.kreverMarkupVersjon(MarkupVersjon.V1)

                val lagreAttestertBrev: LagreAttestertBrevHandler by app.dependencies
                put<Edit.Letter>("/redigertBrev") { request ->
                    val brevId = call.parameters.brevId()
                    val frigiReservasjon = call.request.queryParameters["frigiReservasjon"].toBoolean()
                    val sak: Fagsak = call.attributes[SakKey]

                    val resultat = lagreAttestertBrev(
                        LagreAttestertBrevHandler.Request(
                            brevId = brevId,
                            saksId = sak.saksId,
                            nyttRedigertbrev = VersjonertBrev.V1(request),
                            frigiReservasjon = frigiReservasjon,
                        )
                    )

                    apiRespond(dto2ApiService, resultat)
                }.kreverMarkupVersjon(MarkupVersjon.V1)

                val hentEllerOpprettAttesteringPdf: HentEllerOpprettAttesteringPdfHandler by app.dependencies
                get("/pdf") {
                    val brevId = call.parameters.brevId()
                    val sak: Fagsak = call.attributes[SakKey]

                    val resultat = hentEllerOpprettAttesteringPdf(
                        HentEllerOpprettAttesteringPdfHandler.Request(brevId = brevId, saksId = sak.saksId, fagsak = sak)
                    )

                    apiRespond(dto2ApiService, resultat)
                }

                route("/redigerbareVedlegg") {
                    val hentRedigerbareVedleggAttestering: HentRedigerbareVedleggAttesteringHandler by app.dependencies
                    get {
                        val brevId = call.parameters.brevId()
                        val sak: Fagsak = call.attributes[SakKey]

                        val result = hentRedigerbareVedleggAttestering(
                            HentRedigerbareVedleggAttesteringHandler.Request(brevId = brevId, saksId = sak.saksId)
                        )

                        respondSuccess(result?.asSuccess()) { respond(it) }
                    }
                    route("{vedleggId}") {
                        val hentRedigertVedleggAttestering: HentRedigertVedleggAttesteringHandler by app.dependencies
                        get {
                            val brevId = call.parameters.brevId()
                            val vedleggId = call.parameters.vedleggId()
                            val sak: Fagsak = call.attributes[SakKey]

                            val result = hentRedigertVedleggAttestering(
                                HentRedigertVedleggAttesteringHandler.Request(brevId = brevId, saksId = sak.saksId, vedleggId = vedleggId)
                            )

                            respondOutcome(dto2ApiService, result) { respond(it.asV1()) }
                        }.kreverMarkupVersjon(MarkupVersjon.V1)

                        val lagreAttestertVedlegg: LagreAttestertVedleggHandler by app.dependencies
                        put<Api.RedigertVedleggRequest> { request ->
                            val brevId = call.parameters.brevId()
                            val vedleggId = call.parameters.vedleggId()
                            val sak: Fagsak = call.attributes[SakKey]

                            val result = lagreAttestertVedlegg(
                                LagreAttestertVedleggHandler.Request(
                                    brevId = brevId,
                                    saksId = sak.saksId,
                                    vedleggId = vedleggId,
                                    redigertVedlegg = VersjonertVedlegg.V1(request.redigertVedlegg),
                                )
                            )

                            respondOutcome(dto2ApiService, result) { respond(it.asV1()) }
                        }.kreverMarkupVersjon(MarkupVersjon.V1)
                    }
                }
            }

            // TODO: Request/response body er sterkt typet i frontend, men ikke her i backend.
            route("/p1") {
                val hentP1Data: HentP1DataHandler by app.dependencies
                get {
                    val brevId = call.parameters.brevId()
                    val sak: Fagsak = call.attributes[SakKey]

                    val result = hentP1Data(HentP1DataHandler.Request(brevId = brevId, saksId = sak.saksId))
                    respondSuccess(result?.asSuccess()) { respond(it) }
                }

                val lagreP1Data: LagreP1DataHandler by app.dependencies
                post<P1RedigerbarDto> { p1Data ->
                    val brevId = call.parameters.brevId()
                    val sak: Fagsak = call.attributes[SakKey]

                    val result = lagreP1Data(LagreP1DataHandler.Request(brevId = brevId, saksId = sak.saksId, p1Data = p1Data))
                    respondSuccess(result?.asSuccess()) { respond(it) }
                }
            }

            val hentAlltidValgbareVedlegg: HentAlltidValgbareVedleggHandler by app.dependencies
            get("/alltidValgbareVedlegg") {
                val brevId = call.parameters.brevId()
                val sak: Fagsak = call.attributes[SakKey]

                val result = hentAlltidValgbareVedlegg(
                    HentAlltidValgbareVedleggHandler.Request(brevId = brevId, saksId = sak.saksId)
                )

                respondSuccess(result?.asSuccess()) { respond(it) }
            }

            val leggVedFoersteside: LeggVedFoerstesideHandler by app.dependencies
            put("/foersteside") {
                val brevId = call.parameters.brevId()
                val sak: Fagsak = call.attributes[SakKey]
                val request = call.receive<Api.OppdaterFoerstesideRequest>()
                val resultat = leggVedFoersteside(LeggVedFoerstesideHandler.Request(brevId, sak.saksId, request.leggVedFoersteside))

                apiRespond(dto2ApiService, resultat)
            }
        }
    }

fun SpraakKode.toLanguageCode(): LanguageCode =
    when (this) {
        SpraakKode.NB -> LanguageCode.BOKMAL
        SpraakKode.NN -> LanguageCode.NYNORSK
        SpraakKode.EN -> LanguageCode.ENGLISH
        SpraakKode.FR, SpraakKode.SE -> throw BadRequestException("Brevbaker støtter ikke SpraakKode: ${this.name}")
    }