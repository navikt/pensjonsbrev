package no.nav.pensjon.brev.fixtures.redigerbar

import no.nav.brev.brevbaker.lagSaksbehandlervalg
import no.nav.brev.brevbaker.vilkaarligDato
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Barnetillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.BorMedTypeCode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.SivilstandTypeCode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Beregning
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Grunnlag
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Institusjonsopphold
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Kravhode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Reduksjonsgrunnlag
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Tillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Vedtak
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarResultat
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarsvurderingFullstendig
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Yrkesskade
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.UforeVedtaksinfo
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.BarnDto
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.BarnetilleggMedSammeBegrunnelsePaSammeTidDto
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.BtBegrunnelseCode
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.BarnetilleggUTDto
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.EndringUfoeretrygdV2Dto
import no.nav.pensjon.brev.fixtures.createDineRettigheterOgPlikterUforeDto
import no.nav.pensjon.brev.fixtures.createOrienteringOmRettigheterUfoereDto
import no.nav.pensjon.brev.fixtures.createPEgruppe10
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import java.time.LocalDate
import java.time.Month
import kotlin.collections.listOf

fun createEndringUfoeretrygdV2Dto() =
    EndringUfoeretrygdV2Dto(
        saksbehandlerValg = lagSaksbehandlervalg(),
        pesysData = EndringUfoeretrygdV2Dto.PesysData(
            pe = createPEgruppe10(),
            vedtaksinfo = UforeVedtaksinfo(false, LocalDate.now()),
            kravFremsattDato = LocalDate.of(2020, Month.JANUARY, 1),
            opphortEktefelletillegg = true,
            opphortGjenlevendetillegg = true,
            opphoersbegrunnelseEktefelletillegg = EndringUfoeretrygdV2Dto.Opphoersbegrunnelse(
                bruker_flyttet_ikke_avt_land = true,
                eps_flyttet_ikke_avt_land = true,
                eps_opph_ikke_avt_land = true,
                barn_flyttet_ikke_avt_land = true,
                barn_opph_ikke_avt_land = true,
            ),

            oifuVedVirkningstidspunkt = Kroner(10000),

            maanedligUfoeretrygdFoerSkatt = null,
            orienteringOmRettigheterUfoere = createOrienteringOmRettigheterUfoereDto(),
            dineRettigheterOgPlikterUfore = createDineRettigheterOgPlikterUforeDto(),

            nyeInnvilgedeBarnetillegg = listOf(
                BarnetilleggUTDto(antallBarn = 1, begrunnelse = BtBegrunnelseCode.INNVILGET, fodselsdato = LocalDate.of(1990, Month.JANUARY, 1), fom = LocalDate.of(1990, Month.JANUARY, 1)),
            ),
            avslagBarnetilleggNye = listOf(
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.ANNEN_FORLD_RETT_BT, fom = LocalDate.of(2020, Month.JANUARY, 1), tom = LocalDate.of(2020, Month.MARCH, 31),
                    barn = listOf(BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1991, Month.FEBRUARY, 2)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.BT_GITT_TIL_ANNEN, fom = LocalDate.of(2021, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 2, fodselsdato = LocalDate.of(1992, Month.MARCH, 3)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.MINDRE_ETT_AR_BT_FLT, fom = LocalDate.of(2022, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 3, fodselsdato = LocalDate.of(1990, Month.JANUARY, 1)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.BT_INNT_OVER_1G, fom = LocalDate.of(2023, Month.JANUARY, 1), tom = LocalDate.of(2023, Month.MARCH, 31),
                    barn = listOf(BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1991, Month.FEBRUARY, 2)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.BRK_FORSO_IKKE_BARN, fom = LocalDate.of(2024, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 2, fodselsdato = LocalDate.of(1992, Month.MARCH, 3)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.BRUKER_FLYTTET_IKKE_AVT_LAND, fom = LocalDate.of(2025, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 3, fodselsdato = LocalDate.of(1990, Month.JANUARY, 1)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.BARN_FLYTTET_IKKE_AVT_LAND, fom = LocalDate.of(2026, Month.JANUARY, 1), tom = LocalDate.of(1991, Month.MARCH, 31),
                    barn = listOf(BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1991, Month.FEBRUARY, 2)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.BARN_OPPH_IKKE_AVT_LAND, fom = LocalDate.of(2025, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 2, fodselsdato = LocalDate.of(1992, Month.MARCH, 3)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.IKKE_MOTTATT_DOK, fom = LocalDate.of(2024, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 3, fodselsdato = LocalDate.of(1992, Month.MARCH, 3)), BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1996, Month.DECEMBER, 3)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.ANNET_AVSLAG, fom = LocalDate.of(2023, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1992, Month.MARCH, 3)))),
            ),
            opphorteBarnetilleggNye = listOf(
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.OPPHOR_ANNEN_FORLD_RETT_BT, fom = LocalDate.of(2020, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1990, Month.JANUARY, 1)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.OPPHOR_BT_GITT_TIL_ANNEN, fom = LocalDate.of(2021, Month.JANUARY, 1), tom = LocalDate.of(2021, Month.MARCH, 31),
                    barn = listOf(BarnDto(antallBarn = 2, fodselsdato = LocalDate.of(1991, Month.FEBRUARY, 2)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.OPPHOR_BT_INNT_OVER_1G, fom = LocalDate.of(2022, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1990, Month.JANUARY, 1)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.OPPHOR_BRK_FORSO_IKKE_BARN, fom = LocalDate.of(2023, Month.JANUARY, 1), tom = LocalDate.of(2023, Month.MARCH, 31),
                    barn = listOf(BarnDto(antallBarn = 2, fodselsdato = LocalDate.of(1991, Month.FEBRUARY, 2)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.OPPHOR_BRUKER_FLYTTET_IKKE_AVT_LAND, fom = LocalDate.of(2024, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 3, fodselsdato = LocalDate.of(1992, Month.MARCH, 3)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.OPPHOR_BARN_FLYTTET_IKKE_AVT_LAND, fom = LocalDate.of(2025, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1990, Month.JANUARY, 1)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.OPPHOR_BARN_OPPH_IKKE_AVT_LAND, fom = LocalDate.of(2026, Month.JANUARY, 1), tom = LocalDate.of(2026, Month.MARCH, 31),
                    barn = listOf(BarnDto(antallBarn = 2, fodselsdato = LocalDate.of(1991, Month.FEBRUARY, 2)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.OPPHOR_IKKE_MOTTATT_DOK, fom = LocalDate.of(2025, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 3, fodselsdato = LocalDate.of(1992, Month.MARCH, 3)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.OPPHOR_BT_OVER_18, fom = LocalDate.of(2024, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1992, Month.MARCH, 3)))),
                BarnetilleggMedSammeBegrunnelsePaSammeTidDto(begrunnelse = BtBegrunnelseCode.ANNET_OPPHOR, fom = LocalDate.of(2023, Month.JANUARY, 1),
                    barn = listOf(BarnDto(antallBarn = 2, fodselsdato = LocalDate.of(1992, Month.MARCH, 3)), BarnDto(antallBarn = 1, fodselsdato = LocalDate.of(1997, Month.DECEMBER, 3)))),
            ),
            hjemler = setOf("12-8", "12-9", "12-10", "12-11", "12-12", "12-13", "12-14", "12-15", "12-16"),
            harVTA = false,
            harAlderspensjonLopendeEllerTilBehandling = true,
            brukersSivilstand = SivilstandTypeCode.GIFT,
            benyttetSivilstand = BorMedTypeCode.J_EKTEF,
            antallBeregningsperioder = 1,
            krav = Kravhode(
                virkFom = LocalDate.of(2020, Month.JANUARY, 1),
                mottattDato = LocalDate.of(2020, Month.JANUARY, 1),
                kravFremsattDato = LocalDate.of(2020, Month.JANUARY, 1),
                arsak = Kravhode.Arsak.ANNEN,
                konvertertFraUforepensjon = false,
                kravGjelder = Kravhode.KravGjelder.ANNEN,
                harBtKravlinje = false,
            ),
            vedtak = Vedtak(
                virkFom = LocalDate.of(2024, Month.JANUARY, 1),
                virkningsdatoTidligereMnd = false,
                vedtakFattetDatoEllerIdag = LocalDate.now(),
            ),
            beregning = Beregning(
                virkFom = LocalDate.of(2020, Month.JANUARY, 1),
                uforegrad = 100,
                uforetidspunkt = LocalDate.of(2020, Month.JANUARY, 1),
                utbetalingsgrad = 100,
                totalNetto = Kroner(1231),
                totalBrutto = Kroner(1500),
                belopHarOkt = true,
                belopErRedusert = false,
                beregningsresultatTilRevurderingTotalNetto = Kroner(1000),
                bunnfradrag = Kroner(1913),
                reduksjonsprosent = 5.0,
                fribelop = Kroner(5000),
                oifu = Kroner(10000),
                oieu = Kroner(8000),
                forventetInntekt = Kroner(9000),
                inntektstak = Kroner(400000),
                nettoUT = Kroner(1100),
                nettoUTAkk = Kroner(11000),
                nettoUTRestAr = Kroner(2200),
                mottarMinsteytelse = false,
                minsteytelseSats = 3.0,
                yrkesskadeBest = false,
                grunnbelop = Kroner(1010),
                anvendtTrygdetid = 40,
            ),
            grunnlag = Grunnlag(
                borIUtlandet = false,
                epsBrukerBorMed = Grunnlag.Eps.EKTEFELLE,
                anvendtSivilstand = Grunnlag.AnvendtSivilstandCode.BOR_MED_EKTEFELLE,
                harVTA = false,
            ),
            institusjonsopphold = Institusjonsopphold(
                erAnvendt = false,
                type = null,
                fasteUtgifter = Kroner(30),
                reduksjonsperioder = listOf(
                    Institusjonsopphold.Reduksjonsperiode(
                        forsorgeransvar = true,
                        fomDato = LocalDate.of(2020, Month.JANUARY, 1),
                    ),
                ),
                allePerioderHarForsorgeransvar = true,
                ingenPerioderHarForsorgeransvar = false,
                forstePeriodeHarForsorgeransvar = true,
                sistePeriodeHarForsorgeransvar = false,
            ),
            reduksjonsgrunnlag = Reduksjonsgrunnlag(
                sumUtBt = Kroner(8511),
                gradertOppjustertIFU = Kroner(1938),
                barnetilleggRegelverkType = Reduksjonsgrunnlag.BarnetilleggRegelverkTypeCode.OVERGANGSREGLER_2016,
                sumBruttoFoerReduksjonBt = Kroner(8752),
                sumBruttoEtterReduksjonBt = Kroner(8510),
                andelYtelseAvOIFU = 25.5,
            ),
            tillegg = Tillegg(
                ektefelletilleggInnvilget = true,
                gjenlevendetilleggInnvilget = false,
                nyttGjenlevendetillegg = false,
                ektefelletilleggNetto = Kroner(0),
                gjenlevendetilleggNetto = Kroner(0),
            ),
            barnetillegg = Barnetillegg(
                btFellesbarn = Barnetillegg.BarnetilleggFellesbarn(
                    innvilget = true,
                    netto = Kroner(1200),
                    brutto = Kroner(9832),
                    justeringsbelopPerAr = Kroner(1110),
                    inntektAnnenForelder = Kroner(1205),
                    brukersInntektTilAvkorting = Kroner(1201),
                    inntektstak = Kroner(1114),
                    fradrag = Kroner(3802),
                    fribelop = Kroner(1204),
                    inntektBruktIAvkorting = Kroner(1202),
                    belopFratrukketAnnenForeldersInntekt = Kroner(1203),
                    antallBarn = 2,
                ),
                btSerkullsbarn = Barnetillegg.BarnetilleggSerkullsbarn(
                    innvilget = false,
                    netto = Kroner(8450),
                    brutto = Kroner(19113),
                    justeringsbelopPerAr = Kroner(1110),
                    inntektstak = Kroner(1114),
                    fradrag = Kroner(19112),
                    fribelop = Kroner(8452),
                    inntektBruktIAvkorting = Kroner(8451),
                    antallBarn = 2,
                ),
                antallForekomsterAvBarnetillegg = 1,
                btFellesbarnBelopEndret = false,
                btSerkullsbarnBelopEndret = false,
            ),
            vilkarsvurdering = VilkarsvurderingFullstendig(
                virkningstidspunkt = LocalDate.of(2020, Month.FEBRUARY, 12),
                virkningstidspunktBegrunnelse = VilkarsvurderingFullstendig.VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_2,
                uforetidspunkt = vilkaarligDato.minusYears(5),
                uforegrad = 100,
                ifuInntekt = Kroner(9938),
                ifuBegrunnelse = null,
                ieuInntekt = Kroner(9939),
                ieuBegrunnelse = null,
                ungUforResultat = VilkarResultat.IKKE_OPPFYLT,
                nedsattInntektsevneResultat = VilkarResultat.OPPFYLT,
                yrkesskadeResultat = VilkarResultat.IKKE_OPPFYLT,
                yrkesskadeBegrunnelse = VilkarsvurderingFullstendig.YrkesskadeBegrunnelse.STDBEGR_12_17_1_O_1,
            ),
            yrkesskade = Yrkesskade(
                skadetidspunkt = LocalDate.of(2020, Month.JANUARY, 1),
                yrkesskadegrad = 29,
                inntektVedSkadetidspunkt = Kroner(1010),
                inntektVedSkadetidspunktBegrunnelse = null,
            ),
        ),
    )
