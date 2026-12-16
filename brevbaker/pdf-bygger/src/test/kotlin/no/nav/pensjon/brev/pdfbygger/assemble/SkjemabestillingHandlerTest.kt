package no.nav.pensjon.brev.pdfbygger.assemble

import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjema
import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjemaType
import kotlinx.coroutines.runBlocking
import no.nav.brev.brevbaker.pdfbygger.api.Foersteside
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.brevbaker.pdfbygger.api.Skjemabestilling
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.foersteside.FoerstesideSource
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest.Spraakkode
import no.nav.pensjon.brev.pdfbygger.skjema.PdfResult
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaPdfProducer
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRenderer
import no.nav.pensjon.brev.pdfbygger.skjema.WeasyPrintService
import no.nav.pensjon.brev.pdfbygger.testPdf
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SkjemabestillingHandlerTest {
    private val mapper = internalObjectMapper()
    private val foerstesideRequests = mutableListOf<GenererFoerstesideRequest>()
    private val weasyPrint = object : WeasyPrintService("finnes-ikke") {
        override suspend fun createPdf(html: String) = PdfResult.Ok(testPdf(3, PDRectangle.A3))
    }
    private val handler = SkjemabestillingHandler(
        SkjemaRegistry(listOf(TestSkjemaType)),
        SkjemaPdfProducer(SkjemaRenderer(), weasyPrint),
        FoerstesideSource { foerstesideRequests += it; testPdf(1, PDRectangle.A6) },
        mapper,
    )
    private val foersteside = Foersteside("PEN", "0000", "Brevtittel", "00000000000", "123")

    private fun overWire(value: Any): Any = mapper.readValue(mapper.writeValueAsString(value), Any::class.java)

    private fun test(navn: String) = Skjemabestilling(TestSkjemaType.id, overWire(TestSkjema(navn = navn)))

    private fun pages(prepared: SkjemabestillingHandler.Prepared): List<Pair<Int, Int>> {
        val letter = PDFCompilationResponse.Success(PDFCompilationOutput(testPdf(1, PDRectangle.A5)))
        val result = handler.append(letter, prepared) as PDFCompilationResponse.Success
        return Loader.loadPDF(result.pdfCompilationOutput.bytes).use { document ->
            document.pages.map { it.mediaBox.width.toInt() to it.mediaBox.height.toInt() }
        }
    }

    private fun PDRectangle.size() = width.toInt() to height.toInt()
    private val a4 = PDRectangle.A4.size()

    @Test
    fun `uten skjema og foersteside er det ingenting aa legge til`() = runBlocking {
        assertEquals(SkjemabestillingHandler.Prepared.None, handler.prepare(emptyList(), null, SkjemaSpraak.BOKMAL))
    }

    @Test
    fun `skjema kommer etter brevet og foerstesiden sist, med blank side etter odde deler`() = runBlocking {
        val prepared = handler.prepare(listOf(test("Ola")), foersteside, SkjemaSpraak.NYNORSK)

        assertEquals(listOf("Testskjema nynorsk"), prepared.attachmentTitles)
        assertEquals(
            listOf(PDRectangle.A5.size(), a4, PDRectangle.A3.size(), PDRectangle.A3.size(), PDRectangle.A3.size(), a4, PDRectangle.A6.size(), a4),
            pages(prepared),
        )

        val request = foerstesideRequests.single()
        assertEquals("00000000000", request.bruker.brukerId)
        assertEquals("123", request.arkivsak.arkivsaksnummer)
        assertEquals("0000", request.enhetsnummer)
        assertEquals("Brevtittel", request.overskriftstittel)
        assertEquals(Spraakkode.NN, request.spraakkode)
        assertEquals(listOf("Testskjema nynorsk"), request.dokumentlisteFoersteside)
        assertEquals(GenererFoerstesideRequest.Foerstesidetype.SKJEMA, request.foerstesidetype)
    }

    @Test
    fun `foersteside uten skjema har lokalisert dokumentliste`() = runBlocking {
        val prepared = handler.prepare(emptyList(), foersteside, SkjemaSpraak.ENGELSK)

        assertEquals(emptyList<String>(), prepared.attachmentTitles)
        assertEquals(listOf(PDRectangle.A5.size(), a4, PDRectangle.A6.size(), a4), pages(prepared))
        assertEquals(listOf("See letter for details"), foerstesideRequests.single().dokumentlisteFoersteside)
    }

    @Test
    fun `skjema som ikke stoetter brevets spraak er ugyldig`() = runBlocking {
        val result = handler.prepare(listOf(test("Ola")), null, SkjemaSpraak.ENGELSK)

        assertEquals(
            SkjemabestillingHandler.Prepared.Invalid(listOf(SkjemabestillingHandler.InvalidPart("skjema TEST", "Skjemaet støtter ikke språk ENGELSK"))),
            result,
        )
    }

    @Test
    fun `validerer alle skjema foer noe produseres`() = runBlocking {
        val result = handler.prepare(
            listOf(Skjemabestilling("FINNES_IKKE", emptyMap<String, Any>()), test("altforlangtnavn")),
            foersteside,
            SkjemaSpraak.BOKMAL,
        )

        assertEquals(
            SkjemabestillingHandler.Prepared.Invalid(
                listOf(
                    SkjemabestillingHandler.InvalidPart("skjema FINNES_IKKE", "Ukjent skjema"),
                    SkjemabestillingHandler.InvalidPart("skjema TEST", "Maks 10 tegn", "navn"),
                ),
            ),
            result,
        )
        assertTrue(foerstesideRequests.isEmpty())
    }

    @Test
    fun `ukjente felt avvises i stedet for aa bli stille ignorert`() = runBlocking {
        val result = handler.prepare(listOf(Skjemabestilling("TEST", mapOf("navnn" to "Ola"))), null, SkjemaSpraak.BOKMAL)
        val error = (result as SkjemabestillingHandler.Prepared.Invalid).errors.single()
        assertEquals("navnn", error.path)
        assertEquals("skjema TEST", error.part)
    }

    @Test
    fun `feilmeldinger gjengir ikke innsendte verdier`() = runBlocking {
        val hemmelig = "12345678901"
        val ugyldigeData = mapOf(
            """{"navn":"Ola","perioder":[{"fra":"$hemmelig"}]}""" to "perioder[0].fra",
            """{"navn":"Ola","status":"$hemmelig"}""" to "status",
            """{"navn":["$hemmelig"]}""" to "navn",
        )
        ugyldigeData.forEach { (json, path) ->
            val result = handler.prepare(listOf(Skjemabestilling("TEST", mapper.readValue(json, Any::class.java))), null, SkjemaSpraak.BOKMAL)
            val errors = (result as SkjemabestillingHandler.Prepared.Invalid).errors
            assertFalse(errors.toString().contains(hemmelig), errors.toString())
            assertEquals(path, errors.single().path, errors.toString())
        }
    }
}
