package no.nav.pensjon.brev.pdfbygger.skjema

import java.util.Locale

internal object Code128 {
    private const val START_B = 104
    private val stop = listOf(2, 3, 3, 1, 1, 1, 2)
    private val patterns = (
        "212222 222122 222221 121223 121322 131222 122213 122312 132212 221213 221312 231212 112232 122132 122231 " +
            "113222 123122 123221 223211 221132 221231 213212 223112 312131 311222 321122 321221 312212 322112 322211 " +
            "212123 212321 232121 111323 131123 131321 112313 132113 132311 211313 231113 231311 112133 112331 132131 " +
            "113123 113321 133121 313121 211331 231131 213113 213311 213131 311123 311321 331121 312113 312311 332111 " +
            "314111 221411 431111 111224 111422 121124 121421 141122 141221 112214 112412 122114 122411 142112 142211 " +
            "241211 221114 413111 241112 134111 111242 121142 121241 114212 124112 124211 411212 421112 421211 212141 " +
            "214121 412121 111143 111341 131141 114113 114311 411113 411311 113141 114131 311141 411131 211412 211214 211232"
        ).split(' ').map { pattern -> pattern.map { it.digitToInt() } }

    fun svg(data: String, moduleMm: Double, heightMm: Double): String {
        val widths = widths(data)
        val modules = widths.sum()
        val widthMm = "%.3f".format(Locale.ROOT, modules * moduleMm)
        return """<svg xmlns="http://www.w3.org/2000/svg" role="img" aria-label="Strekkode" viewBox="0 0 $modules 1" """ +
            """preserveAspectRatio="none" shape-rendering="crispEdges" width="${widthMm}mm" height="${heightMm}mm">""" +
            """<path d="${path(widths)}"/></svg>"""
    }

    fun widths(data: String): List<Int> {
        val values = data.map { char ->
            require(char.code in 32..126) { "Barcode data contains unsupported characters" }
            char.code - 32
        }
        val checksum = (START_B + values.withIndex().sumOf { (i, value) -> (i + 1) * value }) % 103
        return (listOf(START_B) + values + checksum).flatMap { patterns[it] } + stop
    }

    private fun path(widths: List<Int>): String {
        val bars = StringBuilder()
        var x = 0
        widths.forEachIndexed { i, width ->
            if (i % 2 == 0) bars.append("M${x} 0h${width}v1h-${width}z")
            x += width
        }
        return bars.toString()
    }
}
