package no.nav.pensjon.brev

import com.fasterxml.jackson.databind.SerializationFeature
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.network.sockets.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.callid.CallId
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.utils.*
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.server.config.ApplicationConfig
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import no.nav.brev.brevbaker.PDFByggerService
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.brevbaker.PDFRequest
import no.nav.brev.brevbaker.PDFTimeoutException
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.pensjon.brev.routing.CONTENT_SECURITY_POLICY
import no.nav.pensjon.brev.routing.SkjemaProxy
import no.nav.pensjon.brev.routing.SkjemaProxyRequest
import no.nav.pensjon.brev.routing.SkjemaProxyResponse
import io.ktor.client.statement.bodyAsBytes
import org.slf4j.LoggerFactory
import java.io.Closeable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val MAX_RETRIES = 5
private val RETRY_BASE_DELAY = 200.milliseconds
private val RETRY_MAX_DELAY = 2.seconds

class PensjonPdfByggerService(
    private val pdfByggerUrl: String,
    pdfByggerScope: String,
    private val timeout: Duration = 300.seconds,
    azureADConfig: ApplicationConfig? = null,
) : PDFByggerService, SkjemaProxy, Closeable {
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val objectmapper = internalObjectMapper()
    private val httpClient = HttpClient(CIO) {
        install(ContentNegotiation) {
            jackson {
                disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            }
        }
        install(CallId)
        HttpResponseValidator {
            validateResponse { validateResponse(it.status.value, { msg -> logger.warn(msg) }) { it.body<String>() } }
        }

        engine {
            requestTimeout = 0
            endpoint {
                // La alltid kubernetes load balancer bestemme pdf-bygger instans
                keepAliveTime = 0
            }
        }

        install(HttpRequestRetry) {
            maxRetries = MAX_RETRIES

            exponentialDelay(
                base = 2.0,
                baseDelayMs = RETRY_BASE_DELAY.inWholeMilliseconds,
                maxDelayMs = RETRY_MAX_DELAY.inWholeMilliseconds,
                randomizationMs = RETRY_BASE_DELAY.inWholeMilliseconds,
            )
            retryOnExceptionIf { _, cause ->
                val actualCause = cause.unwrapCancellationException()
                val doRetry = actualCause is HttpRequestTimeoutException
                        || actualCause is ConnectTimeoutException
                        || actualCause is ServerResponseException
                        || actualCause is IOException
                if (!doRetry) {
                    logger.error("Won't retry for exception: ${actualCause.message}", actualCause)
                }
                doRetry
            }
        }
        install(HttpSend) {
            // It is important that maxSendCount exceeds maxRetries.
            // If not, the client will fail with SendCountExceeded-exception instead of the server response.
            maxSendCount = MAX_RETRIES + 20
        }
    }

    override suspend fun producePDF(pdfRequest: PDFRequest): PDFCompilationOutput =
        withTimeoutOrNull(timeout) {
            httpClient.post("$pdfByggerUrl/produserBrev") {
                // Bakoverkompatibilitet: pdf-bygger <= main ruter til LaTeX uten dette flagget.
                // Ny pdf-bygger ignorerer parameteret og bruker alltid typst.
                // Fjern dette etter at ny pdf-bygger er rullet ut til alle miljø.
                url { parameters.append("typst", "true") }
                contentType(ContentType.Application.Json)
                accept(ContentType.Application.Json)
                bearerAuthHeader()
                //TODO unresolved bug. There is a bug where simultanious requests will lock up the requests for this http client
                // If the body is set using an object, it will use the content-negotiation strategy which also uses a jackson object-mapper
                // for some unknown reason, this results in all requests being halted for around 5 minutes.
                // To test if the bug is present, run 10 simultanious requests to brevbaker and see if it starts producing letters.
                // The solution is to seemingly do the same, but with creating a objectmapper outside of content-negotiation instead of simply using the following line:
                // setBody(pdfRequest)
                // this needs further investigation
                setBody(objectmapper.writeValueAsBytes(pdfRequest))
            }.body()
        } ?: throw PDFTimeoutException("Spent more than $timeout trying to compile pdf")

    override suspend fun producePDFV2(pdfRequest: LetterPDFRequest): PDFCompilationOutput =
        withTimeoutOrNull(timeout) {
            httpClient.post("$pdfByggerUrl/v2/produserBrev") {
                contentType(ContentType.Application.Json)
                accept(ContentType.Application.Json)
                bearerAuthHeader()
                setBody(objectmapper.writeValueAsBytes(pdfRequest))
            }.body()
        } ?: throw PDFTimeoutException("Spent more than $timeout trying to compile pdf")

    private val skjemaHttpClient = HttpClient(CIO) {
        install(CallId)
        expectSuccess = false
        engine {
            requestTimeout = timeout.inWholeMilliseconds
            endpoint {
                keepAliveTime = 0
            }
        }
    }

    override suspend fun forward(request: SkjemaProxyRequest): SkjemaProxyResponse {
        val response = skjemaHttpClient.request("$pdfByggerUrl${request.path}") {
            method = request.method
            url { parameters.appendAll(request.query) }
            bearerAuthHeader()
            request.body?.let { body ->
                request.contentType?.let { contentType(it) }
                setBody(body)
            }
        }
        return SkjemaProxyResponse(
            status = response.status,
            contentType = response.contentType(),
            body = response.bodyAsBytes(),
            contentSecurityPolicy = response.headers[CONTENT_SECURITY_POLICY],
        )
    }

    suspend fun ping(): Boolean = httpClient.get("$pdfByggerUrl/isAlive").status.isSuccess()

    private suspend fun HttpRequestBuilder.bearerAuthHeader() {
        azureAdTokenClient?.let { header(HttpHeaders.Authorization, "Bearer ${it.getToken()}") }
    }

    private val azureAdTokenClient = azureADConfig?.let {
        AzureAdM2mTokenClient(
            tokenEndpoint = it.property("tokenEndpoint").getString(),
            clientId = it.property("clientId").getString(),
            clientSecret = it.property("clientSecret").getString(),
            scope = pdfByggerScope,
        )
    }

    override fun close() {
        azureAdTokenClient?.close()
        httpClient.close()
        skjemaHttpClient.close()
    }
}
