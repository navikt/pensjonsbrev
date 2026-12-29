package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.contentType
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.pensjon.brev.pdfbygger.PDFByggerTestContainer

class SkjemaTestClient(private val baseUrl: String = PDFByggerTestContainer.mappedUrl()) {
    class Response(val status: Int, val body: ByteArray) {
        val text: String get() = body.toString(Charsets.UTF_8)
    }

    private val mapper = internalObjectMapper()
    private val client = HttpClient(CIO) {
        expectSuccess = false
        engine { requestTimeout = 120_000 }
    }

    suspend fun pdf(id: String, spraak: SkjemaSpraak, model: JsonNode): Response =
        client.post("$baseUrl/skjema/pdf") {
            contentType(ContentType.Application.Json)
            setBody(mapper.writeValueAsString(SkjemaRequest(id, spraak, model)))
        }.toResponse()

    fun pdfBytes(response: Response): ByteArray = readJson(response, SkjemaPdfResponse::class.java).pdf

    suspend fun weasyprint(html: String): Response =
        client.post("$baseUrl/utvikling/weasyprint") {
            contentType(ContentType.Text.Html)
            setBody(html)
        }.toResponse()

    fun <T> readJson(response: Response, type: Class<T>): T = mapper.readValue(response.body, type)

    private suspend fun HttpResponse.toResponse() = Response(status.value, bodyAsBytes())
}
