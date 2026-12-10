package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.Capacity
import no.nav.brev.skjema.DisplayName
import no.nav.brev.skjema.MaxLength
import no.nav.brev.skjema.MaxLineLength
import no.nav.brev.skjema.MaxLines
import no.nav.brev.skjema.Pattern
import no.nav.brev.skjema.Readonly
import no.nav.brev.skjema.Required
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.math.BigDecimal
import java.time.LocalDate

enum class FieldType { TEXT, NUMBER, DATE, BOOLEAN, ENUM, LIST, OBJECT }

data class EnumOption(val value: String, val displayName: String)

data class FieldSpec(
    val path: String,
    val type: FieldType,
    val required: Boolean = false,
    val readonly: Boolean = false,
    val maxLength: Int? = null,
    val maxLines: Int? = null,
    val maxLineLength: Int? = null,
    val pattern: Pattern? = null,
    val capacity: Int? = null,
    val options: List<EnumOption> = emptyList(),
)

class SkjemaModelSpec private constructor(val fields: Map<String, FieldSpec>) {

    fun spec(path: String): FieldSpec? = fields[normalize(path)]

    fun leafFields(): List<FieldSpec> = fields.values.filter { it.type != FieldType.OBJECT && it.type != FieldType.LIST }

    companion object {
        private val index = Regex("""\[\d+]""")

        fun normalize(path: String): String = path.replace(index, "[]")

        fun from(clazz: Class<*>): SkjemaModelSpec =
            SkjemaModelSpec(LinkedHashMap<String, FieldSpec>().also { collect(clazz, "", false, it) })

        private fun collect(clazz: Class<*>, prefix: String, inheritedReadonly: Boolean, fields: MutableMap<String, FieldSpec>) {
            clazz.declaredFields
                .filterNot { Modifier.isStatic(it.modifiers) || it.isSynthetic }
                .forEach { field ->
                    val path = prefix + field.name
                    val readonly = inheritedReadonly || field.isAnnotationPresent(Readonly::class.java)
                    val type = fieldType(field.type)
                    fields[path] = FieldSpec(
                        path = path,
                        type = type,
                        required = field.isAnnotationPresent(Required::class.java),
                        readonly = readonly,
                        maxLength = field.getAnnotation(MaxLength::class.java)?.value,
                        maxLines = field.getAnnotation(MaxLines::class.java)?.value,
                        maxLineLength = field.getAnnotation(MaxLineLength::class.java)?.value,
                        pattern = field.getAnnotation(Pattern::class.java),
                        capacity = field.getAnnotation(Capacity::class.java)?.value,
                        options = if (type == FieldType.ENUM) enumOptions(field.type) else emptyList(),
                    )
                    when (type) {
                        FieldType.OBJECT -> collect(field.type, "$path.", readonly, fields)
                        FieldType.LIST -> {
                            require(field.isAnnotationPresent(Capacity::class.java)) { "Liste $path mangler @Capacity" }
                            collect(listElement(field), "$path[].", readonly, fields)
                        }
                        else -> {}
                    }
                }
        }

        private fun fieldType(type: Class<*>): FieldType = when {
            type == String::class.java -> FieldType.TEXT
            type == LocalDate::class.java -> FieldType.DATE
            type == java.lang.Boolean::class.java || type == Boolean::class.javaPrimitiveType -> FieldType.BOOLEAN
            type == Integer::class.java || type == Int::class.javaPrimitiveType ||
                type == java.lang.Long::class.java || type == Long::class.javaPrimitiveType ||
                type == BigDecimal::class.java -> FieldType.NUMBER
            type.isEnum -> FieldType.ENUM
            List::class.java.isAssignableFrom(type) -> FieldType.LIST
            else -> FieldType.OBJECT
        }

        private fun listElement(field: Field): Class<*> =
            ((field.genericType as ParameterizedType).actualTypeArguments.single().let { arg ->
                when (arg) {
                    is Class<*> -> arg
                    is java.lang.reflect.WildcardType -> arg.upperBounds.single() as Class<*>
                    else -> error("Ukjent listetype for ${field.name}")
                }
            })

        private fun enumOptions(type: Class<*>): List<EnumOption> =
            type.enumConstants.map { constant ->
                val name = (constant as Enum<*>).name
                EnumOption(name, (constant as? DisplayName)?.displayName ?: name)
            }
    }
}
