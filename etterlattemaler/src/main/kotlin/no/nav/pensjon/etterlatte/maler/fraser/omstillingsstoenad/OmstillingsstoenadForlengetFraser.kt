package no.nav.pensjon.etterlatte.maler.fraser.omstillingsstoenad

import no.nav.pensjon.brev.template.Expression
import no.nav.pensjon.brev.template.LangBokmalNynorskEnglish
import no.nav.pensjon.brev.template.OutlinePhrase
import no.nav.pensjon.brev.template.dsl.OutlineOnlyScope
import no.nav.pensjon.brev.template.dsl.expression.format
import no.nav.pensjon.brev.template.dsl.expression.ifElse
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.etterlatte.maler.OmstillingsstoenadBeregning
import no.nav.pensjon.etterlatte.maler.fraser.common.Constants
import java.time.LocalDate

object OmstillingsstoenadForlengetFraser {

    data class Vedtak(
        val virkningsdato: Expression<LocalDate>,
        val tilOgMed: Expression<LocalDate>,
        val harUtbetaling: Expression<Boolean>,
        val beregning: Expression<OmstillingsstoenadBeregning>,
    ) : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal { +"Du får forlenget omstillingsstønaden fra " + virkningsdato.format() +
                            ", som er måneden etter forrige stønadsperiode. Stønaden varer til og med " +
                            tilOgMed.format() + ", som er <ut skoleåret - redigerbart>. Hvis du mener du har " +
                            "rett til stønad etter denne datoen, må du søke på nytt." },
                    nynorsk { +"Du får forlengd omstillingsstønaden frå " + virkningsdato.format() +
                            ", som er månaden etter førre stønadsperiode. Stønaden varer til og med " +
                            tilOgMed.format() + ", som er <ut skoleåret - redigerbart>. Dersom du meiner at du " +
                            "har rett til stønad etter denne datoen, må du søkje på nytt." },
                    english { +"Your adjustment allowance has been extended from " + virkningsdato.format() +
                            ", which is the month after your previous allowance period. The allowance will last " +
                            "up to and including " + tilOgMed.format() + ", which is <ut skoleåret - " +
                            "redigerbart>. If you believe you are entitled to the allowance after this date, you " +
                            "must submit a new application." },
                )
            }
            includePhrase(OmstillingsstoenadInnvilgelseFraser.Utbetaling(harUtbetaling, beregning))
        }
    }

    data class BegrunnelseForVedtaket(
        val tidligereFamiliepleier: Expression<Boolean>,
    ) : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal { +"Du kan som hovedregel få omstillingsstønad i 3 år etter " +
                            ifElse(tidligereFamiliepleier, "at pleieforholdet ble avsluttet", "dødsfallet") +
                            ". Stønaden kan forlenges med inntil 2 år hvis du tar utdanning som er nødvendig og hensiktsmessig, " +
                            "eller har behov for tiltak for å komme i arbeid. For å få forlenget stønaden, må " +
                            "periodene være sammenhengende. Tiltak eller utdanning må være i minst 50 prosent av " +
                            "full tid." },
                    nynorsk { +"Du kan som hovudregel få omstillingsstønad i 3 år etter " +
                            ifElse(tidligereFamiliepleier, "at pleieforholdet opphøyrde", "dødsfallet") +
                            ". Stønaden kan forlengjast med inntil 2 år dersom du tek utdanning som er nødvendig og føremålstenleg, " +
                            "eller har behov for tiltak for å kome i arbeid. For å få forlengd stønaden må " +
                            "periodane vere samanhengande. Tiltaket eller utdanninga må vere på minst 50 prosent " +
                            "av full tid." },
                    english { +"As a general rule, you can receive adjustment allowance for 3 years after " +
                            ifElse(tidligereFamiliepleier, "the care period ended", "the death") +
                            ". The allowance can be extended by up to 2 years if you are taking education " +
                            "that is necessary and appropriate, or if you need measures to help you get into work. " +
                            "To have the allowance extended, the periods must be continuous. The measure or " +
                            "education must be at least 50 per cent of full time." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Du får forlenget omstillingsstønad fordi <redigerbar tekst tilpasset brukers situasjon>." },
                    nynorsk { +"Du får forlengd omstillingsstønad fordi <redigerbar tekst tilpasset brukers situasjon>." },
                    english { +"Your adjustment allowance has been extended because <redigerbar tekst tilpasset " +
                            "brukers situasjon>." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Du må si fra til oss om du endrer, avbryter eller reduserer omfanget av " +
                            "utdanningen eller tiltaket ditt." },
                    nynorsk { +"Du må seie frå til oss dersom du endrar, avbryt eller reduserer omfanget av " +
                            "utdanninga eller tiltaket ditt." },
                    english { +"You must notify us if you change, discontinue or reduce the scope of your " +
                            "education or measure." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Vedtaket er gjort etter bestemmelsene om omstillingsstønad i folketrygdloven " +
                            "§ 17-5, § 22-12 og § 22-13." },
                    nynorsk { +"Vedtaket er gjort etter føresegnene om omstillingsstønad i folketrygdlova " +
                            "§ 17-5, § 22-12 og § 22-13." },
                    english { +"This decision has been made pursuant to the provisions regarding adjustment " +
                            "allowance in the National Insurance Act – sections 17-5, 22-12 and 22-13." },
                )
            }
        }
    }

    object Etterbetaling : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal { +"Du får etterbetalt stønad. Vanligvis vil du få denne i løpet av tre uker. Hvis " +
                            "Skatteetaten eller andre ordninger har krav i etterbetalingen kan denne bli forsinket. " +
                            "Fradrag i etterbetalingen vil gå fram av utbetalingsmeldingen." },
                    nynorsk { +"Du får etterbetalt stønad. Vanlegvis vil du få denne i løpet av tre veker. Dersom " +
                            "Skatteetaten eller andre ordningar har krav i etterbetalinga, kan ho bli forseinka. " +
                            "Frådrag i etterbetalinga vil gå fram av utbetalingsmeldinga." },
                    english { +"You will receive a back payment on your allowance. You will usually receive this " +
                            "back payment within three weeks. If the Norwegian Tax Administration or other schemes " +
                            "are entitled to the back payment, the payment to you may be delayed. Deductions from " +
                            "the back payment will be stated in the disbursement notice." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Det trekkes vanligvis skatt av etterbetaling. Gjelder etterbetalingen tidligere år " +
                            "trekker Nav skatt etter Skatteetatens standardsatser. Du kan lese mer om satsene på " +
                            "${Constants.SKATTETREKK_ETTERBETALING_URL}." },
                    nynorsk { +"Det blir vanlegvis trekt skatt av etterbetaling. Dersom etterbetalinga gjeld " +
                            "tidlegare år, vil Nav trekkje skatt etter standardsatsane til Skatteetaten. Du kan lese " +
                            "meir om satsane på ${Constants.SKATTETREKK_ETTERBETALING_URL}." },
                    english { +"Tax is usually deducted from back payments. If the back payment applies to " +
                            "previous years, Nav will deduct the tax at the Tax Administration's standard rates. " +
                            "You can read more about the rates here: ${Constants.SKATTETREKK_ETTERBETALING_URL}." },
                )
            }
        }
    }

    object MeldFraOmEndringer : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            title2 {
                text(
                    bokmal { +"Du må melde fra om endringer" },
                    nynorsk { +"Du må melde frå om endringar" },
                    english { +"You must report any changes" },
                )
            }
            paragraph {
                text(
                    bokmal { +"Hvis det skjer endringer i inntekten eller livssituasjonen din, må du melde fra til " +
                            "Nav for at du skal få utbetalt riktig beløp. Dette følger av folketrygdloven § 21-3." },
                    nynorsk { +"Dersom det skjer endringar i inntekta eller livssituasjonen din, må du melde frå til " +
                            "Nav for at du skal få utbetalt riktig beløp. Dette følgjer av folketrygdlova § 21-3." },
                    english { +"If there are any changes to your income or personal circumstances, you must notify " +
                            "Nav so that you receive the correct amount. This is in accordance with Section 21-3 of " +
                            "the National Insurance Act." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Du må melde fra til Nav hvis" },
                    nynorsk { +"Du må melde frå til Nav dersom" },
                    english { +"You must notify Nav if" },
                )
                list {
                    item {
                        text(
                            bokmal { +"du endrer, avbryter eller reduserer omfanget av utdanningen din eller tiltaket ditt" },
                            nynorsk { +"du endrar, avbryt eller reduserer omfanget av utdanninga di eller tiltaket ditt" },
                            english { +"you change, discontinue or reduce the scope of your education or measure" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"arbeidsinntekten din endrer seg" },
                            nynorsk { +"arbeidsinntekta di endrar seg" },
                            english { +"your work income changes" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"arbeidssituasjonen din endrer seg" },
                            nynorsk { +"arbeidssituasjonen din endrar seg" },
                            english { +"your work situation changes" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"du får innvilget andre stønader fra Nav" },
                            nynorsk { +"du får innvilga andre stønader frå Nav" },
                            english { +"you are granted any other benefits by Nav" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"du blir innvilget full uføretrygd (omstillingsstønaden skal stoppe)" },
                            nynorsk { +"du blir innvilga full uføretrygd (omstillingsstønaden skal stoppe)" },
                            english { +"you will be granted full disability benefit (the adjustment allowance will stop)" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"du gifter deg eller inngår partnerskap" },
                            nynorsk { +"du giftar deg eller inngår partnarskap" },
                            english { +"you get married or enter into a registered partnership" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"du blir samboer med en du har felles barn med eller tidligere har vært gift med" },
                            nynorsk { +"du blir sambuar med nokon du har felles barn med eller tidlegare har vore gift med" },
                            english { +"you become a cohabiting partner with someone you have common children with or were previously married to" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"du får felles barn med ny samboer" },
                            nynorsk { +"du får barn med ny sambuar" },
                            english { +"you have a child with a new cohabiting partner" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"du skal oppholde deg utenfor Norge i en periode på mer enn seks måneder eller skal flytte til et annet land" },
                            nynorsk { +"du skal opphalde deg utanfor Noreg i meir enn seks månader, eller du skal flytte til eit anna land" },
                            english { +"you stay outside of Norway for more than 6 months or move to another country" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"du får varig opphold i institusjon" },
                            nynorsk { +"du får varig opphald i institusjon" },
                            english { +"you reside permanently in an institution" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"du sitter i varetekt, soner straff eller er under forvaring" },
                            nynorsk { +"du sit i varetekt, sonar straff eller er under forvaring" },
                            english { +"you are in police custody, serving a sentence or in detention" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"du har andre opplysninger som kan bety noe for retten til omstillingsstønad" },
                            nynorsk { +"du har andre opplysningar som kan bety noko for retten til omstillingsstønad" },
                            english { +"you have other information that may be relevant to your entitlement to adjustment allowance" },
                        )
                    }
                }
            }
            paragraph {
                text(
                    bokmal { +"Du kan lese mer om pliktene til å gi riktige opplysninger til Nav, og hvordan du kan " +
                            "melde fra om endringer: ${Constants.ENDRINGER_URL}. Her kan du også ettersende " +
                            "dokumentasjon til saken din." },
                    nynorsk { +"Du kan lese meir om pliktene til å gi rett opplysningar til Nav, og korleis du kan " +
                            "melde frå om endringar: ${Constants.ENDRINGER_URL}. Her kan du òg ettersende " +
                            "dokumentasjon til saka di." },
                    english { +"You can read more about your obligations to provide accurate information to Nav, " +
                            "and how to report any changes: ${Constants.Engelsk.ENDRINGER_URL}. You can also submit " +
                            "supporting documents for your case here." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Hvis du flytter og endrer adresse så endrer du dette på ${Constants.FOLKEREGISTERET_URL}." },
                    nynorsk { +"Dersom du flyttar og endrar adresse så endrar du det på ${Constants.FOLKEREGISTERET_URL}." },
                    english { +"If you move house and change your address, you must update this at ${Constants.FOLKEREGISTERET_URL}." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Ta kontakt med oss hvis det har skjedd endringer som du er usikker på om du må melde fra om." },
                    nynorsk { +"Ta kontakt med oss dersom det har skjedd endringar som du er usikker på om du må melde frå om." },
                    english { +"Please contact us if there have been any changes and you are unsure whether you need to report them." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Hvis du har fått utbetalt for mye fordi du ikke har meldt fra om at inntekten eller " +
                            "livssituasjonen din har endret seg, må du vanligvis betale tilbake pengene. Det er derfor " +
                            "viktig at du selv følger med på utbetalinger fra Nav og melder fra om eventuelle feil." },
                    nynorsk { +"Dersom du har fått utbetalt for mykje fordi du ikkje har meldt frå om at inntekta eller " +
                            "livssituasjonen din har endra seg, må du vanlegvis betale tilbake pengane. Det er derfor " +
                            "viktig at du sjølv følgjer med på utbetalingar frå Nav og melder frå om feil." },
                    english { +"If you have been overpaid because you did not report a change in your income or " +
                            "personal circumstances, you will usually have to repay the money. It is therefore " +
                            "important that you keep track of payments from Nav yourself and report any errors." },
                )
            }
        }
    }

    object AvslagVedtak : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal { +"Vi har behandlet søknaden din om forlenget omstillingsstønad. Søknaden er avslått." },
                    nynorsk { +"Vi har behandla søknaden din om forlenga omstillingsstønad. Søknaden er avslått." },
                    english { +"We have processed your application for an extension of your adjustment allowance. " +
                            "Your application has been rejected." },
                )
            }
        }
    }

    object AvslagBegrunnelse : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal { +"(Utfall jamfør tekstbibliotek)" },
                    nynorsk { +"(Utfall jamfør tekstbibliotek)" },
                    english { +"(Utfall jamfør tekstbibliotek)" },
                )
            }
            paragraph {
                text(
                    bokmal { +"Vedtaket er gjort etter bestemmelsene om omstillingsstønad i folketrygdloven " +
                            "§ 17-5 andre ledd." },
                    nynorsk { +"Vedtaket er fatta etter føresegnene om omstillingsstønad i folketrygdlova " +
                            "§ 17-5 andre ledd." },
                    english { +"This decision has been made pursuant to the provisions regarding adjustment " +
                            "allowance in the National Insurance Act – section 17-5, second paragraph." },
                )
            }
        }
    }
}
