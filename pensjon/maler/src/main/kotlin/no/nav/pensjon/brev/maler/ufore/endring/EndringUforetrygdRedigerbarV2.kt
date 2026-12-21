package no.nav.pensjon.brev.maler.ufore.endring

import no.nav.pensjon.brev.api.model.Sakstype
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.EndringUfoeretrygdV2Dto
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.opphoersbegrunnelse.barn_flyttet_ikke_avt_land
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.opphoersbegrunnelse.bruker_flyttet_ikke_avt_land
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.opphoersbegrunnelse.eps_flyttet_ikke_avt_land
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.opphoersbegrunnelse.eps_opph_ikke_avt_land
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.BorMedTypeCode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Grunnlag.AnvendtSivilstandCode.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Kravhode.Arsak
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Kravhode.KravGjelder
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Institusjonsopphold.JustertPeriodeCode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.SivilstandTypeCode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarResultat
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarsvurderingFullstendig.InntektEtterUforhetBegrunnelse
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarsvurderingFullstendig.InntektForUforhetBegrunnelse
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarsvurderingFullstendig.InntektVedSkadetidspunktBegrunnelse
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarsvurderingFullstendig.VirkningstidspunktBegrunnelse
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.antallForekomsterAvBarnetillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.barnetilleggFellesbarn.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.barnetilleggSerkullsbarn.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.btFellesbarn
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.btSerkullsbarn
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.beregning.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.grunnlag.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.institusjonsopphold.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.kravhode.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.reduksjonsgrunnlag.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.tillegg.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.vedtak.vedtakFattetDatoEllerIdag
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.vedtak.virkFom
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.vilkarsvurderingFullstendig.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.yrkesskade.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.uforeVedtaksinfo.virkningsdatoTidligereMnd
import no.nav.pensjon.brev.maler.FeatureToggles
import no.nav.pensjon.brev.maler.fraser.common.Constants.NAV_URL
import no.nav.pensjon.brev.maler.fraser.common.Felles
import no.nav.pensjon.brev.maler.legacy.*
import no.nav.pensjon.brev.maler.legacy.vedlegg.OPPLYSNINGER_OM_BEREGNINGEN_BOKMAL
import no.nav.pensjon.brev.maler.legacy.vedlegg.OPPLYSNINGER_OM_BEREGNINGEN_NYNORSK
import no.nav.pensjon.brev.maler.legacy.vedlegg.vedleggOpplysningerBruktIBeregningUTLegacy
import no.nav.pensjon.brev.maler.ufore.endring.bunnfradragNesteAr.BegrensetFribelopTekst
import no.nav.pensjon.brev.maler.ufore.fraser.Barnetillegg
import no.nav.pensjon.brev.maler.ufore.fraser.Ufoeretrygd
import no.nav.pensjon.brev.maler.ufore.vedlegg.vedleggDineRettigheterOgPlikterUfoere
import no.nav.pensjon.brev.maler.ufore.vedlegg.vedleggDineRettigheterOgPlikterUfore
import no.nav.pensjon.brev.maler.ufore.extensions.*
import no.nav.pensjon.brev.maler.ufore.vedlegg.vedleggMaanedligUfoeretrygdFoerSkatt
import no.nav.pensjon.brev.model.Brevkategori
import no.nav.pensjon.brev.model.format
import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Text.FontType
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Language.Nynorsk
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.TemplateRootScope.RedigerbartVedlegg
import no.nav.pensjon.brev.template.dsl.expression.*
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brev.template.saksbehandlervalg
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import java.time.LocalDate

@TemplateModelHelpers
object EndringUforetrygdRedigerbarV2 : RedigerbarTemplate<EndringUfoeretrygdV2Dto> {

    override val kode = Pesysbrevkoder.Redigerbar.UT_ENDRING_UFOERETRYGD_V2
    override val kategori = Brevkategori.VEDTAK_ENDRING_OG_REVURDERING
    override val brevkontekst = TemplateDescription.Brevkontekst.VEDTAK
    override val sakstyper = setOf(Sakstype.UFOREP)
    override val featureToggle = FeatureToggles.endringUforetrygdV2.toggle

    override val template = createTemplate(
        languages = languages(Bokmal, Nynorsk),
        letterMetadata = LetterMetadata(
            displayTitle = "Vedtak - endring av uføretrygd",
            distribusjonstype = LetterMetadata.Distribusjonstype.VEDTAK,
            brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
        )
    ) {
        val visTekstOmRenter = saksbehandlervalg("visTekstOmRenter", "Informasjon om renter på etterbetaling").bool()

        val pe = pesysData.pe

        val kravarsak = pesysData.krav.arsak
        val kravGjelder = pesysData.krav.kravGjelder
        val harBtKravlinje = pesysData.krav.harBtKravlinje
        val harLopendeAlderspensjon = pesysData.harAlderspensjonLopendeEllerTilBehandling //se gradsøkning
        val brukersSivilstand = pesysData.brukersSivilstand
        val benyttetSivilstand = pesysData.benyttetSivilstand
        val mndVirkningstidspunkt = pesysData.krav.virkFom.month //endrer til krav: dette brukes allerede i økning, ser ingen grunn til at beregningsperiode skal ha noe riktigere dato her
        val yrkesskadeBegrunnelse = pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_vilkar_yrkesskadebegrunnelse() //TODO: pe. stdbegr_12_17_3_1 brukes bare på beregningsvilkåret INNTEKT_SKADETIDSPKT, ikke yrkesskadevilkåret, så sjekken slår trolig aldri til. Avklar med fag om den skal bruke ivsBegrunnelse
        val virkningstidspunktBegrunnelse = pesysData.vilkarsvurdering.virkningstidspunktBegrunnelse
        val totalBrutto = pe.vedtaksdata_beregningsdata_beregningufore_total() //TODO: pe. Beregning mangler totalt bruttobeløp
        val belopRedusert = pe.vedtaksdata_beregningsdata_beregningufore_belopredusert() //TODO: pe. Beregning har bare belopHarOkt, ikke belopRedusert
        val antallBeregningsperioder = pe.vedtaksdata_beregningsdata_beregningantallperioder() //TODO: pe. Beregning mangler antall beregningsperioder
        val utOrdinerNetto = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_netto() //TODO: pe. Beregning mangler netto for ordinær uføretrygd
        val utOrdinerNettoAkk = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_nettoakk() //TODO: pe. Beregning mangler akkumulert netto for ordinær uføretrygd
        val nettoAkkPlussNettoRestAr = pe.ut_nettoakk_pluss_nettorestar() //TODO: pe. Beregning mangler akkumulert netto og netto for resten av året
        val minsteytelseSats = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_minsteytelse_sats() //TODO: pe. Beregning mangler minsteytelsessats
        val mottarMinsteytelse = pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_mottarminsteytelse() //TODO: pe. Beregning mangler om bruker mottar minsteytelse
        val forventetInntekt = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_forventetinntekt() //TODO: pe. Beregning mangler forventet inntekt fra avkortningsinformasjon
        val oieu = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_oieu() //TODO: pe. Beregning mangler oieu (har bare oifu)
        val inntektstak = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_inntektstak() //TODO: pe. Beregning mangler inntektstak for ordinær uføretrygd
        val etNetto = pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_ektefelletillegg_etnetto() //TODO: pe. Tillegg mangler nettobeløp for ektefelletillegg
        val gjtNetto = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_gjenlevendetillegg_gtnetto() //TODO: pe. Tillegg mangler nettobeløp for gjenlevendetillegg
        val btfbBelopGammel = pe.vedtaksdata_beregningsdata_beregningufore_belopsendring_barnetilleggfellesyk_belopgammelbtfb() //TODO: pe. Barnetillegg mangler beløpsendring (gammelt/nytt beløp)
        val btfbBelopNy = pe.vedtaksdata_beregningsdata_beregningufore_belopsendring_barnetilleggfellesyk_belopnybtfb() //TODO: pe. Barnetillegg mangler beløpsendring (gammelt/nytt beløp)
        val btsbBelopGammel = pe.vedtaksdata_beregningsdata_beregningufore_belopsendring_barnetilleggserkullyk_belopgammelbtsb() //TODO: pe. Barnetillegg mangler beløpsendring (gammelt/nytt beløp)
        val btsbBelopNy = pe.vedtaksdata_beregningsdata_beregningufore_belopsendring_barnetilleggserkullyk_belopnybtsb() //TODO: pe. Barnetillegg mangler beløpsendring (gammelt/nytt beløp)
        val virkningbegrunnelseStdbegr_22_12_1_5 = virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_5)

        val kravMottattDato = pesysData.krav.mottattDato
        val brukerKonvertertUp = pesysData.krav.konvertertFraUforepensjon
        val onsketvirkningsdato = pesysData.krav.virkFom
        val virkningFom = pesysData.vedtak.virkFom

        val borIUtlandet = pesysData.grunnlag.borIUtlandet
        val epsBorMedBokmal = pesysData.grunnlag.epsBorMedBmEntall()
        val epsBorMedNynorsk = pesysData.grunnlag.epsBorMedNnEntall()
        val sivilstandAnvendt = pesysData.grunnlag.anvendtSivilstand

        val ifuInntekt = pesysData.vilkarsvurdering.ifuInntekt
        val ifuBegrunnelse = pesysData.vilkarsvurdering.ifuBegrunnelse
        val ieuInntekt = pesysData.vilkarsvurdering.ieuInntekt
        val ieuBegrunnelse = pesysData.vilkarsvurdering.ieuBegrunnelse
        val uforegradFraVilkar = pesysData.vilkarsvurdering.uforegrad
        val uforetidspunkt = pesysData.vilkarsvurdering.uforetidspunkt
        val yrkesskadeResultat = pesysData.vilkarsvurdering.yrkesskadeResultat
        val ungUforResultat = pesysData.vilkarsvurdering.ungUforResultat
        val nedsattInntektsevneResultat = pesysData.vilkarsvurdering.nedsattInntektsevneResultat
        val virkningstidspunktEtter2016 = pesysData.vilkarsvurdering.virkningstidspunkt.greaterThan(LocalDate.of(2016, 1, 1))//TODO burde denne være større eller lik?

        val ivsBegrunnelse = pesysData.yrkesskade.safe { this.inntektVedSkadetidspunktBegrunnelse }
        val skadetidspunkt = pesysData.yrkesskade.safe { this.skadetidspunkt }.ifNull(localDateNow)
        val inntektVedSkadetidspunkt = pesysData.yrkesskade.safe { this.inntektVedSkadetidspunkt }.ifNull(Kroner(0))
        val yrkesskadegrad = pesysData.yrkesskade.safe { this.yrkesskadegrad }.ifNull(0)

        val uforegradFraBeregning = pesysData.beregning.uforegrad
        val utbetalingsgrad = pesysData.beregning.utbetalingsgrad
        val grunnbelop = pesysData.beregning.grunnbelop
        val totalNetto = pesysData.beregning.totalNetto
        val totalNettoTilRevurdering = pesysData.beregning.beregningsresultatTilRevurderingTotalNetto.ifNull(Kroner(0))
        val belopOkt = pesysData.beregning.belopHarOkt
        val yrkesskadeBest = pesysData.beregning.yrkesskadeBest
        val bunnfradrag = pesysData.beregning.bunnfradrag
        val bunnfradragUnderInntektstak = bunnfradrag.lessThan(inntektstak)
        val reduksjonsprosent = pesysData.beregning.reduksjonsprosent

        val ektefelletilleggInnvilget = pesysData.tillegg.ektefelletilleggInnvilget
        val gjenlevendetilleggInnvilget = pesysData.tillegg.gjenlevendetilleggInnvilget
        val nyttGjenlevendetillegg = pesysData.tillegg.nyttGjenlevendetillegg

        val oifuKroner = pesysData.oifuVedVirkningstidspunkt.ifNull(Kroner(0))
        val oifuMerEnnIfu = oifuKroner.greaterThan(ifuInntekt)

        val antallInnvilgedeBtKravlinjer = pesysData.barnetillegg.antallForekomsterAvBarnetillegg
        val btsbInnvilget = pesysData.barnetillegg.serkullsbarnInnvilget()
        val btfbInnvilget = pesysData.barnetillegg.fellesbarnInnvilget()
        val barnetilleggInnvilget = btsbInnvilget or btfbInnvilget
        val antallBarnFelles = pesysData.barnetillegg.btFellesbarn.safe { antallBarn }.ifNull(0)
        val antallBarnSerkull = pesysData.barnetillegg.btSerkullsbarn.safe { antallBarn }.ifNull(0)
        val barnetBarnaFelles = ifElse(antallBarnFelles.equalTo(1), "barnet".expr(), ifElse(antallBarnFelles.greaterThan(1), "barna".expr(), "".expr()))
        val barnetBarnaSerkull = ifElse(antallBarnSerkull.equalTo(1), "barnet".expr(), ifElse(antallBarnSerkull.greaterThan(1), "barna".expr(), "".expr()))

        val btfbNetto = pesysData.barnetillegg.btFellesbarn.safe { netto }.ifNull(Kroner(0))
        val btfbNetto0 = btfbNetto.equalTo(0)
        val btfbBrutto = pesysData.barnetillegg.btFellesbarn.safe { brutto }.ifNull(Kroner(0))
        val btfbFribelop = pesysData.barnetillegg.btFellesbarn.safe { fribelop }.ifNull(Kroner(0))
        val btfbFradrag = pesysData.barnetillegg.btFellesbarn.safe { fradrag }.ifNull(Kroner(0))
        val btfbFradrag0 = btfbFradrag.equalTo(0)
        val btfbInntektstak = pesysData.barnetillegg.btFellesbarn.safe { this.inntektstak }.ifNull(Kroner(0))
        val btfbJusteringsbelopPerAr = pesysData.barnetillegg.btFellesbarn.safe { justeringsbelopPerAr }.ifNull(Kroner(0))
        val btfbJusteringsbelopPerAr0 = btfbJusteringsbelopPerAr.equalTo(0)
        val btfbBrukersInntektTilAvkortning = pesysData.barnetillegg.btFellesbarn.safe { brukersInntektTilAvkorting }.ifNull(Kroner(0))
        val btfbInntektAnnenForelder = pesysData.barnetillegg.btFellesbarn.safe { inntektAnnenForelder }.ifNull(Kroner(0))
        val btfbBelopFratrukketAnnenForeldersInntekt = pesysData.barnetillegg.btFellesbarn.safe { belopFratrukketAnnenForeldersInntekt }.ifNull(Kroner(0))
        val btfbInntektBruktIAvkortning = pesysData.barnetillegg.btFellesbarn.safe { inntektBruktIAvkorting }.ifNull(Kroner(0))
        val btfbInntektHoyereLavere = hoyereLavere(btfbInntektBruktIAvkortning.greaterThan(btfbFribelop))

        val btsbNetto = pesysData.barnetillegg.btSerkullsbarn.safe { netto }.ifNull(Kroner(0))
        val btsbNetto0 = btsbNetto.equalTo(0)
        val btsbBrutto = pesysData.barnetillegg.btSerkullsbarn.safe { brutto }.ifNull(Kroner(0))
        val btsbFribelop = pesysData.barnetillegg.btSerkullsbarn.safe { fribelop }.ifNull(Kroner(0))
        val btsbFradrag = pesysData.barnetillegg.btSerkullsbarn.safe { fradrag }.ifNull(Kroner(0))
        val btsbFradrag0 = btsbFradrag.equalTo(0)
        val btsbInntektstak = pesysData.barnetillegg.btSerkullsbarn.safe { this.inntektstak }.ifNull(Kroner(0))
        val btsbJusteringsbelopPerAr = pesysData.barnetillegg.btSerkullsbarn.safe { justeringsbelopPerAr }.ifNull(Kroner(0))
        val btsbJusteringsbelopPerAr0 = btsbJusteringsbelopPerAr.equalTo(0)
        val btsbInntektBruktIAvkortning = pesysData.barnetillegg.btSerkullsbarn.safe { inntektBruktIAvkorting }.ifNull(Kroner(0))
        val btsbInntektHoyereLavere = hoyereLavere(btsbInntektBruktIAvkortning.greaterThan(btsbFribelop))
        val btsbNettoLikBrutto = btsbNetto.equalTo(btsbBrutto)

        val btsbInnvilgetIkkeBtfb = btsbInnvilget and not(btfbInnvilget)
        val btsbInnvilgetOgJustert = btsbInnvilget and btsbJusteringsbelopPerAr.notEqualTo(0)
        val btsbOgBtfbInnvilget = btsbInnvilget and btfbInnvilget
        val tbu1286Del1 = btsbOgBtfbInnvilget and ((btsbNetto.notEqualTo(0) and btsbJusteringsbelopPerAr0) or (btfbNetto.notEqualTo(0) and btfbJusteringsbelopPerAr0))
        val tbu1286Del2 = btsbOgBtfbInnvilget and btfbJusteringsbelopPerAr.notEqualTo(0)
        val tbu1286Del3 = btsbOgBtfbInnvilget and btsbJusteringsbelopPerAr.notEqualTo(0)

        val sumBruttoForReduksjonBt = pesysData.reduksjonsgrunnlag.safe { sumBruttoFoerReduksjonBt }.ifNull(Kroner(0))
        val sumBruttoEtterReduksjonBt = pesysData.reduksjonsgrunnlag.safe { this.sumBruttoEtterReduksjonBt }.ifNull(Kroner(0))

        val instoppholdtype = pesysData.institusjonsopphold.type
        val instoppholdanvendt = pesysData.institusjonsopphold.erAnvendt
        val fasteUtgifterInstopphold = pesysData.institusjonsopphold.fasteUtgifter
        val forsorgeransvarInstopphold = pesysData.institusjonsopphold.forstePeriodeHarForsorgeransvar
        val forsorgeransvarAllePerioder = pesysData.institusjonsopphold.allePerioderHarForsorgeransvar
        val forsorgeransvarIngenPerioder = pesysData.institusjonsopphold.ingenPerioderHarForsorgeransvar
        val forsorgeransvarSistePeriode = pesysData.institusjonsopphold.sistePeriodeHarForsorgeransvar

        val txtOgEllerEktefelle = ifElse(ektefelletilleggInnvilget, " og/eller ektefelle", "")

        val endringIBelopUt = belopOkt or belopRedusert

        val storstAvOieuOgForventetInntekt = ifElse(oieu.greaterThan(forventetInntekt), oieu, forventetInntekt)

        title {
            showIf(kravarsak.equalTo(Arsak.SOKNAD_BT) and pesysData.nyeInnvilgedeBarnetillegg.isNotEmpty()) {
                text(
                    bokmal { +"Nav har innvilget søknaden din om barnetillegg" },
                    nynorsk { +"Nav har innvilga søknaden din om barnetillegg" },
                )
            }.orShow {
                text(
                    bokmal { +"Nav har endret uføretrygden din" },
                    nynorsk { +"Nav har endra uføretrygda di" },
                )
            }
        }
        outline {
            showIf(
                gjenlevendetilleggInnvilget.not() and
                        kravGjelder.isNotAnyOf(KravGjelder.SOK_UU, KravGjelder.SOK_YS) and
                        kravarsak.isNotAnyOf(Arsak.ENDRING_IFU, Arsak.ENDRET_INNTEKT, Arsak.BARN_ENDRET_INNTEKT, Arsak.EPS_ENDRET_INNTEKT, Arsak.BEGGE_FOR_END_IN, Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD, Arsak.OMGJ_ETTER_KLAGE, Arsak.OMGJ_ETTER_ANKE)
            ) {
                paragraph {
                    text(
                        bokmal { +"Vi har endret uføretrygden din fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har endra uføretrygda di frå " + onsketvirkningsdato.format() + "." }
                    )
                }
            }

            showIf((pesysData.nyeInnvilgedeBarnetillegg.isNotEmpty())) {
                paragraph {
                    showIf(kravarsak.equalTo(Arsak.SOKNAD_BT)) {
                        text(
                            bokmal { +"Vi har innvilget søknaden din om barnetillegg som vi mottok " + kravMottattDato.format() + ". Du er innvilget barnetillegg i uføretrygden din for" },
                            nynorsk { +"Vi har innvilga søknaden din om barnetillegg som vi fekk " + kravMottattDato.format() + ". Du er innvilga barnetillegg i uføretrygda di for" },
                        )
                    } orShow {
                        text(
                            bokmal { +"Barnetillegget i uføretrygden din er endret for" },
                            nynorsk { +"Barnetillegget i uføretrygda di er endra for" },
                        )
                    }
                    includePhrase(Felles.TextOrList(pesysData.nyeInnvilgedeBarnetillegg.map(BarnetilleggFormatter), 0))

                    showIf(btfbInnvilget and btfbNetto0 and (not(btsbInnvilget) or btsbNetto0)) {
                        text(
                            bokmal { +" Tillegget blir ikke utbetalt fordi inntekten til deg og din " + epsBorMedBokmal + " er over grensen for å få utbetalt barnetillegg." },
                            nynorsk { +" Tillegget blir ikkje utbetalt, fordi inntekta til deg og " + epsBorMedNynorsk + " din er over grensa for å få utbetalt barnetillegg." },
                        )
                    }

                    showIf((btsbInnvilget and btsbNetto0 and not(btfbInnvilget))) {
                        text(
                            bokmal { +" Tillegget blir ikke utbetalt fordi inntekten din er over grensen for å få utbetalt barnetillegg." },
                            nynorsk { +"Tillegget blir ikkje utbetalt fordi inntekta di er over grensa for å få utbetalt barnetillegg." }
                        )
                    }
                }
            }

            showIf(pesysData.avslagBarnetilleggNye.isNotEmpty()) {
                paragraph {
                    text(
                        bokmal { +"Vi har avslått barnetillegg i uføretrygden din for" },
                        nynorsk { +"Vi har avslått barnetillegg i uføretrygda di for" },
                    )
                    includePhrase(Felles.TextOrList(pesysData.avslagBarnetilleggNye.map(BarnetilleggFlereBarnFormatter), 0))
                }
                paragraph {
                    text(
                        bokmal { +"Se begrunnelse under avsnittet " + quoted("Derfor har vi avslått søknaden din om barnetillegg") + "." },
                        nynorsk { +"Sjå grunngiving under avsnittet " + quoted("Derfor har vi avslått søknaden din om barnetillegg") + "." },
                    )
                }
            }

            showIf(kravarsak.isOneOf(Arsak.OMGJ_ETTER_KLAGE, Arsak.OMGJ_ETTER_ANKE)) {
                paragraph {
                    text(
                        bokmal { +"Vi har endret uføretrygden din fra " + onsketvirkningsdato.format() + " fordi du har fått medhold i klagen din." },
                        nynorsk { +"Vi har endra uføretrygda di frå " + onsketvirkningsdato.format() + " fordi du har fått medhald i klaga di." },
                    )
                }
            }

            showIf((barnetilleggInnvilget and kravarsak.isOneOf(Arsak.ENDRET_INNTEKT, Arsak.BARN_ENDRET_INNTEKT, Arsak.EPS_ENDRET_INNTEKT, Arsak.BEGGE_FOR_END_IN))) {
                paragraph {
                    text(
                        bokmal { +"Vi har endret barnetillegget i uføretrygden din fordi du har meldt fra om inntektsendring." },
                        nynorsk { +"Vi har endra barnetillegget i uføretrygda di fordi du har meldt frå om inntektsendring." },
                    )
                }
            }

            showIf(pesysData.opphorteBarnetilleggNye.isNotEmpty()) {
                paragraph {
                    text(
                        bokmal { +"Vi har vedtatt at barnetillegget i uføretrygden din opphører for" },
                        nynorsk { +"Vi har stansa barnetillegget i uføretrygda di for" },
                    )
                    includePhrase(Felles.TextOrList(pesysData.opphorteBarnetilleggNye.map(BarnetilleggOpphorFormatter), 0))
                }
                paragraph {
                    text(
                        bokmal { +"Se begrunnelse under avsnittet " + quoted("Derfor har vi opphørt barnetillegget ditt") + "." },
                        nynorsk { +"Sjå grunngiving under avsnittet " + quoted("Derfor har vi stansa barnetillegget ditt") + "." },
                    )
                }
            }

            showIf(pesysData.opphortEktefelletillegg) {
                paragraph {
                    text(
                        bokmal { +"Vi har opphørt ektefelletillegget i uføretrygden din fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har stansa ektefelletillegget i uføretrygda di frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf(kravGjelder.equalTo(KravGjelder.SOK_UU)) {
                paragraph {
                    text(
                        bokmal { +"Vi har innvilget søknaden din om rettighet som ung ufør som vi mottok " + kravMottattDato.format() + ". Vi har endret uføretrygden din fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har innvilga søknaden din om å få rettar som ung ufør som vi fekk " + kravMottattDato.format() + ". Vi har endra uføretrygda di frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf((yrkesskadegrad.equalTo(uforegradFraVilkar) and kravGjelder.equalTo(KravGjelder.SOK_YS))) {
                paragraph {
                    text(
                        bokmal { +"Vi har innvilget søknaden din om uføretrygd etter særbestemmelsene for yrkesskade eller yrkessykdom som vi mottok " + kravMottattDato.format() + ". Vi har kommet fram til at hele uførheten din skyldes en godkjent yrkesskade eller yrkessykdom, og uføretrygden din er endret fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har innvilga søknaden din om uføretrygd etter særreglane for yrkesskade eller yrkessjukdom som vi fekk " + kravMottattDato.format() + ". Vi har kome fram til at heile uførleiken din kjem av ein godkjend yrkesskade eller yrkessjukdom, og uføretrygda di er endra frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf((yrkesskadegrad.lessThan(uforegradFraBeregning) and kravGjelder.equalTo(KravGjelder.SOK_YS))) {
                paragraph {
                    text(
                        bokmal { +"Vi har innvilget søknaden din om uføretrygd etter særbestemmelsene for yrkesskade eller yrkessykdom som vi mottok " + kravMottattDato.format() + ". Vi har kommet fram til at " + yrkesskadegrad.format() + " prosent av uførheten din skyldes en godkjent yrkesskade eller yrkessykdom, og uføretrygden din er endret fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har innvilga søknaden din om uføretrygd etter særreglane for yrkesskade eller yrkessjukdom som vi fekk " + kravMottattDato.format() + ". Vi har kome fram til at " + yrkesskadegrad.format() + " prosent av uførleiken din kjem av ein godkjend yrkesskade eller yrkessjukdom, og uføretrygda di er endra frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf(kravarsak.equalTo(Arsak.ENDRING_IFU)) {
                paragraph {
                    text(
                        bokmal { +"Vi har innvilget søknaden din om endring av bunnfradrag. " },
                        nynorsk { +"Vi har innvilga søknaden din om endring av botnfrådrag. " },
                    )
                    text(
                        bokmal { +"Det nye bunnfradraget ditt har økt til " + bunnfradrag.format() + " fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Det nye botnfrådraget ditt har auka til " + bunnfradrag.format() + " frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf(gjenlevendetilleggInnvilget and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD)) {
                paragraph {
                    text(
                        bokmal { +"Vi har innvilget deg gjenlevenderettigheter i uføretrygden din. Vi har endret uføretrygden din fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har innvilga deg attlevanderettar i uføretrygda di. Vi har endra uføretrygda di frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf(pesysData.opphortGjenlevendetillegg) {
                paragraph {
                    text(
                        bokmal { +"Vi har opphørt gjenlevendetillegget i uføretrygden din fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har stansa attlevandetillegget i uføretrygda di frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf((kravarsak.equalTo(Arsak.INSTOPPHOLD) and instoppholdanvendt and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                paragraph {
                    text(
                        bokmal { +"Vi har endret uføretrygden din fra " + onsketvirkningsdato.format() + " fordi du ble innlagt på institusjon." },
                        nynorsk { +"Vi har endra uføretrygda di frå " + onsketvirkningsdato.format() + " fordi du ble innlagd på institusjon." },
                    )
                }
            }

            showIf((not(instoppholdanvendt) and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at du er innlagt på institusjon." },
                        nynorsk { +"Vi har fått opplysningar om at du er innlagd på institusjon." },
                    )

                    showIf((instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS) and not(instoppholdanvendt) and forsorgeransvarAllePerioder and kravarsak.equalTo(Arsak.INSTOPPHOLD) and btfbInnvilget and btfbNetto0)) {
                        text(
                            bokmal { +" Fra og med måneden etter at du ble innlagt på institusjon vil du bli vurdert med sivilstand som enslig. Det betyr at barnetillegget kun vil bli beregnet ut fra den samlede inntekten din fra samme tidspunkt." },
                            nynorsk { +" Frå og med månaden etter at du blei innlagd på institusjon vil du bli vurdert med ein sivilstand som einsleg. Det betyr at barnetillegget berre blir berekna ut frå den samla inntekta di frå same tidspunkt." },
                        )
                    }
                }
            }

            showIf((kravarsak.equalTo(Arsak.INSTOPPHOLD) and not(instoppholdanvendt) and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_FO))) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at du er under straffegjennomføring." },
                        nynorsk { +"Vi har fått opplysningar om at du er under straffegjennomføring." },
                    )
                    showIf((instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_FO) and not(instoppholdanvendt) and forsorgeransvarAllePerioder and kravarsak.equalTo(Arsak.INSTOPPHOLD) and barnetilleggInnvilget)) {
                        text(
                            bokmal { +" Fra og med måneden etter at du er under straffegjennomføring vil du bli vurdert med sivilstand som enslig. Det betyr at barnetillegget kun vil bli beregnet ut fra den samlede inntekten din fra samme tidspunkt." },
                            nynorsk { +" Frå og med månaden etter at du er under straffegjennomføringa vil du bli vurdert med ein sivilstand som einsleg. Det betyr at barnetillegget berre blir berekna ut frå den samla inntekta di frå same tidspunkt." },
                        )
                    }
                }
            }

            showIf((kravarsak.equalTo(Arsak.INSTOPPHOLD) and instoppholdanvendt and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_FO))) {
                paragraph {
                    text(
                        bokmal { +"Vi har endret utbetalingen av uføretrygden din fra " + onsketvirkningsdato.format() + " fordi du er under straffegjennomføring." },
                        nynorsk { +"Vi har stansa utbetalinga av uføretrygda di frå " + onsketvirkningsdato.format() + " fordi du er under straffegjennomføring." },
                    )
                }
            }

            showIf((kravarsak.equalTo(Arsak.INSTOPPHOLD) and instoppholdtype.isNull())) {
                paragraph {
                    text(
                        bokmal { +"Vi har gjenopptatt utbetaling av uføretrygden din fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har teke til att med å utbetale uføretrygda di frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf((not(ektefelletilleggInnvilget) and not(barnetilleggInnvilget) and not(gjenlevendetilleggInnvilget) and utbetalingsgrad.equalTo(uforegradFraBeregning) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + totalNetto.format() + " i uføretrygd per måned før skatt." },
                        nynorsk { +"Du får " + totalNetto.format() + " i uføretrygd per månad før skatt." },
                    )
                }
            }

            showIf((barnetilleggInnvilget and not(ektefelletilleggInnvilget) and not(gjenlevendetilleggInnvilget) and utbetalingsgrad.equalTo(uforegradFraBeregning) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + totalNetto.format() + " i uføretrygd og barnetillegg per måned før skatt." },
                        nynorsk { +"Du får " + totalNetto.format() + " i uføretrygd og barnetillegg per månad før skatt." },
                    )
                }
            }

            showIf((not(barnetilleggInnvilget) and gjenlevendetilleggInnvilget and not(ektefelletilleggInnvilget) and utbetalingsgrad.equalTo(uforegradFraBeregning) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + totalNetto.format() + " i uføretrygd og gjenlevendetillegg per måned før skatt." },
                        nynorsk { +"Du får " + totalNetto.format() + " i uføretrygd og attlevandetillegg per månad før skatt." },
                    )
                }
            }

            showIf((barnetilleggInnvilget and gjenlevendetilleggInnvilget and not(ektefelletilleggInnvilget) and utbetalingsgrad.equalTo(uforegradFraBeregning) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + totalNetto.format() + " i uføretrygd, barne- og gjenlevendetillegg per måned før skatt." },
                        nynorsk { +"Du får " + totalNetto.format() + " i uføretrygd, barne- og attlevandetillegg per månad før skatt." },
                    )
                }
            }

            showIf((ektefelletilleggInnvilget and not(gjenlevendetilleggInnvilget) and not(barnetilleggInnvilget) and utbetalingsgrad.equalTo(uforegradFraBeregning) and not(instoppholdanvendt) and etNetto.greaterThan(0))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + totalNetto.format() + " i uføretrygd og ektefelletillegg per måned før skatt." },
                        nynorsk { +"Du får " + totalNetto.format() + " i uføretrygd og ektefelletillegg per månad før skatt." },
                    )
                }
            }

            showIf((ektefelletilleggInnvilget and etNetto.greaterThan(0) and ((btsbInnvilget and btsbNetto.greaterThan(0)) or (btfbInnvilget and btfbNetto.greaterThan(0))) and not(gjenlevendetilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + totalNetto.format() + " i uføretrygd, barne- og ektefelletillegg per måned før skatt." },
                        nynorsk { +"Du får " + totalNetto.format() + " i uføretrygd, barne- og ektefelletillegg per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and not(barnetilleggInnvilget) and not(gjenlevendetilleggInnvilget) and not(ektefelletilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + totalNetto.format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + totalNetto.format() + " per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and (barnetilleggInnvilget) and not(gjenlevendetilleggInnvilget) and not(ektefelletilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd og barnetillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + totalNetto.format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd og barnetillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + totalNetto.format() + " per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and not(barnetilleggInnvilget) and gjenlevendetilleggInnvilget and not(ektefelletilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd og gjenlevendetillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + totalNetto.format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd og attlevandetillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + totalNetto.format() + " per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and (not(btsbInnvilget) or not(btfbInnvilget)) and not(gjenlevendetilleggInnvilget) and ektefelletilleggInnvilget and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd og ektefelletillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + totalNetto.format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd og ektefelletillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + totalNetto.format() + " per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and (barnetilleggInnvilget) and gjenlevendetilleggInnvilget and not(ektefelletilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd, barne- og gjenlevendetillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + totalNetto.format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + totalBrutto.format() + " i uføretrygd, barne- og attlevandetillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + totalNetto.format() + " per månad før skatt." },
                    )
                }
            }

            showIf((instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_FO) and forsorgeransvarIngenPerioder and instoppholdanvendt)) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men den kommer ikke til utbetaling fordi du er under straffegjennomføring." },
                        nynorsk { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men ho blir ikkje betalt ut fordi du er under straffegjennomføring." },
                    )
                }
            }

            showIf((instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS) and instoppholdanvendt)) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men utbetalingen er redusert fordi du er innlagt på institusjon. I denne perioden vil du få utbetalt " + totalNetto.format() + "." },
                        nynorsk { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men utbetalinga er redusert fordi du er innlagd på institusjon. I denne perioden får du betalt ut " + totalNetto.format() + "." },
                    )
                }
            }

            showIf((instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_FO) and forsorgeransvarAllePerioder and instoppholdanvendt)) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men utbetalingen er redusert fordi du er under straffegjennomføring. I denne perioden vil du få utbetalt " + totalNetto.format() + "." },
                        nynorsk { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men utbetalinga er redusert fordi du er under straffegjennomføring. I denne perioden får du betalt ut " + totalNetto.format() + "." },
                    )
                }
            }

            showIf((not(borIUtlandet) and endringIBelopUt)) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden blir utbetalt senest den 20. hver måned. Du får din første utbetaling med nytt beløp i " + fritekst("måned og år") + "." },
                        nynorsk { +"Uføretrygda blir utbetalt seinast den 20. i kvar månad. Du får den første utbetalinga di med nytt beløp i " + fritekst("måned og år") + "." },
                    )
                }
            }

            showIf(borIUtlandet) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden blir utbetalt senest den 20. hver måned. Mottar du uføretrygden på en utenlandsk bankkonto kan utbetalingen bli forsinket. Du får din første utbetaling " + ifElse(endringIBelopUt, "med nytt beløp ", "") + "i " + fritekst("måned og år") + "." },
                        nynorsk { +"Uføretrygda blir utbetalt seinast den 20. i kvar månad. Får du uføretrygda på ein utanlandsk bankkonto, kan utbetalinga bli forseinka. Du får den første utbetalinga di " + ifElse(endringIBelopUt, "med nytt beløp ", "") + "i " + fritekst("måned og år") + "." },
                    )
                }
            }

            showIf((not(endringIBelopUt) and not(borIUtlandet))) {
                paragraph {
                    text (
                        bokmal { + "Uføretrygden blir fortsatt utbetalt senest den 20. hver måned." },
                        nynorsk { + "Uføretrygda blir framleis utbetalt seinast den 20. i kvar månad." },
                    )
                }
            }

            title1 {
                text(
                    bokmal { +"Begrunnelse for vedtaket" },
                    nynorsk { +"Grunngiving for vedtaket" },
                )
            }

            //IF(PE_Vedtaksdata_BeregningsData_BeregningUfore_Uforetrygdberegning_Mottarminsteytelse = true AND PE_Vedtaksdata_Kravhode_KravArsakType <> "soknad_bt" AND PE_Vedtaksdata_Kravhode_KravArsakType <> "instopphold" AND PE_Vedtaksdata_BeregningsData_Beregning_BeregningYtelseKomp_EktefelleGarantiTillegg_EGTinnvilget = false) THEN      INCLUDE ENDIF
            // TODO: Finner ingen mapping av dette for exstream brev, tar en antagelse på at EktefelleGarantiTillegg_EGTinnvilget alltid vil være false
            showIf((mottarMinsteytelse and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {

                paragraph {
                    text(
                        bokmal { +"Du har uføretrygd med minsteytelse. Størrelsen på minsteytelsen er avhengig av sivilstanden din." },
                        nynorsk { +"Du har uføretrygd med minsteyting. Storleiken på minsteytinga er avhengig av sivilstanden din." },
                    )
                }
            }

            showIf(kravarsak.equalTo(Arsak.SIVILSTANDSENDRING)) {
                showIf(not(endringIBelopUt)) {//samme minsteytelse eller egenopptjening
                    paragraph {
                        text(
                            bokmal { +"Vi har mottatt opplysninger om at sivilstanden din har blitt endret. Dette får ikke betydning for uføretrygden din, og du vil få utbetalt det samme som før." },
                            nynorsk { +"Vi har fått opplysningar om at sivilstanden din har blitt endra. Dette får ikkje noko å seie for uføretrygda di, og du får utbetalt det same som før." },
                        )
                    }
                }.orShowIf(mottarMinsteytelse) {//har gått fra en minsteytelse til en annen, eller fra egenopptjening til minsteytelse
                    paragraph {
                        text(
                            bokmal { +"Vi har mottatt opplysninger om at sivilstanden din har blitt endret. Utbetalingen din endres derfor til " + minsteytelseSats.format(3) + " ganger folketrygdens grunnbeløp." },
                            nynorsk { +"Vi har fått opplysningar om at sivilstanden din har blitt endra. Utbetalinga av uføretrygda di blir derfor endra til " + minsteytelseSats.format(3) + " gonger grunnbeløpet i folketrygda." },
                        )
                    }
                }
                    //har gått fra minsteytelse til egenopptjent(beløpet ville ikke vært redusert hvis det tidligere var egenopptjent)
                    //dekker resten av mulige caser
                    .orShowIf(belopRedusert and sivilstandAnvendt.isOneOf(BOR_MED_1_5, BOR_MED_3_2, BOR_MED_EKTEFELLE, BOR_MED_REG_PARTNER)) {
                        paragraph {
                            text(
                                bokmal { +"Vi har mottatt opplysninger om at du " + fritekst("sivilstandsendring") + ". Du har minsteytelse i uføretrygden din. Den endrede sivilstanden din medfører nå at du får uføretrygd på grunnlag av egen opptjening." },
                                nynorsk { +"Vi har fått opplysningar om at du " + fritekst("sivilstandsendring") + ". Du har minsteyting i uføretrygda di. Den endra sivilstanden din fører no til at du får uføretrygd på grunnlag av di eiga opptening." },
                            )
                        }
                    }

                showIf(pesysData.opphortGjenlevendetillegg and sivilstandAnvendt.isOneOf(BOR_MED_1_5, BOR_MED_3_2, BOR_MED_EKTEFELLE, BOR_MED_REG_PARTNER)) {
                    paragraph {
                        text(
                            bokmal { +"Som en følge av din endrede sivilstand, opphører din rett til gjenlevendetillegg." },
                            nynorsk { +"Som følgje av den endra sivilstanden din, opphøyrer retten din til attlevandetillegg." },
                        )
                    }
                }
            }

            showIf((kravGjelder.equalTo(KravGjelder.SOK_UU) and ungUforResultat.equalTo(VilkarResultat.OPPFYLT))) {

                paragraph {
                    text(
                        bokmal { +"For å innvilges rettighet som ung ufør, må du være alvorlig og varig syk før du fylte 26 år. Uføretidspunktet ditt er fastsatt til " + uforetidspunkt.formatMonthYear() + ". Du er innvilget rettighet som ung ufør. Det betyr at uføretrygden din vil bli beregnet etter regler som gjelder ung ufør." },
                        nynorsk { +"For at du skal få innvilga rett som ung ufør, må du vere alvorleg og varig sjuk før du fylte 26 år. Uføretidspunktet ditt er sett til " + uforetidspunkt.formatMonthYear() + ". Du er innvilga rett som ung ufør. Det betyr at uføretrygda di blir berekna etter reglar som gjeld ung ufør." },
                    )
                }

                showIf(mottarMinsteytelse) {
                    paragraph {
                        text(
                            bokmal { +"Du får minsteytelsen som ung ufør som hovedregel bare så lenge du bor i Norge. Hvis du flytter ut av Norge og mister medlemskapet i folketrygden, er det opptjeningen din i folketrygden som bestemmer hvor mye du får i uføretrygd. Hvis du flytter tilbake til Norge får du tilbake minsteytelsen som ung ufør." },
                            nynorsk { +"Du får minsteyting som ung ufør som hovudregel berre så lenge du bur i Noreg. Dersom du flyttar ut av Noreg og mistar medlemskapen i folketrygda, er det oppteninga di i folketrygda som avgjer kor mykje du får i uføretrygd. Dersom du flyttar tilbake til Noreg, får du tilbake minsteyting som ung ufør." },
                        )
                    }
                }
            }

            showIf(((yrkesskadegrad).equalTo(uforegradFraBeregning) and yrkesskadeBest and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {

                paragraph {
                    text(
                        bokmal { +"Du er innvilget uføretrygd etter regler for yrkesskade eller yrkessykdom. Vi har ut fra sakens opplysninger vurdert at hele din nedsatte inntektsevne skyldes den godkjente yrkesskaden eller yrkessykdommen." },
                        nynorsk { +"Du er innvilga uføretrygd etter reglar for yrkesskade eller yrkessjukdom. Vi har ut frå opplysningane i saka vurdert at heile den nedsette inntektsevna di kjem av den godkjende yrkesskaden eller yrkessjukdommen." },
                    )

                    showIf(not(brukerKonvertertUp)) {
                        text(
                            bokmal { +" Dette betyr at uføretrygden din vil bli beregnet etter særbestemmelser som gir deg en høyere uføretrygd." },
                            nynorsk { +" Dette betyr at uføretrygda di blir berekna etter særreglar, og gir deg ei høgare uføretrygd." },
                        )
                    }
                }
                // TODO: uniqueness her må kanskje justeres når det er fikset betingelse i relasjon til showIf under her.
                paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad_best") {
                    text(
                        bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + inntektVedSkadetidspunkt.format() + "." },
                        nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta di på dette tidspunktet er fastsett til " + inntektVedSkadetidspunkt.format() + "." },
                    )
                }

                showIf((yrkesskadeResultat.equalTo(VilkarResultat.OPPFYLT) and ivsBegrunnelse.equalTo(InntektVedSkadetidspunktBegrunnelse.STDBEGR_12_17_3_2))) {
                    paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad_best_12_17_3_2") {
                        text(
                            bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + inntektVedSkadetidspunkt.format() + ". Vi har justert denne inntekten opp fordi den skal tilsvare inntekten du ville hatt som frisk på skadetidspunktet." },
                            nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta på dette tidspunktet er fastsett til " + inntektVedSkadetidspunkt.format() + ". Vi har justert denne inntekta opp fordi den skal svare til inntekta du ville hatt som frisk på skadetidspunktet." },
                        )
                    }
                }
            }

            showIf(((yrkesskadegrad).equalTo(uforegradFraBeregning) and not(yrkesskadeBest) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Du er innvilget uføretrygd etter regler for yrkesskade eller yrkessykdom. Vi har ut fra sakens opplysninger vurdert at hele din nedsatte inntektsevne skyldes den godkjente yrkesskaden eller yrkessykdommen." },
                        nynorsk { +"Du er innvilga uføretrygd etter reglar for yrkesskade eller yrkessjukdom. Vi har ut frå opplysningane i saka vurdert at heile den nedsette inntektsevna di kjem av den godkjende yrkesskaden eller yrkessjukdommen." },
                    )

                    showIf(not(brukerKonvertertUp)) {
                        text(
                            bokmal { +" Dette betyr at uføretrygden din vil bli beregnet etter særbestemmelser, dersom dette er til fordel for deg." },
                            nynorsk { +" Dette betyr at uføretrygda di blir berekna etter særreglar dersom dette er til fordel for deg." },
                        )
                    }
                }
                // TODO: uniqueness her må kanskje justeres når det er fikset betingelse i relasjon til showIf under her.
                paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad") {
                    text(
                        bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + inntektVedSkadetidspunkt.format() + "." },
                        nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta di på dette tidspunktet er fastsett til " + inntektVedSkadetidspunkt.format() + "." },
                    )
                }

                showIf((yrkesskadeResultat.equalTo(VilkarResultat.OPPFYLT) and ivsBegrunnelse.equalTo(InntektVedSkadetidspunktBegrunnelse.STDBEGR_12_17_3_2))) {
                    paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad_12_17_3_2") {
                        text(
                            bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + inntektVedSkadetidspunkt.format() + ". Vi har justert denne inntekten opp fordi den skal tilsvare inntekten du ville hatt som frisk på skadetidspunktet." },
                            nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta på dette tidspunktet er fastsett til " + inntektVedSkadetidspunkt.format() + ". Vi har justert denne inntekta opp fordi den skal svare til inntekta du ville hatt som frisk på skadetidspunktet." },
                        )
                    }
                }

                showIf(not(brukerKonvertertUp)) {
                    paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad") {
                        text(
                            bokmal { +"Inntekten din på skadetidspunktet er lavere enn beregningsgrunnlaget ditt, og uføretrygden din vil derfor ikke bli beregnet etter særbestemmelser for yrkesskade eller yrkessykdom." },
                            nynorsk { +"Inntekta di på skadetidspunktet er lågare enn berekningsgrunnlaget ditt, og uføretrygda di blir derfor ikkje berekna etter særreglar for yrkesskade eller yrkessjukdom." },
                        )
                    }
                }
            }

            showIf(((yrkesskadegrad).lessThan(uforegradFraBeregning) and (yrkesskadegrad).greaterThan(0) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Du er innvilget uføretrygd etter regler for yrkesskade eller yrkessykdom. Vi har ut fra sakens opplysninger vurdert om yrkesskaden eller yrkessykdommen din er årsak til uførheten din." },
                        nynorsk { +"Du er innvilga uføretrygd etter reglar for yrkesskade eller yrkessjukdom. Vi har ut frå opplysningane i saka vurdert om yrkesskaden eller yrkessjukdommen din er årsaka til uførleiken din." },
                    )
                }

                paragraph {
                    text(
                        bokmal { +"Vi har kommet fram til at " + yrkesskadegrad.format() + " prosent av uførheten din skyldes godkjent yrkesskade eller yrkessykdom. " + fritekst("konkret begrunnelse") + "" },
                        nynorsk { +"Vi har kome fram til at " + yrkesskadegrad.format() + " prosent av uførleiken din kjem av godkjend yrkesskade eller yrkessjukdom. " + fritekst("konkret begrunnelse") + "." },
                    )
                }

                showIf((yrkesskadeBest and not(brukerKonvertertUp))) {
                    paragraph {
                        text(
                            bokmal { +"Derfor vil denne delen av uføretrygden din bli beregnet etter særbestemmelser som gir deg en høyere uføretrygd." },
                            nynorsk { +"Derfor vil denne delen av uføretrygda di bli rekna ut etter særreglar som gjer deg ei høgare uføretrygd." },
                        )
                    }
                }
            }

            showIf(((yrkesskadegrad).lessThan(uforegradFraBeregning) and (yrkesskadegrad).greaterThan(0) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                showIf((not(yrkesskadeBest) and not(brukerKonvertertUp))) {
                    paragraph {
                        text(
                            bokmal { +"Denne delen av uføretrygden din vil bli beregnet etter særbestemmelser, dersom dette er til fordel for deg." },
                            nynorsk { +"Denne delen av uføretrygda di blir rekna ut etter særreglar dersom det er til fordel for deg." },
                        )
                    }
                }

                showIf(((yrkesskadeBegrunnelse).equalTo("stdbegr_12_17_3_1"))) {
                    paragraph(uniqueness = "12_17_3_1") {
                        text(
                            bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + inntektVedSkadetidspunkt.format() + "." },
                            nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta di på dette tidspunktet er fastsett til " + inntektVedSkadetidspunkt.format() + "." },
                        )
                    }
                }

                showIf((yrkesskadeResultat.equalTo(VilkarResultat.OPPFYLT) and ivsBegrunnelse.equalTo(InntektVedSkadetidspunktBegrunnelse.STDBEGR_12_17_3_2))) {
                    paragraph(uniqueness = "12_17_3_2") {
                        text(
                            bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + inntektVedSkadetidspunkt.format() + ". Vi har justert denne inntekten opp fordi den skal tilsvare inntekten du ville hatt som frisk på skadetidspunktet." },
                            nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta på dette tidspunktet er fastsett til " + inntektVedSkadetidspunkt.format() + ". Vi har justert denne inntekta opp fordi den skal svare til inntekta du ville hatt som frisk på skadetidspunktet." },
                        )
                    }
                }

                showIf((not(yrkesskadeBest) and not(brukerKonvertertUp))) {
                    paragraph(uniqueness = "yrkesskadegrad_lt_ufoeregrad") {
                        text(
                            bokmal { +"Inntekten din på skadetidspunktet er lavere enn beregningsgrunnlaget ditt, og uføretrygden din vil derfor ikke bli beregnet etter særbestemmelser for yrkesskade eller yrkessykdom." },
                            nynorsk { +"Inntekta di på skadetidspunktet er lågare enn berekningsgrunnlaget ditt, og uføretrygda di blir derfor ikkje berekna etter særreglar for yrkesskade eller yrkessjukdom." },
                        )
                    }
                }
            }

            showIf((kravarsak.equalTo(Arsak.ENDRING_IFU) and uforegradFraBeregning.greaterThan(0) and uforegradFraBeregning.lessThan(100) and ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9))) {
                showIf((kravarsak.equalTo(Arsak.ENDRING_IFU) and uforegradFraBeregning.greaterThan(0) and uforegradFraBeregning.lessThan(100) and ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9))) {
                    paragraph {
                        text(
                            bokmal { +"Inntekten i stillingen din har økt og du får derfor et høyere bunnfradrag. Dette gjør vi for at du skal få riktig utbetaling av uføretrygd." },
                            nynorsk { +"Inntekta i stillinga di har auka, og du får derfor eit høgare botnfrådrag. Dette gjer vi for at du skal få riktig utbetaling av uføretrygd." },
                        )
                    }
                }
                paragraph {
                    text(
                        bokmal { +"Du kan lese mer om dette i vedlegget «${OPPLYSNINGER_OM_BEREGNINGEN_BOKMAL}»." },
                        nynorsk { +"Du kan lese meir om dette i vedlegget «${OPPLYSNINGER_OM_BEREGNINGEN_NYNORSK}»." },
                    )
                }

                showIf((barnetilleggInnvilget and virkningstidspunktEtter2016)) {
                    paragraph {
                        text(
                            bokmal { +"Fordi inntekten din har økt, blir størrelsen på barnetillegget ditt endret." },
                            nynorsk { +"Fordi inntekta di har auka, blir storleiken på barnetillegget ditt endra." },
                        )
                    }
                }
            }

            showIf((gjenlevendetilleggInnvilget and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Du er innvilget gjenlevendetillegg i uføretrygden fordi du er gjenlevende ektefelle/samboer. Tillegget er beregnet etter ditt eget og den avdødes beregningsgrunnlag. " },
                        nynorsk { +"Du er innvilga attlevandetillegg i uføretrygda fordi du er attlevande ektefelle/sambuar. Tillegget er berekna etter ditt eiga og den avdøde sitt brekningsgrunnlag. " },
                    )

                    showIf((mottarMinsteytelse and gjenlevendetilleggInnvilget)) {
                        text(
                            bokmal { +"Siden sivilstanden din har endret seg har dette også betydning for størrelsen på uføretrygden din. " },
                            nynorsk { +"Sidan sivilstanden din har endra seg har dette også noko å seie for storleiken på uføretrygda di. " },
                        )
                    }

                    showIf((mottarMinsteytelse or (gjenlevendetilleggInnvilget and gjtNetto.greaterThan(0)))) {
                        text(
                            bokmal { +"Det betyr at uføretrygden din har økt. " },
                            nynorsk { +"Det betyr at uføretrygda di har auka. " },
                        )
                    }

                    showIf(nyttGjenlevendetillegg) {
                        text(
                            bokmal { +"Tillegget er tidsbegrenset til fem år fra virkningstidspunktet. " },
                            nynorsk { +"Tillegget er tidsbegrensa til fem år frå verknadstidspunktet. " },
                        )
                    }
                }
            }

            showIf((gjenlevendetilleggInnvilget and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Avdøde må også ha vært medlem i folketrygden, eller mottatt pensjon fra folketrygden, de siste " + fritekst("tre/fem årene") + " før dødsfallet." },
                        nynorsk { +"Avdøde må også ha vore medlem i folketrygda, eller fått pensjon frå folketrygda, dei siste " + fritekst("tre/fem åra") + " før dødsfallet." },
                    )
                }
            }

            showIf((kravarsak.equalTo(Arsak.SIVILSTANDSENDRING) and brukersSivilstand.equalTo(SivilstandTypeCode.GIFT) and pesysData.opphortGjenlevendetillegg)) {
                paragraph {
                    text(
                        bokmal { +"Du er tidligere innvilget gjenlevendetillegg i uføretrygden din. Gjenlevendetillegget ditt opphører fra " + onsketvirkningsdato.format() + " fordi du har giftet deg." },
                        nynorsk { +"Du er tidlegare innvilga attlevandetillegg i uføretrygda di. Attlevandetillegget ditt tek slutt frå " + onsketvirkningsdato.format() + " fordi du har gifta deg." },
                    )
                }
            }

            showIf((kravarsak.equalTo(Arsak.SIVILSTANDSENDRING) and benyttetSivilstand.isOneOf(BorMedTypeCode.SAMBOER1_5, BorMedTypeCode.SAMBOER3_2) and pesysData.opphortGjenlevendetillegg)) {
                paragraph {
                    text(
                        bokmal { +"Du er tidligere innvilget gjenlevendetillegg i uføretrygden din. Gjenlevendetillegget ditt opphører fra " + onsketvirkningsdato.format() + " fordi du er i et samboerforhold, og dere har felles barn." },
                        nynorsk { +"Du er tidlegare innvilga attlevandetillegg i uføretrygda di. Attlevandetillegget ditt tek slutt frå " + onsketvirkningsdato.format() + " fordi du er i eit sambuarforhold og de har felles barn." },
                    )
                }
            }

            showIf(pesysData.opphortEktefelletillegg and kravarsak.isNotAnyOf(Arsak.SIVILSTANDSENDRING, Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD)) {
                paragraph {
                    showIf(not(pesysData.opphoersbegrunnelseEktefelletillegg.bruker_flyttet_ikke_avt_land or pesysData.opphoersbegrunnelseEktefelletillegg.eps_flyttet_ikke_avt_land or pesysData.opphoersbegrunnelseEktefelletillegg.eps_opph_ikke_avt_land)) {
                        text(
                            bokmal { +"Ektefelletillegg beholdes bare ut den perioden som vedtaket gjelder for. Vi har derfor opphørt ektefelletillegget." },
                            nynorsk { +"Ektefelletillegget beheld du bare ut perioden vedtaket gjeld for. Vi har derfor stansa ektefelletillegget ditt. " },
                        )
                    }

                    showIf(pesysData.opphoersbegrunnelseEktefelletillegg.bruker_flyttet_ikke_avt_land) {
                        text(
                            bokmal { +"Ifølge våre opplysninger er du bosatt i " + fritekst("bostedsland") + ". Derfor har du ikke lenger rett til ektefelletillegg. " },
                            nynorsk { +"Ifølgje våre opplysningar er du busett i " + fritekst("bostedsland") + ". Da har du ikkje lenger rett til ektefelletillegg. " },
                        )
                    }

                    showIf((pesysData.opphoersbegrunnelseEktefelletillegg.eps_flyttet_ikke_avt_land or pesysData.opphoersbegrunnelseEktefelletillegg.barn_flyttet_ikke_avt_land or pesysData.opphoersbegrunnelseEktefelletillegg.eps_opph_ikke_avt_land)) {
                        text(
                            bokmal { +"Ifølge våre opplysninger er " + fritekst("ektefellen/partneren/samboeren din") + " bosatt i " + fritekst("bostedsland") + ". Derfor har du ikke lenger rett til ektefelletillegg. " },
                            nynorsk { +"Ifølgje våre opplysningar er " + fritekst("ektefelle/partner/sambuar") + " busett i " + fritekst("bostedsland") + ". Da har du ikkje lenger rett til ektefelletillegg. " },
                        )
                    }

                    showIf((pesysData.opphoersbegrunnelseEktefelletillegg.bruker_flyttet_ikke_avt_land or pesysData.opphoersbegrunnelseEktefelletillegg.eps_flyttet_ikke_avt_land or pesysData.opphoersbegrunnelseEktefelletillegg.eps_opph_ikke_avt_land)) {
                        text(
                            bokmal { +"For å ha rett til ektefelletillegg fra 1. juli 2020 må du og ektefellen/samboeren din enten bo i Norge, innenfor EØS-området eller i et annet land Norge har trygdeavtale med. " },
                            nynorsk { +"For å ha rett til ektefelletillegg frå 1. juli 2020 må du og ektefellen/sambuaren din enten bu i Noreg, innanfor EØS-området eller i eit anna land Noreg har trygdeavtale med. " },
                        )
                    }
                }
            }

            showIf((kravarsak.equalTo(Arsak.SIVILSTANDSENDRING) and brukersSivilstand.isOneOf(SivilstandTypeCode.SKIL, SivilstandTypeCode.SKPA) and pesysData.opphortEktefelletillegg)) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at du har blitt skilt. Vi har derfor opphørt ektefelletillegget." },
                        nynorsk { +"Vi har fått opplysningar om at du har blitt skilt. Vi har derfor stansa ektefelletillegget ditt." },
                    )
                }
            }

            showIf((kravarsak.equalTo(Arsak.SIVILSTANDSENDRING) and brukersSivilstand.equalTo(SivilstandTypeCode.ENKE) and pesysData.opphortEktefelletillegg)) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at du har blitt enke/enkemann. Vi har derfor opphørt ektefelletillegget." },
                        nynorsk { +"Vi har fått opplysningar om at du har blitt enkje/enkjemann. Vi har derfor stansa ektefelletillegget ditt." },
                    )
                }
            }

            showIf(pesysData.opphorteBarnetilleggNye.isEmpty()) {
                paragraph {
                    showIf(barnetilleggInnvilget) {
                        text(
                            bokmal { +"Barnetillegg kan gis så lenge du forsørger barn. Det gis som et tillegg til uføretrygden din og opphører når barnet fyller 18 år. " },
                            nynorsk { +"Barnetillegg kan bli gitt så lenge du forsørgjer barn. Det blir gitt som eit tillegg til uføretrygda di og blir stansa når barnet ditt fyller 18 år. " },
                        )
                        showIf(kravarsak.equalTo(Arsak.SOKNAD_BT)) {
                            text(
                                bokmal { +"Du er innvilget barnetillegg fordi du forsørger barn." },
                                nynorsk { +"Du er innvilga barnetillegg fordi du forsørgjer barn." },
                            )
                        }
                    }
                }
            }

            showIf((not(btfbInnvilget) and btsbInnvilget and (kravarsak.isOneOf(Arsak.ENDRET_INNTEKT, Arsak.BARN_ENDRET_INNTEKT, Arsak.ANNEN_FOR_END_IN, Arsak.BEGGE_FOR_END_IN)))) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at inntekten din er endret. Barnetillegget er derfor beregnet på nytt." },
                        nynorsk { +"Vi har fått opplysningar om at inntekta di er endra. Barnetillegg er derfor berekna på nytt." },
                    )
                }
            }

            showIf((btfbInnvilget and kravarsak.isOneOf(Arsak.ENDRET_INNTEKT, Arsak.BARN_ENDRET_INNTEKT, Arsak.ANNEN_FOR_END_IN, Arsak.BEGGE_FOR_END_IN, Arsak.EPS_ENDRET_INNTEKT))) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at inntekten deres er endret. Barnetillegget er derfor beregnet på nytt." },
                        nynorsk { +"Vi har fått opplysningar om at inntekta dykkar er endra. Barnetillegg er derfor berekna på nytt." },
                    )
                }
            }

            showIf(kravarsak.equalTo(Arsak.OMGJ_ETTER_KLAGE)) {
                paragraph {
                    text(
                        bokmal { +"Søknaden din er innvilget etter klage og vi anser klagen som ferdig behandlet. Dersom du ønsker å opprettholde klagen, må du gi tilbakemelding til Nav innen 3 uker." },
                        nynorsk { +"Søknaden din er innvilga etter klage, og vi ser det slik at klaga er ferdig behandla. Dersom du ønskjer å halde fast på klaga, må du melde dette tilbake til Nav innan 3 veker." },
                    )
                }
            }

            showIf((instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS) and kravarsak.notEqualTo(Arsak.INSTOPPHOLD))) {
                title1 {
                    text(
                        bokmal { +"Utbetaling av uføretrygd for deg som er innlagt på institusjon" },
                        nynorsk { +"Utbetaling av uføretrygd når du er innlagd på institusjon" },
                    )
                }
            }

            showIf((instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS) and (instoppholdanvendt or forsorgeransvarAllePerioder or fasteUtgifterInstopphold.notEqualTo(Kroner(0))))) {
                paragraph {
                    text(
                        bokmal { +"Vi reduserer ikke utbetalingen av uføretrygden din verken i innleggelsesmåneden eller de tre påfølgende månedene når du er innlagt på institusjon. Uføretrygden din blir deretter redusert og skal under oppholdet utgjøre 14 prosent av uføretrygden inntil institusjonsoppholdet avsluttes. Totalt sett skal utbetalingen likevel utgjøre minst 45 prosent av folketrygdens grunnbeløp, før skatt. " },
                        nynorsk { +"Vi reduserer ikkje utbetalinga av uføretrygda di verken i innleggingsmånaden eller dei tre påfølgjande månadene når du er innlagd på institusjon. Uføretrygda di blir deretter redusert og skal under opphaldet utgjere 14 prosent av uføretrygda inntil institusjonsopphaldet blir avslutta. Totalt sett skal utbetalinga likevel utgjere minst 45 prosent av grunnbeløpet i folketrygda før skatt. " },
                    )

                    showIf(ektefelletilleggInnvilget) {
                        text(
                            bokmal { +"Dersom du mottar ektefelletillegg vil dette tillegget også bli redusert. " },
                            nynorsk { +"Dersom du får ektefelletillegg vil dette tillegget også bli redusert. " },
                        )
                    }

                    showIf(gjenlevendetilleggInnvilget) {
                        text(
                            bokmal { +"Dersom du mottar gjenlevendetillegg vil dette tillegget også bli redusert." },
                            nynorsk { +"Dersom du får attlevandetillegg vil dette tillegget også bli redusert." },
                        )
                    }
                }
            }

            showIf((instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS) and (instoppholdanvendt or forsorgeransvarAllePerioder or fasteUtgifterInstopphold.notEqualTo(Kroner(0))))) {
                paragraph {
                    text(
                        bokmal { +"Dersom du har faste og nødvendige utgifter til bolig, kan vi vurdere om uføretrygden din kan reduseres mindre. Du må sende inn dokumentasjon på dine utgifter til Nav. Forsørger du barn" + txtOgEllerEktefelle + " under innleggelsen på institusjonen, vil vi ikke redusere uføretrygden din." },
                        nynorsk { +"Dersom du har faste og nødvendige utgifter til bustad, vil vi vurdere en lågare reduksjon av uføretrygda di. Du må sende inn dokumentasjon på utgiftene dine til Nav. Viss du forsørgjer barn" + txtOgEllerEktefelle + " mens du er lagd inn på institusjonen, reduserer vi ikkje uføretrygda di." },
                    )
                }
            }

            showIf((not(instoppholdanvendt) and forsorgeransvarIngenPerioder and fasteUtgifterInstopphold.equalTo(0) and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden din er lavere enn 45 prosent av folketrygdens grunnbeløp. Du vil derfor ikke få redusert utbetaling av uføretrygden din når du er innlagt på institusjon." },
                        nynorsk { +"Uføretrygda di er lågare enn 45 prosent av grunnbeløpet i folketrygda. Du får derfor ikkje redusert utbetaling av uføretrygda di når du er innlagd på institusjon." },
                    )
                }
            }

            showIf((forsorgeransvarAllePerioder and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS) and fasteUtgifterInstopphold.equalTo(0))) {
                paragraph {
                    text(
                        bokmal { +"Du forsørger barn" + txtOgEllerEktefelle + " under oppholdet ditt i institusjon. Vi har derfor kommet fram til at utbetalingen din ikke skal reduseres." },
                        nynorsk { +"Du forsørgjer barn" + txtOgEllerEktefelle + " under opphaldet ditt på institusjon. Vi har derfor kome fram til at utbetalinga di derfor ikkje skal reduserast." },
                    )
                }
            }

            showIf((not(instoppholdanvendt) and fasteUtgifterInstopphold.notEqualTo(0) and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS) and forsorgeransvarIngenPerioder)) {
                paragraph {
                    text(
                        bokmal { +"Du har dokumentert at du har faste og nødvendige utgifter til bolig under oppholdet ditt på institusjon. Vi har derfor kommet fram til at utbetalingen din ikke skal reduseres." },
                        nynorsk { +"Du har dokumentert at du har faste og nødvendige utgifter til bustad under opphaldet ditt på institusjon. Vi har kome fram til at utbetalinga di derfor ikkje skal reduserast." },
                    )
                }
            }

            showIf((fasteUtgifterInstopphold.notEqualTo(0) and forsorgeransvarAllePerioder and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                paragraph {
                    text(
                        bokmal { +"Du har dokumentert at du har faste og nødvendige utgifter til bolig, og du forsørger barn" + txtOgEllerEktefelle + " under oppholdet ditt i institusjon. Vi har derfor kommet fram til at utbetalingen din ikke skal reduseres." },
                        nynorsk { +"Du har dokumentert at du har faste og nødvendige utgifter til bustad, og du forsørgjer barn" + txtOgEllerEktefelle + " under opphaldet ditt på institusjon. Vi har derfor kome fram til at utbetalinga di ikkje skal reduserast." },
                    )
                }
            }

            showIf((instoppholdanvendt and fasteUtgifterInstopphold.notEqualTo(0) and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                paragraph {
                    text(
                        bokmal { +"Du har dokumentert at du har faste og nødvendige utgifter til bolig under oppholdet ditt på institusjon. Vi har derfor kommet fram til at utbetalingen din skal reduseres til " + totalNetto.format() + "." },
                        nynorsk { +"Du har dokumentert at du har faste og nødvendige utgifter til bustad under opphaldet ditt på institusjon. Vi har kome fram til at utbetalinga di skal reduserast til " + totalNetto.format() + "." },
                    )
                }
            }

            showIf((instoppholdanvendt and instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_HS) and fasteUtgifterInstopphold.equalTo(0) and forsorgeransvarIngenPerioder)) {
                paragraph {
                    text(
                        bokmal { +"Du forsørger ikke barn" + txtOgEllerEktefelle + ", og det er ikke dokumentert at du har faste og nødvendige utgifter til bolig under oppholdet ditt på institusjon. Vi har derfor kommet fram til at uføretrygden din skal reduseres til " + totalNetto.format() + "." },
                        nynorsk { +"Du forsørgjer ikkje barn" + txtOgEllerEktefelle + ", og det er ikkje dokumentert at du har faste og nødvendige utgifter til bustad under opphaldet ditt på institusjon. Vi har derfor kome fram til at uføretrygda di skal reduserast til " + totalNetto.format() + "." },
                    )
                }
            }

            showIf(instoppholdtype.equalTo(JustertPeriodeCode.REDUKSJON_FO)) {
                showIf(kravarsak.notEqualTo(Arsak.INSTOPPHOLD)) {
                    includePhrase(Ufoeretrygd.Straffegjennomfoering(
                        ektefelletilleggInnvilget = ektefelletilleggInnvilget,
                        gjenlevendetilleggInnvilget = gjenlevendetilleggInnvilget,
                        sisteForsorgeransvarErTrue = forsorgeransvarSistePeriode,
                        forsteForsorgeransvarErTrue = forsorgeransvarInstopphold,
                    ))
                }
            }

            showIf((kravarsak.equalTo(Arsak.INSTOPPHOLD) and instoppholdtype.isNull())) {
                paragraph {
                    text(
                        bokmal { +"Du er ikke lenger " + fritekst("innlagt på institusjon/under straffegjennomføring") + ", og du får derfor tilbake utbetalingen av uføretrygden." },
                        nynorsk { +"Du er ikkje lenger " + fritekst("innlagt på institusjon/under straffegjennomføring") + ", og du får derfor tilbake utbetalinga av uføretrygda." },
                    )
                }
            }

            showIf(pesysData.opphortEktefelletillegg) {
                paragraph {
                    text(
                        bokmal { +"Vedtaket er gjort etter forskrift om overgangsregler ved innføringen av uføretrygd § 8." },
                        nynorsk { +"Vedtaket er gjort etter forskrift om overgangsreglar ved innføringa av uføretrygd § 8." },
                    )
                }
            }

            paragraph {
                showIf(kravarsak.notEqualTo(Arsak.ENDRING_IFU)) {
                    showIf(bunnfradragUnderInntektstak) {
                        text(
                            bokmal { +"Vedtaket er gjort etter folketrygdloven " + pesysData.hjemler.format(HjemmelFormatter(true)) + "." },
                            nynorsk { +"Vedtaket er gjort etter folketrygdlova " + pesysData.hjemler.format(HjemmelFormatter(true)) + "." },
                        )
                    }.orShow {
                        text(
                            bokmal { +"Vedtaket er gjort etter folketrygdloven " + pesysData.hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd fra folketrygden § 3-6." },
                            nynorsk { +"Vedtaket er gjort etter folketrygdlova " + pesysData.hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd frå folketrygda § 3-6." },
                        )
                    }
                }.orShow {
                    showIf(bunnfradragUnderInntektstak) {
                        text(
                            bokmal { +"Vedtaket er gjort etter folketrygdloven " + pesysData.hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd fra folketrygden § 2-3." },
                            nynorsk { +"Vedtaket er gjort etter folketrygdlova " + pesysData.hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd frå folketrygda § 2-3." },
                        )
                    }.orShow {
                        text(
                            bokmal { +"Vedtaket er gjort etter folketrygdloven " + pesysData.hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd fra folketrygden §§ 2-3 og 3-6." },
                            nynorsk { +"Vedtaket er gjort etter folketrygdlova " + pesysData.hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd frå folketrygda §§ 2-3 og 3-6." },
                        )
                    }
                }
            }

            includePhrase(Ufoeretrygd.AvslagBarnetillegg(pesysData.avslagBarnetilleggNye))
            includePhrase(Ufoeretrygd.OpphorBarnetillegg(pesysData.opphorteBarnetilleggNye))

            title1 {
                text(
                    bokmal { +"Dette er virkningstidspunktet ditt" },
                    nynorsk { +"Dette er verknadstidspunktet ditt" },
                )
            }

            showIf(virkningstidspunktBegrunnelse.isNull()) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden din er endret fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. " + fritekst("Konkret begrunnelse for fastsatt virkningstidspunkt") + "." },
                        nynorsk { +"Uføretrygda di er endra frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. " + fritekst("Konkret begrunnelse for fastsatt virkningstidspunkt") + "." },
                    )
                }
            }.orShowIf((nedsattInntektsevneResultat.equalTo(VilkarResultat.OPPFYLT) and virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_1))) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Fram til dette vil du få arbeidsavklaringspenger." },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Fram til dette kjem du til å få arbeidsavklaringspengar." },
                    )
                }
            }.orShowIf((nedsattInntektsevneResultat.equalTo(VilkarResultat.OPPFYLT) and virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_2))) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Arbeidsavklaringspengene utbetales fram til " + fritekst("dato for opphør") + " og uføretrygd utbetales for de gjenstående dagene i " + mndVirkningstidspunkt.format() + "." },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Arbeidsavklaringspengane blir betalte ut fram til " + fritekst("Dato for opphør") + ", og uføretrygd blir betalt ut for dei dagane som er att i " + mndVirkningstidspunkt.format() + "." },
                    )
                }
            }.orShowIf((virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_3))) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Du vil få sykepenger fram til " + fritekst("dato for opphør") + ". I denne måneden får du utbetalt den delen av sykepengene som overstiger uføretrygden." },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Du får sjukepengar fram til " + fritekst("Dato for opphør") + ". I denne månaden får du utbetalt den delen av sjukepengane som overstig uføretrygda." },
                    )
                }
            }.orShowIf((virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_4))) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. For å ha rett til uføretrygd må du ha fylt 18 år. Du får derfor uføretrygd fra måneden etter at du fyller 18 år." },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. For å ha rett til uføretrygd må du ha fylt 18 år. Du får derfor uføretrygd frå månaden etter at du fyljer 18 år." },
                    )
                }
            }.orShowIf(virkningbegrunnelseStdbegr_22_12_1_5) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Ditt krav ble framsatt " + pesysData.kravFremsattDato.ifNull(kravMottattDato).format() + ". Dersom vilkårene for rett til uføretrygd var oppfylt før dette, kan uføretrygden innvilges opptil tre måneder før denne datoen. " + fritekst("Fritekst") },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Kravet ditt blei framsatt " + pesysData.kravFremsattDato.ifNull(kravMottattDato).format() + ". Dersom vilkåra for rett til uføretrygd var oppfylte før dette, kan vi innvilge uføretrygd opptil tre månader før denne datoen. " + fritekst("Fritekst") },
                    )
                }
            }.orShowIf((virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_12))) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden din er endret fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Du vil derfor få ny utbetaling fra og med måneden etter den måneden vilkårene er oppfylt." },
                        nynorsk { +"Uføretrygda di er endra frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Du vil derfor få ny utbetaling frå og med månaden etter den månaden vilkåra er oppfylde." },
                    )
                }
            }.orShowIf((virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_11))) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden din er endret fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Du vil derfor få ny utbetaling fra og med måneden vilkårene er oppfylt. " },
                        nynorsk { +"Uføretrygda di er endra frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Du vil derfor få ny utbetaling frå og med månaden vilkåra er oppfylde." },
                    )
                }
            }.orShowIf((virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_14))) {
                paragraph {
                    text(
                        bokmal { +"Virkningstidspunkt for opphør er satt til måneden vilkårene ikke lenger er oppfylt." },
                        nynorsk { +"Verknadstidspunktet for stans er satt til månaden vilkåra ikkje lenger er oppfylde." },
                    )
                }
            }

            showIf((kravGjelder.notEqualTo(KravGjelder.SOK_YS))) {
                showIf((ieuBegrunnelse.notNull() or ifuBegrunnelse.notNull())) {
                    title1 {
                        text(
                            bokmal { +"Slik har vi fastsatt uføregraden din" },
                            nynorsk { +"Slik har vi fastsett uføregraden din" },
                        )
                    }
                    paragraph {
                        text(
                            bokmal { +"Vi har sammenliknet inntektsmulighetene dine før og etter at du ble ufør, og vurdert hvor mye inntektsevnen din er varig nedsatt." },
                            nynorsk { +"Vi har samanlikna inntektsmoglegheitene dine før og etter at du blei ufør, og vurdert kor mykje inntektsevna di er varig nedsett." },
                        )
                    }
                }

                showIf((ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_1) and ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3))) {
                    paragraph {
                        text(
                            bokmal { +"Inntekten din før du ble ufør er fastsatt til " + ifuInntekt.format() + ". " + fritekst("begrunnelse for fastsatt IFU") + "." },
                            nynorsk { +"Inntekta di før du blei ufør er fastsett til " + ifuInntekt.format() + ". " + fritekst("Begrunnelse for fastsatt IFU") + "." },
                        )
                        showIf(oifuMerEnnIfu) {
                            text(
                                bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                            )
                        }
                    }
                }

                showIf((ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_3) and ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3))) {
                    paragraph {
                        text(
                            bokmal { +"Du hadde begrenset yrkesaktivitet og inntekt før du ble ufør. Inntekten din før du ble ufør er fastsatt til " + ifuInntekt.format() + ". Dette er for å garantere deg et minstenivå på inntekt før uførhet. Dette minstenivået skal tilsvare 3,3 ganger folketrygdens grunnbeløp." },
                            nynorsk { +"Du hadde avgrensa yrkesaktivitet og inntekt før du blei ufør. Inntekta di før du blei ufør, er fastsett til " + ifuInntekt.format() + ". Dette er for å garantere deg eit minstenivå på inntekt før uførleik. Dette minstenivået skal svare til 3,3 gonger grunnbeløpet." },
                        )
                        showIf(oifuMerEnnIfu) {
                            text(
                                bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                            )
                        }
                    }
                }

                showIf((ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_5) and ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3))) {
                    paragraph {
                        text(
                            bokmal { +"Du hadde begrenset yrkesaktivitet og inntekt før du ble ufør. Inntekten din før du ble ufør er fastsatt til " + ifuInntekt.format() + ". Dette er for å garantere deg et minstenivå på inntekt før uførhet. Dette minstenivået skal tilsvare 3,5 ganger folketrygdens grunnbeløp." },
                            nynorsk { +"Du hadde avgrensa yrkesaktivitet og inntekt før du blei ufør. Inntekta di før du blei ufør, er fastsett til " + ifuInntekt.format() + ". Dette er for å garantere deg eit minstenivå på inntekt før uførleik. Dette minstenivået skal svare til 3,5 gonger grunnbeløpet." },
                        )
                        showIf(oifuMerEnnIfu) {
                            text(
                                bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                            )
                        }
                    }
                }

                showIf(((ungUforResultat.equalTo(VilkarResultat.OPPFYLT)) and (ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_4)) and (ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3)))) {
                    paragraph {
                        text(
                            bokmal { +"Inntekten din før du ble ufør er fastsatt til " + ifuInntekt.format() + ". Vi har innvilget deg rettighet som ung ufør, og inntekten din før du ble ufør skal derfor tilsvare minst 4,5 ganger grunnbeløpet." },
                            nynorsk { +"Inntekta di før du blei ufør, er fastsett til " + ifuInntekt.format() + ". Vi har innvilga deg rettar som ung ufør, og inntekta di før du blei ufør skal derfor svare til minst 4,5 gonger grunnbeløpet." },
                        )
                        showIf(oifuMerEnnIfu) {
                            text(
                                bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                            )
                        }
                    }
                }

                showIf(((ifuBegrunnelse.notNull() or ieuBegrunnelse.notNull()) and uforegradFraBeregning.equalTo(100) and (ieuInntekt).equalTo(0) and ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3) and ifuBegrunnelse.notEqualTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_2) and ifuBegrunnelse.notEqualTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9))) {
                    paragraph {
                        text(
                            bokmal { +"Du har ikke inntekt i dag, og vi har derfor fastsatt uføregraden din til " + uforegradFraBeregning.format() + " prosent." },
                            nynorsk { +"Du har ikkje inntekt i dag, og vi har derfor fastsett uføregraden din til " + uforegradFraBeregning.format() + " prosent." },
                        )
                    }
                }

                showIf(((ifuBegrunnelse.notNull() or ieuBegrunnelse.notNull()) and ((uforegradFraBeregning.greaterThan(0) and uforegradFraBeregning.lessThan(100)) or (uforegradFraBeregning.equalTo(100) and (ieuInntekt).greaterThan(0))) and ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3) and ifuBegrunnelse.notEqualTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_2) and ifuBegrunnelse.notEqualTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9))) {
                    paragraph {
                        text(
                            bokmal { +"Du har en inntekt på " + ieuInntekt.format() + ", og vi har derfor fastsatt uføregraden din til " + uforegradFraBeregning.format() + " prosent." },
                            nynorsk { +"Du har ei inntekt på " + ieuInntekt.format() + ", og vi har derfor fastsett uføregraden din til " + uforegradFraBeregning.format() + " prosent." },
                        )
                    }
                }

                showIf((ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9) or ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_2))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har fastsatt inntekten din før du ble ufør til " + ifuInntekt.format() + ". Inntekten din før du ble ufør er fastsatt ut fra stillingsandelen din, og forventet inntekt på " + ieuInntekt.format() + ". Inntekten din etter at du ble ufør er derfor fastsatt til " + ieuInntekt.format() + " og uføregraden din blir " + uforegradFraBeregning.format() + " prosent." },
                            nynorsk { +"Vi har fastsett inntekta di før du blei ufør til " + ifuInntekt.format() + ". Inntekta di før du blei ufør, er fastsett ut frå stillingsdelen din og forventa inntekt på " + ieuInntekt.format() + ". Inntekta di etter at du blei ufør, er derfor fastsett til " + ieuInntekt.format() + ", og uføregraden din blir " + uforegradFraBeregning.format() + " prosent." },
                        )
                    }
                }
            }

            showIf((uforegradFraBeregning.equalTo(100) and utbetalingsgrad.equalTo(100) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                title1 {
                    text(
                        bokmal { +"Skal du kombinere uføretrygd og inntekt?" },
                        nynorsk { +"Skal du kombinere uføretrygd og inntekt?" },
                    )
                }
            }

            showIf((((uforegradFraBeregning.lessThan(100) and uforegradFraBeregning.greaterThan(0)) or (utbetalingsgrad.lessThan(uforegradFraBeregning))) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                title1 {
                    text(
                        bokmal { +"For deg som kombinerer uføretrygd og inntekt" },
                        nynorsk { +"For deg som kombinerer uføretrygd og inntekt" },
                    )
                }
            }

            showIf((utbetalingsgrad.equalTo(uforegradFraBeregning) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Du har mulighet til å ha inntekt ved siden av uføretrygden din. Det lønner seg å jobbe, fordi inntekt og uføretrygd alltid vil være høyere enn uføretrygd alene." },
                        nynorsk { +"Det er mogleg for deg å ha inntekt ved sida av uføretrygda di. Det lønner seg å jobbe fordi inntekt og uføretrygd alltid vil vere høgare enn uføretrygd åleine." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Utbetalingen av uføretrygden din er redusert fordi du har inntekt utover bunnfradraget. Det lønner seg likevel å jobbe, fordi inntekt og uføretrygd alltid vil være høyere enn uføretrygd alene." },
                        nynorsk { +"Utbetalinga av uføretrygda di er redusert fordi du har inntekt utover botnfrådraget. Det lønner seg å jobbe, fordi inntekt og uføretrygd alltid er høgare enn uføretrygd åleine." },
                    )
                }
            }
            showIf(kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD)) {
                showIf(pesysData.vedtak.vedtakFattetDatoEllerIdag.year.lessThan(pesysData.beregning.virkFom.year)) {
                    paragraph {
                        text(
                            bokmal { +"Tallene under gjelder for " + pesysData.beregning.virkFom.year.format() },
                            nynorsk { +"Tallene under gjeld for " + pesysData.beregning.virkFom.year.format() },
                            FontType.BOLD
                        )
                    }
                }
            }

            showIf((uforegradFraBeregning.equalTo(100) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                showIf(!pesysData.harVTA and ieuInntekt.equalTo(0)) {
                    paragraph {
                        text(
                            bokmal { +"Du kan tjene " + bunnfradrag.format() + " uten at uføretrygden din blir redusert. Dette er bunnfradraget ditt. " },
                            nynorsk { +"Du kan tene " + bunnfradrag.format() + " utan at uføretrygda di blir redusert. Dette er botnfrådraget ditt. " },
                        )
                    }
                }
            }

            showIf((pesysData.harVTA and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Du kan ha en årlig inntekt på folketrygdens grunnbeløp fordi du er i varig tilrettelagt arbeid, uten at uføretrygden din blir redusert. I dag er dette " + bunnfradrag.format() + ". Dette er bunnfradraget ditt." },
                        nynorsk { +"Du kan ha ei årleg inntekt på grunnbeløpet i folketrygda mens du er i varig tilrettelagt arbeid utan at uføretrygda di blir redusert. I dag er dette " + bunnfradrag.format() + ". Dette er botnfrådraget ditt." },
                    )
                }
            }

            showIf((!pesysData.harVTA and (uforegradFraBeregning.lessThan(100) and uforegradFraBeregning.greaterThan(0)) or ((ieuInntekt).greaterThan(0) and uforegradFraBeregning.equalTo(100)) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Vi har lagt til grunn at du framover skal ha en inntekt på " + storstAvOieuOgForventetInntekt.format() + " per år. Du kan tjene " + bunnfradrag.format() + " uten at uføretrygden din blir redusert. Dette er bunnfradraget ditt. " },
                        nynorsk { +"Vi har lagt til grunn at du framover skal ha ei inntekt på " + storstAvOieuOgForventetInntekt.format() + " per år. Du kan tene " + bunnfradrag.format() + " utan at uføretrygda di blir redusert. Dette er botnfrådraget ditt. " },
                    )
                }
            }

            showIf((kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Vi bruker en fastsatt prosentandel når vi justerer uføretrygden din ut fra inntekt. Denne prosentandelen kaller vi reduksjonsprosent. " },
                        nynorsk { +"Vi bruker ein fastsett prosentdel når vi justerer uføretrygda di ut frå inntekt. Denne prosentdelen kallar vi reduksjonsprosent. " },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Reduksjonsprosenten din er " + reduksjonsprosent.format() + " prosent. Vi justerer uføretrygden din bare ut fra den delen av inntekten som er høyere enn " + bunnfradrag.format() + ". Det betyr at vi trekker fra et beløp som tilsvarer " + reduksjonsprosent.format() + " prosent av inntekten din over " + bunnfradrag.format() + ". " },
                        nynorsk { +"Reduksjonsprosenten din er " + reduksjonsprosent.format() + " prosent. Vi justerer uføretrygda di berre ut frå den delen av inntekta som er høgare enn " + bunnfradrag.format() + ". Det betyr at vi trekkjer frå eit beløp som svarer til " + reduksjonsprosent.format() + " prosent av inntekta di over " + bunnfradrag.format() + ". " },
                    )
                    showIf((utbetalingsgrad.lessThan(uforegradFraBeregning))) {
                        showIf(nettoAkkPlussNettoRestAr.greaterThan(0)) {
                            text(
                                bokmal { +"Ut fra den årlige inntekten din vil uføretrygden utgjøre " + nettoAkkPlussNettoRestAr.format() + "." },
                                nynorsk { +"På bakgrunn av den innmelde inntekta di utgjer uføretrygda di " + nettoAkkPlussNettoRestAr.format() + "." },
                            )

                            showIf((not(FUNKSJON_FF_CheckIfFirstDayAndMonthOfYear(virkningFom)))) {
                                showIf(pesysData.vedtak.vedtakFattetDatoEllerIdag.year.equalTo(pesysData.beregning.virkFom.year)) {
                                    text(
                                        bokmal { +" Hittil i år har du fått utbetalt " + utOrdinerNettoAkk.format() + "." },
                                        nynorsk { +" Hittil i år har du fått utbetalt " + utOrdinerNettoAkk.format() + "." },
                                    )
                                }
                            }
                            text(
                                bokmal { +" Du har derfor rett til en utbetaling av uføretrygd på " + utOrdinerNetto.format() + " per måned." },
                                nynorsk { +" Du har derfor rett til ei utbetaling av uføretrygd på " + utOrdinerNetto.format() + " per månad." },
                            )
                        }.orShow {
                            text(
                                bokmal { +"Ut fra den årlige inntekten din vil uføretrygden ikke komme til utbetaling." },
                                nynorsk { +"På bakgrunn av den årlege inntekta di kjem uføretrygda ikkje til utbetaling." },
                            )
                        }
                    }

                }
                showIf(gjenlevendetilleggInnvilget) {
                    paragraph {
                        text(
                            bokmal { +"Tjener du mer enn bunnfradraget ditt, reduserer vi gjenlevendetillegget ditt med samme prosent som vi reduserer uføretrygden din med." },
                            nynorsk { +"Tener du meir enn botnfrådraget ditt, reduserer vi attlevandetillegget ditt med same prosent som vi reduserer uføretrygda di med." },
                        )
                    }
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and belopRedusert and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text (
                        bokmal { + "Vi har derfor redusert utbetalingen av uføretrygden din." },
                        nynorsk { + "Vi har derfor redusert utbetaling av uføretrygda di." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and belopOkt and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text (
                        bokmal { + "Vi har derfor økt utbetalingen av uføretrygden din." },
                        nynorsk { + "Vi har derfor auka utbetaling av uføretrygda di." },
                    )
                }
            }

            showIf((kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                paragraph {
                    text(
                        bokmal { +"Blir uføretrygden din redusert på grunn av inntekt beholder du likevel uføregraden din på " + uforegradFraBeregning.format() + " prosent. Du får utbetalt hele uføretrygden igjen dersom du tjener mindre enn bunnfradraget ditt." },
                        nynorsk { +"Blir uføretrygda di redusert på grunn av inntekt beheld du likevel uføregraden din på " + uforegradFraBeregning.format() + " prosent. Du får utbetalt heile uføretrygda att dersom du tener mindre enn botnfrådraget ditt." },
                    )
                }
            }

            showIf((utbetalingsgrad.equalTo(uforegradFraBeregning) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                title1 {
                    text(
                        bokmal { +"Du må melde fra om eventuell inntekt" },
                        nynorsk { +"Du må melde frå om eventuell inntekt" },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Dersom du er i jobb eller har planer om å jobbe, må du melde fra om eventuelle endringer i inntekten din. Det er viktig at du melder fra så tidlig som mulig, slik at du får riktig utbetaling av uføretrygd. Dette kan du gjøre under menyvalget " + quoted("uføretrygd") + " når du logger deg inn på $NAV_URL. Her kan du legge inn hvor mye du forventer å tjene i løpet av året. Du vil da kunne se hvor mye du vil få utbetalt i uføretrygd ved siden av inntekten din." },
                        nynorsk { +"Dersom du er i jobb eller har planar om å jobbe, må du melde frå om eventuelle endringar i inntekta di. Det er viktig at du melder frå så tidleg som råd, slik at du får rett utbetaling av uføretrygd. Dette kan du gjere under menyvalet " + quoted("uføretrygd") + " når du logger deg inn på $NAV_URL. Her kan du leggje inn kor mykje du forventar å tene i løpet av året. Du vil då kunne sjå kor mykje du kjem til å få betalt ut i uføretrygd ved sida av inntekta di." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                title1 {
                    text(
                        bokmal { +"Du må melde fra om endringer i inntekten" },
                        nynorsk { +"Du må melde frå om endringar i inntekta" },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Du kan melde fra om inntektsendringer under menyvalget " + quoted("uføretrygd") + " når du logger deg inn på $NAV_URL. Her kan du legge inn endringer i den forventede årlige inntekten, og se hva dette betyr for utbetalingen av uføretrygden din. For at du skal få en jevn utbetaling av uføretrygden, er det viktig at du melder fra om inntektsendringer så tidlig som mulig." },
                        nynorsk { +"Du kan melde frå om inntektsendringar under menyvalget " + quoted("uføretrygd") + " når du logger deg inn på $NAV_URL. Her kan du leggje inn endringar i den forventa årlege inntekta og sjå kva dette har å seie for utbetalinga av uføretrygda di. For at du skal få ei jamn utbetaling av uføretrygda er det viktig at du melder frå om inntektsendringar så tidleg som mogleg." },
                    )
                }
                showIf(bunnfradragUnderInntektstak) {
                    paragraph {
                        text(
                            bokmal { +"Vi gjør oppmerksom på at det ikke utbetales uføretrygd når inntekten din utgjør mer enn 80 prosent av inntekten du hadde før du ble ufør, det vil si " + inntektstak.format() + " per år. Inntekten er justert opp til dagens verdi." },
                            nynorsk { +"Vi gjer merksam på at det ikkje blir utbetalt uføretrygd når inntekta di utgjer meir enn 80 prosent av inntekta du hadde før du blei ufør, det vil seie " + inntektstak.format() + " per år. Inntekta er justert opp til dagens verdi." },
                        )
                    }
                }.orShow {
                    includePhrase(BegrensetFribelopTekst(bunnfradrag))
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                val harBarnetillegg = barnetilleggInnvilget

                paragraph {
                    text(
                        bokmal {
                            +"Vi vil foreta et etteroppgjør hvis du har fått utbetalt for mye eller for lite uføretrygd " +
                                    ifElse(harBarnetillegg, "og barnetillegg ", "") +
                                    "i løpet av året. Dette gjør vi når likningen fra Skatteetaten er klar. Har du fått utbetalt for lite i uføretrygd" +
                                    ifElse(harBarnetillegg, " og barnetillegg", "") +
                                    ", vil vi utbetale dette beløpet til deg. Hvis du har fått utbetalt for mye i uføretrygd" +
                                    ifElse(harBarnetillegg, " og barnetillegg", "") +
                                    ", må du betale dette tilbake."
                        },
                        nynorsk {
                            +"Vi gjer eit etteroppgjer dersom du har fått utbetalt for mykje eller for lite uføretrygd " +
                                    ifElse(harBarnetillegg, "og barnetillegg ", "") +
                                    "i løpet av året. Dette gjer vi når likninga frå Skatteetaten er klar. Har du fått utbetalt for lite i uføretrygd" +
                                    ifElse(harBarnetillegg, " og barnetillegg", "") +
                                    ", vil vi betale deg dette beløpet. Dersom du har fått utbetalt for mykje i uføretrygd" +
                                    ifElse(harBarnetillegg, " og barnetillegg", "") +
                                    ", må du betale dette tilbake."
                        },
                    )
                }
            }

            showIf((barnetilleggInnvilget and harBtKravlinje)) {
                title1 {
                    text(
                        bokmal { +"Slik påvirker inntekt barnetillegget ditt " },
                        nynorsk { +"Slik verkar inntekt inn på barnetillegget ditt" },
                    )
                }
            }

            //IF(  (PE_Vedtaksdata_BeregningsData_Beregning_BeregningYtelseKomp_BarnetilleggSerkull_BTSBinnvilget = true  OR PE_Vedtaksdata_BeregningsData_Beregning_BeregningYtelseKomp_BarnetilleggFelles_BTFBinnvilget = true) AND PE_Vedtaksdata_Kravhode_SokerBT = true AND ((PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggFellesYK_BelopGammelBTFB <> PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggFellesYK_BelopNyBTFB) OR (PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggSerkullYK_BelopGammelBTSB <> PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggSerkullYK_BelopNyBTSB)) AND PE_Vedtaksdata_Kravhode_KravArsakType <> "soknad_bt" AND PE_Vedtaksdata_Kravhode_KravArsakType <> "soknad_bt" AND PE_Vedtaksbrev_Vedtaksdata_BeregningsData_BeregningUfore_Reduksjonsgrunnlag_SumBruttoForReduksjonBT > PE_Vedtaksbrev_Vedtaksdata_BeregningsData_BeregningUfore_Reduksjonsgrunnlag_SumBruttoEtterReduksjonBT AND PE_Vedtaksbrev_Vedtaksdata_BeregningsData_BeregningUfore_Reduksjonsgrunnlag_SumBruttoEtterReduksjonBT <> 0 ) THEN      INCLUDE ENDIF
            showIf(
                (barnetilleggInnvilget and harBtKravlinje and ((btfbBelopGammel.notEqualTo(btfbBelopNy)) or (btsbBelopGammel.notEqualTo(btsbBelopNy))) and kravarsak.notEqualTo(Arsak.SOKNAD_BT) and sumBruttoForReduksjonBt
                    .greaterThan(sumBruttoEtterReduksjonBt) and sumBruttoEtterReduksjonBt.notEqualTo(0))
            ) {
                paragraph {
                    text(
                        bokmal { +"Barnetillegget i uføretrygden din er endret fordi " + fritekst("årsak til endring") + "." },
                        nynorsk { +"Barnetillegget i uføretrygda di er endra fordi " + fritekst("årsak til endring") + "." },
                    )
                }
            }

            showIf(
                not(
                    (sumBruttoForReduksjonBt.greaterThan(0)
                            and sumBruttoEtterReduksjonBt.equalTo(0))
                )
            ) {

                includePhrase(
                    Barnetillegg.InntektensBetydningForBarnetillegg(
                        harSaerkullstillegg = btsbInnvilget,
                        harFellesbarnstillegg = btfbInnvilget,
                        nettoSaerkullstillegg = btsbNetto,
                        nettoFellesbarnstillegg = btfbNetto,
                        visAtEpsInntektIkkePaavirkerTillegget = sivilstandAnvendt.notEqualTo(ENSLIG) and sivilstandAnvendt.notEqualTo(ENSLIG_SEPARERT),
                        fellesbarnOmtale = barnetBarnaFelles,
                        epsBokmal = epsBorMedBokmal,
                        epsNynorsk = epsBorMedNynorsk,
                    )
                )

                showIf(barnetilleggInnvilget) {
                    paragraph {
                        text(
                            bokmal { +"Endringer i inntekten din " },
                            nynorsk { +"Endringar i inntekta di " },
                        )

                        showIf(btfbInnvilget) {
                            text(
                                bokmal { +"og til din " + epsBorMedBokmal + " " },
                                nynorsk { +"og til " + epsBorMedNynorsk + " din " },
                            )
                        }

                        text(
                            bokmal { +"kan ha betydning for barnetillegget ditt. Du kan enkelt melde fra om inntektsendringer under menyvalget «uføretrygd» på $NAV_URL." },
                            nynorsk { +"kan ha betydning for barnetillegget ditt. Du kan enkelt melde frå om inntektsendringar under menyvalet «uføretrygd» på $NAV_URL." },
                        )
                    }
                }

                showIf(barnetilleggInnvilget) {
                    paragraph {
                        text(
                            bokmal { +"Inntekten din består av uføretrygd for de " + fritekst("antall mnd") + " gjenstående månedene av året." },
                            nynorsk { +"Inntekta di består av uføretrygd for dei " + fritekst("antall mnd") + " gjenstående månedene av året." }
                        )
                        showIf(btfbInnvilget) {
                            text(
                                bokmal { +" Din " + epsBorMedBokmal + "s inntekt består av inntekt de " + fritekst("antall mnd") + " gjenstående månedene av året, fratrukket " + fritekst("antall mnd") + "/12 av folketrygdens grunnbeløp. Folketrygdens grunnbeløp er for tiden " + grunnbelop.format() + "." },
                                nynorsk { +" Din " + epsBorMedNynorsk + "s inntekt består av inntekt de " + fritekst("antall mnd") + " gjenstående månedene av året, fratrukket " + fritekst("antall mnd") + "/12 av grunnbeløpet i folketrygda. Grunnbeløpet i folketrygda er for tida " + grunnbelop.format() + "." }
                            )
                        }
                        showIf(btfbInnvilget and btsbInnvilget) {
                            text(
                                bokmal { +" Barnetillegget for barn som ikke bor med begge foreldre er kun beregnet utfra din inntekt." },
                                nynorsk { +" Barnetillegget for barn som ikkje bur med begge foreldre er kun berekna utfra inntekta di." },
                            )
                        }
                    }
                }

                showIf(btfbInnvilget) {
                    paragraph {
                        text(
                            bokmal { +"Inntekten din er " + btfbBrukersInntektTilAvkortning.format() + " og inntekten til din " + epsBorMedBokmal + " er " + btfbInntektAnnenForelder.format() + ". " },
                            nynorsk { +"Inntekta di er " + btfbBrukersInntektTilAvkortning.format() + ", og inntekta til " + epsBorMedNynorsk + " din er " + btfbInntektAnnenForelder.format() + ". " },
                        )

                        showIf((btfbBelopFratrukketAnnenForeldersInntekt.greaterThan(0))) {
                            text(
                                bokmal { +"Folketrygdens grunnbeløp på inntil " + grunnbelop.format() + " er holdt utenfor inntekten til din " + epsBorMedBokmal + ". " },
                                nynorsk { +"Grunnbeløpet i folketrygda på inntil " + grunnbelop.format() + " er halde utanfor inntekta til " + epsBorMedNynorsk + " din. " }
                            )
                        }

                        showIf(((not(btsbInnvilget) and btfbJusteringsbelopPerAr0 and not(btfbNetto0)))) {
                            text(
                                bokmal { +"Til sammen er inntektene " + btfbInntektHoyereLavere + " enn fribeløpet ditt på " + btfbFribelop.format() + ". Barnetillegget ditt er derfor " },
                                nynorsk { +"Til saman er inntektene " + btfbInntektHoyereLavere + " enn fribeløpet ditt på " + btfbFribelop.format() + ". Barnetillegget ditt er derfor " },
                            )
                        }

                        showIf(((not(btsbInnvilget) and btfbJusteringsbelopPerAr0 and not(btfbNetto0) and btfbFradrag0))) {
                            text(
                                bokmal { +"ikke " },
                                nynorsk { +"ikkje " },
                            )
                        }

                        showIf(((not(btsbInnvilget) and btfbJusteringsbelopPerAr0 and not(btfbNetto0)))) {
                            text(
                                bokmal { +"redusert. " },
                                nynorsk { +"redusert. " },
                            )
                        }

                        showIf(((btfbJusteringsbelopPerAr.notEqualTo(0) and not(btsbInnvilget)))) {
                            text(
                                bokmal { +"Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget. " },
                                nynorsk { +"Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget. " },
                            )
                        }

                        showIf(((btfbJusteringsbelopPerAr.notEqualTo(0) and not(btsbInnvilget) and btfbNetto0))) {
                            text(
                                bokmal { +"Du har allerede fått utbetalt det du har rett til i år, og får derfor ikke utbetalt barnetillegg for resten av året. " },
                                nynorsk { +"Du har allereie fått utbetalt det du har rett til i år, og får derfor ikkje utbetalt barnetillegg for resten av året. " },
                            )
                        }
                    }
                }

                showIf((btsbInnvilget and not(btfbInnvilget))) {
                    paragraph {
                        showIf(((btsbNetto.greaterThan(0) and btsbJusteringsbelopPerAr0 and btsbInnvilgetIkkeBtfb))) {
                            text(
                                bokmal { +"Inntekten din på " + btsbInntektBruktIAvkortning.format() + " er " + btsbInntektHoyereLavere + " enn fribeløpet ditt på " + btsbFribelop.format() + ". Barnetillegget ditt er derfor " },
                                nynorsk { +"Inntekta di på " + btsbInntektBruktIAvkortning.format() + " er " + btsbInntektHoyereLavere + " enn fribeløpet ditt på " + btsbFribelop.format() + ". Barnetillegget ditt er derfor " },
                            )
                        }

                        showIf(((btsbNetto.greaterThan(0) and btsbJusteringsbelopPerAr0 and btsbInnvilgetIkkeBtfb and btsbInntektBruktIAvkortning.lessThanOrEqual(btsbFribelop)))) {
                            text(
                                bokmal { +"ikke " },
                                nynorsk { +"ikkje " },
                            )
                        }

                        showIf(((btsbNetto.greaterThan(0) and btsbJusteringsbelopPerAr0 and btsbInnvilgetIkkeBtfb))) {
                            text(
                                bokmal { +"redusert ut fra inntekt. " },
                                nynorsk { +"redusert ut frå inntekt. " },
                            )
                        }

                        showIf(((btsbNetto0 and btsbJusteringsbelopPerAr0 and btsbInnvilgetIkkeBtfb))) {
                            text(
                                bokmal { +"Inntekten din er " + btsbInntektBruktIAvkortning.format() + ". " },
                                nynorsk { +"Inntekta di er " + btsbInntektBruktIAvkortning.format() + ". " },
                            )
                        }

                        showIf(((btsbInnvilgetOgJustert))) {
                            text(
                                bokmal { +"Inntekten din er " + btsbInntektBruktIAvkortning.format() + ". Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget. " },
                                nynorsk { +"Inntekta di er " + btsbInntektBruktIAvkortning.format() + ". Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget. " },
                            )

                            showIf((btsbNetto0)) {
                                text(
                                    bokmal { +"Du har allerede fått utbetalt det du har rett til i år, og får derfor ikke utbetalt barnetillegg for resten av året." },
                                    nynorsk { +"Du har allereie fått utbetalt det du har rett til i år, og får derfor ikkje utbetalt barnetillegg for resten av året." },
                                )
                            }
                        }
                    }
                }

                showIf((tbu1286Del1 or tbu1286Del2 or tbu1286Del3)) {
                    paragraph {

                        showIf((tbu1286Del1 and btsbNetto.notEqualTo(0) and btsbJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"Inntekten din er " + btsbInntektHoyereLavere + " enn " + btsbFribelop.format() + ", som er fribeløpet for barnetillegget til " + barnetBarnaSerkull + " som ikke bor sammen med begge foreldrene. " },
                                nynorsk { +"Inntekta di er " + btsbInntektHoyereLavere + " enn " + btsbFribelop.format() + ", som er fribeløpet for barnetillegget til " + barnetBarnaSerkull + " som ikkje bur saman med begge foreldra. " },
                            )
                        }

                        showIf((tbu1286Del1 and btsbNetto.notEqualTo(0) and ((btsbFradrag.greaterThan(0) and btfbFradrag0) or (btsbFradrag0 and btfbFradrag.greaterThan(0))) and btsbJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"Dette barnetillegget er derfor " + ifElse(btsbNettoLikBrutto, "ikke ", "") + "redusert ut fra inntekt. " },
                                nynorsk { +"Dette barnetillegget er derfor " + ifElse(btsbNettoLikBrutto, "ikkje ", "") + "redusert ut frå inntekt. " },
                            )
                        }

                        showIf((tbu1286Del1 and not(btfbNetto0) and btfbJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"Til sammen er " },
                                nynorsk { +"Til saman er " },
                            )
                        }

                        showIf((tbu1286Del1 and not(btfbNetto0) and ((btsbFradrag0 and btfbFradrag0) or (btsbFradrag.greaterThan(0) and btfbFradrag.greaterThan(0))) and btfbJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"også " },
                                nynorsk { +"også " },
                            )
                        }

                        showIf((tbu1286Del1 and not(btfbNetto0) and btfbJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"inntektene til deg og din " + epsBorMedBokmal + " " + btfbInntektHoyereLavere + " enn " + btfbFribelop.format() + ", som er fribeløpet for barnetillegget til " + barnetBarnaFelles + " som bor med begge sine foreldre. " },
                                nynorsk { +"inntektene til deg og " + epsBorMedNynorsk + " din " + btfbInntektHoyereLavere + " enn " + btfbFribelop.format() + ", som er fribeløpet for barnetillegget til " + barnetBarnaFelles + " som bur saman med begge foreldra sine. " },
                            )
                        }

                        showIf((tbu1286Del1 and ((btsbFradrag.greaterThan(0) and btfbFradrag0) or (btsbFradrag0 and btfbFradrag.greaterThan(0))) and not(btfbNetto0) and btfbJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"Dette barnetillegget er derfor " },
                                nynorsk { +"Dette barnetillegget er derfor " },
                            )
                        }

                        showIf((tbu1286Del1 and btfbNetto.equalTo(btfbBrutto) and ((btsbFradrag.greaterThan(0) and btfbFradrag0) or (btsbFradrag0 and btfbFradrag.greaterThan(0))) and not(btfbNetto0) and btfbJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"ikke " },
                                nynorsk { +"ikkje " },
                            )
                        }

                        showIf((tbu1286Del1 and ((btsbFradrag.greaterThan(0) and btfbFradrag0) or (btsbFradrag0 and btfbFradrag.greaterThan(0))) and not(btfbNetto0) and btfbJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"redusert ut fra inntekt. " },
                                nynorsk { +"redusert ut frå inntekt. " },
                            )
                        }

                        showIf(
                            (tbu1286Del1 and not(btfbNetto0) and btsbNetto.notEqualTo(0) and ((btsbFradrag0 and btfbFradrag0) or (btsbFradrag.greaterThan(0) and btfbFradrag.greaterThan(0))) and btsbJusteringsbelopPerAr
                                .equalTo(0) and btfbJusteringsbelopPerAr0)
                        ) {
                            text(
                                bokmal { +"Barnetilleggene er derfor" },
                                nynorsk { +"Desse barnetillegga er derfor" },
                            )
                        }

                        showIf(
                            (tbu1286Del1 and (btfbNetto.equalTo(btfbBrutto) and btsbNetto.equalTo(btsbBrutto)) and (not(btfbNetto0) and btsbNetto.notEqualTo(0)) and ((btsbFradrag0 and btfbFradrag
                                .equalTo(0)) or (btsbFradrag.greaterThan(0) and btfbFradrag.greaterThan(0))) and btsbJusteringsbelopPerAr0 and btfbJusteringsbelopPerAr0)
                        ) {
                            text(
                                bokmal { +" ikke" },
                                nynorsk { +" ikkje" },
                            )
                        }

                        showIf(
                            (tbu1286Del1 and not(btfbNetto0) and btsbNetto.notEqualTo(0) and ((btsbFradrag0 and btfbFradrag0) or (btsbFradrag.greaterThan(0) and btfbFradrag.greaterThan(0))) and btsbJusteringsbelopPerAr
                                .equalTo(0) and btfbJusteringsbelopPerAr0)
                        ) {
                            text(
                                bokmal { +" redusert ut fra inntekt. " },
                                nynorsk { +" redusert ut frå inntekt. " },
                            )
                        }

                        showIf(((tbu1286Del2))) {
                            text(
                                bokmal { +"Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget for " + barnetBarnaFelles + " som bor med begge sine foreldre. " },
                                nynorsk { +"Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget for " + barnetBarnaFelles + " som bur saman med begge foreldra sine. " },
                            )
                        }

                        showIf(((tbu1286Del2 and btfbNetto0))) {
                            text(
                                bokmal { +"Du har allerede fått utbetalt det du har rett til i år, og får derfor ikke utbetalt barnetillegg for resten av året. " },
                                nynorsk { +"Du har allereie fått utbetalt det du har rett til i år, og får derfor ikkje utbetalt barnetillegg for resten av året. " },
                            )
                        }

                        showIf(((tbu1286Del3))) {
                            text(
                                bokmal { +"Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget for " + barnetBarnaSerkull + " som ikke bor sammen med begge foreldrene. " },
                                nynorsk { +"Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget for " + barnetBarnaSerkull + " som ikkje bur saman med begge foreldra. " },
                            )
                        }

                        showIf(((tbu1286Del3 and btsbNetto0))) {
                            text(
                                bokmal { +"Du har allerede fått utbetalt det du har rett til i år, og får derfor ikke utbetalt barnetillegg for resten av året. " },
                                nynorsk { +"Du har allereie fått utbetalt det du har rett til i år, og får derfor ikkje utbetalt barnetillegg for resten av året. " },
                            )
                        }
                    }
                }

                showIf((btsbInnvilget and btsbNetto0 and btsbJusteringsbelopPerAr0 and (not(btfbNetto0) or not(btfbInnvilget)))) {
                    paragraph {
                        text(
                            bokmal { +"Barnetillegget " },
                            nynorsk { +"Barnetillegget " },
                        )

                        showIf(btfbInnvilget) {
                            text(
                                bokmal { +"for " + barnetBarnaSerkull + " som ikke bor sammen med begge foreldrene, " },
                                nynorsk { +"for " + barnetBarnaSerkull + " som ikkje bur saman med begge foreldra sine, " },
                            )
                        }
                        text(
                            bokmal { +"blir ikke utbetalt fordi du " },
                            nynorsk { +"blir ikkje utbetalt fordi du " },
                        )

                        showIf(btfbInnvilget) {
                            text(
                                bokmal { +"alene " },
                                nynorsk { +"åleine " },
                            )
                        }
                        text(
                            bokmal { +"har en samlet inntekt som er høyere enn " + btsbInntektstak.format() + ". Inntekten din er over grensen for å få utbetalt barnetillegg." },
                            nynorsk { +"har ei samla inntekt som er høgare enn " + btsbInntektstak.format() + ". Inntekta di er over grensa for å få utbetalt barnetillegg. " },
                        )
                    }
                }

                showIf((btfbInnvilget and btfbNetto0 and btfbJusteringsbelopPerAr0 and (btsbNetto.notEqualTo(0) or not(btsbInnvilget)))) {
                    paragraph {
                        text(
                            bokmal { +"Barnetillegget" },
                            nynorsk { +"Barnetillegget " },
                        )

                        showIf(btsbInnvilget) {
                            text(
                                bokmal { +" for " + barnetBarnaFelles + " som bor med begge sine foreldre," },
                                nynorsk { +"for " + barnetBarnaFelles + " som bur saman med begge foreldra sine, " },
                            )
                        }
                        text(
                            bokmal { +" blir ikke utbetalt fordi dere har en samlet inntekt som er høyere enn " + btfbInntektstak.format() + ". De samlede inntektene er over grensen for å få utbetalt barnetillegg." },
                            nynorsk { +"blir ikkje utbetalt fordi dei har ei samla inntekt som er høgare enn " + btfbInntektstak.format() + ". Dei samla inntektene er over grensa for å få utbetalt barnetillegg." },
                        )
                    }
                }

                showIf(((btsbInnvilget and btsbNetto0 and btsbJusteringsbelopPerAr0) and (btfbInnvilget and btfbNetto0 and btfbJusteringsbelopPerAr0))) {
                    paragraph {
                        text(
                            bokmal { +"Barnetillegget for " + barnetBarnaFelles + " som bor med begge sine foreldre, blir ikke utbetalt fordi de samlede inntektene er høyere enn " + btfbInntektstak.format() + ". Barnetillegget for " + barnetBarnaSerkull + " som ikke bor sammen med begge foreldrene, blir heller ikke utbetalt fordi inntekten din alene er høyere enn " + btsbInntektstak.format() + ". Inntektene er over grensen for å få utbetalt barnetillegg." },
                            nynorsk { +"Barnetillegget for " + barnetBarnaFelles + " som bur saman med begge foreldra sine, blir ikkje utbetalt fordi dei samla inntektene er høgare enn " + btfbInntektstak.format() + ". Barnetillegget for " + barnetBarnaSerkull + " som ikkje bur saman med begge foreldra, blir heller ikkje utbetalt fordi inntekta di åleine er høgare enn " + btsbInntektstak.format() + ". Inntektene er over grensa for å få utbetalt barnetillegg." },
                        )
                    }
                }

                showIf(barnetilleggInnvilget) {
                    paragraph {
                        text(
                            bokmal { +"Du kan lese mer om beregningen av barnetillegg i vedlegget «${OPPLYSNINGER_OM_BEREGNINGEN_BOKMAL}»." },
                            nynorsk { +"Du kan lese meir om berekninga av barnetillegg i vedlegget «${OPPLYSNINGER_OM_BEREGNINGEN_NYNORSK}»." },
                        )
                    }
                }
            }

            showIf(barnetilleggInnvilget) {

                showIf((antallInnvilgedeBtKravlinjer.greaterThan(0))) {
                    includePhrase(Barnetillegg.BarnetilleggPavirkesAvUtlandsopphold)
                }
            }

            showIf((ektefelletilleggInnvilget and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                title1 {
                    text(
                        bokmal { +"For deg som mottar ektefelletillegg" },
                        nynorsk { +"For deg som får ektefelletillegg" },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Du mottar ektefelletillegg i uføretrygden din. Dette tillegget blir ikke endret som følge av endring i uføretrygden din." },
                        nynorsk { +"Du får ektefelletillegg i uføretrygda di. Dette tillegget blir ikkje endra som følgje av endring i uføretrygda di." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"For å ha rett til ektefelletillegg fra 1. juli 2020 " },
                        nynorsk { +"For å ha rett til ektefelletillegg frå 1. juli 2020 " },
                    )
                    list {
                        item {
                            text(
                                bokmal { +"må du enten bo i Norge, innenfor EØS-området eller i et annet land Norge har trygdeavtale med" },
                                nynorsk { +"må du enten bu i Noreg, innanfor EØS-området eller i eit anna land Noreg har trygdeavtale med" },
                            )
                        }
                        item {
                            text(
                                bokmal { +"må også ektefellen/samboeren din være bosatt og oppholde seg i Norge, innenfor EØS-området eller et annet land Norge har trygdeavtale med" },
                                nynorsk { +"må også ektefellen/sambuaren din vere busett og opphalde seg i Noreg, innanfor EØS-området eller eit anna land Noreg har trygdeavtale med" },
                            )
                        }
                    }
                }
                paragraph {
                    text(
                        bokmal { +"Hvis du planlegger å flytte eller oppholde deg i et annet land, må du kontakte oss slik at vi kan ta stilling til om du fortsatt har rett til ektefelletillegg. Dette gjelder også hvis ektefellen/samboeren din du forsørger skal oppholde seg i et annet land." },
                        nynorsk { +"Om du planlegg å flytte eller opphalde deg i eit anna land må du kontakte oss slik at vi kan ta stilling til om du fortsatt har rett til ektefelletillegg. Dette gjeld også om ektefellen/sambuaren du forsørgjer skal opphalde seg i eit anna land." },
                    )
                }
            }

            showIf((harLopendeAlderspensjon and kravarsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                includePhrase(Ufoeretrygd.KombinereUforetrygdAldersPensjon)
            }

            showIf((belopOkt and utbetalingsgrad.equalTo(uforegradFraBeregning) and pesysData.vedtaksinfo.virkningsdatoTidligereMnd)) {
                includePhrase(Ufoeretrygd.EtterbetalingUforetrygd(onsketvirkningsdato, visTekstOmRenter ))
            }

            showIf((antallBeregningsperioder.greaterThan(1) and belopRedusert and utbetalingsgrad.equalTo(uforegradFraBeregning) and pesysData.vedtaksinfo.virkningsdatoTidligereMnd)) {
                title1 {
                    text(
                        bokmal { +"Tilbakekreving av uføretrygd" },
                        nynorsk { +"Tilbakekrevjing av uføretrygd" },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Fordi uføretrygden din er redusert tilbake i tid, betyr dette at du har fått utbetalt for mye i uføretrygd. Du får eget brev med varsel om eventuell tilbakekreving av det feilutbetalte beløpet." },
                        nynorsk { +"Fordi uføretrygda di er redusert tilbake i tid, betyr dette at du har fått utbetalt for mykje i uføretrygd. Du får eit eiga brev med varsel om ei eventuell tilbakekrevjing av det feilutbetalte beløpet." },
                    )
                }
            }

            includePhrase(Ufoeretrygd.MeldeFraOmEndringer())
            includePhrase(Felles.RettTilAAKlage)
            includePhrase(Felles.RettTilInnsyn(vedleggDineRettigheterOgPlikterUfoere))
            includePhrase(Ufoeretrygd.SjekkUtbetalingene)
            includePhrase(Ufoeretrygd.Skattekort)
            includePhrase(Ufoeretrygd.SkattForDegSomBorIUtlandet(not(borIUtlandet)))
            includePhrase(Felles.HarDuSpoersmaal.ufoeretrygd)
        }

        @OptIn(RedigerbartVedlegg::class)
        includeAttachmentRedigerbarIfNotNull(VedleggId("endringUTMaanedligVedlegg"), vedleggMaanedligUfoeretrygdFoerSkatt, pesysData.maanedligUfoeretrygdFoerSkatt)
        @OptIn(RedigerbartVedlegg::class)
        includeAttachmentRedigerbar(VedleggId("endringUTBeregningVedlegg"), vedleggOpplysningerBruktIBeregningUTLegacy, pesysData.pe, pesysData.pe.inkluderopplysningerbruktiberegningen())
        includeAttachment(vedleggDineRettigheterOgPlikterUfore, pesysData.dineRettigheterOgPlikterUfore)
    }
}
