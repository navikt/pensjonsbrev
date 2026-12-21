package no.nav.pensjon.brev.api.model.maler.legacy.redigerbar

import no.nav.pensjon.brev.api.model.maler.FagsystemBrevdata
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevdata
import no.nav.pensjon.brev.api.model.maler.SaksbehandlervalgIDSL
import no.nav.pensjon.brev.api.model.maler.legacy.pegruppe10.PEgruppe10
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Barnetillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Beregning
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.BorMedTypeCode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Grunnlag
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Institusjonsopphold
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Kravhode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Reduksjonsgrunnlag
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.SivilstandTypeCode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Tillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.UforeVedtaksinfo
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Vedtak
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarsvurderingFullstendig
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Yrkesskade
import no.nav.pensjon.brev.api.model.vedlegg.DineRettigheterOgPlikterUforeDto
import no.nav.pensjon.brev.api.model.vedlegg.MaanedligUfoeretrygdFoerSkattDto
import no.nav.pensjon.brev.api.model.vedlegg.OrienteringOmRettigheterUfoereDto
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import java.time.LocalDate

data class EndringUfoeretrygdV2Dto(
    override val saksbehandlerValg: SaksbehandlervalgIDSL,
    override val pesysData: PesysData,
) : RedigerbarBrevdata<EndringUfoeretrygdV2Dto.PesysData> {
    data class PesysData(
        val pe: PEgruppe10,
        val vedtaksinfo: UforeVedtaksinfo,
        val kravFremsattDato: LocalDate?,

        val oifuVedVirkningstidspunkt: Kroner?,

        val opphortEktefelletillegg: Boolean,
        val opphortGjenlevendetillegg: Boolean,
        val opphoersbegrunnelseEktefelletillegg: Opphoersbegrunnelse,

        val maanedligUfoeretrygdFoerSkatt: MaanedligUfoeretrygdFoerSkattDto?,
        val orienteringOmRettigheterUfoere: OrienteringOmRettigheterUfoereDto,
        val dineRettigheterOgPlikterUfore: DineRettigheterOgPlikterUforeDto,

        val nyeInnvilgedeBarnetillegg: List<BarnetilleggUTDto> = emptyList(),
        val nyeAvslagBarnetillegg: List<BarnetilleggUTDto> = emptyList(),
        val nyeOpphorteBarnetillegg: List<BarnetilleggUTDto> = emptyList(),

        val avslagBarnetilleggNye: List<BarnetilleggMedSammeBegrunnelsePaSammeTidDto> = emptyList(),
        val opphorteBarnetilleggNye: List<BarnetilleggMedSammeBegrunnelsePaSammeTidDto> = emptyList(),

        val harVTA: Boolean,
        val hjemler: Set<String>,

        val harAlderspensjonLopendeEllerTilBehandling: Boolean,

        val brukersSivilstand: SivilstandTypeCode,
        val benyttetSivilstand: BorMedTypeCode?,

        val antallBeregningsperioder: Int,

        val krav: Kravhode,
        val vedtak: Vedtak,
        val beregning: Beregning,
        val grunnlag: Grunnlag,
        val institusjonsopphold: Institusjonsopphold,
        val reduksjonsgrunnlag: Reduksjonsgrunnlag? = null,
        val tillegg: Tillegg,
        val barnetillegg: Barnetillegg,
        val vilkarsvurdering: VilkarsvurderingFullstendig,
        val yrkesskade: Yrkesskade?,
    ) : FagsystemBrevdata

    data class Opphoersbegrunnelse(
        val bruker_flyttet_ikke_avt_land: Boolean,
        val eps_flyttet_ikke_avt_land: Boolean,
        val eps_opph_ikke_avt_land: Boolean,
        val barn_flyttet_ikke_avt_land: Boolean,
        val barn_opph_ikke_avt_land: Boolean,
    )
}
