package no.nav.pensjon.brev.pdfbygger.skjema.render

import no.nav.pensjon.brev.pdfbygger.skjema.FieldSpec
import no.nav.pensjon.brev.pdfbygger.skjema.FieldType
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaValues
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val norwegian = Locale.forLanguageTag("nb-NO")

internal fun formatValue(spec: FieldSpec, value: String?, unit: String?): String {
    if (value == null) return ""
    val text = when (spec.type) {
        FieldType.DATE -> runCatching { LocalDate.parse(value).format(dateFormat) }.getOrDefault(value)
        FieldType.NUMBER -> SkjemaValues.number(value)?.let { NumberFormat.getInstance(norwegian).format(it) } ?: value
        FieldType.ENUM -> spec.options.firstOrNull { it.value == value }?.displayName ?: value
        FieldType.BOOLEAN -> if (value.toBoolean()) "Ja" else "Nei"
        FieldType.TEXT, FieldType.LIST, FieldType.OBJECT -> value
    }
    return unit?.let { "$text $it" } ?: text
}
