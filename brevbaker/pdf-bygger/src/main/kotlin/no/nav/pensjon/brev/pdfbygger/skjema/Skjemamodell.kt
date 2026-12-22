package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.Enhetsnummer
import no.nav.brev.skjema.Foedselsnummer
import java.lang.reflect.InvocationTargetException
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible

internal data class Feltfeil(val felt: String?, val melding: String)

internal sealed interface Lest<out T> {
    data class Gyldig<T>(val skjema: T) : Lest<T>
    data class Ugyldig(val feil: List<Feltfeil>) : Lest<Nothing>
}

internal class Felttype<V : Any>(
    private val fraTekst: (String) -> V,
    private val tilTekst: (V) -> String,
    val moenster: String? = null,
    val melding: String? = null,
) {
    fun les(navn: String, tekst: String): Lest<V> =
        try {
            Lest.Gyldig(fraTekst(tekst.replace("\r\n", "\n")))
        } catch (e: IllegalArgumentException) {
            Lest.Ugyldig(listOf(Feltfeil(navn, e.message ?: "Ugyldig verdi")))
        }

    @Suppress("UNCHECKED_CAST")
    fun skriv(verdi: Any): String = tilTekst(verdi as V)
}

private val felttyper: Map<KClass<*>, Felttype<*>> = mapOf(
    String::class to Felttype<String>({ it }, { it }),
    Foedselsnummer::class to Felttype(::Foedselsnummer, Foedselsnummer::verdi, Foedselsnummer.MOENSTER, Foedselsnummer.MELDING),
    Enhetsnummer::class to Felttype(::Enhetsnummer, Enhetsnummer::verdi, Enhetsnummer.MOENSTER, Enhetsnummer.MELDING),
)

internal sealed class Skjemafelt(val parameter: KParameter) {
    val navn: String = requireNotNull(parameter.name)
    val paakrevd: Boolean = !parameter.type.isMarkedNullable && !parameter.isOptional

    class Verdi(parameter: KParameter, val type: Felttype<*>) : Skjemafelt(parameter)
    class Gruppe(parameter: KParameter, val modell: Skjemamodell<*>) : Skjemafelt(parameter)
}

internal class Skjemamodell<T : Any>(private val klasse: KClass<T>) {
    private val konstruktoer = requireNotNull(klasse.primaryConstructor) { "$klasse må ha en primærkonstruktør" }
        .apply { isAccessible = true }

    private val felter: Map<String, Skjemafelt> = konstruktoer.parameters.map { parameter ->
        val type = parameter.type.classifier as KClass<*>
        val felttype = felttyper[type]
        when {
            felttype != null -> Skjemafelt.Verdi(parameter, felttype)
            type.isData -> Skjemafelt.Gruppe(parameter, Skjemamodell(type))
            else -> error("Felttypen ${type.simpleName} i ${klasse.simpleName}.${parameter.name} støttes ikke")
        }
    }.associateBy { it.navn }

    val feltnavn: List<String> = felter.values.flatMap { felt ->
        when (felt) {
            is Skjemafelt.Verdi -> listOf(felt.navn)
            is Skjemafelt.Gruppe -> felt.modell.feltnavn.map { "${felt.navn}.$it" }
        }
    }

    fun felt(navn: String): Skjemafelt = felter.getValue(navn)

    fun verdier(skjema: Any): Map<String, String> = buildMap {
        @Suppress("UNCHECKED_CAST")
        klasse.memberProperties.forEach { property ->
            val felt = felter[property.name] ?: return@forEach
            val verdi = property.apply { isAccessible = true }.get(skjema as T) ?: return@forEach
            when (felt) {
                is Skjemafelt.Verdi -> put(felt.navn, felt.type.skriv(verdi))
                is Skjemafelt.Gruppe -> felt.modell.verdier(verdi).forEach { (navn, tekst) -> put("${felt.navn}.$navn", tekst) }
            }
        }
    }

    fun les(verdier: Map<String, String>, prefiks: String = ""): Lest<T> {
        val feil = mutableListOf<Feltfeil>()
        val argumenter = mutableMapOf<KParameter, Any?>()
        felter.values.forEach { felt ->
            val navn = prefiks + felt.navn
            val lest: Lest<Any>? = when (felt) {
                is Skjemafelt.Verdi -> verdier[navn]?.takeIf { it.isNotBlank() }?.let { felt.type.les(navn, it) }
                is Skjemafelt.Gruppe -> felt.modell
                    .takeIf { felt.paakrevd || it.erUtfylt(verdier, "$navn.") }
                    ?.les(verdier, "$navn.")
            }
            when {
                lest is Lest.Gyldig -> argumenter[felt.parameter] = lest.skjema
                lest is Lest.Ugyldig -> feil += lest.feil
                felt.paakrevd -> feil += Feltfeil(navn, "Må fylles ut")
                !felt.parameter.isOptional -> argumenter[felt.parameter] = null
            }
        }
        if (feil.isNotEmpty()) return Lest.Ugyldig(feil)
        return try {
            Lest.Gyldig(konstruktoer.callBy(argumenter))
        } catch (e: InvocationTargetException) {
            val ugyldig = e.cause as? IllegalArgumentException ?: throw e
            Lest.Ugyldig(listOf(Feltfeil(prefiks.removeSuffix(".").ifEmpty { null }, ugyldig.message ?: "Ugyldig verdi")))
        }
    }

    private fun erUtfylt(verdier: Map<String, String>, prefiks: String): Boolean =
        feltnavn.any { !verdier[prefiks + it].isNullOrBlank() }
}
