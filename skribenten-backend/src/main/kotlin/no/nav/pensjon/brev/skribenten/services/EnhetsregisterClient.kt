package no.nav.pensjon.brev.skribenten.services

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES
import io.ktor.client.call.*
import io.ktor.client.engine.HttpClientEngine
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
import no.nav.pensjon.brev.skribenten.services.HttpClientFactory.lagHttpClient
import org.slf4j.LoggerFactory
import java.nio.channels.UnresolvedAddressException

interface EnhetsregisterClient {
    suspend fun soek(navn: String): EnhetssoekResultat
    suspend fun hent(orgnr: OrgNr): Registerenhet?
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

class EnhetsregisterClientHttp(
    config: EnhetsregisterSettings,
    private val cache: Cache,
    engine: HttpClientEngine,
) : EnhetsregisterClient, Closeable {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val baseUrl = config.enhetsregister.url
    private val client = lagHttpClient(engine) {
        followRedirects = false
        installRetry(logger, maxRetries = 1) { _, _, cause ->
            val feil = cause?.unwrapCancellationException()
            feil != null && feil !is IOException && feil !is UnresolvedAddressException
        }
        install(ContentNegotiation) {
            jackson {
                disable(FAIL_ON_UNKNOWN_PROPERTIES)
            }
        }
    }

    override suspend fun soek(navn: String): EnhetssoekResultat =
        cache.cached(Cacheomraade.ENHETSREGISTER_SOEK, navn) {
            coroutineScope {
                val hovedenheter = async { soek("enheter", navn) }
                val underenheter = async { soek("underenheter", navn) }
                val hoved = hovedenheter.await()
                val under = underenheter.await()
                EnhetssoekResultat(
                    enheter = flett(hoved.embedded?.enheter.orEmpty(), under.embedded?.underenheter.orEmpty()).take(MAX_TREFF),
                    totaltAntall = hoved.page.totalElements + under.page.totalElements,
                )
            }
        }

    override suspend fun hent(orgnr: OrgNr): Registerenhet? =
        cache.cached(Cacheomraade.ENHETSREGISTER, orgnr.value) {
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
            }
        })

    // Brreg returnerer treff sortert etter relevans; flett listene for å beholde de beste treffene fra begge.
    private fun flett(a: List<Registerenhet>, b: List<Registerenhet>): List<Registerenhet> =
        (0 until maxOf(a.size, b.size)).flatMap { listOfNotNull(a.getOrNull(it), b.getOrNull(it)) }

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
    }
}
