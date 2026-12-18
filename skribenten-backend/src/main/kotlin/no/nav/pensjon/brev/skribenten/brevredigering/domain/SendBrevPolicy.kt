package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.failure
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.Dto

class SendBrevPolicy(private val ferdigRedigertPolicy: FerdigRedigertPolicy) {

    suspend fun kanSende(
        brev: Brevredigering,
        document: Dto.Document,
        forventetDokumentrevisjon: Dto.Dokumentrevisjon? = null,
    ): Outcome<Unit, BrevredigeringError> {
        if (!brev.laastForRedigering) {
            return failure(KanIkkeSende.IkkeLaastForRedigering(brev.id.value))
        }

        if (document.redigertBrevHash != brev.redigertBrevHash || document.vedleggHash != brev.vedleggHash) {
            return failure(KanIkkeSende.DocumentIkkeForGjeldendeRedigertBrev(brev.id.value))
        }

        if (forventetDokumentrevisjon != null && forventetDokumentrevisjon != document.revisjon()) {
            return failure(KanIkkeSende.DokumentrevisjonEndret(brev.id.value))
        }

        if (brev.journalpostId == null) {
            ferdigRedigertPolicy.erFerdigRedigert(brev).onError { return failure(it) }
        }

        if (brev.isVedtaksbrev && brev.attestertAvNavIdent == null) {
            return failure(KanIkkeSende.VedtaksbrevIkkeAttestert(brev.id.value))
        }

        return success(Unit)
    }

    sealed interface KanIkkeSende : BrevredigeringError {
        data class IkkeLaastForRedigering(val brevId: BrevId) : KanIkkeSende
        data class DocumentIkkeForGjeldendeRedigertBrev(val brevId: BrevId) : KanIkkeSende
        data class DokumentrevisjonEndret(val brevId: BrevId) : KanIkkeSende
        data class VedtaksbrevIkkeAttestert(val brevId: BrevId) : KanIkkeSende
    }
}


