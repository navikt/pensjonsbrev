package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.Skjematype
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

class SkjemamalerTest {
    @Test
    fun `alle skjemaer har mal og eksempel`() {
        val typer = Skjematype.entries.map { it.name }.toSet()
        assertEquals(typer, skjemamaler.map { it.type }.toSet())
        assertEquals(typer, skjemaeksempler.map { it.mal.type }.toSet())
    }

    @Test
    fun `alle skjemaer har tittel paa akkurat spraakene de stoetter`() {
        skjemamaler.forEach { mal ->
            assertFalse(mal.stoettedeSpraak.isEmpty(), mal.type)
            assertEquals(mal.stoettedeSpraak, mal.titler.keys, mal.type)
        }
    }

    @Test
    fun `skriver selvstendige html-filer for alle eksempler`() {
        val mappe = Path.of("build", "test_html", "skjema").createDirectories()
        val tomme = skjemamaler.map { Skjemaeksempel("${it.type}_tomt", it, emptyMap()) }

        (skjemaeksempler + tomme).forEach { eksempel ->
            Visningsmodus.entries.forEach { modus ->
                val html = Skjemarenderer.render(eksempel.mal, eksempel.verdier, eksempel.spraak, modus)
                assertFalse(html.contains("src=") || html.contains("href="), "${eksempel.navn} skal være selvstendig")
                mappe.resolve("${eksempel.navn}_${modus.name.lowercase()}.html").writeText(html)
            }
        }
    }
}
