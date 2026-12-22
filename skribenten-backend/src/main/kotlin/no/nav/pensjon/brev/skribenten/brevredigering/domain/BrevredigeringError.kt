package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.pensjon.brev.api.model.maler.Brevkode

sealed interface BrevredigeringError

enum class OrganisasjonsmottakerFeil : BrevredigeringError {
    IkkeAktivert,
    UgyldigOrganisasjonsnummer,
    IkkeFunnet,
    RegisterUtilgjengelig,
}

data class BrevmalFinnesIkke(val brevkode: Brevkode.Redigerbart) : BrevredigeringError

data class UgyldigModelspesifikasjon(
    val brevkode: Brevkode.Redigerbart,
    val manglendeType: String,
) : BrevredigeringError
