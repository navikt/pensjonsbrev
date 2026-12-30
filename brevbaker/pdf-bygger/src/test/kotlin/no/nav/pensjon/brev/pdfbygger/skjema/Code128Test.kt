package no.nav.pensjon.brev.pdfbygger.skjema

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
        val data = "IY_05_410123456789010000"
        val symboler = symboler(data)
        assertEquals("211214", symboler.first())

        val verdier = symboler.drop(1).dropLast(1).map { tegnFraSymbol.getValue(it) }
        assertEquals(data, verdier.map { (it + 32).toChar() }.joinToString(""))

        val kontroll = (104 + verdier.withIndex().sumOf { (i, verdi) -> (i + 1) * verdi }) % 103
        assertEquals(kontroll, tegnFraSymbol.getValue(symboler.last()))
        assertEquals(11 * (data.length + 2) + 13, Code128.widths(data).sum())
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
    fun `strekkode med alle sifre er uendret`() {
        assertEquals(
            "211214123122123221223211221132221231213212223112312131311222321122241112" + stopp,
            Code128.widths("0123456789").joinToString(""),
        )
    }

    @Test
    fun `svg tegner bare strekene i riktig bredde`() {
        val svg = Code128.svg("A", moduleMm = 0.5, heightMm = 6.7)
        val bredder = Code128.widths("A")
        assertEquals(bredder.size / 2 + 1, svg.substringAfter("<path").count { it == 'M' })
        assertTrue(svg.contains("""width="${bredder.sum() * 0.5}00mm" height="6.7mm""""), svg)
    }

    @Test
    fun `tegn utenfor ascii avvises`() {
        assertThrows<IllegalArgumentException> { Code128.widths("æ") }
        assertThrows<IllegalArgumentException> { Code128.widths("\n") }
    }

    @Test
    fun `code128 gir riktige moduler med kontrollsiffer`() {
        val widths = Code128.widths("0000000000000000")
        assertEquals(listOf(2, 1, 1, 2, 1, 4), widths.take(6))
        assertEquals(listOf(2, 3, 3, 1, 1, 1, 2), widths.takeLast(7))
        assertEquals(11 * 18 + 13, widths.sum())
        assertThrows<IllegalArgumentException> { Code128.widths("æ") }
    }
}
