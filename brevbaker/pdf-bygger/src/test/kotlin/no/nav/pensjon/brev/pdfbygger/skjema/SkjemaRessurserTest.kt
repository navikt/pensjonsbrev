package no.nav.pensjon.brev.pdfbygger.skjema

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.readText

class SkjemaRessurserTest {
    private val include = Regex("""<skjema-include\s+src="[A-Za-z0-9_-]+\.html"\s*/>""")
    private val forbudt = Regex(
        """url\(|\bsrc\s*=|\bhref\s*=|\bxlink:|data:|@import|@font-face|<(img|link|object|iframe|embed|image|use|script|style|svg|picture|source|video|audio|base|meta|form)\b""",
        RegexOption.IGNORE_CASE,
    )

    @Test
    fun `skjemamaler er selvstendige og henter ingen ressurser`() {
        val roots = SkjemaRessurserTest::class.java.classLoader.getResources("skjema").toList().map { Path.of(it.toURI()) }
        val filer = roots.flatMap { root -> Files.walk(root).use { paths -> paths.filter { it.extension in setOf("html", "css") }.toList() } }
        assertTrue(filer.any { it.endsWith("LEVEATTEST/side1.html") }, "$roots")
        val treff = filer.flatMap { fil ->
            forbudt.findAll(include.replace(fil.readText(), "")).map { "$fil: ${it.value}" }.toList()
        }
        assertEquals(emptyList<String>(), treff)
    }
}
