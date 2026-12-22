package no.nav.pensjon.brev.skribenten.model

import com.fasterxml.jackson.annotation.*
import no.nav.brev.BrevLandmodell.Landkode
import no.nav.pensjon.brev.api.model.maler.*
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Adresselinje
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MarkupVersjon
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertBrev
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Navn
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Poststed
import no.nav.pensjon.brev.skribenten.brevredigering.domain.TssId
import no.nav.pensjon.brev.skribenten.db.Hash
import no.nav.pensjon.brev.skribenten.fagsystem.Fagsak
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.*
import no.nav.pensjon.brev.skribenten.letter.Edit
import no.nav.pensjon.brev.skribenten.model.Dto.Mottaker.ManueltAdressertTil
import no.nav.pensjon.brev.skribenten.services.*
import no.nav.pensjon.brevbaker.api.model.*
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import java.time.*

object Api {
    class GeneriskBrevdata : LinkedHashMap<String, Any?>(), BrevbakerBrevdata, FagsystemBrevdata, SaksbehandlervalgIDSL

    data class UserInfo(val name: String, val navident: NavIdent, val erAttestant: Boolean)

    data class Nyhetsvarsler(val settAnnonsen: List<NyhetsvarselId>, val gjennomfoertOmvisningen: List<NyhetsvarselId>)

    data class FeatureToggleResponse(val enabled: Boolean)

    data class OpprettBrevRequest(
        val brevkode: RedigerbarBrevkode,
        val spraak: SpraakKode,
        val avsenderEnhetsId: EnhetId,
        val saksbehandlerValg: SaksbehandlervalgMap,
        val reserverForRedigering: Boolean?,
        val mottaker: OverstyrtMottaker?,
        val vedtaksId: VedtaksId?,
    )

    data class OppdaterBrevRequest(
        val saksbehandlerValg: SaksbehandlervalgMap,
        val redigertBrev: Edit.Letter,
    )

    data class DelvisOppdaterBrevRequest(
        val alltidValgbareVedlegg: List<AlltidValgbartVedleggBrevkode>? = null,
    )

    data class OppdaterAttesteringRequest(
        val redigertBrev: Edit.Letter,
    )

    data class OppdaterKlarStatusRequest(val klar: Boolean)
    data class TekstvalgKontrollResponse(val ubesvarteTekstvalg: List<String>)
    data class DistribusjonstypeRequest(val distribusjon: Distribusjon)
    data class OppdaterMottakerRequest(val mottaker: OverstyrtMottaker)
    data class ValgteVedleggRequest(val valgteVedlegg: List<AlltidValgbartVedleggBrevkode>)
    data class RedigertVedleggRequest(val redigertVedlegg: Edit.Attachment)

    data class BrevInfo(
        val id: BrevId,
        val saksId: SaksId,
        val opprettetAv: NavAnsatt,
        val opprettet: Instant,
        val sistredigertAv: NavAnsatt,
        val sistredigert: Instant,
        val brevkode: RedigerbarBrevkode,
        val brevtittel: String,
        val brevtype: LetterMetadata.Brevtype,
        val status: BrevStatus,
        val distribusjonstype: Distribusjon,
        val mottaker: OverstyrtMottaker?,
        val avsenderEnhet: NavEnhet,
        val spraak: SpraakKode,
        val journalpostId: JournalpostId?,
        val vedtaksId: VedtaksId?,
        val leggVedFoersteside: Boolean?,
        val markupVersjon: MarkupVersjon,
    )

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
    @JsonSubTypes(
        JsonSubTypes.Type(BrevStatus.Kladd::class, name = "Kladd"),
        JsonSubTypes.Type(BrevStatus.UnderRedigering::class, name = "UnderRedigering"),
        JsonSubTypes.Type(BrevStatus.Attestering::class, name = "Attestering"),
        JsonSubTypes.Type(BrevStatus.Klar::class, name = "Klar"),
        JsonSubTypes.Type(BrevStatus.Arkivert::class, name = "Arkivert"),
    )
    sealed class BrevStatus {
        data object Kladd : BrevStatus()
        data class UnderRedigering(val redigeresAv: NavAnsatt) : BrevStatus()
        data object Attestering : BrevStatus()
        data class Klar(val attestertAv: NavAnsatt? = null) : BrevStatus()
        data object Arkivert : BrevStatus()
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
    @JsonSubTypes(
        JsonSubTypes.Type(OverstyrtMottaker.Samhandler::class, name = "Samhandler"),
        JsonSubTypes.Type(OverstyrtMottaker.Organisasjon::class, name = "Organisasjon"),
        JsonSubTypes.Type(OverstyrtMottaker.NorskAdresse::class, name = "NorskAdresse"),
        JsonSubTypes.Type(OverstyrtMottaker.UtenlandskAdresse::class, name = "UtenlandskAdresse"),
    )
    sealed interface OverstyrtMottaker {
        data class Samhandler(val tssId: TssId, val navn: Navn?) : OverstyrtMottaker
        data class Organisasjon(val organisasjonsnummer: String, val navn: String? = null) : OverstyrtMottaker
        data class NorskAdresse(
            val navn: Navn,
            val postnummer: NorskPostnummer,
            val poststed: Poststed,
            val adresselinje1: Adresselinje?,
            val adresselinje2: Adresselinje?,
            val adresselinje3: Adresselinje?,
            val manueltAdressertTil: ManueltAdressertTil?,
        ) : OverstyrtMottaker

        // landkode: To-bokstavers landkode ihht iso3166-1 alfa-2
        data class UtenlandskAdresse(
            val navn: Navn,
            val adresselinje1: Adresselinje,
            val adresselinje2: Adresselinje?,
            val adresselinje3: Adresselinje?,
            val landkode: Landkode,
            val manueltAdressertTil: ManueltAdressertTil?,
        ) : OverstyrtMottaker
    }

    data class BrevResponse(
        val info: BrevInfo,
        val redigertBrev: Edit.Letter,
        val redigertBrevHash: Hash<VersjonertBrev>,
        val saksbehandlerValg: SaksbehandlervalgMap,
        val propertyUsage: Set<LetterMarkupWithDataUsage.Property>?,
        val valgteVedlegg: List<AlltidValgbartVedleggBrevkode>?,
        val kanFletteEndringer: Boolean,
    )

    data class ReservasjonResponse(
        val vellykket: Boolean,
        val reservertAv: NavAnsatt,
        val timestamp: Instant,
        val expiresIn: Duration,
        val redigertBrevHash: Hash<VersjonertBrev>,
    )

    data class PdfResponse(
        val pdf: ByteArray,
        val rendretBrevErEndret: Boolean,
        val dokumentrevisjon: String,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as PdfResponse

            if (rendretBrevErEndret != other.rendretBrevErEndret) return false
            if (!pdf.contentEquals(other.pdf)) return false
            if (dokumentrevisjon != other.dokumentrevisjon) return false

            return true
        }

        override fun hashCode(): Int {
            var result = rendretBrevErEndret.hashCode()
            result = 31 * result + pdf.contentHashCode()
            result = 31 * result + dokumentrevisjon.hashCode()
            return result
        }
    }

    data class NavAnsatt(val id: NavIdent, val navn: String?)

    data class BestillBrevResponse(
        val journalpostId: JournalpostId?,
        val error: Error?,
    ) {
        data class Error(val brevIkkeStoettet: String?, val tekniskgrunn: String?, val beskrivelse: String?)
    }

    data class SakContext(
        val sak: Fagsak,
        val brevmalKoder: List<String>,
    )

    data class BrukerStatus(
        val adressebeskyttelse: Boolean,
        val doedsfall: LocalDate?,
        val erSkjermet: Boolean,
        val vergemaal: Boolean,
    )

    data class Brevmal(
        val name: String,
        val id: String,
        val brevsystem: BrevSystem,
        val spraak: List<SpraakKode>,
        val brevkategori: String?,
        val dokumentkategoriCode: BrevdataDto.DokumentkategoriCode?,
        val redigerbart: Boolean,
        val redigerbarBrevtittel: Boolean,
        val automatiskExstream: Boolean,
    )

    data class BestillExstreamBrevRequest(
        val brevkode: String,
        val spraak: SpraakKode,
        val vedtaksId: VedtaksId? = null,
        val idTSSEkstern: String? = null,
        val brevtittel: String? = null,
        val enhetsId: EnhetId,
    )

    data class BestillEblankettRequest(
        val brevkode: String,
        val landkode: String,
        val mottakerText: String,
        val enhetsId: EnhetId,
    )

    data class BestillOgRedigerBrevResponse(
        val url: String? = null,
        val journalpostId: JournalpostId? = null,
        val failureType: FailureType? = null,
    ) {
        enum class FailureType {
            EXSTREAM_BESTILLING_MANGLER_OBLIGATORISK_INPUT,
            EXSTREAM_REDIGERING_GENERELL,
            FERDIGSTILLING_TIMEOUT,
            SAF_ERROR,
            SKRIBENTEN_INTERNAL_ERROR,
            ENHET_UNAUTHORIZED,
            NAVANSATT_MANGLER_NAVN,
        }
    }

    data class BestillExstreamAutobrevResponse(
        val journalpostId: JournalpostId? = null,
        val failureType: BestillOgRedigerBrevResponse.FailureType? = null,
    )

    data class OppdaterFoerstesideRequest(
        val leggVedFoersteside: Boolean,
    )
}