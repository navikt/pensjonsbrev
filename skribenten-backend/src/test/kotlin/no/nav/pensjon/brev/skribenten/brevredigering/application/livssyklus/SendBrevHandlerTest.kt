package no.nav.pensjon.brev.skribenten.brevredigering.application.livssyklus

import no.nav.pensjon.brev.skribenten.brevredigering.domain.asV1
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevredigeringStub
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VedleggSnapshot
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertBrev
import no.nav.pensjon.brev.skribenten.brevredigering.application.BrevredigeringHandlerTestBase

import no.nav.pensjon.brev.skribenten.Testbrevkoder
import kotlinx.coroutines.CancellationException
import no.nav.brev.BrevLandmodell.Landkode
import no.nav.pensjon.brev.skribenten.auth.withPrincipal
import no.nav.pensjon.brev.skribenten.brevredigering.application.vedlegg.EndreValgteVedleggHandler
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Adresselinje
import no.nav.pensjon.brev.skribenten.brevredigering.domain.FerdigRedigertPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MarkupVersjon
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Navn
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Poststed
import no.nav.pensjon.brev.skribenten.brevredigering.domain.SendBrevPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.TssId
import no.nav.pensjon.brev.skribenten.db.Hash
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.BrevdataResponse
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.PenAdresseManglerException
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.PenServiceException
import no.nav.pensjon.brev.skribenten.isFailure
import no.nav.pensjon.brev.skribenten.isSuccess
import no.nav.pensjon.brev.skribenten.model.*
import no.nav.pensjon.brev.skribenten.routes.samhandler.dto.HentSamhandlerResponseDto
import no.nav.pensjon.brev.skribenten.services.Registerenhet
import no.nav.pensjon.brev.skribenten.services.SamhandlerService
import no.nav.pensjon.brevbaker.api.model.AlltidValgbartVedleggBrevkode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDate

class SendBrevHandlerTest : BrevredigeringHandlerTestBase() {

    @BeforeEach
    fun nullstillSending() {
        penService.utfoerteSendBrevKall.clear()
    }

    @Test
    suspend fun `lagrer verifisert organisasjon og sender som ORGNR etter at bryteren er slått av`() {
        val orgnr = OrgNr("974551918")
        val navn = "Organisasjon med langt navn ".repeat(6).trim()
        brukEnhetsregisteret = true
        enhetsoppslag = { etterspurt, oppdater ->
            assertThat(etterspurt).isEqualTo(orgnr)
            assertThat(oppdater).isFalse()
            Registerenhet(orgnr, navn, Registerenhet.Organisasjonsform("BEDR"))
        }
        val valg = Api.OverstyrtMottaker.Organisasjon(orgnr.value, navn = "Uverifisert navn")
        val brev = opprettBrev(mottaker = valg.tilMottakervalg()).resultOrFail()

        brukEnhetsregisteret = false
        enhetsoppslag = { _, _ -> error("Enhetsregisteret skal ikke brukes etter valg") }
        val gjenlest = hentBrev(brev.info.id).resultOrFail()
        assertThat(gjenlest.info.mottaker?.organisasjon).isEqualTo(Organisasjonsmottaker(orgnr, navn))
        assertThat(gjenlest.redigertBrev.asV1().sakspart.annenMottakerNavn).isEqualTo(navn)
        assertThat(hentEllerOpprettPdf(gjenlest)).isSuccess()
        assertThat(veksleKlarStatus(gjenlest, true)).isSuccess()
        assertThat(sendBrev(gjenlest)).isSuccess()
        assertThat(penService.utfoerteSendBrevKall.single().first.mottaker).isEqualTo(
            Pen.SendRedigerbartBrevRequest.Mottaker(
                type = Pen.SendRedigerbartBrevRequest.Mottaker.Type.ORGNR,
                organisasjon = Pen.SendRedigerbartBrevRequest.Mottaker.Organisasjon(orgnr),
            )
        )
    }

    @ParameterizedTest
    @EnumSource(Distribusjon::class)
    suspend fun `sender orgnummer naar samhandler har gyldig organisasjonsnummer`(distribusjon: Distribusjon) {
        sendMedOppslag(distribusjon = distribusjon) { samhandlerService.hentSamhandler(it) }

        val (request, distribuer) = penService.utfoerteSendBrevKall.single()
        assertThat(request.mottaker).isEqualTo(
            Pen.SendRedigerbartBrevRequest.Mottaker(
                type = Pen.SendRedigerbartBrevRequest.Mottaker.Type.ORGNR,
                organisasjon = Pen.SendRedigerbartBrevRequest.Mottaker.Organisasjon(OrgNr(SAMHANDLER_ORGNR)),
            )
        )
        assertThat(distribuer).isEqualTo(distribusjon == Distribusjon.SENTRALPRINT)
    }

    @Test
    suspend fun `normaliserer TSS orgnummer med 00-prefiks foer sending til PEN`() {
        sendMedOppslag { samhandlerService.hentSamhandler(it).let { response ->
            response.copy(success = response.success!!.copy(offentligId = "00$SAMHANDLER_ORGNR"))
        } }

        val request = penService.utfoerteSendBrevKall.single().first
        assertThat(request.mottaker?.type).isEqualTo(Pen.SendRedigerbartBrevRequest.Mottaker.Type.ORGNR)
        assertThat(request.mottaker?.organisasjon?.orgNr?.value).isEqualTo(SAMHANDLER_ORGNR)
    }

    @ParameterizedTest
    @ValueSource(strings = ["FNR", "UTOR", "ORGNR", "UNKNOWN"])
    suspend fun `andre idTyper bruker TSS_ID`(idType: String) {
        sendMedOppslag { samhandlerService.hentSamhandler(it).let { response ->
            response.copy(success = response.success!!.copy(idType = idType))
        } }
        assertTssMottaker()
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "   ", "12345678", "1234567890", "12345678a", " 987654321"])
    suspend fun `ugyldig orgnummer bruker TSS_ID`(offentligId: String) {
        sendMedOppslag { samhandlerService.hentSamhandler(it).let { response ->
            response.copy(success = response.success!!.copy(offentligId = offentligId))
        } }
        assertTssMottaker()
    }

    @ParameterizedTest
    @EnumSource(HentSamhandlerResponseDto.FailureType::class)
    suspend fun `feilrespons fra samhandler bruker TSS_ID`(failure: HentSamhandlerResponseDto.FailureType) {
        sendMedOppslag { HentSamhandlerResponseDto(null, failure) }
        assertTssMottaker()
    }

    @Test
    suspend fun `kansellert oppslag sender ikke til PEN`() {
        assertThrows<CancellationException> {
            sendMedOppslag { throw CancellationException("Kansellert") }
        }
        assertThat(penService.utfoerteSendBrevKall).isEmpty()
    }

    @Test
    suspend fun `standardmottaker er uendret`() {
        sendMedOppslag(mottaker = null) { error("Standardmottaker skal ikke slaas opp") }
        assertThat(penService.utfoerteSendBrevKall.single().first.mottaker).isNull()
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    suspend fun `manuelle adresser er uendret`(utenlandsk: Boolean) {
        val mottaker = if (utenlandsk) {
            Dto.Mottaker.utenlandskAdresse(
                navn = Navn("Mottaker"),
                adresselinje1 = Adresselinje("Foreign street 1"),
                adresselinje2 = Adresselinje("Postal town"),
                adresselinje3 = null,
                landkode = Landkode("SE"),
                manueltAdressertTil = Dto.Mottaker.ManueltAdressertTil.ANNEN,
            )
        } else {
            Dto.Mottaker.norskAdresse(
                navn = Navn("Mottaker"),
                postnummer = NorskPostnummer("0001"),
                poststed = Poststed("Oslo"),
                adresselinje1 = Adresselinje("Postboks 1"),
                adresselinje2 = null,
                adresselinje3 = null,
                manueltAdressertTil = Dto.Mottaker.ManueltAdressertTil.ANNEN,
            )
        }
        sendMedOppslag(mottaker = mottaker) { error("Manuell adresse skal ikke slaas opp") }
        val forventet = if (utenlandsk) {
            Pen.SendRedigerbartBrevRequest.Mottaker(
                type = Pen.SendRedigerbartBrevRequest.Mottaker.Type.UTENLANDSK_ADRESSE,
                utenlandskAdresse = Pen.SendRedigerbartBrevRequest.Mottaker.UtenlandsAdresse(
                    navn = Navn("Mottaker"),
                    landkode = Landkode("SE"),
                    adresselinje1 = Adresselinje("Foreign street 1"),
                    adresselinje2 = Adresselinje("Postal town"),
                    adresselinje3 = null,
                ),
            )
        } else {
            Pen.SendRedigerbartBrevRequest.Mottaker(
                type = Pen.SendRedigerbartBrevRequest.Mottaker.Type.NORSK_ADRESSE,
                norskAdresse = Pen.SendRedigerbartBrevRequest.Mottaker.NorskAdresse(
                    navn = Navn("Mottaker"),
                    postnummer = NorskPostnummer("0001"),
                    poststed = Poststed("Oslo"),
                    adresselinje1 = Adresselinje("Postboks 1"),
                    adresselinje2 = null,
                    adresselinje3 = null,
                ),
            )
        }
        assertThat(penService.utfoerteSendBrevKall.single().first.mottaker).isEqualTo(forventet)
    }

    @Test
    suspend fun `PEN-feil ved organisasjon gir ikke nytt sendeforsoek med TSS_ID`() {
        penService.sendBrevException = PenServiceException("PEN er utilgjengelig")

        assertThrows<PenServiceException> {
            sendMedOppslag { samhandlerService.hentSamhandler(it) }
        }
        assertThat(penService.utfoerteSendBrevKall).hasSize(1)
        assertThat(penService.utfoerteSendBrevKall.single().first.mottaker?.type)
            .isEqualTo(Pen.SendRedigerbartBrevRequest.Mottaker.Type.ORGNR)
    }

    private fun assertTssMottaker() {
        assertThat(penService.utfoerteSendBrevKall.single().first.mottaker).isEqualTo(
            Pen.SendRedigerbartBrevRequest.Mottaker(
                type = Pen.SendRedigerbartBrevRequest.Mottaker.Type.TSS_ID,
                tssId = SAMHANDLER_TSS_ID,
            )
        )
    }

    private suspend fun sendMedOppslag(
        mottaker: Dto.Mottaker? = Dto.Mottaker.samhandler(SAMHANDLER_TSS_ID),
        distribusjon: Distribusjon = Distribusjon.SENTRALPRINT,
        oppslag: suspend (TssId) -> HentSamhandlerResponseDto,
    ) {
        val brev = opprettBrev(mottaker = mottaker).resultOrFail()
        if (distribusjon != Distribusjon.SENTRALPRINT) {
            assertThat(endreDistribusjonstype(brev.info.id, distribusjon)).isSuccess()
        }
        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        val service = object : SamhandlerService by samhandlerService {
            override suspend fun hentSamhandler(idTSSEkstern: TssId) = oppslag(idTSSEkstern)
        }
        val handler = SendBrevHandler(brevtilgang, brevService, brevmalService, sendtBrevMetrikker, service)
        assertThat(withPrincipal(saksbehandler1Principal) {
            handler(SendBrevHandler.Request(brev.info.id, sak1.saksId))
        }).isSuccess()
    }

    @Test
    suspend fun `sender ikke klart brev naar et ubesvart tekstvalg har blitt brukt i brevet`() {
        stageTekstvalgKake(brukt = false)
        val brev = opprettBrev().resultOrFail()
        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()

        // F.eks. endrede fagsystemdata gjør at tekstvalget brukes ved sending.
        stageTekstvalgKake(brukt = true)

        assertThat(sendBrev(brev)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart, _, _>()
        assertThat(penService.utfoerteSendBrevKall).isEmpty()
    }

    @Test
    suspend fun `sender ikke klart v2-brev naar et ubesvart tekstvalg har blitt brukt i brevet`() {
        stageMarkupV2()
        stageTekstvalgKake(brukt = false)
        val brev = opprettBrev(markupVersjon = MarkupVersjon.V2).resultOrFail()
        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()

        stageTekstvalgKake(brukt = true)

        assertThat(sendBrev(brev)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart, _, _> {
            assertThat(it.tekstvalg.map { navn -> navn.verdi }).containsExactly("Velg kake")
        }
        assertThat(penService.utfoerteSendBrevKall).isEmpty()
    }

    @Test
    suspend fun `sender arkivert brev paa nytt uten aa kontrollere tekstvalg`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(arkiverBrev(brev)).isSuccess()
        stageTekstvalgKake(brukt = true)

        assertThat(sendBrev(brev)).isSuccess()
    }

    @Test
    suspend fun `sender policy kontrollerer ikke ferdig redigert innhold for arkivert brev`() {
        val redigertBrevHash = Hash.fromBytes<VersjonertBrev>(byteArrayOf(1))
        val brevdataHash = Hash.fromBytes<BrevdataResponse.Data>(byteArrayOf(2))
        val vedleggHash = Hash.fromBytes<VedleggSnapshot>(byteArrayOf(3))
        val document = Dto.Document(LocalDate.now(), byteArrayOf(), redigertBrevHash, brevdataHash, vedleggHash)
        val archivedLetter = object : BrevredigeringStub() {
            override val journalpostId = JournalpostId(123)
            override val laastForRedigering = true
            override val redigertBrevHash = redigertBrevHash
            override val vedleggHash = vedleggHash
            override val isVedtaksbrev = false
            override val redigertBrev: VersjonertBrev get() = error("Archived letter readiness must not be checked")
        }

        assertThat(sendBrevPolicy.kanSende(archivedLetter, document)).isSuccess()
    }

    @Test
    suspend fun `sender brev naar dokumentrevisjonen er den som ble forhaandsvist`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        val revisjon = hentEllerOpprettPdf(brev).resultOrFail().document.revisjon()

        assertThat(sendBrev(brev, dokumentrevisjon = revisjon)).isSuccess()
        assertThat(penService.utfoerteSendBrevKall).hasSize(1)
    }

    @Test
    suspend fun `sender ikke brev fra gammel forhaandsvisning etter endring av valgte vedlegg`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        val forhaandsvist = hentEllerOpprettPdf(brev).resultOrFail().document

        assertThat(veksleKlarStatus(brev, false)).isSuccess()
        val vedlegg = listOf(AlltidValgbartVedleggBrevkode("kode1", "Visningstekst", setOf()))
        withPrincipal(saksbehandler1Principal) {
            endreValgteVedlegg(EndreValgteVedleggHandler.Request(brev.info.id, sak1.saksId, vedlegg)).resultOrFail()
        }
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        val nyttDokument = hentEllerOpprettPdf(brev).resultOrFail().document
        assertThat(nyttDokument.redigertBrevHash).isEqualTo(forhaandsvist.redigertBrevHash)
        assertThat(nyttDokument.brevdataHash).isEqualTo(forhaandsvist.brevdataHash)

        assertThat(sendBrev(brev, dokumentrevisjon = forhaandsvist.revisjon()))
            .isFailure<SendBrevPolicy.KanIkkeSende.DokumentrevisjonEndret, _, _>()
        assertThat(penService.utfoerteSendBrevKall).isEmpty()
    }

    @Test
    suspend fun `pdf-bytene paavirker ikke dokumentrevisjonen`() {
        val brev = opprettBrev().resultOrFail()
        val dokument = hentEllerOpprettPdf(brev).resultOrFail().document

        assertThat(dokument.copy(pdf = "ny pdf".encodeToByteArray()).revisjon()).isEqualTo(dokument.revisjon())
    }

    @Test
    suspend fun `sender ikke brev naar pdf er rendret paa nytt etter forhaandsvisningen`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        stagePdf("forhåndsvist pdf".encodeToByteArray())
        val forhaandsvist = hentEllerOpprettPdf(brev).resultOrFail().document.revisjon()

        // Endrede fagsystemdata gir en ny pdf uten at selve brevteksten er endret.
        stagePdf("ny pdf".encodeToByteArray())
        penService.pesysBrevdata = brevdataResponseData.copy(brevdata = Api.GeneriskBrevdata().also { it["a"] = "b" })
        assertThat(hentEllerOpprettPdf(brev).resultOrFail().document.revisjon()).isNotEqualTo(forhaandsvist)
        stageTekstvalgKake(brukt = true)
        val renderKall = brevbakerService.renderMarkupKall.size

        assertThat(sendBrev(brev, dokumentrevisjon = forhaandsvist))
            .isFailure<SendBrevPolicy.KanIkkeSende.DokumentrevisjonEndret, _, _>()
        assertThat(brevbakerService.renderMarkupKall).hasSize(renderKall)
        assertThat(penService.utfoerteSendBrevKall).isEmpty()
    }

    @Test
    suspend fun `attestert brev beholder attesteringen naar et nytt tekstvalg hindrer sending`() {
        stageTekstvalgKake(brukt = false)
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1)).resultOrFail()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        assertThat(attester(brev, frigiReservasjon = true)).isSuccess()
        val revisjon = hentEllerOpprettAttesteringPdf(brev).resultOrFail().document.revisjon()

        // F.eks. en ny versjon av malen bruker et tekstvalg som ikke var besvart da brevet ble attestert.
        stageTekstvalgKake(brukt = true)

        assertThat(sendBrev(brev, principal = attestant1Principal, dokumentrevisjon = revisjon))
            .isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart, _, _> {
                assertThat(it.tekstvalg.map { navn -> navn.verdi }).containsExactly("Velg kake")
            }
        assertThat(penService.utfoerteSendBrevKall).isEmpty()
        assertThat(hentBrev(brev.info.id).resultOrFail().info.attestertAv).isEqualTo(attestant1Principal.navIdent)
    }

    @Test
    suspend fun `kan ikke distribuere vedtaksbrev som ikke er attestert`() {
        val brev = opprettBrev(
            saksbehandlerValg = SaksbehandlervalgMap().apply { put("valg1", SaksbehandlervalgVerdi.Boolean(true)) },
            brevkode = Testbrevkoder.VEDTAKSBREV,
            vedtaksId = VedtaksId(1),
        ).resultOrFail()

        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        
        assertThat(sendBrev(brev)).isFailure<SendBrevPolicy.KanIkkeSende.VedtaksbrevIkkeAttestert, _, _>()
    }

    @Test
    suspend fun `kan distribuere vedtaksbrev som er attestert`() {
        brevbakerService.renderPdfKall.clear()

        val brev = opprettBrev(
            saksbehandlerValg = SaksbehandlervalgMap().apply { put("valg1", SaksbehandlervalgVerdi.Boolean(true)) },
            brevkode = Testbrevkoder.VEDTAKSBREV,
            vedtaksId = VedtaksId(1),
        ).resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        assertThat(attester(brev)).isSuccess()
        assertThat(hentEllerOpprettPdf(brev, principal = attestant1Principal)).isSuccess()

        assertThat(sendBrev(brev, principal = attestant1Principal)).isSuccess {
            assertThat(it.journalpostId?.id).isEqualTo(bestillBrevresponse.journalpostId?.id)
        }
        assertThat(penService.utfoerteSendBrevKall.single().first.vedtaksId).isEqualTo(VedtaksId(1))
    }

    @Test
    suspend fun `distribuerer sentralprint brev`() {
        val brev = opprettBrev().resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(sendBrev(brev)).isSuccess()

        penService.verifyHentPesysBrevdata(sak1.saksId, null, Testbrevkoder.INFORMASJONSBREV, PRINCIPAL_NAVENHET_ID)
        penService.verifySendBrev(
            Pen.SendRedigerbartBrevRequest(
                templateDescription = informasjonsbrev,
                dokumentDato = LocalDate.now(),
                saksId = sak1.saksId,
                brevkode = Testbrevkoder.INFORMASJONSBREV,
                enhetsId = PRINCIPAL_NAVENHET_ID,
                pdf = stagetPDF,
                eksternReferanseId = "skribenten:${brev.info.id.id}",
                mottaker = null,
            ), true
        )
    }

    @Test
    suspend fun `distribuerer ikke lokalprint brev`() {
        val brev = opprettBrev().resultOrFail()

        assertThat(endreDistribusjonstype(brev.info.id, Distribusjon.LOKALPRINT)).isSuccess()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(sendBrev(brev)).isSuccess()

        penService.verifyHentPesysBrevdata(sak1.saksId, null, Testbrevkoder.INFORMASJONSBREV, PRINCIPAL_NAVENHET_ID)
        penService.verifySendBrev(
            Pen.SendRedigerbartBrevRequest(
                templateDescription = informasjonsbrev,
                dokumentDato = LocalDate.now(),
                saksId = sak1.saksId,
                brevkode = Testbrevkoder.INFORMASJONSBREV,
                enhetsId = PRINCIPAL_NAVENHET_ID,
                pdf = stagetPDF,
                eksternReferanseId = "skribenten:${brev.info.id.id}",
                mottaker = null,
            ), false
        )
    }

    @Test
    suspend fun `kan ikke sende brev som ikke er markert klar til sending`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(hentEllerOpprettPdf(brev)).isSuccess()

        assertThat(sendBrev(brev)).isFailure<SendBrevPolicy.KanIkkeSende.IkkeLaastForRedigering, _, _>()
    }

    @Test
    suspend fun `kan ikke sende brev hvor pdf har annen hash enn siste brevredigering`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(oppdaterBrev(brevId = brev.info.id, nyttRedigertbrev = brev.redigertBrev.asV1().withSignaturSaksbehandler("en ny signatur"))).isSuccess()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()

        assertThat(sendBrev(brev)).isFailure<SendBrevPolicy.KanIkkeSende.DocumentIkkeForGjeldendeRedigertBrev, _, _>()
    }

    @Test
    suspend fun `arkivert brev men ikke distribuert kan sendes`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(arkiverBrev(brev)).isSuccess()
        assertThat(hentBrev(brev.info.id)).isNotNull()

        assertThat(sendBrev(brev)).isSuccess()
        assertThat(hentBrev(brev.info.id)).isNull()
    }

    @Test
    suspend fun `brev distribueres til annen mottaker`() {
        val mottaker = Dto.Mottaker.samhandler(TssId("987"))
        val brev = opprettBrev(mottaker = mottaker).resultOrFail()
        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        assertThat(sendBrev(brev)).isSuccess()

        penService.verifySendBrev(
            Pen.SendRedigerbartBrevRequest(
                templateDescription = informasjonsbrev,
                dokumentDato = LocalDate.now(),
                saksId = sak1.saksId,
                brevkode = Testbrevkoder.INFORMASJONSBREV,
                enhetsId = PRINCIPAL_NAVENHET_ID,
                pdf = stagetPDF,
                eksternReferanseId = "skribenten:${brev.info.id.id}",
                mottaker = Pen.SendRedigerbartBrevRequest.Mottaker(
                    Pen.SendRedigerbartBrevRequest.Mottaker.Type.TSS_ID,
                    mottaker.tssId,
                    null,
                    null
                )
            ), true
        )
    }

    @Test
    suspend fun `status er ARKIVERT om brev har journalpost`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(arkiverBrev(brev)).isSuccess()

        assertThat(hentBrev(brev.info.id)).isSuccess {
            assertThat(it.info.status).isEqualTo(Dto.BrevStatus.ARKIVERT)
        }
    }

    @Test
    suspend fun `journalpostId fra feilende PEN-kall lagres paa brevet`() {
        val brev = klartBrev()
        penService.sendBrevException = PenAdresseManglerException(JournalpostId(456))

        assertThrows<PenAdresseManglerException> { sendBrev(brev) }

        assertThat(hentBrev(brev.info.id)).isSuccess {
            assertThat(it.info.journalpostId).isEqualTo(JournalpostId(456))
            assertThat(it.info.status).isEqualTo(Dto.BrevStatus.ARKIVERT)
        }
    }

    @Test
    suspend fun `brev er uendret naar PEN feiler uten journalpostId`() {
        val brev = klartBrev()
        penService.sendBrevException = PenServiceException("Noe gikk galt")

        assertThrows<PenServiceException> { sendBrev(brev) }

        assertThat(hentBrev(brev.info.id)).isSuccess {
            assertThat(it.info.journalpostId).isNull()
        }
    }

    @Test
    suspend fun `brev som feilet sending kan slettes naar mottaker har doedsdato`() {
        val brev = klartBrev()
        penService.sendBrevException = PenAdresseManglerException(JournalpostId(456))

        assertThrows<PenAdresseManglerException> { sendBrev(brev) }

        pdlService.brukerContext = Pdl.PersonContext(adressebeskyttelse = false, doedsdato = LocalDate.now())
        assertThat(slettBrev(brev)).isSuccess()
        assertThat(hentBrev(brev.info.id)).isNull()
    }

    private suspend fun klartBrev(): Dto.Brevredigering {
        val brev = opprettBrev().resultOrFail()
        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()
        return brev
    }
}