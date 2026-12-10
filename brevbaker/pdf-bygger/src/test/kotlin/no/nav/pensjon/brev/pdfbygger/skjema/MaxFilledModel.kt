package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.fasterxml.jackson.databind.node.ObjectNode

object MaxFilledModel {
    private const val DEFAULT_LENGTH = 40
    private val json = JsonNodeFactory.instance

    fun create(spec: SkjemaModelSpec): JsonNode = objectNode(spec, "")

    private fun objectNode(spec: SkjemaModelSpec, prefix: String): ObjectNode =
        json.objectNode().also { node ->
            spec.fields.values
                .filter { it.path.startsWith(prefix) && it.path.removePrefix(prefix).none { char -> char == '.' || char == '[' } }
                .filterNot { it.readonly }
                .forEach { field ->
                    val name = field.path.removePrefix(prefix)
                    when (field.type) {
                        FieldType.OBJECT -> node.set<JsonNode>(name, objectNode(spec, "${field.path}."))
                        FieldType.LIST -> node.putArray(name).also { rows ->
                            repeat(field.capacity!! + 1) { rows.add(objectNode(spec, "${field.path}[].")) }
                        }
                        FieldType.TEXT -> text(field)?.let { node.put(name, it) }
                        FieldType.NUMBER -> node.put(name, 9_999_999)
                        FieldType.DATE -> node.put(name, "2026-12-31")
                        FieldType.BOOLEAN -> node.put(name, true)
                        FieldType.ENUM -> node.put(name, field.options.maxBy { it.displayName.length }.value)
                    }
                }
        }

    private fun text(field: FieldSpec): String? {
        val length = field.maxLength ?: DEFAULT_LENGTH
        val lineCount = field.maxLines ?: 1
        val perLine = minOf(field.maxLineLength ?: length, (length - (lineCount - 1)) / lineCount)
        return listOf('i', '8')
            .map { char -> List(lineCount) { char.toString().repeat(perLine) }.joinToString("\n") }
            .firstOrNull { candidate -> field.pattern?.let { Regex(it.regex).matches(candidate) } ?: true }
    }
}
