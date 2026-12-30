package no.nav.pensjon.brev.brevoppskrift.integrasjoner

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.JsonNode
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import io.ktor.util.network.UnresolvedAddressException
import kotlinx.coroutines.CancellationException
import no.nav.pensjon.brev.brevoppskrift.AzureConfig
import no.nav.pensjon.brev.brevoppskrift.auth.UserAccessToken
import no.nav.pensjon.brev.brevoppskrift.draftObjectMapper
import no.nav.pensjon.brev.brevoppskrift.services.ClientOperation
import no.nav.pensjon.brev.brevoppskrift.services.metricsOperation
import java.io.IOException

class OnBehalfOfDenied : RuntimeException("ON_BEHALF_OF_DENIED")

class OnBehalfOfUnavailable : RuntimeException("ON_BEHALF_OF_UNAVAILABLE")

class OnBehalfOfTokens(
    private val client: HttpClient,
    private val azure: AzureConfig,
) {
    suspend fun tokenFor(assertion: UserAccessToken, scope: String): String {
        val response = ioCall(::OnBehalfOfUnavailable) {
            client.submitForm(
                url = azure.tokenEndpoint,
                formParameters = parameters {
                    append("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer")
                    append("client_id", azure.audience.value)
                    append("client_secret", azure.clientSecret)
                    append("assertion", assertion.rawValue())
                    append("scope", scope)
                    append("requested_token_use", "on_behalf_of")
                },
            ) {
                metricsOperation(ClientOperation.TOKEN)
            }
        }
        val json = response.boundedJson(MAX_RESPONSE_LENGTH, ::OnBehalfOfUnavailable)
        if (!response.status.isSuccess()) {
            throw if (isAccessDenied(json)) OnBehalfOfDenied() else OnBehalfOfUnavailable()
        }

        val token = json.path("access_token")
        if (!token.isTextual || token.textValue().isBlank() || token.textValue().length > MAX_TOKEN_LENGTH ||
            token.textValue().any { it.isWhitespace() || it.isISOControl() }
        ) {
            throw OnBehalfOfUnavailable()
        }
        return token.textValue()
    }

    private fun isAccessDenied(error: JsonNode): Boolean =
        error.path("error").asText() == "invalid_grant" ||
            error.path("error_codes").takeIf(JsonNode::isArray)?.any { it.asInt(-1) == AZURE_USER_NOT_ASSIGNED } == true

    private companion object {
        const val MAX_RESPONSE_LENGTH = 8 * 1024
        const val MAX_TOKEN_LENGTH = 16 * 1024
        const val AZURE_USER_NOT_ASSIGNED = 50105
    }
}

internal suspend fun <T> ioCall(unavailable: () -> Throwable, call: suspend () -> T): T =
    try {
        call()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IOException) {
        throw unavailable()
    } catch (_: HttpRequestTimeoutException) {
        throw unavailable()
    } catch (_: ConnectTimeoutException) {
        throw unavailable()
    } catch (_: SocketTimeoutException) {
        throw unavailable()
    } catch (_: UnresolvedAddressException) {
        throw unavailable()
    }

internal suspend fun HttpResponse.boundedJson(maxLength: Int, unavailable: () -> Throwable): JsonNode {
    val body = ioCall(unavailable) { bodyAsText() }
    if (body.length > maxLength) throw unavailable()
    return try {
        draftObjectMapper.readTree(body) ?: throw unavailable()
    } catch (_: JacksonException) {
        throw unavailable()
    }
}
