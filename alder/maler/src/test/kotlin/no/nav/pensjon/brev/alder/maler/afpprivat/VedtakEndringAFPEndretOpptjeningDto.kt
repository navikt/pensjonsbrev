package no.nav.pensjon.brev.alder.maler.afpprivat

import no.nav.brev.brevbaker.lagSaksbehandlervalg
import no.nav.pensjon.brev.alder.model.afpprivat.VedtakEndringAFPEndretOpptjeningDto

fun createVedtakEndringAFPEndretOpptjeningDto(): VedtakEndringAFPEndretOpptjeningDto =
    createVedtakEndringAFPEndretOpptjeningAutoDto().let {
        VedtakEndringAFPEndretOpptjeningDto(
            saksbehandlerValg = lagSaksbehandlervalg(),
            pesysData =
                VedtakEndringAFPEndretOpptjeningDto.PesysData(
                    virkFom = it.virkFom,
                    opptjeningType = it.opptjeningType,
                    belopEndring = it.belopEndring,
                    afpPrivatBeregningVedVirk = it.afpPrivatBeregningVedVirk,
                    afpPrivatBeregningGjeldende = it.afpPrivatBeregningGjeldende,
                    endretOpptjening = it.endretOpptjening,
                    maanedligPensjonFoerSkattAFP = it.maanedligPensjonFoerSkattAFP,
                    borINorge = it.borINorge,
                    harEtterbetaling = it.harEtterbetaling,
                    forsteEtterbetalingsDato = it.forsteEtterbetalingsDato,
                ),
        )
    }
