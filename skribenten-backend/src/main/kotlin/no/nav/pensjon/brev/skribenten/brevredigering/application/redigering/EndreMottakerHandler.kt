package no.nav.pensjon.brev.skribenten.brevredigering.application.redigering

import no.nav.pensjon.brev.skribenten.brevredigering.application.VerifiserOrganisasjonsmottaker
import no.nav.pensjon.brev.skribenten.brevredigering.application.tilgang.Brevtilgang
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevredigeringError
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.failure
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.common.getOrElse
import no.nav.pensjon.brev.skribenten.fagsystem.BrevdataService
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.Mottakervalg
import no.nav.pensjon.brev.skribenten.model.SaksId

class EndreMottakerHandler(
    private val brevtilgang: Brevtilgang,
    private val brevdataService: BrevdataService,
    private val verifiserOrganisasjonsmottaker: VerifiserOrganisasjonsmottaker,
) {

    data class Request(val brevId: BrevId, val saksId: SaksId, val mottaker: Mottakervalg?)

    suspend operator fun invoke(request: Request): Outcome<Dto.BrevInfo, BrevredigeringError>? {
        val mottaker = verifiserOrganisasjonsmottaker(request.mottaker).getOrElse { return failure(it) }
        return brevtilgang.forRedigering(request.brevId, request.saksId, frigiReservasjon = true) {
            brev.settMottaker(mottaker, mottaker?.let { brevdataService.hentAnnenMottakerNavn(it) })

            success(brev.tilBrevInfo())
        }
    }
}
