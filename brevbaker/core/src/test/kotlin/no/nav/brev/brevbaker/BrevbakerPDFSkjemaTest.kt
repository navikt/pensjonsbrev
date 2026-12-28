package no.nav.brev.brevbaker

import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.brevbaker.selectors.skjemaTestData.medSkjema
import no.nav.brev.skjema.Leveattest
import no.nav.brev.skjema.Skjemaverdi
import no.nav.pensjon.brev.api.model.maler.AutobrevData
import no.nav.pensjon.brev.api.model.maler.BrevbakerBrevdata
import no.nav.pensjon.brev.template.HasModel
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Letter
import no.nav.pensjon.brev.template.LetterImpl
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

data class SkjemaTestData(val medSkjema: Boolean) : AutobrevData

@TemplateModelHelpers
object SkjemaTestHelpers : HasModel<SkjemaTestData>

class BrevbakerPDFSkjemaTest {
    private class CapturingPDFByggerService : PDFByggerService {
        var v1: PDFRequest? = null
        var v2: LetterPDFRequest? = null

        override suspend fun producePDF(pdfRequest: PDFRequest): PDFCompilationOutput {
            v1 = pdfRequest
            return PDFCompilationOutput(ByteArray(0))
        }

        override suspend fun producePDFV2(pdfRequest: LetterPDFRequest): PDFCompilationOutput {
            v2 = pdfRequest
            return PDFCompilationOutput(ByteArray(0))
        }
    }

    private val template = createTemplate(
        SkjemaTestData::class,
        languages(Bokmal),
        LetterMetadata("Test", LetterMetadata.Distribusjonstype.VIKTIG, LetterMetadata.Brevtype.INFORMASJONSBREV),
    ) {
        title { text(bokmal { +"Tittel på brev" }) }
        outline { paragraph { text(bokmal { +"Innhold" }) } }
        includeSkjema(medSkjema) { _, felles ->
            Leveattest(
                navn = felles.bruker.fornavn,
                foedselsnummer = Skjemaverdi.Foedselsnummer(felles.bruker.foedselsnummer.value),
                adresse = "Testveien 1",
                enhet = null,
            )
        }
    }

    private val forventetSkjema = Leveattest("Test", Skjemaverdi.Foedselsnummer("01019878910"), "Testveien 1", null)

    @Suppress("UNCHECKED_CAST")
    private fun letter(data: SkjemaTestData) = LetterImpl(template, data, Bokmal, FellesFactory.felles) as Letter<BrevbakerBrevdata>

    private fun <T> runBlocking(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return result!!.getOrThrow()
    }

    @Test
    fun `v1 inkluderer skjema med prefill`() {
        val service = CapturingPDFByggerService()
        runBlocking { BrevbakerPDF(service).renderPDF(letter(SkjemaTestData(true))) }

        assertThat(service.v1!!.skjemaer).containsExactly(forventetSkjema)
    }

    @Test
    fun `v2 inkluderer skjema med prefill`() {
        val service = CapturingPDFByggerService()
        runBlocking { BrevbakerPDF(service).renderPDFV2(letter(SkjemaTestData(true))) }

        assertThat(service.v2!!.skjemaer).containsExactly(forventetSkjema)
    }

    @Test
    fun `skjema utelates naar predikatet er usant`() {
        val service = CapturingPDFByggerService()
        runBlocking { BrevbakerPDF(service).renderPDF(letter(SkjemaTestData(false))) }

        assertThat(service.v1!!.skjemaer).isEmpty()
    }

    @Test
    fun `422 fra pdf-bygger gir SkjemabestillingUgyldigException`() {
        val service = CapturingPDFByggerService()
        val feil = runCatching { runBlocking { service.validateResponse(422, {}) { "ugyldig" } } }.exceptionOrNull()

        assertThat(feil).isInstanceOf(SkjemabestillingUgyldigException::class.java)
    }
}
