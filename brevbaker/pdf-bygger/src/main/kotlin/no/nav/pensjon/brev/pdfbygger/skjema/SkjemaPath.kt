package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.SkjemaField
import no.nav.brev.skjema.SkjemaFields

private val segment = Regex("""([^.\[\]]+)(?:\[(\d+)])?""")

internal fun SkjemaFields.field(path: String): SkjemaField? {
    val head = path.substringBefore('.')
    val rest = path.substringAfter('.', missingDelimiterValue = "").ifEmpty { null }
    val (name, index) = segment.matchEntire(head)?.destructured ?: return null
    val field = fields().firstOrNull { it.name == name } ?: return null
    if (rest == null) return field.takeIf { index.isEmpty() }
    val children = if (index.isEmpty()) {
        (field as? SkjemaField.Group)?.fields
    } else {
        (field as? SkjemaField.Repeated)?.row(index.toInt())
    }
    return children?.field(rest)
}

private fun SkjemaField.Repeated.row(index: Int): SkjemaFields = rows.getOrElse(index) { emptyRow }
