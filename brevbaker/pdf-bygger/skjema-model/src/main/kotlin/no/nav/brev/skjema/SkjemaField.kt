package no.nav.brev.skjema

import java.math.BigDecimal
import java.time.LocalDate

sealed interface SkjemaField {
    val name: String

    data class Scalar<T : Any>(
        override val name: String,
        val required: Boolean,
        val kind: Kind<T>,
        val value: T?,
    ) : SkjemaField {
        fun errors(): List<String> {
            val present = value?.takeUnless { it == "" || it == false }
            val requiredErrors = listOfNotNull(REQUIRED_MESSAGE.takeIf { required && present == null })
            val valueErrors = value?.takeUnless { it == "" }?.let(kind::errors).orEmpty()
            return requiredErrors + valueErrors
        }

        companion object {
            const val REQUIRED_MESSAGE = "Feltet er påkrevd"
        }
    }

    data class Group(override val name: String, val fields: SkjemaFields) : SkjemaField

    data class Repeated(
        override val name: String,
        val capacity: Int,
        val rows: List<SkjemaFields>,
        val emptyRow: SkjemaFields,
    ) : SkjemaField

    sealed interface Kind<T : Any> {
        fun errors(value: T): List<String>

        data class Text(val maxLength: Int? = null, val pattern: Pattern? = null) : Kind<String> {
            override fun errors(value: String): List<String> = listOfNotNull(
                maxLength?.takeIf { value.length > it }?.let { "Maks $it tegn" },
                pattern?.takeUnless { it.matches(value) }?.message,
            )
        }

        data class Multiline(val lines: Int, val lineLength: Int, val pattern: Pattern? = null) : Kind<String> {
            val maxLength: Int = lines * lineLength + lines - 1

            override fun errors(value: String): List<String> {
                val valueLines = value.lines()
                return listOfNotNull(
                    "Maks $maxLength tegn".takeIf { value.length > maxLength },
                    "Maks $lines linjer".takeIf { valueLines.size > lines },
                    "Maks $lineLength tegn per linje".takeIf { valueLines.any { it.length > lineLength } },
                    pattern?.takeUnless { it.matches(value) }?.message,
                )
            }
        }

        data object Number : Kind<BigDecimal> {
            private const val MAX_INTEGER_DIGITS = 18
            private const val MAX_FRACTION_DIGITS = 10

            fun accepts(value: BigDecimal): Boolean =
                value.precision() - value.scale() <= MAX_INTEGER_DIGITS && value.scale() <= MAX_FRACTION_DIGITS

            override fun errors(value: BigDecimal): List<String> =
                listOfNotNull("Ugyldig tall".takeUnless { accepts(value) })
        }

        data object Date : Kind<LocalDate> {
            override fun errors(value: LocalDate): List<String> = emptyList()
        }

        data object Bool : Kind<Boolean> {
            override fun errors(value: Boolean): List<String> = emptyList()
        }

        data class Choice(val options: List<Option>) : Kind<Enum<*>> {
            override fun errors(value: Enum<*>): List<String> =
                listOfNotNull("Ugyldig valg".takeIf { option(value) == null })

            fun option(value: Enum<*>): Option? = options.firstOrNull { it.value == value.name }

            data class Option(val value: String, val displayName: String)
        }
    }

    data class Pattern(val regex: String, val message: String = "Ugyldig format") {
        fun matches(value: String): Boolean = Regex(regex).matches(value)
    }
}

interface SkjemaDisplayName {
    val displayName: String
}
