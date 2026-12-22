package no.nav.pensjon.brev.skribenten.services

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES
import io.ktor.client.HttpClient
import io.ktor.client.call.*
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.client.utils.unwrapCancellationException
import io.ktor.http.*
import io.ktor.serialization.ContentConvertException
import io.ktor.serialization.jackson.jackson
import io.ktor.utils.io.core.Closeable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.io.IOException
import no.nav.pensjon.brev.skribenten.NoAuthClientConfig
import no.nav.pensjon.brev.skribenten.common.Cache
import no.nav.pensjon.brev.skribenten.common.Cacheomraade
import no.nav.pensjon.brev.skribenten.common.cached
import no.nav.pensjon.brev.skribenten.model.OrgNr
import org.slf4j.LoggerFactory
import java.nio.channels.UnresolvedAddressException

interface EnhetsregisterService {
    suspend fun soek(navn: String): EnhetssoekResultat
    suspend fun hent(orgnr: OrgNr, oppdater: Boolean = false): Registerenhet?
}

interface EnhetsregisterSettings {
    val enhetsregister: NoAuthClientConfig
}

data class EnhetssoekResultat(val enheter: List<Registerenhet>, val totaltAntall: Int)

data class Registerenhet(
    val organisasjonsnummer: OrgNr,
    val navn: String,
    val organisasjonsform: Organisasjonsform,
    val overordnetEnhet: OrgNr? = null,
    val postadresse: Adresse? = null,
    val forretningsadresse: Adresse? = null,
    val beliggenhetsadresse: Adresse? = null,
    val konkurs: Boolean = false,
    val underAvvikling: Boolean = false,
) {
    data class Organisasjonsform(val kode: String)
    data class Adresse(val adresse: List<String>, val postnummer: String?, val poststed: String?, val landkode: String?)
}

class EnhetsregisterUtilgjengelig : RuntimeException("Enhetsregisteret er utilgjengelig")

class EnhetsregisterServiceHttp(
    config: EnhetsregisterSettings,
    private val cache: Cache,
    engine: HttpClientEngine,
) : EnhetsregisterService, Closeable {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val baseUrl = config.enhetsregister.url.trimEnd('/')
    private val client = HttpClient(engine) {
        followRedirects = false
        install(HttpClientMetrics)
        install(HttpRequestRetry) {
            retryIf(maxRetries = 1) { _, response ->
                response.status in setOf(HttpStatusCode.BadGateway, HttpStatusCode.GatewayTimeout, HttpStatusCode.RequestTimeout)
            }
            retryOnExceptionIf(maxRetries = 1) { _, cause -> erNettverksfeil(cause.unwrapCancellationException()) }
            delayMillis { 100 }
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 2_000
            connectTimeoutMillis = 1_000
            socketTimeoutMillis = 2_000
        }
        install(ContentNegotiation) {
            jackson {
                disable(FAIL_ON_UNKNOWN_PROPERTIES)
            }
        }
    }

    override suspend fun soek(navn: String): EnhetssoekResultat = coroutineScope {
        val hovedenheter = async { soek("enheter", navn) }
        val underenheter = async { soek("underenheter", navn) }
        val hoved = hovedenheter.await()
        val under = underenheter.await()
        EnhetssoekResultat(
            enheter = (hoved.embedded?.enheter.orEmpty() + under.embedded?.underenheter.orEmpty())
                .sortedBy { it.navn.lowercase() }
                .take(MAX_TREFF),
            totaltAntall = hoved.page.totalElements + under.page.totalElements,
        )
    }

    override suspend fun hent(orgnr: OrgNr, oppdater: Boolean): Registerenhet? =
        cache.cached(Cacheomraade.ENHETSREGISTER, orgnr.value, oppdater = oppdater) {
            val hovedenhet = oppslag("enheter", orgnr)
            val enhet = when (hovedenhet.status) {
                HttpStatusCode.NotFound -> {
                    val underenhet = oppslag("underenheter", orgnr)
                    when (underenhet.status) {
                        HttpStatusCode.NotFound, HttpStatusCode.Gone -> null
                        else -> lesSvar<Registerenhet>(underenhet)
                    }
                }
                HttpStatusCode.Gone -> null
                else -> lesSvar<Registerenhet>(hovedenhet)
            }
            if (enhet != null && enhet.organisasjonsnummer != orgnr) {
                logger.warn("Enhetsregisteret svarte med et annet organisasjonsnummer enn forespurt")
                throw EnhetsregisterUtilgjengelig()
            }
            enhet
        }

    private suspend fun soek(samling: String, navn: String): Soekesvar =
        lesSvar(kall(samling) {
            url {
                parameters.append("navn", navn)
                parameters.append("size", MAX_TREFF.toString())
                parameters.append("sort", "navn,asc")
            }
        })

    private suspend fun oppslag(samling: String, orgnr: OrgNr): HttpResponse =
        kall("$samling/{orgnr}", "$samling/${orgnr.value}")

    private suspend fun kall(
        rute: String,
        sti: String = rute,
        konfigurer: HttpRequestBuilder.() -> Unit = {},
    ): HttpResponse = try {
        client.get("$baseUrl/$sti") {
            metricsRoute("enhetsregisteret/api/$rute")
            accept(ContentType.Application.Json)
            konfigurer()
        }
    } catch (e: IOException) {
        nettverksfeil(e)
    } catch (e: UnresolvedAddressException) {
        nettverksfeil(e)
    }

    private fun nettverksfeil(cause: Throwable): Nothing {
        logger.warn("Nettverksfeil mot Enhetsregisteret ({})", cause.javaClass.simpleName)
        throw EnhetsregisterUtilgjengelig()
    }

    private suspend inline fun <reified T> lesSvar(response: HttpResponse): T {
        if (response.status != HttpStatusCode.OK) {
            logger.warn("Uventet status fra Enhetsregisteret: {}", response.status.value)
            throw EnhetsregisterUtilgjengelig()
        }
        return try {
            response.body<T>()
        } catch (_: ContentConvertException) {
            logger.warn("Ugyldig JSON-svar fra Enhetsregisteret")
            throw EnhetsregisterUtilgjengelig()
        } catch (_: NoTransformationFoundException) {
            logger.warn("Uventet innholdstype fra Enhetsregisteret")
            throw EnhetsregisterUtilgjengelig()
        }
    }

    override fun close() = client.close()

    private data class Soekesvar(@JsonProperty("_embedded") val embedded: Treff?, val page: Side)
    private data class Treff(val enheter: List<Registerenhet>?, val underenheter: List<Registerenhet>?)
    private data class Side(val totalElements: Int)

    private companion object {
        const val MAX_TREFF = 20

        fun erNettverksfeil(cause: Throwable): Boolean =
            cause is IOException || cause is HttpRequestTimeoutException ||
                cause is ConnectTimeoutException || cause is UnresolvedAddressException
    }
}
