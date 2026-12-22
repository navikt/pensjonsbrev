package no.nav.pensjon.brev.skribenten.services

import io.ktor.client.*
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.utils.unwrapCancellationException
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.isSuccess
import kotlinx.io.IOException
import no.nav.pensjon.brev.skribenten.auth.AppTokenService
import no.nav.pensjon.brev.skribenten.auth.AuthService
import no.nav.pensjon.brev.skribenten.auth.AzureAdClientCredentials
import no.nav.pensjon.brev.skribenten.auth.AzureAdOnBehalfOf
import org.slf4j.Logger
import java.nio.channels.UnresolvedAddressException
import kotlin.math.pow
import kotlin.random.Random

fun HttpClientConfig<*>.onBehalfOfClient(scope: String, authService: AuthService) {
    install(AzureAdOnBehalfOf) {
        this.scope = scope
        this.authService = authService
    }
}

fun HttpClientConfig<*>.clientCredentialsClient(scope: String, appTokenService: AppTokenService) {
    install(AzureAdClientCredentials) {
        this.scope = scope
        this.appTokenService = appTokenService
    }
}

fun HttpClientConfig<*>.installRetry(logger: Logger, maxRetries: Int = 3, shouldNotRetry: ((method: HttpMethod, url: Url, cause: Throwable?) -> Boolean) = { _, _, _ -> false}) {
    install(HttpRequestRetry) {
        delayMillis {
            minOf(2.0.pow(it).toLong(), 1000L) + Random.nextLong(100)
        }
        retryIf(maxRetries) { req, res ->
            when {
                res.status.isSuccess() -> false
                shouldNotRetry(req.method, req.url, null) -> false
                res.status in setOf(HttpStatusCode.GatewayTimeout, HttpStatusCode.RequestTimeout, HttpStatusCode.BadGateway) -> true
                else -> false
            }
        }
        retryOnExceptionIf { req, cause ->
            if (shouldNotRetry(req.method, req.url.build(), cause)) {
                return@retryOnExceptionIf false
            }
            val actualCause = cause.unwrapCancellationException()
            val doRetry = actualCause is HttpRequestTimeoutException
                    || actualCause is ConnectTimeoutException
                    || actualCause is IOException
                    || actualCause is UnresolvedAddressException
            if (!doRetry) {
                logger.error("Won't retry for exception for ${req.method} for ${req.url}: ${actualCause.message}", actualCause)
            }
            doRetry
        }
    }
}