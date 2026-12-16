package no.nav.pensjon.brev.skribenten.brevredigering.application.redigering

import no.nav.pensjon.brev.skribenten.brevredigering.application.tilgang.Brevtilgang
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevredigeringError
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.SaksId

/**
 * Lar frontend kontrollere tekstvalg før sending uten å reservere eller endre brevet. Sendingen kontrollerer
 * tekstvalgene på nytt, så dette er bare en forhåndskontroll.
 */
class KontrollerTekstvalgHandler(
    private val brevtilgang: Brevtilgang,
    private val tekstvalgKontroll: TekstvalgKontroll,
) {

    data class Request(val brevId: BrevId, val saksId: SaksId)

    suspend operator fun invoke(request: Request): Outcome<List<String>, BrevredigeringError>? =
        brevtilgang.forLesing(request.brevId, request.saksId) {
            // Et arkivert brev er allerede journalført, og sendes på nytt uten kontroll av tekstvalg.
            if (brev.journalpostId != null) {
                success(emptyList())
            } else {
                tekstvalgKontroll.finnUbesvarteTekstvalg(brev)
            }
        }
}
