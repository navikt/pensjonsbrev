package no.nav.pensjon.brev.maler.redigerbar

import no.nav.pensjon.brev.api.model.Sakstype
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder
import no.nav.pensjon.brev.api.model.maler.redigerbar.VedtakOmInnvilgelseAvOmsorgspoengDto
import no.nav.pensjon.brev.api.model.maler.redigerbar.selectors.vedtakOmInnvilgelseAvOmsorgspoengDto.pesysData.*
import no.nav.pensjon.brev.api.model.maler.redigerbar.selectors.vedtakOmInnvilgelseAvOmsorgspoengDto.*
import no.nav.pensjon.brev.maler.FeatureToggles
import no.nav.pensjon.brev.maler.fraser.common.Constants.DIN_PENSJON_URL_INNLOGGET
import no.nav.pensjon.brev.maler.fraser.common.Felles
import no.nav.pensjon.brev.model.Brevkategori
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Language.English
import no.nav.pensjon.brev.template.Language.Nynorsk
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

// PE_IY_04_001_vedtak_innvilgelse_omsorgspoeng

@TemplateModelHelpers
object VedtakOmInnvilgelseAvOmsorgspoeng : RedigerbarTemplate<VedtakOmInnvilgelseAvOmsorgspoengDto> {

    override val featureToggle = FeatureToggles.vedtakOmInnvilgelseAvOmsorgspoeng.toggle
    override val kode = Pesysbrevkoder.Redigerbar.PE_VEDTAK_OM_INNVILGELSE_AV_OMSORGSPOENG
    override val kategori = Brevkategori.OMSORGSOPPTJENING
    override val brevkontekst = TemplateDescription.Brevkontekst.VEDTAK
    override val sakstyper = setOf(Sakstype.OMSORG)

    override val template = createTemplate(
        languages(Bokmal, Nynorsk, English),
        letterMetadata = LetterMetadata(
            displayTitle = "Vedtak - innvilgelse av omsorgsopptjening",
            distribusjonstype = LetterMetadata.Distribusjonstype.VEDTAK,
            brevtype = LetterMetadata.Brevtype.VEDTAKSBREV
        )
    ) {
        //[PE_IY_04_001_TB253, PE_IY_04_001_TE253]
        title {
            text(
                bokmal { +"Godskriving av pensjonsopptjening ved omsorgsarbeid - melding om vedtak" },
                nynorsk { +"Godskriving av pensjonsopptjening ved omsorgsarbeid - melding om vedtak" },
                english { +"Crediting of acquired rights for care work - notification of decision" }
            )
        }
        outline {
            //[PE_IY_04_001_TB253,TB1888, TB1181, PE_IY_04_001_TE253,TE1888, TE1181]
            paragraph {
                text(
                    bokmal { +"Nav har vedtatt at du skal godskrives omsorgsopptjening for " + pesysData.omsorgsopptjeningsaar + "." },
                    nynorsk { +"Nav har vedtatt at du skal godskrivast omsorgsopptjening for " + pesysData.omsorgsopptjeningsaar + "." },
                    english { +"Nav has decided that you should be credited with acquired rights for care work in respect of " + pesysData.omsorgsopptjeningsaar + "." }
                )
            }
            //[PE_IY_04_001_TB253,TB1888, TB1181, PE_IY_04_001_TE253,TE1888, TE1181]
            title1 {
                text(
                    bokmal { +"Begrunnelse for vedtaket" },
                    nynorsk { +"Grunngiving for vedtaket" },
                    english { +"Reason for decision" }
                )
            }
            /*
            IF(PE_Grunnlag_OmsorgGodskrGrunnlagListe_Godskrivesliste_OGPersonPleieTrengMellomnavn <> "") THEN      INCLUDE ENDIF
				showIf((pe.grunnlag_omsorggodskrgrunnlagliste_godskrivesliste_ogpersonpleietrengmellomnavn().notEqualTo(""))){
					text (
						bokmal { + " " },
						english { + " " },
					)
				}
             */
            paragraph {
                text(
                    bokmal {
                        +"Vedtaket er gjort etter folketrygdloven paragraf 3-16 første ledd bokstav b, og paragrafene 20-8 første ledd bokstav b og 20-21 hvis du er født etter 1953. "
                        +"Det er lagt til grunn for vedtaket at omsorgen for " + pesysData.omsorgspersonNavn + " utgjør minst 22 timer pr. uke, "
                        +"og at omsorgen har hatt en varighet på minst seks måneder av " + pesysData.omsorgsopptjeningsaar + "."
                    },
                    nynorsk {
                        +"Vedtaket er gjort etter folketrygdlova § 3-16 første ledd bokstav b og §§ 20-8 første ledd bokstav b og 20-21 dersom du er fødd etter 1953. "
                        +"Det er lagt til grunn for vedtaket at omsorga for " + pesysData.omsorgspersonNavn + " utgjer minst 22 timar per veke, "
                        +"og at omsorga har hatt ei varigheit på minst seks månader av " + pesysData.omsorgsopptjeningsaar + "."
                    },
                    english {
                        +"The decision has been made in accordance with section 3-16, first paragraph, letter b of the National Insurance Act, and sections 20-8 first paragraph, letter b and 20-21 of the National Insurance Act if your year of birth is after 1953. "
                        +"The basis of the decision is that the care provided for " + pesysData.omsorgspersonNavn + " has amounted to at least 22 hour per week, "
                        +"and that the duration of the care was at least six months in " + pesysData.omsorgsopptjeningsaar + "."
                    }
                )
            }
            title1 {
                text(
                    bokmal { +"Hva er omsorgsopptjening?" },
                    nynorsk { +"Kva er omsorgsopptening?" },
                    english { +"What are acquired rights for care work?" }
                )
            }
            paragraph {
                text(
                    bokmal {
                        +"Omsorgsopptjeningen tilsvarte for hvert år før 2010 en inntekt på fire ganger folketrygdens grunnbeløp. "
                        +"Fra og med 2010 tilsvarer omsorgsopptjeningen 4,5 ganger grunnbeløpet. "
                        +"Omsorgsopptjening kan bidra til at du får høyere pensjon enn du ellers ville fått."
                    },
                    nynorsk {
                        +"Omsorgsoppteninga tilsvarte for kvart år før 2010 ein inntekt på fire gonger folketrygdens grunnbeløp. "
                        +"Frå og med 2010 tilsvarar omsorgsoppteninga 4,5 gonger grunnbeløpet. "
                        +"Omsorgsopptening kan bidra til at du får høgare pensjon enn du elles ville fått."
                    },
                    english {
                        +"In years before 2010, acquired rights for care work were calculated as an income of four times the national insurance basic amount (G) per year. "
                        +"From 2010, acquired rights for care work equal 4.5 times the national insurance basic amount. "
                        +"Acquired rights for care work may help ensure that you receive a higher pension than you would have done otherwise."
                    }
                )
            }
            paragraph {
                text(
                    bokmal {
                        +"Omsorgsopptjening gis ved at en inntekt tilsvarende fire eller 4,5 ganger grunnbeløpet legges til grunn for opptjeningen for det aktuelle året. "
                        +"Annen opptjening kan ikke legges sammen med omsorgsopptjening. "
                        +"Dersom du har annen pensjonsopptjening i det aktuelle året som er høyere enn omsorgsopptjeningen legges denne opptjeningen til grunn."
                    },
                    nynorsk {
                        +"Omsorgsopptening blir gitt ved at ein inntekt tilsvarande fire eller 4,5 gonger grunnbeløpet blir lagt til grunn for oppteninga for det aktuelle året. "
                        +"Annan opptening kan ikkje leggjast saman med omsorgsopptening. "
                        +"Dersom du har annan pensjonsopptening i det aktuelle året som er høgare enn omsorgsoppteninga, blir denne oppteninga lagt til grunn."
                    },
                    english {
                        +"Acquired rights for care work are considered equivalent to the rights acquired by an income of four or 4.5 times the national insurance basic amount for the year. "
                        +"Other earnings may not be combined with acquired rights for care work. "
                        +"If, in the year in question, you accumulated pension rights in some other way and these pension rights are higher than the acquired rights for care work, the higher pension rights are used to calculate your pension."
                    }
                )
            }
            paragraph {
                text(
                    bokmal {
                        +"I nettjenesten $DIN_PENSJON_URL_INNLOGGET får du oversikt over hele pensjonsopptjeningen din. "
                        +"Her finner du også omsorgsopptjeningen som du har fått godskrevet."
                    },
                    nynorsk {
                        +"I nettjenesten $DIN_PENSJON_URL_INNLOGGET får du oversikt over heile pensjonsoppteninga di. "
                        +"Her finn du også omsorgsoppteninga du har fått godskrevet."
                    },
                    english {
                        +"Nav has an online pension service $DIN_PENSJON_URL_INNLOGGET which shows your pensionable income and how much pension you have accumulated. "
                        +"On this page you can also find details of the acquired rights you have been accredited for care work."
                    }
                )
            }
            includePhrase(Felles.HarDuSpoersmaal.omsorg)
        }
    }
}


