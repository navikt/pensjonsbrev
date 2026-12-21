package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.SkjemaField
import no.nav.brev.skjema.SkjemaFields

private val index = Regex("""\[\d+]""")

fun normalizePath(path: String): String = path.replace(index, "[]")

fun SkjemaFields.scalarPaths(prefix: String = ""): Map<String, SkjemaField.Scalar<*>> =
    fields().flatMap { field ->
        val path = prefix + field.name
        when (field) {
            is SkjemaField.Scalar<*> -> listOf(path to field)
            is SkjemaField.Group -> field.fields.scalarPaths("$path.").toList()
            is SkjemaField.Repeated -> field.emptyRow.scalarPaths("$path[].").toList()
        }
    }.toMap()
