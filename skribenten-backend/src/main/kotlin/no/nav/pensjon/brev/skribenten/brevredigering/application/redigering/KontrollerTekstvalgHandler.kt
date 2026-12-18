package no.nav.pensjon.brev.skribenten.brevredigering.application.redigering

import no.nav.pensjon.brev.skribenten.brevredigering.application.tilgang.Brevtilgang
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevredigeringError
import no.nav.pensjon.brev.skribenten.brevredigering.domain.FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart
import no.nav.pensjon.brev.skribenten.brevredigering.domain.TekstvalgPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.TekstvalgVisningsnavn
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.failure
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.SaksId

/**
 * Lar frontend kontrollere tekstvalg før sending uten å reservere eller endre brevet. Sendingen kontrollerer
 * tekstvalgene på nytt, så dette er bare en forhåndskontroll.
 */
class KontrollerTekstvalgHandler(
    private val brevtilgang: Brevtilgang,
    private val tekstvalgPolicy: TekstvalgPolicy,
) {

    data class Request(val brevId: BrevId, val saksId: SaksId)

    suspend operator fun invoke(request: Request): Outcome<List<TekstvalgVisningsnavn>, BrevredigeringError>? =
        brevtilgang.forLesing(request.brevId, request.saksId) {
            // Et arkivert brev er allerede journalført, og sendes på nytt uten kontroll av tekstvalg.
            if (brev.journalpostId != null) return@forLesing success(emptyList())
            tekstvalgPolicy.alleValgErTatt(brev).onError {
                return@forLesing if (it is TekstvalgUbesvart) success(it.tekstvalg) else failure(it)
            }
            success(emptyList())
        }
}
