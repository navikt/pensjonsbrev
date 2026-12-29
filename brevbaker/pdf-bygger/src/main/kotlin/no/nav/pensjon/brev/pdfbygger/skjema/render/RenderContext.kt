package no.nav.pensjon.brev.pdfbygger.skjema.render

import no.nav.brev.skjema.SkjemaField
import no.nav.brev.skjema.SkjemaModell
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaDefinition
import no.nav.pensjon.brev.pdfbygger.skjema.field

enum class RenderMode { FILL, DISPLAY }

class SkjemaRenderException(message: String) : RuntimeException(message)

internal data class LocatedField(val path: String, val scalar: SkjemaField.Scalar<*>) {
    val kind: SkjemaField.Kind<*> get() = scalar.kind
    val required: Boolean get() = scalar.required
    val text: String? get() = inputText(scalar.value)
}

internal class RenderContext(val definition: SkjemaDefinition, val model: SkjemaModell, val mode: RenderMode) {
    val barcodePaths = linkedSetOf<String>()

    fun scalar(tagName: String, path: String): LocatedField =
        when (val field = model.field(path)) {
            is SkjemaField.Scalar<*> -> LocatedField(path, field)
            is SkjemaField.Group -> throw SkjemaRenderException("<$tagName> kan ikke referere til gruppen $path")
            is SkjemaField.Repeated -> throw SkjemaRenderException("<$tagName> kan ikke referere til listen $path")
            null -> throw SkjemaRenderException("<$tagName path=\"$path\"> finnes ikke i modellen ${model.javaClass.simpleName}")
        }

    fun repeated(path: String): SkjemaField.Repeated =
        when (val field = model.field(path)) {
            is SkjemaField.Repeated -> field
            null -> throw SkjemaRenderException("Ukjent liste $path")
            else -> throw SkjemaRenderException("$path er ikke en liste")
        }
}
