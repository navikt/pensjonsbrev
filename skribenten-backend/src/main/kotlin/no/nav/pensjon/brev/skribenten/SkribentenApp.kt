package no.nav.pensjon.brev.skribenten

import no.nav.pensjon.brev.skribenten.brevredigering.domain.FeilMarkupVersjonException
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertBrev
import no.nav.pensjon.brev.skribenten.brevredigering.domain.VersjonertVedlegg
import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.*
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.*
import io.ktor.serialization.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.callid.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.di.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import kotlinx.coroutines.*
import no.nav.brev.brevbaker.serialization.internalJacksonConfig
import no.nav.brev.BrevExceptionDto
import no.nav.pensjon.brev.skribenten.Metrics.configureMetrics
import no.nav.pensjon.brev.skribenten.auth.*
import no.nav.pensjon.brev.skribenten.common.oneShotJobs
import no.nav.pensjon.brev.skribenten.common.updateBrevredigeringJson
import no.nav.pensjon.brev.skribenten.common.updateRedigertVedleggJson
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.*
import no.nav.pensjon.brev.skribenten.letter.Edit
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2
import no.nav.pensjon.brev.skribenten.services.*
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.slf4j.LoggerFactory
import java.util.concurrent.RejectedExecutionException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val logger = LoggerFactory.getLogger("no.nav.pensjon.brev.skribenten.SkribentenApp")

interface CorsSettings {
    val cors: CorsConfig
}

fun main(args: Array<String>) {
    Thread.setDefaultUncaughtExceptionHandler { thread, ex ->
        if (ex is RejectedExecutionException) {
            logger.warn("Uncaught exception in thread ${thread.name}", ex)
        } else {
            logger.error("Uncaught exception in thread ${thread.name}", ex)
        }
    }
    EngineMain.main(args)
}

// Er satt i application.conf slik at EngineMain kaller på skribentenApp.
@Suppress("unused")
fun Application.skribentenApp() {
    install(CallLogging) {
        callIdMdc("x_correlationId")
        disableDefaultColors()
        filter(Metrics::skalObserveres)
        mdc("x_userId") { call ->
            call.principal<JwtUserPrincipal>()?.navIdent?.id
        }
    }
    install(CallId) {
        header(HttpHeaders.XRequestId)
        generate()
        verify { it.isNotEmpty() }
    }

    install(StatusPages) {
        exception<JacksonException> { call, cause ->
            logger.info("Bad request, kunne ikke deserialisere json")
            call.respond(HttpStatusCode.BadRequest, cause.message ?: "Failed to deserialize json body: unknown cause")
        }
        exception<UnauthorizedException> { call, cause ->
            logger.info(cause.message, cause)
            call.respond(HttpStatusCode.Unauthorized, cause.msg)
        }
        exception<BadRequestException> { call, cause ->
            if (cause.cause is JsonConvertException) {
                logger.info(cause.message, cause)
                call.respond(
                    HttpStatusCode.BadRequest,
                    cause.cause?.message ?: "Failed to deserialize json body: unknown reason"
                )
            } else {
                logger.info("Bad request, men ikke knytta til deserialisering")
                call.respond(HttpStatusCode.BadRequest, cause.message ?: "Bad request exception")
            }
        }
        exception<FeilMarkupVersjonException> { call, cause ->
            logger.info(cause.message, cause)
            call.respond(HttpStatusCode.Conflict, cause.message ?: "Feil markup-versjon")
        }
        exception<Dto2ApiService.BrevmalFinnesIkke> { call, cause ->
            logger.info(cause.message, cause)
            call.respond(HttpStatusCode.InternalServerError, cause.message)
        }
        exception<PenDataException> { call, cause ->
            logger.info("${cause.status} - Feil ved oppdatering av brev: ${cause.message}")
            call.respond(status = cause.status, cause.feil)
        }
        exception<PenFeilIDatabyggerException> { call, cause ->
            logger.info("${cause.status} - Feil ved henting av brevdata: ${cause.message}")
            call.respond(status = cause.status, "Teknisk feil ved henting av brevdata, prøv igjen litt senere")

        }
        exception<PenAdresseManglerException> { call, cause ->
            logger.info("${cause.status} - Adresse mangler: ${cause.message}")
            call.respond(status = cause.status, BrevExceptionDto("Adresse mangler", "Fant ingen kontaktadresse for personen"))
        }
        exception<ServiceException> { call, cause ->
            logger.info(cause.message, cause)
            call.respond(status = cause.status, message = cause.message)
        }
        exception<AzureAdOnBehalfOfAuthorizationException> { call, cause ->
            val responseMessage =
                if (cause.status == HttpStatusCode.Unauthorized) {
                    logger.info(cause.message, cause)
                    "Innloggingen din er utløpt. Logg inn på nytt."
                } else {
                    logger.error(cause.message, cause)
                    "Teknisk feil ved token-utveksling"
                }
            call.respond(status = cause.status, message = responseMessage)
        }
        exception<AzureAdClientCredentialsAuthorizationException> { call, cause ->
            logger.error(cause.message, cause)
            call.respond(status = HttpStatusCode.InternalServerError, message = "Teknisk feil ved henting av systemtoken")
        }
        exception<Exception> { call, cause ->
            cleanSensitiveDataAndLog(cause)
            call.respond(HttpStatusCode.InternalServerError, cause.message ?: "Ukjent intern feil")
        }
    }

    skribentenContenNegotiation()
    configureDependencies()

    val corsSettings: CorsSettings by dependencies
    val azureADSettings: AzureADSettings by dependencies

    install(CORS) {
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowMethod(HttpMethod.Patch)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        allowHeader("X-Request-ID")
        corsSettings.cors.host.split(",").forEach { host ->
            allowHost(host, schemes = corsSettings.cors.schemes)
        }
    }

    install(Authentication) {
        skribentenJwt(azureADSettings.azureAD)
    }

    configureRouting()
    configureMetrics()

    monitor.subscribe(ServerReady) {
        launch {
            delay(5.minutes)

            val leaderService: NaisLeaderService by dependencies
            oneShotJobs(leaderService) {
                // Sett opp evt. jobber her
                job("2026-11-24-oppdater-brevredigering-json") {
                    updateBrevredigeringJson(it)
                }
                job("2026-11-24-oppdater-redigert-vedlegg-json") {
                    updateRedigertVedleggJson(it)
                }
            }
        }
        launch {
            delay(20.seconds)
            PDType1Font(Standard14Fonts.FontName.HELVETICA) // Trigger denne her for å få bygd opp font-cachen
        }
    }
}

// Vi må gjøre denne vaskingen fordi Exposed sin BasicBinaryColumnType::valueFromDB kaster en IllegalStateException med toString av Edit.Letter.
// Meldt inn til exposed: https://youtrack.jetbrains.com/issue/EXPOSED-1012
private fun cleanSensitiveDataAndLog(cause: Exception) {
    val sensitiveType = (cause as? IllegalStateException)?.sensitiveEditedLetterType()
    if (sensitiveType != null) {
        val cleansedException = IllegalStateException(
            "Unexpected value ***stripped sensitive edited letter value*** of type $sensitiveType",
            cause.cause
        ).apply {
            stackTrace = cause.stackTrace
        }
        logger.error(cleansedException.message, cleansedException)
    } else if (cause.isInfoLogLevel()) {
        logger.info(cause.message, cause)
    } else {
        logger.error(cause.message, cause)
    }
}

// CancellationException uten timeout betyr at klienten har lukket forbindelsen (f.eks. ved navigering bort).
private fun Throwable.isInfoLogLevel(): Boolean =
    this is HttpRequestTimeoutException || (this is CancellationException && this !is TimeoutCancellationException)

private val sensitiveEditedLetterTypes = listOf(
    Edit.Letter::class,
    EditV2.Letter::class,
    EditV2.Attachment::class,
    VersjonertBrev.V1::class,
    VersjonertBrev.V2::class,
    VersjonertVedlegg.V1::class,
    VersjonertVedlegg.V2::class,
).mapNotNull { it.qualifiedName }

private fun IllegalStateException.sensitiveEditedLetterType(): String? = message?.let { msg ->
    if (msg.startsWith("Unexpected value")) sensitiveEditedLetterTypes.firstOrNull { msg.endsWith("of type $it") } else null
}

fun Application.skribentenContenNegotiation() {
    install(ContentNegotiation) {
        jackson {
            skribentenServerJackson()
        }
    }
}

fun ObjectMapper.skribentenServerJackson() = apply { internalJacksonConfig() }