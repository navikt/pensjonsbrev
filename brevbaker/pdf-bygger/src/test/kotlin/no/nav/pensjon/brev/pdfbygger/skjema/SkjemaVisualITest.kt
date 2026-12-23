package no.nav.pensjon.brev.pdfbygger.skjema

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.oned.Code128Reader
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.pensjon.brev.pdfbygger.PDFByggerTestContainer
import no.nav.pensjon.brev.pdfbygger.PdfByggerTestService
import no.nav.pensjon.brev.pdfbygger.TestTags
import no.nav.pensjon.brev.pdfbygger.writeTestPDF
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.awt.geom.AffineTransform
import java.awt.image.AffineTransformOp
import java.awt.image.BufferedImage
import java.nio.file.Path

@Tag(TestTags.INTEGRATION_TEST)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SkjemaVisualITest {
    private val url by lazy { PDFByggerTestContainer.mappedUrl() }
    private val mapper = internalObjectMapper()
    private val client = HttpClient(CIO) { engine { requestTimeout = 120_000 } }

    fun eksempler() = skjemaeksempler

    private fun pdf(eksempel: Skjemaeksempel): Pair<Int, ByteArray> = runBlocking {
        val response = client.post("$url/skjema/${eksempel.mal.type}/pdf?spraak=${eksempel.spraak}") {
            contentType(ContentType.Application.Json)
            setBody(mapper.writeValueAsString(eksempel.verdier))
        }
        response.status.value to response.bodyAsBytes()
    }

    @ParameterizedTest
    @MethodSource("eksempler")
    fun `skjema rendres til pdf`(eksempel: Skjemaeksempel) {
        val (status, pdf) = pdf(eksempel)
        assertEquals(200, status, pdf.decodeToString())
        writeTestPDF("skjema_${eksempel.navn}", pdf, Path.of("build/test_visual/pdf"))
    }

    @Test
    fun `strekkodene paa leveattest kan leses`() {
        val (status, pdf) = pdf(skjemaeksempler.first())
        assertEquals(200, status, pdf.decodeToString())
        val side = Loader.loadPDF(pdf).use { PDFRenderer(it).renderImageWithDPI(0, 400f, ImageType.RGB) }
        val id = leveattest.foedselsnummer!!.verdi + leveattest.enhet!!.verdi

        assertEquals(id, les(side.utsnitt(xMm = 150, yMm = 7, breddeMm = 60, hoeydeMm = 10)))
        assertEquals("IY_05_410$id", les(side.utsnitt(xMm = 3, yMm = 50, breddeMm = 13, hoeydeMm = 90).rotert()))
    }

    @Test
    fun `skjema legges paa nytt ark etter brevet`() {
        val pdf = runBlocking { PdfByggerTestService(url).producePDFV2(bestillingV2(leveattest)) }.bytes
        writeTestPDF("brev_med_LEVEATTEST", pdf, Path.of("build/test_visual/pdf"))

        Loader.loadPDF(pdf).use { dokument ->
            val sider = (1..dokument.numberOfPages).map { side ->
                PDFTextStripper().apply { startPage = side; endPage = side }.getText(dokument)
            }
            assertEquals(4, sider.size)
            assertTrue("En fin tittel" in sider[0], sider[0])
            assertTrue("Life certificate" in sider[0], sider[0])
            assertEquals("", sider[1].trim())
            assertTrue(leveattest.foedselsnummer!!.verdi in sider[2], sider[2])
        }
    }

    @Test
    fun `tekst uten plass gir feil paa feltet`() {
        val (status, svar) = pdf(Skjemaeksempel("overflyt", skjemaeksempler.first().mal, skjemaeksempler.first().verdier + ("navn" to "W".repeat(200))))
        assertEquals(422, status)
        assertEquals("navn", mapper.readTree(svar)["feil"].single()["felt"].textValue())
    }

    private fun BufferedImage.utsnitt(xMm: Int, yMm: Int, breddeMm: Int, hoeydeMm: Int): BufferedImage {
        val pikslerPerMm = width / 210.0
        fun piksler(mm: Int) = (mm * pikslerPerMm).toInt()
        return getSubimage(piksler(xMm), piksler(yMm), piksler(breddeMm).coerceAtMost(width - piksler(xMm)), piksler(hoeydeMm))
    }

    private fun BufferedImage.rotert(): BufferedImage {
        val rotasjon = AffineTransform.getTranslateInstance(height.toDouble(), 0.0).apply { rotate(Math.PI / 2) }
        return AffineTransformOp(rotasjon, AffineTransformOp.TYPE_NEAREST_NEIGHBOR)
            .filter(this, BufferedImage(height, width, BufferedImage.TYPE_INT_RGB))
    }

    private fun les(bilde: BufferedImage): String {
        val piksler = bilde.getRGB(0, 0, bilde.width, bilde.height, null, 0, bilde.width)
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bilde.width, bilde.height, piksler)))
        return Code128Reader().decode(bitmap, mapOf(DecodeHintType.TRY_HARDER to true)).text
    }
}
