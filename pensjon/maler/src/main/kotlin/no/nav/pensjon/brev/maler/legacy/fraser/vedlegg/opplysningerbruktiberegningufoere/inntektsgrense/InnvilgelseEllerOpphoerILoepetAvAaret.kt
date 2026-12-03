package no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.inntektsgrense

import no.nav.pensjon.brev.template.LangBokmalNynorsk
import no.nav.pensjon.brev.template.OutlinePhrase
import no.nav.pensjon.brev.template.dsl.OutlineOnlyScope
import no.nav.pensjon.brev.template.dsl.text

object InnvilgelseEllerOpphoerILoepetAvAaret : OutlinePhrase<LangBokmalNynorsk>() {
    override fun OutlineOnlyScope<LangBokmalNynorsk, Unit>.template() {
        title1 {
            text(
                bokmal { +"Når uføretrygden innvilges eller opphører i løpet av året" },
                nynorsk { +"Når uføretrygda blir innvilga eller opphøyrer i løpet av året" }
            )
        }
        paragraph {
            text(
                bokmal { +"Dersom du har uføretrygd i deler av året (ved opphør eller innvilgelse etter 1. januar), blir fribeløp, bunnfradrag og inntektstak lavere. Dette får bare betydning for deg som har inntekt ved siden av uføretrygden." },
                nynorsk { +"Dersom du har uføretrygd i delar av året (ved opphøyr eller innvilging etter 1. januar), blir fribeløp, botnfrådrag og inntektstak lågare. Dette får berre betydning for deg som har inntekt ved sidan av uføretrygda." }
            )
        }
        paragraph {
            text(
                bokmal { +"Dersom uføretrygden din innvilges eller opphører i løpet av året, blir fribeløpet, bunnfradraget og inntektstaket beregnet ut fra hvor mange måneder du har hatt rett til uføretrygd dette året." },
                nynorsk { +"Dersom uføretrygda di blir innvilga eller opphøyrer i løpet av året, blir fribeløpet, botnfrådraget og inntektstaket berekna ut frå kor mange månader du har hatt rett til uføretrygd dette året." }
            )
        }
        paragraph {
            text(
                bokmal { +"Vi bruker den forventede inntekten din i perioden du får uføretrygd." },
                nynorsk { +"Vi brukar den forventa inntekta di i perioden du får uføretrygd." }
            )
        }
    }
}
