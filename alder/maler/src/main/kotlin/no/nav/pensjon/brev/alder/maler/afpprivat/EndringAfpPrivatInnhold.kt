package no.nav.pensjon.brev.alder.maler.afpprivat

import no.nav.pensjon.brev.alder.maler.felles.Constants.KLAGE_URL
import no.nav.pensjon.brev.alder.maler.felles.Constants.MINSIDE_URL
import no.nav.pensjon.brev.alder.maler.felles.Constants.SKATTEETATEN_PENSJONIST_URL
import no.nav.pensjon.brev.alder.maler.felles.Constants.UTBETALINGER_URL
import no.nav.pensjon.brev.model.format
import no.nav.pensjon.brev.template.Expression
import no.nav.pensjon.brev.template.LangBokmalNynorskEnglish
import no.nav.pensjon.brev.template.OutlinePhrase
import no.nav.pensjon.brev.template.RedigerbarOutlinePhrase
import no.nav.pensjon.brev.template.RedigerbarPhraseBrevdata
import no.nav.pensjon.brev.template.dsl.OutlineOnlyScope
import no.nav.pensjon.brev.template.dsl.expression.format
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import java.time.LocalDate

/**
 * Gjenbrukbare fraser for vedtak om endring av AFP i privat sektor.
 *
 * Brukes av [VedtakEndringAFPEndretOpptjeningAuto] og [VedtakEndringAFPEndretOpptjening]. Frasene inneholder kun tekst;
 * visningslogikken ligger i malen.
 */
object EndringAfpPrivatInnhold {

    object VedtakOverskrift : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            title2 {
                text(
                    bokmal { +"Vedtak" },
                    nynorsk { +"Vedtak" },
                    english { +"Decision" },
                )
            }
        }
    }

    data class SkatteoppgjoerKlart(
        val opptjeningsAar: Expression<Int>,
    ) : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal {
                        +"Skatteoppgjøret for " +
                            opptjeningsAar.format() +
                            " er klart. " +
                            "Derfor har vi tatt med pensjonsopptjeningen for dette året " +
                            "når vi har beregnet den avtalefestede pensjonen din (AFP) på nytt."
                    },
                    nynorsk {
                        +"Skatteoppgjeret for " +
                            opptjeningsAar.format() +
                            " er klart. " +
                            "Derfor har vi tatt med pensjonsoppteninga for dette året " +
                            "og berekna den avtalefesta pensjonen din (AFP) på nytt."
                    },
                    english {
                        +"The tax settlement for " +
                            opptjeningsAar.format() +
                            " has been completed. " +
                            "Therefore, we have included this year’s pension earnings " +
                            "and recalculated your AFP."
                    },
                )
            }

            paragraph {
                text(
                    bokmal {
                        +"Pensjonsopptjening tas med i beregningen av AFP privat fra og med året etter at skatteoppgjøret er klart."
                    },
                    nynorsk {
                        +"Pensjonsopptening blir teke med i berekninga av AFP privat frå og med året etter at skatteoppgjeret er klart."
                    },
                    english {
                        +"Your pension accruals are taken into account when calculating AFP starting from the year after your tax assessment is finalised."
                    },
                )
            }
        }
    }

    object SkatteoppgjoerKlartRedigerbar : RedigerbarOutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, RedigerbarPhraseBrevdata>.template() {
            paragraph {
                text(
                    bokmal {
                        +"Skatteoppgjøret for " + fritekst("årstall") + " er klart. " +
                            "Derfor har vi tatt med pensjonsopptjeningen for dette året " +
                            "når vi har beregnet den avtalefestede pensjonen din (AFP) på nytt."
                    },
                    nynorsk {
                        +"Skatteoppgjeret for " + fritekst("årstal") + " er klart. " +
                            "Derfor har vi tatt med pensjonsoppteninga for dette året " +
                            "og berekna den avtalefesta pensjonen din (AFP) på nytt."
                    },
                    english {
                        +"The tax settlement for " + fritekst("year") + " has been completed. " +
                            "Therefore, we have included this year’s pension earnings " +
                            "and recalculated your AFP."
                    },
                )
            }
            paragraph() {
                text(
                    bokmal {
                        +"Pensjonsopptjening tas med i beregningen av AFP privat fra og med året etter at skatteoppgjøret er klart."
                    },
                    nynorsk {
                        +"Pensjonsopptening blir teke med i berekninga av AFP privat frå og med året etter at skatteoppgjeret er klart."
                    },
                    english {
                        +"Your pension accruals are taken into account when calculating AFP starting from the year after your tax assessment is finalised."
                    },
                )
            }
        }
    }

    data class BeloepFraVirkningstidspunkt(
        val virkFom: Expression<LocalDate>,
        val totalPensjon: Expression<Kroner>,
    ) : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal {
                        +"Fra " + virkFom.format() + " får du " + totalPensjon.format() +
                            " kroner før skatt i AFP."
                    },
                    nynorsk {
                        +"Frå " + virkFom.format() + " får du " + totalPensjon.format() +
                            " kroner før skatt i AFP."
                    },
                    english {
                        +"From " + virkFom.format() + " you will receive NOK " + totalPensjon.format() +
                            " before tax as AFP."
                    },
                )
            }
        }
    }

    data class EndretOpptjening(
        val endretOpptjeningsAar: Expression<List<Int>>,
    ) : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal { +"Pensjonsopptjeningen din er endret for:" },
                    nynorsk { +"Pensjonsoppteninga di er endra for:" },
                    english { +"Your pension earnings have been changed for the following income year(-s):" },
                )
            }

            paragraph {
                list {
                    forEach(endretOpptjeningsAar) {
                        item {
                            eval(it.format())
                        }
                    }
                }
            }
        }
    }

    object EndretOpptjeningRedigerbar : RedigerbarOutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, RedigerbarPhraseBrevdata>.template() {
            paragraph {
                text(
                    bokmal { +"Pensjonsopptjeningen din er endret for:" },
                    nynorsk { +"Pensjonsoppteninga di er endra for:" },
                    english { +"Your pension earnings have been changed for the following income year(-s):" },
                )
            }

            paragraph {
                list {
                    item {
                        text(
                            bokmal { +fritekst("årstall") },
                            nynorsk { +fritekst("årstal") },
                            english { +fritekst("year") },
                        )
                    }
                }
            }
        }
    }

    data class OektPensjon(
        val virkFom: Expression<LocalDate>,
    ) : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal { +"Derfor har vi økt din AFP fra " + virkFom.format() + "." },
                    nynorsk { +"Derfor har vi auka AFP-en din frå " + virkFom.format() + "." },
                    english { +"Therefore, we have increased your AFP from " + virkFom.format() + "." },
                )
            }
        }
    }

    object RedusertPensjon : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal { +"Derfor har vi redusert den avtalefestede pensjonen din." },//
                    nynorsk { +"Derfor har vi redusert din AFP." },
                    english { +"Therefore, we have reduced your AFP." },
                )
            }
        }
    }

    data class BeloepFraNesteMaaned(
        val totalPensjon: Expression<Kroner>,
    ) : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal {
                        +"Fra neste måned får du " + totalPensjon.format() +
                            " kroner før skatt."
                    },
                    nynorsk {
                        +"Frå neste måned får du " + totalPensjon.format() + " kroner før skatt."
                    },
                    english {
                        +"From next month you will receive NOK " + totalPensjon.format() +
                            " before tax."
                    },
                )
            }
        }
    }

    object Utbetalingstidspunkt : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            paragraph {
                text(
                    bokmal { +"Pensjonen din utbetales innen den 20. hver måned. "+
                           "Du finner oversikt over utbetalingene dine på $UTBETALINGER_URL"},
                    nynorsk { +"Pensjonen din blir betalt ut innan den 20. i kvar månad. " +
                            "Du finn oversikt over utbetalingane dine på $UTBETALINGER_URL." },
                    english { +"Your pension will be paid at the latest on the 20th of each month. " +
                            "You can find an overview of your payments at $UTBETALINGER_URL." },
                )
            }
        }
    }

    object HjemmelAfpTilskottsloven6 : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            title2 {
                text(
                    bokmal { +"Begrunnelse for vedtaket" },
                    nynorsk { +"Grunngiving for vedtaket" },
                    english { +"Reasons for the decision" },
                )
            }
            paragraph {
                text(
                    bokmal {
                        +"Vedtaket er gjort etter § 6 i lov om statstilskott til arbeidstakere som " +
                            "tar ut avtalefestet pensjon i privat sektor (AFP-tilskottsloven)."
                    },
                    nynorsk {
                        +"Vedtaket er gjort etter § 6 i lov om statstilskott til arbeidstakere som " +
                            "tar ut avtalefestet pensjon i privat sektor (AFP-tilskottsloven)."
                    },
                    english {
                        +"This decision was made pursuant to the provisions of § 6 of the Act (No. 5 of 2010) " +
                            "on state subsidies to employees who draw contractual pension within the private sector."
                    },
                )
            }
        }
    }


    data class Etterbetaling(
        val forsteEtterbetalingsDato: Expression<LocalDate>,
    ) : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            title2 {
                text(
                    bokmal { +"Etterbetaling" },
                    nynorsk { +"Etterbetaling" },
                    english { +"Back payment" },
                )
            }
            paragraph {
                text(
                    bokmal {
                        +"Du får etterbetalt pensjon fra " + forsteEtterbetalingsDato.format() + ". " +
                            "Etterbetalingen vil vanligvis bli utbetalt i løpet av sju virkedager. " +
                            "Vi kan trekke fra skatt og ytelser du har fått fra for eksempel Nav eller tjenestepensjonsordninger. " +
                            "Derfor kan etterbetalingen din bli forsinket. " +
                            "Tjenestepensjonsordninger har ni ukers frist på å kreve trekk i etterbetalingen. " +
                            "Du kan sjekke eventuelle trekk i utbetalingsmeldingen på $MINSIDE_URL."
                    },
                    nynorsk {
                        +"Du får etterbetalt pensjon frå " + forsteEtterbetalingsDato.format() + ". " +
                            "Etterbetalinga vil vanlegvis bli utbetalt i løpet av 7 vyrkedagar. " +
                            "Vi kan trekke frå skatt og ytingar du har fått frå til dømes Nav eller tenestepensjonsordningar. " +
                            "Derfor kan etterbetalinga di bli forsinka. " +
                            "Tenestepensjonsordningar har 9 vekers frist på å krevje trekk i etterbetalinga. " +
                            "Du kan sjekke eventuelle trekk i utbetalingsmeldinga på $MINSIDE_URL."
                    },
                    english {
                        +"You will receive a back payment of pension from " + forsteEtterbetalingsDato.format() + ". " +
                            "The back payment will normally be paid within seven working days. " +
                            "We may deduct tax and benefits you have received from, for example, Nav or occupational pension schemes. " +
                            "This may delay your back payment. " +
                            "Occupational pension schemes have a nine-week deadline to request deductions from the back payment. " +
                            "You can check any deductions in your payment statement at $MINSIDE_URL."
                    },
                )
            }
        }
    }


    object Arbeidsinntekt : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            title2 {
                text(
                    bokmal { +"Arbeidsinntekt ved siden av AFP" },
                    nynorsk { +"Arbeidsinntekt ved sida av AFP" },
                    english { +"Income from work while receiving AFP" },
                )
            }
            paragraph {
                text(
                    bokmal {
                        +"Du kan ha arbeidsinntekt uten at AFP blir redusert. " +
                            "Opptjening etter det året du fylte 61 år, påvirker ikke hvor mye du får i AFP. " +
                            "Ny opptjening kan gi økt alderspensjon."
                    },
                    nynorsk {
                        +"Du kan ha arbeidsinntekt utan at AFP blir redusert. " +
                            "Opptening etter det året du fylte 61 år, påverkar ikkje kor mykje du får i AFP. " +
                            "Ny opptening kan gi høgare alderspensjon."
                    },
                    english {
                        +"You may earn income from work without your AFP being reduced. " +
                            "Earnings accrued after the year you turned 61 do not affect the amount of AFP you receive. " +
                            "Additional accrual may result in a higher retirement pension."
                    },
                )
            }
        }
    }





    data class Skatt(
        val borINorge: Expression<Boolean>,
        val kompensasjonstillegg: Expression<Kroner?>,
    ) : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            title2 {
                text(
                    bokmal { +"Det er egne skatteregler for pensjon" },
                    nynorsk { +"Det er eigne skattereglar for pensjon" },
                    english { +"Pensions are subject to special tax rules" },
                )
            }
            showIf(borINorge) {
                paragraph {
                    ifNotNull(kompensasjonstillegg) {
                        text(
                            bokmal { +"Med unntak av kompensasjonstillegget er din AFP skattepliktig." },
                            nynorsk { +"Med unntak av kompensasjonstillegget er AFP skattepliktig." },
                            english { +"Your AFP is taxable, except for the compensatory allowance." },
                        )
                    }.orShow {
                        text(
                            bokmal { +"Din AFP er skattepliktig." },
                            nynorsk { +"AFP er skattepliktig." },
                            english { +"Your AFP is taxable." },
                        )
                    }
                }
                paragraph {
                    text(
                        bokmal {
                            +"Du kan sjekke skattekortet ditt på $SKATTEETATEN_PENSJONIST_URL. " +
                                "Der får du også mer informasjon om skattekort for pensjonister."
                        },
                        nynorsk {
                            +"Du kan sjekke skattekortet ditt på $SKATTEETATEN_PENSJONIST_URL. " +
                                "Der får du også meir informasjon om skattekort for pensjonistar."
                        },
                        english {
                            +"You can update your tax card and find more information at $SKATTEETATEN_PENSJONIST_URL."
                        },
                    )
                }
            }.orShow {
                paragraph {
                    ifNotNull(kompensasjonstillegg) {
                        text(
                            bokmal { +"Med unntak av kompensasjonstillegget er din AFP skattepliktig til Norge." },
                            nynorsk { +"Med unntak av kompensasjonstillegget er AFP skattepliktig til Noreg." },
                            english { +"Your AFP is taxable, except for the compensatory allowance." },
                        )
                    }.orShow {
                        text(
                            bokmal { +"Din AFP er skattepliktig til Norge." },
                            nynorsk { +"AFP-en din er skattepliktig." },
                            english { +"Your AFP is taxable to Norway." },
                        )
                    }
                }
                paragraph {
                    text(
                        bokmal {
                            +"Hvis du har spørsmål om skatteplikt til Norge etter flytting til utlandet, må du kontakte skattekontoret i den kommunen du har flyttet fra. " +
                                "Hvis du har spørsmål om skatteplikt til det landet du er bosatt i, må du kontakte skattemyndighetene der."
                        },
                        nynorsk {
                            +"Om du har spørsmål om skatteplikt til Noreg etter flytting til utlandet, må du kontakte skattekontoret i den kommunen du har flytta frå. " +
                                "Om du har spørsmål om skatteplikt til det landet du er busett i, må du kontakte skattestyresmaktene der."
                        },
                        english {
                            +"Any questions regarding tax liability to Norway after you have moved abroad must be directed to the tax office in the Norwegian municipality from which you moved. " +
                                "You must clarify tax obligations with the tax authorities in your country of residence."
                        },
                    )
                }
            }
        }
    }



    object Klage : OutlinePhrase<LangBokmalNynorskEnglish>() {
        override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
            title2 {
                text(
                    bokmal { +"Du har rett til å klage" },
                    nynorsk { +"Du har rett til å klage" },
                    english { +"You have the right to appeal" },
                )
            }
            paragraph {
                text(
                    bokmal {
                        +"Hvis du mener vedtaket er feil, kan du klage innen 6 uker fra den datoen vedtaket har kommet fram til deg. " +
                            "Dette følger av AFP-tilskottsloven § 17 andre ledd andre punktum, sammenholdt med folketrygdloven § 21-12. " +
                            "Du finner skjema og informasjon på $KLAGE_URL."
                    },
                    nynorsk {
                        +"Om du meiner vedtaket er feil, kan du klage innan 6 veker frå den datoen vedtaket har komme fram til deg. " +
                            "Dette følgjer av AFP-tilskottslova § 17 andre ledd andre punktum, samanhalde med folketrygdlova § 21-12. " +
                            "Du finn skjema og informasjon på $KLAGE_URL."
                    },
                    english {
                        +"If you believe that the decision is incorrect, you may appeal within 6 weeks from when you receive the decision. " +
                            "This is pursuant to the AFP Subsidies Act § 17 second paragraph second sentence, in conjunction with the National Insurance Act § 21-12. " +
                            "You will find the form and further information at $KLAGE_URL."
                    },
                )
            }
        }
    }
}
