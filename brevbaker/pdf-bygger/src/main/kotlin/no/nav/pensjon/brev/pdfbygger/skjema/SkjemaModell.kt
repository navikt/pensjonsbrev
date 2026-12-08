package no.nav.pensjon.brev.pdfbygger.skjema

import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.math.BigDecimal
import java.time.LocalDate

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class MaxLength(val value: Int)

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class MaxLines(val value: Int)

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class MaxLineLength(val value: Int)

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class Pattern(val regex: String, val message: String = "Ugyldig format")

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class Required

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class Readonly

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class Capacity(val value: Int)

interface DisplayName {
    val displayName: String
}

enum class FeltType { TEXT, NUMBER, DATE, BOOLEAN, ENUM, LIST, OBJECT }

data class EnumOption(val value: String, val displayName: String)

data class FeltSpec(
    val path: String,
    val type: FeltType,
    val required: Boolean = false,
    val readonly: Boolean = false,
    val maxLength: Int? = null,
    val maxLines: Int? = null,
    val maxLineLength: Int? = null,
    val pattern: Pattern? = null,
    val capacity: Int? = null,
    val options: List<EnumOption> = emptyList(),
)

class SkjemaModellSpec private constructor(val felter: Map<String, FeltSpec>) {

    fun spec(path: String): FeltSpec? = felter[normaliser(path)]

    fun bladfelter(): List<FeltSpec> = felter.values.filter { it.type != FeltType.OBJECT && it.type != FeltType.LIST }

    companion object {
        private val indeks = Regex("""\[\d+]""")

        fun normaliser(path: String): String = path.replace(indeks, "[]")

        fun fra(klasse: Class<*>): SkjemaModellSpec =
            SkjemaModellSpec(LinkedHashMap<String, FeltSpec>().also { samle(klasse, "", false, it) })

        private fun samle(klasse: Class<*>, prefix: String, arvetReadonly: Boolean, felter: MutableMap<String, FeltSpec>) {
            klasse.declaredFields
                .filterNot { Modifier.isStatic(it.modifiers) || it.isSynthetic }
                .forEach { felt ->
                    val path = prefix + felt.name
                    val readonly = arvetReadonly || felt.isAnnotationPresent(Readonly::class.java)
                    val type = feltType(felt.type)
                    felter[path] = FeltSpec(
                        path = path,
                        type = type,
                        required = felt.isAnnotationPresent(Required::class.java),
                        readonly = readonly,
                        maxLength = felt.getAnnotation(MaxLength::class.java)?.value,
                        maxLines = felt.getAnnotation(MaxLines::class.java)?.value,
                        maxLineLength = felt.getAnnotation(MaxLineLength::class.java)?.value,
                        pattern = felt.getAnnotation(Pattern::class.java),
                        capacity = felt.getAnnotation(Capacity::class.java)?.value,
                        options = if (type == FeltType.ENUM) enumOptions(felt.type) else emptyList(),
                    )
                    when (type) {
                        FeltType.OBJECT -> samle(felt.type, "$path.", readonly, felter)
                        FeltType.LIST -> {
                            require(felt.isAnnotationPresent(Capacity::class.java)) { "Liste $path mangler @Capacity" }
                            samle(listeElement(felt), "$path[].", readonly, felter)
                        }
                        else -> {}
                    }
                }
        }

        private fun feltType(type: Class<*>): FeltType = when {
            type == String::class.java -> FeltType.TEXT
            type == LocalDate::class.java -> FeltType.DATE
            type == java.lang.Boolean::class.java || type == Boolean::class.javaPrimitiveType -> FeltType.BOOLEAN
            type == Integer::class.java || type == Int::class.javaPrimitiveType ||
                type == java.lang.Long::class.java || type == Long::class.javaPrimitiveType ||
                type == BigDecimal::class.java -> FeltType.NUMBER
            type.isEnum -> FeltType.ENUM
            List::class.java.isAssignableFrom(type) -> FeltType.LIST
            else -> FeltType.OBJECT
        }

        private fun listeElement(felt: Field): Class<*> =
            ((felt.genericType as ParameterizedType).actualTypeArguments.single().let { arg ->
                when (arg) {
                    is Class<*> -> arg
                    is java.lang.reflect.WildcardType -> arg.upperBounds.single() as Class<*>
                    else -> error("Ukjent listetype for ${felt.name}")
                }
            })

        private fun enumOptions(type: Class<*>): List<EnumOption> =
            type.enumConstants.map { konstant ->
                val navn = (konstant as Enum<*>).name
                EnumOption(navn, (konstant as? DisplayName)?.displayName ?: navn)
            }
    }
}
