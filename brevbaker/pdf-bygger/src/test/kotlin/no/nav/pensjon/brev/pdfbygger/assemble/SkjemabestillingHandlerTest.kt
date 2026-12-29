package no.nav.pensjon.brev.pdfbygger.assemble

import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjema
import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjemaType
import kotlinx.coroutines.runBlocking
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.brevbaker.pdfbygger.api.Skjemabestilling
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.skjema.PdfResult
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaPdfProducer
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.render.SkjemaRenderer
import no.nav.pensjon.brev.pdfbygger.skjema.WeasyPrintService
import no.nav.pensjon.brev.pdfbygger.testPdf
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class SkjemabestillingHandlerTest {
    private val mapper = internalObjectMapper()
    private val weasyPrint = object : WeasyPrintService("finnes-ikke") {
        override suspend fun createPdf(html: String) = PdfResult.Ok(testPdf(3, PDRectangle.A3))
    }
    private val handler = SkjemabestillingHandler(
        SkjemaRegistry(listOf(TestSkjemaType)),
        SkjemaPdfProducer(SkjemaRenderer(), weasyPrint),
        mapper,
    )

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
    fun `uten skjema er det ingenting aa legge til`() = runBlocking {
        assertEquals(SkjemabestillingHandler.Prepared.None, handler.prepare(emptyList(), SkjemaSpraak.BOKMAL))
    }

    @Test
    fun `skjema kommer etter brevet, med blank side etter odde deler`() = runBlocking {
        val prepared = handler.prepare(listOf(test("Ola")), SkjemaSpraak.NYNORSK)

        assertEquals(listOf("Testskjema nynorsk"), prepared.attachmentTitles)
        assertEquals(
            listOf(PDRectangle.A5.size(), a4, PDRectangle.A3.size(), PDRectangle.A3.size(), PDRectangle.A3.size(), a4),
            pages(prepared),
        )
    }

    @Test
    fun `skjema som ikke stoetter brevets spraak er ugyldig`() = runBlocking {
        val result = handler.prepare(listOf(test("Ola")), SkjemaSpraak.ENGELSK)

        assertEquals(
            SkjemabestillingHandler.Prepared.Invalid(listOf(SkjemabestillingHandler.InvalidPart("skjema TEST", "Skjemaet støtter ikke språk ENGELSK"))),
            result,
        )
    }

    @Test
    fun `validerer alle skjema foer noe produseres`() = runBlocking {
        val result = handler.prepare(
            listOf(Skjemabestilling("FINNES_IKKE", emptyMap<String, Any>()), test("altforlangtnavn")),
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
    }

    @Test
    fun `ukjente felt avvises i stedet for aa bli stille ignorert`() = runBlocking {
        val result = handler.prepare(listOf(Skjemabestilling("TEST", mapOf("navnn" to "Ola"))), SkjemaSpraak.BOKMAL)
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
            val result = handler.prepare(listOf(Skjemabestilling("TEST", mapper.readValue(json, Any::class.java))), SkjemaSpraak.BOKMAL)
            val errors = (result as SkjemabestillingHandler.Prepared.Invalid).errors
            assertFalse(errors.toString().contains(hemmelig), errors.toString())
            assertEquals(path, errors.single().path, errors.toString())
        }
    }

    @Test
    fun `for mange skjema avvises`() = runBlocking {
        val prepared = handler.prepare(List(11) { test("Ola") }, SkjemaSpraak.BOKMAL)
        assertEquals(SkjemabestillingHandler.Prepared.Invalid(listOf(SkjemabestillingHandler.InvalidPart("skjemabestilling", "Maks 10 skjemaer per brev"))), prepared)
    }
}
