package no.nav.pensjon.brev.alder.maler.vedlegg.maanedligPensjonFoerSkattAFP

import no.nav.pensjon.brev.alder.maler.felles.KronerText
import no.nav.pensjon.brev.alder.model.vedlegg.MaanedligPensjonFoerSkattAFPDto
import no.nav.pensjon.brev.alder.model.vedlegg.selectors.maanedligPensjonFoerSkattAFPDto.aFPPrivatBeregningListe.*
import no.nav.pensjon.brev.alder.model.vedlegg.selectors.maanedligPensjonFoerSkattAFPDto.aFPPrivatBeregning.*
import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Table.ColumnAlignment.RIGHT
import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Text.FontType
import no.nav.pensjon.brev.template.Expression
import no.nav.pensjon.brev.template.LangBokmalNynorskEnglish
import no.nav.pensjon.brev.template.OutlinePhrase
import no.nav.pensjon.brev.template.PlainTextOnlyPhrase
import no.nav.pensjon.brev.template.dsl.OutlineOnlyScope
import no.nav.pensjon.brev.template.dsl.PlainTextOnlyScope
import no.nav.pensjon.brev.template.dsl.expression.format
import no.nav.pensjon.brev.template.dsl.text
import java.time.LocalDate

data class TabellMaanedligPensjonAFP(
    val afpPrivatBeregningGjeldende: Expression<MaanedligPensjonFoerSkattAFPDto.AFPPrivatBeregning>,
) : OutlinePhrase<LangBokmalNynorskEnglish>() {
    override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
        includePhrase(
            TabellInnhold(
                afpPrivatBeregning = afpPrivatBeregningGjeldende,
                overskrift = TabellOverskrift(afpPrivatBeregningGjeldende.datoFom),
            ),
        )
    }
}

data class TabellDinMaanedligAFP(
    val afpPrivatBeregning: Expression<MaanedligPensjonFoerSkattAFPDto.AFPPrivatBeregningListe>,
) : OutlinePhrase<LangBokmalNynorskEnglish>() {
    override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
        forEach(afpPrivatBeregning.afpPrivatBeregningListe) { beregning ->
            includePhrase(
                TabellInnhold(
                    afpPrivatBeregning = beregning,
                    overskrift =
                        TabellDetaljOverskrift(
                            datoFom = beregning.datoFom,
                            datoTil = beregning.datoTil,
                        ),
                ),
            )
        }
    }
}

private data class TabellOverskrift(
    val datoFom: Expression<LocalDate>,
) : PlainTextOnlyPhrase<LangBokmalNynorskEnglish>() {
    override fun PlainTextOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
        text(
            bokmal { +"Din månedlige AFP fra " + datoFom.format() },
            nynorsk { +"Din månadlege AFP frå " + datoFom.format() },
            english { +"Your monthly AFP from " + datoFom.format() },
        )
    }
}

private object PensjonPerMaaned : PlainTextOnlyPhrase<LangBokmalNynorskEnglish>() {
    override fun PlainTextOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
        text(
            bokmal { +"Pensjon per måned" },
            nynorsk { +"Pensjon per månad" },
            english { +"Pension per month" },
        )
    }
}

private data class TabellDetaljOverskrift(
    val datoFom: Expression<LocalDate>,
    val datoTil: Expression<LocalDate?>,
) : PlainTextOnlyPhrase<LangBokmalNynorskEnglish>() {
    override fun PlainTextOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
        text(
            bokmal { +"Din månedlige AFP fra " + datoFom.format() },
            nynorsk { +"Din månadlege AFP frå " + datoFom.format() },
            english { +"Your monthly AFP from " + datoFom.format() },
        )

        ifNotNull(datoTil) {
            text(
                bokmal { +" til " + it.format() },
                nynorsk { +" til " + it.format() },
                english { +" to " + it.format() },
            )
        }
    }
}

private data class TabellInnhold(
    val afpPrivatBeregning: Expression<MaanedligPensjonFoerSkattAFPDto.AFPPrivatBeregning>,
    val overskrift: PlainTextOnlyPhrase<LangBokmalNynorskEnglish>,
) : OutlinePhrase<LangBokmalNynorskEnglish>() {
    override fun OutlineOnlyScope<LangBokmalNynorskEnglish, Unit>.template() {
        paragraph {
            table(header = {
                column(columnSpan = 3) {
                    includePhrase(overskrift)
                }
                column(alignment = RIGHT, columnSpan = 1) {
                    includePhrase(PensjonPerMaaned)
                }
            }) {
                ifNotNull(afpPrivatBeregning.afpLivsvarigNetto) {
                    row {
                        cell {
                            text(
                                bokmal { +"AFP Livsvarig del" },
                                nynorsk { +"AFP Livsvarig del" },
                                english { +"AFP lifelong amount" },
                            )
                        }
                        cell { includePhrase(KronerText(it)) }
                    }
                }

                ifNotNull(afpPrivatBeregning.kronetilleggNetto) {
                    row {
                        cell {
                            text(
                                bokmal { +"AFP kronetillegg" },
                                nynorsk { +"AFP kronetillegg" },
                                english { +"AFP fixed amount" },
                            )
                        }
                        cell { includePhrase(KronerText(it)) }
                    }
                }

                ifNotNull(afpPrivatBeregning.komptilleggNetto) {
                    row {
                        cell {
                            text(
                                bokmal { +"AFP kompensasjonstillegg (skattefritt)" },
                                nynorsk { +"AFP kompensasjonstillegg (skattefritt)" },
                                english { +"AFP compensatory allowance (tax-free)" },
                            )
                        }
                        cell { includePhrase(KronerText(it)) }
                    }
                }

                row {
                    cell {
                        text(
                            bokmal { +"Sum AFP før skatt" },
                            nynorsk { +"Sum AFP før skatt" },
                            english { +"Total AFP before tax" },
                            FontType.BOLD,
                        )
                    }
                    cell {
                        includePhrase(
                            KronerText(
                                afpPrivatBeregning.totalPensjon,
                                FontType.BOLD,
                            ),
                        )
                    }
                }
            }
        }
    }
}
