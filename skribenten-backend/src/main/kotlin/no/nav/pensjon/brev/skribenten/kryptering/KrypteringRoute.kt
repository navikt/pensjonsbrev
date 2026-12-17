package no.nav.pensjon.brev.skribenten.kryptering

import com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.accept
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.serialization.jackson.jackson
import io.ktor.server.application.Application
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.core.Closeable
import no.nav.pensjon.brev.skribenten.OboClientConfig
import no.nav.pensjon.brev.skribenten.auth.AuthService
import no.nav.pensjon.brev.skribenten.services.HttpClientFactory.lagHttpClient
import no.nav.pensjon.brev.skribenten.services.ServiceException
import no.nav.pensjon.brev.skribenten.services.metricsRoute
import no.nav.pensjon.brev.skribenten.services.onBehalfOfClient
import no.nav.pensjon.brevbaker.api.model.BrevbakerType
import org.slf4j.LoggerFactory

context(app: Application)
fun Route.krypteringRoute() {
    val klient: EncryptionClient by app.dependencies

    route("/kryptering") {
        post {
            val dekryptertPid = call.receive<BrevbakerType.Pid>()
            val kryptert = klient.krypter(dekryptertPid)
            call.respond(kryptert)
        }
    }
}

interface PidEncryptionSettings {
    val pidEncryption: OboClientConfig
}

interface EncryptionClient {
    suspend fun krypter(pid: BrevbakerType.Pid): KryptertPid
}

class PidEncryptionClient(config: PidEncryptionSettings, authService: AuthService, engine: HttpClientEngine) : EncryptionClient, Closeable {
    private val pidEncryptionUrl = config.pidEncryption.url
    private val pidEncryptionScope = config.pidEncryption.scope
    private val logger = LoggerFactory.getLogger(javaClass)

    private val httpClient = lagHttpClient(engine) {
        defaultRequest {
            url(pidEncryptionUrl)
        }
        install(ContentNegotiation) {
            jackson {
                disable(FAIL_ON_UNKNOWN_PROPERTIES)
            }
        }
        onBehalfOfClient(pidEncryptionScope, authService)
    }

    override suspend fun krypter(pid: BrevbakerType.Pid): KryptertPid {
        val response = httpClient.post("/api/decrypt") {
            metricsRoute("api/decrypt")
            contentType(ContentType.Text.Plain)
            accept(ContentType.Text.Plain)
            setBody(pid.value)
        }

        return if (response.status.isSuccess()) {
            KryptertPid(response.bodyAsText())
        } else {
            logger.error("Feil ved dekryptering. Status: ${response.status}. Melding: ${response.bodyAsText()}")
            throw DekrypteringException("Klarte ikke dekryptere pid: statuskode ${response.status}")
        }

    }

    override fun close() {
        httpClient.close()
    }

}

@JvmInline
value class KryptertPid(val value: String)

class DekrypteringException(message: String) : ServiceException(message)