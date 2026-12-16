package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.brev.skjema.SkjemaType
import no.nav.brev.skjema.Skjemakatalog
import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjemaType

class SkjemaDefinition(type: SkjemaType<*>, val spraak: SkjemaSpraak = type.spraak.first()) {
    val id: String = type.id
    val title: String = type.tittel(spraak)
    val modelClass: Class<*> = type.modelClass
    val pages: List<String> = generateSequence(1) { it + 1 }.map { "side$it.html" }.takeWhile(::exists).toList()
    val css: List<String> = listOf("${id.lowercase()}.css").filter { exists(it) }

    init {
        require(pages.isNotEmpty()) { "Skjema $id mangler ressurs side1.html for språk $spraak (${languagePath("side1.html")} eller ${rootPath("side1.html")})" }
    }

    val spec: SkjemaModelSpec by lazy { SkjemaModelSpec.from(modelClass) }

    val htmlLang: String = spraak.htmlLang

    fun resourcePath(navn: String): String = languagePath(navn).takeIf(::resourceExists) ?: rootPath(navn)

    fun normalize(mapper: ObjectMapper, model: JsonNode): JsonNode =
        mapper.valueToTree(
            mapper.readerFor(modelClass)
                .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .readValue(model)
        )

    private fun languagePath(navn: String) = "/skjema/$id/${spraak.htmlLang}/$navn"
    private fun rootPath(navn: String) = "/skjema/$id/$navn"
    private fun exists(navn: String) = resourceExists(resourcePath(navn))
    private fun resourceExists(path: String) = SkjemaDefinition::class.java.getResource(path) != null
}

val SkjemaSpraak.htmlLang: String
    get() = when (this) {
        SkjemaSpraak.BOKMAL -> "nb"
        SkjemaSpraak.NYNORSK -> "nn"
        SkjemaSpraak.ENGELSK -> "en"
    }

data class SkjemaInfo(val id: String, val tittel: Map<SkjemaSpraak, String>, val spraak: Set<SkjemaSpraak>)

class SkjemaRegistry(types: List<SkjemaType<*>>) {
    private val typer = types.associateBy { it.id }
    private val skjema: Map<Pair<String, SkjemaSpraak>, SkjemaDefinition> =
        types.flatMap { type -> type.spraak.map { spraak -> (type.id to spraak) to SkjemaDefinition(type, spraak) } }.toMap()

    init {
        require(typer.size == types.size) { "Duplikate skjema-id-er: ${types.groupBy { it.id }.filterValues { it.size > 1 }.keys}" }
    }

    fun type(id: String): SkjemaType<*>? = typer[id]

    fun get(id: String, spraak: SkjemaSpraak): SkjemaDefinition? = skjema[id to spraak]

    val definitions: Collection<SkjemaDefinition> get() = skjema.values

    fun all(): List<SkjemaInfo> = typer.values.map { SkjemaInfo(it.id, it.tittel, it.spraak) }

    companion object {
        val standard: SkjemaRegistry by lazy { SkjemaRegistry(Skjemakatalog.alle) }
        val utvikling: SkjemaRegistry by lazy { SkjemaRegistry(Skjemakatalog.alle + TestSkjemaType) }
    }
}
