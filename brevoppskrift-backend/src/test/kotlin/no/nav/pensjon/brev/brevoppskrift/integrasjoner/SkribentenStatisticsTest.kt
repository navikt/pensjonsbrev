package no.nav.pensjon.brev.brevoppskrift.integrasjoner

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import no.nav.pensjon.brev.brevoppskrift.AzureConfig
import no.nav.pensjon.brev.brevoppskrift.SkribentenStatisticsConfig
import no.nav.pensjon.brev.brevoppskrift.api.ApiFailure
import no.nav.pensjon.brev.brevoppskrift.auth.EntraAudience
import no.nav.pensjon.brev.brevoppskrift.auth.EntraGroupId
import no.nav.pensjon.brev.brevoppskrift.auth.UserAccessToken
import no.nav.pensjon.brev.brevoppskrift.createMetrics
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class SkribentenStatisticsTest {
    private val metrics = createMetrics()
    private val azure = AzureConfig(
        issuer = "https://issuer.invalid",
        audience = EntraAudience("backend"),
        jwksUri = "https://issuer.invalid/jwks",
        tokenEndpoint = "https://issuer.invalid/token",
        clientSecret = "synthetic-secret",
        preAuthApps = emptyList(),
        editorGroupId = EntraGroupId("editors"),
    )
    private val config = SkribentenStatisticsConfig(
        baseUrl = "http://skribenten-backend",
        scope = "api://dev-gcp.pensjonsbrev.skribenten-backend/.default",
    )

    @AfterEach
    fun closeMetrics() {
        metrics.close()
    }

    @Test
    fun `exchanges the validated user assertion and returns the matching template count`(): Unit = runBlocking {
        val assertion = UserAccessToken("validated-user-assertion")
        val engine = MockEngine { request ->
            if (request.url.host == "issuer.invalid") {
                assertThat(request.method).isEqualTo(HttpMethod.Post)
                assertThat(request.url.encodedPath).isEqualTo("/token")
                assertThat(request.headers[HttpHeaders.Authorization]).isNull()
                val body = request.body as FormDataContent
                assertThat(body.contentType.toString()).startsWith("application/x-www-form-urlencoded")
                val form = body.formData
                assertThat(form["grant_type"]).isEqualTo("urn:ietf:params:oauth:grant-type:jwt-bearer")
                assertThat(form["client_id"]).isEqualTo("backend")
                assertThat(form["client_secret"]).isEqualTo("synthetic-secret")
                assertThat(form["assertion"]).isEqualTo("validated-user-assertion")
                assertThat(form["scope"]).isEqualTo(config.scope)
                assertThat(form["requested_token_use"]).isEqualTo("on_behalf_of")
                respond(
                    """{"access_token":"downstream-token"}""",
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            } else {
                assertThat(request.method).isEqualTo(HttpMethod.Get)
                assertThat(request.url.encodedPath).isEqualTo("/statistikk/REDIGERBAR_1")
                assertThat(request.url.parameters.isEmpty()).isTrue()
                assertThat(request.headers[HttpHeaders.Authorization]).isEqualTo("Bearer downstream-token")
                respond(
                    """{"brevkode":"REDIGERBAR_1","antallKladder":7}""",
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }

        engine.use {
            SkribentenStatistics(it, metrics, azure, config).use { service ->
                val result = service.getStatistics(assertion, "REDIGERBAR_1")
                assertThat(result.antallRegistreringer).isEqualTo(7)
            }
        }
        assertThat(assertion.toString()).isEqualTo("[redacted]")
        assertThat(azure.toString()).doesNotContain("synthetic-secret")
    }

    @Test
    fun `denies access on the Skribenten group check and known OBO access errors`(): Unit = runBlocking {
        val downstreamForbidden = MockEngine { request ->
            if (request.url.host == "issuer.invalid") respond("""{"access_token":"downstream-token"}""")
            else respond("private error detail", HttpStatusCode.Forbidden)
        }
        downstreamForbidden.use {
            SkribentenStatistics(it, metrics, azure, config).use { service ->
                val failure = runCatching { service.getStatistics(UserAccessToken("validated-assertion"), "BREV_1") }.exceptionOrNull()
                assertThat(failure).isInstanceOf(ApiFailure::class.java)
                assertThat((failure as ApiFailure).status).isEqualTo(HttpStatusCode.Forbidden)
                assertThat(failure.message).doesNotContain("private error detail")
            }
        }

        for (error in listOf(
            """{"error":"invalid_grant","error_description":"private error detail"}""",
            """{"error":"invalid_request","error_codes":[50105],"error_description":"private error detail"}""",
        )) {
            val oboDenied = MockEngine {
                respond(error, HttpStatusCode.BadRequest)
            }
            oboDenied.use {
                SkribentenStatistics(it, metrics, azure, config).use { service ->
                    val failure = runCatching { service.getStatistics(UserAccessToken("validated-assertion"), "BREV_1") }.exceptionOrNull()
                    assertThat(failure).isInstanceOf(ApiFailure::class.java)
                    assertThat((failure as ApiFailure).status).isEqualTo(HttpStatusCode.Forbidden)
                    assertThat(failure.message).doesNotContain("private error detail")
                }
            }
        }
    }

    @Test
    fun `rejects unsafe template codes before transport and sanitizes upstream failures`(): Unit = runBlocking {
        var calls = 0
        val invalidCodeEngine = MockEngine { calls++; respond("") }
        invalidCodeEngine.use {
            SkribentenStatistics(it, metrics, azure, config).use { service ->
                val failure = runCatching { service.getStatistics(UserAccessToken("validated-assertion"), "../private") }.exceptionOrNull()
                assertThat(failure).isInstanceOf(ApiFailure::class.java)
                assertThat((failure as ApiFailure).status).isEqualTo(HttpStatusCode.BadRequest)
            }
        }
        assertThat(calls).isZero()

        val upstreamFailure = MockEngine { request ->
            if (request.url.host == "issuer.invalid") respond("""{"access_token":"downstream-token"}""")
            else respond("private upstream error", HttpStatusCode.ServiceUnavailable)
        }
        upstreamFailure.use {
            SkribentenStatistics(it, metrics, azure, config).use { service ->
                val failure = runCatching { service.getStatistics(UserAccessToken("validated-assertion"), "BREV_1") }.exceptionOrNull()
                assertThat(failure).isInstanceOf(SkribentenStatisticsUnavailable::class.java)
                assertThat(failure?.message).doesNotContain("private upstream error")
            }
        }
    }
}
