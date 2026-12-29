package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.slf4j.LoggerFactory
import java.io.IOException
import java.io.InterruptedIOException
import java.nio.channels.ClosedByInterruptException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

open class WeasyPrintService(
    private val command: String = System.getenv("WEASYPRINT_CMD")?.takeIf { it.isNotBlank() } ?: "weasyprint-pdfaua",
    private val timeout: Duration = 30.seconds,
    maxParallel: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
    private val niceIncrement: Int? = 10,
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    private val mapper = jacksonObjectMapper()

    private val permits = Semaphore(maxParallel)

    internal fun processBuilder(vararg arguments: String): ProcessBuilder =
        ProcessBuilder(niceIncrement?.let { listOf("nice", "-n", it.toString()) }.orEmpty() + command + arguments).apply {
            environment().clear()
            environment()["PATH"] = "/usr/bin:/bin"
            environment()["LANG"] = "C.UTF-8"
        }

    open suspend fun createPdf(html: String): PdfResult =
        permits.withPermit { run(html) }

    open suspend fun createFallbackFonts(html: String): String =
        when (val result = permits.withPermit { run(html, "--fallback-fonts") }) {
            is PdfResult.Ok -> result.pdf.decodeToString()
            is PdfResult.Overflow -> ""
            is PdfResult.Failure -> {
                logger.error("Failed to create fallback fonts: ${result.reason} ${result.details.orEmpty()}")
                ""
            }
        }

    private suspend fun run(html: String, vararg arguments: String): PdfResult {
        var process: Process? = null
        val timedOut = AtomicBoolean(false)
        return try {
            val started = runInterruptible(Dispatchers.IO) { processBuilder(*arguments).start().also { process = it } }
            coroutineScope {
                val watchdog = launch {
                    try {
                        delay(timeout)
                        timedOut.set(true)
                    } finally {
                        started.destroyForcibly()
                    }
                }
                try {
                    runInterruptible(Dispatchers.IO) { started.outputStream.use { it.write(html.toByteArray(Charsets.UTF_8)) } }
                    val stdout = async { runInterruptible(Dispatchers.IO) { started.inputStream.readAllBytes() } }
                    val stderr = runInterruptible(Dispatchers.IO) { String(started.errorStream.readAllBytes(), Charsets.UTF_8) }
                    val output = stdout.await()
                    val exitCode = runInterruptible(Dispatchers.IO) { started.waitFor() }
                    if (timedOut.get()) return@coroutineScope timeoutFailure()

                    when (exitCode) {
                        0 -> {
                            if (stderr.isNotBlank()) logger.warn("WeasyPrint ga advarsler: $stderr")
                            PdfResult.Ok(output)
                        }
                        OVERFLOW_EXIT_CODE -> PdfResult.Overflow(mapper.readValue(output))
                        else -> PdfResult.Failure(reason = "PDF-generering av skjema feilet", details = stderr)
                    }
                } finally {
                    watchdog.cancel()
                }
            }
        } catch (e: IOException) {
            if (timedOut.get()) return timeoutFailure()
            if (e is InterruptedIOException || e is ClosedByInterruptException) {
                throw CancellationException("WeasyPrint-prosessen ble avbrutt", e)
            }
            logger.error("weasyprint feilet", e)
            PdfResult.Failure(reason = "Kunne ikke kjøre $command")
        } finally {
            process?.destroyForcibly()
        }
    }

    private fun timeoutFailure(): PdfResult.Failure {
        logger.warn("WeasyPrint brukte mer enn $timeout og ble stoppet")
        return PdfResult.Failure(reason = "PDF-generering av skjema tok for lang tid")
    }

    private companion object {
        const val OVERFLOW_EXIT_CODE = 3
    }
}

sealed interface PdfResult {
    class Ok(val pdf: ByteArray) : PdfResult
    data class Overflow(val paths: List<String>) : PdfResult
    data class Failure(val reason: String, val details: String? = null) : PdfResult
}
