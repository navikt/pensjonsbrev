package no.nav.pensjon.brev.maler.redigerbar

import no.nav.pensjon.brev.api.model.Sakstype
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder
import no.nav.pensjon.brev.api.model.maler.redigerbar.VedtakOmInnvilgelseAvOmsorgspoengDto
import no.nav.pensjon.brev.api.model.maler.redigerbar.selectors.vedtakOmInnvilgelseAvOmsorgspoengDto.pesysData.*
import no.nav.pensjon.brev.api.model.maler.redigerbar.selectors.vedtakOmInnvilgelseAvOmsorgspoengDto.*
import no.nav.pensjon.brev.maler.FeatureToggles
import no.nav.pensjon.brev.maler.fraser.common.Constants.DIN_PENSJON_URL_INNLOGGET
import no.nav.pensjon.brev.maler.fraser.common.Constants.NAV_URL
import no.nav.pensjon.brev.maler.fraser.common.Felles
import no.nav.pensjon.brev.maler.fraser.common.Vedtak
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
                    bokmal { +"$NAV_URL har vedtatt at du skal godskrives omsorgsopptjening for " + pesysData.omsorgsopptjeningsaar + "." },
                    nynorsk { +"$NAV_URL har vedtatt at du skal godskrivast omsorgsopptjening for " + pesysData.omsorgsopptjeningsaar + "." },
                    english { +"$NAV_URL has decided that you should be credited with acquired rights for care work in respect of " + pesysData.omsorgsopptjeningsaar + "." }
                )
            }
            //[PE_IY_04_001_TB253,TB1888, TB1181, PE_IY_04_001_TE253,TE1888, TE1181]
            title1{
                text(
                    bokmal { +"Hva betyr dette for deg?" },
                    nynorsk { +"Kva betyr dette for deg?" },
                    english { +"What does this mean for you?" }
                )
            }
            paragraph {
                text(
                    bokmal { +"Begrunnelse for vedtaketVedtaket er gjort etter folketrygdloven paragraf 3-16 første ledd bokstav b, og paragrafene 20-8 første ledd bokstav b og 20-21 hvis du er født etter 1953. Det er lagt til grunn for vedtaket at omsorgen for" },
                    nynorsk { +"Vedtaket er gjort etter folketrygdlova § 3‑16 første ledd bokstav b, og §§ 20‑8 første ledd bokstav b og 20‑21." },
                    english { +" letter b, and 20-21." }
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
                    bokmal { +"Omsorgsopptjening gir deg pensjonsopptjening på 4,5 ganger folketrygdens grunnbeløp for det aktuelle året. " },
                    nynorsk { +"Omsorgsopptening gir deg pensjonsopptening på 4,5 gonger grunnbeløpet i folketrygda for det aktuelle året. " },
                    english { +"Acquired rights for care work give you a pension accrual of 4.5 times the National Insurance basic amount. " }
                )
                text(
                    bokmal { +"Det kan gi en høyere pensjon enn du ellers ville hatt. " },
                    nynorsk { +"Det kan gi ein høgare pensjon enn du elles ville hatt. " },
                    english { +"It may give you a higher pension than you otherwise would have had." }
                )
            }
            paragraph {
                text(
                    bokmal { +"Omsorgsopptjening kan ikke kombineres med annen opptjening. " },
                    nynorsk { +"Omsorgsopptening kan ikkje kombinerast med anna opptening. " },
                    english { +"Acquired rights for care work cannot be combined with other pension accrual. " }
                )
                text(
                    bokmal { +"Har du annen pensjonsopptjening i det aktuelle året som er høyere enn omsorgsopptjeningen, vil den opptjeningen legges til grunn." },
                    nynorsk { +"Har du anna pensjonsopptening i det aktuelle året som er høgare enn omsorgsoppteninga, legg vi den oppteninga til grunn. " },
                    english { +"If you have other pension accrual in the relevant year that is higher than the care rights, that higher accrual will be applied instead. " }
                )
            }
            paragraph {
                text(
                    bokmal {
                        +"På $DIN_PENSJON_URL_INNLOGGET får du oversikt over hele pensjonsopptjeningen din. "
                        +"Her finner du også omsorgsopptjeningen du har fått godkjent."
                    },
                    nynorsk {
                        +"På $DIN_PENSJON_URL_INNLOGGET får du oversikt over heile pensjonsoppteninga di. "
                        +"Her finn du også omsorgsoppteninga du har fått godkjent."
                    },
                    english {
                        +"At $DIN_PENSJON_URL_INNLOGGET you get an overview of your entire pension accrual. Here you will also find the care rights that you have been credited."
                    }
                )
            }
            includePhrase(Felles.HarDuSpoersmaal.omsorg)
        }
    }
}


