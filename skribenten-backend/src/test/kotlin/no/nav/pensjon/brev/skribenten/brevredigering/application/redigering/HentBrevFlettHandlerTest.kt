package no.nav.pensjon.brev.skribenten.brevredigering.application.redigering

import no.nav.pensjon.brev.skribenten.auth.withPrincipal
import no.nav.pensjon.brev.skribenten.brevredigering.application.BrevredigeringHandlerTestBase
import no.nav.pensjon.brev.skribenten.brevredigering.application.redigering.fletting.HentBrevFlettHandler
import no.nav.pensjon.brev.skribenten.db.Hash
import no.nav.pensjon.brev.skribenten.letter.letter
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.ParagraphImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.LiteralImpl
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class HentBrevFlettHandlerTest : BrevredigeringHandlerTestBase() {

    @Test
    suspend fun `flettet brev returneres med hash av det flettede brevet`() {
        val brev = opprettBrev().resultOrFail()

        brevbakerService.renderMarkupResultat = {
            letter(ParagraphImpl(1, true, listOf(LiteralImpl(1, "ny tekst i malen")))).medSignatur(
                saksbehandler = saksbehandler1Principal.fullName, attestant = null
            )
        }

        val flettet = withPrincipal(saksbehandler1Principal) {
            hentBrevFlett(HentBrevFlettHandler.Request(brev.info.id, sak1.saksId))
        }

        val flettetBrev = flettet!!.resultOrFail()
        assertThat(flettetBrev.redigertBrev).isNotEqualTo(brev.redigertBrev)
        assertThat(flettetBrev.redigertBrevHash).isEqualTo(Hash.read(flettetBrev.redigertBrev))
        assertThat(flettetBrev.redigertBrevHash).isNotEqualTo(brev.redigertBrevHash)
    }
}
