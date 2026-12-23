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
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.antallBeregningsperioder
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.avslagBarnetilleggNye
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.barnetillegg
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.benyttetSivilstand
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.beregning
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.brukersSivilstand
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.dineRettigheterOgPlikterUfore
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.grunnlag
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.harAlderspensjonLopendeEllerTilBehandling
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.harVTA
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.hjemler
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.institusjonsopphold
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.krav
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.kravFremsattDato
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.maanedligUfoeretrygdFoerSkatt
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.nyeInnvilgedeBarnetillegg
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.oifuVedVirkningstidspunkt
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.opphoersbegrunnelseEktefelletillegg
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.opphortEktefelletillegg
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.opphortGjenlevendetillegg
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.opphorteBarnetilleggNye
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.pe
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.reduksjonsgrunnlag
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.tillegg
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.vedtak
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.vedtaksinfo
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.vilkarsvurdering
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdV2Dto.pesysData.yrkesskade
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
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.btFellesbarnBelopEndret
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.barnetillegg.btSerkullsbarnBelopEndret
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

        with(pesysData) {
            val visTekstOmRenter = saksbehandlervalg("visTekstOmRenter", "Informasjon om renter på etterbetaling").bool()
            val txtOgEllerEktefelle = ifElse(tillegg.ektefelletilleggInnvilget, " og/eller ektefelle", "")

            //TODO fjern paranteser


            //TODO kan skrive om yrkesskade
            val ivsBegrunnelse = yrkesskade.safe { inntektVedSkadetidspunktBegrunnelse }
            val skadetidspunkt = yrkesskade.safe { skadetidspunkt }.ifNull(localDateNow)
            val inntektVedSkadetidspunkt = yrkesskade.safe { inntektVedSkadetidspunkt }.ifNull(Kroner(0))
            val yrkesskadegrad = yrkesskade.safe { yrkesskadegrad }.ifNull(0)

            //TODO dto
            val totalNettoTilRevurdering = beregning.beregningsresultatTilRevurderingTotalNetto.ifNull(Kroner(0))//TODO denne kan vel defaultes?
            val oifuKroner = oifuVedVirkningstidspunkt.ifNull(Kroner(0))//TODO fjern nullable, denne kan ikke være null

            //TODO: kan skrive om barnetillegg felles
            val btfbNetto = barnetillegg.btFellesbarn.safe { netto }.ifNull(Kroner(0))
            val btfbNetto0 = btfbNetto.equalTo(0)
            val btfbBrutto = barnetillegg.btFellesbarn.safe { brutto }.ifNull(Kroner(0))
            val btfbFribelop = barnetillegg.btFellesbarn.safe { fribelop }.ifNull(Kroner(0))
            val btfbFradrag = barnetillegg.btFellesbarn.safe { fradrag }.ifNull(Kroner(0))
            val btfbFradrag0 = btfbFradrag.equalTo(0)
            val btfbInntektstak = barnetillegg.btFellesbarn.safe { inntektstak }.ifNull(Kroner(0))
            val btfbJusteringsbelopPerAr = barnetillegg.btFellesbarn.safe { justeringsbelopPerAr }.ifNull(Kroner(0))
            val btfbJusteringsbelopPerAr0 = btfbJusteringsbelopPerAr.equalTo(0)
            val btfbBrukersInntektTilAvkortning = barnetillegg.btFellesbarn.safe { brukersInntektTilAvkorting }.ifNull(Kroner(0))
            val btfbInntektAnnenForelder = barnetillegg.btFellesbarn.safe { inntektAnnenForelder }.ifNull(Kroner(0))
            val btfbBelopFratrukketAnnenForeldersInntekt = barnetillegg.btFellesbarn.safe { belopFratrukketAnnenForeldersInntekt }.ifNull(Kroner(0))
            val btfbInntektBruktIAvkortning = barnetillegg.btFellesbarn.safe { inntektBruktIAvkorting }.ifNull(Kroner(0))
            val btfbInntektHoyereLavere = hoyereLavere(btfbInntektBruktIAvkortning.greaterThan(btfbFribelop))

            //TODO: kan skrive om barnetillegg særkull
            val btsbNetto = barnetillegg.btSerkullsbarn.safe { netto }.ifNull(Kroner(0))
            val btsbNetto0 = btsbNetto.equalTo(0)
            val btsbBrutto = barnetillegg.btSerkullsbarn.safe { brutto }.ifNull(Kroner(0))
            val btsbFribelop = barnetillegg.btSerkullsbarn.safe { fribelop }.ifNull(Kroner(0))
            val btsbFradrag = barnetillegg.btSerkullsbarn.safe { fradrag }.ifNull(Kroner(0))
            val btsbFradrag0 = btsbFradrag.equalTo(0)
            val btsbInntektstak = barnetillegg.btSerkullsbarn.safe { inntektstak }.ifNull(Kroner(0))
            val btsbJusteringsbelopPerAr = barnetillegg.btSerkullsbarn.safe { justeringsbelopPerAr }.ifNull(Kroner(0))
            val btsbJusteringsbelopPerAr0 = btsbJusteringsbelopPerAr.equalTo(0)
            val btsbInntektBruktIAvkortning = barnetillegg.btSerkullsbarn.safe { inntektBruktIAvkorting }.ifNull(Kroner(0))
            val btsbInntektHoyereLavere = hoyereLavere(btsbInntektBruktIAvkortning.greaterThan(btsbFribelop))
            val btsbNettoLikBrutto = btsbNetto.equalTo(btsbBrutto)

            val tbu1286Del1 = barnetillegg.fellesbarnInnvilget() and barnetillegg.serkullsbarnInnvilget() and ((btsbNetto.notEqualTo(0) and btsbJusteringsbelopPerAr0) or (btfbNetto.notEqualTo(0) and btfbJusteringsbelopPerAr0))
            val tbu1286Del2 = barnetillegg.fellesbarnInnvilget() and barnetillegg.serkullsbarnInnvilget() and btfbJusteringsbelopPerAr.notEqualTo(0)
            val tbu1286Del3 = barnetillegg.fellesbarnInnvilget() and barnetillegg.serkullsbarnInnvilget() and btsbJusteringsbelopPerAr.notEqualTo(0)

            //TODO kan disse skrives om?
            val sumBruttoForReduksjonBt = reduksjonsgrunnlag.safe { sumBruttoFoerReduksjonBt }.ifNull(Kroner(0))
            val sumBruttoEtterReduksjonBt = reduksjonsgrunnlag.safe { sumBruttoEtterReduksjonBt }.ifNull(Kroner(0))


            title {
                showIf(krav.arsak.equalTo(Arsak.SOKNAD_BT) and nyeInnvilgedeBarnetillegg.isNotEmpty()) {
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
                    tillegg.gjenlevendetilleggInnvilget.not() and
                            krav.kravGjelder.isNotAnyOf(KravGjelder.SOK_UU, KravGjelder.SOK_YS) and
                            krav.arsak.isNotAnyOf(Arsak.ENDRING_IFU, Arsak.ENDRET_INNTEKT, Arsak.BARN_ENDRET_INNTEKT, Arsak.EPS_ENDRET_INNTEKT, Arsak.BEGGE_FOR_END_IN, Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD, Arsak.OMGJ_ETTER_KLAGE, Arsak.OMGJ_ETTER_ANKE)
                ) {
                    paragraph {
                        text(
                            bokmal { +"Vi har endret uføretrygden din fra " + krav.virkFom.format() + "." },
                            nynorsk { +"Vi har endra uføretrygda di frå " + krav.virkFom.format() + "." }
                        )
                    }
                }

                showIf((nyeInnvilgedeBarnetillegg.isNotEmpty())) {
                    paragraph {
                        showIf(krav.arsak.equalTo(Arsak.SOKNAD_BT)) {
                            text(
                                bokmal { +"Vi har innvilget søknaden din om barnetillegg som vi mottok " + krav.mottattDato.format() + ". Du er innvilget barnetillegg i uføretrygden din for" },
                                nynorsk { +"Vi har innvilga søknaden din om barnetillegg som vi fekk " + krav.mottattDato.format() + ". Du er innvilga barnetillegg i uføretrygda di for" },
                            )
                        } orShow {
                            text(
                                bokmal { +"Barnetillegget i uføretrygden din er endret for" },
                                nynorsk { +"Barnetillegget i uføretrygda di er endra for" },
                            )
                        }
                        includePhrase(Felles.TextOrList(nyeInnvilgedeBarnetillegg.map(BarnetilleggFormatter), 0))

                        showIf(barnetillegg.fellesbarnInnvilget() and btfbNetto0 and (not(barnetillegg.serkullsbarnInnvilget()) or btsbNetto0)) {
                            text(
                                bokmal { +" Tillegget blir ikke utbetalt fordi inntekten til deg og din " + grunnlag.epsBorMedBmEntall() + " er over grensen for å få utbetalt barnetillegg." },
                                nynorsk { +" Tillegget blir ikkje utbetalt, fordi inntekta til deg og " + grunnlag.epsBorMedNnEntall() + " din er over grensa for å få utbetalt barnetillegg." },
                            )
                        }

                        showIf((barnetillegg.serkullsbarnInnvilget() and btsbNetto0 and not(barnetillegg.fellesbarnInnvilget()))) {
                            text(
                                bokmal { +" Tillegget blir ikke utbetalt fordi inntekten din er over grensen for å få utbetalt barnetillegg." },
                                nynorsk { +"Tillegget blir ikkje utbetalt fordi inntekta di er over grensa for å få utbetalt barnetillegg." }
                            )
                        }
                    }
                }

                showIf(avslagBarnetilleggNye.isNotEmpty()) {
                    paragraph {
                        text(
                            bokmal { +"Vi har avslått barnetillegg i uføretrygden din for" },
                            nynorsk { +"Vi har avslått barnetillegg i uføretrygda di for" },
                        )
                        includePhrase(Felles.TextOrList(avslagBarnetilleggNye.map(BarnetilleggFlereBarnFormatter), 0))
                    }
                    paragraph {
                        text(
                            bokmal { +"Se begrunnelse under avsnittet " + quoted("Derfor har vi avslått søknaden din om barnetillegg") + "." },
                            nynorsk { +"Sjå grunngiving under avsnittet " + quoted("Derfor har vi avslått søknaden din om barnetillegg") + "." },
                        )
                    }
                }

                showIf(krav.arsak.isOneOf(Arsak.OMGJ_ETTER_KLAGE, Arsak.OMGJ_ETTER_ANKE)) {
                    paragraph {
                        text(
                            bokmal { +"Vi har endret uføretrygden din fra " + krav.virkFom.format() + " fordi du har fått medhold i klagen din." },
                            nynorsk { +"Vi har endra uføretrygda di frå " + krav.virkFom.format() + " fordi du har fått medhald i klaga di." },
                        )
                    }
                }

                showIf((barnetillegg.erInnvilget() and krav.arsak.isOneOf(Arsak.ENDRET_INNTEKT, Arsak.BARN_ENDRET_INNTEKT, Arsak.EPS_ENDRET_INNTEKT, Arsak.BEGGE_FOR_END_IN))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har endret barnetillegget i uføretrygden din fordi du har meldt fra om inntektsendring." },
                            nynorsk { +"Vi har endra barnetillegget i uføretrygda di fordi du har meldt frå om inntektsendring." },
                        )
                    }
                }

                showIf(opphorteBarnetilleggNye.isNotEmpty()) {
                    paragraph {
                        text(
                            bokmal { +"Vi har vedtatt at barnetillegget i uføretrygden din opphører for" },
                            nynorsk { +"Vi har stansa barnetillegget i uføretrygda di for" },
                        )
                        includePhrase(Felles.TextOrList(opphorteBarnetilleggNye.map(BarnetilleggOpphorFormatter), 0))
                    }
                    paragraph {
                        text(
                            bokmal { +"Se begrunnelse under avsnittet " + quoted("Derfor har vi opphørt barnetillegget ditt") + "." },
                            nynorsk { +"Sjå grunngiving under avsnittet " + quoted("Derfor har vi stansa barnetillegget ditt") + "." },
                        )
                    }
                }

                showIf(opphortEktefelletillegg) {
                    paragraph {
                        text(
                            bokmal { +"Vi har opphørt ektefelletillegget i uføretrygden din fra " + krav.virkFom.format() + "." },
                            nynorsk { +"Vi har stansa ektefelletillegget i uføretrygda di frå " + krav.virkFom.format() + "." },
                        )
                    }
                }

                showIf(krav.kravGjelder.equalTo(KravGjelder.SOK_UU)) {
                    paragraph {
                        text(
                            bokmal { +"Vi har innvilget søknaden din om rettighet som ung ufør som vi mottok " + krav.mottattDato.format() + ". Vi har endret uføretrygden din fra " + krav.virkFom.format() + "." },
                            nynorsk { +"Vi har innvilga søknaden din om å få rettar som ung ufør som vi fekk " + krav.mottattDato.format() + ". Vi har endra uføretrygda di frå " + krav.virkFom.format() + "." },
                        )
                    }
                }

                showIf((yrkesskadegrad.equalTo(vilkarsvurdering.uforegrad) and krav.kravGjelder.equalTo(KravGjelder.SOK_YS))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har innvilget søknaden din om uføretrygd etter særbestemmelsene for yrkesskade eller yrkessykdom som vi mottok " + krav.mottattDato.format() + ". Vi har kommet fram til at hele uførheten din skyldes en godkjent yrkesskade eller yrkessykdom, og uføretrygden din er endret fra " + krav.virkFom.format() + "." },
                            nynorsk { +"Vi har innvilga søknaden din om uføretrygd etter særreglane for yrkesskade eller yrkessjukdom som vi fekk " + krav.mottattDato.format() + ". Vi har kome fram til at heile uførleiken din kjem av ein godkjend yrkesskade eller yrkessjukdom, og uføretrygda di er endra frå " + krav.virkFom.format() + "." },
                        )
                    }
                }

                showIf((yrkesskadegrad.lessThan(beregning.uforegrad) and krav.kravGjelder.equalTo(KravGjelder.SOK_YS))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har innvilget søknaden din om uføretrygd etter særbestemmelsene for yrkesskade eller yrkessykdom som vi mottok " + krav.mottattDato.format() + ". Vi har kommet fram til at " + yrkesskadegrad.format() + " prosent av uførheten din skyldes en godkjent yrkesskade eller yrkessykdom, og uføretrygden din er endret fra " + krav.virkFom.format() + "." },
                            nynorsk { +"Vi har innvilga søknaden din om uføretrygd etter særreglane for yrkesskade eller yrkessjukdom som vi fekk " + krav.mottattDato.format() + ". Vi har kome fram til at " + yrkesskadegrad.format() + " prosent av uførleiken din kjem av ein godkjend yrkesskade eller yrkessjukdom, og uføretrygda di er endra frå " + krav.virkFom.format() + "." },
                        )
                    }
                }

                showIf(krav.arsak.equalTo(Arsak.ENDRING_IFU)) {
                    paragraph {
                        text(
                            bokmal { +"Vi har innvilget søknaden din om endring av bunnfradrag. " },
                            nynorsk { +"Vi har innvilga søknaden din om endring av botnfrådrag. " },
                        )
                        text(
                            bokmal { +"Det nye bunnfradraget ditt har økt til " + beregning.bunnfradrag.format() + " fra " + krav.virkFom.format() + "." },
                            nynorsk { +"Det nye botnfrådraget ditt har auka til " + beregning.bunnfradrag.format() + " frå " + krav.virkFom.format() + "." },
                        )
                    }
                }

                showIf(tillegg.gjenlevendetilleggInnvilget and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD)) {
                    paragraph {
                        text(
                            bokmal { +"Vi har innvilget deg gjenlevenderettigheter i uføretrygden din. Vi har endret uføretrygden din fra " + krav.virkFom.format() + "." },
                            nynorsk { +"Vi har innvilga deg attlevanderettar i uføretrygda di. Vi har endra uføretrygda di frå " + krav.virkFom.format() + "." },
                        )
                    }
                }

                showIf(opphortGjenlevendetillegg) {
                    paragraph {
                        text(
                            bokmal { +"Vi har opphørt gjenlevendetillegget i uføretrygden din fra " + krav.virkFom.format() + "." },
                            nynorsk { +"Vi har stansa attlevandetillegget i uføretrygda di frå " + krav.virkFom.format() + "." },
                        )
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.INSTOPPHOLD) and institusjonsopphold.erAnvendt and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har endret uføretrygden din fra " + krav.virkFom.format() + " fordi du ble innlagt på institusjon." },
                            nynorsk { +"Vi har endra uføretrygda di frå " + krav.virkFom.format() + " fordi du ble innlagd på institusjon." },
                        )
                    }
                }

                showIf((not(institusjonsopphold.erAnvendt) and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har mottatt opplysninger om at du er innlagt på institusjon." },
                            nynorsk { +"Vi har fått opplysningar om at du er innlagd på institusjon." },
                        )

                        showIf((institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS) and not(institusjonsopphold.erAnvendt) and institusjonsopphold.allePerioderHarForsorgeransvar and krav.arsak.equalTo(Arsak.INSTOPPHOLD) and barnetillegg.fellesbarnInnvilget() and btfbNetto0)) {
                            text(
                                bokmal { +" Fra og med måneden etter at du ble innlagt på institusjon vil du bli vurdert med sivilstand som enslig. Det betyr at barnetillegget kun vil bli beregnet ut fra den samlede inntekten din fra samme tidspunkt." },
                                nynorsk { +" Frå og med månaden etter at du blei innlagd på institusjon vil du bli vurdert med ein sivilstand som einsleg. Det betyr at barnetillegget berre blir berekna ut frå den samla inntekta di frå same tidspunkt." },
                            )
                        }
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.INSTOPPHOLD) and not(institusjonsopphold.erAnvendt) and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_FO))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har mottatt opplysninger om at du er under straffegjennomføring." },
                            nynorsk { +"Vi har fått opplysningar om at du er under straffegjennomføring." },
                        )
                        showIf((institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_FO) and not(institusjonsopphold.erAnvendt) and institusjonsopphold.allePerioderHarForsorgeransvar and krav.arsak.equalTo(Arsak.INSTOPPHOLD) and barnetillegg.erInnvilget())) {
                            text(
                                bokmal { +" Fra og med måneden etter at du er under straffegjennomføring vil du bli vurdert med sivilstand som enslig. Det betyr at barnetillegget kun vil bli beregnet ut fra den samlede inntekten din fra samme tidspunkt." },
                                nynorsk { +" Frå og med månaden etter at du er under straffegjennomføringa vil du bli vurdert med ein sivilstand som einsleg. Det betyr at barnetillegget berre blir berekna ut frå den samla inntekta di frå same tidspunkt." },
                            )
                        }
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.INSTOPPHOLD) and institusjonsopphold.erAnvendt and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_FO))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har endret utbetalingen av uføretrygden din fra " + krav.virkFom.format() + " fordi du er under straffegjennomføring." },
                            nynorsk { +"Vi har stansa utbetalinga av uføretrygda di frå " + krav.virkFom.format() + " fordi du er under straffegjennomføring." },
                        )
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.INSTOPPHOLD) and institusjonsopphold.type.isNull())) {
                    paragraph {
                        text(
                            bokmal { +"Vi har gjenopptatt utbetaling av uføretrygden din fra " + krav.virkFom.format() + "." },
                            nynorsk { +"Vi har teke til att med å utbetale uføretrygda di frå " + krav.virkFom.format() + "." },
                        )
                    }
                }

                showIf((not(tillegg.ektefelletilleggInnvilget) and not(barnetillegg.erInnvilget()) and not(tillegg.gjenlevendetilleggInnvilget) and beregning.utbetalingsgrad.equalTo(beregning.uforegrad) and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du får " + beregning.totalNetto.format() + " i uføretrygd per måned før skatt." },
                            nynorsk { +"Du får " + beregning.totalNetto.format() + " i uføretrygd per månad før skatt." },
                        )
                    }
                }

                showIf((barnetillegg.erInnvilget() and not(tillegg.ektefelletilleggInnvilget) and not(tillegg.gjenlevendetilleggInnvilget) and beregning.utbetalingsgrad.equalTo(beregning.uforegrad) and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du får " + beregning.totalNetto.format() + " i uføretrygd og barnetillegg per måned før skatt." },
                            nynorsk { +"Du får " + beregning.totalNetto.format() + " i uføretrygd og barnetillegg per månad før skatt." },
                        )
                    }
                }

                showIf((not(barnetillegg.erInnvilget()) and tillegg.gjenlevendetilleggInnvilget and not(tillegg.ektefelletilleggInnvilget) and beregning.utbetalingsgrad.equalTo(beregning.uforegrad) and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du får " + beregning.totalNetto.format() + " i uføretrygd og gjenlevendetillegg per måned før skatt." },
                            nynorsk { +"Du får " + beregning.totalNetto.format() + " i uføretrygd og attlevandetillegg per månad før skatt." },
                        )
                    }
                }

                showIf((barnetillegg.erInnvilget() and tillegg.gjenlevendetilleggInnvilget and not(tillegg.ektefelletilleggInnvilget) and beregning.utbetalingsgrad.equalTo(beregning.uforegrad) and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du får " + beregning.totalNetto.format() + " i uføretrygd, barne- og gjenlevendetillegg per måned før skatt." },
                            nynorsk { +"Du får " + beregning.totalNetto.format() + " i uføretrygd, barne- og attlevandetillegg per månad før skatt." },
                        )
                    }
                }

                showIf((tillegg.ektefelletilleggInnvilget and not(tillegg.gjenlevendetilleggInnvilget) and not(barnetillegg.erInnvilget()) and beregning.utbetalingsgrad.equalTo(beregning.uforegrad) and not(institusjonsopphold.erAnvendt) and tillegg.ektefelletilleggNetto.greaterThan(0))) {
                    paragraph {
                        text(
                            bokmal { +"Du får " + beregning.totalNetto.format() + " i uføretrygd og ektefelletillegg per måned før skatt." },
                            nynorsk { +"Du får " + beregning.totalNetto.format() + " i uføretrygd og ektefelletillegg per månad før skatt." },
                        )
                    }
                }

                showIf((tillegg.ektefelletilleggInnvilget and tillegg.ektefelletilleggNetto.greaterThan(0) and ((barnetillegg.serkullsbarnInnvilget() and btsbNetto.greaterThan(0)) or (barnetillegg.fellesbarnInnvilget() and btfbNetto.greaterThan(0))) and not(tillegg.gjenlevendetilleggInnvilget) and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du får " + beregning.totalNetto.format() + " i uføretrygd, barne- og ektefelletillegg per måned før skatt." },
                            nynorsk { +"Du får " + beregning.totalNetto.format() + " i uføretrygd, barne- og ektefelletillegg per månad før skatt." },
                        )
                    }
                }

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and not(barnetillegg.erInnvilget()) and not(tillegg.gjenlevendetilleggInnvilget) and not(tillegg.ektefelletilleggInnvilget) and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + beregning.totalNetto.format() + " per måned før skatt." },
                            nynorsk { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + beregning.totalNetto.format() + " per månad før skatt." },
                        )
                    }
                }

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and (barnetillegg.erInnvilget()) and not(tillegg.gjenlevendetilleggInnvilget) and not(tillegg.ektefelletilleggInnvilget) and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd og barnetillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + beregning.totalNetto.format() + " per måned før skatt." },
                            nynorsk { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd og barnetillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + beregning.totalNetto.format() + " per månad før skatt." },
                        )
                    }
                }

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and not(barnetillegg.erInnvilget()) and tillegg.gjenlevendetilleggInnvilget and not(tillegg.ektefelletilleggInnvilget) and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd og gjenlevendetillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + beregning.totalNetto.format() + " per måned før skatt." },
                            nynorsk { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd og attlevandetillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + beregning.totalNetto.format() + " per månad før skatt." },
                        )
                    }
                }

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and (not(barnetillegg.serkullsbarnInnvilget()) or not(barnetillegg.fellesbarnInnvilget())) and not(tillegg.gjenlevendetilleggInnvilget) and tillegg.ektefelletilleggInnvilget and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd og ektefelletillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + beregning.totalNetto.format() + " per måned før skatt." },
                            nynorsk { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd og ektefelletillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + beregning.totalNetto.format() + " per månad før skatt." },
                        )
                    }
                }

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and (barnetillegg.erInnvilget()) and tillegg.gjenlevendetilleggInnvilget and not(tillegg.ektefelletilleggInnvilget) and not(institusjonsopphold.erAnvendt))) {
                    paragraph {
                        text(
                            bokmal { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd, barne- og gjenlevendetillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + beregning.totalNetto.format() + " per måned før skatt." },
                            nynorsk { +"Du har rett til å få " + beregning.totalBrutto.format() + " i uføretrygd, barne- og attlevandetillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + beregning.totalNetto.format() + " per månad før skatt." },
                        )
                    }
                }

                showIf((institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_FO) and institusjonsopphold.ingenPerioderHarForsorgeransvar and institusjonsopphold.erAnvendt)) {
                    paragraph {
                        text(
                            bokmal { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men den kommer ikke til utbetaling fordi du er under straffegjennomføring." },
                            nynorsk { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men ho blir ikkje betalt ut fordi du er under straffegjennomføring." },
                        )
                    }
                }

                showIf((institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS) and institusjonsopphold.erAnvendt)) {
                    paragraph {
                        text(
                            bokmal { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men utbetalingen er redusert fordi du er innlagt på institusjon. I denne perioden vil du få utbetalt " + beregning.totalNetto.format() + "." },
                            nynorsk { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men utbetalinga er redusert fordi du er innlagd på institusjon. I denne perioden får du betalt ut " + beregning.totalNetto.format() + "." },
                        )
                    }
                }

                showIf((institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_FO) and institusjonsopphold.allePerioderHarForsorgeransvar and institusjonsopphold.erAnvendt)) {
                    paragraph {
                        text(
                            bokmal { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men utbetalingen er redusert fordi du er under straffegjennomføring. I denne perioden vil du få utbetalt " + beregning.totalNetto.format() + "." },
                            nynorsk { +"Du har rett til å få " + totalNettoTilRevurdering.format() + " i uføretrygd, men utbetalinga er redusert fordi du er under straffegjennomføring. I denne perioden får du betalt ut " + beregning.totalNetto.format() + "." },
                        )
                    }
                }

                showIf((not(grunnlag.borIUtlandet) and beregning.belopErEndret())) {
                    paragraph {
                        text(
                            bokmal { +"Uføretrygden blir utbetalt senest den 20. hver måned. Du får din første utbetaling med nytt beløp i " + fritekst("måned og år") + "." },
                            nynorsk { +"Uføretrygda blir utbetalt seinast den 20. i kvar månad. Du får den første utbetalinga di med nytt beløp i " + fritekst("måned og år") + "." },
                        )
                    }
                }

                showIf(grunnlag.borIUtlandet) {
                    paragraph {
                        text(
                            bokmal { +"Uføretrygden blir utbetalt senest den 20. hver måned. Mottar du uføretrygden på en utenlandsk bankkonto kan utbetalingen bli forsinket. Du får din første utbetaling " + ifElse(beregning.belopErEndret(), "med nytt beløp ", "") + "i " + fritekst("måned og år") + "." },
                            nynorsk { +"Uføretrygda blir utbetalt seinast den 20. i kvar månad. Får du uføretrygda på ein utanlandsk bankkonto, kan utbetalinga bli forseinka. Du får den første utbetalinga di " + ifElse(beregning.belopErEndret(), "med nytt beløp ", "") + "i " + fritekst("måned og år") + "." },
                        )
                    }
                }

                showIf((not(beregning.belopErEndret()) and not(grunnlag.borIUtlandet))) {
                    paragraph {
                        text(
                            bokmal { +"Uføretrygden blir fortsatt utbetalt senest den 20. hver måned." },
                            nynorsk { +"Uføretrygda blir framleis utbetalt seinast den 20. i kvar månad." },
                        )
                    }
                }

                title1 {
                    text(
                        bokmal { +"Begrunnelse for vedtaket" },
                        nynorsk { +"Grunngiving for vedtaket" },
                    )
                }

                showIf((beregning.mottarMinsteytelse and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {

                    paragraph {
                        text(
                            bokmal { +"Du har uføretrygd med minsteytelse. Størrelsen på minsteytelsen er avhengig av sivilstanden din." },
                            nynorsk { +"Du har uføretrygd med minsteyting. Storleiken på minsteytinga er avhengig av sivilstanden din." },
                        )
                    }
                }

                showIf(krav.arsak.equalTo(Arsak.SIVILSTANDSENDRING)) {
                    showIf(not(beregning.belopErEndret())) {//samme minsteytelse eller egenopptjening
                        paragraph {
                            text(
                                bokmal { +"Vi har mottatt opplysninger om at sivilstanden din har blitt endret. Dette får ikke betydning for uføretrygden din, og du vil få utbetalt det samme som før." },
                                nynorsk { +"Vi har fått opplysningar om at sivilstanden din har blitt endra. Dette får ikkje noko å seie for uføretrygda di, og du får utbetalt det same som før." },
                            )
                        }
                    }.orShowIf(beregning.mottarMinsteytelse) {//har gått fra en minsteytelse til en annen, eller fra egenopptjening til minsteytelse
                        paragraph {
                            text(
                                bokmal { +"Vi har mottatt opplysninger om at sivilstanden din har blitt endret. Utbetalingen din endres derfor til " + beregning.minsteytelseSats.format(3) + " ganger folketrygdens grunnbeløp." },
                                nynorsk { +"Vi har fått opplysningar om at sivilstanden din har blitt endra. Utbetalinga av uføretrygda di blir derfor endra til " + beregning.minsteytelseSats.format(3) + " gonger grunnbeløpet i folketrygda." },
                            )
                        }
                    }
                        //har gått fra minsteytelse til egenopptjent(beløpet ville ikke vært redusert hvis det tidligere var egenopptjent)
                        //dekker resten av mulige caser
                        .orShowIf(beregning.belopErRedusert and grunnlag.anvendtSivilstand.isOneOf(BOR_MED_1_5, BOR_MED_3_2, BOR_MED_EKTEFELLE, BOR_MED_REG_PARTNER)) {
                            paragraph {
                                text(
                                    bokmal { +"Vi har mottatt opplysninger om at du " + fritekst("sivilstandsendring") + ". Du har minsteytelse i uføretrygden din. Den endrede sivilstanden din medfører nå at du får uføretrygd på grunnlag av egen opptjening." },
                                    nynorsk { +"Vi har fått opplysningar om at du " + fritekst("sivilstandsendring") + ". Du har minsteyting i uføretrygda di. Den endra sivilstanden din fører no til at du får uføretrygd på grunnlag av di eiga opptening." },
                                )
                            }
                        }

                    showIf(opphortGjenlevendetillegg and grunnlag.anvendtSivilstand.isOneOf(BOR_MED_1_5, BOR_MED_3_2, BOR_MED_EKTEFELLE, BOR_MED_REG_PARTNER)) {
                        paragraph {
                            text(
                                bokmal { +"Som en følge av din endrede sivilstand, opphører din rett til gjenlevendetillegg." },
                                nynorsk { +"Som følgje av den endra sivilstanden din, opphøyrer retten din til attlevandetillegg." },
                            )
                        }
                    }
                }

                showIf((krav.kravGjelder.equalTo(KravGjelder.SOK_UU) and vilkarsvurdering.ungUforResultat.equalTo(VilkarResultat.OPPFYLT))) {

                    paragraph {
                        text(
                            bokmal { +"For å innvilges rettighet som ung ufør, må du være alvorlig og varig syk før du fylte 26 år. Uføretidspunktet ditt er fastsatt til " + vilkarsvurdering.uforetidspunkt.formatMonthYear() + ". Du er innvilget rettighet som ung ufør. Det betyr at uføretrygden din vil bli beregnet etter regler som gjelder ung ufør." },
                            nynorsk { +"For at du skal få innvilga rett som ung ufør, må du vere alvorleg og varig sjuk før du fylte 26 år. Uføretidspunktet ditt er sett til " + vilkarsvurdering.uforetidspunkt.formatMonthYear() + ". Du er innvilga rett som ung ufør. Det betyr at uføretrygda di blir berekna etter reglar som gjeld ung ufør." },
                        )
                    }

                    showIf(beregning.mottarMinsteytelse) {
                        paragraph {
                            text(
                                bokmal { +"Du får minsteytelsen som ung ufør som hovedregel bare så lenge du bor i Norge. Hvis du flytter ut av Norge og mister medlemskapet i folketrygden, er det opptjeningen din i folketrygden som bestemmer hvor mye du får i uføretrygd. Hvis du flytter tilbake til Norge får du tilbake minsteytelsen som ung ufør." },
                                nynorsk { +"Du får minsteyting som ung ufør som hovudregel berre så lenge du bur i Noreg. Dersom du flyttar ut av Noreg og mistar medlemskapen i folketrygda, er det oppteninga di i folketrygda som avgjer kor mykje du får i uføretrygd. Dersom du flyttar tilbake til Noreg, får du tilbake minsteyting som ung ufør." },
                            )
                        }
                    }
                }

                showIf(krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD)) {
                    showIf(yrkesskadegrad.equalTo(beregning.uforegrad)) {
                        paragraph {
                            text(
                                bokmal { +"Du er innvilget uføretrygd etter regler for yrkesskade eller yrkessykdom. Vi har ut fra sakens opplysninger vurdert at hele din nedsatte inntektsevne skyldes den godkjente yrkesskaden eller yrkessykdommen." },
                                nynorsk { +"Du er innvilga uføretrygd etter reglar for yrkesskade eller yrkessjukdom. Vi har ut frå opplysningane i saka vurdert at heile den nedsette inntektsevna di kjem av den godkjende yrkesskaden eller yrkessjukdommen." },
                            )

                            showIf(not(krav.konvertertFraUforepensjon)) {
                                text(
                                    bokmal { +" Dette betyr at uføretrygden din vil bli beregnet etter særbestemmelser som gir deg en høyere uføretrygd." },
                                    nynorsk { +" Dette betyr at uføretrygda di blir berekna etter særreglar, og gir deg ei høgare uføretrygd." },
                                )
                            }
                        }
                    }.orShowIf(yrkesskadegrad.greaterThan(0)) {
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

                        showIf(not(krav.konvertertFraUforepensjon)) {
                            showIf((beregning.yrkesskadeBest)) {
                                paragraph {
                                    text(
                                        bokmal { +"Derfor vil denne delen av uføretrygden din bli beregnet etter særbestemmelser som gir deg en høyere uføretrygd." },
                                        nynorsk { +"Derfor vil denne delen av uføretrygda di bli rekna ut etter særreglar som gjer deg ei høgare uføretrygd." },
                                    )
                                }
                            }.orShow {
                                paragraph {
                                    text(
                                        bokmal { +"Denne delen av uføretrygden din vil bli beregnet etter særbestemmelser, dersom dette er til fordel for deg." },
                                        nynorsk { +"Denne delen av uføretrygda di blir rekna ut etter særreglar dersom det er til fordel for deg." },
                                    )
                                }
                            }
                        }
                    }
                    showIf(yrkesskadegrad.greaterThan(0)) {
                        paragraph {
                            text(
                                bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + inntektVedSkadetidspunkt.format() + ". " },
                                nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta di på dette tidspunktet er fastsett til " + inntektVedSkadetidspunkt.format() + ". " },
                            )
                            showIf(ivsBegrunnelse.equalTo(InntektVedSkadetidspunktBegrunnelse.STDBEGR_12_17_3_2)) {
                                text(
                                    bokmal { +"Vi har justert denne inntekten opp fordi den skal tilsvare inntekten du ville hatt som frisk på skadetidspunktet." },
                                    nynorsk { +"Vi har justert denne inntekta opp fordi den skal svare til inntekta du ville hatt som frisk på skadetidspunktet." },
                                )
                            }
                        }

                        showIf(not(beregning.yrkesskadeBest) and not(krav.konvertertFraUforepensjon)) {
                            paragraph {
                                text(
                                    bokmal { +"Inntekten din på skadetidspunktet er lavere enn beregningsgrunnlaget ditt, og uføretrygden din vil derfor ikke bli beregnet etter særbestemmelser for yrkesskade eller yrkessykdom." },
                                    nynorsk { +"Inntekta di på skadetidspunktet er lågare enn berekningsgrunnlaget ditt, og uføretrygda di blir derfor ikkje berekna etter særreglar for yrkesskade eller yrkessjukdom." },
                                )
                            }
                        }
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.ENDRING_IFU) and beregning.uforegrad.greaterThan(0) and beregning.uforegrad.lessThan(100) and vilkarsvurdering.ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9))) {
                    showIf((krav.arsak.equalTo(Arsak.ENDRING_IFU) and beregning.uforegrad.greaterThan(0) and beregning.uforegrad.lessThan(100) and vilkarsvurdering.ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9))) {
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

                    showIf((barnetillegg.erInnvilget() and vilkarsvurdering.virkningstidspunkt.greaterThanOrEqual(LocalDate.of(2016, 1, 1)))) {
                        paragraph {
                            text(
                                bokmal { +"Fordi inntekten din har økt, blir størrelsen på barnetillegget ditt endret." },
                                nynorsk { +"Fordi inntekta di har auka, blir storleiken på barnetillegget ditt endra." },
                            )
                        }
                    }
                }

                showIf((tillegg.gjenlevendetilleggInnvilget and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Du er innvilget gjenlevendetillegg i uføretrygden fordi du er gjenlevende ektefelle/samboer. Tillegget er beregnet etter ditt eget og den avdødes beregningsgrunnlag. " },
                            nynorsk { +"Du er innvilga attlevandetillegg i uføretrygda fordi du er attlevande ektefelle/sambuar. Tillegget er berekna etter ditt eiga og den avdøde sitt brekningsgrunnlag. " },
                        )

                        showIf((beregning.mottarMinsteytelse and tillegg.gjenlevendetilleggInnvilget)) {
                            text(
                                bokmal { +"Siden sivilstanden din har endret seg har dette også betydning for størrelsen på uføretrygden din. " },
                                nynorsk { +"Sidan sivilstanden din har endra seg har dette også noko å seie for storleiken på uføretrygda di. " },
                            )
                        }

                        showIf((beregning.mottarMinsteytelse or (tillegg.gjenlevendetilleggInnvilget and tillegg.gjenlevendetilleggNetto.greaterThan(0)))) {
                            text(
                                bokmal { +"Det betyr at uføretrygden din har økt. " },
                                nynorsk { +"Det betyr at uføretrygda di har auka. " },
                            )
                        }

                        showIf(tillegg.nyttGjenlevendetillegg) {
                            text(
                                bokmal { +"Tillegget er tidsbegrenset til fem år fra virkningstidspunktet. " },
                                nynorsk { +"Tillegget er tidsbegrensa til fem år frå verknadstidspunktet. " },
                            )
                        }
                    }
                }

                showIf((tillegg.gjenlevendetilleggInnvilget and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Avdøde må også ha vært medlem i folketrygden, eller mottatt pensjon fra folketrygden, de siste " + fritekst("tre/fem årene") + " før dødsfallet." },
                            nynorsk { +"Avdøde må også ha vore medlem i folketrygda, eller fått pensjon frå folketrygda, dei siste " + fritekst("tre/fem åra") + " før dødsfallet." },
                        )
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.SIVILSTANDSENDRING) and brukersSivilstand.equalTo(SivilstandTypeCode.GIFT) and opphortGjenlevendetillegg)) {
                    paragraph {
                        text(
                            bokmal { +"Du er tidligere innvilget gjenlevendetillegg i uføretrygden din. Gjenlevendetillegget ditt opphører fra " + krav.virkFom.format() + " fordi du har giftet deg." },
                            nynorsk { +"Du er tidlegare innvilga attlevandetillegg i uføretrygda di. Attlevandetillegget ditt tek slutt frå " + krav.virkFom.format() + " fordi du har gifta deg." },
                        )
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.SIVILSTANDSENDRING) and benyttetSivilstand.isOneOf(BorMedTypeCode.SAMBOER1_5, BorMedTypeCode.SAMBOER3_2) and opphortGjenlevendetillegg)) {
                    paragraph {
                        text(
                            bokmal { +"Du er tidligere innvilget gjenlevendetillegg i uføretrygden din. Gjenlevendetillegget ditt opphører fra " + krav.virkFom.format() + " fordi du er i et samboerforhold, og dere har felles barn." },
                            nynorsk { +"Du er tidlegare innvilga attlevandetillegg i uføretrygda di. Attlevandetillegget ditt tek slutt frå " + krav.virkFom.format() + " fordi du er i eit sambuarforhold og de har felles barn." },
                        )
                    }
                }

                showIf(opphortEktefelletillegg and krav.arsak.isNotAnyOf(Arsak.SIVILSTANDSENDRING, Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD)) {
                    paragraph {
                        showIf(not(opphoersbegrunnelseEktefelletillegg.bruker_flyttet_ikke_avt_land or opphoersbegrunnelseEktefelletillegg.eps_flyttet_ikke_avt_land or opphoersbegrunnelseEktefelletillegg.eps_opph_ikke_avt_land)) {
                            text(
                                bokmal { +"Ektefelletillegg beholdes bare ut den perioden som vedtaket gjelder for. Vi har derfor opphørt ektefelletillegget." },
                                nynorsk { +"Ektefelletillegget beheld du bare ut perioden vedtaket gjeld for. Vi har derfor stansa ektefelletillegget ditt. " },
                            )
                        }

                        showIf(opphoersbegrunnelseEktefelletillegg.bruker_flyttet_ikke_avt_land) {
                            text(
                                bokmal { +"Ifølge våre opplysninger er du bosatt i " + fritekst("bostedsland") + ". Derfor har du ikke lenger rett til ektefelletillegg. " },
                                nynorsk { +"Ifølgje våre opplysningar er du busett i " + fritekst("bostedsland") + ". Da har du ikkje lenger rett til ektefelletillegg. " },
                            )
                        }

                        showIf((opphoersbegrunnelseEktefelletillegg.eps_flyttet_ikke_avt_land or opphoersbegrunnelseEktefelletillegg.barn_flyttet_ikke_avt_land or opphoersbegrunnelseEktefelletillegg.eps_opph_ikke_avt_land)) {
                            text(
                                bokmal { +"Ifølge våre opplysninger er " + fritekst("ektefellen/partneren/samboeren din") + " bosatt i " + fritekst("bostedsland") + ". Derfor har du ikke lenger rett til ektefelletillegg. " },
                                nynorsk { +"Ifølgje våre opplysningar er " + fritekst("ektefelle/partner/sambuar") + " busett i " + fritekst("bostedsland") + ". Da har du ikkje lenger rett til ektefelletillegg. " },
                            )
                        }

                        showIf((opphoersbegrunnelseEktefelletillegg.bruker_flyttet_ikke_avt_land or opphoersbegrunnelseEktefelletillegg.eps_flyttet_ikke_avt_land or opphoersbegrunnelseEktefelletillegg.eps_opph_ikke_avt_land)) {
                            text(
                                bokmal { +"For å ha rett til ektefelletillegg fra 1. juli 2020 må du og ektefellen/samboeren din enten bo i Norge, innenfor EØS-området eller i et annet land Norge har trygdeavtale med. " },
                                nynorsk { +"For å ha rett til ektefelletillegg frå 1. juli 2020 må du og ektefellen/sambuaren din enten bu i Noreg, innanfor EØS-området eller i eit anna land Noreg har trygdeavtale med. " },
                            )
                        }
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.SIVILSTANDSENDRING) and brukersSivilstand.isOneOf(SivilstandTypeCode.SKIL, SivilstandTypeCode.SKPA) and opphortEktefelletillegg)) {
                    paragraph {
                        text(
                            bokmal { +"Vi har mottatt opplysninger om at du har blitt skilt. Vi har derfor opphørt ektefelletillegget." },
                            nynorsk { +"Vi har fått opplysningar om at du har blitt skilt. Vi har derfor stansa ektefelletillegget ditt." },
                        )
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.SIVILSTANDSENDRING) and brukersSivilstand.equalTo(SivilstandTypeCode.ENKE) and opphortEktefelletillegg)) {
                    paragraph {
                        text(
                            bokmal { +"Vi har mottatt opplysninger om at du har blitt enke/enkemann. Vi har derfor opphørt ektefelletillegget." },
                            nynorsk { +"Vi har fått opplysningar om at du har blitt enkje/enkjemann. Vi har derfor stansa ektefelletillegget ditt." },
                        )
                    }
                }

                showIf(opphorteBarnetilleggNye.isEmpty()) {
                    paragraph {
                        showIf(barnetillegg.erInnvilget()) {
                            text(
                                bokmal { +"Barnetillegg kan gis så lenge du forsørger barn. Det gis som et tillegg til uføretrygden din og opphører når barnet fyller 18 år. " },
                                nynorsk { +"Barnetillegg kan bli gitt så lenge du forsørgjer barn. Det blir gitt som eit tillegg til uføretrygda di og blir stansa når barnet ditt fyller 18 år. " },
                            )
                            showIf(krav.arsak.equalTo(Arsak.SOKNAD_BT)) {
                                text(
                                    bokmal { +"Du er innvilget barnetillegg fordi du forsørger barn." },
                                    nynorsk { +"Du er innvilga barnetillegg fordi du forsørgjer barn." },
                                )
                            }
                        }
                    }
                }

                showIf((not(barnetillegg.fellesbarnInnvilget()) and barnetillegg.serkullsbarnInnvilget() and (krav.arsak.isOneOf(Arsak.ENDRET_INNTEKT, Arsak.BARN_ENDRET_INNTEKT, Arsak.ANNEN_FOR_END_IN, Arsak.BEGGE_FOR_END_IN)))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har mottatt opplysninger om at inntekten din er endret. Barnetillegget er derfor beregnet på nytt." },
                            nynorsk { +"Vi har fått opplysningar om at inntekta di er endra. Barnetillegg er derfor berekna på nytt." },
                        )
                    }
                }

                showIf((barnetillegg.fellesbarnInnvilget() and krav.arsak.isOneOf(Arsak.ENDRET_INNTEKT, Arsak.BARN_ENDRET_INNTEKT, Arsak.ANNEN_FOR_END_IN, Arsak.BEGGE_FOR_END_IN, Arsak.EPS_ENDRET_INNTEKT))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har mottatt opplysninger om at inntekten deres er endret. Barnetillegget er derfor beregnet på nytt." },
                            nynorsk { +"Vi har fått opplysningar om at inntekta dykkar er endra. Barnetillegg er derfor berekna på nytt." },
                        )
                    }
                }

                showIf(krav.arsak.equalTo(Arsak.OMGJ_ETTER_KLAGE)) {
                    paragraph {
                        text(
                            bokmal { +"Søknaden din er innvilget etter klage og vi anser klagen som ferdig behandlet. Dersom du ønsker å opprettholde klagen, må du gi tilbakemelding til Nav innen 3 uker." },
                            nynorsk { +"Søknaden din er innvilga etter klage, og vi ser det slik at klaga er ferdig behandla. Dersom du ønskjer å halde fast på klaga, må du melde dette tilbake til Nav innan 3 veker." },
                        )
                    }
                }

                showIf((institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS) and krav.arsak.notEqualTo(Arsak.INSTOPPHOLD))) {
                    title1 {
                        text(
                            bokmal { +"Utbetaling av uføretrygd for deg som er innlagt på institusjon" },
                            nynorsk { +"Utbetaling av uføretrygd når du er innlagd på institusjon" },
                        )
                    }
                }

                showIf((institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS) and (institusjonsopphold.erAnvendt or institusjonsopphold.allePerioderHarForsorgeransvar or institusjonsopphold.fasteUtgifter.notEqualTo(Kroner(0))))) {
                    paragraph {
                        text(
                            bokmal { +"Vi reduserer ikke utbetalingen av uføretrygden din verken i innleggelsesmåneden eller de tre påfølgende månedene når du er innlagt på institusjon. Uføretrygden din blir deretter redusert og skal under oppholdet utgjøre 14 prosent av uføretrygden inntil institusjonsoppholdet avsluttes. Totalt sett skal utbetalingen likevel utgjøre minst 45 prosent av folketrygdens grunnbeløp, før skatt. " },
                            nynorsk { +"Vi reduserer ikkje utbetalinga av uføretrygda di verken i innleggingsmånaden eller dei tre påfølgjande månadene når du er innlagd på institusjon. Uføretrygda di blir deretter redusert og skal under opphaldet utgjere 14 prosent av uføretrygda inntil institusjonsopphaldet blir avslutta. Totalt sett skal utbetalinga likevel utgjere minst 45 prosent av grunnbeløpet i folketrygda før skatt. " },
                        )

                        showIf(tillegg.ektefelletilleggInnvilget) {
                            text(
                                bokmal { +"Dersom du mottar ektefelletillegg vil dette tillegget også bli redusert. " },
                                nynorsk { +"Dersom du får ektefelletillegg vil dette tillegget også bli redusert. " },
                            )
                        }

                        showIf(tillegg.gjenlevendetilleggInnvilget) {
                            text(
                                bokmal { +"Dersom du mottar gjenlevendetillegg vil dette tillegget også bli redusert." },
                                nynorsk { +"Dersom du får attlevandetillegg vil dette tillegget også bli redusert." },
                            )
                        }
                    }
                }

                showIf((institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS) and (institusjonsopphold.erAnvendt or institusjonsopphold.allePerioderHarForsorgeransvar or institusjonsopphold.fasteUtgifter.notEqualTo(Kroner(0))))) {
                    paragraph {
                        text(
                            bokmal { +"Dersom du har faste og nødvendige utgifter til bolig, kan vi vurdere om uføretrygden din kan reduseres mindre. Du må sende inn dokumentasjon på dine utgifter til Nav. Forsørger du barn" + txtOgEllerEktefelle + " under innleggelsen på institusjonen, vil vi ikke redusere uføretrygden din." },
                            nynorsk { +"Dersom du har faste og nødvendige utgifter til bustad, vil vi vurdere en lågare reduksjon av uføretrygda di. Du må sende inn dokumentasjon på utgiftene dine til Nav. Viss du forsørgjer barn" + txtOgEllerEktefelle + " mens du er lagd inn på institusjonen, reduserer vi ikkje uføretrygda di." },
                        )
                    }
                }

                showIf((not(institusjonsopphold.erAnvendt) and institusjonsopphold.ingenPerioderHarForsorgeransvar and institusjonsopphold.fasteUtgifter.equalTo(0) and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                    paragraph {
                        text(
                            bokmal { +"Uføretrygden din er lavere enn 45 prosent av folketrygdens grunnbeløp. Du vil derfor ikke få redusert utbetaling av uføretrygden din når du er innlagt på institusjon." },
                            nynorsk { +"Uføretrygda di er lågare enn 45 prosent av grunnbeløpet i folketrygda. Du får derfor ikkje redusert utbetaling av uføretrygda di når du er innlagd på institusjon." },
                        )
                    }
                }

                showIf((institusjonsopphold.allePerioderHarForsorgeransvar and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS) and institusjonsopphold.fasteUtgifter.equalTo(0))) {
                    paragraph {
                        text(
                            bokmal { +"Du forsørger barn" + txtOgEllerEktefelle + " under oppholdet ditt i institusjon. Vi har derfor kommet fram til at utbetalingen din ikke skal reduseres." },
                            nynorsk { +"Du forsørgjer barn" + txtOgEllerEktefelle + " under opphaldet ditt på institusjon. Vi har derfor kome fram til at utbetalinga di derfor ikkje skal reduserast." },
                        )
                    }
                }

                showIf((not(institusjonsopphold.erAnvendt) and institusjonsopphold.fasteUtgifter.notEqualTo(0) and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS) and institusjonsopphold.ingenPerioderHarForsorgeransvar)) {
                    paragraph {
                        text(
                            bokmal { +"Du har dokumentert at du har faste og nødvendige utgifter til bolig under oppholdet ditt på institusjon. Vi har derfor kommet fram til at utbetalingen din ikke skal reduseres." },
                            nynorsk { +"Du har dokumentert at du har faste og nødvendige utgifter til bustad under opphaldet ditt på institusjon. Vi har kome fram til at utbetalinga di derfor ikkje skal reduserast." },
                        )
                    }
                }

                showIf((institusjonsopphold.fasteUtgifter.notEqualTo(0) and institusjonsopphold.allePerioderHarForsorgeransvar and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                    paragraph {
                        text(
                            bokmal { +"Du har dokumentert at du har faste og nødvendige utgifter til bolig, og du forsørger barn" + txtOgEllerEktefelle + " under oppholdet ditt i institusjon. Vi har derfor kommet fram til at utbetalingen din ikke skal reduseres." },
                            nynorsk { +"Du har dokumentert at du har faste og nødvendige utgifter til bustad, og du forsørgjer barn" + txtOgEllerEktefelle + " under opphaldet ditt på institusjon. Vi har derfor kome fram til at utbetalinga di ikkje skal reduserast." },
                        )
                    }
                }

                showIf((institusjonsopphold.erAnvendt and institusjonsopphold.fasteUtgifter.notEqualTo(0) and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS))) {
                    paragraph {
                        text(
                            bokmal { +"Du har dokumentert at du har faste og nødvendige utgifter til bolig under oppholdet ditt på institusjon. Vi har derfor kommet fram til at utbetalingen din skal reduseres til " + beregning.totalNetto.format() + "." },
                            nynorsk { +"Du har dokumentert at du har faste og nødvendige utgifter til bustad under opphaldet ditt på institusjon. Vi har kome fram til at utbetalinga di skal reduserast til " + beregning.totalNetto.format() + "." },
                        )
                    }
                }

                showIf((institusjonsopphold.erAnvendt and institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_HS) and institusjonsopphold.fasteUtgifter.equalTo(0) and institusjonsopphold.ingenPerioderHarForsorgeransvar)) {
                    paragraph {
                        text(
                            bokmal { +"Du forsørger ikke barn" + txtOgEllerEktefelle + ", og det er ikke dokumentert at du har faste og nødvendige utgifter til bolig under oppholdet ditt på institusjon. Vi har derfor kommet fram til at uføretrygden din skal reduseres til " + beregning.totalNetto.format() + "." },
                            nynorsk { +"Du forsørgjer ikkje barn" + txtOgEllerEktefelle + ", og det er ikkje dokumentert at du har faste og nødvendige utgifter til bustad under opphaldet ditt på institusjon. Vi har derfor kome fram til at uføretrygda di skal reduserast til " + beregning.totalNetto.format() + "." },
                        )
                    }
                }

                showIf(institusjonsopphold.type.equalTo(JustertPeriodeCode.REDUKSJON_FO)) {
                    showIf(krav.arsak.notEqualTo(Arsak.INSTOPPHOLD)) {
                        includePhrase(
                            Ufoeretrygd.Straffegjennomfoering(
                                ektefelletilleggInnvilget = tillegg.ektefelletilleggInnvilget,
                                gjenlevendetilleggInnvilget = tillegg.gjenlevendetilleggInnvilget,
                                sisteForsorgeransvarErTrue = institusjonsopphold.sistePeriodeHarForsorgeransvar,
                                forsteForsorgeransvarErTrue = institusjonsopphold.forstePeriodeHarForsorgeransvar,
                            )
                        )
                    }
                }

                showIf((krav.arsak.equalTo(Arsak.INSTOPPHOLD) and institusjonsopphold.type.isNull())) {
                    paragraph {
                        text(
                            bokmal { +"Du er ikke lenger " + fritekst("innlagt på institusjon/under straffegjennomføring") + ", og du får derfor tilbake utbetalingen av uføretrygden." },
                            nynorsk { +"Du er ikkje lenger " + fritekst("innlagt på institusjon/under straffegjennomføring") + ", og du får derfor tilbake utbetalinga av uføretrygda." },
                        )
                    }
                }

                showIf(opphortEktefelletillegg) {
                    paragraph {
                        text(
                            bokmal { +"Vedtaket er gjort etter forskrift om overgangsregler ved innføringen av uføretrygd § 8." },
                            nynorsk { +"Vedtaket er gjort etter forskrift om overgangsreglar ved innføringa av uføretrygd § 8." },
                        )
                    }
                }

                paragraph {
                    showIf(krav.arsak.notEqualTo(Arsak.ENDRING_IFU)) {
                        showIf(beregning.bunnfradrag.lessThan(beregning.inntektstak)) {
                            text(
                                bokmal { +"Vedtaket er gjort etter folketrygdloven " + hjemler.format(HjemmelFormatter(true)) + "." },
                                nynorsk { +"Vedtaket er gjort etter folketrygdlova " + hjemler.format(HjemmelFormatter(true)) + "." },
                            )
                        }.orShow {
                            text(
                                bokmal { +"Vedtaket er gjort etter folketrygdloven " + hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd fra folketrygden § 3-6." },
                                nynorsk { +"Vedtaket er gjort etter folketrygdlova " + hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd frå folketrygda § 3-6." },
                            )
                        }
                    }.orShow {
                        showIf(beregning.bunnfradrag.lessThan(beregning.inntektstak)) {
                            text(
                                bokmal { +"Vedtaket er gjort etter folketrygdloven " + hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd fra folketrygden § 2-3." },
                                nynorsk { +"Vedtaket er gjort etter folketrygdlova " + hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd frå folketrygda § 2-3." },
                            )
                        }.orShow {
                            text(
                                bokmal { +"Vedtaket er gjort etter folketrygdloven " + hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd fra folketrygden §§ 2-3 og 3-6." },
                                nynorsk { +"Vedtaket er gjort etter folketrygdlova " + hjemler.format(HjemmelFormatter(false)) + " og forskrift om uføretrygd frå folketrygda §§ 2-3 og 3-6." },
                            )
                        }
                    }
                }

                includePhrase(Ufoeretrygd.AvslagBarnetillegg(avslagBarnetilleggNye))
                includePhrase(Ufoeretrygd.OpphorBarnetillegg(opphorteBarnetilleggNye))

                title1 {
                    text(
                        bokmal { +"Dette er virkningstidspunktet ditt" },
                        nynorsk { +"Dette er verknadstidspunktet ditt" },
                    )
                }

                showIf(vilkarsvurdering.virkningstidspunktBegrunnelse.isNull()) {
                    paragraph {
                        text(
                            bokmal { +"Uføretrygden din er endret fra " + krav.virkFom.format() + ". Dette kaller vi virkningstidspunktet. " + fritekst("Konkret begrunnelse for fastsatt virkningstidspunkt") + "." },
                            nynorsk { +"Uføretrygda di er endra frå " + krav.virkFom.format() + ". Dette kallar vi verknadstidspunktet. " + fritekst("Konkret begrunnelse for fastsatt virkningstidspunkt") + "." },
                        )
                    }
                }.orShowIf((vilkarsvurdering.nedsattInntektsevneResultat.equalTo(VilkarResultat.OPPFYLT) and vilkarsvurdering.virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_1))) {
                    paragraph {
                        text(
                            bokmal { +"Du har fått innvilget uføretrygd fra " + krav.virkFom.format() + ". Dette kaller vi virkningstidspunktet. Fram til dette vil du få arbeidsavklaringspenger." },
                            nynorsk { +"Du har fått innvilga uføretrygd frå " + krav.virkFom.format() + ". Dette kallar vi verknadstidspunktet. Fram til dette kjem du til å få arbeidsavklaringspengar." },
                        )
                    }
                }.orShowIf((vilkarsvurdering.nedsattInntektsevneResultat.equalTo(VilkarResultat.OPPFYLT) and vilkarsvurdering.virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_2))) {
                    paragraph {
                        text(
                            bokmal { +"Du har fått innvilget uføretrygd fra " + krav.virkFom.format() + ". Dette kaller vi virkningstidspunktet. Arbeidsavklaringspengene utbetales fram til " + fritekst("dato for opphør") + " og uføretrygd utbetales for de gjenstående dagene i " + krav.virkFom.month.format() + "." },
                            nynorsk { +"Du har fått innvilga uføretrygd frå " + krav.virkFom.format() + ". Dette kallar vi verknadstidspunktet. Arbeidsavklaringspengane blir betalte ut fram til " + fritekst("Dato for opphør") + ", og uføretrygd blir betalt ut for dei dagane som er att i " + krav.virkFom.month.format() + "." },
                        )
                    }
                }.orShowIf((vilkarsvurdering.virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_3))) {
                    paragraph {
                        text(
                            bokmal { +"Du har fått innvilget uføretrygd fra " + krav.virkFom.format() + ". Dette kaller vi virkningstidspunktet. Du vil få sykepenger fram til " + fritekst("dato for opphør") + ". I denne måneden får du utbetalt den delen av sykepengene som overstiger uføretrygden." },
                            nynorsk { +"Du har fått innvilga uføretrygd frå " + krav.virkFom.format() + ". Dette kallar vi verknadstidspunktet. Du får sjukepengar fram til " + fritekst("Dato for opphør") + ". I denne månaden får du utbetalt den delen av sjukepengane som overstig uføretrygda." },
                        )
                    }
                }.orShowIf((vilkarsvurdering.virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_4))) {
                    paragraph {
                        text(
                            bokmal { +"Du har fått innvilget uføretrygd fra " + krav.virkFom.format() + ". Dette kaller vi virkningstidspunktet. For å ha rett til uføretrygd må du ha fylt 18 år. Du får derfor uføretrygd fra måneden etter at du fyller 18 år." },
                            nynorsk { +"Du har fått innvilga uføretrygd frå " + krav.virkFom.format() + ". Dette kallar vi verknadstidspunktet. For å ha rett til uføretrygd må du ha fylt 18 år. Du får derfor uføretrygd frå månaden etter at du fyljer 18 år." },
                        )
                    }
                }.orShowIf(vilkarsvurdering.virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_5)) {
                    paragraph {
                        text(
                            bokmal { +"Du har fått innvilget uføretrygd fra " + krav.virkFom.format() + ". Dette kaller vi virkningstidspunktet. Ditt krav ble framsatt " + kravFremsattDato.ifNull(krav.mottattDato).format() + ". Dersom vilkårene for rett til uføretrygd var oppfylt før dette, kan uføretrygden innvilges opptil tre måneder før denne datoen. " + fritekst("Fritekst") },
                            nynorsk { +"Du har fått innvilga uføretrygd frå " + krav.virkFom.format() + ". Dette kallar vi verknadstidspunktet. Kravet ditt blei framsatt " + kravFremsattDato.ifNull(krav.mottattDato).format() + ". Dersom vilkåra for rett til uføretrygd var oppfylte før dette, kan vi innvilge uføretrygd opptil tre månader før denne datoen. " + fritekst("Fritekst") },
                        )
                    }
                }.orShowIf((vilkarsvurdering.virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_12))) {
                    paragraph {
                        text(
                            bokmal { +"Uføretrygden din er endret fra " + krav.virkFom.format() + ". Dette kaller vi virkningstidspunktet. Du vil derfor få ny utbetaling fra og med måneden etter den måneden vilkårene er oppfylt." },
                            nynorsk { +"Uføretrygda di er endra frå " + krav.virkFom.format() + ". Dette kallar vi verknadstidspunktet. Du vil derfor få ny utbetaling frå og med månaden etter den månaden vilkåra er oppfylde." },
                        )
                    }
                }.orShowIf((vilkarsvurdering.virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_11))) {
                    paragraph {
                        text(
                            bokmal { +"Uføretrygden din er endret fra " + krav.virkFom.format() + ". Dette kaller vi virkningstidspunktet. Du vil derfor få ny utbetaling fra og med måneden vilkårene er oppfylt. " },
                            nynorsk { +"Uføretrygda di er endra frå " + krav.virkFom.format() + ". Dette kallar vi verknadstidspunktet. Du vil derfor få ny utbetaling frå og med månaden vilkåra er oppfylde." },
                        )
                    }
                }.orShowIf((vilkarsvurdering.virkningstidspunktBegrunnelse.equalTo(VirkningstidspunktBegrunnelse.STDBEGR_22_12_1_14))) {
                    paragraph {
                        text(
                            bokmal { +"Virkningstidspunkt for opphør er satt til måneden vilkårene ikke lenger er oppfylt." },
                            nynorsk { +"Verknadstidspunktet for stans er satt til månaden vilkåra ikkje lenger er oppfylde." },
                        )
                    }
                }

                showIf((krav.kravGjelder.notEqualTo(KravGjelder.SOK_YS))) {
                    showIf((vilkarsvurdering.ieuBegrunnelse.notNull() or vilkarsvurdering.ifuBegrunnelse.notNull())) {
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

                    showIf((vilkarsvurdering.ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_1) and vilkarsvurdering.ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3))) {
                        paragraph {
                            text(
                                bokmal { +"Inntekten din før du ble ufør er fastsatt til " + vilkarsvurdering.ifuInntekt.format() + ". " + fritekst("begrunnelse for fastsatt IFU") + "." },
                                nynorsk { +"Inntekta di før du blei ufør er fastsett til " + vilkarsvurdering.ifuInntekt.format() + ". " + fritekst("Begrunnelse for fastsatt IFU") + "." },
                            )
                            showIf(oifuKroner.greaterThan(vilkarsvurdering.ifuInntekt)) {
                                text(
                                    bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                    nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                                )
                            }
                        }
                    }

                    showIf((vilkarsvurdering.ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_3) and vilkarsvurdering.ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3))) {
                        paragraph {
                            text(
                                bokmal { +"Du hadde begrenset yrkesaktivitet og inntekt før du ble ufør. Inntekten din før du ble ufør er fastsatt til " + vilkarsvurdering.ifuInntekt.format() + ". Dette er for å garantere deg et minstenivå på inntekt før uførhet. Dette minstenivået skal tilsvare 3,3 ganger folketrygdens grunnbeløp." },
                                nynorsk { +"Du hadde avgrensa yrkesaktivitet og inntekt før du blei ufør. Inntekta di før du blei ufør, er fastsett til " + vilkarsvurdering.ifuInntekt.format() + ". Dette er for å garantere deg eit minstenivå på inntekt før uførleik. Dette minstenivået skal svare til 3,3 gonger grunnbeløpet." },
                            )
                            showIf(oifuKroner.greaterThan(vilkarsvurdering.ifuInntekt)) {
                                text(
                                    bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                    nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                                )
                            }
                        }
                    }

                    showIf((vilkarsvurdering.ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_5) and vilkarsvurdering.ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3))) {
                        paragraph {
                            text(
                                bokmal { +"Du hadde begrenset yrkesaktivitet og inntekt før du ble ufør. Inntekten din før du ble ufør er fastsatt til " + vilkarsvurdering.ifuInntekt.format() + ". Dette er for å garantere deg et minstenivå på inntekt før uførhet. Dette minstenivået skal tilsvare 3,5 ganger folketrygdens grunnbeløp." },
                                nynorsk { +"Du hadde avgrensa yrkesaktivitet og inntekt før du blei ufør. Inntekta di før du blei ufør, er fastsett til " + vilkarsvurdering.ifuInntekt.format() + ". Dette er for å garantere deg eit minstenivå på inntekt før uførleik. Dette minstenivået skal svare til 3,5 gonger grunnbeløpet." },
                            )
                            showIf(oifuKroner.greaterThan(vilkarsvurdering.ifuInntekt)) {
                                text(
                                    bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                    nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                                )
                            }
                        }
                    }

                    showIf(((vilkarsvurdering.ungUforResultat.equalTo(VilkarResultat.OPPFYLT)) and (vilkarsvurdering.ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_4)) and (vilkarsvurdering.ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3)))) {
                        paragraph {
                            text(
                                bokmal { +"Inntekten din før du ble ufør er fastsatt til " + vilkarsvurdering.ifuInntekt.format() + ". Vi har innvilget deg rettighet som ung ufør, og inntekten din før du ble ufør skal derfor tilsvare minst 4,5 ganger grunnbeløpet." },
                                nynorsk { +"Inntekta di før du blei ufør, er fastsett til " + vilkarsvurdering.ifuInntekt.format() + ". Vi har innvilga deg rettar som ung ufør, og inntekta di før du blei ufør skal derfor svare til minst 4,5 gonger grunnbeløpet." },
                            )
                            showIf(oifuKroner.greaterThan(vilkarsvurdering.ifuInntekt)) {
                                text(
                                    bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                    nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                                )
                            }
                        }
                    }

                    showIf(((vilkarsvurdering.ifuBegrunnelse.notNull() or vilkarsvurdering.ieuBegrunnelse.notNull()) and beregning.uforegrad.equalTo(100) and (vilkarsvurdering.ieuInntekt).equalTo(0) and vilkarsvurdering.ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3) and vilkarsvurdering.ifuBegrunnelse.notEqualTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_2) and vilkarsvurdering.ifuBegrunnelse.notEqualTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9))) {
                        paragraph {
                            text(
                                bokmal { +"Du har ikke inntekt i dag, og vi har derfor fastsatt uføregraden din til " + beregning.uforegrad.format() + " prosent." },
                                nynorsk { +"Du har ikkje inntekt i dag, og vi har derfor fastsett uføregraden din til " + beregning.uforegrad.format() + " prosent." },
                            )
                        }
                    }

                    showIf(((vilkarsvurdering.ifuBegrunnelse.notNull() or vilkarsvurdering.ieuBegrunnelse.notNull()) and ((beregning.uforegrad.greaterThan(0) and beregning.uforegrad.lessThan(100)) or (beregning.uforegrad.equalTo(100) and (vilkarsvurdering.ieuInntekt).greaterThan(0))) and vilkarsvurdering.ieuBegrunnelse.notEqualTo(InntektEtterUforhetBegrunnelse.STDBEGR_12_8_1_3) and vilkarsvurdering.ifuBegrunnelse.notEqualTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_2) and vilkarsvurdering.ifuBegrunnelse.notEqualTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9))) {
                        paragraph {
                            text(
                                bokmal { +"Du har en inntekt på " + vilkarsvurdering.ieuInntekt.format() + ", og vi har derfor fastsatt uføregraden din til " + beregning.uforegrad.format() + " prosent." },
                                nynorsk { +"Du har ei inntekt på " + vilkarsvurdering.ieuInntekt.format() + ", og vi har derfor fastsett uføregraden din til " + beregning.uforegrad.format() + " prosent." },
                            )
                        }
                    }

                    showIf((vilkarsvurdering.ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_9) or vilkarsvurdering.ifuBegrunnelse.equalTo(InntektForUforhetBegrunnelse.STDBEGR_12_8_2_2))) {
                        paragraph {
                            text(
                                bokmal { +"Vi har fastsatt inntekten din før du ble ufør til " + vilkarsvurdering.ifuInntekt.format() + ". Inntekten din før du ble ufør er fastsatt ut fra stillingsandelen din, og forventet inntekt på " + vilkarsvurdering.ieuInntekt.format() + ". Inntekten din etter at du ble ufør er derfor fastsatt til " + vilkarsvurdering.ieuInntekt.format() + " og uføregraden din blir " + beregning.uforegrad.format() + " prosent." },
                                nynorsk { +"Vi har fastsett inntekta di før du blei ufør til " + vilkarsvurdering.ifuInntekt.format() + ". Inntekta di før du blei ufør, er fastsett ut frå stillingsdelen din og forventa inntekt på " + vilkarsvurdering.ieuInntekt.format() + ". Inntekta di etter at du blei ufør, er derfor fastsett til " + vilkarsvurdering.ieuInntekt.format() + ", og uføregraden din blir " + beregning.uforegrad.format() + " prosent." },
                            )
                        }
                    }
                }

                showIf((beregning.uforegrad.equalTo(100) and beregning.utbetalingsgrad.equalTo(100) and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    title1 {
                        text(
                            bokmal { +"Skal du kombinere uføretrygd og inntekt?" },
                            nynorsk { +"Skal du kombinere uføretrygd og inntekt?" },
                        )
                    }
                }

                showIf((((beregning.uforegrad.lessThan(100) and beregning.uforegrad.greaterThan(0)) or (beregning.utbetalingsgrad.lessThan(beregning.uforegrad))) and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    title1 {
                        text(
                            bokmal { +"For deg som kombinerer uføretrygd og inntekt" },
                            nynorsk { +"For deg som kombinerer uføretrygd og inntekt" },
                        )
                    }
                }

                showIf((beregning.utbetalingsgrad.equalTo(beregning.uforegrad) and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Du har mulighet til å ha inntekt ved siden av uføretrygden din. Det lønner seg å jobbe, fordi inntekt og uføretrygd alltid vil være høyere enn uføretrygd alene." },
                            nynorsk { +"Det er mogleg for deg å ha inntekt ved sida av uføretrygda di. Det lønner seg å jobbe fordi inntekt og uføretrygd alltid vil vere høgare enn uføretrygd åleine." },
                        )
                    }
                }

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Utbetalingen av uføretrygden din er redusert fordi du har inntekt utover bunnfradraget. Det lønner seg likevel å jobbe, fordi inntekt og uføretrygd alltid vil være høyere enn uføretrygd alene." },
                            nynorsk { +"Utbetalinga av uføretrygda di er redusert fordi du har inntekt utover botnfrådraget. Det lønner seg å jobbe, fordi inntekt og uføretrygd alltid er høgare enn uføretrygd åleine." },
                        )
                    }
                }
                showIf(krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD)) {
                    showIf(vedtak.vedtakFattetDatoEllerIdag.year.lessThan(beregning.virkFom.year)) {
                        paragraph {
                            text(
                                bokmal { +"Tallene under gjelder for " + beregning.virkFom.year.format() },
                                nynorsk { +"Tallene under gjeld for " + beregning.virkFom.year.format() },
                                FontType.BOLD
                            )
                        }
                    }
                }

                showIf((beregning.uforegrad.equalTo(100) and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    showIf(!harVTA and vilkarsvurdering.ieuInntekt.equalTo(0)) {
                        paragraph {
                            text(
                                bokmal { +"Du kan tjene " + beregning.bunnfradrag.format() + " uten at uføretrygden din blir redusert. Dette er bunnfradraget ditt. " },
                                nynorsk { +"Du kan tene " + beregning.bunnfradrag.format() + " utan at uføretrygda di blir redusert. Dette er botnfrådraget ditt. " },
                            )
                        }
                    }
                }

                showIf((harVTA and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Du kan ha en årlig inntekt på folketrygdens grunnbeløp fordi du er i varig tilrettelagt arbeid, uten at uføretrygden din blir redusert. I dag er dette " + beregning.bunnfradrag.format() + ". Dette er bunnfradraget ditt." },
                            nynorsk { +"Du kan ha ei årleg inntekt på grunnbeløpet i folketrygda mens du er i varig tilrettelagt arbeid utan at uføretrygda di blir redusert. I dag er dette " + beregning.bunnfradrag.format() + ". Dette er botnfrådraget ditt." },
                        )
                    }
                }

                showIf((!harVTA and (beregning.uforegrad.lessThan(100) and beregning.uforegrad.greaterThan(0)) or ((vilkarsvurdering.ieuInntekt).greaterThan(0) and beregning.uforegrad.equalTo(100)) and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har lagt til grunn at du framover skal ha en inntekt på " + beregning.storstAvOieuOgForventetInntekt().format() + " per år. Du kan tjene " + beregning.bunnfradrag.format() + " uten at uføretrygden din blir redusert. Dette er bunnfradraget ditt. " },
                            nynorsk { +"Vi har lagt til grunn at du framover skal ha ei inntekt på " + beregning.storstAvOieuOgForventetInntekt().format() + " per år. Du kan tene " + beregning.bunnfradrag.format() + " utan at uføretrygda di blir redusert. Dette er botnfrådraget ditt. " },
                        )
                    }
                }

                showIf((krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Vi bruker en fastsatt prosentandel når vi justerer uføretrygden din ut fra inntekt. Denne prosentandelen kaller vi reduksjonsprosent. " },
                            nynorsk { +"Vi bruker ein fastsett prosentdel når vi justerer uføretrygda di ut frå inntekt. Denne prosentdelen kallar vi reduksjonsprosent. " },
                        )
                    }
                    paragraph {
                        text(
                            bokmal { +"Reduksjonsprosenten din er " + beregning.reduksjonsprosent.format() + " prosent. Vi justerer uføretrygden din bare ut fra den delen av inntekten som er høyere enn " + beregning.bunnfradrag.format() + ". Det betyr at vi trekker fra et beløp som tilsvarer " + beregning.reduksjonsprosent.format() + " prosent av inntekten din over " + beregning.bunnfradrag.format() + ". " },
                            nynorsk { +"Reduksjonsprosenten din er " + beregning.reduksjonsprosent.format() + " prosent. Vi justerer uføretrygda di berre ut frå den delen av inntekta som er høgare enn " + beregning.bunnfradrag.format() + ". Det betyr at vi trekkjer frå eit beløp som svarer til " + beregning.reduksjonsprosent.format() + " prosent av inntekta di over " + beregning.bunnfradrag.format() + ". " },
                        )
                        showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad))) {
                            showIf(beregning.nettoUTForHeleAret().greaterThan(0)) {
                                text(
                                    bokmal { +"Ut fra den årlige inntekten din vil uføretrygden utgjøre " + beregning.nettoUTForHeleAret().format() + "." },
                                    nynorsk { +"På bakgrunn av den innmelde inntekta di utgjer uføretrygda di " + beregning.nettoUTForHeleAret().format() + "." },
                                )

                                showIf((not(FUNKSJON_FF_CheckIfFirstDayAndMonthOfYear(vedtak.virkFom)))) {
                                    showIf(vedtak.vedtakFattetDatoEllerIdag.year.equalTo(beregning.virkFom.year)) {
                                        text(
                                            bokmal { +" Hittil i år har du fått utbetalt " + beregning.nettoUTAkk.format() + "." },
                                            nynorsk { +" Hittil i år har du fått utbetalt " + beregning.nettoUTAkk.format() + "." },
                                        )
                                    }
                                }
                                text(
                                    bokmal { +" Du har derfor rett til en utbetaling av uføretrygd på " + beregning.nettoUT.format() + " per måned." },
                                    nynorsk { +" Du har derfor rett til ei utbetaling av uføretrygd på " + beregning.nettoUT.format() + " per månad." },
                                )
                            }.orShow {
                                text(
                                    bokmal { +"Ut fra den årlige inntekten din vil uføretrygden ikke komme til utbetaling." },
                                    nynorsk { +"På bakgrunn av den årlege inntekta di kjem uføretrygda ikkje til utbetaling." },
                                )
                            }
                        }

                    }
                    showIf(tillegg.gjenlevendetilleggInnvilget) {
                        paragraph {
                            text(
                                bokmal { +"Tjener du mer enn bunnfradraget ditt, reduserer vi gjenlevendetillegget ditt med samme prosent som vi reduserer uføretrygden din med." },
                                nynorsk { +"Tener du meir enn botnfrådraget ditt, reduserer vi attlevandetillegget ditt med same prosent som vi reduserer uføretrygda di med." },
                            )
                        }
                    }
                }

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and beregning.belopErRedusert and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har derfor redusert utbetalingen av uføretrygden din." },
                            nynorsk { +"Vi har derfor redusert utbetaling av uføretrygda di." },
                        )
                    }
                }

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and beregning.belopHarOkt and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har derfor økt utbetalingen av uføretrygden din." },
                            nynorsk { +"Vi har derfor auka utbetaling av uføretrygda di." },
                        )
                    }
                }

                showIf((krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    paragraph {
                        text(
                            bokmal { +"Blir uføretrygden din redusert på grunn av inntekt beholder du likevel uføregraden din på " + beregning.uforegrad.format() + " prosent. Du får utbetalt hele uføretrygden igjen dersom du tjener mindre enn bunnfradraget ditt." },
                            nynorsk { +"Blir uføretrygda di redusert på grunn av inntekt beheld du likevel uføregraden din på " + beregning.uforegrad.format() + " prosent. Du får utbetalt heile uføretrygda att dersom du tener mindre enn botnfrådraget ditt." },
                        )
                    }
                }

                showIf((beregning.utbetalingsgrad.equalTo(beregning.uforegrad) and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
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

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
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
                    showIf(beregning.bunnfradrag.lessThan(beregning.inntektstak)) {
                        paragraph {
                            text(
                                bokmal { +"Vi gjør oppmerksom på at det ikke utbetales uføretrygd når inntekten din utgjør mer enn 80 prosent av inntekten du hadde før du ble ufør, det vil si " + beregning.inntektstak.format() + " per år. Inntekten er justert opp til dagens verdi." },
                                nynorsk { +"Vi gjer merksam på at det ikkje blir utbetalt uføretrygd når inntekta di utgjer meir enn 80 prosent av inntekta du hadde før du blei ufør, det vil seie " + beregning.inntektstak.format() + " per år. Inntekta er justert opp til dagens verdi." },
                            )
                        }
                    }.orShow {
                        includePhrase(BegrensetFribelopTekst(beregning.bunnfradrag))
                    }
                }

                showIf((beregning.utbetalingsgrad.lessThan(beregning.uforegrad) and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    val harBarnetillegg = barnetillegg.erInnvilget()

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

                showIf((barnetillegg.erInnvilget() and krav.harBtKravlinje)) {
                    title1 {
                        text(
                            bokmal { +"Slik påvirker inntekt barnetillegget ditt " },
                            nynorsk { +"Slik verkar inntekt inn på barnetillegget ditt" },
                        )
                    }
                }

                //IF(  (PE_Vedtaksdata_BeregningsData_Beregning_BeregningYtelseKomp_BarnetilleggSerkull_BTSBinnvilget = true  OR PE_Vedtaksdata_BeregningsData_Beregning_BeregningYtelseKomp_BarnetilleggFelles_barnetillegg.fellesbarnInnvilget() = true) AND PE_Vedtaksdata_Kravhode_SokerBT = true AND ((PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggFellesYK_BelopGammelBTFB <> PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggFellesYK_BelopNyBTFB) OR (PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggSerkullYK_BelopGammelBTSB <> PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggSerkullYK_BelopNyBTSB)) AND PE_Vedtaksdata_Kravhode_KravArsakType <> "soknad_bt" AND PE_Vedtaksdata_Kravhode_KravArsakType <> "soknad_bt" AND PE_Vedtaksbrev_Vedtaksdata_BeregningsData_BeregningUfore_Reduksjonsgrunnlag_SumBruttoForReduksjonBT > PE_Vedtaksbrev_Vedtaksdata_BeregningsData_BeregningUfore_Reduksjonsgrunnlag_SumBruttoEtterReduksjonBT AND PE_Vedtaksbrev_Vedtaksdata_BeregningsData_BeregningUfore_Reduksjonsgrunnlag_SumBruttoEtterReduksjonBT <> 0 ) THEN      INCLUDE ENDIF
                showIf(
                    (barnetillegg.erInnvilget() and krav.harBtKravlinje and (barnetillegg.btFellesbarnBelopEndret or barnetillegg.btSerkullsbarnBelopEndret) and krav.arsak.notEqualTo(Arsak.SOKNAD_BT) and sumBruttoForReduksjonBt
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
                            harSaerkullstillegg = barnetillegg.serkullsbarnInnvilget(),
                            harFellesbarnstillegg = barnetillegg.fellesbarnInnvilget(),
                            nettoSaerkullstillegg = btsbNetto,
                            nettoFellesbarnstillegg = btfbNetto,
                            visAtEpsInntektIkkePaavirkerTillegget = grunnlag.anvendtSivilstand.notEqualTo(ENSLIG) and grunnlag.anvendtSivilstand.notEqualTo(ENSLIG_SEPARERT),
                            fellesbarnOmtale = barnetillegg.barnetBarnaFellesbarn(),
                            epsBokmal = grunnlag.epsBorMedBmEntall(),
                            epsNynorsk = grunnlag.epsBorMedNnEntall(),
                        )
                    )

                    showIf(barnetillegg.erInnvilget()) {
                        paragraph {
                            text(
                                bokmal { +"Endringer i inntekten din " },
                                nynorsk { +"Endringar i inntekta di " },
                            )

                            showIf(barnetillegg.fellesbarnInnvilget()) {
                                text(
                                    bokmal { +"og til din " + grunnlag.epsBorMedBmEntall() + " " },
                                    nynorsk { +"og til " + grunnlag.epsBorMedNnEntall() + " din " },
                                )
                            }

                            text(
                                bokmal { +"kan ha betydning for barnetillegget ditt. Du kan enkelt melde fra om inntektsendringer under menyvalget «uføretrygd» på $NAV_URL." },
                                nynorsk { +"kan ha betydning for barnetillegget ditt. Du kan enkelt melde frå om inntektsendringar under menyvalet «uføretrygd» på $NAV_URL." },
                            )
                        }
                    }

                    showIf(barnetillegg.erInnvilget()) {
                        paragraph {
                            text(
                                bokmal { +"Inntekten din består av uføretrygd for de " + fritekst("antall mnd") + " gjenstående månedene av året." },
                                nynorsk { +"Inntekta di består av uføretrygd for dei " + fritekst("antall mnd") + " gjenstående månedene av året." }
                            )
                            showIf(barnetillegg.fellesbarnInnvilget()) {
                                text(
                                    bokmal { +" Din " + grunnlag.epsBorMedBmEntall() + "s inntekt består av inntekt de " + fritekst("antall mnd") + " gjenstående månedene av året, fratrukket " + fritekst("antall mnd") + "/12 av folketrygdens grunnbeløp. Folketrygdens grunnbeløp er for tiden " + beregning.grunnbelop.format() + "." },
                                    nynorsk { +" Din " + grunnlag.epsBorMedNnEntall() + "s inntekt består av inntekt de " + fritekst("antall mnd") + " gjenstående månedene av året, fratrukket " + fritekst("antall mnd") + "/12 av grunnbeløpet i folketrygda. Grunnbeløpet i folketrygda er for tida " + beregning.grunnbelop.format() + "." }
                                )
                            }
                            showIf(barnetillegg.fellesbarnInnvilget() and barnetillegg.serkullsbarnInnvilget()) {
                                text(
                                    bokmal { +" Barnetillegget for barn som ikke bor med begge foreldre er kun beregnet utfra din inntekt." },
                                    nynorsk { +" Barnetillegget for barn som ikkje bur med begge foreldre er kun berekna utfra inntekta di." },
                                )
                            }
                        }
                    }

                    showIf(barnetillegg.fellesbarnInnvilget()) {
                        paragraph {
                            text(
                                bokmal { +"Inntekten din er " + btfbBrukersInntektTilAvkortning.format() + " og inntekten til din " + grunnlag.epsBorMedBmEntall() + " er " + btfbInntektAnnenForelder.format() + ". " },
                                nynorsk { +"Inntekta di er " + btfbBrukersInntektTilAvkortning.format() + ", og inntekta til " + grunnlag.epsBorMedNnEntall() + " din er " + btfbInntektAnnenForelder.format() + ". " },
                            )

                            showIf((btfbBelopFratrukketAnnenForeldersInntekt.greaterThan(0))) {
                                text(
                                    bokmal { +"Folketrygdens grunnbeløp på inntil " + beregning.grunnbelop.format() + " er holdt utenfor inntekten til din " + grunnlag.epsBorMedBmEntall() + ". " },
                                    nynorsk { +"Grunnbeløpet i folketrygda på inntil " + beregning.grunnbelop.format() + " er halde utanfor inntekta til " + grunnlag.epsBorMedNnEntall() + " din. " }
                                )
                            }

                            showIf(((not(barnetillegg.serkullsbarnInnvilget()) and btfbJusteringsbelopPerAr0 and not(btfbNetto0)))) {
                                text(
                                    bokmal { +"Til sammen er inntektene " + btfbInntektHoyereLavere + " enn fribeløpet ditt på " + btfbFribelop.format() + ". Barnetillegget ditt er derfor " },
                                    nynorsk { +"Til saman er inntektene " + btfbInntektHoyereLavere + " enn fribeløpet ditt på " + btfbFribelop.format() + ". Barnetillegget ditt er derfor " },
                                )
                            }

                            showIf(((not(barnetillegg.serkullsbarnInnvilget()) and btfbJusteringsbelopPerAr0 and not(btfbNetto0) and btfbFradrag0))) {
                                text(
                                    bokmal { +"ikke " },
                                    nynorsk { +"ikkje " },
                                )
                            }

                            showIf(((not(barnetillegg.serkullsbarnInnvilget()) and btfbJusteringsbelopPerAr0 and not(btfbNetto0)))) {
                                text(
                                    bokmal { +"redusert. " },
                                    nynorsk { +"redusert. " },
                                )
                            }

                            showIf(((btfbJusteringsbelopPerAr.notEqualTo(0) and not(barnetillegg.serkullsbarnInnvilget())))) {
                                text(
                                    bokmal { +"Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget. " },
                                    nynorsk { +"Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget. " },
                                )
                            }

                            showIf(((btfbJusteringsbelopPerAr.notEqualTo(0) and not(barnetillegg.serkullsbarnInnvilget()) and btfbNetto0))) {
                                text(
                                    bokmal { +"Du har allerede fått utbetalt det du har rett til i år, og får derfor ikke utbetalt barnetillegg for resten av året. " },
                                    nynorsk { +"Du har allereie fått utbetalt det du har rett til i år, og får derfor ikkje utbetalt barnetillegg for resten av året. " },
                                )
                            }
                        }
                    }

                    showIf((barnetillegg.serkullsbarnInnvilget() and not(barnetillegg.fellesbarnInnvilget()))) {
                        paragraph {
                            showIf(((btsbNetto.greaterThan(0) and btsbJusteringsbelopPerAr0 and barnetillegg.kunSerkullsbarnInnvilget()))) {
                                text(
                                    bokmal { +"Inntekten din på " + btsbInntektBruktIAvkortning.format() + " er " + btsbInntektHoyereLavere + " enn fribeløpet ditt på " + btsbFribelop.format() + ". Barnetillegget ditt er derfor " },
                                    nynorsk { +"Inntekta di på " + btsbInntektBruktIAvkortning.format() + " er " + btsbInntektHoyereLavere + " enn fribeløpet ditt på " + btsbFribelop.format() + ". Barnetillegget ditt er derfor " },
                                )
                            }

                            showIf(((btsbNetto.greaterThan(0) and btsbJusteringsbelopPerAr0 and barnetillegg.kunSerkullsbarnInnvilget() and btsbInntektBruktIAvkortning.lessThanOrEqual(btsbFribelop)))) {
                                text(
                                    bokmal { +"ikke " },
                                    nynorsk { +"ikkje " },
                                )
                            }

                            showIf(((btsbNetto.greaterThan(0) and btsbJusteringsbelopPerAr0 and barnetillegg.kunSerkullsbarnInnvilget()))) {
                                text(
                                    bokmal { +"redusert ut fra inntekt. " },
                                    nynorsk { +"redusert ut frå inntekt. " },
                                )
                            }

                            showIf(((btsbNetto0 and btsbJusteringsbelopPerAr0 and barnetillegg.kunSerkullsbarnInnvilget()))) {
                                text(
                                    bokmal { +"Inntekten din er " + btsbInntektBruktIAvkortning.format() + ". " },
                                    nynorsk { +"Inntekta di er " + btsbInntektBruktIAvkortning.format() + ". " },
                                )
                            }

                            showIf((((barnetillegg.serkullsbarnInnvilget() and btsbJusteringsbelopPerAr.notEqualTo(0))))) {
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
                                    bokmal { +"Inntekten din er " + btsbInntektHoyereLavere + " enn " + btsbFribelop.format() + ", som er fribeløpet for barnetillegget til " + barnetillegg.barnetBarnaSerkullsbarn() + " som ikke bor sammen med begge foreldrene. " },
                                    nynorsk { +"Inntekta di er " + btsbInntektHoyereLavere + " enn " + btsbFribelop.format() + ", som er fribeløpet for barnetillegget til " + barnetillegg.barnetBarnaSerkullsbarn() + " som ikkje bur saman med begge foreldra. " },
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
                                    bokmal { +"inntektene til deg og din " + grunnlag.epsBorMedBmEntall() + " " + btfbInntektHoyereLavere + " enn " + btfbFribelop.format() + ", som er fribeløpet for barnetillegget til " + barnetillegg.barnetBarnaFellesbarn() + " som bor med begge sine foreldre. " },
                                    nynorsk { +"inntektene til deg og " + grunnlag.epsBorMedNnEntall() + " din " + btfbInntektHoyereLavere + " enn " + btfbFribelop.format() + ", som er fribeløpet for barnetillegget til " + barnetillegg.barnetBarnaFellesbarn() + " som bur saman med begge foreldra sine. " },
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
                                    bokmal { +"Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget for " + barnetillegg.barnetBarnaFellesbarn() + " som bor med begge sine foreldre. " },
                                    nynorsk { +"Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget for " + barnetillegg.barnetBarnaFellesbarn() + " som bur saman med begge foreldra sine. " },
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
                                    bokmal { +"Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget for " + barnetillegg.barnetBarnaSerkullsbarn() + " som ikke bor sammen med begge foreldrene. " },
                                    nynorsk { +"Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget for " + barnetillegg.barnetBarnaSerkullsbarn() + " som ikkje bur saman med begge foreldra. " },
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

                    showIf((barnetillegg.serkullsbarnInnvilget() and btsbNetto0 and btsbJusteringsbelopPerAr0 and (not(btfbNetto0) or not(barnetillegg.fellesbarnInnvilget())))) {
                        paragraph {
                            text(
                                bokmal { +"Barnetillegget " },
                                nynorsk { +"Barnetillegget " },
                            )

                            showIf(barnetillegg.fellesbarnInnvilget()) {
                                text(
                                    bokmal { +"for " + barnetillegg.barnetBarnaSerkullsbarn() + " som ikke bor sammen med begge foreldrene, " },
                                    nynorsk { +"for " + barnetillegg.barnetBarnaSerkullsbarn() + " som ikkje bur saman med begge foreldra sine, " },
                                )
                            }
                            text(
                                bokmal { +"blir ikke utbetalt fordi du " },
                                nynorsk { +"blir ikkje utbetalt fordi du " },
                            )

                            showIf(barnetillegg.fellesbarnInnvilget()) {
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

                    showIf((barnetillegg.fellesbarnInnvilget() and btfbNetto0 and btfbJusteringsbelopPerAr0 and (btsbNetto.notEqualTo(0) or not(barnetillegg.serkullsbarnInnvilget())))) {
                        paragraph {
                            text(
                                bokmal { +"Barnetillegget" },
                                nynorsk { +"Barnetillegget " },
                            )

                            showIf(barnetillegg.serkullsbarnInnvilget()) {
                                text(
                                    bokmal { +" for " + barnetillegg.barnetBarnaFellesbarn() + " som bor med begge sine foreldre," },
                                    nynorsk { +"for " + barnetillegg.barnetBarnaFellesbarn() + " som bur saman med begge foreldra sine, " },
                                )
                            }
                            text(
                                bokmal { +" blir ikke utbetalt fordi dere har en samlet inntekt som er høyere enn " + btfbInntektstak.format() + ". De samlede inntektene er over grensen for å få utbetalt barnetillegg." },
                                nynorsk { +"blir ikkje utbetalt fordi dei har ei samla inntekt som er høgare enn " + btfbInntektstak.format() + ". Dei samla inntektene er over grensa for å få utbetalt barnetillegg." },
                            )
                        }
                    }

                    showIf(((barnetillegg.serkullsbarnInnvilget() and btsbNetto0 and btsbJusteringsbelopPerAr0) and (barnetillegg.fellesbarnInnvilget() and btfbNetto0 and btfbJusteringsbelopPerAr0))) {
                        paragraph {
                            text(
                                bokmal { +"Barnetillegget for " + barnetillegg.barnetBarnaFellesbarn() + " som bor med begge sine foreldre, blir ikke utbetalt fordi de samlede inntektene er høyere enn " + btfbInntektstak.format() + ". Barnetillegget for " + barnetillegg.barnetBarnaSerkullsbarn() + " som ikke bor sammen med begge foreldrene, blir heller ikke utbetalt fordi inntekten din alene er høyere enn " + btsbInntektstak.format() + ". Inntektene er over grensen for å få utbetalt barnetillegg." },
                                nynorsk { +"Barnetillegget for " + barnetillegg.barnetBarnaFellesbarn() + " som bur saman med begge foreldra sine, blir ikkje utbetalt fordi dei samla inntektene er høgare enn " + btfbInntektstak.format() + ". Barnetillegget for " + barnetillegg.barnetBarnaSerkullsbarn() + " som ikkje bur saman med begge foreldra, blir heller ikkje utbetalt fordi inntekta di åleine er høgare enn " + btsbInntektstak.format() + ". Inntektene er over grensa for å få utbetalt barnetillegg." },
                            )
                        }
                    }

                    showIf(barnetillegg.erInnvilget()) {
                        paragraph {
                            text(
                                bokmal { +"Du kan lese mer om beregningen av barnetillegg i vedlegget «${OPPLYSNINGER_OM_BEREGNINGEN_BOKMAL}»." },
                                nynorsk { +"Du kan lese meir om berekninga av barnetillegg i vedlegget «${OPPLYSNINGER_OM_BEREGNINGEN_NYNORSK}»." },
                            )
                        }
                    }
                }

                showIf(barnetillegg.erInnvilget()) {

                    showIf((barnetillegg.antallForekomsterAvBarnetillegg.greaterThan(0))) {
                        includePhrase(Barnetillegg.BarnetilleggPavirkesAvUtlandsopphold)
                    }
                }

                showIf((tillegg.ektefelletilleggInnvilget and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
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

                showIf((harAlderspensjonLopendeEllerTilBehandling and krav.arsak.isNotAnyOf(Arsak.SOKNAD_BT, Arsak.INSTOPPHOLD))) {
                    includePhrase(Ufoeretrygd.KombinereUforetrygdAldersPensjon)
                }

                showIf((beregning.belopHarOkt and beregning.utbetalingsgrad.equalTo(beregning.uforegrad) and vedtaksinfo.virkningsdatoTidligereMnd)) {
                    includePhrase(Ufoeretrygd.EtterbetalingUforetrygd(krav.virkFom, visTekstOmRenter))
                }

                showIf((antallBeregningsperioder.greaterThan(1) and beregning.belopErRedusert and beregning.utbetalingsgrad.equalTo(beregning.uforegrad) and vedtaksinfo.virkningsdatoTidligereMnd)) {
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
                includePhrase(Ufoeretrygd.SkattForDegSomBorIUtlandet(not(grunnlag.borIUtlandet)))
                includePhrase(Felles.HarDuSpoersmaal.ufoeretrygd)
            }

            @OptIn(RedigerbartVedlegg::class)
            includeAttachmentRedigerbarIfNotNull(VedleggId("endringUTMaanedligVedlegg"), vedleggMaanedligUfoeretrygdFoerSkatt, maanedligUfoeretrygdFoerSkatt)
            @OptIn(RedigerbartVedlegg::class)
            includeAttachmentRedigerbar(VedleggId("endringUTBeregningVedlegg"), vedleggOpplysningerBruktIBeregningUTLegacy, pe, pe.inkluderopplysningerbruktiberegningen())
            includeAttachment(vedleggDineRettigheterOgPlikterUfore, dineRettigheterOgPlikterUfore)
        }
    }
}
