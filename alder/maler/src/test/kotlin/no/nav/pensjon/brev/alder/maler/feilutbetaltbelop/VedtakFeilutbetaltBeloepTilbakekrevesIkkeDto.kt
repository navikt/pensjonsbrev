package no.nav.pensjon.brev.alder.maler.feilutbetaltbelop

import no.nav.brev.brevbaker.lagSaksbehandlervalg
import no.nav.pensjon.brev.alder.model.Sakstype
import no.nav.pensjon.brev.alder.model.feilutbetaltbelop.VedtakFeilUtbetalingIngenTilbakekrevingAktsomDto
import java.time.LocalDate

fun createVedtakFeilUtbetalingIngenTilbakekrevingAktsomDto() =
    VedtakFeilUtbetalingIngenTilbakekrevingAktsomDto(
        saksbehandlerValg = lagSaksbehandlervalg("forhandsvarselSendt" to true, "paragraf2215AndrePunktum" to true, "kravFallBort" to true, "belopetIkkeIBehold" to true),
        pesysData = VedtakFeilUtbetalingIngenTilbakekrevingAktsomDto.PesysData(
            sakstype = Sakstype.ALDER,
            forhaandsvarselDato = LocalDate.of(2026, 8, 15),
            virkningFom = LocalDate.of(2025, 1, 1),
            virkningTom = LocalDate.of(2025, 12, 31),
            hjemmel = VedtakFeilUtbetalingIngenTilbakekrevingAktsomDto.Hjemmel.PARAGRAF_22_15,
        ),
    )
