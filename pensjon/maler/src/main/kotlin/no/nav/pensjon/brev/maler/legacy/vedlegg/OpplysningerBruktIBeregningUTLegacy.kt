@file:Suppress("LocalVariableName")

package no.nav.pensjon.brev.maler.legacy.vedlegg


import no.nav.pensjon.brev.api.model.maler.legacy.pegruppe10.PEgruppe10
import no.nav.pensjon.brev.api.model.maler.legacy.pegruppe10.selectors.pEgruppe10.personsak
import no.nav.pensjon.brev.api.model.maler.legacy.personsak.selectors.personSak.foedselsdato
import no.nav.pensjon.brev.maler.ufore.fraser.erUforetidspunktMaanedEtterFoedsel
import no.nav.pensjon.brev.maler.legacy.*
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.beregning.SlikBeregnerViUPTilUT
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.barnetillegg.*
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.beregning.OpplysningerBruktIBeregningTabell
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.beregning.OpplysningerOmAvdoedTabell
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.inntekt.ReduksjonsprosentOgUtbetalingUPTilUT
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.beregning.SlikBeregnerViUfoeretrygden
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.beregning.SlikBeregnerViUfoeretrygdenKonvertert
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.etteroppgjoer.EtteroppgjoerAvUforetrygdOgBarnetillegg
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.inntekt.*
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.inntektsgrense.InntektsgrenseOgAvkortning
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.inntektsgrense.InnvilgelseEllerOpphoerILoepetAvAaret
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.inntektsgrense.Inntektstak
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.inntektsgrense.NyInntektsgrense
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.kompensasjon.SlikBeregnerViReduksjonenAvUfoeretrygden
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.kompensasjon.SlikBeregnerViUtbetalingAvUforetrygdenNaarInntektenDinEndres
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.kompensasjon.SlikBlirDinUtbetalingFoerSkatt
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.kompensasjon.SlikHarViFastsattReduksjonsprosentenDin
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.minsteytelse.ForDegSomHarRettTilMinsteytelse
import no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.trygdetid.*
import no.nav.pensjon.brev.model.format
import no.nav.pensjon.brev.template.AttachmentTemplate
import no.nav.pensjon.brev.template.LangBokmalNynorsk
import no.nav.pensjon.brev.template.createAttachment
import no.nav.pensjon.brev.template.dsl.expression.*
import no.nav.pensjon.brev.template.dsl.text

const val OPPLYSNINGER_OM_BEREGNINGEN_BOKMAL = "Opplysninger om beregningen"
const val OPPLYSNINGER_OM_BEREGNINGEN_NYNORSK = "Opplysningar om utrekninga"

private val vedleggPerProfil: Map<OpplysningerBruktIBeregningUTProfil, AttachmentTemplate<LangBokmalNynorsk, PEgruppe10>> =
    OpplysningerBruktIBeregningUTProfil.entries.associateWith { lagVedlegg(it) }

fun vedleggOpplysningerBruktIBeregningUTLegacy(profil: OpplysningerBruktIBeregningUTProfil): AttachmentTemplate<LangBokmalNynorsk, PEgruppe10> =
    vedleggPerProfil.getValue(profil)

@Suppress("UNUSED_PARAMETER") // Tas i bruk når pebrevkode-sjekkene byttes ut.
private fun lagVedlegg(profil: OpplysningerBruktIBeregningUTProfil) =
    createAttachment<LangBokmalNynorsk, PEgruppe10>(
        title = {
            text(
                bokmal { +OPPLYSNINGER_OM_BEREGNINGEN_BOKMAL },
                nynorsk { +OPPLYSNINGER_OM_BEREGNINGEN_NYNORSK },
            )
        },
        includeSakspart = false,
    ) {
        val pe = argument

        val foedselsdato = pe.personsak.foedselsdato
        val erMndEtterFoedsel = pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_uforetidspunkt().safe {
            erUforetidspunktMaanedEtterFoedsel(this, foedselsdato)
        }.ifNull(false)

        // ============================================================
        // Innledning: virkningsdato og grunnbeløp
        // ============================================================
        title2 {
            text(
                bokmal { + "Opplysninger vi har brukt i beregningen fra " },
                nynorsk { + "Opplysningar vi har brukt i berekninga frå " },
            )
            ifNotNull(pe.vedtaksdata_beregningsdata_beregningufore_beregningvirkningdatofom()) { beregningVirkFom ->
                text(
                    bokmal { + beregningVirkFom.format() },
                    nynorsk { + beregningVirkFom.format() },
                )
            }
        }
        paragraph {
            text(
                bokmal { + " Folketrygdens grunnbeløp (G) benyttet i beregningen er " +
                        pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_grunnbelop().format() + "." },
                nynorsk { + " Folketrygdas grunnbeløp (G) nytta i berekninga er " +
                        pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_grunnbelop().format() + "." },
            )
        }

        includePhrase(
            OpplysningerBruktIBeregningTabell(
                pe = pe,
                visSivilstatusUansett = pe.skalViseOmregningUPtilUT(),
            )
        )
        showIf(pe.erIkkeInntektsendringBrevkode() and pe.harIkkeBarnetilleggBrevkode()) {
            includePhrase(
                OpplysningerOmAvdoedTabell(
                    pe = pe,
                    utelatVedDoedsfall = pe.pebrevkode().equalTo("PE_UT_04_102"),
                )
            )
        }

        // ============================================================
        // Slik beregner vi uføretrygden din
        // ============================================================
        showIf (pe.vedtaksbrev_vedtaksdata_kravhode_brukerkonvertertup()) {
            showIf(pe.erFulltBeregningsbrev()) {
                includePhrase(
                    SlikBeregnerViUfoeretrygdenKonvertert(
                        pe = pe,
                        visForklaringVedEndring = pe.pebrevkode().equalTo("PE_UT_04_102"),
                        visForklaringVedOektUfoeregrad = pe.pebrevkode().equalTo("PE_UT_04_114"),
                    )
                )
            }
        }.orShow {
            showIf(pe.erFulltBeregningsbrev()) {
                includePhrase(SlikBeregnerViUfoeretrygden(pe))
            }
        }

        // Minsteytelse
        showIf(pe.pebrevkode().isNotAnyOf("PE_UT_07_100", "PE_UT_05_100", "PE_UT_04_300", "PE_UT_14_300", "PE_UT_04_103", "PE_UT_04_108", "PE_UT_07_200", "PE_UT_06_300")) {
            includePhrase(
                ForDegSomHarRettTilMinsteytelse(
                    pe = pe,
                    visUtlandsforklaringUansett = pe.pebrevkode().equalTo("f_bh_bo_utland"),
                )
            )
        }

        showIf(pe.skalViseOmregningUPtilUT()){
            includePhrase(SlikBeregnerViUPTilUT(pe))
        }

        showIf(pe.skalViseGrunnbeloepOgYrkesskadeForklaring()) {
            showIf(pe.erIkkeInntektsendringBrevkode()) {
                includePhrase(Grunnbeloep)
            }
            includePhrase(YrkesskadeForklaring(pe))
        }

        // ============================================================
        // Dette er inntektene vi har brukt i beregningen din
        // ============================================================
        showIf(pe.skalViseInntekterBruktIBeregning()) {
            title1 {
                text(
                    bokmal { +"Dette er inntektene vi har brukt i beregningen din" },
                    nynorsk { +"Dette er inntektene vi har brukt i berekninga di" },
                )
            }
            includePhrase(InntektsgrunnlagFolketrygd(pe))
            includePhrase(InntektsgrunnlagFolketrygdUthevetNotat(pe))

            includePhrase(InntektsgrunnlagUtland(pe))
            includePhrase(InntektsgrunnlagUtlandUthevetNotat(pe))

            showIf(
                pe.erIkkeInntektsendringBrevkode() and
                    pe.pebrevkode().notEqualTo("PE_UT_04_114") and
                    pe.harIkkeBarnetilleggBrevkode()
            ) {
                val utelatVedDoedsfall = pe.pebrevkode().equalTo("PE_UT_04_102")
                includePhrase(
                    InntektsgrunnlagFolketrygdAvdoed(
                        pe = pe,
                        utelatVedDoedsfall = utelatVedDoedsfall,
                    )
                )
                includePhrase(
                    InntektsgrunnlagFolketrygdAvdoedUthevetNotat(
                        pe = pe,
                        utelatVedDoedsfall = utelatVedDoedsfall,
                    )
                )

                includePhrase(
                    InntektsgrunnlagUtlandAvdoed(
                        pe = pe,
                        utelatVedDoedsfall = utelatVedDoedsfall,
                    )
                )
                includePhrase(
                    InntektsgrunnlagUtlandAvdoedUthevetNotat(
                        pe = pe,
                        utelatVedDoedsfall = utelatVedDoedsfall,
                    )
                )
            }
        }

        // ============================================================
        // Dette er trygdetiden din
        // ============================================================
        showIf(pe.ut_trygdetid()) {
            includePhrase(DetteErTrygdetidenDin(pe, erMndEtterFoedsel))

            showIf(pe.skalViseTrygdetidNorTabell(erMndEtterFoedsel)) {
                ifNotNull(pe.trygdetidNorListe()) { trygdetidsliste ->
                    includePhrase(TrygdetidListeNorTabell(trygdetidsliste))
                }
            }

            showIf(pe.skalViseTrygdetidEOSTabell(erMndEtterFoedsel)){
                ifNotNull(pe.trygdetidEOSListe()){
                    includePhrase(TrygdetidEOSInnledning)
                    includePhrase(TrygdetidsListeEOSTabell(it))
                }
            }
        }

        showIf(pe.skalViseTrygdetidBilateralTabell(erMndEtterFoedsel)){

            ifNotNull(pe.trygdetidBilateralListe()){
                includePhrase(TrygdetidBilateralInnledning)
                includePhrase(TrygdetidsListeBilateralTabell(it))
            }
        }

        showIf(pe.ut_trygdetid()
                and pe.vedtaksdata_vilkarsvedtaklist_vilkarsvedtak_beregningsvilkar_trygdetid_redusertframtidigtrygdetid()
                and pe.vedtaksdata_beregningsdata_beregningufore_uforetrygdberegning_beregningsmetode().equalTo("folketrygd")) {
            includePhrase(RedusertFramtidigTrygdetid)
        }

        includePhrase(TrygdetidNorAvdoedInnledning(pe))
        includePhrase(TrygdetidEOSAvdoedInnledning(pe))
        includePhrase(TrygdetidBilateralAvdoedInnledning(pe))

        // ============================================================
        // Slik har vi fastsatt den nye inntektsgrensen din
        // ============================================================
        showIf(pe.vedtaksdata_kravhode_kravarsaktype().equalTo("endring_ifu")){
            includePhrase(NyInntektsgrense)
        }

        showIf(pe.skalViseInntektsgrenseOgAvkortning()) {
            includePhrase(
                InntektsgrenseOgAvkortning(
                    pe = pe,
                    visForklaringOmInntektEtterUfoerhet = pe.erIkkeNyBeregningAvBarnetilleggBrevkode(),
                )
            )
        }

        showIf(pe.vedtaksdata_kravhode_kravarsaktype().notEqualTo("soknad_bt")) {
            includePhrase(Inntektstak)
        }

        // ============================================================
        // Reduksjonsprosent og utbetaling
        // ============================================================
        showIf(pe.skalViseOmregningUPtilUT()) {
            includePhrase(
                ReduksjonsprosentOgUtbetalingUPTilUT(
                    pe = pe,
                    erBeregningsendring = pe.erBeregningsendringsBrevkode(),
                    visMinstepensjonsforklaring = pe.pebrevkode().equalTo("PE_UT_04_300"),
                    visForklaringOmRettTilBarnetillegg = pe.harBrevkodeForRettTilBarnetillegg(),
                    visBarnetilleggsberegning = pe.harBrevkodeForBarnetilleggsberegning(),
                    utelatVedDoedsfall = pe.pebrevkode().equalTo("PE_UT_04_102"),
                )
            )
        }

        includePhrase(
            SlikHarViFastsattReduksjonsprosentenDin(
                pe = pe,
                erBeregningsendring = pe.erBeregningsendringsBrevkode(),
                visDetaljertReduksjonsberegning = pe.erIkkeEndringEllerOekningBrevkode() and
                    pe.erIkkeInntektsendringBrevkode(),
            )
        )

        showIf(pe.harInntektsendringBrevkodeUtenBarnetillegg()) {
            includePhrase(
                SlikBeregnerViUtbetalingAvUforetrygdenNaarInntektenDinEndres(
                    pe = pe,
                    utelatVedDoedsfall = pe.pebrevkode().equalTo("PE_UT_04_102"),
                )
            )
        }

        showIf(pe.erIkkeNyBeregningAvBarnetilleggBrevkode()) {
            includePhrase(SlikBeregnerViReduksjonenAvUfoeretrygden(pe))
        }

        includePhrase(
            SlikBlirDinUtbetalingFoerSkatt(
                pe = pe,
                visOrdinaereUtbetalingsavsnitt = pe.harIkkeBarnetilleggBrevkode(),
            )
        )

        // ============================================================
        // Barnetillegg og andre tillegg
        // ============================================================
        showIf(pe.erInntektsendringMedEndretBarnetillegg()) {
            includePhrase(SlikRedusererViBarnetilleggetUtFraInntekt(pe))
        }
        includePhrase(
            ForDegSomHarRettTilBarnetillegg(
                pe = pe,
                visForklaringForBrevtype = pe.harBrevkodeForRettTilBarnetillegg(),
                utelatVedDoedsfall = pe.pebrevkode().equalTo("PE_UT_04_102"),
            )
        )

        includePhrase(
            SlikBeregnerViStoerrelsenPaaBarnetilleggetDitt(
                pe = pe,
                visForklaringForBrevtype = pe.harBrevkodeForBarnetilleggsberegning(),
                utelatVedDoedsfall = pe.pebrevkode().equalTo("PE_UT_04_102"),
            )
        )

        includePhrase(
            SlikBeregnerViGjenlevendetilleggetDitt(
                pe = pe,
                visOmregningsforklaring = pe.skalViseOmregningUPtilUT(),
                visGenerellForklaring = pe.erIkkeInntektsendringBrevkode() and
                    pe.harInntektsendringBrevkodeUtenBarnetillegg(),
            )
        )

        includePhrase(
            ForDegSomMottarEktefelletillegg(
                pe = pe,
                visGenerellForklaring = pe.pebrevkode().notEqualTo("PE_UT_04_101") and
                    pe.harIkkeBarnetilleggBrevkode(),
                visOmregningsforklaring = pe.skalViseOmregningUPtilUT(),
                visMinstepensjonsforklaring = pe.pebrevkode().equalTo("PE_UT_04_300"),
                utelatVedDoedsfall = pe.pebrevkode().equalTo("PE_UT_04_102"),
            )
        )

        showIf(pe.vedtaksdata_kravhode_kravarsaktype().notEqualTo("soknad_bt")) {
            includePhrase(InnvilgelseEllerOpphoerILoepetAvAaret)
        }

        // ============================================================
        // Etteroppgjør av uføretrygd og barnetillegg
        // ============================================================
        showIf(pe.skalViseEtteroppgjoer()) {
            includePhrase(EtteroppgjoerAvUforetrygdOgBarnetillegg(pe))
        }
    }
