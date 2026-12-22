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

class EnhetsregisterServiceTest {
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

    @Test
    fun `søker i begge samlinger og tåler respons uten embedded ved null treff`(): Unit = runBlocking {
        val engine = MockEngine { request ->
            assertThat(request.method).isEqualTo(HttpMethod.Get)
            assertThat(request.url.parameters["navn"]).isEqualTo("NAV & Co")
            assertThat(request.url.parameters["size"]).isEqualTo("20")
            assertThat(request.headers[HttpHeaders.XRequestId]).isNull()
            assertThat(request.headers["Nav-Call-Id"]).isNull()
            when (request.url.encodedPath.substringAfterLast('/')) {
                "enheter" -> respondJson("""{"page":{"totalElements":0}}""")
                "underenheter" -> respondJson("""{"_embedded":{"underenheter":[$underenhet]},"page":{"totalElements":21}}""")
                else -> error("Uventet rute")
            }
        }
        EnhetsregisterServiceHttp(config, InMemoryCache(), engine).use { service ->
            withCallId("intern-sporings-id") {
                val treff = service.soek("NAV & Co")
                assertThat(treff.totaltAntall).isEqualTo(21)
                assertThat(treff.enheter.single().overordnetEnhet).isEqualTo(OrgNr("974774909"))
                assertThat(treff.enheter.single().beliggenhetsadresse?.poststed).isEqualTo("FLORØ")
            }
        }
    }

    @Test
    fun `oppslag prøver underenheter ved 404 og cacher vellykket svar`(): Unit = runBlocking {
        val engine = MockEngine { request ->
            when (request.url.encodedPath.substringAfter("/api/")) {
                "enheter/974551918" -> respondError(HttpStatusCode.NotFound)
                "underenheter/974551918" -> respondJson(underenhet)
                else -> error("Uventet rute")
            }
        }
        EnhetsregisterServiceHttp(config, InMemoryCache(), engine).use { service ->
            val orgnr = OrgNr("974551918")
            assertThat(service.hent(orgnr)?.navn).isEqualTo("FLORØ NAV")
            assertThat(service.hent(orgnr)?.navn).isEqualTo("FLORØ NAV")
            assertThat(engine.requestHistory).hasSize(2)
        }
    }

    @Test
    fun `410 gir ikke treff og caches ikke`(): Unit = runBlocking {
        val engine = MockEngine { respondError(HttpStatusCode.Gone) }
        EnhetsregisterServiceHttp(config, InMemoryCache(), engine).use { service ->
            repeat(2) { assertThat(service.hent(OrgNr("974551918"))).isNull() }
            assertThat(engine.requestHistory).hasSize(2)
        }
    }

    @Test
    fun `fersk verifisering av en fjernet enhet tømmer et tidligere cachetreff`(): Unit = runBlocking {
        var fjernet = false
        val engine = MockEngine {
            if (fjernet) respondError(HttpStatusCode.Gone) else respondJson(underenhet)
        }
        EnhetsregisterServiceHttp(config, InMemoryCache(), engine).use { service ->
            val orgnr = OrgNr("974551918")
            assertThat(service.hent(orgnr)).isNotNull()
            fjernet = true
            assertThat(service.hent(orgnr, oppdater = true)).isNull()
            assertThat(service.hent(orgnr)).isNull()
            assertThat(engine.requestHistory).hasSize(3)
        }
    }

    @Test
    fun `429 gir feil og forsøkes ikke på nytt`(): Unit = runBlocking {
        val engine = MockEngine { respondError(HttpStatusCode.TooManyRequests) }
        EnhetsregisterServiceHttp(config, InMemoryCache(), engine).use { service ->
            assertThrows<EnhetsregisterUtilgjengelig> { service.hent(OrgNr("974551918")) }
            assertThat(engine.requestHistory).hasSize(1)
        }
    }

    private fun MockRequestHandleScope.respondJson(json: String) =
        respond(json, headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
}
