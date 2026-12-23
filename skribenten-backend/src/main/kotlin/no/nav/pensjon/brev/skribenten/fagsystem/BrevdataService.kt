package no.nav.pensjon.brev.skribenten.fagsystem

import no.nav.pensjon.brev.api.model.maler.Brevkode
import no.nav.pensjon.brev.skribenten.brevredigering.application.livssyklus.StatiskFagsystemBrevdata
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Brevredigering
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MottakerType
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Navn
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.BrevdataResponse
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.PenClient
import no.nav.pensjon.brev.skribenten.Features
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.model.SaksId
import no.nav.pensjon.brev.skribenten.model.VedtaksId
import no.nav.pensjon.brev.skribenten.services.EnhetId
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterClient
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterUtilgjengelig
import no.nav.pensjon.brev.skribenten.services.SamhandlerService
import no.nav.pensjon.brevbaker.api.model.BrevbakerFelles.SignerendeSaksbehandlere
import org.slf4j.LoggerFactory

class BrevdataService(
    private val penClient: PenClient,
    private val samhandlerService: SamhandlerService,
    private val enhetsregisterClient: EnhetsregisterClient,
) {

    suspend fun hentBrevdata(
        saksId: SaksId,
        vedtaksId: VedtaksId?,
        brevkode: Brevkode.Redigerbart,
        avsenderEnhetsId: EnhetId,
        mottaker: Dto.Mottaker?,
        signatur: SignerendeSaksbehandlere,
        statiskFagsystemBrevdata: StatiskFagsystemBrevdata?,
    ): BrevdataResponse.Data {
        val pesysData = penClient.hentPesysBrevdata(
            saksId = saksId,
            vedtaksId = vedtaksId,
            brevkode = brevkode,
            avsenderEnhetsId = avsenderEnhetsId,
        )

        return pesysData.copy(
            felles = pesysData.felles
                .medSignerendeSaksbehandlere(signatur)
                .let {
                    if (mottaker != null) it.medAnnenMottakerNavn(mottaker.annenMottakerNavn()?.value) else it
                },
            brevdata = statiskFagsystemBrevdata ?: pesysData.brevdata
        )
    }

    suspend fun hentBrevdata(brev: Brevredigering): BrevdataResponse.Data =
        hentBrevdata(
            saksId = brev.saksId,
            vedtaksId = brev.vedtaksId,
            brevkode = brev.brevkode,
            avsenderEnhetsId = brev.avsenderEnhetId,
            mottaker = brev.mottaker,
            signatur = SignerendeSaksbehandlere(
                // Redigerbare brev skal alltid ha saksbehandlers signatur, derfor non-null assertion her.
                saksbehandler = brev.redigertBrev.saksbehandlerNavn!!,
                attesterendeSaksbehandler = brev.redigertBrev.attesterendeSaksbehandlerNavn,
            ),
            statiskFagsystemBrevdata = brev.statiskFagsystemBrevdata,
        )

    // TODO: Jeg føler ikke helt at denne hører til her.
    suspend fun hentAnnenMottakerNavn(mottaker: Dto.Mottaker): String? =
        mottaker.annenMottakerNavn()?.value

    private suspend fun Dto.Mottaker.annenMottakerNavn(): Navn? =
        when (type) {
            MottakerType.SAMHANDLER -> tssId?.let { samhandlerService.hentSamhandlerNavn(it) }?.let { Navn(it) }
            MottakerType.ORGANISASJON -> checkNotNull(organisasjon).organisasjonsnummer.let { orgnr ->
                Navn(hentOrganisasjonsnavn(orgnr) ?: orgnr.value)
            }
            MottakerType.NORSK_ADRESSE, MottakerType.UTENLANDSK_ADRESSE ->
                if (manueltAdressertTil == Dto.Mottaker.ManueltAdressertTil.ANNEN) navn else null
        }

    private suspend fun hentOrganisasjonsnavn(orgnr: OrgNr): String? {
        if (!Features.brukEnhetsregisteret.isEnabled()) return null
        return try {
            enhetsregisterClient.hent(orgnr)?.navn
        } catch (_: EnhetsregisterUtilgjengelig) {
            logger.warn("Klarte ikke å hente organisasjonsnavn fra Enhetsregisteret. Bruker organisasjonsnummer som mottakernavn.")
            null
        }
    }

    private companion object {
        private val logger = LoggerFactory.getLogger(BrevdataService::class.java)
    }
}