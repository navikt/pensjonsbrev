package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonMappingException
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.deser.std.StdDeserializer
import com.fasterxml.jackson.databind.module.SimpleModule
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import no.nav.brev.brevbaker.pdfbygger.api.Skjemavedlegg
import no.nav.brev.skjema.Skjema
import org.slf4j.LoggerFactory

private const val TYPE = "type"
private const val MAX_LOGGED_NAMES = 20

private val logger = LoggerFactory.getLogger("no.nav.pensjon.brev.pdfbygger.skjema.SkjemaJson")

internal data class SkjemaFeil(val skjema: String, val felt: String?, val melding: String)

internal data class SkjemaFeilrespons(val feil: List<SkjemaFeil>)

internal fun Skjemamal<*>.skjemafeil(feil: List<Feltfeil>): List<SkjemaFeil> = feil.map { SkjemaFeil(type, it.felt, it.melding) }

internal class UgyldigSkjemaException(val feil: List<SkjemaFeil>) : JsonMappingException(null, "Ugyldig skjema: $feil")

internal fun ObjectMapper.withSkjemaValidation(): ObjectMapper =
    registerModule(
        SimpleModule("SkjemaValidation")
            .addDeserializer(Skjema::class.java, SkjemaDeserializer())
            .addDeserializer(Skjemavedlegg::class.java, SkjemaDeserializer()),
    )

internal fun List<Skjemavedlegg>.somSkjemaer(): List<Skjema> =
    map { it as? Skjema ?: error("Skjemavedlegg must be read with withSkjemaValidation(), got ${it::class.simpleName}") }

internal fun Skjemamal<*>.verdier(json: ObjectNode): Map<String, String> {
    val verdier = buildMap { flatten(json, "", this) } - TYPE
    val ukjente = verdier.keys - modell.feltnavn.toSet()
    if (ukjente.isNotEmpty()) {
        logger.warn("Skjema $type received unknown fields, ignoring: ${ukjente.take(MAX_LOGGED_NAMES)}")
    }
    return verdier - ukjente
}

private fun flatten(node: JsonNode, navn: String, verdier: MutableMap<String, String>) {
    val prefiks = if (navn.isEmpty()) "" else "$navn."
    when (node) {
        is ObjectNode -> node.properties().forEach { (felt, verdi) -> flatten(verdi, prefiks + felt, verdier) }
        is ArrayNode -> node.forEachIndexed { indeks, verdi -> flatten(verdi, "$prefiks$indeks", verdier) }
        else -> if (!node.isNull) verdier[navn] = node.asText()
    }
}

private class SkjemaDeserializer : StdDeserializer<Skjema>(Skjema::class.java) {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): Skjema {
        val json = context.readTree(parser) as? ObjectNode ?: ukjentSkjema()
        val mal = skjemamaler.find { it.type == json[TYPE]?.textValue() } ?: ukjentSkjema()
        return when (val lest = mal.les(mal.verdier(json))) {
            is Lest.Gyldig -> lest.skjema
            is Lest.Ugyldig -> throw UgyldigSkjemaException(mal.skjemafeil(lest.feil))
        }
    }

    override fun getNullValue(context: DeserializationContext): Skjema = ukjentSkjema()

    private fun ukjentSkjema(): Nothing = throw UgyldigSkjemaException(listOf(SkjemaFeil("ukjent", null, "Ukjent skjema")))
}
