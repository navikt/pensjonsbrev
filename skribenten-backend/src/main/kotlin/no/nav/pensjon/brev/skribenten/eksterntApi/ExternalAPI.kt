package no.nav.pensjon.brev.skribenten.eksterntApi

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.brev.BrevLandmodell
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevkode
import no.nav.pensjon.brev.skribenten.brevredigering.application.livssyklus.StatiskFagsystemBrevdata
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Adresselinje
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Navn
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Poststed
import no.nav.pensjon.brev.skribenten.brevredigering.domain.TssId
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.SpraakKode
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.Dto.Mottaker.ManueltAdressertTil
import no.nav.pensjon.brev.skribenten.model.JournalpostId
import no.nav.pensjon.brev.skribenten.model.NavIdent
import no.nav.pensjon.brev.skribenten.model.NorskPostnummer
import no.nav.pensjon.brev.skribenten.model.SaksId
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.model.VedtaksId
import no.nav.pensjon.brev.skribenten.services.EnhetId
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import java.time.Instant

object ExternalAPI {
    data class BrevInfo(
        val url: String,
        val id: BrevId,
        val saksId: SaksId,
        val vedtaksId: VedtaksId?,
        val journalpostId: JournalpostId?,
        val brevkode: RedigerbarBrevkode,
        val tittel: String,
        val brevtype: LetterMetadata.Brevtype,
        val avsenderEnhetsId: EnhetId,
        val spraak: SpraakKode,
        val opprettetAv: NavIdent,
        val sistRedigertAv: NavIdent,
        val redigeresAv: NavIdent?,
        val opprettet: Instant,
        val sistRedigert: Instant,
        val overstyrtMottaker: Mottakerrespons?,
        val status: BrevStatus,
    )

    data class OpprettBrevRequest(
        val saksId: SaksId,
        val brevkode: RedigerbarBrevkode,
        val spraak: SpraakKode,
        val avsenderEnhetsId: EnhetId,
        val saksbehandlerValg: SaksbehandlervalgMap?,
        val statiskFagsystemBrevdata: StatiskFagsystemBrevdata?,
        val reserverForRedigering: Boolean?,
        val vedtaksId: VedtaksId?,
        val overstyrtMottaker: OverstyrtMottaker? = null,
    )

    data class OpprettetBrev(
        val brevId: BrevId,
        val sakId: SaksId,
    )

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
    @JsonSubTypes(
        JsonSubTypes.Type(OverstyrtMottaker.Samhandler::class, name = "Samhandler"),
        JsonSubTypes.Type(OverstyrtMottaker.NorskAdresse::class, name = "NorskAdresse"),
        JsonSubTypes.Type(OverstyrtMottaker.UtenlandskAdresse::class, name = "UtenlandskAdresse"),
        JsonSubTypes.Type(Mottakerrespons.Organisasjon::class, name = "Organisasjon"),
    )
    sealed interface Mottakerrespons {
        data class Organisasjon(val organisasjonsnummer: String, val navn: String) : Mottakerrespons
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
    @JsonSubTypes(
        JsonSubTypes.Type(OverstyrtMottaker.Samhandler::class, name = "Samhandler"),
        JsonSubTypes.Type(OverstyrtMottaker.NorskAdresse::class, name = "NorskAdresse"),
        JsonSubTypes.Type(OverstyrtMottaker.UtenlandskAdresse::class, name = "UtenlandskAdresse"),
    )
    sealed class OverstyrtMottaker : Mottakerrespons {
        data class Samhandler(val tssId: TssId) : OverstyrtMottaker()
        data class NorskAdresse(
            val navn: Navn,
            val postnummer: NorskPostnummer,
            val poststed: Poststed,
            val adresselinje1: Adresselinje?,
            val adresselinje2: Adresselinje?,
            val adresselinje3: Adresselinje?,
            val manueltAdressertTil: ManueltAdressertTil? = null,
        ) : OverstyrtMottaker()

        // landkode: To-bokstavers landkode ihht iso3166-1 alfa-2
        data class UtenlandskAdresse(
            val navn: Navn,
            val adresselinje1: Adresselinje,
            val adresselinje2: Adresselinje?,
            val adresselinje3: Adresselinje?,
            val landkode: BrevLandmodell.Landkode,
            val manueltAdressertTil: ManueltAdressertTil? = null,
        ) : OverstyrtMottaker()
    }

    enum class BrevStatus {
        KLADD,
        ATTESTERING,
        KLAR,
        ARKIVERT,
    }
}