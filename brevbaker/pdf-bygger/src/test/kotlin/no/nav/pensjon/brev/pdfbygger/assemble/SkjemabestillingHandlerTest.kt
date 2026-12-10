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
import no.nav.pensjon.brev.pdfbygger.skjema.TestSkjemaDefinition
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
        override suspend fun createPdf(html: String) =
            PdfResult.Ok(testPdf(2, PDRectangle.A4))
    }
    private val registry = SkjemaRegistry(listOf(TestSkjemaDefinition))
    private val handler = SkjemabestillingHandler(
        PdfAssembler(registry, SkjemaPdfProducer(SkjemaRenderer(), weasyPrint), FoerstesideSource { foerstesideRequests += it; testPdf(1, PDRectangle.A4) }, mapper),
        registry,
        mapper,
    )
    private val sak = SkjemabestillingHandler.Sak("00000000000", "123", Spraakkode.NN)

    private fun forwarded(bestilling: Skjemabestilling): String = mapper.writeValueAsString(bestilling)

    private fun bestilling(navn: String) = Skjemabestilling(
        foersteside = Skjemabestilling.Foersteside("PEN", "0000", "Testskjema"),
        skjemaer = listOf(Skjemabestilling.Skjema("TEST", mapOf("navn" to navn))),
    )

    @Test
    fun `uten bestilling er det ingenting aa legge til`() = runBlocking {
        assertEquals(SkjemabestillingHandler.Prepared.None, handler.prepare(null, sak))
        assertEquals(SkjemabestillingHandler.Prepared.None, handler.prepare(forwarded(Skjemabestilling()), sak))
    }

    @Test
    fun `gyldig bestilling gir vedleggstitler og legger til foersteside og skjema etter brevet`() = runBlocking {
        val prepared = handler.prepare(forwarded(bestilling("Ola")), sak)

        assertEquals(listOf("Testskjema"), prepared.attachmentTitles)
        val letter = PDFCompilationResponse.Success(PDFCompilationOutput(testPdf(1, PDRectangle.A4)))
        val result = handler.append(letter, prepared)

        assertTrue(result is PDFCompilationResponse.Success, result.toString())
        val pages = Loader.loadPDF((result as PDFCompilationResponse.Success).pdfCompilationOutput.bytes).use { it.numberOfPages }
        assertEquals(6, pages)
        val foersteside = foerstesideRequests.single()
        assertEquals("00000000000", foersteside.bruker.brukerId)
        assertEquals("123", foersteside.arkivsak.arkivsaksnummer)
        assertEquals(Spraakkode.NN, foersteside.spraakkode)
    }

    @Test
    fun `ugyldig skjemadata gir feil per del`() = runBlocking {
        assertEquals(
            SkjemabestillingHandler.Prepared.Invalid(listOf(SkjemabestillingHandler.InvalidPart("skjema TEST", "Maks 10 tegn", "navn"))),
            handler.prepare(forwarded(bestilling("altforlangtnavn")), sak),
        )
    }

    @Test
    fun `bestilling som ikke foelger kontrakten er ugyldig`() = runBlocking {
        listOf("""{"skjemaer":"tull"}""", "ikke json", """{"skjemaer":[]} ekstra""").forEach {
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
            """{"skjemaer":[{"id":"TEST","data":{"navn":"Ola"}}], $hemmelig}""" to null,
            """{"skjemaer":"$hemmelig"}""" to "skjemaer",
        )
        ugyldigeBestillinger.forEach { (json, path) ->
            val errors = (handler.prepare(json, sak) as SkjemabestillingHandler.Prepared.Invalid).errors
            assertFalse(errors.toString().contains(hemmelig), errors.toString())
            assertEquals(path, errors.single().path, errors.toString())
        }
    }
}
