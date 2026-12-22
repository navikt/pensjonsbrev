package no.nav.pensjon.brev.skribenten.services

import com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES
import io.ktor.client.call.*
import io.ktor.client.engine.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.http.ContentType.Application.Json
import io.ktor.serialization.jackson.*
import io.ktor.utils.io.core.*
import no.nav.pensjon.brev.skribenten.OboClientConfig
import no.nav.pensjon.brev.skribenten.auth.AuthService
import no.nav.pensjon.brev.skribenten.brevredigering.domain.TssId
import no.nav.pensjon.brev.skribenten.common.Cache
import no.nav.pensjon.brev.skribenten.common.Cacheomraade
import no.nav.pensjon.brev.skribenten.common.cached
import no.nav.pensjon.brev.skribenten.common.defaultTtl
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.routes.samhandler.dto.FinnSamhandlerRequestDto
import no.nav.pensjon.brev.skribenten.routes.samhandler.dto.FinnSamhandlerResponseDto
import no.nav.pensjon.brev.skribenten.routes.samhandler.dto.HentSamhandlerAdresseResponseDto
import no.nav.pensjon.brev.skribenten.routes.samhandler.dto.HentSamhandlerAdresseResponseDto.FailureType.GENERISK
import no.nav.pensjon.brev.skribenten.routes.samhandler.dto.HentSamhandlerResponseDto
import no.nav.pensjon.brev.skribenten.services.HttpClientFactory.lagHttpClient
import org.slf4j.LoggerFactory
import kotlin.time.Duration

interface SamhandlerService {
    suspend fun finnSamhandler(requestDto: FinnSamhandlerRequestDto): FinnSamhandlerResponseDto
    suspend fun hentSamhandler(idTSSEkstern: TssId): HentSamhandlerResponseDto
    suspend fun hentSamhandlerNavn(idTSSEkstern: TssId): String?
    suspend fun hentSamhandlerType(idTSSEkstern: TssId): String?
    suspend fun hentSamhandlerAdresse(idTSSEkstern: TssId): HentSamhandlerAdresseResponseDto
}

interface SamhandlerSettings {
    val samhandlerProxy: OboClientConfig
}

class SamhandlerServiceHttp(
    config: SamhandlerSettings,
    authService: AuthService,
    private val cache: Cache,
    engine: HttpClientEngine,
) : SamhandlerService, ServiceStatus, Closeable {

    private val samhandlerProxyUrl = config.samhandlerProxy.url
    private val samhandlerProxyScope = config.samhandlerProxy.scope

    private val samhandlerProxyClient = lagHttpClient(engine) {
        defaultRequest {
            url(samhandlerProxyUrl)
        }
        install(ContentNegotiation) {
            jackson {
                disable(FAIL_ON_UNKNOWN_PROPERTIES)
            }
        }
        onBehalfOfClient(samhandlerProxyScope, authService)
    }

    private val logger = LoggerFactory.getLogger(SamhandlerServiceHttp::class.java)

    override suspend fun finnSamhandler(requestDto: FinnSamhandlerRequestDto): FinnSamhandlerResponseDto {
        val response = samhandlerProxyClient.post("/api/samhandler/finnSamhandler") {
            metricsRoute("api/samhandler/finnSamhandler")
            contentType(Json)
            accept(Json)
            setBody(lagRequest(requestDto))
        }

        return if (response.status.isSuccess()) {
            response.body<FinnSamhandlerResponse>().toFinnSamhandlerResponseDto(requestDto)
        } else {
            logger.error("Feil ved samhandler søk. Status: ${response.status}. Melding: ${response.bodyAsText()}")
            FinnSamhandlerResponseDto("Feil ved henting av samhandler")
        }
    }

    override suspend fun hentSamhandler(idTSSEkstern: TssId): HentSamhandlerResponseDto =
        cache.cached(
            omraade = Cacheomraade.SAMHANDLER,
            key = idTSSEkstern,
            ttl = { if (it.success != null) defaultTtl else Duration.ZERO },
        ) {
            val response = samhandlerProxyClient.get("/api/samhandler/hentSamhandlerEnkel/") {
                metricsRoute("api/samhandler/hentSamhandlerEnkel/{idTSSEkstern}")
                url {
                    appendPathSegments(idTSSEkstern.value)
                }
                contentType(Json)
                accept(Json)
            }

            return@cached if (response.status.isSuccess()) {
                response.body<SamhandlerEnkel>().toHentSamhandlerResponseDto()
            } else {
                logger.error("Feil ved henting av samhandler. Status: ${response.status}. Melding: ${response.bodyAsText()}")
                HentSamhandlerResponseDto(null, HentSamhandlerResponseDto.FailureType.GENERISK)
            }
        }

    override suspend fun hentSamhandlerNavn(idTSSEkstern: TssId): String? = hentSamhandler(idTSSEkstern).success?.navn

    override suspend fun hentSamhandlerType(idTSSEkstern: TssId): String? =
        hentSamhandler(idTSSEkstern).success?.samhandlerType

    override suspend fun hentSamhandlerAdresse(idTSSEkstern: TssId) =
        cache.cached(Cacheomraade.SAMHANDLER_ADRESSE, idTSSEkstern) {
        samhandlerProxyClient.get("/api/samhandler/hentSamhandlerPostadresse/") {
            metricsRoute("api/samhandler/hentSamhandlerPostadresse/{idTSSEkstern}")
            url {
                appendPathSegments(idTSSEkstern.value)
            }
            contentType(Json)
            accept(Json)
        }.let { response ->
            response
                .takeIf { it.status.isSuccess() }
                ?.body<HentSamhandlerAdresseResponseDto>()
                ?: HentSamhandlerAdresseResponseDto(null, GENERISK).also {
                    logger.error("Feil ved henting av samhandler adresse fra tjenestebuss-integrasjon. Status: ${response.status}, melding: ${response.bodyAsText()}")
                }
        }
    }

    override suspend fun ping() =
        ping("SamhandlerService") { samhandlerProxyClient.get("/api/samhandler/ping") { metricsRoute("api/samhandler/ping") } }

    private fun lagRequest(requestDto: FinnSamhandlerRequestDto) =
        when (requestDto) {
            is FinnSamhandlerRequestDto.DirekteOppslag -> {
                Soek(
                    navn = null,
                    idType = requestDto.identtype,
                    offentligId = requestDto.id,
                    samhandlerType = requestDto.samhandlerType.name,
                )
            }

            is FinnSamhandlerRequestDto.Organisasjonsnavn -> {
                Soek(
                    navn = requestDto.navn,
                    idType = null,
                    offentligId = null,
                    samhandlerType = requestDto.samhandlerType.name,
                )
            }

            is FinnSamhandlerRequestDto.Personnavn -> {
                Soek(
                    "${requestDto.etternavn} ${requestDto.fornavn}",
                    null,
                    null,
                    requestDto.samhandlerType.name,
                )
            }
        }

    data class Soek(
        val navn: String?,
        val idType: String?,
        val offentligId: String?,
        val samhandlerType: String?,
    )

    data class FinnSamhandlerResponse(
        val samhandlerList: List<Samhandler>,
    )

    private fun FinnSamhandlerResponse.toFinnSamhandlerResponseDto(
        requestDto: FinnSamhandlerRequestDto,
    ): FinnSamhandlerResponseDto {
        val samhandlere = samhandlerList.flatMap { samhandler ->
            samhandler.avdelinger.map { avdeling ->
                FinnSamhandlerResponseDto.Samhandler(
                    navn = avdeling.avdelingNavn.takeIf { !it.isNullOrBlank() } ?: samhandler.navn,
                    samhandlerType = samhandler.samhandlerType,
                    offentligId = samhandler.offentligId,
                    idType = samhandler.idType,
                    idTSSEkstern = avdeling.idTSSEkstern,
                )
            }
        }

        return FinnSamhandlerResponseDto(
            samhandlere = if (requestDto.erOrgnrOppslag()) {
                samhandlere.dedupliserPaaOrgnrOgNavn()
            } else {
                samhandlere
            },
        )
    }

    private fun FinnSamhandlerRequestDto.erOrgnrOppslag(): Boolean =
        this is FinnSamhandlerRequestDto.DirekteOppslag && identtype == "ORG"

    private fun List<FinnSamhandlerResponseDto.Samhandler>.dedupliserPaaOrgnrOgNavn(): List<FinnSamhandlerResponseDto.Samhandler> {
        val sette = mutableSetOf<Pair<OrgNr, String>>()
        return filter { samhandler ->
            val orgNr = samhandler.offentligId.takeIf { samhandler.idType == "ORG" }?.let(OrgNr::normaliser)
                ?: return@filter true
            sette.add(orgNr to samhandler.navn.trim().lowercase())
        }
    }

    data class SamhandlerEnkel(
        val navn: String,
        val samhandlerType: String,
        val offentligId: String,
        val idType: String,
    )

    data class Samhandler(
        val navn: String,
        val samhandlerType: String,
        val offentligId: String,
        val idType: String,
        val avdelinger: List<Avdeling>,
    )

    data class Avdeling(
        val idTSSEkstern: String,
        val avdelingNavn: String?,
        val avdelingType: String?,
        val avdelingsnr: String?,
    )

    private fun SamhandlerEnkel.toHentSamhandlerResponseDto() =
        HentSamhandlerResponseDto(
            success = HentSamhandlerResponseDto.Success(
                navn = navn,
                samhandlerType = samhandlerType,
                offentligId = offentligId,
                idType = idType,
            ),
            failure = null
        )

    override fun close() { samhandlerProxyClient.close() }
}