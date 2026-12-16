package no.nav.pensjon.brev.skribenten.brevredigering.application.redigering

import no.nav.pensjon.brev.skribenten.Features
import no.nav.pensjon.brev.skribenten.auth.PrincipalInContext
import no.nav.pensjon.brev.skribenten.brevredigering.application.tilgang.Brevtilgang
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevredigeringError
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertBrev
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.fagsystem.BrevdataService
import no.nav.pensjon.brev.skribenten.fagsystem.BrevmalService
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.SaksId
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.observability.BrevoppdateringObservability.Companion.fase
import no.nav.pensjon.brev.skribenten.observability.BrevoppdateringObservability.Fase
import org.slf4j.LoggerFactory

class OppdaterBrevHandler(
    private val brevtilgang: Brevtilgang,
    private val brevmalService: BrevmalService,
    private val brevdataService: BrevdataService,
) {

    data class Request(
        val brevId: BrevId,
        val saksId: SaksId,
        val nyeSaksbehandlerValg: SaksbehandlervalgMap? = null,
        val nyttRedigertbrev: VersjonertBrev? = null,
        val frigiReservasjon: Boolean = false,
    )

    suspend operator fun invoke(request: Request): Outcome<Dto.Brevredigering, BrevredigeringError>? =
        brevtilgang.forRedigering(request.brevId, request.saksId, frigiReservasjon = request.frigiReservasjon) {
            val forrigeSaksbehandlerValg = brev.saksbehandlerValg
            fase(Fase.VERDIER) {
                if (request.nyeSaksbehandlerValg != null) {
                    brev.saksbehandlerValg = request.nyeSaksbehandlerValg
                }
                if (request.nyttRedigertbrev != null) {
                    brev.oppdaterRedigertBrev(request.nyttRedigertbrev, PrincipalInContext.require().navIdent)
                }
            }

            val pesysdata = fase(Fase.BREVDATA) { brevdataService.hentBrevdata(brev) }
            val rendretBrev = fase(Fase.RENDER_BREV) { brevmalService.renderMarkup(brev, pesysdata) }

            val kunFlettVedUendretMal = Features.kunFlettVedUendretMal.isEnabled()

            if (!kunFlettVedUendretMal || brev.harUendretBrevmal(rendretBrev.stableHashCode)) {
                fase(Fase.FLETT_BREV) { brev.mergeRendretBrev(rendretBrev.markup) }
                val vedlegg = fase(Fase.RENDER_VEDLEGG) { brevmalService.renderRedigerteVedlegg(brev, pesysdata) }
                fase(Fase.FLETT_VEDLEGG) {
                    if (!kunFlettVedUendretMal) {
                        brev.mergeRendredeVedlegg(vedlegg)
                    } else {
                        brev.mergeRendredeVedleggMedUendretHash(vedlegg)
                    }
                }

                success(fase(Fase.DTO) { brev.tilDto(rendretBrev.letterDataUsage) })
            } else {
                val valgEndret = request.nyeSaksbehandlerValg != null && request.nyeSaksbehandlerValg != forrigeSaksbehandlerValg
                logger.info(
                    "Fletter ikke rendret brev inn i kladd for brevId={} brevkode={} fordi brevmalen er endret (lagret hash={}, ny hash={}). Forkaster endrede saksbehandlervalg: {}",
                    brev.id.value,
                    brev.brevkode.kode(),
                    brev.brevmalHash?.value,
                    rendretBrev.stableHashCode.value,
                    valgEndret,
                )
                // Valg kan ikke rendres mot en endret mal, så de lagrede valgene beholdes og returneres til frontend.
                // TODO: Her skal vi nok returnere funksjonell feil (via outcome) når frontend er oppdatert så vi normalt ikke skal havne her
                brev.saksbehandlerValg = forrigeSaksbehandlerValg
                success(fase(Fase.DTO) { brev.tilDto(kanFletteEndringer = false) })
            }
        }

    private companion object {
        private val logger = LoggerFactory.getLogger(OppdaterBrevHandler::class.java)
    }
}
