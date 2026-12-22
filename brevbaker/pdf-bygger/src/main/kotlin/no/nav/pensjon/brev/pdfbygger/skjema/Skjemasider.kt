package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.Leveattest
import no.nav.brev.skjema.Skjema
import no.nav.pensjon.brev.pdfbygger.skjema.leveattest.LeveattestSide

internal val skjemasider: List<Skjemaside<out Skjema>> = listOf(
    LeveattestSide,
)

internal fun sideFor(skjema: Skjema): Skjemaside<out Skjema> = when (skjema) {
    is Leveattest -> LeveattestSide
}
