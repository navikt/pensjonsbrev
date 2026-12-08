package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper

abstract class SkjemaDefinisjon<T : Any>(
    val id: String,
    val tittel: String,
    val modellKlasse: Class<T>,
    val sider: List<String>,
    val css: List<String> = emptyList(),
) {
    val spec: SkjemaModellSpec by lazy { SkjemaModellSpec.fra(modellKlasse) }

    fun ressursSti(navn: String): String = "/skjema/$id/$navn"

    fun normaliser(mapper: ObjectMapper, modell: JsonNode): JsonNode =
        mapper.valueToTree(mapper.treeToValue(modell, modellKlasse))
}

data class SkjemaInfo(val id: String, val tittel: String)

class SkjemaRegistry(definisjoner: List<SkjemaDefinisjon<*>>) {
    private val skjema = definisjoner.associateBy { it.id }

    fun hent(id: String): SkjemaDefinisjon<*>? = skjema[id]

    val definisjoner: Collection<SkjemaDefinisjon<*>> get() = skjema.values

    fun alle(): List<SkjemaInfo> = skjema.values.map { SkjemaInfo(it.id, it.tittel) }
}
