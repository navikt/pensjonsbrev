package no.nav.pensjon.brev.api.model.maler.redigerbar

import no.nav.pensjon.brev.api.model.maler.FagsystemBrevdata
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevdata
import no.nav.pensjon.brev.api.model.maler.SaksbehandlervalgIDSL
import java.time.LocalDate

data class PaaminnelseLeveattestDto(
    override val pesysData: PesysData,
    override val saksbehandlerValg: SaksbehandlervalgIDSL,
) : RedigerbarBrevdata<PaaminnelseLeveattestDto.PesysData> {
    data class PesysData(
        val frist: LocalDate,
    ) : FagsystemBrevdata
}
