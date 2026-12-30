package no.nav.pensjon.brev.skribenten.services

import no.nav.pensjon.brev.skribenten.SafConfig
import no.nav.pensjon.brev.skribenten.auth.FakeAuthService
import no.nav.pensjon.brev.skribenten.model.JournalpostId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SafServiceTest {
    private val config = object : SafSettings {
        override val saf = SafConfig(url = "http://saf.test/graphql", restUrl = "http://saf.test/rest", scope = "test-scope")
    }

    @Test
    fun `graphql-feil med journalpost null gir ERROR`() {
        val respons = mapOf(
            "data" to mapOf("journalpost" to null),
            "errors" to listOf(mapOf("message" to "Tilgang til ressurs ble avvist")),
        )

        httpClientTest(respons) { engine ->
            val service = SafServiceHttp(config, FakeAuthService, engine)

            assertEquals(JournalpostLoadingResult.ERROR, service.waitForJournalpostStatusUnderArbeid(JournalpostId(1)))
        }
    }

    @Test
    fun `journalpost under arbeid gir READY`() {
        val respons = mapOf(
            "data" to mapOf("journalpost" to mapOf("journalpostId" to "1", "journalstatus" to "UNDER_ARBEID")),
        )

        httpClientTest(respons) { engine ->
            val service = SafServiceHttp(config, FakeAuthService, engine)

            assertEquals(JournalpostLoadingResult.READY, service.waitForJournalpostStatusUnderArbeid(JournalpostId(1)))
        }
    }
}
