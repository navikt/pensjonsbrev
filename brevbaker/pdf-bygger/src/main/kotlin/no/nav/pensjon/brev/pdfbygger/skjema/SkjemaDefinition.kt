package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import no.nav.brev.skjema.SkjemaType
import no.nav.brev.skjema.Skjemakatalog

class SkjemaDefinition(type: SkjemaType<*>) {
    val id: String = type.id
    val title: String = type.tittel
    val modelClass: Class<*> = type.modelClass
    val pages: List<String> = generateSequence(1) { it + 1 }.map { "side$it.html" }.takeWhile(::exists).toList()
    val css: List<String> = listOf("${id.lowercase()}.css").filter { exists(it) }

    init {
        require(pages.isNotEmpty()) { "Skjema $id mangler ressurs ${resourcePath("side1.html")}" }
    }

    val spec: SkjemaModelSpec by lazy { SkjemaModelSpec.from(modelClass) }

    fun resourcePath(navn: String): String = "/skjema/$id/$navn"

    fun normalize(mapper: ObjectMapper, model: JsonNode): JsonNode =
        mapper.valueToTree(
            mapper.readerFor(modelClass)
                .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .readValue(model)
        )

    private fun exists(navn: String) = SkjemaDefinition::class.java.getResource(resourcePath(navn)) != null
}

data class SkjemaInfo(val id: String, val title: String)

class SkjemaRegistry(definitions: List<SkjemaDefinition>) {
    private val skjema = definitions.associateBy { it.id }

    init {
        require(skjema.size == definitions.size) { "Duplikate skjema-id-er: ${definitions.groupBy { it.id }.filterValues { it.size > 1 }.keys}" }
    }

    fun get(id: String): SkjemaDefinition? = skjema[id]

    val definitions: Collection<SkjemaDefinition> get() = skjema.values

    fun all(): List<SkjemaInfo> = skjema.values.map { SkjemaInfo(it.id, it.title) }

    companion object {
        val standard: SkjemaRegistry by lazy { SkjemaRegistry(Skjemakatalog.alle.map(::SkjemaDefinition)) }
    }
}
