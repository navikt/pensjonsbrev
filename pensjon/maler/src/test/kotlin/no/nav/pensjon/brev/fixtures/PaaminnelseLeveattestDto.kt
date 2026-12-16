package no.nav.pensjon.brev.fixtures

import no.nav.pensjon.brev.api.model.maler.FoerstesideData
import no.nav.pensjon.brev.api.model.maler.PaaminnelseLeveattestAutoDto
import java.time.LocalDate

private val frist = LocalDate.of(2099, 1, 19)

fun createPaaminnelseLeveattestAutoDto() = PaaminnelseLeveattestAutoDto(frist = frist, foersteside = FoerstesideData(enhetsnummer = "4817"))
