package no.nav.pensjon.brev.pdfbygger.assemble

import kotlinx.coroutines.runBlocking
import no.nav.pensjon.brev.pdfbygger.skjema.PdfResult
import no.nav.pensjon.brev.pdfbygger.foersteside.FoerstesideSource
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaPdfProducer
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRenderer
import no.nav.pensjon.brev.pdfbygger.skjema.TestSkjemaDefinition
import no.nav.pensjon.brev.pdfbygger.skjema.WeasyPrintService
import no.nav.pensjon.brev.pdfbygger.testPdf
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PdfAssemblerTest {
    private val mapper = internalObjectMapper()
    private val foerstesideRequests = mutableListOf<GenererFoerstesideRequest>()
    private val foerstesideSource = FoerstesideSource { foerstesideRequests += it; testPdf(1, PDRectangle.A6) }
    private val weasyPrint = object : WeasyPrintService("finnes-ikke") {
        override suspend fun createPdf(html: String) = PdfResult.Ok(testPdf(2, PDRectangle.A3))
    }
    private val assembler = PdfAssembler(
        SkjemaRegistry(listOf(TestSkjemaDefinition)),
        SkjemaPdfProducer(SkjemaRenderer(), weasyPrint),
        foerstesideSource,
        mapper,
    )

    private val foersteside = Part.Foersteside("00000000000", "PEN", "0000", "123", "Leveattest")
    private fun skjema(json: String = """{"navn":"Ola"}""") = Part.Skjema("TEST", mapper.readTree(json))

    @Test
    fun `slaar sammen delene i oppgitt rekkefoelge og fyller ut odde deler`() = runBlocking {
        val result = assembler.assemble(listOf(foersteside, skjema(), Part.Pdf(testPdf(3, PDRectangle.A5))))

        assertTrue(result is PdfAssembler.Result.Ok, result.toString())
        val pages = Loader.loadPDF((result as PdfAssembler.Result.Ok).pdf).use { document ->
            document.pages.map { it.mediaBox.width.toInt() to it.mediaBox.height.toInt() }
        }
        val a4 = PDRectangle.A4.width.toInt() to PDRectangle.A4.height.toInt()
        val a6 = PDRectangle.A6.width.toInt() to PDRectangle.A6.height.toInt()
        val a3 = PDRectangle.A3.width.toInt() to PDRectangle.A3.height.toInt()
        val a5 = PDRectangle.A5.width.toInt() to PDRectangle.A5.height.toInt()
        assertEquals(listOf(a6, a4, a3, a3, a5, a5, a5, a4), pages)
    }

    @Test
    fun `forsiden faar skjemainformasjon`() = runBlocking {
        assembler.assemble(listOf(foersteside, skjema()))

        val request = foerstesideRequests.single()
        assertEquals(listOf("Testskjema"), request.dokumentlisteFoersteside)
        assertEquals(GenererFoerstesideRequest.Foerstesidetype.SKJEMA, request.foerstesidetype)
        assertEquals("123", request.arkivsak.arkivsaksnummer)
    }

    @Test
    fun `validerer alle deler foer noe produseres`() = runBlocking {
        val result = assembler.assemble(
            listOf(
                foersteside,
                foersteside,
                Part.Skjema("FINNES_IKKE", mapper.createObjectNode()),
                skjema("""{"navn":"altforlangtnavn"}"""),
                Part.Pdf("ikke pdf".toByteArray()),
            ),
        )

        assertEquals(
            PdfAssembler.Result.Invalid(
                listOf(
                    PartError(-1, "Maks én forside per forsendelse"),
                    PartError(2, "Ukjent skjema FINNES_IKKE"),
                    PartError(3, "Maks 10 tegn", "navn"),
                    PartError(4, "Ugyldig PDF"),
                ),
            ),
            result,
        )
        assertTrue(foerstesideRequests.isEmpty())
    }

    @Test
    fun `tom forespoersel er ugyldig`() = runBlocking {
        assertTrue(assembler.assemble(emptyList()) is PdfAssembler.Result.Invalid)
    }
}
