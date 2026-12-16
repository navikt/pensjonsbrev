package no.nav.brev.brevbaker

import no.nav.brev.brevbaker.pdfbygger.api.Foersteside
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput
import no.nav.brev.brevbaker.pdfbygger.api.Skjemabestilling
import no.nav.brev.brevbaker.selectors.skjemaTestData.foersteside
import no.nav.brev.brevbaker.selectors.skjemaTestData.medSkjema
import no.nav.brev.skjema.LeveattestSkjema
import no.nav.brev.skjema.Skjemakatalog
import no.nav.pensjon.brev.template.Letter
import no.nav.pensjon.brev.template.LetterImpl
import no.nav.pensjon.brev.api.model.maler.AutobrevData
import no.nav.pensjon.brev.api.model.maler.BrevbakerBrevdata
import no.nav.pensjon.brev.api.model.maler.FoerstesideData
import no.nav.pensjon.brev.template.Foerstesidetema
import no.nav.pensjon.brev.template.HasModel
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

data class SkjemaTestData(val medSkjema: Boolean, val foersteside: FoerstesideData?) : AutobrevData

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
        includeSkjema(Skjemakatalog.LEVEATTEST, medSkjema) { _, felles ->
            LeveattestSkjema(LeveattestSkjema.Pensjonist(navn = felles.bruker.fornavn, foedselsnummer = felles.bruker.foedselsnummer.value))
        }
        includeFoerstesideIfNotNull(Foerstesidetema.PEN, foersteside)
    }

    private val felles = FellesFactory.felles
    private val forventetSkjema = Skjemabestilling(
        "LEVEATTEST",
        LeveattestSkjema(LeveattestSkjema.Pensjonist(navn = "Test", foedselsnummer = "01019878910")),
    )

    @Suppress("UNCHECKED_CAST")
    private fun letter(data: SkjemaTestData) = LetterImpl(template, data, Bokmal, felles) as Letter<BrevbakerBrevdata>

    private fun <T> runBlocking(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return result!!.getOrThrow()
    }

    @Test
    fun `v1 inkluderer skjema med prefill og foersteside naar data er satt`() {
        val service = CapturingPDFByggerService()
        runBlocking { BrevbakerPDF(service).renderPDF(letter(SkjemaTestData(true, FoerstesideData("4817")))) }

        assertThat(service.v1!!.skjemaer).containsExactly(forventetSkjema)
        assertThat(service.v1!!.foersteside).isEqualTo(
            Foersteside(tema = "PEN", enhetsnummer = "4817", tittel = "Tittel på brev", brukerId = "01019878910", saksnummer = felles.saksnummer)
        )
    }

    @Test
    fun `v2 inkluderer skjema med prefill og foersteside naar data er satt`() {
        val service = CapturingPDFByggerService()
        runBlocking { BrevbakerPDF(service).renderPDFV2(letter(SkjemaTestData(true, FoerstesideData("4817")))) }

        assertThat(service.v2!!.skjemaer).containsExactly(forventetSkjema)
        assertThat(service.v2!!.foersteside?.tittel).isEqualTo("Tittel på brev")
        assertThat(service.v2!!.foersteside?.enhetsnummer).isEqualTo("4817")
    }

    @Test
    fun `utelater skjema naar predikat er usant og foersteside naar data mangler`() {
        val service = CapturingPDFByggerService()
        runBlocking { BrevbakerPDF(service).renderPDF(letter(SkjemaTestData(false, null))) }

        assertThat(service.v1!!.skjemaer).isEmpty()
        assertThat(service.v1!!.foersteside).isNull()
    }
}
