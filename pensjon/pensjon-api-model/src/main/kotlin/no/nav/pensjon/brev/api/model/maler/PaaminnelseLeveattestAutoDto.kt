package no.nav.pensjon.brev.api.model.maler

import java.time.LocalDate

data class PaaminnelseLeveattestAutoDto(
    val frist: LocalDate,
    val adresselinjer: List<String>,
    val enhetsnummer: String,
) : AutobrevData
