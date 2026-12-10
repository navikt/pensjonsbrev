package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.core.JsonParseException
import com.fasterxml.jackson.databind.JsonMappingException
import com.fasterxml.jackson.databind.exc.InvalidFormatException
import com.fasterxml.jackson.databind.exc.MismatchedInputException
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException
import com.fasterxml.jackson.databind.exc.ValueInstantiationException

data class SafeJacksonError(val message: String, val path: String?) {
    override fun toString(): String = path?.let { "$message ($it)" } ?: message
}

fun JacksonException.toSafeError(): SafeJacksonError {
    val message = when (this) {
        is JsonParseException -> location?.let { "Ugyldig JSON på linje ${it.lineNr}, kolonne ${it.columnNr}" } ?: "Ugyldig JSON"
        is UnrecognizedPropertyException -> "Ukjent felt"
        is InvalidFormatException -> "Ugyldig format for ${targetType?.simpleName ?: "verdi"}"
        is ValueInstantiationException -> "Ugyldig verdi"
        is MismatchedInputException -> targetType?.let { "Forventet ${it.simpleName}" } ?: "Feil datatype"
        else -> "Ugyldig innhold"
    }
    val path = (this as? JsonMappingException)?.path
        ?.joinToString("") { if (it.index >= 0) "[${it.index}]" else ".${it.fieldName}" }
        ?.removePrefix(".")
        ?.takeIf { it.isNotEmpty() }
    return SafeJacksonError(message, path)
}
