package no.nav.pensjon.brev.pdfbygger.skjema

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.setPosixFilePermissions
import kotlin.io.path.writeText
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime
import java.nio.file.attribute.PosixFilePermissions

class WeasyPrintServiceTest {
    @TempDir
    lateinit var dir: Path

    private fun script(body: String): String =
        dir.resolve("weasyprint").apply {
            writeText("#!/bin/sh\n$body\n")
            setPosixFilePermissions(PosixFilePermissions.fromString("rwx------"))
        }.toString()

    @Test
    fun `prosessen arver ikke miljoevariabler`() = runBlocking {
        val service = WeasyPrintService(script("cat > /dev/null; env"), niceIncrement = null)
        val env = String((service.createPdf("<html/>") as PdfResult.Ok).pdf).lines().filter { it.isNotBlank() }.map { it.substringBefore('=') }.toSet()
        assertEquals(setOf("PATH", "LANG"), env - setOf("PWD", "SHLVL", "_"))
    }

    @Test
    fun `prosessen stoppes etter timeout`() = runBlocking {
        val service = WeasyPrintService(script("exec sleep 30"), timeout = 300.milliseconds, niceIncrement = null)
        val result: PdfResult
        val tid = measureTime { result = service.createPdf("<html/>") }
        assertEquals(PdfResult.Failure("PDF-generering av skjema tok for lang tid"), result)
        assertTrue(tid < 5.seconds, "$tid")
    }

    @Test
    fun `kjoerer med nice`() {
        assertEquals(listOf("nice", "-n", "10", "weasyprint-pdfaua"), WeasyPrintService("weasyprint-pdfaua").processBuilder().command())
    }
}
