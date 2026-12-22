package no.nav.brev.brevbaker.serialization

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonTypeInfo
import com.fasterxml.jackson.annotation.JsonValue
import com.fasterxml.jackson.databind.jsontype.NamedType
import com.fasterxml.jackson.databind.module.SimpleModule
import no.nav.brev.skjema.Enhetsnummer
import no.nav.brev.skjema.Foedselsnummer
import no.nav.brev.skjema.Leveattest
import no.nav.brev.skjema.Skjema
import no.nav.brev.skjema.Utkast
import kotlin.reflect.KClass

val skjematyper: Map<String, KClass<out Skjema>> = mapOf(
    "LEVEATTEST" to Leveattest::class,
)

object SkjemaJacksonModule : SimpleModule("SkjemaJacksonModule") {
    @Suppress("unused")
    private fun readResolve(): Any = SkjemaJacksonModule

    init {
        setMixInAnnotation(Skjema::class.java, SkjemaMixin::class.java)
        setMixInAnnotation(Foedselsnummer::class.java, VerdiMixin::class.java)
        setMixInAnnotation(Enhetsnummer::class.java, VerdiMixin::class.java)
        setMixInAnnotation(Utkast::class.java, UtkastMixin::class.java)
        skjematyper.forEach { (navn, klasse) -> registerSubtypes(NamedType(klasse.java, navn)) }
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
    private interface SkjemaMixin

    @Suppress("unused", "UNUSED_PARAMETER")
    private abstract class VerdiMixin @JsonCreator(mode = JsonCreator.Mode.DELEGATING) constructor(verdi: String) {
        @get:JsonValue
        abstract val verdi: String
    }

    @Suppress("unused", "UNUSED_PARAMETER")
    private abstract class UtkastMixin @JsonCreator(mode = JsonCreator.Mode.DELEGATING) constructor(verdier: Map<String, String>) {
        @get:JsonValue
        abstract val verdier: Map<String, String>
    }
}
