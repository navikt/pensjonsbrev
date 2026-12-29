package no.nav.pensjon.brev.maler.ufore.endring

import no.nav.pensjon.brev.api.model.Sakstype
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.EndringUfoeretrygdDto
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdDto.opphoersbegrunnelse.barn_flyttet_ikke_avt_land
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdDto.opphoersbegrunnelse.bruker_flyttet_ikke_avt_land
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdDto.opphoersbegrunnelse.eps_flyttet_ikke_avt_land
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdDto.opphoersbegrunnelse.eps_opph_ikke_avt_land
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdDto.pesysData
import no.nav.pensjon.brev.api.model.maler.legacy.redigerbar.selectors.endringUfoeretrygdDto.pesysData.*
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.uforeVedtaksinfo.vedtakFattetDatoEllerIdag
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.selectors.uforeVedtaksinfo.virkningsdatoTidligereMnd
import no.nav.pensjon.brev.maler.fraser.common.Constants.NAV_URL
import no.nav.pensjon.brev.maler.fraser.common.Felles
import no.nav.pensjon.brev.maler.legacy.*
import no.nav.pensjon.brev.maler.legacy.vedlegg.OPPLYSNINGER_OM_BEREGNINGEN_BOKMAL
import no.nav.pensjon.brev.maler.legacy.vedlegg.OPPLYSNINGER_OM_BEREGNINGEN_NYNORSK
import no.nav.pensjon.brev.maler.legacy.vedlegg.bunnfradragUnderInntektstak
import no.nav.pensjon.brev.maler.legacy.vedlegg.vedleggOpplysningerBruktIBeregningUTLegacy
import no.nav.pensjon.brev.maler.ufore.endring.bunnfradragNesteAr.BegrensetFribelopTekst
import no.nav.pensjon.brev.maler.ufore.fraser.Barnetillegg
import no.nav.pensjon.brev.maler.legacy.vedlegg.OpplysningerBruktIBeregningUTProfil
import no.nav.pensjon.brev.maler.ufore.fraser.Ufoeretrygd
import no.nav.pensjon.brev.maler.ufore.vedlegg.vedleggDineRettigheterOgPlikterUfoere
import no.nav.pensjon.brev.maler.ufore.vedlegg.vedleggDineRettigheterOgPlikterUfore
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

@TemplateModelHelpers
object EndringUforetrygdRedigerbar : RedigerbarTemplate<EndringUfoeretrygdDto> {

    override val kode = Pesysbrevkoder.Redigerbar.UT_ENDRING_UFOERETRYGD
    override val kategori = Brevkategori.VEDTAK_ENDRING_OG_REVURDERING
    override val brevkontekst = TemplateDescription.Brevkontekst.VEDTAK
    override val sakstyper = setOf(Sakstype.UFOREP)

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

        val kravarsak = pe.vedtaksdata_kravhode_kravarsaktype()
        val onsketvirkningsdato = pe.vedtaksdata_kravhode_onsketvirkningsdato().ifNull(localDateNow)

        val uforetidspunkt = pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_uforetidspunkt().ifNull(localDateNow)
        val skadetidspunkt = pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_skadetidspunkt().ifNull(localDateNow)
        val virkningstidspunktBegrunnelse = pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_virkningbegrunnelse()
        val virkningbegrunnelseStdbegr_22_12_1_5 = virkningstidspunktBegrunnelse.equalTo("stdbegr_22_12_1_5")
        val uforegradFraBeregning = pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_uforegrad()
        val uforegradFraVilkar = pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_uforegrad()
        val yrkesskadegradFraBeregning = pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_yrkesskadegrad()
        val yrkesskadegradFraVilkar = pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_yrkesskadegrad()

        val utbetalingsgrad = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_utbetalingsgrad()
        val mottarMinsteytelse = pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_mottarminsteytelse()
        val grunnbelop = pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_grunnbelop()

        val ektefelletilleggInnvilget = pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_ektefelletillegg_etinnvilget()
        val gjenlevendetilleggInnvilget = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_gjenlevendetillegg_gtinnvilget()

        val ifuBegrunnelse = pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifubegrunnelse()
        val ieuBegrunnelse = pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ieubegrunnelse()
        val ieuInntekt = pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ieuinntekt()
        val oifuKroner = pesysData.oifuVedVirkningstidspunkt.ifNull(Kroner(0))
        val oifuMerEnnIfu = oifuKroner.greaterThan(pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt())

        val barnetilleggSerkullInnvilget = pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbinnvilget()
        val barnetilleggFellesInnvilget = pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbinnvilget()
        val barnetilleggInnvilget = barnetilleggSerkullInnvilget or barnetilleggFellesInnvilget
        val btSerkullNetto = pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbnetto()
        val btSerkullNetto0 = btSerkullNetto.equalTo(0)
        val btFellesNetto = pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbnetto()
        val btFellesNetto0 = btFellesNetto.equalTo(0)
        val btFellesJusteringsbelopPerAr = pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_avkortningsinformasjon_justeringsbelopperar()
        val btFellesJusteringsbelopPerAr0 = btFellesJusteringsbelopPerAr.equalTo(0)
        val btSerkullJusteringsbelopPerAr = pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggserkull_avkortningsinformasjon_justeringsbelopperar()
        val btSerkullJusteringsbelopPerAr0 = btSerkullJusteringsbelopPerAr.equalTo(0)
        val btFellesFradrag = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_btfbfradrag()
        val btFellesFradrag0 = btFellesFradrag.equalTo(0)
        val btSerkullFradrag = pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggserkull_btsbfradrag()
        val btSerkullFradrag0 = btSerkullFradrag.equalTo(0)

        val instoppholdtype = pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_instoppholdtype()
        val instoppholdanvendt = pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_instopphanvendt()
        val fasteUtgifterInstopphold = pe.vedtaksbrev_grunnlag_persongrunnlagsliste_instopphfasteutgifterperiodeliste_instopphfasteutgifterperiode_fasteutgifter()

        val txtOgEllerEktefelle = if (pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_ektefelletillegg_etinnvilget().equals(true)) " og/eller ektefelle" else ""

        val endringIBelopUt = pe.vedtaksdata_beregningsdata_beregningufore_belopokt() or pe.vedtaksdata_beregningsdata_beregningufore_belopredusert()

        val storstAvOieuOgForventetInntekt = ifElse(
            pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_oieu().greaterThan(pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_forventetinntekt()),
            pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_oieu(),
            pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_forventetinntekt()
        )

        title {
            showIf(kravarsak.equalTo("soknad_bt") and pesysData.nyeInnvilgedeBarnetillegg.isNotEmpty()) {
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
                        pe.vedtaksdata_kravhode_kravgjelder().isNotAnyOf("sok_uu", "sok_ys") and
                        kravarsak.isNotAnyOf("endring_ifu", "endret_inntekt", "barn_endret_inntekt", "eps_endret_inntekt", "begge_for_end_inn", "soknad_bt", "instopphold", "omgj_etter_klage", "omgj_etter_anke")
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
                    showIf(kravarsak.equalTo("soknad_bt")) {
                        text(
                            bokmal { +"Vi har innvilget søknaden din om barnetillegg som vi mottok " + pe.vedtaksdata_kravhode_kravmottatdato().format() + ". Du er innvilget barnetillegg i uføretrygden din for" },
                            nynorsk { +"Vi har innvilga søknaden din om barnetillegg som vi fekk " + pe.vedtaksdata_kravhode_kravmottatdato().format() + ". Du er innvilga barnetillegg i uføretrygda di for" },
                        )
                    } orShow {
                        text(
                            bokmal { +"Barnetillegget i uføretrygden din er endret for" },
                            nynorsk { +"Barnetillegget i uføretrygda di er endra for" },
                        )
                    }
                    includePhrase(Felles.TextOrList(pesysData.nyeInnvilgedeBarnetillegg.map(BarnetilleggFormatter), 0))

                    showIf(barnetilleggFellesInnvilget and btFellesNetto0 and (not(barnetilleggSerkullInnvilget) or btSerkullNetto0)) {
                        text(
                            bokmal { +" Tillegget blir ikke utbetalt fordi inntekten til deg og din " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut() + " er over grensen for å få utbetalt barnetillegg." },
                            nynorsk { +" Tillegget blir ikkje utbetalt, fordi inntekta til deg og " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut_nn_entall() + " din er over grensa for å få utbetalt barnetillegg." },
                        )
                    }

                    showIf((barnetilleggSerkullInnvilget and btSerkullNetto0 and not(barnetilleggFellesInnvilget))) {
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

            showIf(kravarsak.isOneOf("omgj_etter_klage", "omgj_etter_anke")) {
                paragraph {
                    text(
                        bokmal { +"Vi har endret uføretrygden din fra " + onsketvirkningsdato.format() + " fordi du har fått medhold i klagen din." },
                        nynorsk { +"Vi har endra uføretrygda di frå " + onsketvirkningsdato.format() + " fordi du har fått medhald i klaga di." },
                    )
                }
            }

            showIf((barnetilleggInnvilget and kravarsak.isOneOf("endret_inntekt", "barn_endret_inntekt", "eps_endret_inntekt", "begge_for_end_inn"))) {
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

            showIf(pe.vedtaksdata_kravhode_kravgjelder().equalTo("sok_uu")) {
                paragraph {
                    text(
                        bokmal { +"Vi har innvilget søknaden din om rettighet som ung ufør som vi mottok " + pe.vedtaksdata_kravhode_kravmottatdato().format() + ". Vi har endret uføretrygden din fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har innvilga søknaden din om å få rettar som ung ufør som vi fekk " + pe.vedtaksdata_kravhode_kravmottatdato().format() + ". Vi har endra uføretrygda di frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf((yrkesskadegradFraVilkar.equalTo(uforegradFraVilkar) and pe.vedtaksdata_kravhode_kravgjelder().equalTo("sok_ys"))) {
                paragraph {
                    text(
                        bokmal { +"Vi har innvilget søknaden din om uføretrygd etter særbestemmelsene for yrkesskade eller yrkessykdom som vi mottok " + pe.vedtaksdata_kravhode_kravmottatdato().format() + ". Vi har kommet fram til at hele uførheten din skyldes en godkjent yrkesskade eller yrkessykdom, og uføretrygden din er endret fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har innvilga søknaden din om uføretrygd etter særreglane for yrkesskade eller yrkessjukdom som vi fekk " + pe.vedtaksdata_kravhode_kravmottatdato().format() + ". Vi har kome fram til at heile uførleiken din kjem av ein godkjend yrkesskade eller yrkessjukdom, og uføretrygda di er endra frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf((yrkesskadegradFraVilkar.lessThan(uforegradFraBeregning) and pe.vedtaksdata_kravhode_kravgjelder().equalTo("sok_ys"))) {
                paragraph {
                    text(
                        bokmal { +"Vi har innvilget søknaden din om uføretrygd etter særbestemmelsene for yrkesskade eller yrkessykdom som vi mottok " + pe.vedtaksdata_kravhode_kravmottatdato().format() + ". Vi har kommet fram til at " + yrkesskadegradFraBeregning.format() + " prosent av uførheten din skyldes en godkjent yrkesskade eller yrkessykdom, og uføretrygden din er endret fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Vi har innvilga søknaden din om uføretrygd etter særreglane for yrkesskade eller yrkessjukdom som vi fekk " + pe.vedtaksdata_kravhode_kravmottatdato().format() + ". Vi har kome fram til at " + yrkesskadegradFraBeregning.format() + " prosent av uførleiken din kjem av ein godkjend yrkesskade eller yrkessjukdom, og uføretrygda di er endra frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf(kravarsak.equalTo("endring_ifu")) {
                paragraph {
                    text(
                        bokmal { +"Vi har innvilget søknaden din om endring av bunnfradrag. " },
                        nynorsk { +"Vi har innvilga søknaden din om endring av botnfrådrag. " },
                    )
                    text(
                        bokmal { +"Det nye bunnfradraget ditt har økt til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + " fra " + onsketvirkningsdato.format() + "." },
                        nynorsk { +"Det nye botnfrådraget ditt har auka til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + " frå " + onsketvirkningsdato.format() + "." },
                    )
                }
            }

            showIf(gjenlevendetilleggInnvilget and kravarsak.isNotAnyOf("soknad_bt", "instopphold")) {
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

            showIf((kravarsak.equalTo("instopphold") and instoppholdanvendt and instoppholdtype.equalTo("reduksjon_hs"))) {
                paragraph {
                    text(
                        bokmal { +"Vi har endret uføretrygden din fra " + onsketvirkningsdato.format() + " fordi du ble innlagt på institusjon." },
                        nynorsk { +"Vi har endra uføretrygda di frå " + onsketvirkningsdato.format() + " fordi du ble innlagd på institusjon." },
                    )
                }
            }

            showIf((not(instoppholdanvendt) and instoppholdtype.equalTo("reduksjon_hs"))) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at du er innlagt på institusjon." },
                        nynorsk { +"Vi har fått opplysningar om at du er innlagd på institusjon." },
                    )

                    showIf((instoppholdtype.equalTo("reduksjon_hs") and not(instoppholdanvendt) and pe.ut_forsorgeransvar_ingen_er_false() and kravarsak.equalTo("instopphold") and barnetilleggFellesInnvilget and btFellesNetto0)) {
                        text(
                            bokmal { +" Fra og med måneden etter at du ble innlagt på institusjon vil du bli vurdert med sivilstand som enslig. Det betyr at barnetillegget kun vil bli beregnet ut fra den samlede inntekten din fra samme tidspunkt." },
                            nynorsk { +" Frå og med månaden etter at du blei innlagd på institusjon vil du bli vurdert med ein sivilstand som einsleg. Det betyr at barnetillegget berre blir berekna ut frå den samla inntekta di frå same tidspunkt." },
                        )
                    }
                }
            }

            showIf((kravarsak.equalTo("instopphold") and not(instoppholdanvendt) and instoppholdtype.equalTo("reduksjon_fo"))) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at du er under straffegjennomføring." },
                        nynorsk { +"Vi har fått opplysningar om at du er under straffegjennomføring." },
                    )
                    showIf((instoppholdtype.equalTo("reduksjon_fo") and not(instoppholdanvendt) and pe.ut_forsorgeransvar_ingen_er_false() and kravarsak.equalTo("instopphold") and barnetilleggInnvilget)) {
                        text(
                            bokmal { +" Fra og med måneden etter at du er under straffegjennomføring vil du bli vurdert med sivilstand som enslig. Det betyr at barnetillegget kun vil bli beregnet ut fra den samlede inntekten din fra samme tidspunkt." },
                            nynorsk { +" Frå og med månaden etter at du er under straffegjennomføringa vil du bli vurdert med ein sivilstand som einsleg. Det betyr at barnetillegget berre blir berekna ut frå den samla inntekta di frå same tidspunkt." },
                        )
                    }
                }
            }

            showIf((kravarsak.equalTo("instopphold") and instoppholdanvendt and instoppholdtype.equalTo("reduksjon_fo"))) {
                paragraph {
                    text(
                        bokmal { +"Vi har endret utbetalingen av uføretrygden din fra " + onsketvirkningsdato.format() + " fordi du er under straffegjennomføring." },
                        nynorsk { +"Vi har stansa utbetalinga av uføretrygda di frå " + onsketvirkningsdato.format() + " fordi du er under straffegjennomføring." },
                    )
                }
            }

            showIf((kravarsak.equalTo("instopphold") and instoppholdtype.equalTo(""))) {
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
                        bokmal { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd per måned før skatt." },
                        nynorsk { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd per månad før skatt." },
                    )
                }
            }

            showIf((barnetilleggInnvilget and not(ektefelletilleggInnvilget) and not(gjenlevendetilleggInnvilget) and utbetalingsgrad.equalTo(uforegradFraBeregning) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd og barnetillegg per måned før skatt." },
                        nynorsk { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd og barnetillegg per månad før skatt." },
                    )
                }
            }

            showIf((not(barnetilleggInnvilget) and gjenlevendetilleggInnvilget and not(ektefelletilleggInnvilget) and utbetalingsgrad.equalTo(uforegradFraBeregning) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd og gjenlevendetillegg per måned før skatt." },
                        nynorsk { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd og attlevandetillegg per månad før skatt." },
                    )
                }
            }

            showIf((barnetilleggInnvilget and gjenlevendetilleggInnvilget and not(ektefelletilleggInnvilget) and utbetalingsgrad.equalTo(uforegradFraBeregning) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd, barne- og gjenlevendetillegg per måned før skatt." },
                        nynorsk { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd, barne- og attlevandetillegg per månad før skatt." },
                    )
                }
            }

            showIf((ektefelletilleggInnvilget and not(gjenlevendetilleggInnvilget) and not(barnetilleggInnvilget) and utbetalingsgrad.equalTo(uforegradFraBeregning) and not(instoppholdanvendt) and pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_ektefelletillegg_etnetto().greaterThan(0))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd og ektefelletillegg per måned før skatt." },
                        nynorsk { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd og ektefelletillegg per månad før skatt." },
                    )
                }
            }

            showIf((ektefelletilleggInnvilget and pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_ektefelletillegg_etnetto().greaterThan(0) and ((barnetilleggSerkullInnvilget and btSerkullNetto.greaterThan(0)) or (barnetilleggFellesInnvilget and btFellesNetto.greaterThan(0))) and not(gjenlevendetilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd, barne- og ektefelletillegg per måned før skatt." },
                        nynorsk { +"Du får " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " i uføretrygd, barne- og ektefelletillegg per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and not(barnetilleggInnvilget) and not(gjenlevendetilleggInnvilget) and not(ektefelletilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and (barnetilleggInnvilget) and not(gjenlevendetilleggInnvilget) and not(ektefelletilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd og barnetillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd og barnetillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and not(barnetilleggInnvilget) and gjenlevendetilleggInnvilget and not(ektefelletilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd og gjenlevendetillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd og attlevandetillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and (not(barnetilleggSerkullInnvilget) or not(barnetilleggFellesInnvilget)) and not(gjenlevendetilleggInnvilget) and ektefelletilleggInnvilget and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd og ektefelletillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd og ektefelletillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per månad før skatt." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and (barnetilleggInnvilget) and gjenlevendetilleggInnvilget and not(ektefelletilleggInnvilget) and not(instoppholdanvendt))) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd, barne- og gjenlevendetillegg per måned før skatt. Fordi du har inntekt ved siden av uføretrygden, vil utbetalingen din bli redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per måned før skatt." },
                        nynorsk { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningufore_total().format() + " i uføretrygd, barne- og attlevandetillegg per månad før skatt. Fordi du har inntekt ved sida av uføretrygda, blir utbetalinga di redusert til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + " per månad før skatt." },
                    )
                }
            }

            showIf((instoppholdtype.equalTo("reduksjon_fo") and pe.ut_forsorgeransvar_ingen_er_true() and instoppholdanvendt)) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningsresultattilrevurderingtotalnetto().format() + " i uføretrygd, men den kommer ikke til utbetaling fordi du er under straffegjennomføring." },
                        nynorsk { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningsresultattilrevurderingtotalnetto().format() + " i uføretrygd, men ho blir ikkje betalt ut fordi du er under straffegjennomføring." },
                    )
                }
            }

            showIf((instoppholdtype.equalTo("reduksjon_hs") and instoppholdanvendt)) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningsresultattilrevurderingtotalnetto().format() + " i uføretrygd, men utbetalingen er redusert fordi du er innlagt på institusjon. I denne perioden vil du få utbetalt " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + "." },
                        nynorsk { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningsresultattilrevurderingtotalnetto().format() + " i uføretrygd, men utbetalinga er redusert fordi du er innlagd på institusjon. I denne perioden får du betalt ut " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + "." },
                    )
                }
            }

            showIf((instoppholdtype.equalTo("reduksjon_fo") and pe.ut_forsorgeransvar_ingen_er_false() and instoppholdanvendt)) {
                paragraph {
                    text(
                        bokmal { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningsresultattilrevurderingtotalnetto().format() + " i uføretrygd, men utbetalingen er redusert fordi du er under straffegjennomføring. I denne perioden vil du få utbetalt " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + "." },
                        nynorsk { +"Du har rett til å få " + pe.vedtaksdata_beregningsdata_beregningsresultattilrevurderingtotalnetto().format() + " i uføretrygd, men utbetalinga er redusert fordi du er under straffegjennomføring. I denne perioden får du betalt ut " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + "." },
                    )
                }
            }

            showIf((((pe.grunnlag_persongrunnlagsliste_personbostedsland()).equalTo("nor") or (pe.grunnlag_persongrunnlagsliste_personbostedsland()).equalTo("")) and endringIBelopUt)) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden blir utbetalt senest den 20. hver måned. Du får din første utbetaling med nytt beløp i " + fritekst("måned og år") + "." },
                        nynorsk { +"Uføretrygda blir utbetalt seinast den 20. i kvar månad. Du får den første utbetalinga di med nytt beløp i " + fritekst("måned og år") + "." },
                    )
                }
            }

            showIf(((pe.grunnlag_persongrunnlagsliste_personbostedsland()).notEqualTo("nor") and (pe.grunnlag_persongrunnlagsliste_personbostedsland()).notEqualTo(""))) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden blir utbetalt senest den 20. hver måned. Mottar du uføretrygden på en utenlandsk bankkonto kan utbetalingen bli forsinket. Du får din første utbetaling " + ifElse(endringIBelopUt, "med nytt beløp ", "") + "i " + fritekst("måned og år") + "." },
                        nynorsk { +"Uføretrygda blir utbetalt seinast den 20. i kvar månad. Får du uføretrygda på ein utanlandsk bankkonto, kan utbetalinga bli forseinka. Du får den første utbetalinga di " + ifElse(endringIBelopUt, "med nytt beløp ", "") + "i " + fritekst("måned og år") + "." },
                    )
                }
            }

            showIf((not(endringIBelopUt) and ((pe.grunnlag_persongrunnlagsliste_personbostedsland()).equalTo("nor") or (pe.grunnlag_persongrunnlagsliste_personbostedsland()).equalTo("")))) {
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
            showIf((mottarMinsteytelse and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {

                paragraph {
                    text(
                        bokmal { +"Du har uføretrygd med minsteytelse. Størrelsen på minsteytelsen er avhengig av sivilstanden din." },
                        nynorsk { +"Du har uføretrygd med minsteyting. Storleiken på minsteytinga er avhengig av sivilstanden din." },
                    )
                }
            }

            showIf(kravarsak.equalTo("sivilstandsendring")) {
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
                            bokmal { +"Vi har mottatt opplysninger om at sivilstanden din har blitt endret. Utbetalingen din endres derfor til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_minsteytelse_sats().format(3) + " ganger folketrygdens grunnbeløp." },
                            nynorsk { +"Vi har fått opplysningar om at sivilstanden din har blitt endra. Utbetalinga av uføretrygda di blir derfor endra til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_minsteytelse_sats().format(3) + " gonger grunnbeløpet i folketrygda." },
                        )
                    }
                }
                    //har gått fra minsteytelse til egenopptjent(beløpet ville ikke vært redusert hvis det tidligere var egenopptjent)
                    //dekker resten av mulige caser
                    .orShowIf(pe.vedtaksdata_beregningsdata_beregningufore_belopredusert() and pe.vedtaksdata_beregningsdata_beregning_beregningsivilstandanvendt().isOneOf("bormed 1-5", "bormed 3-2", "bormed ektefelle", "bormed registrert partner")) {
                        paragraph {
                            text(
                                bokmal { +"Vi har mottatt opplysninger om at du " + fritekst("sivilstandsendring") + ". Du har minsteytelse i uføretrygden din. Den endrede sivilstanden din medfører nå at du får uføretrygd på grunnlag av egen opptjening." },
                                nynorsk { +"Vi har fått opplysningar om at du " + fritekst("sivilstandsendring") + ". Du har minsteyting i uføretrygda di. Den endra sivilstanden din fører no til at du får uføretrygd på grunnlag av di eiga opptening." },
                            )
                        }
                    }

                showIf(pesysData.opphortGjenlevendetillegg and pe.vedtaksdata_beregningsdata_beregning_beregningsivilstandanvendt().isOneOf("bormed 1-5", "bormed 3-2", "bormed ektefelle", "bormed registrert partner")) {
                    paragraph {
                        text(
                            bokmal { +"Som en følge av din endrede sivilstand, opphører din rett til gjenlevendetillegg." },
                            nynorsk { +"Som følgje av den endra sivilstanden din, opphøyrer retten din til attlevandetillegg." },
                        )
                    }
                }
            }

            showIf((pe.vedtaksdata_kravhode_kravgjelder().equalTo("sok_uu") and (pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_vilkar_unguforresultat()).equalTo("oppfylt"))) {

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

            showIf(((yrkesskadegradFraVilkar).equalTo(uforegradFraBeregning) and pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_beregningsgrunnlagyrkesskadebest() and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {

                paragraph {
                    text(
                        bokmal { +"Du er innvilget uføretrygd etter regler for yrkesskade eller yrkessykdom. Vi har ut fra sakens opplysninger vurdert at hele din nedsatte inntektsevne skyldes den godkjente yrkesskaden eller yrkessykdommen." },
                        nynorsk { +"Du er innvilga uføretrygd etter reglar for yrkesskade eller yrkessjukdom. Vi har ut frå opplysningane i saka vurdert at heile den nedsette inntektsevna di kjem av den godkjende yrkesskaden eller yrkessjukdommen." },
                    )

                    showIf(not(pe.vedtaksbrev_vedtaksdata_kravhode_brukerkonvertertup())) {
                        text(
                            bokmal { +" Dette betyr at uføretrygden din vil bli beregnet etter særbestemmelser som gir deg en høyere uføretrygd." },
                            nynorsk { +" Dette betyr at uføretrygda di blir berekna etter særreglar, og gir deg ei høgare uføretrygd." },
                        )
                    }
                }
                // TODO: uniqueness her må kanskje justeres når det er fikset betingelse i relasjon til showIf under her.
                paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad_best") {
                    text(
                        bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + "." },
                        nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta di på dette tidspunktet er fastsett til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + "." },
                    )
                }

                showIf(((pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_vilkar_yrkesskaderesultat()).equalTo("oppfylt") and (pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ivsbegrunnelse()).equalTo("stdbegr_12_17_3_2"))) {
                    paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad_best_12_17_3_2") {
                        text(
                            bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + ". Vi har justert denne inntekten opp fordi den skal tilsvare inntekten du ville hatt som frisk på skadetidspunktet." },
                            nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta på dette tidspunktet er fastsett til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + ". Vi har justert denne inntekta opp fordi den skal svare til inntekta du ville hatt som frisk på skadetidspunktet." },
                        )
                    }
                }
            }

            showIf(((yrkesskadegradFraVilkar).equalTo(uforegradFraBeregning) and not(pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_beregningsgrunnlagyrkesskadebest()) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text(
                        bokmal { +"Du er innvilget uføretrygd etter regler for yrkesskade eller yrkessykdom. Vi har ut fra sakens opplysninger vurdert at hele din nedsatte inntektsevne skyldes den godkjente yrkesskaden eller yrkessykdommen." },
                        nynorsk { +"Du er innvilga uføretrygd etter reglar for yrkesskade eller yrkessjukdom. Vi har ut frå opplysningane i saka vurdert at heile den nedsette inntektsevna di kjem av den godkjende yrkesskaden eller yrkessjukdommen." },
                    )

                    showIf(not(pe.vedtaksbrev_vedtaksdata_kravhode_brukerkonvertertup())) {
                        text(
                            bokmal { +" Dette betyr at uføretrygden din vil bli beregnet etter særbestemmelser, dersom dette er til fordel for deg." },
                            nynorsk { +" Dette betyr at uføretrygda di blir berekna etter særreglar dersom dette er til fordel for deg." },
                        )
                    }
                }
                // TODO: uniqueness her må kanskje justeres når det er fikset betingelse i relasjon til showIf under her.
                paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad") {
                    text(
                        bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + "." },
                        nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta di på dette tidspunktet er fastsett til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + "." },
                    )
                }

                showIf(((pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_vilkar_yrkesskaderesultat()).equalTo("oppfylt") and (pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ivsbegrunnelse()).equalTo("stdbegr_12_17_3_2"))) {
                    paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad_12_17_3_2") {
                        text(
                            bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + ". Vi har justert denne inntekten opp fordi den skal tilsvare inntekten du ville hatt som frisk på skadetidspunktet." },
                            nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta på dette tidspunktet er fastsett til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + ". Vi har justert denne inntekta opp fordi den skal svare til inntekta du ville hatt som frisk på skadetidspunktet." },
                        )
                    }
                }

                showIf(not(pe.vedtaksbrev_vedtaksdata_kravhode_brukerkonvertertup())) {
                    paragraph(uniqueness = "yrkesskadegrad_eq_ufoeregrad") {
                        text(
                            bokmal { +"Inntekten din på skadetidspunktet er lavere enn beregningsgrunnlaget ditt, og uføretrygden din vil derfor ikke bli beregnet etter særbestemmelser for yrkesskade eller yrkessykdom." },
                            nynorsk { +"Inntekta di på skadetidspunktet er lågare enn berekningsgrunnlaget ditt, og uføretrygda di blir derfor ikkje berekna etter særreglar for yrkesskade eller yrkessjukdom." },
                        )
                    }
                }
            }

            showIf(((yrkesskadegradFraVilkar).lessThan(uforegradFraBeregning) and (yrkesskadegradFraVilkar).greaterThan(0) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text(
                        bokmal { +"Du er innvilget uføretrygd etter regler for yrkesskade eller yrkessykdom. Vi har ut fra sakens opplysninger vurdert om yrkesskaden eller yrkessykdommen din er årsak til uførheten din." },
                        nynorsk { +"Du er innvilga uføretrygd etter reglar for yrkesskade eller yrkessjukdom. Vi har ut frå opplysningane i saka vurdert om yrkesskaden eller yrkessjukdommen din er årsaka til uførleiken din." },
                    )
                }

                paragraph {
                    text(
                        bokmal { +"Vi har kommet fram til at " + yrkesskadegradFraBeregning.format() + " prosent av uførheten din skyldes godkjent yrkesskade eller yrkessykdom. " + fritekst("konkret begrunnelse") + "" },
                        nynorsk { +"Vi har kome fram til at " + yrkesskadegradFraBeregning.format() + " prosent av uførleiken din kjem av godkjend yrkesskade eller yrkessjukdom. " + fritekst("konkret begrunnelse") + "." },
                    )
                }

                showIf((pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_beregningsgrunnlagyrkesskadebest() and not(pe.vedtaksbrev_vedtaksdata_kravhode_brukerkonvertertup()))) {
                    paragraph {
                        text(
                            bokmal { +"Derfor vil denne delen av uføretrygden din bli beregnet etter særbestemmelser som gir deg en høyere uføretrygd." },
                            nynorsk { +"Derfor vil denne delen av uføretrygda di bli rekna ut etter særreglar som gjer deg ei høgare uføretrygd." },
                        )
                    }
                }
            }

            showIf(((yrkesskadegradFraVilkar).lessThan(uforegradFraBeregning) and (yrkesskadegradFraVilkar).greaterThan(0) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                showIf((not(pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_beregningsgrunnlagyrkesskadebest()) and not(pe.vedtaksbrev_vedtaksdata_kravhode_brukerkonvertertup()))) {
                    paragraph {
                        text(
                            bokmal { +"Denne delen av uføretrygden din vil bli beregnet etter særbestemmelser, dersom dette er til fordel for deg." },
                            nynorsk { +"Denne delen av uføretrygda di blir rekna ut etter særreglar dersom det er til fordel for deg." },
                        )
                    }
                }

                showIf(((pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_vilkar_yrkesskadebegrunnelse()).equalTo("stdbegr_12_17_3_1"))) {
                    paragraph(uniqueness = "12_17_3_1") {
                        text(
                            bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + "." },
                            nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta di på dette tidspunktet er fastsett til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + "." },
                        )
                    }
                }

                showIf(((pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_vilkar_yrkesskaderesultat()).equalTo("oppfylt") and (pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ivsbegrunnelse()).equalTo("stdbegr_12_17_3_2"))) {
                    paragraph(uniqueness = "12_17_3_2") {
                        text(
                            bokmal { +"Skadetidspunktet ditt har vi fastsatt til " + skadetidspunkt.format() + ". Din årlige inntekt på dette tidspunktet er fastsatt til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + ". Vi har justert denne inntekten opp fordi den skal tilsvare inntekten du ville hatt som frisk på skadetidspunktet." },
                            nynorsk { +"Skadetidspunktet ditt har vi fastsett til " + skadetidspunkt.format() + ". Den årlege inntekta på dette tidspunktet er fastsett til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_inntektvedskadetidspunktet().format() + ". Vi har justert denne inntekta opp fordi den skal svare til inntekta du ville hatt som frisk på skadetidspunktet." },
                        )
                    }
                }

                showIf((not(pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_ytelsesgrunnlag_beregningsgrunnlagyrkesskadebest()) and not(pe.vedtaksbrev_vedtaksdata_kravhode_brukerkonvertertup()))) {
                    paragraph(uniqueness = "yrkesskadegrad_lt_ufoeregrad") {
                        text(
                            bokmal { +"Inntekten din på skadetidspunktet er lavere enn beregningsgrunnlaget ditt, og uføretrygden din vil derfor ikke bli beregnet etter særbestemmelser for yrkesskade eller yrkessykdom." },
                            nynorsk { +"Inntekta di på skadetidspunktet er lågare enn berekningsgrunnlaget ditt, og uføretrygda di blir derfor ikkje berekna etter særreglar for yrkesskade eller yrkessjukdom." },
                        )
                    }
                }
            }

            showIf((kravarsak.equalTo("endring_ifu") and uforegradFraBeregning.greaterThan(0) and uforegradFraBeregning.lessThan(100) and (ifuBegrunnelse).equalTo("stdbegr_12_8_2_9"))) {
                showIf((kravarsak.equalTo("endring_ifu") and uforegradFraBeregning.greaterThan(0) and uforegradFraBeregning.lessThan(100) and (ifuBegrunnelse).equalTo("stdbegr_12_8_2_9"))) {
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

                showIf((barnetilleggInnvilget and pe.ut_virkningstidpunktstorreenn01012016())) {
                    paragraph {
                        text(
                            bokmal { +"Fordi inntekten din har økt, blir størrelsen på barnetillegget ditt endret." },
                            nynorsk { +"Fordi inntekta di har auka, blir storleiken på barnetillegget ditt endra." },
                        )
                    }
                }
            }

            showIf((gjenlevendetilleggInnvilget and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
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

                    showIf((mottarMinsteytelse or (gjenlevendetilleggInnvilget and pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_gjenlevendetillegg_gtnetto().greaterThan(0)))) {
                        text(
                            bokmal { +"Det betyr at uføretrygden din har økt. " },
                            nynorsk { +"Det betyr at uføretrygda di har auka. " },
                        )
                    }

                    showIf(pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_gjenlevendetillegg_nyttgjenlevendetillegg()) {
                        text(
                            bokmal { +"Tillegget er tidsbegrenset til fem år fra virkningstidspunktet. " },
                            nynorsk { +"Tillegget er tidsbegrensa til fem år frå verknadstidspunktet. " },
                        )
                    }
                }
            }

            showIf((gjenlevendetilleggInnvilget and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text(
                        bokmal { +"Avdøde må også ha vært medlem i folketrygden, eller mottatt pensjon fra folketrygden, de siste " + fritekst("tre/fem årene") + " før dødsfallet." },
                        nynorsk { +"Avdøde må også ha vore medlem i folketrygda, eller fått pensjon frå folketrygda, dei siste " + fritekst("tre/fem åra") + " før dødsfallet." },
                    )
                }
            }

            showIf((kravarsak.equalTo("sivilstandsendring") and pe.vedtaksdata_beregningsdata_beregning_beregningbenyttetsivilstand().equalTo("gift") and pesysData.opphortGjenlevendetillegg)) {
                paragraph {
                    text(
                        bokmal { +"Du er tidligere innvilget gjenlevendetillegg i uføretrygden din. Gjenlevendetillegget ditt opphører fra " + onsketvirkningsdato.format() + " fordi du har giftet deg." },
                        nynorsk { +"Du er tidlegare innvilga attlevandetillegg i uføretrygda di. Attlevandetillegget ditt tek slutt frå " + onsketvirkningsdato.format() + " fordi du har gifta deg." },
                    )
                }
            }

            showIf((kravarsak.equalTo("sivilstandsendring") and (pe.vedtaksdata_beregningsdata_beregning_beregningbrukersivilstand().equalTo("samboer1_5") or pe.vedtaksdata_beregningsdata_beregning_beregningbrukersivilstand().equalTo("samboer3_2") and pe.vedtaksdata_beregningsdata_beregning_beregningbrukersivilstand().notEqualTo("gift")) and pesysData.opphortGjenlevendetillegg)) {
                paragraph {
                    text(
                        bokmal { +"Du er tidligere innvilget gjenlevendetillegg i uføretrygden din. Gjenlevendetillegget ditt opphører fra " + onsketvirkningsdato.format() + " fordi du er i et samboerforhold, og dere har felles barn." },
                        nynorsk { +"Du er tidlegare innvilga attlevandetillegg i uføretrygda di. Attlevandetillegget ditt tek slutt frå " + onsketvirkningsdato.format() + " fordi du er i eit sambuarforhold og de har felles barn." },
                    )
                }
            }

            showIf(pesysData.opphortEktefelletillegg and kravarsak.isNotAnyOf("sivilstandsendring", "soknad_bt", "instopphold")) {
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

            showIf((kravarsak.equalTo("sivilstandsendring") and (pe.vedtaksdata_beregningsdata_beregning_beregningbenyttetsivilstand().equalTo("skil") or pe.vedtaksdata_beregningsdata_beregning_beregningbenyttetsivilstand().equalTo("skpa")) and pesysData.opphortEktefelletillegg)) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at du har blitt skilt. Vi har derfor opphørt ektefelletillegget." },
                        nynorsk { +"Vi har fått opplysningar om at du har blitt skilt. Vi har derfor stansa ektefelletillegget ditt." },
                    )
                }
            }

            showIf((kravarsak.equalTo("sivilstandsendring") and pe.vedtaksdata_beregningsdata_beregning_beregningbenyttetsivilstand().equalTo("enke") and pesysData.opphortEktefelletillegg)) {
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
                        showIf(kravarsak.equalTo("soknad_bt")) {
                            text(
                                bokmal { +"Du er innvilget barnetillegg fordi du forsørger barn." },
                                nynorsk { +"Du er innvilga barnetillegg fordi du forsørgjer barn." },
                            )
                        }
                    }
                }
            }

            showIf((not(barnetilleggFellesInnvilget) and barnetilleggSerkullInnvilget and (kravarsak.isOneOf("endret_inntekt", "barn_endret_inntekt", "annen_for_end_in", "begge_for_end_in")))) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at inntekten din er endret. Barnetillegget er derfor beregnet på nytt." },
                        nynorsk { +"Vi har fått opplysningar om at inntekta di er endra. Barnetillegg er derfor berekna på nytt." },
                    )
                }
            }

            showIf((barnetilleggFellesInnvilget and kravarsak.isOneOf("endret_inntekt", "barn_endret_inntekt", "annen_for_end_in", "begge_for_end_in", "eps_endret_inntekt"))) {
                paragraph {
                    text(
                        bokmal { +"Vi har mottatt opplysninger om at inntekten deres er endret. Barnetillegget er derfor beregnet på nytt." },
                        nynorsk { +"Vi har fått opplysningar om at inntekta dykkar er endra. Barnetillegg er derfor berekna på nytt." },
                    )
                }
            }

            showIf(kravarsak.equalTo("omgj_etter_klage")) {
                paragraph {
                    text(
                        bokmal { +"Søknaden din er innvilget etter klage og vi anser klagen som ferdig behandlet. Dersom du ønsker å opprettholde klagen, må du gi tilbakemelding til Nav innen 3 uker." },
                        nynorsk { +"Søknaden din er innvilga etter klage, og vi ser det slik at klaga er ferdig behandla. Dersom du ønskjer å halde fast på klaga, må du melde dette tilbake til Nav innan 3 veker." },
                    )
                }
            }

            showIf((instoppholdtype.equalTo("reduksjon_hs") and kravarsak.notEqualTo("instopphold"))) {
                title1 {
                    text(
                        bokmal { +"Utbetaling av uføretrygd for deg som er innlagt på institusjon" },
                        nynorsk { +"Utbetaling av uføretrygd når du er innlagd på institusjon" },
                    )
                }
            }

            showIf((instoppholdtype.equalTo("reduksjon_hs") and (instoppholdanvendt or pe.ut_forsorgeransvar_ingen_er_false() or fasteUtgifterInstopphold.notEqualTo(Kroner(0))))) {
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

            showIf((instoppholdtype.equalTo("reduksjon_hs") and (instoppholdanvendt or pe.ut_forsorgeransvar_ingen_er_false() or fasteUtgifterInstopphold.notEqualTo(Kroner(0))))) {
                paragraph {
                    text(
                        bokmal { +"Dersom du har faste og nødvendige utgifter til bolig, kan vi vurdere om uføretrygden din kan reduseres mindre. Du må sende inn dokumentasjon på dine utgifter til Nav. Forsørger du barn" + txtOgEllerEktefelle + " under innleggelsen på institusjonen, vil vi ikke redusere uføretrygden din." },
                        nynorsk { +"Dersom du har faste og nødvendige utgifter til bustad, vil vi vurdere en lågare reduksjon av uføretrygda di. Du må sende inn dokumentasjon på utgiftene dine til Nav. Viss du forsørgjer barn" + txtOgEllerEktefelle + " mens du er lagd inn på institusjonen, reduserer vi ikkje uføretrygda di." },
                    )
                }
            }

            showIf((not(instoppholdanvendt) and pe.ut_forsorgeransvar_ingen_er_true() and fasteUtgifterInstopphold.equalTo(0) and instoppholdtype.equalTo("reduksjon_hs"))) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden din er lavere enn 45 prosent av folketrygdens grunnbeløp. Du vil derfor ikke få redusert utbetaling av uføretrygden din når du er innlagt på institusjon." },
                        nynorsk { +"Uføretrygda di er lågare enn 45 prosent av grunnbeløpet i folketrygda. Du får derfor ikkje redusert utbetaling av uføretrygda di når du er innlagd på institusjon." },
                    )
                }
            }

            showIf((pe.ut_forsorgeransvar_ingen_er_false() and instoppholdtype.equalTo("reduksjon_hs") and fasteUtgifterInstopphold.equalTo(0))) {
                paragraph {
                    text(
                        bokmal { +"Du forsørger barn" + txtOgEllerEktefelle + " under oppholdet ditt i institusjon. Vi har derfor kommet fram til at utbetalingen din ikke skal reduseres." },
                        nynorsk { +"Du forsørgjer barn " + txtOgEllerEktefelle + " under opphaldet ditt på institusjon. Vi har derfor kome fram til at utbetalinga di derfor ikkje skal reduserast." },
                    )
                }
            }

            showIf((not(instoppholdanvendt) and fasteUtgifterInstopphold.notEqualTo(0) and instoppholdtype.equalTo("reduksjon_hs") and pe.ut_forsorgeransvar_ingen_er_true())) {
                paragraph {
                    text(
                        bokmal { +"Du har dokumentert at du har faste og nødvendige utgifter til bolig under oppholdet ditt på institusjon. Vi har derfor kommet fram til at utbetalingen din ikke skal reduseres." },
                        nynorsk { +"Du har dokumentert at du har faste og nødvendige utgifter til bustad under opphaldet ditt på institusjon. Vi har kome fram til at utbetalinga di derfor ikkje skal reduserast." },
                    )
                }
            }

            showIf((fasteUtgifterInstopphold.notEqualTo(0) and pe.ut_forsorgeransvar_ingen_er_false() and instoppholdtype.equalTo("reduksjon_hs"))) {
                paragraph {
                    text(
                        bokmal { +"Du har dokumentert at du har faste og nødvendige utgifter til bolig, og du forsørger barn" + txtOgEllerEktefelle + " under oppholdet ditt i institusjon. Vi har derfor kommet fram til at utbetalingen din ikke skal reduseres." },
                        nynorsk { +"Du har dokumentert at du har faste og nødvendige utgifter til bustad, og du forsørgjer barn" + txtOgEllerEktefelle + " under opphaldet ditt på institusjon. Vi har derfor kome fram til at utbetalinga di ikkje skal reduserast." },
                    )
                }
            }

            showIf((instoppholdanvendt and fasteUtgifterInstopphold.notEqualTo(0) and instoppholdtype.equalTo("reduksjon_hs"))) {
                paragraph {
                    text(
                        bokmal { +"Du har dokumentert at du har faste og nødvendige utgifter til bolig under oppholdet ditt på institusjon. Vi har derfor kommet fram til at utbetalingen din skal reduseres til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + "." },
                        nynorsk { +"Du har dokumentert at du har faste og nødvendige utgifter til bustad under opphaldet ditt på institusjon. Vi har kome fram til at utbetalinga di skal reduserast til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + "." },
                    )
                }
            }

            showIf((instoppholdanvendt and instoppholdtype.equalTo("reduksjon_hs") and fasteUtgifterInstopphold.equalTo(0) and pe.ut_forsorgeransvar_ingen_er_true())) {
                paragraph {
                    text(
                        bokmal { +"Du forsørger ikke barn" + txtOgEllerEktefelle + ", og det er ikke dokumentert at du har faste og nødvendige utgifter til bolig under oppholdet ditt på institusjon. Vi har derfor kommet fram til at uføretrygden din skal reduseres til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + "." },
                        nynorsk { +"Du forsørgjer ikkje barn " + txtOgEllerEktefelle + ", og det er ikkje dokumentert at du har faste og nødvendige utgifter til bustad under opphaldet ditt på institusjon. Vi har derfor kome fram til at uføretrygda di skal reduserast til " + pe.vedtaksdata_beregningsdata_beregningufore_totalnetto().format() + "." },
                    )
                }
            }

            showIf(instoppholdtype.equalTo("reduksjon_fo")) {
                showIf(kravarsak.notEqualTo("instopphold")) {
                    includePhrase(Ufoeretrygd.Straffegjennomfoering(
                        ektefelletilleggInnvilget = ektefelletilleggInnvilget,
                        gjenlevendetilleggInnvilget = gjenlevendetilleggInnvilget,
                        sisteForsorgeransvarErTrue = pe.ut_forsorgeransvar_siste_er_true(),
                        forsteForsorgeransvarErTrue = pe.vedtaksbrev_grunnlag_persongrunnlagsliste_instopphreduksjonsperiodeliste_instopphreduksjonsperiode_forsorgeransvar(),
                    ))
                }
            }

            showIf((kravarsak.equalTo("instopphold") and instoppholdtype.equalTo(""))) {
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
                showIf(kravarsak.notEqualTo("endring_ifu")) {
                    showIf(pesysData.pe.bunnfradragUnderInntektstak()) {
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
                    showIf(pesysData.pe.bunnfradragUnderInntektstak()) {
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

            showIf(((virkningstidspunktBegrunnelse).equalTo(""))) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden din er endret fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. " + fritekst("Konkret begrunnelse for fastsatt virkningstidspunkt") + "." },
                        nynorsk { +"Uføretrygda di er endra frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. " + fritekst("Konkret begrunnelse for fastsatt virkningstidspunkt") + "." },
                    )
                }
            }.orShowIf(((pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_vilkar_nedsattinntektsevneresultat()).equalTo("oppfylt") and (virkningstidspunktBegrunnelse).equalTo("stdbegr_22_12_1_1"))) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Fram til dette vil du få arbeidsavklaringspenger." },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Fram til dette kjem du til å få arbeidsavklaringspengar." },
                    )
                }
            }.orShowIf(((pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_vilkar_nedsattinntektsevneresultat()).equalTo("oppfylt") and (virkningstidspunktBegrunnelse).equalTo("stdbegr_22_12_1_2"))) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Arbeidsavklaringspengene utbetales fram til " + fritekst("dato for opphør") + " og uføretrygd utbetales for de gjenstående dagene i " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_mndvirkningstidpunkt().format() + "." },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Arbeidsavklaringspengane blir betalte ut fram til " + fritekst("Dato for opphør") + ", og uføretrygd blir betalt ut for dei dagane som er att i " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_mndvirkningstidpunkt().format() + "." },
                    )
                }
            }.orShowIf(((virkningstidspunktBegrunnelse).equalTo("stdbegr_22_12_1_3"))) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Du vil få sykepenger fram til " + fritekst("dato for opphør") + ". I denne måneden får du utbetalt den delen av sykepengene som overstiger uføretrygden." },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Du får sjukepengar fram til " + fritekst("Dato for opphør") + ". I denne månaden får du utbetalt den delen av sjukepengane som overstig uføretrygda." },
                    )
                }
            }.orShowIf(((virkningstidspunktBegrunnelse).equalTo("stdbegr_22_12_1_4"))) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. For å ha rett til uføretrygd må du ha fylt 18 år. Du får derfor uføretrygd fra måneden etter at du fyller 18 år." },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. For å ha rett til uføretrygd må du ha fylt 18 år. Du får derfor uføretrygd frå månaden etter at du fyljer 18 år." },
                    )
                }
            }.orShowIf(virkningbegrunnelseStdbegr_22_12_1_5) {
                paragraph {
                    text(
                        bokmal { +"Du har fått innvilget uføretrygd fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Ditt krav ble framsatt " + pesysData.kravFremsattDato.ifNull(pe.vedtaksdata_kravhode_kravmottatdato()).format() + ". Dersom vilkårene for rett til uføretrygd var oppfylt før dette, kan uføretrygden innvilges opptil tre måneder før denne datoen. " + fritekst("Fritekst") },
                        nynorsk { +"Du har fått innvilga uføretrygd frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Kravet ditt blei framsatt " + pesysData.kravFremsattDato.ifNull(pe.vedtaksdata_kravhode_kravmottatdato()).format() + ". Dersom vilkåra for rett til uføretrygd var oppfylte før dette, kan vi innvilge uføretrygd opptil tre månader før denne datoen. " + fritekst("Fritekst") },
                    )
                }
            }.orShowIf(((virkningstidspunktBegrunnelse).equalTo("stdbegr_22_12_1_12"))) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden din er endret fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Du vil derfor få ny utbetaling fra og med måneden etter den måneden vilkårene er oppfylt." },
                        nynorsk { +"Uføretrygda di er endra frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Du vil derfor få ny utbetaling frå og med månaden etter den månaden vilkåra er oppfylde." },
                    )
                }
            }.orShowIf(((virkningstidspunktBegrunnelse).equalTo("stdbegr_22_12_1_11"))) {
                paragraph {
                    text(
                        bokmal { +"Uføretrygden din er endret fra " + onsketvirkningsdato.format() + ". Dette kaller vi virkningstidspunktet. Du vil derfor få ny utbetaling fra og med måneden vilkårene er oppfylt. " },
                        nynorsk { +"Uføretrygda di er endra frå " + onsketvirkningsdato.format() + ". Dette kallar vi verknadstidspunktet. Du vil derfor få ny utbetaling frå og med månaden vilkåra er oppfylde." },
                    )
                }
            }.orShowIf(((virkningstidspunktBegrunnelse).equalTo("stdbegr_22_12_1_14"))) {
                paragraph {
                    text(
                        bokmal { +"Virkningstidspunkt for opphør er satt til måneden vilkårene ikke lenger er oppfylt." },
                        nynorsk { +"Verknadstidspunktet for stans er satt til månaden vilkåra ikkje lenger er oppfylde." },
                    )
                }
            }

            showIf((pe.vedtaksdata_kravhode_kravgjelder().notEqualTo("sok_ys"))) {
                showIf(((ieuBegrunnelse).notEqualTo("") or (ifuBegrunnelse).notEqualTo(""))) {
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

                showIf(((ifuBegrunnelse).equalTo("stdbegr_12_8_2_1") and (ieuBegrunnelse).notEqualTo("stdbegr_12_8_1_3"))) {
                    paragraph {
                        text(
                            bokmal { +"Inntekten din før du ble ufør er fastsatt til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". " + fritekst("begrunnelse for fastsatt IFU") + "." },
                            nynorsk { +"Inntekta di før du blei ufør er fastsett til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". " + fritekst("Begrunnelse for fastsatt IFU") + "." },
                        )
                        showIf(oifuMerEnnIfu) {
                            text(
                                bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                            )
                        }
                    }
                }

                showIf(((ifuBegrunnelse).equalTo("stdbegr_12_8_2_3") and (ieuBegrunnelse).notEqualTo("stdbegr_12_8_1_3"))) {
                    paragraph {
                        text(
                            bokmal { +"Du hadde begrenset yrkesaktivitet og inntekt før du ble ufør. Inntekten din før du ble ufør er fastsatt til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". Dette er for å garantere deg et minstenivå på inntekt før uførhet. Dette minstenivået skal tilsvare 3,3 ganger folketrygdens grunnbeløp." },
                            nynorsk { +"Du hadde avgrensa yrkesaktivitet og inntekt før du blei ufør. Inntekta di før du blei ufør, er fastsett til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". Dette er for å garantere deg eit minstenivå på inntekt før uførleik. Dette minstenivået skal svare til 3,3 gonger grunnbeløpet." },
                        )
                        showIf(oifuMerEnnIfu) {
                            text(
                                bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                            )
                        }
                    }
                }

                showIf(((ifuBegrunnelse).equalTo("stdbegr_12_8_2_5") and (ifuBegrunnelse).notEqualTo("stdbegr_12_8_1_3"))) {
                    paragraph {
                        text(
                            bokmal { +"Du hadde begrenset yrkesaktivitet og inntekt før du ble ufør. Inntekten din før du ble ufør er fastsatt til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". Dette er for å garantere deg et minstenivå på inntekt før uførhet. Dette minstenivået skal tilsvare 3,5 ganger folketrygdens grunnbeløp." },
                            nynorsk { +"Du hadde avgrensa yrkesaktivitet og inntekt før du blei ufør. Inntekta di før du blei ufør, er fastsett til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". Dette er for å garantere deg eit minstenivå på inntekt før uførleik. Dette minstenivået skal svare til 3,5 gonger grunnbeløpet." },
                        )
                        showIf(oifuMerEnnIfu) {
                            text(
                                bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                            )
                        }
                    }
                }

                showIf((((pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_vilkar_unguforresultat()).equalTo("oppfylt")) and ((ifuBegrunnelse).equalTo("stdbegr_12_8_2_4")) and ((ieuBegrunnelse).notEqualTo("stdbegr_12_8_1_3")))) {
                    paragraph {
                        text(
                            bokmal { +"Inntekten din før du ble ufør er fastsatt til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". Vi har innvilget deg rettighet som ung ufør, og inntekten din før du ble ufør skal derfor tilsvare minst 4,5 ganger grunnbeløpet." },
                            nynorsk { +"Inntekta di før du blei ufør, er fastsett til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". Vi har innvilga deg rettar som ung ufør, og inntekta di før du blei ufør skal derfor svare til minst 4,5 gonger grunnbeløpet." },
                        )
                        showIf(oifuMerEnnIfu) {
                            text(
                                bokmal { +" Oppjustert til virkningstidspunktet tilsvarer dette en inntekt på " + oifuKroner.format() + "." },
                                nynorsk { +" Oppjustert til verknadstidspunktet svarer dette til ei inntekt på " + oifuKroner.format() + "." },
                            )
                        }
                    }
                }

                showIf((((ifuBegrunnelse).notEqualTo("") or (ieuBegrunnelse).notEqualTo("")) and uforegradFraBeregning.equalTo(100) and (ieuInntekt).equalTo(0) and (ieuBegrunnelse).notEqualTo("stdbegr_12_8_1_3") and (ifuBegrunnelse).notEqualTo("stdbegr_12_8_2_2") and (ifuBegrunnelse).notEqualTo("stdbegr_12_8_2_9"))) {
                    paragraph {
                        text(
                            bokmal { +"Du har ikke inntekt i dag, og vi har derfor fastsatt uføregraden din til " + uforegradFraBeregning.format() + " prosent." },
                            nynorsk { +"Du har ikkje inntekt i dag, og vi har derfor fastsett uføregraden din til " + uforegradFraBeregning.format() + " prosent." },
                        )
                    }
                }

                showIf((((ifuBegrunnelse).notEqualTo("") or (ieuBegrunnelse).notEqualTo("")) and ((uforegradFraBeregning.greaterThan(0) and uforegradFraBeregning.lessThan(100)) or (uforegradFraBeregning.equalTo(100) and (ieuInntekt).greaterThan(0))) and (ieuBegrunnelse).notEqualTo("stdbegr_12_8_1_3") and (ifuBegrunnelse).notEqualTo("stdbegr_12_8_2_2") and (ifuBegrunnelse).notEqualTo("stdbegr_12_8_2_9"))) {
                    paragraph {
                        text(
                            bokmal { +"Du har en inntekt på " + ieuInntekt.format() + ", og vi har derfor fastsatt uføregraden din til " + uforegradFraBeregning.format() + " prosent." },
                            nynorsk { +"Du har ei inntekt på " + ieuInntekt.format() + ", og vi har derfor fastsett uføregraden din til " + uforegradFraBeregning.format() + " prosent." },
                        )
                    }
                }

                showIf(((ifuBegrunnelse).equalTo("stdbegr_12_8_2_9") or (ifuBegrunnelse).equalTo("stdbegr_12_8_2_2"))) {
                    paragraph {
                        text(
                            bokmal { +"Vi har fastsatt inntekten din før du ble ufør til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". Inntekten din før du ble ufør er fastsatt ut fra stillingsandelen din, og forventet inntekt på " + ieuInntekt.format() + ". Inntekten din etter at du ble ufør er derfor fastsatt til " + ieuInntekt.format() + " og uføregraden din blir " + uforegradFraBeregning.format() + " prosent." },
                            nynorsk { +"Vi har fastsett inntekta di før du blei ufør til " + pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_ifuinntekt().format() + ". Inntekta di før du blei ufør, er fastsett ut frå stillingsdelen din og forventa inntekt på " + ieuInntekt.format() + ". Inntekta di etter at du blei ufør, er derfor fastsett til " + ieuInntekt.format() + ", og uføregraden din blir " + uforegradFraBeregning.format() + " prosent." },
                        )
                    }
                }
            }

            showIf((uforegradFraBeregning.equalTo(100) and utbetalingsgrad.equalTo(100) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                title1 {
                    text(
                        bokmal { +"Skal du kombinere uføretrygd og inntekt?" },
                        nynorsk { +"Skal du kombinere uføretrygd og inntekt?" },
                    )
                }
            }

            showIf((((uforegradFraBeregning.lessThan(100) and uforegradFraBeregning.greaterThan(0)) or (utbetalingsgrad.lessThan(uforegradFraBeregning))) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                title1 {
                    text(
                        bokmal { +"For deg som kombinerer uføretrygd og inntekt" },
                        nynorsk { +"For deg som kombinerer uføretrygd og inntekt" },
                    )
                }
            }

            showIf((utbetalingsgrad.equalTo(uforegradFraBeregning) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text(
                        bokmal { +"Du har mulighet til å ha inntekt ved siden av uføretrygden din. Det lønner seg å jobbe, fordi inntekt og uføretrygd alltid vil være høyere enn uføretrygd alene." },
                        nynorsk { +"Det er mogleg for deg å ha inntekt ved sida av uføretrygda di. Det lønner seg å jobbe fordi inntekt og uføretrygd alltid vil vere høgare enn uføretrygd åleine." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text(
                        bokmal { +"Utbetalingen av uføretrygden din er redusert fordi du har inntekt utover bunnfradraget. Det lønner seg likevel å jobbe, fordi inntekt og uføretrygd alltid vil være høyere enn uføretrygd alene." },
                        nynorsk { +"Utbetalinga av uføretrygda di er redusert fordi du har inntekt utover botnfrådraget. Det lønner seg å jobbe, fordi inntekt og uføretrygd alltid er høgare enn uføretrygd åleine." },
                    )
                }
            }
            showIf(kravarsak.isNotAnyOf("soknad_bt", "instopphold")) {
                ifNotNull(pe.vedtaksdata_beregningsdata_beregningufore_beregningvirkningdatofom()) { beregningVirkFom ->//ser ingen grunn til at denne skal være null
                    showIf(pesysData.vedtaksinfo.vedtakFattetDatoEllerIdag.year.lessThan(beregningVirkFom.year)) {
                        paragraph {
                            text(
                                bokmal { +"Tallene under gjelder for " + beregningVirkFom.year.format() },
                                nynorsk { +"Tallene under gjeld for " + beregningVirkFom.year.format() },
                                FontType.BOLD
                            )
                        }
                    }
                }
            }

            showIf((uforegradFraBeregning.equalTo(100) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                showIf(!pesysData.harVTA and ieuInntekt.equalTo(0)) {
                    paragraph {
                        text(
                            bokmal { +"Du kan tjene " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + " uten at uføretrygden din blir redusert. Dette er bunnfradraget ditt. " },
                            nynorsk { +"Du kan tene " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + " utan at uføretrygda di blir redusert. Dette er botnfrådraget ditt. " },
                        )
                    }
                }
            }

            showIf((pesysData.harVTA and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text(
                        bokmal { +"Du kan ha en årlig inntekt på folketrygdens grunnbeløp fordi du er i varig tilrettelagt arbeid, uten at uføretrygden din blir redusert. I dag er dette " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + ". Dette er bunnfradraget ditt." },
                        nynorsk { +"Du kan ha ei årleg inntekt på grunnbeløpet i folketrygda mens du er i varig tilrettelagt arbeid utan at uføretrygda di blir redusert. I dag er dette " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + ". Dette er botnfrådraget ditt." },
                    )
                }
            }

            showIf((!pesysData.harVTA and (uforegradFraBeregning.lessThan(100) and uforegradFraBeregning.greaterThan(0)) or ((ieuInntekt).greaterThan(0) and uforegradFraBeregning.equalTo(100)) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text(
                        bokmal { +"Vi har lagt til grunn at du framover skal ha en inntekt på " + storstAvOieuOgForventetInntekt.format() + " per år. Du kan tjene " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + " uten at uføretrygden din blir redusert. Dette er bunnfradraget ditt. " },
                        nynorsk { +"Vi har lagt til grunn at du framover skal ha ei inntekt på " + storstAvOieuOgForventetInntekt.format() + " per år. Du kan tene " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + " utan at uføretrygda di blir redusert. Dette er botnfrådraget ditt. " },
                    )
                }
            }

            showIf((kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text(
                        bokmal { +"Vi bruker en fastsatt prosentandel når vi justerer uføretrygden din ut fra inntekt. Denne prosentandelen kaller vi reduksjonsprosent. " },
                        nynorsk { +"Vi bruker ein fastsett prosentdel når vi justerer uføretrygda di ut frå inntekt. Denne prosentdelen kallar vi reduksjonsprosent. " },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Reduksjonsprosenten din er " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_kompensasjonsgrad().format() + " prosent. Vi justerer uføretrygden din bare ut fra den delen av inntekten som er høyere enn " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + ". Det betyr at vi trekker fra et beløp som tilsvarer " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_kompensasjonsgrad().format() + " prosent av inntekten din over " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + ". " },
                        nynorsk { +"Reduksjonsprosenten din er " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_kompensasjonsgrad().format() + " prosent. Vi justerer uføretrygda di berre ut frå den delen av inntekta som er høgare enn " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + ". Det betyr at vi trekkjer frå eit beløp som svarer til " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_kompensasjonsgrad().format() + " prosent av inntekta di over " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag().format() + ". " },
                    )
                    showIf((utbetalingsgrad.lessThan(uforegradFraBeregning))) {
                        showIf(pe.ut_nettoakk_pluss_nettorestar().greaterThan(0)) {
                            text(
                                bokmal { +"Ut fra den årlige inntekten din vil uføretrygden utgjøre " + pe.ut_nettoakk_pluss_nettorestar().format() + "." },
                                nynorsk { +"På bakgrunn av den innmelde inntekta di utgjer uføretrygda di " + pe.ut_nettoakk_pluss_nettorestar().format() + "." },
                            )

                            showIf((not(FUNKSJON_FF_CheckIfFirstDayAndMonthOfYear(pe.vedtaksdata_virkningfom())))) {
                                ifNotNull(pe.vedtaksdata_beregningsdata_beregningufore_beregningvirkningdatofom()) { beregningVirkFom ->//ser ingen grunn til at denne skal være null
                                    showIf(pesysData.vedtaksinfo.vedtakFattetDatoEllerIdag.year.equalTo(beregningVirkFom.year)) {
                                        text(
                                            bokmal { +" Hittil i år har du fått utbetalt " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_nettoakk().format() + "." },
                                            nynorsk { +" Hittil i år har du fått utbetalt " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_nettoakk().format() + "." },
                                        )
                                    }
                                }
                            }
                            text(
                                bokmal { +" Du har derfor rett til en utbetaling av uføretrygd på " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_netto().format() + " per måned." },
                                nynorsk { +" Du har derfor rett til ei utbetaling av uføretrygd på " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_netto().format() + " per månad." },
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

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and pe.vedtaksdata_beregningsdata_beregningufore_belopredusert() and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text (
                        bokmal { + "Vi har derfor redusert utbetalingen av uføretrygden din." },
                        nynorsk { + "Vi har derfor redusert utbetaling av uføretrygda di." },
                    )
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and pe.vedtaksdata_beregningsdata_beregningufore_belopokt() and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text (
                        bokmal { + "Vi har derfor økt utbetalingen av uføretrygden din." },
                        nynorsk { + "Vi har derfor auka utbetaling av uføretrygda di." },
                    )
                }
            }

            showIf((kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                paragraph {
                    text(
                        bokmal { +"Blir uføretrygden din redusert på grunn av inntekt beholder du likevel uføregraden din på " + pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_uforegrad().format() + " prosent. Du får utbetalt hele uføretrygden igjen dersom du tjener mindre enn bunnfradraget ditt." },
                        nynorsk { +"Blir uføretrygda di redusert på grunn av inntekt beheld du likevel uføregraden din på " + pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_uforegrad().format() + " prosent. Du får utbetalt heile uføretrygda att dersom du tener mindre enn botnfrådraget ditt." },
                    )
                }
            }

            showIf((utbetalingsgrad.equalTo(uforegradFraBeregning) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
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

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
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
                showIf(pesysData.pe.bunnfradragUnderInntektstak()) {
                    paragraph {
                        text(
                            bokmal { +"Vi gjør oppmerksom på at det ikke utbetales uføretrygd når inntekten din utgjør mer enn 80 prosent av inntekten du hadde før du ble ufør, det vil si " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_inntektstak().format() + " per år. Inntekten er justert opp til dagens verdi." },
                            nynorsk { +"Vi gjer merksam på at det ikkje blir utbetalt uføretrygd når inntekta di utgjer meir enn 80 prosent av inntekta du hadde før du blei ufør, det vil seie " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_inntektstak().format() + " per år. Inntekta er justert opp til dagens verdi." },
                        )
                    }
                }.orShow {
                    includePhrase(BegrensetFribelopTekst(pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_uforetrygdordiner_avkortningsinformasjon_bunnfradrag()))
                }
            }

            showIf((utbetalingsgrad.lessThan(uforegradFraBeregning) and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                val harBarnetillegg =
                    pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbinnvilget() or
                            pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbinnvilget()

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

            showIf((barnetilleggInnvilget and pe.vedtaksdata_kravhode_sokerbt())) {
                title1 {
                    text(
                        bokmal { +"Slik påvirker inntekt barnetillegget ditt " },
                        nynorsk { +"Slik verkar inntekt inn på barnetillegget ditt" },
                    )
                }
            }

            //IF(  (PE_Vedtaksdata_BeregningsData_Beregning_BeregningYtelseKomp_BarnetilleggSerkull_BTSBinnvilget = true  OR PE_Vedtaksdata_BeregningsData_Beregning_BeregningYtelseKomp_BarnetilleggFelles_BTFBinnvilget = true) AND PE_Vedtaksdata_Kravhode_SokerBT = true AND ((PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggFellesYK_BelopGammelBTFB <> PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggFellesYK_BelopNyBTFB) OR (PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggSerkullYK_BelopGammelBTSB <> PE_Vedtaksdata_BeregningsData_BeregningUfore_Belopsendring_BarnetilleggSerkullYK_BelopNyBTSB)) AND PE_Vedtaksdata_Kravhode_KravArsakType <> "soknad_bt" AND PE_Vedtaksdata_Kravhode_KravArsakType <> "soknad_bt" AND PE_Vedtaksbrev_Vedtaksdata_BeregningsData_BeregningUfore_Reduksjonsgrunnlag_SumBruttoForReduksjonBT > PE_Vedtaksbrev_Vedtaksdata_BeregningsData_BeregningUfore_Reduksjonsgrunnlag_SumBruttoEtterReduksjonBT AND PE_Vedtaksbrev_Vedtaksdata_BeregningsData_BeregningUfore_Reduksjonsgrunnlag_SumBruttoEtterReduksjonBT <> 0 ) THEN      INCLUDE ENDIF
            showIf(
                (barnetilleggInnvilget and pe.vedtaksdata_kravhode_sokerbt() and ((pe.vedtaksdata_beregningsdata_beregningufore_belopsendring_barnetilleggfellesyk_belopgammelbtfb().notEqualTo(pe.vedtaksdata_beregningsdata_beregningufore_belopsendring_barnetilleggfellesyk_belopnybtfb())) or (pe.vedtaksdata_beregningsdata_beregningufore_belopsendring_barnetilleggserkullyk_belopgammelbtsb().notEqualTo(pe.vedtaksdata_beregningsdata_beregningufore_belopsendring_barnetilleggserkullyk_belopnybtsb()))) and kravarsak.notEqualTo("soknad_bt") and pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_reduksjonsgrunnlag_sumbruttoforreduksjonbt()
                    .greaterThan(pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_reduksjonsgrunnlag_sumbruttoetterreduksjonbt()) and pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_reduksjonsgrunnlag_sumbruttoetterreduksjonbt().notEqualTo(0))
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
                    (pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_reduksjonsgrunnlag_sumbruttoforreduksjonbt().greaterThan(0)
                            and pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_reduksjonsgrunnlag_sumbruttoetterreduksjonbt().equalTo(0))
                )
            ) {

                includePhrase(
                    Barnetillegg.InntektensBetydningForBarnetillegg(
                        harSaerkullstillegg = barnetilleggSerkullInnvilget,
                        harFellesbarnstillegg = barnetilleggFellesInnvilget,
                        nettoSaerkullstillegg = pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbnetto(),
                        nettoFellesbarnstillegg = pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbnetto(),
                        visAtEpsInntektIkkePaavirkerTillegget = pe.vedtaksdata_beregningsdata_beregning_beregningsivilstandanvendt()
                            .isNotAnyOf("enslig", "enslig separert"),
                        fellesbarnOmtale = pe.ut_barnet_barna_felles(),
                        epsBokmal = pe.sivilstand_ektefelle_partner_samboer_bormed_ut(),
                        epsNynorsk = pe.sivilstand_ektefelle_partner_samboer_bormed_ut_nn_entall(),
                    )
                )

                showIf(barnetilleggInnvilget) {
                    paragraph {
                        text(
                            bokmal { +"Endringer i inntekten din " },
                            nynorsk { +"Endringar i inntekta di " },
                        )

                        showIf(barnetilleggFellesInnvilget) {
                            text(
                                bokmal { +"og til din " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut() + " " },
                                nynorsk { +"og til " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut_nn_entall() + " din " },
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
                        showIf(barnetilleggFellesInnvilget) {
                            text(
                                bokmal { +" Din " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut() + "s inntekt består av inntekt de " + fritekst("antall mnd") + " gjenstående månedene av året, fratrukket " + fritekst("antall mnd") + "/12 av folketrygdens grunnbeløp. Folketrygdens grunnbeløp er for tiden " + grunnbelop.format() + "." },
                                nynorsk { +" Inntekta til " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut_nn_entall() + " din består av inntekt de " + fritekst("antall mnd") + " gjenstående månedene av året, fratrukket " + fritekst("antall mnd") + "/12 av grunnbeløpet i folketrygda. Grunnbeløpet i folketrygda er for tida " + grunnbelop.format() + "." }
                            )
                        }
                        showIf(barnetilleggFellesInnvilget and barnetilleggSerkullInnvilget) {
                            text(
                                bokmal { +" Barnetillegget for barn som ikke bor med begge foreldre er kun beregnet utfra din inntekt." },
                                nynorsk { +" Barnetillegget for barn som ikkje bur med begge foreldre er kun berekna utfra inntekta di." },
                            )
                        }
                    }
                }

                showIf(barnetilleggFellesInnvilget) {
                    paragraph {
                        text(
                            bokmal { +"Inntekten din er " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_btfbbrukersinntekttilavkortning().format() + " og inntekten til din " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut() + " er " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_btfbinntektannenforelder().format() + ". " },
                            nynorsk { +"Inntekta di er " + pe.vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_btfbbrukersinntekttilavkortning().format() + ", og inntekta til " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut_nn_entall() + " din er " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_btfbinntektannenforelder().format() + ". " },
                        )

                        showIf((pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_btfbbelopfratrukketannenforeldersinntekt().greaterThan(0))) {
                            text(
                                bokmal { +"Folketrygdens grunnbeløp på inntil " + grunnbelop.format() + " er holdt utenfor inntekten til din " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut() + ". " },
                                nynorsk { +"Grunnbeløpet i folketrygda på inntil " + grunnbelop.format() + " er halde utanfor inntekta til " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut_nn_entall() + " din. " }
                            )
                        }

                        showIf(((not(barnetilleggSerkullInnvilget) and btFellesJusteringsbelopPerAr0 and not(btFellesNetto0)))) {
                            text(
                                bokmal { +"Til sammen er inntektene " + pe.ut_btfb_inntekt_hoyere_lavere() + " enn fribeløpet ditt på " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbfribelop().format() + ". Barnetillegget ditt er derfor " },
                                nynorsk { +"Til saman er inntektene " + pe.ut_btfb_inntekt_hoyere_lavere() + " enn fribeløpet ditt på " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbfribelop().format() + ". Barnetillegget ditt er derfor " },
                            )
                        }

                        showIf(((not(barnetilleggSerkullInnvilget) and btFellesJusteringsbelopPerAr0 and not(btFellesNetto0) and btFellesFradrag0))) {
                            text(
                                bokmal { +"ikke " },
                                nynorsk { +"ikkje " },
                            )
                        }

                        showIf(((not(barnetilleggSerkullInnvilget) and btFellesJusteringsbelopPerAr0 and not(btFellesNetto0)))) {
                            text(
                                bokmal { +"redusert. " },
                                nynorsk { +"redusert. " },
                            )
                        }

                        showIf(((btFellesJusteringsbelopPerAr.notEqualTo(0) and not(barnetilleggSerkullInnvilget)))) {
                            text(
                                bokmal { +"Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget. " },
                                nynorsk { +"Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget. " },
                            )
                        }

                        showIf(((btFellesJusteringsbelopPerAr.notEqualTo(0) and not(barnetilleggSerkullInnvilget) and btFellesNetto0))) {
                            text(
                                bokmal { +"Du har allerede fått utbetalt det du har rett til i år, og får derfor ikke utbetalt barnetillegg for resten av året. " },
                                nynorsk { +"Du har allereie fått utbetalt det du har rett til i år, og får derfor ikkje utbetalt barnetillegg for resten av året. " },
                            )
                        }
                    }
                }

                showIf((barnetilleggSerkullInnvilget and not(barnetilleggFellesInnvilget))) {
                    paragraph {
                        showIf(((btSerkullNetto.greaterThan(0) and btSerkullJusteringsbelopPerAr0 and pe.ut_btsbinnvilget_ikke_btfbinnvilget()))) {
                            text(
                                bokmal { +"Inntekten din på " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbinntektbruktiavkortning().format() + " er " + pe.ut_btsb_inntekt_hoyere_lavere() + " enn fribeløpet ditt på " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbfribelop().format() + ". Barnetillegget ditt er derfor " },
                                nynorsk { +"Inntekta di på " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbinntektbruktiavkortning().format() + " er " + pe.ut_btsb_inntekt_hoyere_lavere() + " enn fribeløpet ditt på " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbfribelop().format() + ". Barnetillegget ditt er derfor " },
                            )
                        }

                        showIf(((btSerkullNetto.greaterThan(0) and btSerkullJusteringsbelopPerAr0 and pe.ut_btsbinnvilget_ikke_btfbinnvilget() and pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbinntektbruktiavkortning().lessThanOrEqual(pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbfribelop())))) {
                            text(
                                bokmal { +"ikke " },
                                nynorsk { +"ikkje " },
                            )
                        }

                        showIf(((btSerkullNetto.greaterThan(0) and btSerkullJusteringsbelopPerAr0 and pe.ut_btsbinnvilget_ikke_btfbinnvilget()))) {
                            text(
                                bokmal { +"redusert ut fra inntekt. " },
                                nynorsk { +"redusert ut frå inntekt. " },
                            )
                        }

                        showIf(((btSerkullNetto0 and btSerkullJusteringsbelopPerAr0 and pe.ut_btsbinnvilget_ikke_btfbinnvilget()))) {
                            text(
                                bokmal { +"Inntekten din er " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbinntektbruktiavkortning().format() + ". " },
                                nynorsk { +"Inntekta di er " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbinntektbruktiavkortning().format() + ". " },
                            )
                        }

                        showIf(((pe.ut_btsbinnvilget_og_justbeloppa()))) {
                            text(
                                bokmal { +"Inntekten din er " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbinntektbruktiavkortning().format() + ". Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget. " },
                                nynorsk { +"Inntekta di er " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbinntektbruktiavkortning().format() + ". Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget. " },
                            )

                            showIf((btSerkullNetto0)) {
                                text(
                                    bokmal { +"Du har allerede fått utbetalt det du har rett til i år, og får derfor ikke utbetalt barnetillegg for resten av året." },
                                    nynorsk { +"Du har allereie fått utbetalt det du har rett til i år, og får derfor ikkje utbetalt barnetillegg for resten av året." },
                                )
                            }
                        }
                    }
                }

                showIf((pe.ut_tbu1286_del1() or pe.ut_tbu1286_del2() or pe.ut_tbu1286_del3())) {
                    paragraph {

                        showIf((pe.ut_tbu1286_del1() and btSerkullNetto.notEqualTo(0) and btSerkullJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"Inntekten din er " + pe.ut_btsb_inntekt_hoyere_lavere() + " enn " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbfribelop().format() + ", som er fribeløpet for barnetillegget til " + pe.ut_barnet_barna_serkull() + " som ikke bor sammen med begge foreldrene. " },
                                nynorsk { +"Inntekta di er " + pe.ut_btsb_inntekt_hoyere_lavere() + " enn " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbfribelop().format() + ", som er fribeløpet for barnetillegget til " + pe.ut_barnet_barna_serkull() + " som ikkje bur saman med begge foreldra. " },
                            )
                        }

                        showIf((pe.ut_tbu1286_del1() and btSerkullNetto.notEqualTo(0) and ((btSerkullFradrag.greaterThan(0) and btFellesFradrag0) or (btSerkullFradrag0 and btFellesFradrag.greaterThan(0))) and btSerkullJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"Dette barnetillegget er derfor " + pe.ut_ikke() + "redusert ut fra inntekt. " },
                                nynorsk { +"Dette barnetillegget er derfor " + pe.ut_ikke() + "redusert ut frå inntekt. " },
                            )
                        }

                        showIf((pe.ut_tbu1286_del1() and not(btFellesNetto0) and btFellesJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"Til sammen er " },
                                nynorsk { +"Til saman er " },
                            )
                        }

                        showIf((pe.ut_tbu1286_del1() and not(btFellesNetto0) and ((btSerkullFradrag0 and btFellesFradrag0) or (btSerkullFradrag.greaterThan(0) and btFellesFradrag.greaterThan(0))) and btFellesJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"også " },
                                nynorsk { +"også " },
                            )
                        }

                        showIf((pe.ut_tbu1286_del1() and not(btFellesNetto0) and btFellesJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"inntektene til deg og din " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut() + " " + pe.ut_btfb_inntekt_hoyere_lavere() + " enn " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbfribelop().format() + ", som er fribeløpet for barnetillegget til " + pe.ut_barnet_barna_felles() + " som bor med begge sine foreldre. " },
                                nynorsk { +"inntektene til deg og " + pe.sivilstand_ektefelle_partner_samboer_bormed_ut_nn_entall() + " din " + pe.ut_btfb_inntekt_hoyere_lavere() + " enn " + pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbfribelop().format() + ", som er fribeløpet for barnetillegget til " + pe.ut_barnet_barna_felles() + " som bur saman med begge foreldra sine. " },
                            )
                        }

                        showIf((pe.ut_tbu1286_del1() and ((btSerkullFradrag.greaterThan(0) and btFellesFradrag0) or (btSerkullFradrag0 and btFellesFradrag.greaterThan(0))) and not(btFellesNetto0) and btFellesJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"Dette barnetillegget er derfor " },
                                nynorsk { +"Dette barnetillegget er derfor " },
                            )
                        }

                        showIf((pe.ut_tbu1286_del1() and btFellesNetto.equalTo(pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbbrutto()) and ((btSerkullFradrag.greaterThan(0) and btFellesFradrag0) or (btSerkullFradrag0 and btFellesFradrag.greaterThan(0))) and not(btFellesNetto0) and btFellesJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"ikke " },
                                nynorsk { +"ikkje " },
                            )
                        }

                        showIf((pe.ut_tbu1286_del1() and ((btSerkullFradrag.greaterThan(0) and btFellesFradrag0) or (btSerkullFradrag0 and btFellesFradrag.greaterThan(0))) and not(btFellesNetto0) and btFellesJusteringsbelopPerAr0)) {
                            text(
                                bokmal { +"redusert ut fra inntekt. " },
                                nynorsk { +"redusert ut frå inntekt. " },
                            )
                        }

                        showIf(
                            (pe.ut_tbu1286_del1() and not(btFellesNetto0) and btSerkullNetto.notEqualTo(0) and ((btSerkullFradrag0 and btFellesFradrag0) or (btSerkullFradrag.greaterThan(0) and btFellesFradrag.greaterThan(0))) and btSerkullJusteringsbelopPerAr
                                .equalTo(0) and btFellesJusteringsbelopPerAr0)
                        ) {
                            text(
                                bokmal { +"Barnetilleggene er derfor" },
                                nynorsk { +"Desse barnetillegga er derfor" },
                            )
                        }

                        showIf(
                            (pe.ut_tbu1286_del1() and (btFellesNetto.equalTo(pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggfelles_btfbbrutto()) and btSerkullNetto.equalTo(pe.vedtaksdata_beregningsdata_beregning_beregningytelsekomp_barnetilleggserkull_btsbbrutto())) and (not(btFellesNetto0) and btSerkullNetto.notEqualTo(0)) and ((btSerkullFradrag0 and btFellesFradrag
                                .equalTo(0)) or (btSerkullFradrag.greaterThan(0) and btFellesFradrag.greaterThan(0))) and btSerkullJusteringsbelopPerAr0 and btFellesJusteringsbelopPerAr0)
                        ) {
                            text(
                                bokmal { +" ikke" },
                                nynorsk { +" ikkje" },
                            )
                        }

                        showIf(
                            (pe.ut_tbu1286_del1() and not(btFellesNetto0) and btSerkullNetto.notEqualTo(0) and ((btSerkullFradrag0 and btFellesFradrag0) or (btSerkullFradrag.greaterThan(0) and btFellesFradrag.greaterThan(0))) and btSerkullJusteringsbelopPerAr
                                .equalTo(0) and btFellesJusteringsbelopPerAr0)
                        ) {
                            text(
                                bokmal { +" redusert ut fra inntekt. " },
                                nynorsk { +" redusert ut frå inntekt. " },
                            )
                        }

                        showIf(((pe.ut_tbu1286_del2()))) {
                            text(
                                bokmal { +"Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget for " + pe.ut_barnet_barna_felles() + " som bor med begge sine foreldre. " },
                                nynorsk { +"Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget for " + pe.ut_barnet_barna_felles() + " som bur saman med begge foreldra sine. " },
                            )
                        }

                        showIf(((pe.ut_tbu1286_del2() and btFellesNetto0))) {
                            text(
                                bokmal { +"Du har allerede fått utbetalt det du har rett til i år, og får derfor ikke utbetalt barnetillegg for resten av året. " },
                                nynorsk { +"Du har allereie fått utbetalt det du har rett til i år, og får derfor ikkje utbetalt barnetillegg for resten av året. " },
                            )
                        }

                        showIf(((pe.ut_tbu1286_del3()))) {
                            text(
                                bokmal { +"Det du har fått utbetalt i barnetillegg tidligere i år har også betydning for hva du får i barnetillegg framover. Dette ble tatt hensyn til da vi endret barnetillegget for " + pe.ut_barnet_barna_serkull() + " som ikke bor sammen med begge foreldrene. " },
                                nynorsk { +"Det du har fått utbetalt i barnetillegg tidlegare i år har også noko å seie for kva du får i barnetillegg framover. Dette har vi teke omsyn til når vi endra barnetillegget for " + pe.ut_barnet_barna_serkull() + " som ikkje bur saman med begge foreldra. " },
                            )
                        }

                        showIf(((pe.ut_tbu1286_del3() and btSerkullNetto0))) {
                            text(
                                bokmal { +"Du har allerede fått utbetalt det du har rett til i år, og får derfor ikke utbetalt barnetillegg for resten av året. " },
                                nynorsk { +"Du har allereie fått utbetalt det du har rett til i år, og får derfor ikkje utbetalt barnetillegg for resten av året. " },
                            )
                        }
                    }
                }

                showIf((barnetilleggSerkullInnvilget and btSerkullNetto0 and btSerkullJusteringsbelopPerAr0 and (not(btFellesNetto0) or not(barnetilleggFellesInnvilget)))) {
                    paragraph {
                        text(
                            bokmal { +"Barnetillegget " },
                            nynorsk { +"Barnetillegget " },
                        )

                        showIf(barnetilleggFellesInnvilget) {
                            text(
                                bokmal { +"for " + pe.ut_barnet_barna_serkull() + " som ikke bor sammen med begge foreldrene, " },
                                nynorsk { +"for " + pe.ut_barnet_barna_serkull() + " som ikkje bur saman med begge foreldra sine, " },
                            )
                        }
                        text(
                            bokmal { +"blir ikke utbetalt fordi du " },
                            nynorsk { +"blir ikkje utbetalt fordi du " },
                        )

                        showIf(barnetilleggFellesInnvilget) {
                            text(
                                bokmal { +"alene " },
                                nynorsk { +"åleine " },
                            )
                        }
                        text(
                            bokmal { +"har en samlet inntekt som er høyere enn " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggserkull_avkortningsinformasjon_inntektstak().format() + ". Inntekten din er over grensen for å få utbetalt barnetillegg." },
                            nynorsk { +"har ei samla inntekt som er høgare enn " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggserkull_avkortningsinformasjon_inntektstak().format() + ". Inntekta di er over grensa for å få utbetalt barnetillegg. " },
                        )
                    }
                }

                showIf((barnetilleggFellesInnvilget and btFellesNetto0 and btFellesJusteringsbelopPerAr0 and (btSerkullNetto.notEqualTo(0) or not(barnetilleggSerkullInnvilget)))) {
                    paragraph {
                        text(
                            bokmal { +"Barnetillegget" },
                            nynorsk { +"Barnetillegget " },
                        )

                        showIf(barnetilleggSerkullInnvilget) {
                            text(
                                bokmal { +" for " + pe.ut_barnet_barna_felles() + " som bor med begge sine foreldre," },
                                nynorsk { +"for " + pe.ut_barnet_barna_felles() + " som bur saman med begge foreldra sine, " },
                            )
                        }
                        text(
                            bokmal { +" blir ikke utbetalt fordi dere har en samlet inntekt som er høyere enn " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_avkortningsinformasjon_inntektstak().format() + ". De samlede inntektene er over grensen for å få utbetalt barnetillegg." },
                            nynorsk { +"blir ikkje utbetalt fordi dei har ei samla inntekt som er høgare enn " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_avkortningsinformasjon_inntektstak().format() + ". Dei samla inntektene er over grensa for å få utbetalt barnetillegg." },
                        )
                    }
                }

                showIf(((barnetilleggSerkullInnvilget and btSerkullNetto0 and btSerkullJusteringsbelopPerAr0) and (barnetilleggFellesInnvilget and btFellesNetto0 and btFellesJusteringsbelopPerAr0))) {
                    paragraph {
                        text(
                            bokmal { +"Barnetillegget for " + pe.ut_barnet_barna_felles() + " som bor med begge sine foreldre, blir ikke utbetalt fordi de samlede inntektene er høyere enn " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_avkortningsinformasjon_inntektstak().format() + ". Barnetillegget for " + pe.ut_barnet_barna_serkull() + " som ikke bor sammen med begge foreldrene, blir heller ikke utbetalt fordi inntekten din alene er høyere enn " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggserkull_avkortningsinformasjon_inntektstak().format() + ". Inntektene er over grensen for å få utbetalt barnetillegg." },
                            nynorsk { +"Barnetillegget for " + pe.ut_barnet_barna_felles() + " som bur saman med begge foreldra sine, blir ikkje utbetalt fordi dei samla inntektene er høgare enn " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggfelles_avkortningsinformasjon_inntektstak().format() + ". Barnetillegget for " + pe.ut_barnet_barna_serkull() + " som ikkje bur saman med begge foreldra, blir heller ikkje utbetalt fordi inntekta di åleine er høgare enn " + pe.vedtaksbrev_vedtaksdata_beregningsdata_beregningufore_beregningytelseskomp_barnetilleggserkull_avkortningsinformasjon_inntektstak().format() + ". Inntektene er over grensa for å få utbetalt barnetillegg." },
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

                showIf((pe.ut_kravlinjekode_vedtakresultat_forekomst_bt_innv().greaterThan(0))) {
                    includePhrase(Barnetillegg.BarnetilleggPavirkesAvUtlandsopphold)
                }
            }

            showIf((ektefelletilleggInnvilget and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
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

            showIf((pe.vedtaksdata_harLopendealderspensjon() and kravarsak.isNotAnyOf("soknad_bt", "instopphold"))) {
                includePhrase(Ufoeretrygd.KombinereUforetrygdAldersPensjon)
            }

            showIf((pe.vedtaksdata_beregningsdata_beregningufore_belopokt() and utbetalingsgrad.equalTo(uforegradFraBeregning) and pesysData.vedtaksinfo.virkningsdatoTidligereMnd)) {
                includePhrase(Ufoeretrygd.EtterbetalingUforetrygd(onsketvirkningsdato, visTekstOmRenter ))
            }

            showIf((pe.vedtaksdata_beregningsdata_beregningantallperioder().greaterThan(1) and pe.vedtaksdata_beregningsdata_beregningufore_belopredusert() and utbetalingsgrad.equalTo(uforegradFraBeregning) and pesysData.vedtaksinfo.virkningsdatoTidligereMnd)) {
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
            includePhrase(Ufoeretrygd.SkattForDegSomBorIUtlandet(pe.grunnlag_persongrunnlagsliste_personbostedsland().equalTo("nor") or pe.grunnlag_persongrunnlagsliste_personbostedsland().equalTo("")))
            includePhrase(Felles.HarDuSpoersmaal.ufoeretrygd)
        }

        @OptIn(RedigerbartVedlegg::class)
        includeAttachmentRedigerbarIfNotNull(VedleggId("endringUTMaanedligVedlegg"), vedleggMaanedligUfoeretrygdFoerSkatt, pesysData.maanedligUfoeretrygdFoerSkatt)
        @OptIn(RedigerbartVedlegg::class)
        includeAttachmentRedigerbar(VedleggId("endringUTBeregningVedlegg"), vedleggOpplysningerBruktIBeregningUTLegacy(OpplysningerBruktIBeregningUTProfil.ENDRING), pesysData.pe, pesysData.pe.inkluderopplysningerbruktiberegningenVedEndring())
        includeAttachment(vedleggDineRettigheterOgPlikterUfore, pesysData.dineRettigheterOgPlikterUfore)
    }
}
