package no.nav.pensjon.brev.brevoppskrift.integrasjoner

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.isSuccess
import io.micrometer.core.instrument.MeterRegistry
import no.nav.pensjon.brev.brevoppskrift.AzureConfig
import no.nav.pensjon.brev.brevoppskrift.SkribentenStatisticsConfig
import no.nav.pensjon.brev.brevoppskrift.api.ApiFailure
import no.nav.pensjon.brev.brevoppskrift.auth.UserAccessToken
import no.nav.pensjon.brev.brevoppskrift.services.ClientOperation
import no.nav.pensjon.brev.brevoppskrift.services.ExternalService
import no.nav.pensjon.brev.brevoppskrift.services.HttpClientFactory
import no.nav.pensjon.brev.brevoppskrift.services.metricsOperation
import java.io.Closeable

data class SkribentenStatisticsResponse(val antallRegistreringer: Int)

class SkribentenStatisticsUnavailable : RuntimeException("SKRIBENTEN_STATISTICS_UNAVAILABLE")

class SkribentenStatistics(
    engine: HttpClientEngine,
    metrics: MeterRegistry,
    azure: AzureConfig,
    private val config: SkribentenStatisticsConfig,
) : Closeable {
    private val client: HttpClient = HttpClientFactory.lagHttpClient(engine, metrics, ExternalService.SKRIBENTEN)
    private val onBehalfOf = OnBehalfOfTokens(client, azure)

    suspend fun getStatistics(assertion: UserAccessToken, brevkode: String): SkribentenStatisticsResponse {
        validateBrevkode(brevkode)
        val accessToken = try {
            onBehalfOf.tokenFor(assertion, config.scope)
        } catch (_: OnBehalfOfDenied) {
            throw accessDenied()
        } catch (_: OnBehalfOfUnavailable) {
            throw SkribentenStatisticsUnavailable()
        }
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

        val json = response.boundedJson(MAX_RESPONSE_LENGTH, ::SkribentenStatisticsUnavailable)
        val count = json.path("antallKladder")
        val responseBrevkode = json.path("brevkode")
        if (!json.isObject || !responseBrevkode.isTextual || responseBrevkode.textValue() != brevkode ||
            !count.isIntegralNumber || !count.canConvertToInt() || count.intValue() < 0
        ) {
            throw SkribentenStatisticsUnavailable()
        }
        return SkribentenStatisticsResponse(count.intValue())
    }

    private suspend fun <T> externalCall(call: suspend () -> T): T = ioCall(::SkribentenStatisticsUnavailable, call)

    private fun validateBrevkode(brevkode: String) {
        if (brevkode.isBlank() || brevkode.length > MAX_BREVKODE_LENGTH ||
            brevkode == "." || brevkode == ".." ||
            brevkode.any { it.isISOControl() || it == '/' || it == '\\' }
        ) {
            throw ApiFailure(HttpStatusCode.BadRequest, "INVALID_BREVKODE", "Ugyldig brevmal.")
        }
    }

    private fun accessDenied() =
        ApiFailure(HttpStatusCode.Forbidden, "STATISTICS_FORBIDDEN", "Du har ikke tilgang til statistikken for malen.")

    override fun close() = client.close()

    private companion object {
        const val MAX_BREVKODE_LENGTH = 50
        const val MAX_RESPONSE_LENGTH = 8 * 1024
    }
}
