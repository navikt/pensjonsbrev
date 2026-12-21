package no.nav.pensjon.brev.pdfbygger.skjema.render

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class Code128Test {
    private val stopp = "2331112"

    private fun symboler(data: String): List<String> {
        val bredder = Code128.widths(data).joinToString("")
        assertTrue(bredder.endsWith(stopp))
        return bredder.removeSuffix(stopp).chunked(6)
    }

    private val tegnFraSymbol: Map<String, Int> =
        (32..126).associate { kode -> symboler(kode.toChar().toString())[1] to kode - 32 }

    @Test
    fun `symboler fra spesifikasjonen`() {
        assertEquals(listOf("211214", "212222"), symboler(" ").take(2))
        assertEquals("111323", symboler("A")[1])
        assertEquals("121124", symboler("a")[1])
    }

    @Test
    fun `alle tegn har unike symboler paa 11 moduler med partall strekbredde`() {
        assertEquals(95, tegnFraSymbol.size)
        tegnFraSymbol.keys.forEach { symbol ->
            val bredder = symbol.map { it.digitToInt() }
            assertEquals(11, bredder.sum(), symbol)
            assertEquals(0, (bredder[0] + bredder[2] + bredder[4]) % 2, symbol)
        }
    }

    @Test
    fun `kan dekodes tilbake med gyldig kontrollsiffer`() {
        val data = "IY_05_410123456789014815"
        val symboler = symboler(data)
        assertEquals("211214", symboler.first())

        val verdier = symboler.drop(1).dropLast(1).map { tegnFraSymbol.getValue(it) }
        assertEquals(data, verdier.map { (it + 32).toChar() }.joinToString(""))

        val kontroll = (104 + verdier.withIndex().sumOf { (i, verdi) -> (i + 1) * verdi }) % 103
        assertEquals(kontroll, tegnFraSymbol.getValue(symboler.last()))
        assertEquals(11 * (data.length + 2) + 13, Code128.modules(data))
    }

    @Test
    fun `leveattest-strekkode er uendret`() {
        assertEquals(
            "211214231311312113111224123122213212111224221231123221123122123122123122123122123122123122123122123122" +
                "123122123122123122123122123122123122123122123122112313" + stopp,
            Code128.widths("IY_05_410000000000000000").joinToString(""),
        )
    }

    @Test
    fun `path tegner bare strekene`() {
        val bredder = Code128.widths("A")
        var x = 0
        val forventet = buildString {
            bredder.forEachIndexed { i, bredde ->
                if (i % 2 == 0) append("M${x} 0h${bredde}v1h-${bredde}z")
                x += bredde
            }
        }
        assertEquals(forventet, Code128.path("A"))
        assertEquals(bredder.size / 2 + 1, Code128.path("A").split("M").size - 1)
    }

    @Test
    fun `tegn utenfor ascii avvises`() {
        assertThrows<SkjemaRenderException> { Code128.widths("æ") }
        assertThrows<SkjemaRenderException> { Code128.widths("\n") }
    }
}
