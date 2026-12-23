package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.brev.brevbaker.StableHashCode
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevkode
import no.nav.pensjon.brev.skribenten.brevredigering.application.livssyklus.StatiskFagsystemBrevdata
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.db.Hash
import no.nav.pensjon.brev.skribenten.model.*
import no.nav.pensjon.brev.skribenten.services.EnhetId
import no.nav.pensjon.brev.skribenten.services.notYetStubbed
import no.nav.pensjon.brev.skribenten.vedlegg.P1Data
import no.nav.pensjon.brevbaker.api.model.*
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import java.time.Instant

open class BrevredigeringStub : Brevredigering {
    override val id: EntityID<BrevId> get() = notYetStubbed()
    override val saksId: SaksId get() = notYetStubbed()
    override val vedtaksId: VedtaksId get() = notYetStubbed()
    override val brevkode: RedigerbarBrevkode get() = notYetStubbed()
    override val spraak: LanguageCode get() = notYetStubbed()
    override val avsenderEnhetId: EnhetId get() = notYetStubbed()
    override val saksbehandlerValg: SaksbehandlervalgMap get() = notYetStubbed()
    override val statiskFagsystemBrevdata: StatiskFagsystemBrevdata? get() = notYetStubbed()
    override val markupVersjon: MarkupVersjon get() = notYetStubbed()
    override val redigertBrev: VersjonertBrev get() = notYetStubbed()
    override val redigertBrevHash: Hash<VersjonertBrev> get() = notYetStubbed()
    override val rendretBrev: VersjonertBrev? get() = notYetStubbed()
    override val laastForRedigering: Boolean get() = notYetStubbed()
    override val distribusjonstype: Distribusjon get() = notYetStubbed()
    override val redigeresAv: NavIdent get() = notYetStubbed()
    override val sistRedigertAv: NavIdent get() = notYetStubbed()
    override val opprettetAv: NavIdent get() = notYetStubbed()
    override val opprettet: Instant get() = notYetStubbed()
    override val sistredigert: Instant get() = notYetStubbed()
    override val sistReservert: Instant get() = notYetStubbed()
    override val journalpostId: JournalpostId? get() = notYetStubbed()
    override var document: Dto.Document? = null
    override val mottaker: Dto.Mottaker get() = notYetStubbed()
    override val p1Data: P1Data get() = notYetStubbed()
    override val valgteVedlegg: List<AlltidValgbartVedleggBrevkode> get() = notYetStubbed()
    override val attestertAvNavIdent: NavIdent get() = notYetStubbed()
    override val brevtype: LetterMetadata.Brevtype get() = notYetStubbed()
    override val isVedtaksbrev: Boolean get() = notYetStubbed()
    override val redigerteVedlegg: List<Dto.RedigertVedlegg> get() = notYetStubbed()
    override val vedleggHash: Hash<VedleggSnapshot> get() = notYetStubbed()
    override val leggVedFoersteside: Boolean? get() = notYetStubbed()
    override val brevmalHash get() = notYetStubbed()

    override fun gjeldendeReservasjon(policy: BrevreservasjonPolicy): Reservasjon? = notYetStubbed()
    override fun reserver(fra: Instant, saksbehandler: NavIdent, policy: BrevreservasjonPolicy): Outcome<Reservasjon, BrevreservasjonPolicy.ReservertAvAnnen> = notYetStubbed()
    override fun frigiReservasjon() = notYetStubbed()
    override fun oppdaterRedigertBrev(nyttRedigertbrev: VersjonertBrev, av: NavIdent): Unit = notYetStubbed()
    override fun tilbakestillRedigertBrev(nyttRedigertbrev: VersjonertBrev, av: NavIdent, brevmalHash: StableHashCode) =
        notYetStubbed()
    override fun markerSomKlar(): Unit = notYetStubbed()
    override fun markerSomKladd(): Unit = notYetStubbed()
    override fun markerSomArkivert(journalpostId: JournalpostId): Unit = notYetStubbed()
    override fun attester(avNavIdent: NavIdent, attesterendeSignatur: String): Unit = notYetStubbed()
    override fun mergeRendretBrev(rendretBrev: VersjonertMarkup): Unit = notYetStubbed()
    override fun flettUtenAaOppdatereLagretBrev(rendretBrev: VersjonertMarkup): VersjonertBrev = notYetStubbed()
    override fun settRendretBrev(rendretBrev: VersjonertMarkup): Unit = notYetStubbed()
    override fun mergeRendredeVedlegg(rendredeVedlegg: Map<VedleggId, VersjonertVedleggMarkup>): Unit = notYetStubbed()
    override fun mergeRendredeVedleggMedUendretHash(rendredeVedlegg: Map<VedleggId, VersjonertVedleggMarkup>): Unit =
        notYetStubbed()
    override fun harUendretBrevmal(rendretBrevmalHash: StableHashCode): Boolean = notYetStubbed()
    override fun oppdaterSakspartOgSignatur(rendretBrev: VersjonertMarkup): Unit = notYetStubbed()
    override fun settMottaker(mottakerDto: Dto.Mottaker?, annenMottakerNavn: String?) = notYetStubbed()
    override fun tilbakestillSaksbehandlerValg(modelSpec: TemplateModelSpecification) = notYetStubbed()
    override fun toDto(
        brevreservasjonPolicy: BrevreservasjonPolicy,
        coverage: Set<LetterMarkupWithDataUsage.Property>?,
        kanFletteEndringer: Boolean,
    ): Dto.Brevredigering = notYetStubbed()
    override fun toBrevInfo(brevreservasjonPolicy: BrevreservasjonPolicy): Dto.BrevInfo = notYetStubbed()
}