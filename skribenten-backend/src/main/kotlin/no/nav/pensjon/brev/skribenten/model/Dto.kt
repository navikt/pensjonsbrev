package no.nav.pensjon.brev.skribenten.model

import io.ktor.server.plugins.BadRequestException
import no.nav.brev.BrevLandmodell.Landkode
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevkode
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Adresselinje
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MottakerType
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Navn
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Poststed
import no.nav.pensjon.brev.skribenten.brevredigering.domain.TssId
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VedleggSnapshot
import no.nav.pensjon.brev.skribenten.db.Hash
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.BrevdataResponse
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MarkupVersjon
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertBrev
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertVedlegg
import no.nav.pensjon.brev.skribenten.model.Dto.Mottaker.Companion.norskAdresse
import no.nav.pensjon.brev.skribenten.model.Dto.Mottaker.Companion.samhandler
import no.nav.pensjon.brev.skribenten.model.Dto.Mottaker.Companion.utenlandskAdresse
import no.nav.pensjon.brev.skribenten.services.EnhetId
import no.nav.pensjon.brevbaker.api.model.AlltidValgbartVedleggBrevkode
import no.nav.pensjon.brevbaker.api.model.BrevbakerType
import no.nav.pensjon.brevbaker.api.model.LanguageCode
import no.nav.pensjon.brevbaker.api.model.LetterMarkupWithDataUsage
import java.time.Instant
import java.time.LocalDate

object Dto {
    data class Brevredigering(
        val info: BrevInfo,
        val redigertBrev: VersjonertBrev,
        val redigertBrevHash: Hash<VersjonertBrev>,
        val saksbehandlerValg: SaksbehandlervalgMap,
        val propertyUsage: Set<LetterMarkupWithDataUsage.Property>?,
        val valgteVedlegg: List<AlltidValgbartVedleggBrevkode>?,
        val kanFletteEndringer: Boolean,
    )

    data class BrevInfo(
        val id: BrevId,
        val saksId: SaksId,
        val vedtaksId: VedtaksId?,
        val opprettetAv: NavIdent,
        val opprettet: Instant,
        val sistredigertAv: NavIdent,
        val sistredigert: Instant,
        val redigeresAv: NavIdent?,
        val sistReservert: Instant?,
        val brevkode: RedigerbarBrevkode,
        val laastForRedigering: Boolean,
        val distribusjonstype: Distribusjon,
        val mottaker: Mottaker?,
        val avsenderEnhetId: EnhetId,
        val spraak: LanguageCode,
        val journalpostId: JournalpostId?,
        val attestertAv: NavIdent?,
        val status: BrevStatus,
        val leggVedFoersteside: Boolean?,
        val markupVersjon: MarkupVersjon,
    )

    enum class BrevStatus {
        KLADD, ATTESTERING, KLAR, ARKIVERT
    }

    data class RedigertVedlegg(
        val vedleggId: BrevbakerType.VedleggId,
        val redigertVedlegg: VersjonertVedlegg,
    )

    data class Document(
        val dokumentDato: LocalDate,
        val pdf: ByteArray,
        val redigertBrevHash: Hash<VersjonertBrev>,
        val brevdataHash: Hash<BrevdataResponse.Data>,
        val vedleggHash: Hash<VedleggSnapshot>,
    ) {
        fun revisjon(): Dokumentrevisjon = Dokumentrevisjon("$redigertBrevHash$vedleggHash$brevdataHash")

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as Document

            if (dokumentDato != other.dokumentDato) return false
            if (!pdf.contentEquals(other.pdf)) return false
            if (redigertBrevHash != other.redigertBrevHash) return false
            if (brevdataHash != other.brevdataHash) return false
            if (vedleggHash != other.vedleggHash) return false

            return true
        }

        override fun hashCode(): Int {
            var result = dokumentDato.hashCode()
            result = 31 * result + pdf.contentHashCode()
            result = 31 * result + redigertBrevHash.hashCode()
            result = 31 * result + brevdataHash.hashCode()
            result = 31 * result + vedleggHash.hashCode()
            return result
        }
    }

    @JvmInline
    value class Dokumentrevisjon(val verdi: String)

    data class HentDocumentResult(
        val document: Document,
        val rendretBrevErEndret: Boolean,
    )

    data class SendBrevResult(
        val journalpostId: JournalpostId?,
        val error: Pen.BestillBrevResponse.Error?,
    )

    @ConsistentCopyVisibility
    data class Mottaker private constructor(
        val type: MottakerType,
        val tssId: TssId? = null,
        val navn: Navn? = null,
        val postnummer: NorskPostnummer? = null,
        val poststed: Poststed? = null,
        val adresselinje1: Adresselinje? = null,
        val adresselinje2: Adresselinje? = null,
        val adresselinje3: Adresselinje? = null,
        val landkode: Landkode? = null,
        val manueltAdressertTil: ManueltAdressertTil,
        val organisasjon: Organisasjonsmottaker? = null,
    ) {
        companion object {
            internal fun organisasjon(organisasjonsnummer: OrgNr) = Mottaker(
                type = MottakerType.ORGANISASJON,
                manueltAdressertTil = ManueltAdressertTil.IKKE_RELEVANT,
                organisasjon = Organisasjonsmottaker(organisasjonsnummer),
            )

            fun samhandler(tssId: TssId) = Mottaker(
                type = MottakerType.SAMHANDLER,
                tssId = tssId,
                manueltAdressertTil = ManueltAdressertTil.IKKE_RELEVANT
            )

            fun norskAdresse(
                navn: Navn,
                postnummer: NorskPostnummer,
                poststed: Poststed,
                adresselinje1: Adresselinje?,
                adresselinje2: Adresselinje?,
                adresselinje3: Adresselinje?,
                manueltAdressertTil: ManueltAdressertTil,
            ) = Mottaker(
                type = MottakerType.NORSK_ADRESSE,
                navn = navn,
                postnummer = postnummer,
                poststed = poststed,
                adresselinje1 = adresselinje1,
                adresselinje2 = adresselinje2,
                adresselinje3 = adresselinje3,
                manueltAdressertTil = manueltAdressertTil,
            )

            fun utenlandskAdresse(
                navn: Navn,
                adresselinje1: Adresselinje,
                adresselinje2: Adresselinje?,
                adresselinje3: Adresselinje?,
                landkode: Landkode,
                manueltAdressertTil: ManueltAdressertTil,
            ) = Mottaker(
                type = MottakerType.UTENLANDSK_ADRESSE,
                navn = navn,
                adresselinje1 = adresselinje1,
                adresselinje2 = adresselinje2,
                adresselinje3 = adresselinje3,
                landkode = landkode,
                manueltAdressertTil = manueltAdressertTil,
            )
        }

        enum class ManueltAdressertTil{
            BRUKER,
            ANNEN,
            IKKE_RELEVANT
        }
    }
}

data class Organisasjonsmottaker(val organisasjonsnummer: OrgNr)

internal fun organisasjonsmottakerFraApi(organisasjonsnummer: String): Dto.Mottaker =
    Dto.Mottaker.organisasjon(
        OrgNr.validert(organisasjonsnummer.trim()) ?: throw BadRequestException("Oppgi et gyldig organisasjonsnummer")
    )

fun Api.OverstyrtMottaker.toDto(): Dto.Mottaker =
    when (this) {
        is Api.OverstyrtMottaker.Samhandler -> samhandler(tssId)
        is Api.OverstyrtMottaker.Organisasjon -> organisasjonsmottakerFraApi(organisasjonsnummer)
        is Api.OverstyrtMottaker.NorskAdresse -> norskAdresse(
            navn = navn,
            postnummer = postnummer,
            poststed = poststed,
            adresselinje1 = adresselinje1,
            adresselinje2 = adresselinje2,
            adresselinje3 = adresselinje3,
            manueltAdressertTil = manueltAdressertTil?: Dto.Mottaker.ManueltAdressertTil.BRUKER,
        )
        is Api.OverstyrtMottaker.UtenlandskAdresse -> utenlandskAdresse(
            navn = navn,
            adresselinje1 = adresselinje1,
            adresselinje2 = adresselinje2,
            adresselinje3 = adresselinje3,
            landkode = landkode,
            manueltAdressertTil = manueltAdressertTil?: Dto.Mottaker.ManueltAdressertTil.BRUKER,
        )
    }

@JvmInline
value class NorskPostnummer(val value: String) {
    init {
        valider()
    }

    fun valider() = require(value.matches(regex)) {
        "Norske postnummer skal være fire siffer, men dette var ${value.length}: $value"
    }

    override fun toString() = value

    companion object {
        private val regex = Regex("^[0-9]{4}$")
    }
}