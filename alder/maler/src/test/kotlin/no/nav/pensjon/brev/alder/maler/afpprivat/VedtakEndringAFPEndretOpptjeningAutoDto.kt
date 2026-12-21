package no.nav.pensjon.brev.alder.maler.afpprivat

import no.nav.pensjon.brev.alder.model.BeloepEndring
import no.nav.pensjon.brev.alder.model.afpprivat.AFPPrivatBeregning
import no.nav.pensjon.brev.alder.model.afpprivat.OpptjeningInfo
import no.nav.pensjon.brev.alder.model.afpprivat.OpptjeningType
import no.nav.pensjon.brev.alder.model.afpprivat.VedtakEndringAFPEndretOpptjeningAutoDto
import no.nav.pensjon.brev.alder.model.vedlegg.MaanedligPensjonFoerSkattAFPDto
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import java.time.LocalDate

fun createVedtakEndringAFPEndretOpptjeningAutoDto(
    belopEndring: BeloepEndring = BeloepEndring.ENDR_OKT,
): VedtakEndringAFPEndretOpptjeningAutoDto =
    VedtakEndringAFPEndretOpptjeningAutoDto(
        virkFom = LocalDate.of(2024, 7, 1),
        opptjeningType = OpptjeningType.KORRIGERING,
        belopEndring = belopEndring,
        afpPrivatBeregningVedVirk = AFPPrivatBeregning(totalPensjon = Kroner(5678), kompensasjonstillegg = Kroner(100)),
        afpPrivatBeregningGjeldende = AFPPrivatBeregning(totalPensjon = Kroner(5678), kompensasjonstillegg = Kroner(100)),
        endretOpptjening =
            OpptjeningInfo(
                sisteGyldigeOpptjeningsAar = 2022,
                antallAarEndretOpptjening = 2,
                endretOpptjeningsAar = listOf(2023, 2020, 2021),
            ),
        maanedligPensjonFoerSkattAFP =
            createMaanedligPensjonFoerSkattAFPDto(belopEndring),
        borINorge = true,
        harEtterbetaling = true,
        forsteEtterbetalingsDato = LocalDate.of(2024, 7, 1),
    )

internal fun createMaanedligPensjonFoerSkattAFPDto(
    belopEndring: BeloepEndring = BeloepEndring.ENDR_OKT,
): MaanedligPensjonFoerSkattAFPDto = MaanedligPensjonFoerSkattAFPDto(
    belopEndring = belopEndring,
    afpPrivatBeregningGjeldende =
        MaanedligPensjonFoerSkattAFPDto.AFPPrivatBeregning(
            datoFom = LocalDate.of(2024, 7, 1),
            datoTil = null,
            afpLivsvarigNetto = Kroner(10),
            kronetilleggNetto = Kroner(20),
            komptilleggNetto = Kroner(30),
            totalPensjon = Kroner(60),
        ),
    krav =
        MaanedligPensjonFoerSkattAFPDto.Krav(
            virkDatoFom = LocalDate.of(2024, 7, 1),
        ),
    afpPrivatBeregningListe =
        MaanedligPensjonFoerSkattAFPDto.AFPPrivatBeregningListe(
            antallBeregningsperioder = 4,
            afpPrivatBeregningListe =
                listOf(
                    MaanedligPensjonFoerSkattAFPDto.AFPPrivatBeregning(
                        datoFom = LocalDate.of(2023, 6, 1),
                        datoTil = LocalDate.of(2023, 12, 31),
                        afpLivsvarigNetto = Kroner(100),
                        kronetilleggNetto = Kroner(200),
                        komptilleggNetto = Kroner(300),
                        totalPensjon = Kroner(600),
                    ),
                    MaanedligPensjonFoerSkattAFPDto.AFPPrivatBeregning(
                        datoFom = LocalDate.of(2024, 1, 1),
                        datoTil = LocalDate.of(2024, 4, 30),
                        afpLivsvarigNetto = Kroner(110),
                        kronetilleggNetto = Kroner(200),
                        komptilleggNetto = Kroner(300),
                        totalPensjon = Kroner(610),
                    ),
                    MaanedligPensjonFoerSkattAFPDto.AFPPrivatBeregning(
                        datoFom = LocalDate.of(2024, 5, 1),
                        datoTil = LocalDate.of(2024, 6, 30),
                        afpLivsvarigNetto = Kroner(120),
                        kronetilleggNetto = Kroner(210),
                        komptilleggNetto = Kroner(300),
                        totalPensjon = Kroner(630),
                    ),
                    MaanedligPensjonFoerSkattAFPDto.AFPPrivatBeregning(
                        datoFom = LocalDate.of(2024, 7, 1),
                        datoTil = null,
                        afpLivsvarigNetto = Kroner(10),
                        kronetilleggNetto = Kroner(20),
                        komptilleggNetto = Kroner(30),
                        totalPensjon = Kroner(60),
                    ),
                ),
        ),
)
