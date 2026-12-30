package no.nav.pensjon.brev.skribenten

import no.nav.pensjon.brev.skribenten.brevredigering.domain.Poststed
import no.nav.pensjon.brev.skribenten.model.NorskPostnummer
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PostnummerServiceTest {

    @Test
    fun `kan lese inn postnummer fra fil`() {
        val postnummerService = PostnummerService()
        val poststed = postnummerService.hentPoststed(NorskPostnummer("7624"))
        assertEquals(Poststed("EKNE"), poststed)
    }
}