package no.nav.pensjon.brev.pdfbygger.assemble

import kotlinx.coroutines.runBlocking
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.Skjemabestilling
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.foersteside.FoerstesideSource
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest.Spraakkode
import no.nav.pensjon.brev.pdfbygger.skjema.PdfResult
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaPdfProducer
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRenderer
import no.nav.pensjon.brev.pdfbygger.skjema.TestSkjema
import no.nav.pensjon.brev.pdfbygger.skjema.TestSkjemaDefinition
import no.nav.pensjon.brev.pdfbygger.skjema.TestSkjemaType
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
        SkjemaRegistry(listOf(TestSkjemaDefinition)),
        SkjemaPdfProducer(SkjemaRenderer(), weasyPrint),
        FoerstesideSource { foerstesideRequests += it; testPdf(1, PDRectangle.A6) },
        mapper,
    )
    private val sak = SkjemabestillingHandler.Sak("00000000000", "123", Spraakkode.NN)

    private fun overWire(value: Any): Any = mapper.readValue(mapper.writeValueAsString(value), Any::class.java)

    private fun bestilling(vararg skjemaer: Skjemabestilling.Skjema) = Skjemabestilling(
        foersteside = Skjemabestilling.Foersteside("PEN", "0000", "Testskjema"),
        skjemaer = skjemaer.toList(),
    )

    private fun test(navn: String) = Skjemabestilling.Skjema.av(TestSkjemaType, TestSkjema(navn = navn))

    @Test
    fun `uten bestilling er det ingenting aa legge til`() = runBlocking {
        assertEquals(SkjemabestillingHandler.Prepared.None, handler.prepare(null, sak))
        assertEquals(SkjemabestillingHandler.Prepared.None, handler.prepare(overWire(Skjemabestilling()), sak))
    }

    @Test
    fun `skjema-id hentes fra skjematypen`() {
        assertEquals("TEST", test("Ola").id)
    }

    @Test
    fun `gyldig bestilling legger til foersteside og skjema i rekkefoelge med blank side etter odde deler`() = runBlocking {
        val prepared = handler.prepare(overWire(bestilling(test("Ola"))), sak)

        assertEquals(listOf("Testskjema"), prepared.attachmentTitles)
        val letter = PDFCompilationResponse.Success(PDFCompilationOutput(testPdf(1, PDRectangle.A5)))
        val result = handler.append(letter, prepared) as PDFCompilationResponse.Success
        val pages = Loader.loadPDF(result.pdfCompilationOutput.bytes).use { document ->
            document.pages.map { it.mediaBox.width.toInt() to it.mediaBox.height.toInt() }
        }
        fun PDRectangle.size() = width.toInt() to height.toInt()
        val a4 = PDRectangle.A4.size()
        assertEquals(
            listOf(PDRectangle.A5.size(), a4, PDRectangle.A6.size(), a4, PDRectangle.A3.size(), PDRectangle.A3.size(), PDRectangle.A3.size(), a4),
            pages,
        )

        val foersteside = foerstesideRequests.single()
        assertEquals("00000000000", foersteside.bruker.brukerId)
        assertEquals("123", foersteside.arkivsak.arkivsaksnummer)
        assertEquals(Spraakkode.NN, foersteside.spraakkode)
        assertEquals(listOf("Testskjema"), foersteside.dokumentlisteFoersteside)
        assertEquals(GenererFoerstesideRequest.Foerstesidetype.SKJEMA, foersteside.foerstesidetype)
    }

    @Test
    fun `validerer alle skjema foer noe produseres`() = runBlocking {
        val result = handler.prepare(
            overWire(bestilling(Skjemabestilling.Skjema("FINNES_IKKE", emptyMap<String, Any>()), test("altforlangtnavn"))),
            sak,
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
        val result = handler.prepare(mapOf("skjemaer" to listOf(mapOf("id" to "TEST", "data" to mapOf("navnn" to "Ola")))), sak)
        val error = (result as SkjemabestillingHandler.Prepared.Invalid).errors.single()
        assertEquals("navnn", error.path)
        assertEquals("skjema TEST", error.part)
    }

    @Test
    fun `bestilling som ikke foelger kontrakten er ugyldig`() = runBlocking {
        listOf<Any>(mapOf("skjemaer" to "tull"), "ikke et objekt", mapOf("ukjent" to true)).forEach {
            val result = handler.prepare(it, sak)
            assertTrue(result is SkjemabestillingHandler.Prepared.Invalid, "$it: $result")
        }
    }

    @Test
    fun `feilmeldinger gjengir ikke innsendte verdier`() = runBlocking {
        val hemmelig = "12345678901"
        val ugyldigeBestillinger = mapOf(
            """{"skjemaer":[{"id":"TEST","data":{"navn":"Ola","perioder":[{"fra":"$hemmelig"}]}}]}""" to "perioder[0].fra",
            """{"skjemaer":[{"id":"TEST","data":{"navn":"Ola","status":"$hemmelig"}}]}""" to "status",
            """{"skjemaer":[{"id":"TEST","data":{"navn":["$hemmelig"]}}]}""" to "navn",
            """{"skjemaer":"$hemmelig"}""" to "skjemaer",
        )
        ugyldigeBestillinger.forEach { (json, path) ->
            val errors = (handler.prepare(mapper.readValue(json, Any::class.java), sak) as SkjemabestillingHandler.Prepared.Invalid).errors
            assertFalse(errors.toString().contains(hemmelig), errors.toString())
            assertEquals(path, errors.single().path, errors.toString())
        }
    }
}
