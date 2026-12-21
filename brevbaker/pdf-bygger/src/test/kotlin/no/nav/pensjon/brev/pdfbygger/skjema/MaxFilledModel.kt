package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.fasterxml.jackson.databind.node.ObjectNode
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.SkjemaField
import no.nav.brev.skjema.SkjemaField.Kind
import no.nav.brev.skjema.SkjemaFields
import no.nav.brev.skjema.SkjemaModell

object MaxFilledModel {
    private const val DEFAULT_LENGTH = 40
    private val json = JsonNodeFactory.instance

    fun create(definition: SkjemaDefinition): JsonNode = objectNode(definition.empty())

    fun model(definition: SkjemaDefinition): SkjemaModell = definition.read(internalObjectMapper(), create(definition))

    private fun objectNode(model: SkjemaFields): ObjectNode =
        json.objectNode().also { node ->
            model.fields().forEach { field ->
                when (field) {
                    is SkjemaField.Group -> node.set(field.name, objectNode(field.fields))
                    is SkjemaField.Repeated -> node.putArray(field.name).also { rows ->
                        repeat(field.capacity + 1) { rows.add(objectNode(field.emptyRow)) }
                    }
                    is SkjemaField.Scalar<*> -> put(node, field.name, field.kind)
                }
            }
        }

    private fun put(node: ObjectNode, name: String, kind: Kind<*>) {
        when (kind) {
            is Kind.Text -> text(kind.maxLength ?: DEFAULT_LENGTH, 1, kind.pattern)?.let { node.put(name, it) }
            is Kind.Multiline -> text(kind.lineLength, kind.lines, kind.pattern)?.let { node.put(name, it) }
            Kind.Number -> node.put(name, 9_999_999)
            Kind.Date -> node.put(name, "2026-12-31")
            Kind.Bool -> node.put(name, true)
            is Kind.Choice -> node.put(name, kind.options.maxBy { it.displayName.length }.value)
        }
    }

    private fun text(lineLength: Int, lines: Int, pattern: SkjemaField.Pattern?): String? =
        listOf('i', '8')
            .map { char -> List(lines) { char.toString().repeat(lineLength) }.joinToString("\n") }
            .firstOrNull { candidate -> pattern?.matches(candidate) ?: true }
}
