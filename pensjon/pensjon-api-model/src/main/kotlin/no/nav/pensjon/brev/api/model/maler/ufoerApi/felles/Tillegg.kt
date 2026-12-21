package no.nav.pensjon.brev.api.model.maler.ufoerApi.felles

import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner

data class Tillegg(
    val ektefelletilleggInnvilget: Boolean,
    val gjenlevendetilleggInnvilget: Boolean,
    val nyttGjenlevendetillegg: Boolean,
    val ektefelletilleggNetto: Kroner,
    val gjenlevendetilleggNetto: Kroner,
)