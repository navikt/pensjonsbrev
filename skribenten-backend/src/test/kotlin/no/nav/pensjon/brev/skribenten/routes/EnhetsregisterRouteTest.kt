package no.nav.pensjon.brev.skribenten.routes

import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import no.nav.pensjon.brev.skribenten.FeatureToggleService
import no.nav.pensjon.brev.skribenten.Features
import no.nav.pensjon.brev.skribenten.UnleashToggle
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterService
import no.nav.pensjon.brev.skribenten.services.EnhetssoekResultat
import no.nav.pensjon.brev.skribenten.services.Registerenhet
import no.nav.pensjon.brev.skribenten.skribentenContenNegotiation
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class EnhetsregisterRouteTest {
    @Test
    fun `bryter av blokkerer begge ruter før forespørselen leses`() = medRuter(enabled = false) {
        for (rute in listOf("soek", "oppslag")) {
            assertThat(client.post("/enhetsregister/$rute").status).isEqualTo(HttpStatusCode.NotFound)
        }
    }

    @Test
    fun `avviser fødselsnummer og ugyldig kontrollsiffer uten oppslag`() = medRuter {
        val avvist = client.post("/enhetsregister/soek") {
            contentType(ContentType.Application.Json)
            setBody("""{"soeketekst":"123456-78901"}""")
        }
        assertThat(avvist.status).isEqualTo(HttpStatusCode.BadRequest)
        assertThat(avvist.bodyAsText()).doesNotContain("123456")

        assertThat(client.post("/enhetsregister/oppslag") {
            contentType(ContentType.Application.Json)
            setBody("""{"organisasjonsnummer":"974551919"}""")
        }.status).isEqualTo(HttpStatusCode.BadRequest)
    }

    @Test
    fun `søk etter gyldig organisasjonsnummer bruker direkte oppslag`() = medRuter(
        oppslag = { Registerenhet(it, "FLORØ NAV", Registerenhet.Organisasjonsform("BEDR")) },
    ) {
        val response = client.post("/enhetsregister/soek") {
            contentType(ContentType.Application.Json)
            setBody("""{"soeketekst":"974551918"}""")
        }
        assertThat(response.status).isEqualTo(HttpStatusCode.OK)
        assertThat(response.bodyAsText()).contains(""""organisasjonsnummer":"974551918"""", """"totaltAntall":1""")
    }

    private fun medRuter(
        enabled: Boolean = true,
        oppslag: (OrgNr) -> Registerenhet? = { error("Uventet oppslag") },
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            skribentenContenNegotiation()
            dependencies {
                provide<FeatureToggleService> {
                    object : FeatureToggleService {
                        override suspend fun isEnabled(toggle: UnleashToggle) =
                            toggle == Features.brukEnhetsregisteret && enabled

                        override fun close() {}
                    }
                }
                provide<EnhetsregisterService> {
                    object : EnhetsregisterService {
                        override suspend fun soek(navn: String): EnhetssoekResultat = error("Uventet navnesøk")
                        override suspend fun hent(orgnr: OrgNr, oppdater: Boolean): Registerenhet? = oppslag(orgnr)
                    }
                }
            }
            routing { enhetsregisterRoute() }
        }
        block()
    }
}
