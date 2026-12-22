package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.brevbaker.serialization.skjematyper
import no.nav.brev.skjema.Skjema
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

class SkjemasiderTest {
    @Test
    fun `alle skjemaer har side og eksempel`() {
        assertEquals(Skjema::class.sealedSubclasses.toSet(), skjematyper.values.toSet())
        assertEquals(skjematyper.keys.sorted(), skjemasider.map { it.type }.sorted())
        assertEquals(skjematyper.keys, skjemaeksempler.map { it.side.type }.toSet())
    }

    @Test
    fun `skriver selvstendige html-filer for alle eksempler`() {
        val mappe = Path.of("build", "test_html", "skjema").createDirectories()
        val tomme = skjemasider.map { Skjemaeksempel("${it.type}_tomt", it, emptyMap()) }

        (skjemaeksempler + tomme).forEach { eksempel ->
            Visningsmodus.entries.forEach { modus ->
                val html = Skjemarenderer.render(eksempel.side, eksempel.verdier, eksempel.spraak, modus)
                assertFalse(html.contains("src=") || html.contains("href="), "${eksempel.navn} skal være selvstendig")
                mappe.resolve("${eksempel.navn}_${modus.name.lowercase()}.html").writeText(html)
            }
        }
    }
}
