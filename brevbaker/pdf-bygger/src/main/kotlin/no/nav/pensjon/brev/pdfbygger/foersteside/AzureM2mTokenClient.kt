package no.nav.pensjon.brev.pdfbygger.foersteside

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import io.ktor.http.isSuccess
import io.ktor.serialization.jackson.jackson
import java.io.Closeable
import java.time.Instant

class AzureM2mTokenClient(
    private val tokenEndpoint: String,
    private val clientId: String,
    private val clientSecret: String,
    private val scope: String,
    engine: HttpClientEngine = CIO.create(),
) : Closeable {
    @Volatile
    private var cachedToken: CachedToken? = null

    private val client = HttpClient(engine) {
        install(ContentNegotiation) { jackson {} }
    }

    suspend fun getToken(): String =
        cachedToken?.takeIf { Instant.now().isBefore(it.expiresAt) }?.token
            ?: fetchNewToken().also { cachedToken = it }.token

    private suspend fun fetchNewToken(): CachedToken {
        val response = client.submitForm(
            url = tokenEndpoint,
            formParameters = Parameters.build {
                append("grant_type", "client_credentials")
                append("client_id", clientId)
                append("client_secret", clientSecret)
                append("scope", scope)
            },
        )
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Klarte ikke hente M2M-token for $scope: ${response.status} ${response.bodyAsText()}")
        }
        val token = response.body<TokenResponse>()
        return CachedToken(token.accessToken, Instant.now().plusSeconds(token.expiresIn).minusSeconds(30))
    }

    override fun close() = client.close()

    private data class CachedToken(val token: String, val expiresAt: Instant)

    @JsonIgnoreProperties(ignoreUnknown = true)
    private data class TokenResponse(
        @param:JsonProperty("access_token") val accessToken: String,
        @param:JsonProperty("expires_in") val expiresIn: Long,
    )
}
