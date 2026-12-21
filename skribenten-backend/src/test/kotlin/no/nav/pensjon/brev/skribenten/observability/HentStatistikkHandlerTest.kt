package no.nav.pensjon.brev.skribenten.observability

import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevkode
import no.nav.pensjon.brev.skribenten.Testbrevkoder
import no.nav.pensjon.brev.skribenten.brevredigering.application.BrevredigeringHandlerTestBase
import no.nav.pensjon.brev.skribenten.isSuccess
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated

@Isolated
class HentStatistikkHandlerTest : BrevredigeringHandlerTestBase() {
    private val handler by lazy { HentStatistikkHandler(transactional) }

    private suspend fun antall(brevkode: RedigerbarBrevkode): Int {
        var antall = -1
        assertThat(handler(HentStatistikkHandler.Request(brevkode))).isSuccess {
            assertThat(it.brevkode).isEqualTo(brevkode)
            antall = it.antallKladder
        }
        return antall
    }

    @Test
    suspend fun `teller kladder for brevkoden`() {
        val foer = antall(Testbrevkoder.INFORMASJONSBREV)
        opprettBrev(brevkode = Testbrevkoder.INFORMASJONSBREV)
        opprettBrev(brevkode = Testbrevkoder.INFORMASJONSBREV)

        assertThat(antall(Testbrevkoder.INFORMASJONSBREV)).isEqualTo(foer + 2)
    }

    @Test
    suspend fun `gir null for brevkode uten kladder`() {
        val resultat = handler(HentStatistikkHandler.Request(RedigerbarBrevkode("FINNES_IKKE")))

        assertThat(resultat).isSuccess { assertThat(it.antallKladder).isEqualTo(0) }
    }
}
