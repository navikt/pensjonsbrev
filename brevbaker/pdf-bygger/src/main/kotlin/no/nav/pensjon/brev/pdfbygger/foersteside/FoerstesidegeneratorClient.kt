package no.nav.pensjon.brev.pdfbygger.foersteside

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.accept
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.jackson.JacksonConverter
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import java.io.Closeable

class FoerstesidegeneratorClient(
    url: String,
    private val token: suspend () -> String,
    engine: HttpClientEngine = CIO.create(),
) : FoerstesideSource, Closeable {
    private val client = HttpClient(engine) {
        defaultRequest { url(url) }
        install(ContentNegotiation) {
            register(ContentType.Application.Json, JacksonConverter(internalObjectMapper()))
        }
        install(HttpRequestRetry) {
            retryOnServerErrors(maxRetries = 2)
            exponentialDelay()
        }
    }

    override suspend fun createFoersteside(request: GenererFoerstesideRequest): ByteArray {
        val response = client.post("/api/foerstesidegenerator/v1/foersteside") {
            bearerAuth(token())
            contentType(ContentType.Application.Json)
            accept(ContentType.Application.Json)
            header("Nav-Consumer-Id", "pensjon-pdf-bygger")
            setBody(request)
        }
        if (!response.status.isSuccess()) {
            throw FoerstesideException("Klarte ikke lage førsteside for sak ${request.arkivsak.arkivsaksnummer}: ${response.status}")
        }
        return response.body<GenererFoerstesideResponse>().foersteside
    }

    override fun close() = client.close()
}

class FoerstesideException(message: String) : RuntimeException(message)
