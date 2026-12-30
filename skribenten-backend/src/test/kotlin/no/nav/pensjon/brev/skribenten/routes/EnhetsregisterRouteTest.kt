package no.nav.pensjon.brev.skribenten.routes

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import no.nav.pensjon.brev.skribenten.MockPrincipal
import no.nav.pensjon.brev.skribenten.OboClientConfig
import no.nav.pensjon.brev.skribenten.auth.FakeAuthService
import no.nav.pensjon.brev.skribenten.auth.withPrincipal
import no.nav.pensjon.brev.skribenten.common.InMemoryCache
import no.nav.pensjon.brev.skribenten.model.NavIdent
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.services.EregServicesClient
import no.nav.pensjon.brev.skribenten.services.EregServicesSettings
import no.nav.pensjon.brev.skribenten.services.Registerenhet
import no.nav.pensjon.brev.skribenten.services.mockEngine
import no.nav.pensjon.brev.skribenten.skribentenContenNegotiation
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class EnhetsregisterRouteTest {
    private val eregSettings = object : EregServicesSettings {
        override val ereg = OboClientConfig("http://ereg.test", "fake-scope")
    }
    private val enhet = Registerenhet(OrgNr("974551919"), "FLORØ NAV", Registerenhet.Organisasjonsform("BEDR"))

    @Test
    fun `avviser foedselsnummer og organisasjonsnummer med feil lengde uten oppslag`() = medRuter {
        val avvist = client.post("/enhetsregister/soek") {
            contentType(ContentType.Application.Json)
            setBody("""{"soeketekst":"123456-78901"}""")
        }
        assertThat(avvist.status).isEqualTo(HttpStatusCode.BadRequest)
        assertThat(avvist.contentType()?.withoutParameters()).isEqualTo(ContentType.Text.Plain)
        assertThat(avvist.bodyAsText()).isEqualTo("Oppgi et organisasjonsnavn eller et gyldig organisasjonsnummer")

        assertThat(client.post("/enhetsregister/oppslag") {
            contentType(ContentType.Application.Json)
            setBody("""{"organisasjonsnummer":"97455191"}""")
        }.status).isEqualTo(HttpStatusCode.BadRequest)
    }

    @Test
    fun `direkte oppslag trimmer organisasjonsnummeret ved innlesing`() = medRuter(mockEngine(enhet)) { engine ->
        val response = client.post("/enhetsregister/oppslag") {
            contentType(ContentType.Application.Json)
            setBody("""{"organisasjonsnummer":" 974551919 "}""")
        }
        assertThat(response.status).isEqualTo(HttpStatusCode.OK)
        assertThat(engine.requestHistory.map { it.url.encodedPath }).containsExactly("/v2/organisasjon/974551919")
        assertThat(response.bodyAsText()).contains(""""organisasjonsnummer":"974551919"""")
    }

    @Test
    fun `navnesoek kan inneholde en tallsekvens`() = medRuter(
        mockEngine(EregServicesClient.OrganisasjonSammendragResultat(emptyList(), 0)),
    ) { engine ->
        val response = client.post("/enhetsregister/soek") {
            contentType(ContentType.Application.Json)
            setBody("""{"soeketekst":" Testbedrift 000000-00000 "}""")
        }
        assertThat(response.status).isEqualTo(HttpStatusCode.OK)
        val request = engine.requestHistory.single()
        assertThat(request.url.encodedPath).isEqualTo("/v2/organisasjon/finn")
        assertThat(request.url.parameters["organisasjonsnavn"]).isEqualTo("Testbedrift 000000-00000")
    }

    @Test
    fun `soek etter gyldig organisasjonsnummer bruker direkte oppslag`() = medRuter(mockEngine(enhet)) { engine ->
        val response = client.post("/enhetsregister/soek") {
            contentType(ContentType.Application.Json)
            setBody("""{"soeketekst":"974551919"}""")
        }
        assertThat(response.status).isEqualTo(HttpStatusCode.OK)
        assertThat(engine.requestHistory.map { it.url.encodedPath }).containsExactly("/v2/organisasjon/974551919")
        assertThat(response.bodyAsText()).contains(""""organisasjonsnummer":"974551919"""")
    }

    private fun medRuter(
        engine: MockEngine = MockEngine { error("Uventet EREG-kall") },
        block: suspend ApplicationTestBuilder.(MockEngine) -> Unit,
    ) = engine.use {
        testApplication {
            application {
                skribentenContenNegotiation()
                intercept(ApplicationCallPipeline.Call) {
                    withPrincipal(MockPrincipal(NavIdent("Z123456"), "TestPrincipal")) { proceed() }
                }
                dependencies {
                    provide {
                        EregServicesClient(eregSettings, InMemoryCache(), FakeAuthService, engine)
                    }
                }
                routing { enhetsregisterRoute() }
            }
            block(engine)
        }
    }
}
