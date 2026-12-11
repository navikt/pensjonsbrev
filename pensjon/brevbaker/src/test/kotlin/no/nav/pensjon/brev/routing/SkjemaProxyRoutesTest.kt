package no.nav.pensjon.brev.routing

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SkjemaProxyRoutesTest {
    private val requests = mutableListOf<SkjemaProxyRequest>()
    private val proxy = SkjemaProxy { request ->
        requests.add(request)
        SkjemaProxyResponse(HttpStatusCode.UnprocessableEntity, ContentType.Application.Json, """{"errors":[]}""".toByteArray(), "default-src 'none'")
    }

    private fun proxyTest(block: suspend io.ktor.server.testing.ApplicationTestBuilder.() -> Unit) = testApplication {
        application { routing { skjemaProxyRoutes(proxy) } }
        block()
    }

    @Test
    fun `videresender liste over skjema`() = proxyTest {
        val response = client.get("/skjema")

        assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
        assertEquals("""{"errors":[]}""", response.bodyAsText())
        assertEquals(HttpMethod.Get, requests.single().method)
        assertEquals("/skjema", requests.single().path)
        assertNull(requests.single().body)
    }

    @Test
    fun `videresender body, content type og query uendret`() = proxyTest {
        val response = client.post("/skjema/LEVEATTEST/html?mode=fill") {
            contentType(ContentType.Application.Json)
            setBody("""{"a":1}""")
        }

        assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
        assertEquals(ContentType.Application.Json, response.contentType()?.withoutParameters())
        assertEquals("default-src 'none'", response.headers[CONTENT_SECURITY_POLICY])
        val forwarded = requests.single()
        assertEquals("/skjema/LEVEATTEST/html", forwarded.path)
        assertEquals("fill", forwarded.query["mode"])
        assertEquals(ContentType.Application.Json, forwarded.contentType?.withoutParameters())
        assertEquals("""{"a":1}""", forwarded.body!!.decodeToString())
    }

    @Test
    fun `avviser ukjente operasjoner og ugyldige skjema-id uten aa videresende`() = proxyTest {
        assertEquals(HttpStatusCode.NotFound, client.post("/skjema/LEVEATTEST/slett").status)
        assertEquals(HttpStatusCode.NotFound, client.post("/skjema/..%2Fadmin/pdf").status)
        assertEquals(HttpStatusCode.NotFound, client.post("/skjema/leveattest/pdf").status)
        assertEquals(emptyList<SkjemaProxyRequest>(), requests)
    }
}
