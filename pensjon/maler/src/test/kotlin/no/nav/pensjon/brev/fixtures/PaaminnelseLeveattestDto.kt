package no.nav.pensjon.brev.fixtures

import no.nav.brev.brevbaker.lagSaksbehandlervalg
import no.nav.pensjon.brev.api.model.maler.FoerstesideData
import no.nav.pensjon.brev.api.model.maler.PaaminnelseLeveattestAutoDto
import no.nav.pensjon.brev.api.model.maler.redigerbar.PaaminnelseLeveattestDto
import java.time.LocalDate

private val frist = LocalDate.of(2099, 1, 19)

fun createPaaminnelseLeveattestAutoDto() = PaaminnelseLeveattestAutoDto(frist = frist, foersteside = FoerstesideData(enhetsnummer = "4817"))

fun createPaaminnelseLeveattestDto() = PaaminnelseLeveattestDto(
    pesysData = PaaminnelseLeveattestDto.PesysData(frist = frist),
    saksbehandlerValg = lagSaksbehandlervalg(),
)
