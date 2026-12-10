package no.nav.pensjon.brev.pdfbygger.foersteside

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.Base64

class FoerstesidegeneratorClientTest {
    private val mapper = internalObjectMapper()
    private val foerstesideRequest = GenererFoerstesideRequest(
        spraakkode = GenererFoerstesideRequest.Spraakkode.NB,
        netsPostboks = "1400",
        bruker = GenererFoerstesideRequest.Bruker("00000000000"),
        tema = "PEN",
        arkivtittel = "Leveattest",
        vedleggsliste = emptyList(),
        navSkjemaId = "NAV 21-03.05",
        overskriftstittel = "Leveattest",
        dokumentlisteFoersteside = listOf("Leveattest"),
        foerstesidetype = GenererFoerstesideRequest.Foerstesidetype.SKJEMA,
        enhetsnummer = "0000",
        arkivsak = GenererFoerstesideRequest.Arkivsak("123"),
    )

    @Test
    fun `sender token og forespoersel og returnerer forsiden`() = runBlocking {
        val foersteside = byteArrayOf(1, 2, 3)
        val engine = MockEngine { request ->
            assertEquals("/api/foerstesidegenerator/v1/foersteside", request.url.encodedPath)
            assertEquals("Bearer hemmelig", request.headers[HttpHeaders.Authorization])
            val body = mapper.readTree(request.body.toByteArray())
            assertEquals("NAV 21-03.05", body["navSkjemaId"].asText())
            assertEquals("PSAK", body["arkivsak"]["arkivsaksystem"].asText())
            assertEquals("PERSON", body["bruker"]["brukerType"].asText())
            respond(
                """{"foersteside":"${Base64.getEncoder().encodeToString(foersteside)}","loepenummer":"1"}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = FoerstesidegeneratorClient("http://foersteside", { "hemmelig" }, engine)
        assertArrayEquals(foersteside, client.createFoersteside(foerstesideRequest))
    }

    @Test
    fun `feilstatus gir ForsideException`() {
        val client = FoerstesidegeneratorClient("http://foersteside", { "t" }, MockEngine { respond("nei", HttpStatusCode.BadRequest) })
        assertThrows<FoerstesideException> { runBlocking { client.createFoersteside(foerstesideRequest) } }
    }
}
