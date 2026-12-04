package no.nav.pensjon.brev.api.model.maler.ufoerApi.felles

import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner

data class Gjenlevendetillegg(
    val belop: Kroner,
    val erEndret: Boolean,
)
