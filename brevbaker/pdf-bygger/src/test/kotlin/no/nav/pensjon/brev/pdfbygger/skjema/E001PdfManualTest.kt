package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import kotlinx.coroutines.runBlocking
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.pensjon.brev.pdfbygger.PDFCompilationResponse
import no.nav.pensjon.brev.pdfbygger.TestTags
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Definisjon
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Skjema
import no.nav.pensjon.brev.pdfbygger.writeTestPDF
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate

@Tag(TestTags.INTEGRATION_TEST)
class E001PdfManualTest {
    private val mapper = internalObjectMapper()

    @Test
    fun `rendrer E001 med weasyprint`() {
        assumeTrue(System.getenv("WEASYPRINT_CMD") != null, "Krever WEASYPRINT_CMD")
        val prefill = mapper.valueToTree<JsonNode>(
            E001Skjema(
                trygdede = E001Skjema.Trygdede(etternavn = "Agent", fornavn = "Opprett"),
                foedsel = E001Skjema.Foedsel(foedselsdato = LocalDate.of(1961, 2, 23)),
                personnummer = E001Skjema.Personnummer(senderInstitusjon = "23426147394"),
                adresse = E001Skjema.Adresse(adresse = "1kolejowa 6/5 3000 Capital West, 18-500 Kolno, Thailand"),
                journal = E001Skjema.Journal(stoenadstype = "alder", journalnummerSender = "23022751"),
                utfyllendeInstitusjon = E001Skjema.UtfyllendeInstitusjon(
                    betegnelse = "NAV",
                    adresse = "Postboks 4120, 2307 HAMAR",
                    dato = LocalDate.of(2026, 12, 1),
                ),
            ),
        )
        val renderer = SkjemaRenderer()
        Visning.entries.forEach { visning ->
            Path.of("build", "test_html").also { Files.createDirectories(it) }
                .resolve("E001-${visning.name.lowercase()}.html").toFile().writeText(renderer.render(E001Definisjon, prefill, visning))
        }
        val resultat = runBlocking { WeasyPrintService().lagPdf(renderer.render(E001Definisjon, prefill, Visning.DISPLAY)) }
        assertTrue(resultat is PDFCompilationResponse.Success, resultat.toString())
        writeTestPDF("E001", (resultat as PDFCompilationResponse.Success).pdfCompilationOutput.bytes)
    }
}
