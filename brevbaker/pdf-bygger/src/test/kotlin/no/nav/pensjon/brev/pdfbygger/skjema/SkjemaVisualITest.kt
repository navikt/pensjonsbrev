package no.nav.pensjon.brev.pdfbygger.skjema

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
import java.awt.Color
import java.awt.geom.AffineTransform
import java.awt.image.AffineTransformOp
import java.awt.image.BufferedImage
import java.nio.file.Path
import kotlin.math.roundToInt

private const val STREKKODE_DPI = 400f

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

    @ParameterizedTest
    @MethodSource("eksempler")
    fun `kun Source Sans 3 er innebygd i pdf`(eksempel: Skjemaeksempel) {
        val (status, pdf) = pdf(eksempel)
        assertEquals(200, status, pdf.decodeToString())
        val fonter = fonter(pdf)
        assertTrue(fonter.isNotEmpty())
        assertTrue(fonter.all { it.substringAfter('+').replace("-", "").startsWith("SourceSans3") }, "$fonter")
    }

    @Test
    fun `tegn som mangler i Source Sans 3 hentes fra Noto`() {
        val eksempel = skjemaeksempler.first()
        val navn = "Test עברית ไทย"
        val (status, pdf) = pdf(Skjemaeksempel("noto", eksempel.mal, eksempel.verdier + ("navn" to navn)))
        assertEquals(200, status, pdf.decodeToString())
        val fonter = fonter(pdf)
        assertTrue(fonter.any { "Noto-Sans-Hebrew" in it }, "$fonter")
        assertTrue(fonter.any { "Noto-Sans-Thai" in it }, "$fonter")
    }

    @Test
    fun `visning har innebygde Noto-tegn som mangler i Source Sans 3`() {
        val html = runBlocking {
            client.post("$url/skjema/LEVEATTEST/visning?spraak=ENGLISH") {
                contentType(ContentType.Application.Json)
                setBody(mapper.writeValueAsString(skjemaeksempler.first().verdier + ("navn" to "Test עברית ไทย عربي")))
            }.bodyAsBytes().decodeToString()
        }
        Path.of("build/test_visual/html").toFile().apply { mkdirs() }.resolve("skjema_noto.html").writeText(html)
        assertEquals(2, Regex("data:font/woff2;").findAll(html).count())
        assertEquals(3, Regex("data:font/woff;").findAll(html).count())
        assertTrue("U+5E2" in html)
    }

    private fun fonter(pdf: ByteArray): Set<String> = Loader.loadPDF(pdf).use { dokument ->
        dokument.pages.flatMap { side -> side.resources.fontNames.map { side.resources.getFont(it).name } }.toSet()
    }

    @Test
    fun `strekkodene paa leveattest har riktige strekbredder`() {
        val (status, pdf) = pdf(skjemaeksempler.first())
        assertEquals(200, status, pdf.decodeToString())
        val side = Loader.loadPDF(pdf).use { PDFRenderer(it).renderImageWithDPI(0, STREKKODE_DPI, ImageType.RGB) }
        val id = leveattest.foedselsnummer!!.verdi + leveattest.enhet!!.verdi

        val topp = side.utsnitt(xMm = 150, yMm = 7, breddeMm = 60, hoeydeMm = 10)
        val venstre = side.utsnitt(xMm = 3, yMm = 50, breddeMm = 13, hoeydeMm = 90).rotert()
        assertEquals(Code128.widths(id), topp.strekbredder(modulMm = 0.2152))
        assertEquals(Code128.widths("IY_05_410$id"), venstre.strekbredder(modulMm = 0.2693))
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

    private fun BufferedImage.strekbredder(modulMm: Double): List<Int> {
        val pikslerPerModul = modulMm * STREKKODE_DPI / 25.4
        val linje = (0 until width).map { x -> Color(getRGB(x, height / 2)).red < 128 }
        val strekkode = linje.subList(linje.indexOf(true), linje.lastIndexOf(true) + 1)
        val skifter = (1 until strekkode.size).filter { strekkode[it] != strekkode[it - 1] }
        return (listOf(0) + skifter + strekkode.size).zipWithNext { fra, til -> ((til - fra) / pikslerPerModul).roundToInt() }
    }
}
