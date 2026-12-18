package no.nav.pensjon.brev.skribenten.kryptering

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.accept
import io.ktor.client.request.basicAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.basic
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import no.nav.pensjon.brev.skribenten.MockPrincipal
import no.nav.pensjon.brev.skribenten.OboClientConfig
import no.nav.pensjon.brev.skribenten.auth.AppTokenService
import no.nav.pensjon.brev.skribenten.auth.TokenResponse
import no.nav.pensjon.brev.skribenten.auth.PrincipalInContext
import no.nav.pensjon.brev.skribenten.model.NavIdent
import no.nav.pensjon.brev.skribenten.skribentenContenNegotiation
import no.nav.pensjon.brevbaker.api.model.BrevbakerType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class KrypteringRouteTest {
    private val pid = BrevbakerType.Pid("syntetisk-pid")
    private val principal = MockPrincipal(NavIdent("Z123456"), "Testbruker")
    private val settings = object : PidEncryptionSettings {
        override val pidEncryption = OboClientConfig("http://pid-encryption.test", "pid-encryption-scope")
    }
    private val fakeAppTokenService = object : AppTokenService {
        override suspend fun getClientCredentialsToken(scope: String) = TokenResponse.ClientCredentialsToken("test-token", "Bearer", 3600)
    }

    @Test
    fun `sender pid som ren tekst og returnerer kryptert pid som JSON-streng`() {
        val appTokenService = object : AppTokenService {
            override suspend fun getClientCredentialsToken(scope: String): TokenResponse.ClientCredentialsToken {
                assertThat(scope).isEqualTo(settings.pidEncryption.scope)
                return TokenResponse.ClientCredentialsToken("test-token", "Bearer", 3600)
            }
        }
        MockEngine { request ->
            assertThat(request.method).isEqualTo(HttpMethod.Post)
            assertThat(request.url).isEqualTo(Url("${settings.pidEncryption.url}/api/encrypt"))
            assertThat(request.body.contentType?.withoutParameters()).isEqualTo(ContentType.Text.Plain)
            assertThat(request.headers[HttpHeaders.Accept]).isEqualTo(ContentType.Text.Plain.toString())
            assertThat(request.headers[HttpHeaders.Authorization]).isEqualTo("Bearer test-token")
            assertThat(request.body.toByteArray().decodeToString()).isEqualTo(pid.value)
            respond("kryptert-testverdi")
        }.use { engine ->
            withKrypteringRoute(PidEncryptionClient(settings, appTokenService, engine)) {
                val response = postPid("\"${pid.value}\"")

                assertThat(response.status).isEqualTo(HttpStatusCode.OK)
                assertThat(response.contentType()?.withoutParameters()).isEqualTo(ContentType.Application.Json)
                assertThat(response.bodyAsText()).isEqualTo("\"kryptert-testverdi\"")
            }
        }
    }

    @Test
    fun `avviser JSON-objekt uten aa kalle krypteringstjenesten`() {
        val encryptionClient = object : EncryptionClient {
            override suspend fun krypter(pid: BrevbakerType.Pid): KryptertPid =
                throw AssertionError("Ugyldig request skal ikke sendes til krypteringstjenesten")
        }
        withKrypteringRoute(encryptionClient) {
            assertThat(postPid("""{"pid":"${pid.value}"}""").status).isEqualTo(HttpStatusCode.BadRequest)
        }
    }

    @Test
    fun `behandler ikke feilsvar fra krypteringstjenesten som kryptert pid`() {
        MockEngine { respond("testdetaljer fra krypteringstjenesten", HttpStatusCode.ServiceUnavailable) }.use { engine ->
            PidEncryptionClient(settings, fakeAppTokenService, engine).use { client ->
                val exception = assertThrows<KrypteringException> {
                    runBlocking { client.krypter(pid) }
                }
                assertThat(exception.status).isEqualTo(HttpStatusCode.InternalServerError)
                assertThat(exception).hasMessageContaining("503").hasMessageNotContaining("testdetaljer")
            }
        }
    }

    private fun withKrypteringRoute(
        encryptionClient: EncryptionClient,
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            skribentenContenNegotiation()
            install(Authentication) {
                basic { validate { principal } }
            }
            dependencies { provide { encryptionClient } }
            routing {
                authenticate {
                    install(PrincipalInContext)
                    krypteringRoute()
                }
            }
        }
        block()
    }

    private suspend fun ApplicationTestBuilder.postPid(json: String) = client.post("/krypter") {
        basicAuth("testbruker", "testpassord")
        contentType(ContentType.Application.Json)
        accept(ContentType.Application.Json)
        setBody(json)
    }
}
