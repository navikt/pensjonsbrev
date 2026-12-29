package no.nav.pensjon.brev.skribenten.routes

import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterClient
import no.nav.pensjon.brev.skribenten.services.EnhetssoekResultat
import no.nav.pensjon.brev.skribenten.services.Registerenhet
import no.nav.pensjon.brev.skribenten.skribentenContenNegotiation
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class EnhetsregisterRouteTest {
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
    fun `direkte oppslag trimmer organisasjonsnummeret ved innlesing`() = medRuter(
        oppslag = { Registerenhet(it, "FLORØ NAV", Registerenhet.Organisasjonsform("BEDR")) },
    ) {
        val response = client.post("/enhetsregister/oppslag") {
            contentType(ContentType.Application.Json)
            setBody("""{"organisasjonsnummer":" 974551919 "}""")
        }
        assertThat(response.status).isEqualTo(HttpStatusCode.OK)
        assertThat(response.bodyAsText()).contains(""""organisasjonsnummer":"974551919"""")
    }

    @Test
    fun `navnesoek kan inneholde en tallsekvens`() = medRuter(
        navnesoek = { navn ->
            assertThat(navn).isEqualTo("Testbedrift 000000-00000")
            EnhetssoekResultat(emptyList(), 0)
        },
    ) {
        val response = client.post("/enhetsregister/soek") {
            contentType(ContentType.Application.Json)
            setBody("""{"soeketekst":" Testbedrift 000000-00000 "}""")
        }
        assertThat(response.status).isEqualTo(HttpStatusCode.OK)
    }

    @Test
    fun `soek etter gyldig organisasjonsnummer bruker direkte oppslag`() = medRuter(
        oppslag = { Registerenhet(it, "FLORØ NAV", Registerenhet.Organisasjonsform("BEDR")) },
    ) {
        val response = client.post("/enhetsregister/soek") {
            contentType(ContentType.Application.Json)
            setBody("""{"soeketekst":"974551919"}""")
        }
        assertThat(response.status).isEqualTo(HttpStatusCode.OK)
        assertThat(response.bodyAsText()).contains(""""organisasjonsnummer":"974551919"""", """"totaltAntall":1""")
    }

    private fun medRuter(
        oppslag: (OrgNr) -> Registerenhet? = { error("Uventet oppslag") },
        navnesoek: (String) -> EnhetssoekResultat = { error("Uventet navnesøk") },
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            skribentenContenNegotiation()
            dependencies {
                provide<EnhetsregisterClient> {
                    object : EnhetsregisterClient {
                        override suspend fun soek(navn: String): EnhetssoekResultat = navnesoek(navn)
                        override suspend fun hent(orgnr: OrgNr): Registerenhet? = oppslag(orgnr)
                    }
                }
            }
            routing { enhetsregisterRoute() }
        }
        block()
    }
}
