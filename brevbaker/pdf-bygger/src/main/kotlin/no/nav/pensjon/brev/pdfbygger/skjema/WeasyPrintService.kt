package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.io.IOException
import java.io.InterruptedIOException
import java.nio.channels.ClosedByInterruptException

open class WeasyPrintService(
    private val command: String = System.getenv("WEASYPRINT_CMD")?.takeIf { it.isNotBlank() } ?: "weasyprint-pdfaua",
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    private val mapper = jacksonObjectMapper()

    private fun weasyprintCommand() = listOf(command)

    open suspend fun createPdf(html: String): PdfResult =
        withContext(Dispatchers.IO) {
            var process: Process? = null
            try {
                process = ProcessBuilder(weasyprintCommand()).start()
                runInterruptible { process.outputStream.use { it.write(html.toByteArray(Charsets.UTF_8)) } }

                val stdout = async(Dispatchers.IO) { runInterruptible { process.inputStream.readAllBytes() } }
                val stderr = runInterruptible { String(process.errorStream.readAllBytes(), Charsets.UTF_8) }
                val output = stdout.await()
                val exitCode = runInterruptible { process.waitFor() }

                when (exitCode) {
                    0 -> {
                        if (stderr.isNotBlank()) logger.warn("WeasyPrint ga advarsler: $stderr")
                        PdfResult.Ok(output)
                    }
                    OVERFLOW_EXIT_CODE -> PdfResult.Overflow(mapper.readValue(output))
                    else -> PdfResult.Failure(reason = "PDF-generering av skjema feilet", details = stderr)
                }
            } catch (e: IOException) {
                if (e is InterruptedIOException || e is ClosedByInterruptException) {
                    throw CancellationException("WeasyPrint-prosessen ble avbrutt", e)
                }
                logger.error("weasyprint feilet", e)
                PdfResult.Failure(reason = "Kunne ikke kjøre ${weasyprintCommand()}")
            } finally {
                process?.destroyForcibly()
            }
        }

    private companion object {
        const val OVERFLOW_EXIT_CODE = 3
    }
}
