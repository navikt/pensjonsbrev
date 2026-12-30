package no.nav.pensjon.brev.skribenten.services

import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import io.ktor.client.call.body
import io.ktor.client.engine.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.isSuccess
import io.ktor.serialization.jackson.*
import io.ktor.utils.io.core.*
import no.nav.pensjon.brev.skribenten.OboClientConfig
import no.nav.pensjon.brev.skribenten.auth.AuthService
import no.nav.pensjon.brev.skribenten.common.Cache
import no.nav.pensjon.brev.skribenten.common.Cacheomraade
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.cached
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.services.HttpClientFactory.lagHttpClient
import org.slf4j.LoggerFactory

interface EregServicesSettings {
    val ereg: OboClientConfig
}

class EregServicesClient(config: EregServicesSettings, private val cache: Cache, authService: AuthService, engine: HttpClientEngine) : ServiceStatus, Closeable {
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val client = lagHttpClient(engine) {
        defaultRequest {
            url(config.ereg.url)
        }
        install(ContentNegotiation) {
            jackson {
                registerModule(JavaTimeModule())
            }
        }
        installRetry(logger)
        onBehalfOfClient(config.ereg.scope, authService)
    }



    override fun close() {
        client.close()
    }

    override suspend fun ping(): ServiceStatus.PingResult = ping("Ereg") { client.get("/internal/isReady") { metricsRoute("/internal/isReady") } }

    suspend fun soek(navn: String): Outcome<OrganisasjonSammendragResultat, EregException> =
        cache.cached(Cacheomraade.ENHETSREGISTER_SOEK, navn) {
            val response = client.get("/v2/organisasjon/finn") {
                url {
                    metricsRoute("/v2/organisasjon/finn")
                    parameters.append("organisasjonsnavn", navn)
                }
            }
            if (response.status.isSuccess()) {
                Outcome.Success(response.body())
            } else {
                logger.warn("Uventet status fra Ereg-service: {}", response.status.value)
                Outcome.Failure(EregException("Uventet status fra Ereg-service: ${response.status.value}", null))
            }
        }

    suspend fun hent(orgnr: OrgNr): Outcome<Registerenhet?, EregException> =
        cache.cached(Cacheomraade.ENHETSREGISTER, orgnr) {
            val response = client.get("/v2/organisasjon/$orgnr") {
                metricsRoute("/v2/organisasjon/GET")
            }
            if (response.status.isSuccess()) {
                Outcome.Success(response.body())
            } else {
                Outcome.Failure(EregException("Feil mot Ereg-service", null))
            }
        }

    data class OrganisasjonSammendragResultat(
        val organisasjonSammendrag: List<OrganisasjonSammendrag>,
        val totalAntallTreff: Long
    )

    data class OrganisasjonSammendrag(
        val organisasjonsnummer: String,
        val sammensattnavn: String?,
        val navnelinj1: String,
        val enhetstype: String,
        val adresselinje1: String?,
        val adresselinje2: String?,
        val adresselinje3: String?,
        val postnummer: String?,
        val poststed: String?,
        val landkode: String?,
    )

    data class EregException(override val message: String, override val cause: Throwable?) : ServiceException(message, cause)

}
