package no.nav.pensjon.brev.pdfbygger

import com.fasterxml.jackson.core.JacksonException
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.jackson.JacksonConverter
import io.ktor.server.application.*
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.config.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.callid.callIdMdc
import io.ktor.server.plugins.callid.generate
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.util.logging.Logger
import no.nav.brev.brevbaker.PDFRequest
import no.nav.brev.brevbaker.document.DocumentPDFRequest
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.Skjema
import no.nav.pensjon.brev.pdfbygger.Metrics.configureMetrics
import no.nav.pensjon.brev.pdfbygger.assemble.BrevMedSkjemaService
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaPdfService
import no.nav.pensjon.brev.pdfbygger.skjema.UgyldigSkjemaException
import no.nav.pensjon.brev.pdfbygger.skjema.WeasyPrintService
import no.nav.pensjon.brev.pdfbygger.skjema.respondUgyldigSkjema
import no.nav.pensjon.brev.pdfbygger.skjema.skjemaRoutes
import no.nav.pensjon.brev.pdfbygger.skjema.somSkjemaer
import no.nav.pensjon.brev.pdfbygger.skjema.withSkjemaValidation
import no.nav.pensjon.brev.pdfbygger.typst.TypstCompileService
import no.nav.pensjon.brev.pdfbygger.typst.TypstFileWriter
import no.nav.pensjon.brev.pdfbygger.typst.documentrender.TypstDocumentRenderer
import no.nav.pensjon.brev.pdfbygger.typst.documentrender.TypstLetterRenderer
import no.nav.pensjon.brev.pdfbygger.typst.documentrender.TypstLetterRendererV2
import no.nav.pensjon.brev.pdfbygger.typst.documentrender.toSpraak
import org.slf4j.LoggerFactory
import java.util.concurrent.RejectedExecutionException

private val objectMapper = internalObjectMapper().withSkjemaValidation()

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


fun ApplicationConfig.getProperty(name: String): String =
    property(name).getString()

private val logger = LoggerFactory.getLogger("no.nav.pensjon.brev.pdfbygger.PdfByggerApp")

@Suppress("unused")
fun Application.module() {
    try {
        setUp(TypstCompileService())
    } catch (e: Exception) {
        logger.error(e.message, e)
        throw e
    }
}

internal fun Application.setUp(
    typstCompileService: TypstCompileService,
    weasyPrintService: WeasyPrintService = WeasyPrintService(),
) {
    monitor.subscribe(ApplicationStopPreparing) {
        it.log.info("Application preparing to shutdown gracefully")
    }

    configureMetrics()

    install(ContentNegotiation) {
        register(ContentType.Application.Json, JacksonConverter(objectMapper))
    }

    install(CallLogging) {
        callIdMdc("x_correlationId")
        disableDefaultColors()
        filter(Metrics::skalObserveres)
        mdc("x_response_code") { it.response.status()?.value?.toString() }
    }

    install(StatusPages) {
        exception<BadRequestException> { call, cause ->
            val jacksonCause = cause.findJacksonCause()
            if (jacksonCause is UgyldigSkjemaException) {
                call.application.log.warn("Invalid skjema: ${jacksonCause.feil}")
                call.respondUgyldigSkjema(jacksonCause.feil)
            } else if (jacksonCause != null) {
                val message = jacksonCause.message ?: "Failed to deserialize json body: unknown reason"
                call.application.log.info(message)
                call.respond(HttpStatusCode.BadRequest, message)
            } else {
                call.respond(HttpStatusCode.BadRequest, cause.message ?: "Unknown failure")
            }
        }
    }

    install(CallId) {
        retrieveFromHeader("X-Request-ID")
        generate()
        verify { it.isNotEmpty() }
    }

    val jwtConfig = if (!developmentMode) {
        val config = JwtConfig.requireAzureADConfig(environment.config.config("pdfbygger.azureAD"))
        install(Authentication) {
            pdfByggerJwt(config)
        }
        config
    } else null

    val skjemaPdfService = SkjemaPdfService(weasyPrintService)
    val brevMedSkjemaService = BrevMedSkjemaService(skjemaPdfService, typstCompileService)

    routing {

        authenticateIfConfigured(jwtConfig?.name) {
            post("/produserBrev") {
                val request = call.receive<PDFRequest>()
                produserBrev(typstCompileService, brevMedSkjemaService, request.skjemaer.somSkjemaer(), request.language.toSpraak()) { writer, skjematitler ->
                    TypstLetterRenderer.render(request, writer, skjematitler)
                }
            }

            post("/v2/produserBrev") {
                val request = call.receive<LetterPDFRequest>()
                produserBrev(typstCompileService, brevMedSkjemaService, request.skjemaer.somSkjemaer(), request.spraak) { writer, skjematitler ->
                    TypstLetterRendererV2.render(request, writer, skjematitler)
                }
            }

            post("/produserDokument") {
                val request = call.receive<DocumentPDFRequest>()
                val result = typstCompileService.createLetter {
                    TypstDocumentRenderer.render(request, it)
                }
                handleResult(result, call.application.environment.log)
            }

            skjemaRoutes(skjemaPdfService)
        }

        get("/isAlive") {
            call.respondText("Alive!", ContentType.Text.Plain, HttpStatusCode.OK)
        }

        get("/isReady") {
            call.respondText("Ready!", ContentType.Text.Plain, HttpStatusCode.OK)
        }
    }

}

private fun Routing.authenticateIfConfigured(name: String?, build: Route.() -> Unit) {
    if (name != null) {
        authenticate(name, optional =false, build = build)
    } else {
        build()
    }
}

private suspend fun RoutingContext.produserBrev(
    typstCompileService: TypstCompileService,
    service: BrevMedSkjemaService,
    skjemaer: List<Skjema>,
    spraak: Markup.Spraak,
    render: (TypstFileWriter, skjematitler: List<String>) -> Unit,
) {
    if (skjemaer.isEmpty()) {
        return handleResult(typstCompileService.createLetter { render(it, emptyList()) }, call.application.environment.log)
    }
    when (val resultat = service.produser(skjemaer, spraak, render)) {
        is BrevMedSkjemaService.Resultat.Ferdig -> handleResult(resultat.respons, call.application.environment.log)
        is BrevMedSkjemaService.Resultat.UgyldigeSkjemaer -> {
            call.application.log.warn("Invalid skjema: ${resultat.feil}")
            call.respondUgyldigSkjema(resultat.feil)
        }
    }
}

private suspend fun RoutingContext.handleResult(
    result: PDFCompilationResponse,
    logger: Logger,
) {
    when (result) {
        is PDFCompilationResponse.Success -> call.respond(result.pdfCompilationOutput)
        is PDFCompilationResponse.Failure.Client -> {
            logger.warn("Client error: ${result.reason}")
            if (result.output?.isNotBlank() == true) {
                logger.warn("Output: ${result.output}")
            }
            if (result.error?.isNotBlank() == true) {
                logger.warn("Error: ${result.error}")
            }
            call.respond(HttpStatusCode.BadRequest, result)
        }

        is PDFCompilationResponse.Failure.Server -> {
            logger.error(result.reason)
            call.respond(HttpStatusCode.InternalServerError, result)
        }
    }
}


private fun Throwable.findJacksonCause(): JacksonException? =
    cause as? JacksonException ?: cause?.findJacksonCause()
