package no.nav.pensjon.brev.alder.maler.endring

import no.nav.pensjon.brev.alder.maler.felles.*
import no.nav.pensjon.brev.alder.maler.felles.Constants.UTBETALINGER_URL
import no.nav.pensjon.brev.alder.maler.vedlegg.maanedligPensjonFoerSkattAlderspensjon
import no.nav.pensjon.brev.alder.maler.vedlegg.vedleggOrienteringOmRettigheterOgPlikter
import no.nav.pensjon.brev.alder.model.Aldersbrevkoder
import no.nav.pensjon.brev.alder.model.AlderspensjonRegelverkType.AP1967
import no.nav.pensjon.brev.alder.model.AlderspensjonRegelverkType.AP2011
import no.nav.pensjon.brev.alder.model.endring.VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto
import no.nav.pensjon.brev.alder.model.endring.selectors.vedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.*
import no.nav.pensjon.brev.alder.model.endring.selectors.vedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.alderspensjonVedVirk.regelverkType
import no.nav.pensjon.brev.alder.model.endring.selectors.vedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.alderspensjonVedVirk.totalPensjon
import no.nav.pensjon.brev.alder.model.endring.selectors.vedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.institusjonsopphold.epsPaInstitusjon
import no.nav.pensjon.brev.alder.model.endring.selectors.vedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.krav.virkDatoFom
import no.nav.pensjon.brev.model.format
import no.nav.pensjon.brev.template.AutobrevTemplate
import no.nav.pensjon.brev.template.Language.*
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.expression.format
import no.nav.pensjon.brev.template.dsl.expression.isOneOf
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

// basert på VedtakEndringAvAlderspensjonInstitusjonsopphold, inneholder kun informasjon om endring grunnet langtidsopphold på alders- og sykehjem.
@TemplateModelHelpers
object VedtakEndringAvAlderspensjonInstitusjonsoppholdAuto : AutobrevTemplate<VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto> {

    override val kode = Aldersbrevkoder.AutoBrev.PE_AP_ENDRING_INSTITUSJONSOPPHOLD_AUTO
    override val template = createTemplate(
        languages = languages(Bokmal, Nynorsk, English),
        letterMetadata = LetterMetadata(
            displayTitle = "Vedtak - endring ved institusjonsopphold",
            distribusjonstype = LetterMetadata.Distribusjonstype.VEDTAK,
            brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
        )
    ) {
        title {
            includePhrase(BeregnaPaaNytt(krav.virkDatoFom))
        }
        outline {
            includePhrase(Vedtak.Overskrift)

            val eps = borMedSivilstand.bestemtForm()

            // meldingInstOpphold_001
            paragraph {
                showIf(institusjonsopphold.epsPaInstitusjon) {
                    text(
                        bokmal { +"Vi har fått melding om at " + eps + " din oppholder seg på sykehjem." },
                        nynorsk { +"Vi har fått melding om at " + eps + " din oppheld seg på sjukeheim." },
                        english { +"We have received notice that your " + eps + " is staying in a state-run health institution." }
                    )
                }.orShow {
                    text(
                        bokmal { +"Vi har fått melding om at du oppholder deg på sykehjem." },
                        nynorsk { +"Vi har fått melding om at du oppheld deg på sjukeheim." },
                        english { +"We have received notice that you are staying in a state-run health institution." }
                    )
                }
            }

            paragraph {
                text(
                    bokmal { +"Dette fører til at pensjonen din øker." },
                    nynorsk { +"Dette fører til at pensjonen din aukar." },
                    english { +"This will result in an increase in your pension." },
                )
            }

            // innvilgelseAPInstInnled_001
            paragraph {
                text(
                    bokmal { +"Du får " + alderspensjonVedVirk.totalPensjon.format() + " før skatt fra " + krav.virkDatoFom.format() + " i alderspensjon fra folketrygden." },
                    nynorsk { +"Du får " + alderspensjonVedVirk.totalPensjon.format() + " før skatt frå " + krav.virkDatoFom.format() + " i alderspensjon frå folketrygda." },
                    english { +"You will receive " + alderspensjonVedVirk.totalPensjon.format() + " before tax from " + krav.virkDatoFom.format() + " as retirement pension through the National Insurance Scheme." },
                )
            }

            // infoBrukerInst_001
            paragraph {
                showIf(institusjonsopphold.epsPaInstitusjon) {
                    text(
                        bokmal { +"Fordi " + eps + " din er på institusjon og dere ikke bor sammen, får du pensjon som enslig pensjonist." },
                        nynorsk { +"Fordi " + eps + " din er på institusjon og de ikkje bur saman, får du pensjon som einsleg pensjonist." },
                        english { +"Because your " + eps + " is institutionalized and you are not living together, your pension will be calculated as if you are a single pensioner." },
                    )
                }.orShow {
                    text(
                        bokmal { +"Fordi du ikke bor sammen med " + borMedSivilstand.ubestemtForm() + " mens du er på institusjon, får du pensjon som enslig pensjonist." },
                        nynorsk { +"Fordi du ikkje bur saman med " + borMedSivilstand.ubestemtForm() + " mens du er på institusjon, får du pensjon som einsleg pensjonist." },
                        english { +"Because you are not living with your " + borMedSivilstand.ubestemtForm() + " when you are institutionalized, your pension will be calculated as if you are a single pensioner." },
                    )
                }
            }

            // utbetalingsInfoMndUtbet_001
            paragraph {
                text(
                    bokmal { +"Hvis du har andre pensjonsytelser som for eksempel AFP eller tjenestepensjon, blir de utbetalt i tillegg til alderspensjonen. Alderspensjonen din utbetales innen den 20. hver måned. Du finner oversikt over utbetalingene dine på $UTBETALINGER_URL." },
                    nynorsk { +"Dersom du har andre pensjonsytingar som for eksempel AFP eller tenestepensjon, kjem slik utbetaling i tillegg til alderspensjonen. Alderspensjonen din blir betalt ut innan den 20. i kvar månad. Du finn meir informasjon om utbetalingane dine på $UTBETALINGER_URL." },
                    english { +"If you have occupational pensions from other schemes, this will be paid in addition to your retirement pension. Your pension will be paid at the latest on the 20th of each month. See the more detailed information on what you will receive at $UTBETALINGER_URL." }
                )
            }

            paragraph{
                showIf(alderspensjonVedVirk.regelverkType.isOneOf(AP1967, AP2011)) {
                        text(
                            bokmal { +"Pensjonen din beregnes etter folketrygdloven §§ 3-2 og 22-12." },
                            nynorsk { +"Pensjonen din berekna etter folketrygdlova §§ 3-2 og 22-12." },
                            english { +"Your retirement pension is calculated according to the provisions of §§ 3-2 and 22-12." }
                        )
                }.orShow {
                    text(
                        bokmal { +"Pensjonen din beregnes etter folketrygdloven §§ 3-2, 20-9 og 22-12." },
                        nynorsk { +"Pensjonen din berekna etter folketrygdlova §§ 3-2, 20-9 og 22-12." },
                        english { +"Your retirement pension is calculated according to the provisions of §§ 3-2, 20-9 and 22-12." }
                    )
                }
            }

            showIf(etterbetaling) {
                // etterbetalingAP_002
                includePhrase(Vedtak.Etterbetaling(krav.virkDatoFom))
            }

            // skattAPendring_001
            includePhrase(VedtakAlderspensjon.EndringKanHaBetydningForSkatt)

            // infoAPOverskrift_001
            // infoAP_001
            includePhrase(InformasjonOmAlderspensjon)

            // TODO: Denne burde samkøyrast med Felles.MeldeFraEndringer
            // meldEndringerPesys_001
            title1 {
                text(
                    bokmal { +"Du må melde fra om endringer" },
                    nynorsk { +"Du må melde frå om endringar" },
                    english { +"You must notify Nav if anything changes" }
                )
            }
            paragraph {
                text(
                    bokmal { +"Hvis du får endringer i familiesituasjon, planlegger opphold i utlandet, eller ektefellen eller samboeren din får endringer i inntekten, kan det ha betydning for beløpet du får utbetalt fra Nav. I slike tilfeller må du derfor straks melde fra til oss. I vedlegget ser du hvilke endringer du må si fra om." },
                    nynorsk { +"Dersom du får endringar i familiesituasjonen, planlegg opphald i utlandet, eller ektefellen, partnaren eller sambuaren din får endringar i inntekta, kan det få noko å seie for beløpet du får utbetalt frå Nav. I slike tilfelle må du derfor straks melde frå til oss. I vedlegget ser du kva endringar du må seie frå om." },
                    english { +"If there are changes in your family situation or you are planning a long-term stay abroad, or there are changes in the income of your spouse or co-habiting partner, these might affect the payments you receive from Nav. In such cases, you must notify Nav immediately. The appendix specifies which changes you are obligated to notify us of." }
                )
            }
            paragraph {
                text(
                    bokmal { +"Hvis du har fått utbetalt for mye fordi du ikke har gitt oss beskjed, må du vanligvis betale tilbake pengene. Du er selv ansvarlig for å holde deg orientert om bevegelser på kontoen din, og du må melde fra om eventuelle feil til Nav." },
                    nynorsk { +"Dersom du har fått utbetalt for mykje fordi du ikkje har gitt oss beskjed, må du vanlegvis betale tilbake pengane. Du er sjølv ansvarleg for å halde deg orientert om rørsler på kontoen din, og du må melde frå om eventuelle feil til Nav." },
                    english { +"If your payments have been too high as a result of you failing to notify us of a change, the incorrect payment must normally be repaid. It is your responsibility to keep yourself informed of movements in your account, and you are obligated to report any and all errors to Nav." }
                )
            }

            includePhrase(RettTilAAKlage)
            includePhrase(RettTilInnsyn(vedleggOrienteringOmRettigheterOgPlikter))

            includePhrase(HarDuSpoersmaal.alder)
        }
        includeAttachment(vedleggOrienteringOmRettigheterOgPlikter, orienteringOmRettigheterOgPlikterDto)
        includeAttachmentIfNotNull(maanedligPensjonFoerSkattAlderspensjon, maanedligPensjonFoerSkattAlderspensjonDto)
    }
}

