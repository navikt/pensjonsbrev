package no.nav.pensjon.brev.pdfbygger.assemble

import org.apache.pdfbox.Loader
import org.apache.pdfbox.multipdf.PDFMergerUtility
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.common.PDRectangle
import java.io.ByteArrayOutputStream

object PdfMerger {
    fun merge(parts: List<ByteArray>): ByteArray {
        require(parts.isNotEmpty()) { "Ingen deler å slå sammen" }
        return PDDocument().use { result ->
            val merger = PDFMergerUtility()
            parts.forEach { part ->
                Loader.loadPDF(part).use { document ->
                    if (document.numberOfPages % 2 == 1) {
                        document.addPage(PDPage(PDRectangle.A4))
                    }
                    merger.appendDocument(result, document)
                }
            }
            ByteArrayOutputStream().also { result.save(it) }.toByteArray()
        }
    }
}
