package no.nav.pensjon.brev.routing

import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.server.request.contentType
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

data class SkjemaProxyRequest(
    val method: HttpMethod,
    val path: String,
    val query: Parameters,
    val contentType: ContentType?,
    val body: ByteArray?,
)

class SkjemaProxyResponse(
    val status: HttpStatusCode,
    val contentType: ContentType?,
    val body: ByteArray,
    val contentSecurityPolicy: String? = null,
)

const val CONTENT_SECURITY_POLICY = "Content-Security-Policy"

fun interface SkjemaProxy {
    suspend fun forward(request: SkjemaProxyRequest): SkjemaProxyResponse
}

private val skjemaOperasjoner = setOf("validate", "html", "pdf")
private val gyldigSkjemaId = Regex("[A-Z0-9_]{1,64}")

fun Route.skjemaProxyRoutes(proxy: SkjemaProxy) {
    route("/skjema") {
        get {
            call.forward(proxy, "/skjema", body = null)
        }
        post("/{skjemaId}/{operasjon}") {
            val skjemaId = call.parameters["skjemaId"]!!
            val operasjon = call.parameters["operasjon"]!!
            if (operasjon !in skjemaOperasjoner || !gyldigSkjemaId.matches(skjemaId)) {
                return@post call.respondBytes(ByteArray(0), status = HttpStatusCode.NotFound)
            }
            call.forward(proxy, "/skjema/$skjemaId/$operasjon", body = call.receive<ByteArray>())
        }
    }
}

private suspend fun RoutingCall.forward(proxy: SkjemaProxy, path: String, body: ByteArray?) {
    val response = proxy.forward(
        SkjemaProxyRequest(
            method = request.local.method,
            path = path,
            query = request.queryParameters,
            contentType = body?.let { request.contentType() },
            body = body,
        )
    )
    response.contentSecurityPolicy?.let { this.response.header(CONTENT_SECURITY_POLICY, it) }
    respondBytes(response.body, response.contentType, response.status)
}
