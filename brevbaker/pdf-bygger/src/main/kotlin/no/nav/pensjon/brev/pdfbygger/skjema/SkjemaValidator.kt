package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import java.math.BigDecimal

data class ValidationError(val path: String, val message: String)

object SkjemaValues {
    private val segment = Regex("""([^.\[\]]+)(?:\[(\d+)])?""")

    fun get(model: JsonNode, path: String): JsonNode? =
        path.split('.').fold(model as JsonNode?) { node, part ->
            val match = segment.matchEntire(part) ?: return null
            val next = node?.get(match.groupValues[1])
            val index = match.groupValues[2]
            if (index.isEmpty()) next else next?.get(index.toInt())
        }?.takeUnless { it.isNull || it.isMissingNode }

    fun text(model: JsonNode, path: String): String? = get(model, path)?.asText()?.takeIf { it.isNotEmpty() }

    fun count(model: JsonNode, path: String): Int = get(model, path)?.size() ?: 0

    fun number(text: String): BigDecimal? =
        text.toBigDecimalOrNull()?.takeIf { it.precision() - it.scale() <= MAX_INTEGER_DIGITS && it.scale() <= MAX_FRACTION_DIGITS }

    private const val MAX_INTEGER_DIGITS = 18
    private const val MAX_FRACTION_DIGITS = 10
}

object SkjemaValidator {

    fun validate(spec: SkjemaModelSpec, model: JsonNode): List<ValidationError> =
        concretePaths(spec, model).flatMap { (path, field) -> validateField(field, path, model) }

    private fun concretePaths(spec: SkjemaModelSpec, model: JsonNode): List<Pair<String, FieldSpec>> =
        spec.leafFields().flatMap { field -> expand(field.path, model).map { it to field } }

    private fun expand(template: String, model: JsonNode): List<String> {
        val i = template.indexOf("[]")
        if (i < 0) return listOf(template)
        val list = template.substring(0, i)
        return (0 until SkjemaValues.count(model, list)).flatMap { n ->
            expand(template.replaceFirst("[]", "[$n]"), model)
        }
    }

    private fun validateField(field: FieldSpec, path: String, model: JsonNode): List<ValidationError> {
        val value = SkjemaValues.get(model, path)
        val text = value?.asText()?.takeIf { it.isNotEmpty() }
        val errors = mutableListOf<String>()

        if (field.readonly) {
            if (text != null && !(field.type == FieldType.BOOLEAN && value.asBoolean().not())) {
                errors += "Feltet skal ikke fylles ut av Nav"
            }
            return errors.map { ValidationError(path, it) }
        }
        if (field.required && (text == null || (field.type == FieldType.BOOLEAN && !value.asBoolean()))) {
            errors += "Feltet er påkrevd"
        }
        if (text != null) {
            field.maxLength?.takeIf { text.length > it }?.let { errors += "Maks $it tegn" }
            field.maxLines?.takeIf { text.lines().size > it }?.let { errors += "Maks $it linjer" }
            field.maxLineLength?.takeIf { max -> text.lines().any { it.length > max } }?.let { errors += "Maks $it tegn per linje" }
            field.pattern?.takeIf { !Regex(it.regex).matches(text) }?.let { errors += it.message }
            if (field.type == FieldType.NUMBER && SkjemaValues.number(text) == null) {
                errors += "Ugyldig tall"
            }
            if (field.type == FieldType.ENUM && field.options.none { it.value == text }) {
                errors += "Ugyldig valg"
            }
        }
        return errors.map { ValidationError(path, it) }
    }
}
