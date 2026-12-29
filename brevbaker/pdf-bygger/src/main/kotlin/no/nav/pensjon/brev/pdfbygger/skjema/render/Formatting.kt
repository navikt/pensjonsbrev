package no.nav.pensjon.brev.pdfbygger.skjema.render

import no.nav.brev.skjema.SkjemaDisplayName
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val norwegian = Locale.forLanguageTag("nb-NO")

internal fun inputText(value: Any?): String? =
    when (value) {
        null -> null
        is BigDecimal -> value.toPlainString()
        is Enum<*> -> value.name
        else -> value.toString()
    }?.ifEmpty { null }

internal fun displayText(value: Any?, unit: String?): String {
    val text = when (value) {
        null, "" -> return ""
        is LocalDate -> value.format(dateFormat)
        is BigDecimal -> NumberFormat.getInstance(norwegian).format(value)
        is Boolean -> if (value) "Ja" else "Nei"
        is SkjemaDisplayName -> value.displayName
        is Enum<*> -> value.name
        else -> value.toString()
    }
    return unit?.let { "$text $it" } ?: text
}
