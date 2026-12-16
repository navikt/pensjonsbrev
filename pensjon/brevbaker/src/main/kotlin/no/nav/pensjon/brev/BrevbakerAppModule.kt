package no.nav.pensjon.brev

import com.fasterxml.jackson.core.JacksonException
import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.config.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.cachingheaders.*
import io.ktor.server.plugins.callid.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.conditionalheaders.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import no.nav.brev.brevbaker.AllTemplates
import no.nav.brev.brevbaker.FoerstesideFeiletException
import no.nav.brev.brevbaker.PDFCompileException
import no.nav.brev.brevbaker.PDFInvalidException
import no.nav.brev.brevbaker.PDFTimeoutException
import no.nav.brev.brevbaker.SkjemabestillingUgyldigException
import no.nav.pensjon.brev.Metrics.configureMetrics
import no.nav.pensjon.brev.api.ParseLetterDataException
import no.nav.pensjon.brev.api.model.FeatureToggleSingleton
import no.nav.pensjon.brev.converters.LetterResponseFileConverter
import no.nav.pensjon.brev.maler.FeatureToggles
import no.nav.pensjon.brev.routing.DocumentationETag
import no.nav.pensjon.brev.routing.brevRouting
import no.nav.pensjon.brev.routing.startOppvarming
import no.nav.pensjon.brev.routing.useBrevkodeFromCallContext
import no.nav.pensjon.brev.template.brevbakerConfig
import kotlin.time.Duration.Companion.minutes

fun Application.brevbakerModule(
    templates: AllTemplates
) {
    val brevbakerConfig = environment.config.config("brevbaker")

    monitor.subscribe(ApplicationStopPreparing) {
        it.log.info("Application preparing to shutdown gracefully")
        FeatureToggleHandler.shutdown()
    }
    monitor.subscribe(ServerReady) { it.log.info("Ferdig med å sette opp applikasjonen") }

    install(CallLogging) {
        callIdMdc("x_correlationId")
        disableDefaultColors()
        filter(Metrics::skalObserveres)
        mdc("x_response_code") { it.response.status()?.value?.toString() }
        mdc("x_brevkode") { it.useBrevkodeFromCallContext() }
    }

    install(StatusPages) {
        exception<JacksonException> { call, cause ->
            val message = cause.message ?: "Failed to deserialize json body: unknown cause"
            call.application.log.info(message)
            call.respond(HttpStatusCode.BadRequest, message)
        }
        // Work-around to print proper error message when call.receive<T> fails.
        exception<BadRequestException> { call, cause ->
            val jacksonCause = cause.findJacksonCause()
            if (jacksonCause != null) {
                val message = jacksonCause.message ?: "Failed to deserialize json body: unknown reason"
                call.application.log.info(message)
                call.respond(HttpStatusCode.BadRequest, message)
            } else {
                call.respond(HttpStatusCode.BadRequest, cause.message ?: "Unknown failure")
            }
        }
        exception<PDFTimeoutException> { call, cause ->
            call.application.log.info("PDF compilation timed out", cause)
            call.respond(HttpStatusCode.ServiceUnavailable, cause.message ?: "Timed out while compiling pdf")
        }
        exception<PDFCompileException> { call, cause ->
            call.application.log.info("PDF compilation failed with internal server error", cause)
            call.respond(HttpStatusCode.InternalServerError, cause.message ?: "PDF compilation failed")
        }
        exception<PDFInvalidException> { call, cause ->
            call.application.log.info("PDF compilation failed due to invalid content", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                cause.message ?: "PDF compilation failed due to invalid content"
            )
        }
        exception<SkjemabestillingUgyldigException> { call, cause ->
            call.application.log.info("Ugyldig skjemabestilling")
            call.respond(HttpStatusCode.UnprocessableEntity, cause.message ?: "Ugyldig skjemabestilling")
        }
        exception<FoerstesideFeiletException> { call, cause ->
            call.application.log.warn("Klarte ikke lage førsteside", cause)
            call.respond(HttpStatusCode.BadGateway, mapOf("kode" to "FOERSTESIDE", "melding" to (cause.message ?: "Klarte ikke lage førsteside")))
        }
        exception<ParameterConversionException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                cause.message ?: "Failed to convert path parameter to required type: unknown cause"
            )
        }
        exception<ParseLetterDataException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, cause.message ?: "Failed to deserialize letterData: Unknown cause")
        }
    }

    install(CallId) {
        retrieveFromHeader("Nav-Call-Id")
        header("X-Request-ID")
        generate()
        verify { it.isNotEmpty() }
    }

    // Conditional/caching headers for endpoints that opt in by setting `DocumentationETag`
    // (currently the static template-documentation batch endpoint). ConditionalHeaders
    // handles the If-None-Match -> 304 revalidation, so we only have to provide the tag.
    install(ConditionalHeaders) {
        version { call, _ ->
            call.attributes.getOrNull(DocumentationETag)?.let { listOf(EntityTagVersion(it)) } ?: emptyList()
        }
    }
    install(CachingHeaders) {
        options { call, _ ->
            call.attributes.getOrNull(DocumentationETag)
                ?.let { CachingOptions(CacheControl.NoCache(null)) }
        }
    }

    val pdfbyggerService = PensjonPdfByggerService(
        pdfByggerUrl = brevbakerConfig.property("pdfByggerUrl").getString(),
        pdfByggerScope = brevbakerConfig.property("pdfByggerScope").getString(),
        azureADConfig = if (!developmentMode) brevbakerConfig.config("azureAD") else null,
    )
    monitor.subscribe(ApplicationStopped) { pdfbyggerService.close() }

    install(ContentNegotiation) {
        jackson {
            brevbakerConfig()
            this@brevbakerModule.startOppvarming(this)
        }
        register(ContentType.Text.Html, LetterResponseFileConverter)
        register(ContentType.Application.Pdf, LetterResponseFileConverter)
    }

    val jwtConfigs = if (!developmentMode) {
        val configs = listOf(JwtConfig.requireAzureADConfig(brevbakerConfig.config("azureAD")))
        install(Authentication) {
            configs.forEach {
                brevbakerJwt(it)
            }
        }
        configs
    } else null.also { log.warn("Running in development mode, skal ikke skje i produksjon") }


    konfigurerUnleash(brevbakerConfig)

    configureMetrics()
    brevRouting(jwtConfigs?.map { it.name }?.toTypedArray(), pdfbyggerService, templates)
}

private fun Application.konfigurerUnleash(brevbakerConfig: ApplicationConfig) {
    with(brevbakerConfig.config("unleash")) {
        FeatureToggleHandler.configure {
            useFakeUnleash = booleanProperty("useFakeUnleash")
            fakeUnleashEnableAll = booleanProperty("fakeUnleashEnableAll")
            appName = stringProperty("appName")
            environment = stringProperty("environment")
            host = stringProperty("host")
            apiToken = stringProperty("apiToken")
        }
    }
    monitor.subscribe(ServerReady) {
        async {
            delay(1.minutes)
            FeatureToggleSingleton.verifiserAtAlleBrytereErDefinert(FeatureToggles.entries.map { it.toggle })
        }
    }
}

private fun ApplicationConfig.booleanProperty(path: String, default: Boolean = false): Boolean = propertyOrNull(path)?.getString()?.toBoolean() ?: default
private fun ApplicationConfig.stringProperty(path: String): String? = propertyOrNull(path)?.getString()

private fun Throwable.findJacksonCause(): JacksonException? =
    cause as? JacksonException ?: cause?.findJacksonCause()
