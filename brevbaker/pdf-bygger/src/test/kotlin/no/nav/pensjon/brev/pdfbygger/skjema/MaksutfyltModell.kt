package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.fasterxml.jackson.databind.node.ObjectNode

object MaksutfyltModell {
    private const val STANDARD_LENGDE = 40
    private val json = JsonNodeFactory.instance

    fun lag(spec: SkjemaModellSpec): JsonNode = objekt(spec, "")

    private fun objekt(spec: SkjemaModellSpec, prefix: String): ObjectNode =
        json.objectNode().also { node ->
            spec.felter.values
                .filter { it.path.startsWith(prefix) && it.path.removePrefix(prefix).none { tegn -> tegn == '.' || tegn == '[' } }
                .filterNot { it.readonly }
                .forEach { felt ->
                    val navn = felt.path.removePrefix(prefix)
                    when (felt.type) {
                        FeltType.OBJECT -> node.set<JsonNode>(navn, objekt(spec, "${felt.path}."))
                        FeltType.LIST -> node.putArray(navn).also { rader ->
                            repeat(felt.capacity!! + 1) { rader.add(objekt(spec, "${felt.path}[].")) }
                        }
                        FeltType.TEXT -> tekst(felt)?.let { node.put(navn, it) }
                        FeltType.NUMBER -> node.put(navn, 9_999_999)
                        FeltType.DATE -> node.put(navn, "2026-12-31")
                        FeltType.BOOLEAN -> node.put(navn, true)
                        FeltType.ENUM -> node.put(navn, felt.options.maxBy { it.displayName.length }.value)
                    }
                }
        }

    private fun tekst(felt: FeltSpec): String? {
        val lengde = felt.maxLength ?: STANDARD_LENGDE
        val linjer = felt.maxLines ?: 1
        val perLinje = minOf(felt.maxLineLength ?: lengde, (lengde - (linjer - 1)) / linjer)
        return listOf('W', '8')
            .map { tegn -> List(linjer) { tegn.toString().repeat(perLinje) }.joinToString("\n") }
            .firstOrNull { kandidat -> felt.pattern?.let { Regex(it.regex).matches(kandidat) } ?: true }
    }
}
