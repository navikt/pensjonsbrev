package no.nav.pensjon.brev.skribenten.services

import io.ktor.callid.withCallId
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.runBlocking
import no.nav.pensjon.brev.skribenten.NoAuthClientConfig
import no.nav.pensjon.brev.skribenten.common.InMemoryCache
import no.nav.pensjon.brev.skribenten.model.OrgNr
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.concurrent.atomic.AtomicBoolean

class EnhetsregisterClientTest {
    private val config = object : EnhetsregisterSettings {
        override val enhetsregister = NoAuthClientConfig("https://brreg.test/enhetsregisteret/api")
    }
    private val underenhet = """{
        "organisasjonsnummer":"974551918",
        "navn":"FLORØ NAV",
        "organisasjonsform":{"kode":"BEDR","beskrivelse":"Underenhet"},
        "overordnetEnhet":"974774909",
        "beliggenhetsadresse":{"adresse":["Hans Blomgate 39"],"poststed":"FLORØ","landkode":"NO"}
    }"""
    private val tomtSoekesvar = """{"page":{"totalElements":0}}"""

    @Test
    fun `soeker i begge samlinger og taaler respons uten embedded ved null treff`(): Unit = runBlocking {
        val callId = "test-kall-id"
        val engine = MockEngine { request ->
            assertThat(request.method).isEqualTo(HttpMethod.Get)
            assertThat(request.url.parameters["navn"]).isEqualTo("NAV & Co")
            assertThat(request.url.parameters["size"]).isEqualTo("20")
            assertThat(request.headers[HttpHeaders.XRequestId]).isEqualTo(callId)
            assertThat(request.headers["Nav-Call-Id"]).isEqualTo(callId)
            respondNavnesoek(request.url.encodedPath.substringAfterLast('/'))
        }
        EnhetsregisterClientHttp(config, InMemoryCache(), engine).use { client ->
            withCallId(callId) {
                val treff = client.soek("NAV & Co")
                assertThat(treff.totaltAntall).isEqualTo(21)
                assertThat(treff.enheter.single().overordnetEnhet).isEqualTo(OrgNr("974774909"))
                assertThat(treff.enheter.single().beliggenhetsadresse?.poststed).isEqualTo("FLORØ")
            }
        }
    }

    @Test
    fun `beholder relevansrekkefoelgen fra Brreg og fletter hovedenheter og underenheter`(): Unit = runBlocking {
        fun enhet(orgnr: String, navn: String) = """{"organisasjonsnummer":"$orgnr","navn":"$navn","organisasjonsform":{"kode":"AS"}}"""
        val engine = MockEngine { request ->
            assertThat(request.url.parameters.contains("sort")).isFalse()
            when (request.url.encodedPath.substringAfterLast('/')) {
                "enheter" -> respondJson("""{"_embedded":{"enheter":[${enhet("111111111", "COMPUTAS AS")},${enhet("222222222", "ACME AS")}]},"page":{"totalElements":2}}""")
                "underenheter" -> respondJson("""{"_embedded":{"underenheter":[${enhet("333333333", "COMPUTAS AS AVD")}]},"page":{"totalElements":1}}""")
                else -> error("Uventet rute")
            }
        }
        EnhetsregisterClientHttp(config, InMemoryCache(), engine).use { client ->
            assertThat(client.soek("Computas AS").enheter.map { it.navn })
                .containsExactly("COMPUTAS AS", "COMPUTAS AS AVD", "ACME AS")
        }
    }

    @Test
    fun `gjenbruker navnetreff bare for samme soeketekst`(): Unit = runBlocking {
        val annetNavn = "Testbedrift 000000-00000"
        val engine = MockEngine { request ->
            respondNavnesoek(
                request.url.encodedPath.substringAfterLast('/'),
                totaltAntall = if (request.url.parameters["navn"] == "NAV") 21 else 1,
            )
        }
        EnhetsregisterClientHttp(config, InMemoryCache(), engine).use { client ->
            val resultat = client.soek("NAV")
            val annetResultat = client.soek(annetNavn)
            assertThat(resultat.totaltAntall).isEqualTo(21)
            assertThat(annetResultat.totaltAntall).isEqualTo(1)
            assertThat(client.soek("NAV")).isEqualTo(resultat)
            assertThat(client.soek(annetNavn)).isEqualTo(annetResultat)
            assertThat(engine.requestHistory.map { it.url.parameters["navn"] })
                .containsExactlyInAnyOrder("NAV", "NAV", annetNavn, annetNavn)
        }
    }

    @Test
    fun `navnesoek uten treff caches`(): Unit = runBlocking {
        val engine = MockEngine { respondJson(tomtSoekesvar) }
        EnhetsregisterClientHttp(config, InMemoryCache(), engine).use { client ->
            repeat(2) { assertThat(client.soek("Ukjent bedrift").enheter).isEmpty() }
            assertThat(engine.requestHistory).hasSize(2)
        }
    }

    @Test
    fun `feil i en samling caches ikke som navnetreff`(): Unit = runBlocking {
        val underenheterTilgjengelig = AtomicBoolean(false)
        val engine = MockEngine { request ->
            val samling = request.url.encodedPath.substringAfterLast('/')
            if (samling == "underenheter" && !underenheterTilgjengelig.get()) {
                respondError(HttpStatusCode.TooManyRequests)
            } else {
                respondNavnesoek(samling)
            }
        }
        EnhetsregisterClientHttp(config, InMemoryCache(), engine).use { client ->
            assertThrows<EnhetsregisterUtilgjengelig> { client.soek("NAV") }
            underenheterTilgjengelig.set(true)
            assertThat(client.soek("NAV").enheter).hasSize(1)
            assertThat(engine.requestHistory.count { it.url.encodedPath.endsWith("/underenheter") }).isEqualTo(2)
        }
    }

    @Test
    fun `oppslag proever underenheter ved 404 og cacher vellykket svar`(): Unit = runBlocking {
        val engine = MockEngine { request ->
            when (request.url.encodedPath.substringAfter("/api/")) {
                "enheter/974551918" -> respondError(HttpStatusCode.NotFound)
                "underenheter/974551918" -> respondJson(underenhet)
                else -> error("Uventet rute")
            }
        }
        EnhetsregisterClientHttp(config, InMemoryCache(), engine).use { client ->
            val orgnr = OrgNr("974551918")
            assertThat(client.hent(orgnr)?.navn).isEqualTo("FLORØ NAV")
            assertThat(client.hent(orgnr)?.navn).isEqualTo("FLORØ NAV")
            assertThat(engine.requestHistory).hasSize(2)
        }
    }

    @Test
    fun `410 gir ikke treff og caches ikke`(): Unit = runBlocking {
        val engine = MockEngine { respondError(HttpStatusCode.Gone) }
        EnhetsregisterClientHttp(config, InMemoryCache(), engine).use { client ->
            repeat(2) { assertThat(client.hent(OrgNr("974551918"))).isNull() }
            assertThat(engine.requestHistory).hasSize(2)
        }
    }

    @Test
    fun `502 forsoekes paa nytt en gang`(): Unit = runBlocking {
        val engine = MockEngine { respondError(HttpStatusCode.BadGateway) }
        EnhetsregisterClientHttp(config, InMemoryCache(), engine).use { client ->
            assertThrows<EnhetsregisterUtilgjengelig> { client.hent(OrgNr("974551918")) }
            assertThat(engine.requestHistory).hasSize(2)
        }
    }

    @Test
    fun `429 gir feil og forsoekes ikke paa nytt`(): Unit = runBlocking {
        val engine = MockEngine { respondError(HttpStatusCode.TooManyRequests) }
        EnhetsregisterClientHttp(config, InMemoryCache(), engine).use { client ->
            assertThrows<EnhetsregisterUtilgjengelig> { client.hent(OrgNr("974551918")) }
            assertThat(engine.requestHistory).hasSize(1)
        }
    }

    private fun MockRequestHandleScope.respondNavnesoek(samling: String, totaltAntall: Int = 21) = when (samling) {
        "enheter" -> respondJson(tomtSoekesvar)
        "underenheter" -> respondJson("""{"_embedded":{"underenheter":[$underenhet]},"page":{"totalElements":$totaltAntall}}""")
        else -> error("Uventet rute")
    }

    private fun MockRequestHandleScope.respondJson(json: String) =
        respond(json, headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
}
