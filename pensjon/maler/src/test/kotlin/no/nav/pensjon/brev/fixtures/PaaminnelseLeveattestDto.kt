package no.nav.pensjon.brev.fixtures

import no.nav.pensjon.brev.api.model.maler.PaaminnelseLeveattestAutoDto
import java.time.LocalDate

private val frist = LocalDate.of(2099, 1, 19)

fun createPaaminnelseLeveattestAutoDto() = PaaminnelseLeveattestAutoDto(
    frist = frist,
    adresselinjer = listOf("Testveien 1", "0000 Testby"),
    enhetsnummer = "0000",
)
