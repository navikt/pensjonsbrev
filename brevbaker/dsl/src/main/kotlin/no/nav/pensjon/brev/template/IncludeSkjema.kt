package no.nav.pensjon.brev.template

import no.nav.brev.skjema.Skjema
import java.util.Objects
import kotlin.reflect.KClass

class IncludeSkjema<M : Skjema> internal constructor(
    val skjemaklasse: KClass<M>,
    val predicate: Expression<Boolean>,
    private val prefill: (ExpressionScope<*>) -> M,
) : StableHash by StableHash.of(StableHash.of(skjemaklasse.qualifiedName ?: skjemaklasse.toString()), predicate) {
    fun prefill(scope: ExpressionScope<*>): M = prefill.invoke(scope)

    override fun equals(other: Any?): Boolean =
        other is IncludeSkjema<*> && skjemaklasse == other.skjemaklasse && predicate == other.predicate

    override fun hashCode() = Objects.hash(skjemaklasse, predicate)
    override fun toString() = "IncludeSkjema(skjemaklasse=${skjemaklasse.simpleName}, predicate=$predicate)"
}
