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
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.pdfbygger.api.Skjemabestilling
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.pensjon.brevbaker.api.model.LanguageCode
import no.nav.pensjon.brev.pdfbygger.Metrics.configureMetrics
import no.nav.pensjon.brev.pdfbygger.assemble.SkjemabestillingHandler
import no.nav.brev.brevbaker.markup.Markup
import no.nav.pensjon.brev.pdfbygger.utvikling.utviklingRoutes
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaPdfProducer
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.render.SkjemaRenderer
import no.nav.pensjon.brev.pdfbygger.skjema.WeasyPrintService
import no.nav.pensjon.brev.pdfbygger.skjema.skjemaRoutes
import no.nav.pensjon.brev.pdfbygger.typst.TypstCompileService
import no.nav.pensjon.brev.pdfbygger.typst.TypstFileWriter
import no.nav.pensjon.brev.pdfbygger.typst.documentrender.TypstLetterRenderer
import no.nav.pensjon.brev.pdfbygger.typst.documentrender.TypstLetterRendererV2
import no.nav.pensjon.brev.pdfbygger.typst.documentrender.TypstDocumentRenderer
import org.slf4j.LoggerFactory
import java.util.concurrent.RejectedExecutionException

private val objectMapper = internalObjectMapper()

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
        setUp(
            TypstCompileService(),
            WeasyPrintService(),
            if (developmentMode) SkjemaRegistry.utvikling else SkjemaRegistry.standard,
        )
    } catch (e: Exception) {
        logger.error(e.message, e)
        throw e
    }
}

internal fun Application.setUp(
    typstCompileService: TypstCompileService,
    weasyPrintService: WeasyPrintService = WeasyPrintService(),
    skjemaRegistry: SkjemaRegistry = SkjemaRegistry.standard,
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
            if (jacksonCause != null) {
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

    val skjemaRenderer = SkjemaRenderer()
    val skjemaPdfProducer = SkjemaPdfProducer(skjemaRenderer, weasyPrintService)
    val skjemabestillingHandler = SkjemabestillingHandler(skjemaRegistry, skjemaPdfProducer, objectMapper)

    routing {

        authenticateIfConfigured(jwtConfig?.name) {
            post("/produserBrev") {
                val request = call.receive<PDFRequest>()
                val spraak = when (request.language) {
                    LanguageCode.BOKMAL -> SkjemaSpraak.BOKMAL
                    LanguageCode.NYNORSK -> SkjemaSpraak.NYNORSK
                    LanguageCode.ENGLISH -> SkjemaSpraak.ENGELSK
                }
                produserBrevMedSkjema(skjemabestillingHandler, typstCompileService, request.skjemaer, spraak) { writer, vedleggstitler ->
                    TypstLetterRenderer.render(request, writer, vedleggstitler)
                }
            }

            post("/v2/produserBrev") {
                val request = call.receive<LetterPDFRequest>()
                val spraak = when (request.spraak) {
                    Markup.Spraak.BOKMAL -> SkjemaSpraak.BOKMAL
                    Markup.Spraak.NYNORSK -> SkjemaSpraak.NYNORSK
                    Markup.Spraak.ENGLISH -> SkjemaSpraak.ENGELSK
                }
                produserBrevMedSkjema(skjemabestillingHandler, typstCompileService, request.skjemaer, spraak) { writer, vedleggstitler ->
                    TypstLetterRendererV2.render(request, writer, vedleggstitler)
                }
            }

            post("/produserDokument") {
                val request = call.receive<DocumentPDFRequest>()
                val result = typstCompileService.createLetter {
                    TypstDocumentRenderer.render(request, it)
                }
                handleResult(result, call.application.environment.log)
            }

            skjemaRoutes(skjemaRegistry, skjemaRenderer, skjemaPdfProducer, objectMapper)
            if (developmentMode) {
                utviklingRoutes(weasyPrintService)
            }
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

private suspend fun RoutingContext.produserBrevMedSkjema(
    handler: SkjemabestillingHandler,
    typstCompileService: TypstCompileService,
    skjemaer: List<Skjemabestilling>,
    spraak: SkjemaSpraak,
    render: (TypstFileWriter, List<String>) -> Unit,
) {
    val log = call.application.environment.log
    when (val vedlegg = handler.prepare(skjemaer, spraak)) {
        is SkjemabestillingHandler.Prepared.Invalid ->
            call.respond(HttpStatusCode.UnprocessableEntity, SkjemabestillingHandler.ErrorResponse(vedlegg.errors))
        is SkjemabestillingHandler.Prepared.Failed ->
            handleResult(PDFCompilationResponse.Failure.Server(vedlegg.reason), log)
        else -> {
            val result = typstCompileService.createLetter { render(it, vedlegg.attachmentTitles) }
            handleResult(handler.append(result, vedlegg), log)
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
