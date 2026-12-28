package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.Skjemaverdi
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
    private val regex = moenster?.let(::Regex)

    fun les(navn: String, tekst: String): Lest<V> {
        val normalisert = tekst.replace("\r\n", "\n")
        if (regex != null && !regex.matches(normalisert)) return Lest.Ugyldig(listOf(Feltfeil(navn, melding ?: "Ugyldig verdi")))
        return Lest.Gyldig(fraTekst(normalisert))
    }

    @Suppress("UNCHECKED_CAST")
    fun skriv(verdi: Any): String = tilTekst(verdi as V)
}

internal object Felttyper {
    val tekst = Felttype<String>({ it }, { it })
    val foedselsnummer = Felttype(Skjemaverdi::Foedselsnummer, Skjemaverdi.Foedselsnummer::verdi, "[0-9]{11}", "Må være 11 siffer")
    val enhetsnummer = Felttype(Skjemaverdi::Enhetsnummer, Skjemaverdi.Enhetsnummer::verdi, "[0-9]{4}", "Må være 4 siffer")

    val alle: Map<KClass<*>, Felttype<*>> = mapOf(
        String::class to tekst,
        Skjemaverdi.Foedselsnummer::class to foedselsnummer,
        Skjemaverdi.Enhetsnummer::class to enhetsnummer,
    )
}

internal sealed class Skjemafelt(val parameter: KParameter) {
    val navn: String = requireNotNull(parameter.name)

    class Verdi(parameter: KParameter, val type: Felttype<*>) : Skjemafelt(parameter)
    class Gruppe(parameter: KParameter, val modell: Skjemamodell<*>) : Skjemafelt(parameter)
}

internal class Skjemamodell<T : Any>(private val klasse: KClass<T>) {
    private companion object {
        val gyldigFeltnavn = Regex("[a-z][a-zA-Z0-9]*")
    }

    private val konstruktoer = requireNotNull(klasse.primaryConstructor) { "$klasse må ha en primærkonstruktør" }
        .apply { isAccessible = true }

    private val felter: Map<String, Skjemafelt> = konstruktoer.parameters.map { parameter ->
        val type = parameter.type.classifier as KClass<*>
        check(gyldigFeltnavn.matches(parameter.name.orEmpty())) {
            "${klasse.simpleName}.${parameter.name} må bestå av a-z, A-Z og 0-9, og starte med liten bokstav"
        }
        check(parameter.type.isMarkedNullable && !parameter.isOptional) {
            "${klasse.simpleName}.${parameter.name} må være nullable og uten standardverdi"
        }
        val felttype = Felttyper.alle[type]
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

    fun les(verdier: Map<String, String>, regler: Skjemaregler, prefiks: String = ""): Lest<T> {
        val feil = mutableListOf<Feltfeil>()
        val argumenter = mutableMapOf<KParameter, Any?>()
        felter.values.forEach { felt ->
            val navn = prefiks + felt.navn
            val lest: Lest<Any>? = when (felt) {
                is Skjemafelt.Verdi -> verdier[navn]?.takeIf { it.isNotBlank() }?.let { felt.type.les(navn, it) }
                is Skjemafelt.Gruppe -> felt.modell
                    .takeIf { navn in regler.paakrevdeGrupper || it.erUtfylt(verdier, "$navn.") }
                    ?.les(verdier, regler, "$navn.")
            }
            when (lest) {
                is Lest.Gyldig -> argumenter[felt.parameter] = lest.skjema
                is Lest.Ugyldig -> feil += lest.feil
                null -> {
                    if (navn in regler.paakrevde) feil += Feltfeil(navn, "Må fylles ut")
                    argumenter[felt.parameter] = null
                }
            }
        }
        if (feil.isNotEmpty()) return Lest.Ugyldig(feil)

        val skjema = konstruktoer.callBy(argumenter)
        val gruppe = prefiks.removeSuffix(".")
        val brudd = regler.sjekker
            .filter { it.gruppe == gruppe && !it.erOppfylt(skjema) }
            .map { Feltfeil(gruppe.ifEmpty { null }, it.melding) }
        return if (brudd.isEmpty()) Lest.Gyldig(skjema) else Lest.Ugyldig(brudd)
    }

    fun erUtfylt(verdier: Map<String, String>, prefiks: String): Boolean =
        feltnavn.any { !verdier[prefiks + it].isNullOrBlank() }
}
