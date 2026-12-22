package no.nav.pensjon.brev.skribenten.services

import no.nav.pensjon.brev.skribenten.brevredigering.domain.FeilMarkupVersjonException
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MarkupVersjon
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MottakerType
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Navn
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Reservasjon
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertBrev
import no.nav.pensjon.brev.skribenten.fagsystem.BrevmalService
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.SpraakKode
import no.nav.pensjon.brev.skribenten.model.Api
import no.nav.pensjon.brev.skribenten.model.Api.BrevStatus
import no.nav.pensjon.brev.skribenten.model.Api.NavAnsatt
import no.nav.pensjon.brev.skribenten.model.ApiV2
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.NavIdent
import no.nav.pensjon.brevbaker.api.model.LanguageCode

class Dto2ApiService(
    private val brevmalService: BrevmalService,
    private val navansattService: NavansattService,
    private val norg2Service: Norg2Service,
    private val samhandlerService: SamhandlerService,
) {

    // TODO: Se på en bedre løsning som bruker BrevredigeringError her i stedet for å kaste exceptions
    class BrevmalFinnesIkke(override val message: String) : Exception()

    suspend fun toApi(brevredigering: Dto.Brevredigering): Api.BrevResponse =
        Api.BrevResponse(
            info = toApi(brevredigering.info),
            redigertBrev = (brevredigering.redigertBrev as? VersjonertBrev.V1)?.brev
                ?: throw FeilMarkupVersjonException(MarkupVersjon.V1, brevredigering.redigertBrev.markupVersjon),
            redigertBrevHash = brevredigering.redigertBrevHash,
            saksbehandlerValg = brevredigering.saksbehandlerValg,
            propertyUsage = brevredigering.propertyUsage,
            valgteVedlegg = brevredigering.valgteVedlegg,
            kanFletteEndringer = brevredigering.kanFletteEndringer,
        )

    suspend fun toApiV2(brevredigering: Dto.Brevredigering): ApiV2.BrevResponse =
        ApiV2.BrevResponse(
            info = toApi(brevredigering.info),
            redigertBrev = (brevredigering.redigertBrev as? VersjonertBrev.V2)?.brev
                ?: throw FeilMarkupVersjonException(MarkupVersjon.V2, brevredigering.redigertBrev.markupVersjon),
            redigertBrevHash = brevredigering.redigertBrevHash,
            saksbehandlerValg = brevredigering.saksbehandlerValg,
            propertyUsage = brevredigering.propertyUsage,
            valgteVedlegg = brevredigering.valgteVedlegg,
            kanFletteEndringer = brevredigering.kanFletteEndringer,
        )

    suspend fun toApi(info: Dto.BrevInfo): Api.BrevInfo {
        val template = brevmalService.getRedigerbarTemplate(info.brevkode)
            ?: throw BrevmalFinnesIkke("Fant ikke mal for brevkode i brevbaker: ${info.brevkode}")

        return Api.BrevInfo(
            id = info.id,
            saksId = info.saksId,
            opprettetAv = hentNavAnsatt(info.opprettetAv),
            opprettet = info.opprettet,
            sistredigertAv = hentNavAnsatt(info.sistredigertAv),
            sistredigert = info.sistredigert,
            brevkode = info.brevkode,
            brevtittel = template.metadata.displayTitle,
            brevtype = template.metadata.brevtype,
            status = when (info.status) {
                Dto.BrevStatus.KLADD ->
                    if (info.redigeresAv != null) {
                        BrevStatus.UnderRedigering(hentNavAnsatt(info.redigeresAv))
                    } else {
                        BrevStatus.Kladd
                    }

                Dto.BrevStatus.ATTESTERING -> BrevStatus.Attestering
                Dto.BrevStatus.KLAR -> BrevStatus.Klar(info.attestertAv?.let { hentNavAnsatt(it) })
                Dto.BrevStatus.ARKIVERT -> BrevStatus.Arkivert
            },
            distribusjonstype = info.distribusjonstype,
            mottaker = info.mottaker?.toApi(),
            avsenderEnhet = norg2Service.getEnhet(info.avsenderEnhetId),
            spraak = info.spraak.toApi(),
            journalpostId = info.journalpostId,
            vedtaksId = info.vedtaksId,
            leggVedFoersteside = info.leggVedFoersteside,
            markupVersjon = info.markupVersjon,
        )
    }

    suspend fun toApi(reservasjon: Reservasjon): Api.ReservasjonResponse = with(reservasjon) {
        Api.ReservasjonResponse(
            vellykket = vellykket,
            reservertAv = NavAnsatt(reservertAv, navansattService.hentNavansatt(reservertAv)!!.navn),
            timestamp = timestamp,
            expiresIn = expiresIn,
            redigertBrevHash = redigertBrevHash,
        )
    }

    fun toApi(hentDocumentResult: Dto.HentDocumentResult) = Api.PdfResponse(
        pdf = hentDocumentResult.document.pdf,
        rendretBrevErEndret = hentDocumentResult.rendretBrevErEndret,
        dokumentrevisjon = hentDocumentResult.document.revisjon().verdi,
    )

    fun toApi(result: Dto.SendBrevResult) = Api.BestillBrevResponse(
        journalpostId = result.journalpostId,
        error = result.error?.let { Api.BestillBrevResponse.Error(it.brevIkkeStoettet, it.tekniskgrunn, it.beskrivelse) }
    )


    private suspend fun Dto.Mottaker.toApi(): Api.OverstyrtMottaker = when (type) {
        MottakerType.ORGANISASJON -> with(checkNotNull(organisasjon)) {
            Api.OverstyrtMottaker.Organisasjon(organisasjonsnummer.value, navn)
        }
        MottakerType.SAMHANDLER -> Api.OverstyrtMottaker.Samhandler(
            tssId = tssId!!,
            navn = samhandlerService.hentSamhandlerNavn(tssId)?.let { Navn(it) }
        )

        MottakerType.NORSK_ADRESSE -> Api.OverstyrtMottaker.NorskAdresse(
            navn = navn!!,
            postnummer = postnummer!!,
            poststed = poststed!!,
            adresselinje1 = adresselinje1,
            adresselinje2 = adresselinje2,
            adresselinje3 = adresselinje3,
            manueltAdressertTil = manueltAdressertTil
        )

        MottakerType.UTENLANDSK_ADRESSE -> Api.OverstyrtMottaker.UtenlandskAdresse(
            navn = navn!!,
            adresselinje1 = adresselinje1!!,
            adresselinje2 = adresselinje2,
            adresselinje3 = adresselinje3,
            landkode = landkode!!,
            manueltAdressertTil = manueltAdressertTil
        )
    }

    private suspend fun hentNavAnsatt(navIdent: NavIdent): NavAnsatt =
        NavAnsatt(navIdent, navansattService.hentNavansatt(navIdent)?.navn)

}

fun LanguageCode.toApi() = when (this) {
    LanguageCode.BOKMAL -> SpraakKode.NB
    LanguageCode.NYNORSK -> SpraakKode.NN
    LanguageCode.ENGLISH -> SpraakKode.EN
}