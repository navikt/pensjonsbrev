package no.nav.pensjon.brev.skribenten.brevredigering.application.redigering

import no.nav.pensjon.brev.skribenten.brevredigering.domain.asV2
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MarkupVersjon
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2
import no.nav.pensjon.brev.skribenten.brevredigering.domain.asV1
import no.nav.pensjon.brev.skribenten.letter.v2.letter as letterV2
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertMarkup
import no.nav.pensjon.brev.skribenten.brevredigering.domain.FeilMarkupVersjonException
import no.nav.pensjon.brev.skribenten.auth.withPrincipal
import no.nav.pensjon.brev.skribenten.brevredigering.application.BrevredigeringHandlerTestBase

import no.nav.pensjon.brev.skribenten.Testbrevkoder
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevreservasjonPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.RedigerBrevPolicy
import no.nav.pensjon.brev.skribenten.db.Hash
import no.nav.pensjon.brev.skribenten.isFailure
import no.nav.pensjon.brev.skribenten.isSuccess
import no.nav.pensjon.brev.skribenten.letter.Edit
import no.nav.pensjon.brev.skribenten.letter.Edit.ParagraphContent.Text.Literal
import no.nav.pensjon.brev.skribenten.letter.editedLetter
import no.nav.pensjon.brev.skribenten.letter.letter
import no.nav.pensjon.brev.skribenten.letter.toEdit
import no.nav.pensjon.brev.skribenten.letter.updateEditedLetter
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgVerdi
import no.nav.pensjon.brev.skribenten.model.VedtaksId
import no.nav.pensjon.brev.skribenten.observability.BrevoppdateringTestTelemetry
import no.nav.pensjon.brevbaker.api.model.LanguageCode
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.ParagraphImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.LiteralImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.VariableImpl
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class OppdaterBrevHandlerTest : BrevredigeringHandlerTestBase() {
    private val nyttRedigertBrev = editedLetter {
        paragraph(id = 1) { literal(id = 1, text = "red pill", editedText = "blue pill") }
    }

    @Test
    suspend fun `oppdateringsscope maaler fasene og bevarer lagrede valg brev og hash`() {
        BrevoppdateringTestTelemetry().use { telemetry ->
            val original = opprettBrev().resultOrFail()
            val choices = SaksbehandlervalgMap().apply { put("valg", SaksbehandlervalgVerdi.Boolean(false)) }
            val updated = telemetry.observer.observer(false) {
                oppdaterBrev(original.info.id, nyeSaksbehandlerValg = choices, nyttRedigertbrev = nyttRedigertBrev)
            }.resultOrFail()
            val stored = hentBrev(original.info.id).resultOrFail()

            assertThat(stored.saksbehandlerValg).isEqualTo(choices)
            assertThat(stored.redigertBrev).isEqualTo(updated.redigertBrev)
            assertThat(stored.redigertBrevHash).isEqualTo(updated.redigertBrevHash)
            assertThat(brevbakerService.renderMarkupKall).hasSize(2)

            assertThat(telemetry.exporter.finishedSpanItems.map { it.name }).contains(
                "skribenten.brev.update",
                "skribenten.brev.update.reservation_transaction",
                "skribenten.brev.update.reservation_block",
                "skribenten.brev.update.editing_transaction",
                "skribenten.brev.update.editing_block",
                "skribenten.brev.update.apply_values",
                "skribenten.brev.update.fetch_letter_data",
                "skribenten.brev.update.render_letter",
                "skribenten.brev.update.merge_letter",
                "skribenten.brev.update.render_attachments",
                "skribenten.brev.update.merge_attachments",
                "skribenten.brev.update.build_dto",
            )
        }
    }

    @Test
    suspend fun `oppdatering krypterer hver endrede kolonne kun én gang`() {
        val original = opprettBrev().resultOrFail()
        BrevoppdateringTestTelemetry().use { telemetry ->
            val choices = SaksbehandlervalgMap().apply { put("valg", SaksbehandlervalgVerdi.Boolean(false)) }
            telemetry.observer.observer(false) {
                oppdaterBrev(original.info.id, nyeSaksbehandlerValg = choices, nyttRedigertbrev = nyttRedigertBrev)
            }.resultOrFail()

            val krypteringer = telemetry.exporter.finishedSpanItems.count { it.name == "skribenten.brev.update.crypto.encrypt" }
            // saksbehandlerValg, redigertBrev og rendretBrev
            assertThat(krypteringer).isEqualTo(3)
        }
    }

    @Test
    suspend fun `naar vi ikke klarer aa kople avsnitt saksbehandler har redigert med avsnitt i mal markerer vi avsnittet`() {
        brevbakerService.renderMarkupResultat = {
            letter(ParagraphImpl(1, true, listOf(LiteralImpl(2, "red pill"))))
        }
        val originalBrevmal = opprettBrev(reserverForRedigering = true, saksbehandlerValg = SaksbehandlervalgMap()).resultOrFail()

        brevbakerService.renderMarkupResultat = {
            letter(ParagraphImpl(3, true, listOf(LiteralImpl(4, "green pill"))), ParagraphImpl(5, true, listOf(LiteralImpl(6, "red pill"))))
        }

        val etterSaksbehandlersEndringerOgDeretterEndringIMalen = oppdaterBrev(
            brevId = originalBrevmal.info.id,
            nyeSaksbehandlerValg = SaksbehandlervalgMap(),
            nyttRedigertbrev = editedLetter {
                paragraph(id = 1) { literal(id = 2, text = "red pill", editedText = "blue pill") }
            },
        )

        assertThat(etterSaksbehandlersEndringerOgDeretterEndringIMalen).isSuccess {
            assertThat(it.redigertBrev.asV1().blocks).hasSize(3)
            assertThat(it.redigertBrev.asV1().blocks[0].content).isEqualTo(listOf(Literal(2, text = "red pill", editedText = "blue pill", parentId = 1)))
            assertThat(it.redigertBrev.asV1().blocks[1].content).isEqualTo(listOf(Literal(4, "green pill", parentId = 3)))
            assertThat(it.redigertBrev.asV1().blocks[2].content).isEqualTo(listOf(Literal(6, "red pill", parentId = 5)))
            assertThat(it.redigertBrev.asV1().blocks[0].decision?.status).isEqualTo(Edit.Block.DecisionRequest.Decision.PENDING)
            assertThat(it.redigertBrev.asV1().blocks[1].decision?.type).isEqualTo(Edit.Block.DecisionRequest.Type.NEW_IN_RENDERED)
            assertThat(it.redigertBrev.asV1().blocks[2].decision?.type).isEqualTo(Edit.Block.DecisionRequest.Type.NEW_IN_RENDERED)
        }
    }

    @Test
    suspend fun `kan ikke oppdatere v1-brev med v2-brev`() {
        val original = opprettBrev(reserverForRedigering = true).resultOrFail()

        assertThrows<FeilMarkupVersjonException> {
            withPrincipal(saksbehandler1Principal) {
                oppdaterBrev(
                    OppdaterBrevHandler.Request(
                        brevId = original.info.id,
                        saksId = sak1.saksId,
                        nyttRedigertbrev = VersjonertMarkup.V2(letterV2()).toEdit(),
                    )
                )
            }
        }
        assertThat(hentBrev(original.info.id).resultOrFail().redigertBrev).isEqualTo(original.redigertBrev)
    }

    @Test
    suspend fun `kan ikke oppdatere v2-brev med v1-brev`() {
        stageMarkupV2()
        val original = opprettBrev(reserverForRedigering = true, markupVersjon = MarkupVersjon.V2).resultOrFail()

        assertThrows<FeilMarkupVersjonException> {
            oppdaterBrev(brevId = original.info.id, nyttRedigertbrev = letter.toEdit())
        }
        assertThat(hentBrev(original.info.id).resultOrFail().redigertBrev).isEqualTo(original.redigertBrev)
    }

    @Test
    suspend fun `kan oppdatere v2-brev`() {
        stageMarkupV2()
        val original = opprettBrev(reserverForRedigering = true, markupVersjon = MarkupVersjon.V2).resultOrFail()
        val paragraph = original.redigertBrev.asV2().blocks.single() as EditV2.Block.Paragraph
        val literal = paragraph.content.single() as EditV2.Text.Literal
        val redigert = original.redigertBrev.asV2().copy(
            blocks = listOf(paragraph.copy(content = listOf(literal.copy(editedText = "blue pill")))),
        )

        val oppdatert = oppdaterBrevV2(brevId = original.info.id, nyttRedigertbrev = redigert)

        assertThat(oppdatert).isSuccess {
            assertThat(it.redigertBrev.asV2()).isEqualTo(redigert)
            assertThat(it.redigertBrevHash).isNotEqualTo(original.redigertBrevHash)
        }
        assertThat(hentBrev(original.info.id).resultOrFail().redigertBrev.asV2()).isEqualTo(redigert)
    }

    @Test
    suspend fun `kan oppdatere brevredigering`() {
        val saksbehandlerValg = SaksbehandlervalgMap().apply { put("valg1", SaksbehandlervalgVerdi.Boolean(true)) }
        val original = opprettBrev(reserverForRedigering = true, saksbehandlerValg = saksbehandlerValg).resultOrFail()

        brevbakerService.renderMarkupKall.clear()

        val nyeValg = SaksbehandlervalgMap().apply { put("valg2", SaksbehandlervalgVerdi.Boolean(true)) }
        val oppdatert = oppdaterBrev(
            brevId = original.info.id,
            nyeSaksbehandlerValg = nyeValg,
            nyttRedigertbrev = nyttRedigertBrev,
        )

        assertThat(brevbakerService.renderMarkupKall.first()).isEqualTo(Testbrevkoder.INFORMASJONSBREV to LanguageCode.ENGLISH)
        assertThat(brevbakerService.renderMarkupKall.size).isEqualTo(1)

        assertThat(oppdatert).isSuccess {
            assertThat(it.saksbehandlerValg).isNotEqualTo(original.saksbehandlerValg)
            assertThat(it.redigertBrev.asV1()).isEqualTo(nyttRedigertBrev)
        }
    }

    @Test
    suspend fun `kan ikke oppdatere brevredigering som ikke eksisterer`() {
        val saksbehandlerValg = SaksbehandlervalgMap().apply { put("valg1", SaksbehandlervalgVerdi.Boolean(true)) }
        val oppdatert = oppdaterBrev(
            brevId = BrevId(1099),
            nyeSaksbehandlerValg = saksbehandlerValg,
            nyttRedigertbrev = nyttRedigertBrev,
        )
        assertThat(oppdatert).isNull()
    }

    @Test
    suspend fun `oppdaterer redigertBrev med fersk rendering fra brevbaker`() {
        val saksbehandlerValg = SaksbehandlervalgMap().apply { put("valg1", SaksbehandlervalgVerdi.Boolean(true)) }
        val original = opprettBrev(saksbehandlerValg = saksbehandlerValg).resultOrFail()

        val nyeValg = SaksbehandlervalgMap().apply { put("valg2", SaksbehandlervalgVerdi.Boolean(true)) }
        val freshRender = letter.copy(
            blocks = letter.blocks + ParagraphImpl(2, true, listOf(VariableImpl(21, "ny paragraph")))
        )
        brevbakerService.renderMarkupResultat = { freshRender }

        val oppdatert = oppdaterBrev(
            brevId = original.info.id,
            nyeSaksbehandlerValg = nyeValg,
            nyttRedigertbrev = letter.toEdit(),
        )

        assertThat(oppdatert).isSuccess {
            assertThat(it.redigertBrev).isNotEqualTo(original.redigertBrev)
            assertThat(it.redigertBrev.asV1()).isEqualTo(original.redigertBrev.asV1().updateEditedLetter(freshRender, previousRender = letter.toEdit()))
        }
    }

    @Test
    suspend fun `saksbehandler kan ikke redigere brev som er laastForRedigering`() {
        val brev = opprettBrev().resultOrFail()

        veksleKlarStatus(brev, klar = true)
        val result = oppdaterBrev(
            brevId = brev.info.id,
            nyeSaksbehandlerValg = null,
            nyttRedigertbrev = nyttRedigertBrev,
        )

        assertThat(result).isFailure<RedigerBrevPolicy.KanIkkeRedigere.LaastBrev, _, _>()
    }

    @Test
    suspend fun `attestant kan redigere brev som er laastForRedigering`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(123L)).resultOrFail()
        veksleKlarStatus(brev, klar = true).resultOrFail()

        val resultat = oppdaterBrev(
            brevId = brev.info.id,
            nyttRedigertbrev = nyttRedigertBrev,
            principal = attestant1Principal,
        )

        assertThat(resultat).isSuccess {
            assertThat(it.redigertBrev.asV1()).isEqualTo(nyttRedigertBrev)
        }
    }

    @Test
    suspend fun `brev kan ikke endres om det er arkivert`() {
        val brev = opprettBrev(reserverForRedigering = true).resultOrFail()

        assertThat(hentEllerOpprettPdf(brev)).isSuccess()
        assertThat(veksleKlarStatus(brev, klar = true)).isSuccess()
        assertThat(arkiverBrev(brev)).isSuccess()

        assertThat(oppdaterBrev(brevId = brev.info.id, nyttRedigertbrev = nyttRedigertBrev))
            .isFailure<RedigerBrevPolicy.KanIkkeRedigere.ArkivertBrev, _, _>()
    }

    @Test
    suspend fun `brev kan ikke oppdateres av andre enn den som har reservert det for redigering`() {
        val brev = opprettBrev(reserverForRedigering = true).resultOrFail()

        assertThat(
            oppdaterBrev(
                brevId = brev.info.id,
                nyeSaksbehandlerValg = brev.saksbehandlerValg,
                nyttRedigertbrev = nyttRedigertBrev,
                principal = saksbehandler2Principal,
            )
        ).isFailure<BrevreservasjonPolicy.ReservertAvAnnen, _, _>()
    }

    @Test
    suspend fun `brevreservasjon frigis ikke ved oppdatering`() {
        val brev = opprettBrev(reserverForRedigering = true).resultOrFail()

        val oppdatertBrev = oppdaterBrev(
            brevId = brev.info.id,
            nyeSaksbehandlerValg = brev.saksbehandlerValg,
            frigiReservasjon = false,
        )

        assertThat(oppdatertBrev).isSuccess {
            assertThat(it.info.redigeresAv).isEqualTo(saksbehandler1Principal.navIdent)
        }
    }

    @Test
    suspend fun `brevreservasjon kan frigis ved oppdatering`() {
        val brev = opprettBrev(principal = saksbehandler1Principal, reserverForRedigering = true).resultOrFail()

        val oppdatertBrev = oppdaterBrev(
            brevId = brev.info.id,
            nyeSaksbehandlerValg = brev.saksbehandlerValg,
            frigiReservasjon = true,
        )

        assertThat(oppdatertBrev).isSuccess {
            assertThat(it.info.redigeresAv).isNull()
        }
    }

    @Test
    suspend fun `oppdatering av redigertBrev endrer ogsaa redigertBrevHash`() {
        val brev = opprettBrev(reserverForRedigering = true).resultOrFail()

        val result = oppdaterBrev(
            brevId = brev.info.id,
            nyttRedigertbrev = nyttRedigertBrev,
        )
        assertThat(result).isSuccess {
            assertThat(it.redigertBrevHash).isNotEqualTo(brev.redigertBrevHash)
            assertThat(it.redigertBrevHash).isEqualTo(Hash.read(nyttRedigertBrev))
        }
    }

    @Test
    suspend fun `kan redigere signatur`() {
        val brev = opprettBrev(reserverForRedigering = true).resultOrFail()

        val redigertSignatur = brev.redigertBrev.asV1().withSignaturSaksbehandler("Ny signatur")

        val result = oppdaterBrev(
            brevId = brev.info.id,
            nyttRedigertbrev = redigertSignatur,
        )
        assertThat(result).isSuccess {
            assertThat(it.redigertBrev.asV1().signatur.saksbehandlerNavn).isEqualTo("Ny signatur")
        }
    }
}