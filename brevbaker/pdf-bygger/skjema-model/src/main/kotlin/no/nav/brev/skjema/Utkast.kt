package no.nav.brev.skjema

import kotlin.reflect.KProperty1

@JvmInline
value class Utkast<T : Any>(val verdier: Map<String, String> = emptyMap())

fun <T : Any> utkast(innhold: UtkastBygger<T>.() -> Unit): Utkast<T> {
    val verdier = mutableMapOf<String, String>()
    UtkastBygger<T>("", verdier).innhold()
    return Utkast(verdier.toMap())
}

@DslMarker
annotation class UtkastDsl

@UtkastDsl
class UtkastBygger<T : Any> internal constructor(
    private val prefiks: String,
    private val verdier: MutableMap<String, String>,
) {
    fun sett(felt: KProperty1<T, *>, verdi: String?) {
        if (verdi != null) verdier[prefiks + felt.name] = verdi
    }

    fun <G : Any> gruppe(felt: KProperty1<T, G?>, innhold: UtkastBygger<G>.() -> Unit) {
        UtkastBygger<G>("$prefiks${felt.name}.", verdier).innhold()
    }
}
