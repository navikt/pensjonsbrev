package no.nav.pensjon.brev.maler.legacy.fraser.vedlegg.opplysningerbruktiberegningufoere.barnetillegg

import no.nav.pensjon.brev.api.model.maler.legacy.pegruppe10.PEgruppe10
import no.nav.pensjon.brev.template.Expression
import no.nav.pensjon.brev.template.LangBokmalNynorsk
import no.nav.pensjon.brev.template.OutlinePhrase
import no.nav.pensjon.brev.template.dsl.OutlineOnlyScope

data class SlikBeregnerViStoerrelsenPaaBarnetilleggetDitt(
    val pe: Expression<PEgruppe10>,
    val visForklaringForBrevtype: Expression<Boolean>,
    val utelatVedDoedsfall: Expression<Boolean>,
    val erInntektsendring: Expression<Boolean>,
) : OutlinePhrase<LangBokmalNynorsk>() {
    override fun OutlineOnlyScope<LangBokmalNynorsk, Unit>.template() {
        includePhrase(StoerrelsePaaBarnetillegg_Innledning(pe, visForklaringForBrevtype, utelatVedDoedsfall))
        includePhrase(StoerrelsePaaBarnetillegg_EttBarnekull(pe, visForklaringForBrevtype, utelatVedDoedsfall, erInntektsendring))
        includePhrase(StoerrelsePaaBarnetillegg_EndringIInntekt(pe, erInntektsendring))
        includePhrase(StoerrelsePaaBarnetillegg_Fellesbarn(pe, visForklaringForBrevtype, utelatVedDoedsfall, erInntektsendring))
        includePhrase(StoerrelsePaaBarnetillegg_Serkull(pe, visForklaringForBrevtype, utelatVedDoedsfall, erInntektsendring))
    }
}
