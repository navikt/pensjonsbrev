package no.nav.pensjon.brev.pdfbygger.skjema

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import org.slf4j.LoggerFactory
import java.io.IOException
import java.io.InterruptedIOException
import java.nio.channels.ClosedByInterruptException

open class WeasyPrintService(
    private val kommando: String = System.getenv("WEASYPRINT_CMD")?.takeIf { it.isNotBlank() } ?: "weasyprint-pdfaua",
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    private fun weasyprintCommand() = listOf(kommando, "--pdf-variant", "pdf/a-3a-ua-1", "-", "-")

    open suspend fun lagPdf(html: String): PDFCompilationResponse =
        withContext(Dispatchers.IO) {
            var process: Process? = null
            try {
                process = ProcessBuilder(weasyprintCommand()).start()
                runInterruptible { process.outputStream.use { it.write(html.toByteArray(Charsets.UTF_8)) } }

                val stdout = async(Dispatchers.IO) { runInterruptible { process.inputStream.readAllBytes() } }
                val stderr = runInterruptible { String(process.errorStream.readAllBytes(), Charsets.UTF_8) }
                val pdf = stdout.await()
                val exitCode = runInterruptible { process.waitFor() }

                if (exitCode == 0) {
                    if (stderr.isNotBlank()) logger.warn("WeasyPrint ga advarsler: $stderr")
                    PDFCompilationResponse.Success(PDFCompilationOutput(pdf))
                } else {
                    PDFCompilationResponse.Failure.Client(reason = "PDF-generering av skjema feilet", error = stderr)
                }
            } catch (e: IOException) {
                if (e is InterruptedIOException || e is ClosedByInterruptException) {
                    throw CancellationException("WeasyPrint-prosessen ble avbrutt", e)
                }
                logger.error("weasyprint feilet", e)
                PDFCompilationResponse.Failure.Server(reason = "Kunne ikke kjøre ${weasyprintCommand()}")
            } finally {
                process?.destroyForcibly()
            }
        }
}
