package no.nav.pensjon.brev.skribenten.db

import no.nav.brev.brevbaker.StableHashCode
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevkode
import no.nav.pensjon.brev.skribenten.brevredigering.application.livssyklus.StatiskFagsystemBrevdata
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Mottaker
import no.nav.pensjon.brev.skribenten.vedlegg.P1RedigerbarDto
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VedleggSnapshot
import no.nav.pensjon.brev.skribenten.common.TekniskVersjon
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.BrevdataResponse
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MarkupVersjon
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertBrev
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertVedlegg
import no.nav.pensjon.brev.skribenten.model.*
import no.nav.pensjon.brev.skribenten.services.EnhetId
import no.nav.pensjon.brevbaker.api.model.AlltidValgbartVedleggBrevkode
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId
import no.nav.pensjon.brevbaker.api.model.LanguageCode
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.dao.id.CompositeIdTable
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.IdTable
import org.jetbrains.exposed.v1.core.dao.id.LongIdTable
import org.jetbrains.exposed.v1.javatime.date
import org.jetbrains.exposed.v1.javatime.timestamp
import org.jetbrains.exposed.v1.json.json
import java.time.Instant
import java.time.LocalDate

object Favourites : Table() {
    val id: Column<Int> = integer("id").autoIncrement()
    val userId: Column<NavIdent> = varchar("User Id", length = 50).transform(::NavIdent, NavIdent::id)
    val letterCode: Column<RedigerbarBrevkode> = varchar("Letter Code", length = 50).transform({ RedigerbarBrevkode(it) }, RedigerbarBrevkode::kode)
    override val primaryKey = PrimaryKey(id, name = "PK_Favourite_ID")
}

// settAnnonsen: nyheten er vist i den åpne varselbjellen. gjennomfoertOmvisningen: brukeren har gått gjennom omvisningen.
object NyhetsvarselstatusTable : CompositeIdTable() {
    val navIdent: Column<EntityID<NavIdent>> = varchar("navIdent", length = 50).transform(::NavIdent, NavIdent::id).entityId()
    val nyhetsvarselId: Column<EntityID<NyhetsvarselId>> =
        varchar("nyhetsvarselId", length = 100).transform(::NyhetsvarselId, NyhetsvarselId::id).entityId()
    val settAnnonsen: Column<Instant?> = timestamp("settAnnonsen").nullable()
    val gjennomfoertOmvisningen: Column<Instant?> = timestamp("gjennomfoertOmvisningen").nullable()

    override val primaryKey = PrimaryKey(navIdent, nyhetsvarselId)
}

object BrevredigeringTable : IdTable<BrevId>() {
    override val id: Column<EntityID<BrevId>> = long("id").transform(::BrevId, BrevId::id).autoIncrement().entityId()
    override val primaryKey = PrimaryKey(id)

    val saksId: Column<SaksId> = long("saksId").index().transform(::SaksId, SaksId::id)
    val vedtaksId: Column<VedtaksId?> = long("vedtaksId").transform(::VedtaksId, VedtaksId::id).nullable()
    val brevkode: Column<RedigerbarBrevkode> = varchar("brevkode", length = 50).index().transform(::RedigerbarBrevkode, RedigerbarBrevkode::kode)
    val spraak: Column<LanguageCode> = varchar("spraak", length = 50).transform(LanguageCode::valueOf, LanguageCode::name)
    val avsenderEnhetId: Column<EnhetId> = varchar("avsenderEnhetId", 50).transform(::EnhetId, EnhetId::value)
    val saksbehandlerValg = kryptertDto<SaksbehandlervalgMap>("saksbehandlerValgKryptert")
    val statiskFagsystemBrevdata: Column<StatiskFagsystemBrevdata?> =
        kryptertDto<StatiskFagsystemBrevdata>("statiskFagsystemBrevdata")
        .nullable()
    val markupVersjon: Column<MarkupVersjon> = short("markupVersion").transform({ MarkupVersjon.fra(it.toInt()) }, { it.versjon.toShort() })
    val redigertBrevKryptert: Column<VersjonertBrev> = kryptertDto<VersjonertBrev>("redigertBrevKryptert")
    val rendretBrevKryptert: Column<VersjonertBrev?> = kryptertDto<VersjonertBrev>("rendretBrevKryptert").nullable()
    val redigertBrevKryptertHash: Column<Hash<VersjonertBrev>> = hashColumn("redigertBrevKryptertHash")
    val tekniskVersjon: Column<TekniskVersjon> = integer("tekniskVersjon").transform(::TekniskVersjon, TekniskVersjon::value).databaseGenerated()
    val laastForRedigering: Column<Boolean> = bool("laastForRedigering")
    val distribusjonstype: Column<Distribusjon> = varchar("distribusjonstype", length = 50).transform(Distribusjon::valueOf, Distribusjon::name)
    val redigeresAvNavIdent: Column<NavIdent?> = varchar("redigeresAvNavIdent", length = 50).transform(::NavIdent, NavIdent::id).nullable()
    val sistRedigertAvNavIdent: Column<NavIdent> = varchar("sistRedigertAvNavIdent", length = 50).transform(::NavIdent, NavIdent::id)
    val opprettetAvNavIdent: Column<NavIdent> = varchar("opprettetAvNavIdent", length = 50).transform(::NavIdent, NavIdent::id).index()
    val opprettet: Column<Instant> = timestamp("opprettet")
    val sistredigert: Column<Instant> = timestamp("sistredigert")
    val sistReservert: Column<Instant?> = timestamp("sistReservert").nullable()
    val journalpostId: Column<JournalpostId?> = long("journalpostId").transform(::JournalpostId, JournalpostId::id).nullable()
    val attestertAvNavIdent: Column<NavIdent?> = varchar("attestertAvNavIdent", length = 50).transform(::NavIdent, NavIdent::id).nullable()
    val brevtype: Column<LetterMetadata.Brevtype> = varchar("brevtype", length = 50).transform(LetterMetadata.Brevtype::valueOf, LetterMetadata.Brevtype::name)
    val leggVedFoersteside: Column<Boolean?> = bool("leggvedfoersteside").nullable()
    val brevmalHash: Column<StableHashCode?> =
        integer("brevmalHash").transform(::StableHashCode, StableHashCode::value).nullable()
}

object DocumentTable : LongIdTable() {
    val brevredigering: Column<EntityID<BrevId>> = reference("brevredigering", BrevredigeringTable.id, onDelete = ReferenceOption.CASCADE).uniqueIndex()
    val dokumentDato: Column<LocalDate> = date("dokumentDato")
    val pdfKryptert: Column<ByteArray> = kryptert("pdfKryptert")
    val redigertBrevHash: Column<Hash<VersjonertBrev>> = hashColumn("redigertBrevHash")
    val brevdataHash: Column<Hash<BrevdataResponse.Data>> = hashColumn("brevdataHash")
    val vedleggHash: Column<Hash<VedleggSnapshot>> = hashColumn("vedleggHash")
}

object MottakerTable : IdTable<BrevId>() {
    override val id: Column<EntityID<BrevId>> = reference("brevredigeringId", BrevredigeringTable.id, onDelete = ReferenceOption.CASCADE).uniqueIndex()
    val adresse: Column<Mottaker.Adresse> = kryptertDto<Mottaker.Adresse>("mottaker")

    override val primaryKey: PrimaryKey = PrimaryKey(id)
}

object P1DataTable : IdTable<BrevId>() {
    override val id: Column<EntityID<BrevId>> = reference("brevredigeringId", BrevredigeringTable.id, onDelete = ReferenceOption.CASCADE).uniqueIndex()
    val p1data: Column<P1RedigerbarDto> = kryptertDto<P1RedigerbarDto>("p1data")

    override val primaryKey: PrimaryKey = PrimaryKey(id)
}

object RedigertVedleggTable : CompositeIdTable() {
    val brevredigering: Column<EntityID<BrevId>> =
        reference("brevredigeringId", BrevredigeringTable.id, onDelete = ReferenceOption.CASCADE)
    val vedleggId: Column<EntityID<VedleggId>> =
        varchar("vedleggId", 50).transform(::VedleggId, VedleggId::id).entityId()
    val redigertVedleggKryptert: Column<VersjonertVedlegg> = kryptertDto<VersjonertVedlegg>("redigertVedleggKryptert")
    val redigertVedleggKryptertHash: Column<Hash<VersjonertVedlegg>> = hashColumn("redigertVedleggKryptertHash")
    val tekniskVersjon: Column<TekniskVersjon> = integer("tekniskVersjon").transform(::TekniskVersjon, TekniskVersjon::value).databaseGenerated()
    val rendretVedlegg: Column<VersjonertVedlegg?> = kryptertDto<VersjonertVedlegg>("rendretVedlegg").nullable()
    val rendretVedleggHash: Column<StableHashCode?> =
        integer("rendretVedleggHash").transform(::StableHashCode, StableHashCode::value).nullable()

    override val primaryKey = PrimaryKey(brevredigering, vedleggId)

    init {
        addIdColumn(brevredigering)
    }
}

object OneShotJobTable : IdTable<String>() {
    override val id: Column<EntityID<String>> = varchar("name", 255).entityId()
    val tekniskVersjon: Column<TekniskVersjon> = integer("tekniskVersjon").transform(::TekniskVersjon, TekniskVersjon::value).databaseGenerated()
    val completedAt: Column<Instant?> = timestamp("completedAt").nullable()
    override val primaryKey: PrimaryKey = PrimaryKey(id)
}

object ValgteVedleggTable : IdTable<BrevId>() {
    override val id: Column<EntityID<BrevId>> = reference("brevredigeringId", BrevredigeringTable.id, onDelete = ReferenceOption.CASCADE).uniqueIndex()
    val valgteVedlegg = json<List<AlltidValgbartVedleggBrevkode>>("valgtevedlegg", databaseObjectMapper::writeValueAsString, ::readJsonString)

    override val primaryKey: PrimaryKey = PrimaryKey(id)
}