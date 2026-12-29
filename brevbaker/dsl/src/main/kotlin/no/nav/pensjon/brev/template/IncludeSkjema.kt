package no.nav.pensjon.brev.template

import no.nav.brev.skjema.SkjemaModell
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.brev.skjema.SkjemaType
import java.util.Objects

class IncludeSkjema<M : SkjemaModell> internal constructor(
    val skjema: SkjemaType<M>,
    val predicate: Expression<Boolean>,
    private val mapper: (ExpressionScope<*>) -> M,
) : StableHash by StableHash.of(StableHash.of(skjema.id), predicate) {
    fun prefill(scope: ExpressionScope<*>): M = mapper(scope)

    override fun equals(other: Any?): Boolean =
        other is IncludeSkjema<*> && skjema.id == other.skjema.id && predicate == other.predicate

    override fun hashCode() = Objects.hash(skjema.id, predicate)
    override fun toString() = "IncludeSkjema(skjema=${skjema.id}, predicate=$predicate)"
}

internal fun Language.toSkjemaSpraak(): SkjemaSpraak = when (this) {
    Language.Bokmal -> SkjemaSpraak.BOKMAL
    Language.Nynorsk -> SkjemaSpraak.NYNORSK
    Language.English -> SkjemaSpraak.ENGELSK
}
