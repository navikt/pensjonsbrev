package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import no.nav.brev.skjema.Skjema

abstract class SkjemaDefinition<T : Any>(
    val id: String,
    val title: String,
    val modelClass: Class<T>,
    val pages: List<String>,
    val css: List<String> = emptyList(),
    val navSkjemaId: String? = null,
) {
    init {
        modelClass.getAnnotation(Skjema::class.java)?.let {
            require(it.id == id) { "@Skjema(${it.id}) på ${modelClass.name} matcher ikke definisjon $id" }
        }
    }

    val spec: SkjemaModelSpec by lazy { SkjemaModelSpec.from(modelClass) }

    fun resourcePath(navn: String): String = "/skjema/$id/$navn"

    fun normalize(mapper: ObjectMapper, model: JsonNode): JsonNode =
        mapper.valueToTree(mapper.treeToValue(model, modelClass))
}

data class SkjemaInfo(val id: String, val title: String)

class SkjemaRegistry(definitions: List<SkjemaDefinition<*>>) {
    private val skjema = definitions.associateBy { it.id }

    fun get(id: String): SkjemaDefinition<*>? = skjema[id]

    val definitions: Collection<SkjemaDefinition<*>> get() = skjema.values

    fun all(): List<SkjemaInfo> = skjema.values.map { SkjemaInfo(it.id, it.title) }
}
