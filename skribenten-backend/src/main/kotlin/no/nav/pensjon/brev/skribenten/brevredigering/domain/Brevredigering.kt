package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.brev.brevbaker.StableHashCode
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevkode
import no.nav.pensjon.brev.skribenten.brevredigering.application.livssyklus.StatiskFagsystemBrevdata
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.db.*
import no.nav.pensjon.brev.skribenten.model.*
import no.nav.pensjon.brev.skribenten.services.EnhetId
import no.nav.pensjon.brev.skribenten.vedlegg.P1Data
import no.nav.pensjon.brevbaker.api.model.*
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.dao.Entity
import org.jetbrains.exposed.v1.dao.EntityClass
import org.slf4j.LoggerFactory
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val logger = LoggerFactory.getLogger(BrevredigeringEntity::class.java)

interface Brevredigering {
    val id: EntityID<BrevId>
    val saksId: SaksId
    val vedtaksId: VedtaksId?
    val brevkode: RedigerbarBrevkode
    val spraak: LanguageCode
    val avsenderEnhetId: EnhetId
    val saksbehandlerValg: SaksbehandlervalgMap
    val statiskFagsystemBrevdata: StatiskFagsystemBrevdata?
    val markupVersjon: MarkupVersjon
    val redigertBrev: VersjonertBrev
    val redigertBrevHash: Hash<VersjonertBrev>
    val rendretBrev: VersjonertBrev?

    /**
     * Denne burde få et bedre navn.
     * Semantikken er at kladden er ferdig, og brevet er klart til sending eller attestring,
     * avhengig av om det er informasjonsbrev eller vedtaksbrev.
     */
    val laastForRedigering: Boolean
    val distribusjonstype: Distribusjon
    val redigeresAv: NavIdent?
    val sistRedigertAv: NavIdent
    val opprettetAv: NavIdent
    val opprettet: Instant
    val sistredigert: Instant
    val sistReservert: Instant?
    val journalpostId: JournalpostId?
    var document: Dto.Document?
    val mottaker: Dto.Mottaker?
    val p1Data: P1Data?
    val valgteVedlegg: List<AlltidValgbartVedleggBrevkode>
    val attestertAvNavIdent: NavIdent?
    val brevtype: LetterMetadata.Brevtype
    val isVedtaksbrev: Boolean
    val redigerteVedlegg: List<Dto.RedigertVedlegg>
    val vedleggHash: Hash<VedleggSnapshot>
    val leggVedFoersteside: Boolean?
    val brevmalHash: StableHashCode?

    fun gjeldendeReservasjon(policy: BrevreservasjonPolicy): Reservasjon?
    fun reserver(
        fra: Instant,
        saksbehandler: NavIdent,
        policy: BrevreservasjonPolicy
    ): Outcome<Reservasjon, BrevreservasjonPolicy.ReservertAvAnnen>
    fun frigiReservasjon()

    fun oppdaterRedigertBrev(nyttRedigertbrev: VersjonertBrev, av: NavIdent)
    fun tilbakestillRedigertBrev(nyttRedigertbrev: VersjonertBrev, av: NavIdent, brevmalHash: StableHashCode)
    fun markerSomKlar()
    fun markerSomKladd()
    fun markerSomArkivert(journalpostId: JournalpostId)
    fun attester(avNavIdent: NavIdent, attesterendeSignatur: String)
    fun mergeRendretBrev(rendretBrev: VersjonertMarkup)
    fun flettUtenAaOppdatereLagretBrev(rendretBrev: VersjonertMarkup): VersjonertBrev
    fun settRendretBrev(rendretBrev: VersjonertMarkup)
    fun mergeRendredeVedlegg(rendredeVedlegg: Map<VedleggId, VersjonertVedleggMarkup>)
    fun mergeRendredeVedleggMedUendretHash(rendredeVedlegg: Map<VedleggId, VersjonertVedleggMarkup>)
    fun harUendretBrevmal(rendretBrevmalHash: StableHashCode): Boolean
    fun oppdaterSakspartOgSignatur(rendretBrev: VersjonertMarkup)
    fun settMottaker(mottakerDto: Dto.Mottaker?, annenMottakerNavn: String?)
    fun tilbakestillSaksbehandlerValg(modelSpec: TemplateModelSpecification)
    fun toDto(
        brevreservasjonPolicy: BrevreservasjonPolicy,
        coverage: Set<LetterMarkupWithDataUsage.Property>?,
        kanFletteEndringer: Boolean = true,
    ): Dto.Brevredigering
    fun toBrevInfo(brevreservasjonPolicy: BrevreservasjonPolicy): Dto.BrevInfo
}

class BrevredigeringEntity(id: EntityID<BrevId>) : Entity<BrevId>(id), Brevredigering {
    override var saksId by BrevredigeringTable.saksId
        private set
    // Det er forventet at vedtaksId kun har verdi om brevet er i vedtakskontekst
    override var vedtaksId by BrevredigeringTable.vedtaksId
        private set
    override var brevkode by BrevredigeringTable.brevkode
        private set
    override var spraak by BrevredigeringTable.spraak
        private set
    override var avsenderEnhetId by BrevredigeringTable.avsenderEnhetId
        private set
    override var saksbehandlerValg by BrevredigeringTable.saksbehandlerValg
    override var statiskFagsystemBrevdata by BrevredigeringTable.statiskFagsystemBrevdata
        private set
    override var markupVersjon by BrevredigeringTable.markupVersjon
        private set
    override var redigertBrev by BrevredigeringTable.redigertBrevKryptert.writeHashTo(BrevredigeringTable.redigertBrevKryptertHash)
        private set
    override val redigertBrevHash by BrevredigeringTable.redigertBrevKryptertHash
    override var rendretBrev by BrevredigeringTable.rendretBrevKryptert
        private set
    override var laastForRedigering by BrevredigeringTable.laastForRedigering
        private set
    override var distribusjonstype by BrevredigeringTable.distribusjonstype
    override var redigeresAv by BrevredigeringTable.redigeresAvNavIdent
        private set
    override var sistRedigertAv by BrevredigeringTable.sistRedigertAvNavIdent
        private set
    override var opprettetAv by BrevredigeringTable.opprettetAvNavIdent
        private set
    override var opprettet by BrevredigeringTable.opprettet
        private set
    override var sistredigert by BrevredigeringTable.sistredigert
        private set
    override var sistReservert by BrevredigeringTable.sistReservert
        private set
    override var journalpostId by BrevredigeringTable.journalpostId
        private set

    override var leggVedFoersteside by BrevredigeringTable.leggVedFoersteside

    override var brevmalHash by BrevredigeringTable.brevmalHash

    // orderBy is intentionally NOT used on the referrersOn delegate: the Referrers object is shared across all
    // entity instances (cached in the companion object's refDefinitions HashMap). Its orderByExpressions
    // LinkedHashSet is mutated on every entity construction and read concurrently under Dispatchers.IO, which
    // can produce a null array element that propagates to Query.orderByExpressions and causes NPE in prepareSQL.
    // Sorting in Kotlin instead avoids that race entirely.
    private val _documentEntityList by DocumentEntity referrersOn DocumentTable.brevredigering
    override var document: Dto.Document?
        get() = _documentEntityList.maxByOrNull { it.id.value }?.toDto()
        set(documentDto) = settDocument(documentDto)

    private val _mottaker by Mottaker optionalBackReferencedOn MottakerTable.id
    override val mottaker:Dto.Mottaker? get() = _mottaker?.toDto()
    override val p1Data by P1Data optionalBackReferencedOn P1DataTable.id

    private val _valgteVedlegg by ValgteVedlegg optionalBackReferencedOn ValgteVedleggTable.id
    override var valgteVedlegg: List<AlltidValgbartVedleggBrevkode>
        get() = _valgteVedlegg?.valgteVedlegg ?: emptyList()
        set(nyeValgteVedlegg) = settValgteVedlegg(nyeValgteVedlegg)

    private val _redigerteVedlegg by RedigertVedlegg referrersOn RedigertVedleggTable.brevredigering
    override val redigerteVedlegg: List<Dto.RedigertVedlegg>
        get() = _redigerteVedlegg.map { Dto.RedigertVedlegg(vedleggId = it.vedleggId.value, redigertVedlegg = it.redigertVedlegg) }

    override val vedleggHash: Hash<VedleggSnapshot>
        get() = Hash.read(
            VedleggSnapshot(
                valgteVedlegg = valgteVedlegg.map { it.kode }.sorted(),
                redigerteVedlegg = _redigerteVedlegg
                    .map { VedleggSnapshot.RedigertVedleggHash(it.vedleggId.value.id, it.redigertVedleggHash.toString()) }
                    .sortedBy { it.vedleggId },
                leggVedFoersteside = leggVedFoersteside?.let { VedleggSnapshot.LeggVedFoerstesideHash(it, LocalDate.now()) }
            )
        )

    override var attestertAvNavIdent by BrevredigeringTable.attestertAvNavIdent
    override var brevtype by BrevredigeringTable.brevtype
        private set

    override val isVedtaksbrev get() = brevtype == LetterMetadata.Brevtype.VEDTAKSBREV

    companion object : EntityClass<BrevId, BrevredigeringEntity>(BrevredigeringTable) {
        fun findByIdAndSaksId(id: BrevId, saksId: SaksId?) =
            if (saksId == null) {
                findById(id)
            } else {
                find { (BrevredigeringTable.id eq id) and (BrevredigeringTable.saksId eq saksId) }.firstOrNull()
            }

        fun opprettBrev(
            saksId: SaksId,
            vedtaksId: VedtaksId?,
            opprettetAv: NavIdent,
            brevkode: RedigerbarBrevkode,
            spraak: LanguageCode,
            avsenderEnhetId: EnhetId,
            saksbehandlerValg: SaksbehandlervalgMap,
            statiskFagsystemBrevdata: StatiskFagsystemBrevdata? = null,
            redigertBrev: VersjonertBrev,
            brevtype: LetterMetadata.Brevtype,
            timestamp: Instant = Instant.now(),
            distribusjonstype: Distribusjon = Distribusjon.SENTRALPRINT,
            brevmalHash: StableHashCode,
        ): BrevredigeringEntity = new {
            this.saksId = saksId
            this.vedtaksId = vedtaksId
            this.opprettetAv = opprettetAv
            this.brevkode = brevkode
            this.spraak = spraak
            this.avsenderEnhetId = avsenderEnhetId
            this.saksbehandlerValg = saksbehandlerValg
            this.statiskFagsystemBrevdata = statiskFagsystemBrevdata
            this.laastForRedigering = false
            this.distribusjonstype = distribusjonstype
            this.opprettet = timestamp
            this.sistredigert = timestamp
            this.sistRedigertAv = opprettetAv
            this.markupVersjon = redigertBrev.markupVersjon
            this.redigertBrev = redigertBrev
            this.rendretBrev = redigertBrev
            this.brevtype = brevtype
            this.brevmalHash = brevmalHash
        }
    }

    // TODO: Vurder å ekstrahere dette som en egen entitet i egen tabell
    override fun gjeldendeReservasjon(policy: BrevreservasjonPolicy): Reservasjon? {
        val reservertAv = this.redigeresAv ?: return null
        val sistReservert = this.sistReservert ?: return null

        return Reservasjon(
            vellykket = true,
            reservertAv = reservertAv,
            timestamp = sistReservert,
            expiresIn = policy.timeout,
            redigertBrevHash = this.redigertBrevHash,
        ).takeIf { policy.erGyldig(it, Instant.now()) }
    }

    override fun reserver(
        fra: Instant,
        saksbehandler: NavIdent,
        policy: BrevreservasjonPolicy
    ): Outcome<Reservasjon, BrevreservasjonPolicy.ReservertAvAnnen> =
        policy.kanReservere(this, fra, saksbehandler).then {
            redigeresAv = saksbehandler
            sistReservert = fra.truncatedTo(ChronoUnit.MILLIS)
            return@then gjeldendeReservasjon(policy)!!
        }

    override fun frigiReservasjon() {
        redigeresAv = null
    }

    override fun oppdaterRedigertBrev(nyttRedigertbrev: VersjonertBrev, av: NavIdent) {
        sjekkMarkupVersjon(nyttRedigertbrev.markupVersjon)
        redigertBrev = nyttRedigertbrev
        sistredigert = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        sistRedigertAv = av
    }

    override fun tilbakestillRedigertBrev(nyttRedigertbrev: VersjonertBrev, av: NavIdent, brevmalHash: StableHashCode) {
        oppdaterRedigertBrev(nyttRedigertbrev, av)
        this.brevmalHash = brevmalHash
    }

    override fun markerSomKlar() {
        laastForRedigering = true
    }

    override fun markerSomKladd() {
        laastForRedigering = false
        attestertAvNavIdent = null
        redigertBrev = redigertBrev.withSignaturAttestant(null)
    }

    override fun markerSomArkivert(journalpostId: JournalpostId) {
        this.journalpostId = journalpostId
    }

    override fun attester(avNavIdent: NavIdent, attesterendeSignatur: String) {
        attestertAvNavIdent = avNavIdent
        redigertBrev = redigertBrev.withSignaturAttestant(attesterendeSignatur)
        // TODO: Vurder om vi skal oppdatere sistRedigert/sistRedigertAv her?
    }

    override fun mergeRendretBrev(rendretBrev: VersjonertMarkup) {
        redigertBrev = redigertBrev.merge(rendretBrev, previousRender = this.rendretBrev)
        settRendretBrev(rendretBrev)
    }

    override fun flettUtenAaOppdatereLagretBrev(rendretBrev: VersjonertMarkup): VersjonertBrev {
        sjekkMarkupVersjon(rendretBrev.markupVersjon)
        return redigertBrev.merge(rendretBrev, previousRender = this.rendretBrev, markerFjernetFraMal = true)
    }

    override fun settRendretBrev(rendretBrev: VersjonertMarkup) {
        sjekkMarkupVersjon(rendretBrev.markupVersjon)
        this.rendretBrev = rendretBrev.toEdit()
    }

    override fun mergeRendredeVedlegg(rendredeVedlegg: Map<VedleggId, VersjonertVedleggMarkup>) {
        rendredeVedlegg.forEach { (vedleggId, rendretVedlegg) ->
            hentRedigertVedlegg(vedleggId)
                ?.let { settRedigertVedlegg(vedleggId, it.merge(rendretVedlegg)) }
        }
    }

    override fun oppdaterSakspartOgSignatur(rendretBrev: VersjonertMarkup) {
        redigertBrev = redigertBrev.oppdaterSakspartOgSignatur(rendretBrev)
    }

    override fun mergeRendredeVedleggMedUendretHash(rendredeVedlegg: Map<VedleggId, VersjonertVedleggMarkup>) {
        mergeRendredeVedlegg(
            rendredeVedlegg.filter { (vedleggId, rendretVedlegg) -> harUendretVedleggmal(vedleggId, rendretVedlegg.stableHashCode) }
        )
    }
    private fun sjekkMarkupVersjon(versjon: MarkupVersjon) {
        if (versjon != markupVersjon) {
            throw FeilMarkupVersjonException(markupVersjon, versjon)
        }
    }

    fun harUendretVedleggmal(vedleggId: VedleggId, rendretVedleggHash: StableHashCode?): Boolean {
        val lagretHash = _redigerteVedlegg.firstOrNull { it.vedleggId.value == vedleggId }?.rendretVedleggHash
        return lagretHash == null || lagretHash == rendretVedleggHash
    }

    override fun harUendretBrevmal(rendretBrevmalHash: StableHashCode): Boolean =
        brevmalHash == null || rendretBrev == null || brevmalHash == rendretBrevmalHash

    override fun tilbakestillSaksbehandlerValg(modelSpec: TemplateModelSpecification) {
        val types = modelSpec.types[modelSpec.letterModelTypeName]
        val typesSaksbehandlerValg = types?.get("saksbehandlerValg")
        if (types != null && typesSaksbehandlerValg == null) {
            throw IllegalStateException("Model specification for brevkode $brevkode mangler saksbehandlerValg eller saksbehandlerValg er ikke et objekt")
        }
        val saksbehandlerValgSpec = typesSaksbehandlerValg
            ?.let { if (it is TemplateModelSpecification.FieldType.Object) it.typeName else null }
            ?.let { modelSpec.types[it] }

        val oppdaterteSaksbehandlervalg = SaksbehandlervalgMap().apply {
            putAll(saksbehandlerValg)
            saksbehandlerValgSpec?.entries?.forEach {
                val fieldType = it.value
                if (fieldType is TemplateModelSpecification.FieldType.Scalar && fieldType.kind == TemplateModelSpecification.FieldType.Scalar.Kind.BOOLEAN) {
                    put(it.key, SaksbehandlervalgVerdi.Boolean(false))
                } else if (fieldType.nullable) {
                    put(it.key, null)
                }
            }
        }
        saksbehandlerValg = oppdaterteSaksbehandlervalg
    }

    override fun settMottaker(mottakerDto: Dto.Mottaker?, annenMottakerNavn: String?) {
        redigertBrev = redigertBrev.withAnnenMottakerNavn(annenMottakerNavn.takeIf { mottakerDto != null })

        if (mottakerDto == null) {
            _mottaker?.delete()
        } else if (_mottaker == null) {
            Mottaker.opprettMottaker(this, mottakerDto)
                // pga. optional backreference, så må vi oppdatere referansen til mottaker-tabellen
                .also { refresh(flush = true) }
        } else {
            _mottaker?.oppdater(mottakerDto)
        }
    }

    private fun settDocument(documentDto: Dto.Document?) {
        if (documentDto == null) {
            _documentEntityList.forEach { it.delete() }
            return
        }

        val existingDocument = _documentEntityList.maxByOrNull { it.id.value }

        if (existingDocument != null) {
            existingDocument.apply {
                this.pdf = documentDto.pdf
                this.dokumentDato = documentDto.dokumentDato
                this.redigertBrevHash = documentDto.redigertBrevHash
                this.brevdataHash = documentDto.brevdataHash
                this.vedleggHash = documentDto.vedleggHash
            }
        } else {
            DocumentEntity.new {
                this.brevredigering = this@BrevredigeringEntity
                this.pdf = documentDto.pdf
                this.dokumentDato = documentDto.dokumentDato
                this.redigertBrevHash = documentDto.redigertBrevHash
                this.brevdataHash = documentDto.brevdataHash
                this.vedleggHash = documentDto.vedleggHash
            }
            refresh(flush = true) // pga. referrersOn, må vi oppdatere referansen til document-tabellen
        }
    }

    private fun settValgteVedlegg(nyeValgteVedlegg: List<AlltidValgbartVedleggBrevkode>) {
        val valgteVedlegEntity = _valgteVedlegg
        if (valgteVedlegEntity != null) {
            valgteVedlegEntity.valgteVedlegg = nyeValgteVedlegg
        } else {
            ValgteVedlegg.new(id.value) {
                this.valgteVedlegg = nyeValgteVedlegg
            }
            refresh(flush = true) // pga. optionalBackReferencedOn, må vi oppdatere referansen til valgteVedlegg-tabellen
        }
    }

    fun hentRedigertVedlegg(vedleggId: VedleggId): VersjonertVedlegg? =
        _redigerteVedlegg.firstOrNull { it.vedleggId.value == vedleggId }?.redigertVedlegg

    fun settRedigertVedlegg(vedleggId: VedleggId, redigertVedlegg: VersjonertVedlegg): Boolean {
        sjekkMarkupVersjon(redigertVedlegg.markupVersjon)
        val eksisterende = _redigerteVedlegg.firstOrNull { it.vedleggId.value == vedleggId }
        if (eksisterende != null) {
            if (eksisterende.redigertVedlegg == redigertVedlegg) {
                return false
            }
            eksisterende.redigertVedlegg = redigertVedlegg
        } else {
            RedigertVedlegg.new(
                brevredigering = this@BrevredigeringEntity.id,
                vedleggId = vedleggId,
                redigertVedlegg = redigertVedlegg,
            )
            refresh(flush = true) // pga. referrersOn, må vi oppdatere referansen til redigertVedlegg-tabellen
        }
        return true
    }

    fun settBrevmalForRedigertVedlegg(vedleggId: VedleggId, malVedlegg: VersjonertVedleggMarkup) {
        _redigerteVedlegg.single { it.vedleggId.value == vedleggId }.let {
            it.rendretVedlegg = malVedlegg.toEdit()
            it.rendretVedleggHash = malVedlegg.stableHashCode
        }
    }

    fun slettRedigertVedlegg(vedleggId: VedleggId): Boolean {
        val eksisterende = _redigerteVedlegg.firstOrNull { it.vedleggId.value == vedleggId } ?: return false
        eksisterende.delete()
        refresh(flush = true) // pga. referrersOn, må vi oppdatere referansen til redigertVedlegg-tabellen
        return true
    }

    override fun toDto(
        brevreservasjonPolicy: BrevreservasjonPolicy,
        coverage: Set<LetterMarkupWithDataUsage.Property>?,
        kanFletteEndringer: Boolean,
    ): Dto.Brevredigering =
        Dto.Brevredigering(
            info = toBrevInfo(brevreservasjonPolicy),
            redigertBrev = redigertBrev,
            redigertBrevHash = redigertBrevHash,
            saksbehandlerValg = saksbehandlerValg,
            propertyUsage = coverage,
            valgteVedlegg = valgteVedlegg,
            kanFletteEndringer = kanFletteEndringer,
        )

    override fun toBrevInfo(brevreservasjonPolicy: BrevreservasjonPolicy): Dto.BrevInfo =
        Dto.BrevInfo(
            id = id.value,
            saksId = saksId,
            vedtaksId = vedtaksId,
            opprettetAv = opprettetAv,
            opprettet = opprettet,
            sistredigertAv = sistRedigertAv,
            sistredigert = sistredigert,
            redigeresAv = gjeldendeReservasjon(brevreservasjonPolicy)?.reservertAv,
            brevkode = brevkode,
            laastForRedigering = laastForRedigering,
            distribusjonstype = distribusjonstype,
            mottaker = mottaker,
            avsenderEnhetId = avsenderEnhetId,
            spraak = spraak,
            sistReservert = sistReservert,
            journalpostId = journalpostId,
            attestertAv = attestertAvNavIdent,
            status = when {
                journalpostId != null -> Dto.BrevStatus.ARKIVERT
                laastForRedigering && isVedtaksbrev ->
                    if (attestertAvNavIdent != null) {
                        Dto.BrevStatus.KLAR
                    } else {
                        Dto.BrevStatus.ATTESTERING
                    }

                laastForRedigering -> Dto.BrevStatus.KLAR

                else -> Dto.BrevStatus.KLADD
            },
            leggVedFoersteside = leggVedFoersteside,
            markupVersjon = markupVersjon,
        )
}