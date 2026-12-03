package no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.inntektsgrense

import no.nav.pensjon.brev.template.LangBokmalNynorsk
import no.nav.pensjon.brev.template.OutlinePhrase
import no.nav.pensjon.brev.template.dsl.OutlineOnlyScope
import no.nav.pensjon.brev.template.dsl.text

object Inntektstak : OutlinePhrase<LangBokmalNynorsk>() {
    override fun OutlineOnlyScope<LangBokmalNynorsk, Unit>.template() {
        title1 {
            text(
                bokmal { +"Inntekt som medfører at uføretrygden ikke blir utbetalt (inntektstak)" },
                nynorsk { +"Inntekt som fører til at uføretrygda ikkje blir utbetalt (inntektstak)" }
            )
        }
        paragraph {
            text(
                bokmal { +"Overstiger årsinntekten 80 prosent av oppjustert inntekt før uførhet, faller hele utbetalingen av uføretrygd bort for det aktuelle kalenderåret. Dette gjelder uavhengig av om du har 100 prosent uføretrygd eller er gradert ufør." },
                nynorsk { +"Overstig årsinntekta 80 prosent av oppjustert inntekt før uførleik, fell heile utbetalinga av uføretrygd bort for det aktuelle kalenderåret. Dette gjeld uavhengig av om du har 100 prosent uføretrygd eller er gradert ufør." }
            )
        }
    }
}
