package no.nav.pensjon.brev.skribenten.brevredigering.application

import no.nav.pensjon.brev.skribenten.brevredigering.application.BrevredigeringHandlerTestBase.RedigerbareVedlegg
import no.nav.brev.brevbaker.StableHashCode
import no.nav.pensjon.brev.skribenten.auth.withPrincipal
import no.nav.pensjon.brev.skribenten.brevredigering.application.vedlegg.EndreRedigertVedleggHandler
import no.nav.pensjon.brev.skribenten.brevredigering.application.vedlegg.HentRedigerbareVedleggHandler
import no.nav.pensjon.brev.skribenten.brevredigering.application.vedlegg.HentRedigertVedleggHandler
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevredigeringEntity
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertBrev
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertMarkup
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertVedlegg
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertVedleggMarkup
import no.nav.pensjon.brev.skribenten.isSuccess
import no.nav.pensjon.brev.skribenten.letter.Edit
import no.nav.pensjon.brev.skribenten.letter.editedLetter
import no.nav.pensjon.brev.skribenten.letter.toEdit
import no.nav.pensjon.brev.skribenten.letter.updateEditedAttachment
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgVerdi
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId
import no.nav.pensjon.brevbaker.api.model.LetterMarkup
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.ParagraphImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.LiteralImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.VariableImpl
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.Test

class ForhindreOppdateringAvKladdTest : BrevredigeringHandlerTestBase() {

    private val uendretVedlegg = VedleggId("uendret")
    private val endretVedlegg = VedleggId("endret")
    private val vedleggUtenHash = VedleggId("utenHash")

    private fun malVedlegg(tekst: String, hash: Int): LetterMarkup.Attachment =
        LetterMarkupImpl.AttachmentImpl(
            title = listOf(LiteralImpl(1, "Tittel")),
            blocks = listOf(ParagraphImpl(2, true, listOf(LiteralImpl(21, tekst)))),
            includeSakspart = false,
            stableHashCode = StableHashCode(hash),
        )

    private fun lagreVedlegg(brevId: BrevId, vedleggId: VedleggId, mal: LetterMarkup.Attachment, lagreMalHash: Boolean = true) =
        transaction {
            BrevredigeringEntity[brevId].apply {
                settRedigertVedlegg(vedleggId, VersjonertVedlegg.V1(mal.toEdit()))
                if (lagreMalHash) settBrevmalForRedigertVedlegg(vedleggId, VersjonertVedleggMarkup.V1(mal))
            }
        }

    private fun lagretVedlegg(brevId: BrevId, vedleggId: VedleggId): Edit.Attachment =
        transaction { BrevredigeringEntity[brevId].hentRedigertVedlegg(vedleggId)!!.asV1() }

    private suspend fun brevMedVedleggOgNyeMaler(): Pair<Dto.Brevredigering, Map<VedleggId, LetterMarkup.Attachment>> {
        val brev = opprettBrev().resultOrFail()
        lagreVedlegg(brev.info.id, uendretVedlegg, malVedlegg("uendret", 1))
        lagreVedlegg(brev.info.id, endretVedlegg, malVedlegg("endret", 2))
        lagreVedlegg(brev.info.id, vedleggUtenHash, malVedlegg("uten hash", 3), lagreMalHash = false)

        val nyeMaler = mapOf(
            uendretVedlegg to malVedlegg("uendret ny tekst", 1),
            endretVedlegg to malVedlegg("endret ny tekst", 22),
            vedleggUtenHash to malVedlegg("uten hash ny tekst", 3),
        )
        brevbakerService.redigerbareVedlegg = RedigerbareVedlegg.V1(nyeMaler)
        return brev to nyeMaler
    }

    private fun assertVedleggFlettetPerVedlegg(brevId: BrevId, nyeMaler: Map<VedleggId, LetterMarkup.Attachment>) {
        assertThat(lagretVedlegg(brevId, uendretVedlegg))
            .isEqualTo(malVedlegg("uendret", 1).toEdit().updateEditedAttachment(nyeMaler.getValue(uendretVedlegg)))
        assertThat(lagretVedlegg(brevId, vedleggUtenHash))
            .isEqualTo(malVedlegg("uten hash", 3).toEdit().updateEditedAttachment(nyeMaler.getValue(vedleggUtenHash)))
        assertThat(lagretVedlegg(brevId, endretVedlegg)).isEqualTo(malVedlegg("endret", 2).toEdit())
    }

    @Test
    suspend fun `hent brev fletter bare vedlegg med uendret mal`() {
        val (brev, nyeMaler) = brevMedVedleggOgNyeMaler()

        assertThat(hentBrev(brev.info.id, reserverForRedigering = true)).isSuccess()

        assertVedleggFlettetPerVedlegg(brev.info.id, nyeMaler)
    }

    @Test
    suspend fun `vedlegg som er fjernet fra malen hindrer ikke fletting av andre vedlegg`() {
        val (brev, nyeMaler) = brevMedVedleggOgNyeMaler()
        brevbakerService.redigerbareVedlegg = RedigerbareVedlegg.V1(nyeMaler - endretVedlegg)

        assertThat(hentBrev(brev.info.id, reserverForRedigering = true)).isSuccess()

        assertThat(lagretVedlegg(brev.info.id, uendretVedlegg))
            .isEqualTo(malVedlegg("uendret", 1).toEdit().updateEditedAttachment(nyeMaler.getValue(uendretVedlegg)))
    }

    @Test
    suspend fun `oppdater brev fletter bare vedlegg med uendret mal`() {
        val (brev, nyeMaler) = brevMedVedleggOgNyeMaler()

        assertThat(oppdaterBrev(brev.info.id)).isSuccess()

        assertVedleggFlettetPerVedlegg(brev.info.id, nyeMaler)
    }

    @Test
    suspend fun `hent redigerbare vedlegg fletter ikke mot mal`() {
        val (brev, _) = brevMedVedleggOgNyeMaler()
        brevbakerService.renderRedigerbartVedleggKall.clear()

        assertThat(withPrincipal(saksbehandler1Principal) {
            hentRedigerbareVedlegg(HentRedigerbareVedleggHandler.Request(brevId = brev.info.id, saksId = sak1.saksId))
        }).isSuccess { vedlegg ->
            assertThat(vedlegg.associate { it.vedleggId to it.kanFletteEndringer }).isEqualTo(
                mapOf(uendretVedlegg to true, endretVedlegg to true, vedleggUtenHash to true)
            )
        }

        assertThat(brevbakerService.renderRedigerbartVedleggKall).isEmpty()
        assertThat(lagretVedlegg(brev.info.id, uendretVedlegg)).isEqualTo(malVedlegg("uendret", 1).toEdit())
        assertThat(lagretVedlegg(brev.info.id, endretVedlegg)).isEqualTo(malVedlegg("endret", 2).toEdit())
        assertThat(lagretVedlegg(brev.info.id, vedleggUtenHash)).isEqualTo(malVedlegg("uten hash", 3).toEdit())
    }

    @Test
    suspend fun `hent redigert vedlegg fletter bare naar vedleggsmalen er uendret`() {
        val (brev, nyeMaler) = brevMedVedleggOgNyeMaler()

        assertThat(hentVedlegg(brev.info.id, endretVedlegg)).isSuccess {
            assertThat(it).isEqualTo(malVedlegg("endret", 2).toEdit())
        }
        assertThat(hentVedlegg(brev.info.id, uendretVedlegg)).isSuccess {
            assertThat(it).isEqualTo(malVedlegg("uendret", 1).toEdit().updateEditedAttachment(nyeMaler.getValue(uendretVedlegg)))
        }
    }

    @Test
    suspend fun `lagre redigert vedlegg fletter bare naar vedleggsmalen er uendret`() {
        val (brev, nyeMaler) = brevMedVedleggOgNyeMaler()

        assertThat(endreVedlegg(brev.info.id, endretVedlegg, malVedlegg("endret", 2).toEdit())).isSuccess {
            assertThat(it).isEqualTo(malVedlegg("endret", 2).toEdit())
        }
        assertThat(lagretVedlegg(brev.info.id, endretVedlegg)).isEqualTo(malVedlegg("endret", 2).toEdit())

        assertThat(endreVedlegg(brev.info.id, uendretVedlegg, malVedlegg("uendret", 1).toEdit())).isSuccess {
            assertThat(it).isEqualTo(malVedlegg("uendret", 1).toEdit().updateEditedAttachment(nyeMaler.getValue(uendretVedlegg)))
        }
    }

    private suspend fun hentVedlegg(brevId: BrevId, vedleggId: VedleggId) =
        withPrincipal(saksbehandler1Principal) {
            hentRedigertVedlegg(HentRedigertVedleggHandler.Request(brevId = brevId, saksId = sak1.saksId, vedleggId = vedleggId))
                ?.then { it.asV1() }
        }

    private suspend fun endreVedlegg(brevId: BrevId, vedleggId: VedleggId, vedlegg: Edit.Attachment) =
        withPrincipal(saksbehandler1Principal) {
            endreRedigertVedlegg(
                EndreRedigertVedleggHandler.Request(
                    brevId = brevId,
                    saksId = sak1.saksId,
                    vedleggId = vedleggId,
                    redigertVedlegg = VersjonertVedlegg.V1(vedlegg),
                )
            )?.then { it.asV1() }
        }

    private val nyttRendretBrev
        get() = letter.copy(blocks = letter.blocks + ParagraphImpl(2, true, listOf(VariableImpl(21, "ny paragraph"))))

    @Test
    suspend fun `hent brev fletter inn rendret brev naar brevmalen er uendret`() {
        val opprettet = opprettBrev().resultOrFail()
        brevbakerService.renderMarkupResultat = { nyttRendretBrev }

        assertThat(hentBrev(opprettet.info.id, reserverForRedigering = true)).isSuccess {
            assertThat(it.redigertBrev).isEqualTo(opprettet.redigertBrev.merge(VersjonertMarkup.V1(nyttRendretBrev), previousRender = VersjonertBrev.V1(letter.toEdit())))
        }
    }

    @Test
    suspend fun `hent brev fletter ikke inn rendret brev naar brevmalen er endret`() {
        val opprettet = opprettBrev().resultOrFail()
        brevbakerService.renderMarkupStableHashCode = StableHashCode(456)
        brevbakerService.renderMarkupResultat = { nyttRendretBrev }

        assertThat(hentBrev(opprettet.info.id, reserverForRedigering = true)).isSuccess {
            assertThat(it.redigertBrev).isEqualTo(opprettet.redigertBrev)
            assertThat(it.propertyUsage).isNull()
        }
    }

    @Test
    suspend fun `oppdater brev fletter ikke inn rendret brev naar brevmalen er endret`() {
        val opprettet = opprettBrev().resultOrFail()
        brevbakerService.renderMarkupStableHashCode = StableHashCode(456)
        brevbakerService.renderMarkupResultat = { nyttRendretBrev }

        assertThat(oppdaterBrev(opprettet.info.id)).isSuccess {
            assertThat(it.redigertBrev).isEqualTo(opprettet.redigertBrev)
            assertThat(it.propertyUsage).isNull()
        }
    }

    @Test
    suspend fun `oppdater brev beholder lagrede saksbehandlervalg og lagrer tekst naar brevmalen er endret`() {
        val opprettet = opprettBrev().resultOrFail()
        brevbakerService.renderMarkupStableHashCode = StableHashCode(456)
        val nyeValg = SaksbehandlervalgMap().apply { put("valg", SaksbehandlervalgVerdi.Boolean(false)) }
        val nyTekst = editedLetter { paragraph { literal(text = "ny tekst") } }

        assertThat(oppdaterBrev(opprettet.info.id, nyeSaksbehandlerValg = nyeValg, nyttRedigertbrev = nyTekst)).isSuccess {
            assertThat(it.saksbehandlerValg).isEqualTo(opprettet.saksbehandlerValg)
            assertThat(it.redigertBrev).isEqualTo(VersjonertBrev.V1(nyTekst))
            assertThat(it.kanFletteEndringer).isFalse()
        }

        transaction {
            val lagret = BrevredigeringEntity[opprettet.info.id]
            assertThat(lagret.saksbehandlerValg).isEqualTo(opprettet.saksbehandlerValg)
            assertThat(lagret.redigertBrev).isEqualTo(VersjonertBrev.V1(nyTekst))
        }
    }

    @Test
    suspend fun `oppdater brev tillater uendrede saksbehandlervalg og tekst naar brevmalen er endret`() {
        val opprettet = opprettBrev().resultOrFail()
        brevbakerService.renderMarkupStableHashCode = StableHashCode(456)
        val nyTekst = editedLetter { paragraph { literal(text = "ny tekst") } }

        assertThat(
            oppdaterBrev(
                opprettet.info.id,
                nyeSaksbehandlerValg = SaksbehandlervalgMap(opprettet.saksbehandlerValg.toList()),
                nyttRedigertbrev = nyTekst,
            )
        ).isSuccess {
            assertThat(it.redigertBrev).isEqualTo(VersjonertBrev.V1(nyTekst))
        }
    }

    @Test
    suspend fun `hent brev rendrer ikke vedlegg naar brevmalen er endret`() {
        val (brev, _) = brevMedVedleggOgNyeMaler()
        brevbakerService.renderMarkupStableHashCode = StableHashCode(456)
        brevbakerService.renderRedigerbartVedleggKall.clear()

        assertThat(hentBrev(brev.info.id, reserverForRedigering = true)).isSuccess()

        assertThat(brevbakerService.renderRedigerbartVedleggKall).isEmpty()
    }

    @Test
    suspend fun `pdf gir beskjed om endret brev naar brevmalen er uendret`() {
        val opprettet = opprettBrev().resultOrFail()
        brevbakerService.renderMarkupResultat = { nyttRendretBrev }

        assertThat(hentEllerOpprettPdf(opprettet).resultOrFail().rendretBrevErEndret).isTrue()
    }

    @Test
    suspend fun `pdf gir ikke beskjed om endret brev naar brevmalen er endret`() {
        val opprettet = opprettBrev().resultOrFail()
        brevbakerService.renderMarkupStableHashCode = StableHashCode(456)
        brevbakerService.renderMarkupResultat = { nyttRendretBrev }

        assertThat(hentEllerOpprettPdf(opprettet).resultOrFail().rendretBrevErEndret).isFalse()
    }

    @Test
    suspend fun `pdf gir beskjed om endret vedlegg naar vedleggsmalen er uendret`() {
        val brev = brevMedVedleggOgNyeMaler().first

        assertThat(hentEllerOpprettPdf(brev).resultOrFail().rendretBrevErEndret).isTrue()
    }

    @Test
    suspend fun `pdf gir ikke beskjed om endret vedlegg naar vedleggsmalen er endret`() {
        val brev = opprettBrev().resultOrFail()
        lagreVedlegg(brev.info.id, endretVedlegg, malVedlegg("endret", 2))
        brevbakerService.redigerbareVedlegg = RedigerbareVedlegg.V1(mapOf(endretVedlegg to malVedlegg("endret ny tekst", 22)))

        assertThat(hentEllerOpprettPdf(brev).resultOrFail().rendretBrevErEndret).isFalse()
    }
}
