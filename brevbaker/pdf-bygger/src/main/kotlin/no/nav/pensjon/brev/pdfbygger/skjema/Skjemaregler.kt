package no.nav.pensjon.brev.pdfbygger.skjema

import kotlin.reflect.KProperty1

/**
 * The validation rules of a skjema, built from [Skjemamal.regler].
 *
 * @property paakrevde dotted names of required fields. A field in a group is only required when the group is
 * required or partly filled in.
 * @property paakrevdeGrupper dotted names of required groups.
 * @property sjekker checks across fields, run once the fields themselves are valid.
 */
internal class Skjemaregler(
    val paakrevde: Set<String>,
    val paakrevdeGrupper: Set<String>,
    val sjekker: List<Sjekk>,
) {
    class Sjekk(val gruppe: String, val melding: String, private val test: (Any) -> Boolean) {
        fun erOppfylt(skjema: Any): Boolean = test(skjema)
    }

    fun maaAlltidFyllesUt(navn: String): Boolean =
        navn in paakrevde && navn.split('.').dropLast(1).runningReduce { a, b -> "$a.$b" }.all { it in paakrevdeGrupper }

    companion object {
        fun <T : Any> bygg(modell: Skjemamodell<T>, regler: Regelbygger<T>.() -> Unit): Skjemaregler {
            val paakrevde = mutableSetOf<String>()
            val paakrevdeGrupper = mutableSetOf<String>()
            val sjekker = mutableListOf<Sjekk>()
            Regelbygger(modell, "", paakrevde, paakrevdeGrupper, sjekker).regler()
            return Skjemaregler(paakrevde, paakrevdeGrupper, sjekker)
        }
    }
}

/** Keeps [Regelbygger] scopes apart, so rules inside [Regelbygger.gruppe] cannot refer to fields of the outer skjema. */
@DslMarker
internal annotation class RegelDsl

/**
 * The receiver of [Skjemamal.regler]. Declares which fields of [T] are required, and checks across fields.
 *
 * Nothing is required unless it is declared here. Every check runs in pdf-bygger: on `/valider`, `/pdf`
 * and on letter orders. The editor marks fields that must always be filled in as required.
 *
 * ```kotlin
 * override fun Regelbygger<Eksempelskjema>.regler() {
 *     paakrevd(Eksempelskjema::navn, Eksempelskjema::foedselsnummer)
 *     gruppe(Eksempelskjema::verge) {
 *         paakrevd(Verge::navn)
 *     }
 *     sjekk("Oppgi telefon eller e-post") { it.telefon != null || it.epost != null }
 * }
 * ```
 */
@RegelDsl
internal class Regelbygger<T : Any>(
    private val modell: Skjemamodell<T>,
    private val prefiks: String,
    private val paakrevde: MutableSet<String>,
    private val paakrevdeGrupper: MutableSet<String>,
    private val sjekker: MutableList<Skjemaregler.Sjekk>,
) {
    /**
     * Makes [felter] required. An empty required field gives the error "Må fylles ut".
     *
     * A required group must always be filled in, following the rules given in its [gruppe] block.
     * An optional group may be left empty, but once any of its fields is filled in, its required fields must be too.
     *
     * ```kotlin
     * paakrevd(Eksempelskjema::navn, Eksempelskjema::verge)
     * ```
     */
    fun paakrevd(vararg felter: KProperty1<T, *>) {
        felter.forEach { felt ->
            when (modell.felt(felt.name)) {
                is Skjemafelt.Verdi -> paakrevde += prefiks + felt.name
                is Skjemafelt.Gruppe -> paakrevdeGrupper += prefiks + felt.name
            }
        }
    }

    /**
     * Declares rules for the fields of the nested data class [G].
     *
     * ```kotlin
     * gruppe(Eksempelskjema::verge) {
     *     paakrevd(Verge::navn, Verge::adresse)
     *     sjekk("Navn og adresse kan ikke være like") { it.navn != it.adresse }
     * }
     * ```
     *
     * @throws IllegalStateException if [felt] is not a data class.
     */
    fun <G : Any> gruppe(felt: KProperty1<T, G?>, regler: Regelbygger<G>.() -> Unit) {
        val gruppe = modell.felt(felt.name) as? Skjemafelt.Gruppe ?: error("$prefiks${felt.name} er ikke en gruppe")

        @Suppress("UNCHECKED_CAST")
        val gruppemodell = gruppe.modell as Skjemamodell<G>
        Regelbygger(gruppemodell, "$prefiks${felt.name}.", paakrevde, paakrevdeGrupper, sjekker).regler()
    }

    /**
     * Adds a check across fields. It runs only when every field is filled in correctly, so fields declared
     * [paakrevd] are not `null` here. The error is reported on the group, or on the skjema at the top level.
     *
     * The [melding] is shown to the user and logged, so it must never contain the values.
     *
     * ```kotlin
     * sjekk("Oppgi telefon eller e-post") { it.telefon != null || it.epost != null }
     * ```
     */
    fun sjekk(melding: String, erOppfylt: (T) -> Boolean) {
        @Suppress("UNCHECKED_CAST")
        sjekker += Skjemaregler.Sjekk(prefiks.removeSuffix("."), melding) { erOppfylt(it as T) }
    }
}
