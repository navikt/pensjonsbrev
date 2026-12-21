package no.nav.pensjon.brev.pdfbygger.skjema.render

import com.fasterxml.jackson.databind.JsonNode
import no.nav.pensjon.brev.pdfbygger.skjema.FieldSpec
import no.nav.pensjon.brev.pdfbygger.skjema.FieldType
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaDefinition
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaValues

enum class RenderMode { FILL, DISPLAY }

class SkjemaRenderException(message: String) : RuntimeException(message)

internal class RenderContext(val definition: SkjemaDefinition, val model: JsonNode, val mode: RenderMode) {
    val barcodePaths = linkedSetOf<String>()

    private val modelName = definition.modelClass.simpleName

    fun value(path: String): String? = SkjemaValues.text(model, path)

    fun count(path: String): Int = SkjemaValues.count(model, path)

    fun fieldSpec(tagName: String, path: String): FieldSpec =
        definition.spec.spec(path)
            ?: throw SkjemaRenderException("<$tagName path=\"$path\"> finnes ikke i modellen $modelName")

    fun scalarSpec(tagName: String, path: String): FieldSpec =
        fieldSpec(tagName, path).also { spec ->
            if (!spec.type.isScalar) throw SkjemaRenderException("<$tagName> kan ikke referere til ${spec.type} $path")
        }

    fun listCapacity(path: String): Int {
        val spec = definition.spec.spec(path) ?: throw SkjemaRenderException("Ukjent liste $path")
        if (spec.type != FieldType.LIST) throw SkjemaRenderException("$path er ikke en liste")
        return spec.capacity ?: throw SkjemaRenderException("Liste $path mangler kapasitet")
    }
}
