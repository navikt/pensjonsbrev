package no.nav.pensjon.brev.skribenten.auth

import com.fasterxml.jackson.annotation.*
import com.fasterxml.jackson.databind.DeserializationFeature
import io.ktor.client.call.*
import io.ktor.client.engine.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.utils.io.core.*
import no.nav.pensjon.brev.skribenten.*
import no.nav.pensjon.brev.skribenten.common.*
import no.nav.pensjon.brev.skribenten.services.HttpClientFactory.lagHttpClient
import no.nav.pensjon.brev.skribenten.services.installRetry
import no.nav.pensjon.brev.skribenten.services.metricsRoute
import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

@JsonTypeInfo(use = JsonTypeInfo.Id.DEDUCTION)
@JsonSubTypes(JsonSubTypes.Type(TokenResponse.OnBehalfOfToken::class), JsonSubTypes.Type(TokenResponse.ErrorResponse::class))
sealed class TokenResponse {
    data class OnBehalfOfToken(
        @JsonProperty("access_token") val accessToken: String,
        @JsonProperty("refresh_token") val refreshToken: String,
        @JsonProperty("token_type") val tokenType: String,
        @JsonProperty("scope") val scope: String,
        @JsonProperty("expires_in") val expiresIn: Long,
    ) : TokenResponse()

    // Feltene er et delsett av OnBehalfOfToken, så DEDUCTION kan ikke skille dem
    @JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
    data class ClientCredentialsToken(
        @JsonProperty("access_token") val accessToken: String,
        @JsonProperty("token_type") val tokenType: String,
        @JsonProperty("expires_in") val expiresIn: Long,
    ) : TokenResponse()

    data class ErrorResponse(
        @JsonProperty("error") val error: String,
        @JsonProperty("error_description") val error_description: String,
        @JsonProperty("error_codes") val error_codes: List<String>,
        @JsonProperty("timestamp") val timestamp: String,
        @JsonProperty("trace_id") val trace_id: String,
        @JsonProperty("correlation_id") val correlation_id: String,
        @JsonProperty("claims") val claims: String?,
    ) : TokenResponse()
}

interface AuthService {
    suspend fun getOnBehalfOfToken(principal: UserPrincipal, scope: String): TokenResponse.OnBehalfOfToken
}

interface AppTokenService {
    suspend fun getClientCredentialsToken(scope: String): TokenResponse.ClientCredentialsToken
}

interface AzureADSettings {
    val azureAD: AzureADConfig
}

class AzureADService(config: AzureADSettings, private val cache: Cache, engine: HttpClientEngine) : AuthService, AppTokenService, Closeable {
    private val jwtConfig = config.azureAD
    private val logger = LoggerFactory.getLogger(javaClass)
    private val appTokenCache = ConcurrentHashMap<String, CachedAppToken>()

    private class CachedAppToken(val token: TokenResponse.ClientCredentialsToken, val validUntil: TimeSource.Monotonic.ValueTimeMark)

    private val client = lagHttpClient(engine) {
        install(ContentNegotiation) {
            jackson {
                disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            }
        }
        installRetry(logger, maxRetries = 2)
    }

    override suspend fun getOnBehalfOfToken(principal: UserPrincipal, scope: String) =
        cache.cached(Cacheomraade.AD, Pair(principal.navIdent, scope), { it.expiresIn.seconds.minus(5.minutes) }) {
            val response = client.submitForm(
                url = jwtConfig.tokenEndpoint,
                formParameters = Parameters.build {
                    append("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer")
                    append("client_id", jwtConfig.clientId)
                    append("client_secret", jwtConfig.clientSecret)
                    append("assertion", principal.accessToken.token)
                    append("scope", scope)
                    append("requested_token_use", "on_behalf_of")
                }
            ) {
                metricsRoute("oauth2/v2.0/token")
                headers { append(HttpHeaders.ContentType, ContentType.Application.FormUrlEncoded) }
            }
            if (!response.status.isSuccess()) {
                throw AzureAdOnBehalfOfAuthorizationException(response.body<TokenResponse.ErrorResponse>())
            }
            response.body<TokenResponse.OnBehalfOfToken>()
        }

    // Systemtoken er likt for alle brukere, så det caches kun i minnet og ikke i delt cache
    override suspend fun getClientCredentialsToken(scope: String) =
        cachedAppToken(scope) ?: fetchClientCredentialsToken(scope).also { token ->
            val ttl = token.expiresIn.seconds.minus(5.minutes)
            if (ttl.isPositive()) {
                appTokenCache[scope] = CachedAppToken(token, TimeSource.Monotonic.markNow() + ttl)
            }
        }

    private fun cachedAppToken(scope: String): TokenResponse.ClientCredentialsToken? =
        appTokenCache[scope]?.takeIf { it.validUntil.hasNotPassedNow() }?.token

    private suspend fun fetchClientCredentialsToken(scope: String): TokenResponse.ClientCredentialsToken {
        val response = client.submitForm(
            url = jwtConfig.tokenEndpoint,
            formParameters = Parameters.build {
                append("grant_type", "client_credentials")
                append("client_id", jwtConfig.clientId)
                append("client_secret", jwtConfig.clientSecret)
                append("scope", scope)
            }
        ) {
            metricsRoute("oauth2/v2.0/clientCredentialsToken")
            headers { append(HttpHeaders.ContentType, ContentType.Application.FormUrlEncoded) }
        }
        if (!response.status.isSuccess()) {
            throw AzureAdClientCredentialsAuthorizationException(response.body<TokenResponse.ErrorResponse>())
        }
        return response.body<TokenResponse.ClientCredentialsToken>()
    }

    override fun close() { client.close() }
}