package no.nav.pensjon.brev.brevoppskrift.integrasjoner

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.JsonNode
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.parameters
import io.ktor.http.isSuccess
import io.ktor.util.network.UnresolvedAddressException
import io.micrometer.core.instrument.MeterRegistry
import kotlinx.coroutines.CancellationException
import no.nav.pensjon.brev.brevoppskrift.AzureConfig
import no.nav.pensjon.brev.brevoppskrift.SkribentenStatisticsConfig
import no.nav.pensjon.brev.brevoppskrift.api.ApiFailure
import no.nav.pensjon.brev.brevoppskrift.auth.UserAccessToken
import no.nav.pensjon.brev.brevoppskrift.draftObjectMapper
import no.nav.pensjon.brev.brevoppskrift.services.ClientOperation
import no.nav.pensjon.brev.brevoppskrift.services.ExternalService
import no.nav.pensjon.brev.brevoppskrift.services.HttpClientFactory
import no.nav.pensjon.brev.brevoppskrift.services.metricsOperation
import java.io.Closeable
import java.io.IOException

data class SkribentenStatisticsResponse(val antallRegistreringer: Int)

class SkribentenStatisticsUnavailable : RuntimeException("SKRIBENTEN_STATISTICS_UNAVAILABLE")

class SkribentenStatistics(
    engine: HttpClientEngine,
    metrics: MeterRegistry,
    private val azure: AzureConfig,
    private val config: SkribentenStatisticsConfig,
) : Closeable {
    private val client: HttpClient = HttpClientFactory.lagHttpClient(engine, metrics, ExternalService.SKRIBENTEN)

    suspend fun getStatistics(assertion: UserAccessToken, brevkode: String): SkribentenStatisticsResponse {
        validateBrevkode(brevkode)
        val accessToken = getOnBehalfOfToken(assertion)
        val statisticsUrl = URLBuilder(config.baseUrl).apply {
            appendPathSegments("statistikk", brevkode, encodeSlash = true)
        }.build()
        val response = externalCall {
            client.get(statisticsUrl) {
                bearerAuth(accessToken)
                metricsOperation(ClientOperation.STATISTICS)
            }
        }

        if (response.status == HttpStatusCode.Forbidden) {
            throw accessDenied()
        }
        if (!response.status.isSuccess()) {
            throw SkribentenStatisticsUnavailable()
        }

        val json = responseJson(response)
        val count = json.path("antallKladder")
        val responseBrevkode = json.path("brevkode")
        if (!json.isObject || !responseBrevkode.isTextual || responseBrevkode.textValue() != brevkode ||
            !count.isIntegralNumber || !count.canConvertToInt() || count.intValue() < 0
        ) {
            throw SkribentenStatisticsUnavailable()
        }
        return SkribentenStatisticsResponse(count.intValue())
    }

    private suspend fun getOnBehalfOfToken(assertion: UserAccessToken): String {
        val response = externalCall {
            client.submitForm(
                url = azure.tokenEndpoint,
                formParameters = parameters {
                    append("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer")
                    append("client_id", azure.audience.value)
                    append("client_secret", azure.clientSecret)
                    append("assertion", assertion.rawValue())
                    append("scope", config.scope)
                    append("requested_token_use", "on_behalf_of")
                },
            ) {
                metricsOperation(ClientOperation.TOKEN)
            }
        }
        val json = responseJson(response)
        if (!response.status.isSuccess()) {
            if (isAccessDenied(json)) {
                throw accessDenied()
            }
            throw SkribentenStatisticsUnavailable()
        }

        val token = json.path("access_token")
        if (!token.isTextual || token.textValue().isBlank() || token.textValue().length > MAX_TOKEN_LENGTH ||
            token.textValue().any { it.isWhitespace() || it.isISOControl() }
        ) {
            throw SkribentenStatisticsUnavailable()
        }
        return token.textValue()
    }

    private suspend fun responseJson(response: HttpResponse): JsonNode {
        val body = externalCall { response.bodyAsText() }
        if (body.length > MAX_RESPONSE_LENGTH) {
            throw SkribentenStatisticsUnavailable()
        }
        return try {
            draftObjectMapper.readTree(body) ?: throw SkribentenStatisticsUnavailable()
        } catch (_: JacksonException) {
            throw SkribentenStatisticsUnavailable()
        }
    }

    private suspend fun <T> externalCall(call: suspend () -> T): T =
        try {
            call()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            throw SkribentenStatisticsUnavailable()
        } catch (_: HttpRequestTimeoutException) {
            throw SkribentenStatisticsUnavailable()
        } catch (_: ConnectTimeoutException) {
            throw SkribentenStatisticsUnavailable()
        } catch (_: SocketTimeoutException) {
            throw SkribentenStatisticsUnavailable()
        } catch (_: UnresolvedAddressException) {
            throw SkribentenStatisticsUnavailable()
        }

    private fun validateBrevkode(brevkode: String) {
        if (brevkode.isBlank() || brevkode.length > MAX_BREVKODE_LENGTH ||
            brevkode == "." || brevkode == ".." ||
            brevkode.any { it.isISOControl() || it == '/' || it == '\\' }
        ) {
            throw ApiFailure(HttpStatusCode.BadRequest, "INVALID_BREVKODE", "Ugyldig brevmal.")
        }
    }

    private fun isAccessDenied(error: JsonNode): Boolean =
        error.path("error").asText() == "invalid_grant" ||
            error.path("error_codes").takeIf(JsonNode::isArray)?.any { it.asInt(-1) == AZURE_USER_NOT_ASSIGNED } == true

    private fun accessDenied() =
        ApiFailure(HttpStatusCode.Forbidden, "STATISTICS_FORBIDDEN", "Du har ikke tilgang til statistikken for malen.")

    override fun close() = client.close()

    private companion object {
        const val MAX_BREVKODE_LENGTH = 50
        const val MAX_RESPONSE_LENGTH = 8 * 1024
        const val MAX_TOKEN_LENGTH = 16 * 1024
        const val AZURE_USER_NOT_ASSIGNED = 50105
    }
}
