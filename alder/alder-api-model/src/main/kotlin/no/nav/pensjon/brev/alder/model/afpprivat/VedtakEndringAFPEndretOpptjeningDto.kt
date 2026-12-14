package no.nav.pensjon.brev.alder.model.afpprivat

import no.nav.pensjon.brev.alder.model.BeloepEndring
import no.nav.pensjon.brev.alder.model.vedlegg.MaanedligPensjonFoerSkattAFPDto
import no.nav.pensjon.brev.api.model.maler.FagsystemBrevdata
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevdata
import no.nav.pensjon.brev.api.model.maler.SaksbehandlerValgEnum
import no.nav.pensjon.brev.api.model.maler.SaksbehandlervalgIDSL
import java.time.LocalDate

data class VedtakEndringAFPEndretOpptjeningDto(
    override val saksbehandlerValg: SaksbehandlervalgIDSL,
    override val pesysData: PesysData,
) : RedigerbarBrevdata<VedtakEndringAFPEndretOpptjeningDto.PesysData> {
    enum class Opptjeningstype(override val displayText: String) : SaksbehandlerValgEnum {
        TILVEKST("Tilvekst - skatteoppgjøret er klart"),
        KORRIGERING("Korrigering av tidligere opptjening"),
    }

    data class PesysData(
        val virkFom: LocalDate,
        val belopEndring: BeloepEndring,
        val afpPrivatBeregningVedVirk: AFPPrivatBeregning,
        val afpPrivatBeregningGjeldende: AFPPrivatBeregning,
        val endretOpptjening: OpptjeningInfo,
        val maanedligPensjonFoerSkattAFP: MaanedligPensjonFoerSkattAFPDto?,
        val borINorge: Boolean,
    ) : FagsystemBrevdata
}
