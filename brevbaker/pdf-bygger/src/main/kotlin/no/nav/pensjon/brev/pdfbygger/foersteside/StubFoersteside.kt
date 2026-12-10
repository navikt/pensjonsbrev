package no.nav.pensjon.brev.pdfbygger.foersteside

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import java.io.ByteArrayOutputStream

object StubFoersteside : FoerstesideSource {
    override suspend fun createFoersteside(request: GenererFoerstesideRequest): ByteArray =
        PDDocument().use { document ->
            val page = PDPage(PDRectangle.A4)
            document.addPage(page)
            PDPageContentStream(document, page).use { content ->
                content.beginText()
                content.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 18f)
                content.newLineAtOffset(60f, 760f)
                content.showText("FORSIDE (stub)")
                content.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 11f)
                listOf(
                    "Tittel: ${request.overskriftstittel}",
                    "Skjema: ${request.navSkjemaId ?: "-"}",
                    "Sak: ${request.arkivsak.arkivsaksnummer}",
                    "Enhet: ${request.enhetsnummer}",
                    "Tema: ${request.tema}",
                ).forEach {
                    content.newLineAtOffset(0f, -22f)
                    content.showText(it)
                }
                content.endText()
            }
            ByteArrayOutputStream().also { document.save(it) }.toByteArray()
        }
}
