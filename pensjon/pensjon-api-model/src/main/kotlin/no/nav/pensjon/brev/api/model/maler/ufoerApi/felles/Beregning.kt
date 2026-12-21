package no.nav.pensjon.brev.api.model.maler.ufoerApi.felles

import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import java.time.LocalDate

data class Beregning(
    val virkFom: LocalDate,
    val uforegrad: Int,
    val uforetidspunkt: LocalDate,
    val utbetalingsgrad: Int,

    val totalNetto: Kroner,
    val totalBrutto: Kroner,
    val belopHarOkt: Boolean,
    val belopErRedusert: Boolean,
    val beregningsresultatTilRevurderingTotalNetto: Kroner?,

    val fribelop: Kroner,
    val bunnfradrag: Kroner,
    val reduksjonsprosent: Double,
    val oifu: Kroner,
    val oieu: Kroner,
    val forventetInntekt: Kroner,
    val inntektstak: Kroner,

    val nettoUT: Kroner,
    val nettoUTAkk: Kroner,
    val nettoUTRestAr: Kroner,

    val mottarMinsteytelse: Boolean,
    val minsteytelseSats: Double,

    val yrkesskadeBest: Boolean,

    val grunnbelop: Kroner,

    val anvendtTrygdetid: Int
)