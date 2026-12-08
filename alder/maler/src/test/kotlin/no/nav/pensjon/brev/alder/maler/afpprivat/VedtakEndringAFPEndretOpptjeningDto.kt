package no.nav.pensjon.brev.alder.maler.afpprivat

import no.nav.brev.brevbaker.lagSaksbehandlervalg
import no.nav.pensjon.brev.alder.model.afpprivat.OpptjeningType
import no.nav.pensjon.brev.alder.model.afpprivat.VedtakEndringAFPEndretOpptjeningDto

fun createVedtakEndringAFPEndretOpptjeningDto(): VedtakEndringAFPEndretOpptjeningDto =
    createVedtakEndringAFPEndretOpptjeningAutoDto().let {
        VedtakEndringAFPEndretOpptjeningDto(
            saksbehandlerValg = lagSaksbehandlervalg("etterbetaling" to true),
            pesysData =
                VedtakEndringAFPEndretOpptjeningDto.PesysData(
                    virkFom = it.virkFom,
                    opptjeningType = OpptjeningType.TILVEKST,
                    belopEndring = it.belopEndring,
                    afpPrivatBeregningVedVirk = it.afpPrivatBeregningVedVirk,
                    afpPrivatBeregningGjeldende = it.afpPrivatBeregningGjeldende,
                    endretOpptjening = it.endretOpptjening,
                    maanedligPensjonFoerSkattAFP = it.maanedligPensjonFoerSkattAFP,
                    borINorge = false,
                ),
        )
    }
