package no.nav.pensjon.brev.pdfbygger

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.common.PDRectangle
import java.io.ByteArrayOutputStream

fun testPdf(antallSider: Int, storrelse: PDRectangle = PDRectangle.A4): ByteArray =
    PDDocument().use { dokument ->
        repeat(antallSider) { dokument.addPage(PDPage(storrelse)) }
        ByteArrayOutputStream().also { dokument.save(it) }.toByteArray()
    }
