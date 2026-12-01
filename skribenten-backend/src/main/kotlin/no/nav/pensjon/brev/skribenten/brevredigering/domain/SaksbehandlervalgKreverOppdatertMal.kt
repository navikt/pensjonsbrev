package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.pensjon.brev.skribenten.model.BrevId

data class SaksbehandlervalgKreverOppdatertMal(val brevId: BrevId) : BrevredigeringError
