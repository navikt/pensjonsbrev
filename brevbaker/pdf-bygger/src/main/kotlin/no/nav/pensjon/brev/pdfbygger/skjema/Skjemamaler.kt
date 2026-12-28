package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.Leveattest
import no.nav.brev.skjema.Skjema
import no.nav.pensjon.brev.pdfbygger.skjema.leveattest.LeveattestMal

internal val skjemamaler: List<Skjemamal<out Skjema>> = listOf(
    LeveattestMal,
)

internal fun malFor(skjema: Skjema): Skjemamal<out Skjema> = when (skjema) {
    is Leveattest -> LeveattestMal
}
