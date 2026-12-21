package no.nav.pensjon.brev.skribenten.brevredigering.application.vedlegg
import no.nav.pensjon.brev.skribenten.brevredigering.application.BrevredigeringHandlerTestBase

import no.nav.pensjon.brev.skribenten.SharedPostgres
import no.nav.pensjon.brev.skribenten.isSuccess
import no.nav.pensjon.brevbaker.api.model.AlltidValgbartVedleggBrevkode
import no.nav.pensjon.brevbaker.api.model.LanguageCode
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.junit.jupiter.api.Test

class HentAlltidValgbareVedleggHandlerTest : BrevredigeringHandlerTestBase() {
    private val handler by lazy { HentAlltidValgbareVedleggHandler(brevtilgang, brevmalService) }

    @Test
    suspend fun `henter alltid valgbare vedlegg sortert med spraaktilgjengelighet`() {
        val brev = opprettBrev().resultOrFail()
        brevbakerService.alltidValgbareVedleggResultat = setOf(
            AlltidValgbartVedleggBrevkode("kode-2", "B vedlegg", setOf(LanguageCode.ENGLISH)),
            AlltidValgbartVedleggBrevkode("kode-1", "A vedlegg", setOf(LanguageCode.BOKMAL)),
            AlltidValgbartVedleggBrevkode("kode-3", "C vedlegg", setOf(LanguageCode.BOKMAL, LanguageCode.ENGLISH)),
        )

        assertThat(handler(HentAlltidValgbareVedleggHandler.Request(brev.info.id, sak1.saksId))).isSuccess {
            assertThat(it).containsExactly(
                ValgbartVedlegg("kode-1", "A vedlegg", setOf(LanguageCode.BOKMAL), false),
                ValgbartVedlegg("kode-2", "B vedlegg", setOf(LanguageCode.ENGLISH), true),
                ValgbartVedlegg("kode-3", "C vedlegg", setOf(LanguageCode.BOKMAL, LanguageCode.ENGLISH), true),
            )
        }
    }

    @Test
    suspend fun `kaller Brevbaker uten aapen databasetransaksjon`() {
        val brev = opprettBrev().resultOrFail()
        var transaksjonUnderKall: Any? = Unit
        brevbakerService.alltidValgbareVedleggHook = { transaksjonUnderKall = TransactionManager.currentOrNull() }

        assertThat(handler(HentAlltidValgbareVedleggHandler.Request(brev.info.id, sak1.saksId))).isSuccess()

        assertThat(transaksjonUnderKall).isNull()
    }
}
