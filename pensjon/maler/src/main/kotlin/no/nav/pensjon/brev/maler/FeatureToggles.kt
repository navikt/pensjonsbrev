package no.nav.pensjon.brev.maler

import no.nav.pensjon.brev.api.model.FeatureToggle

enum class FeatureToggles(private val key: String) {
    // Sett inn featuretoggles her
    // val minFeature = UnleashToggle("minFeature")
    bekreftelsePaaPensjon("bekreftelsePaaPensjon"),
    brevmalAnkeOrienteringOmSaksbehandling("brevmalAnkeOrienteringOmSaksbehandling"),
    brevmalAnkeTilsvarTilAnkendePart("brevmalAnkeTilsvarTilAnkendePart"),
    brevmalAvslagGjenlevendepensjon("brevmalAvslagGjenlevendepensjon"),
    brevmalAvslagGjenlevendepensjonUtland("brevmalAvslagGjenlevendepensjonUtland"),
    brevmalAvslagUfoerepensjon("brevmalAvslagUfoerepensjon"),
    brevmalKlageVedtakAvvisningAvKlagePE("brevmalKlageVedtakAvvisningAvKlagePE"),
    brevmalInnvilgelseGjenlevendepensjonBosattNorgeEtterUtland("brevmalInnvilgelseGjenlevendepensjonBosattNorgeEtterUtland"),
    brevmalKlageBeslutningOmAaIkkeGjoereOmVedtaketUT("brevmalKlageBeslutningOmAaIkkeGjoereOmVedtaketUT"),
    brevmalKlageBegrunnelseForVedtakUT("brevmalKlageBegrunnelseForVedtakUT"),
    brevmalKlageBeslutningOmVedtaketSkalIverksettes("brevmalKlageBeslutningOmVedtaketSkalIverksettes"),
    brevmalKlageInnhentingAvOpplysningerUT("brevmalKlageInnhentingAvOpplysningerUT"),
    brevmalKlageOrienteringOmOversendelseTilKlageinstans("klageOrienteringOmOversendelseTilKlageinstans"),
    brevmalKlageOrienteringOmSaksbehandlingstid("brevmalKlageOrienteringOmSaksbehandlingstid"),
    brevmalKlageOversendelsesbrevTilKlageinstansPE("brevmalKlageOversendelsesbrevTilKlageinstansPE"),
    brevmalKlageOversendelsesbrevTilKlageinstansUT("brevmalKlageOversendelsesbrevTilKlageinstansUT"),
    brevmalKlageUtsattKlagefristUT("brevmalKlageUtsattKlagefristUT"),
    brevmalKlageVedtakAvvisningAvKlageUT("brevmalKlageVedtakAvvisningAvKlageUT"),
    brevmalOpphoerGjenlevendepensjon("brevmalOpphoerGjenlevendepensjon"),
    brevmalOrienteringOmSvartidKlageUT("brevmalOrienteringOmSvartidKlageUT"),
    brevmalUtAvslag("brevmalUtAvslag"),
    brevmalUtBosattNorgeEtterUtland("brevmalUtBosattNorgeEtterUtland"),
    brevmalUtDelvisEksport("brevmalUtDelvisEksport"),
    brevmalUtEndretPgaInntekt("brevmalUtEndretPgaInntekt"),
    brevmalUtDesemberkjoring("brevmalUtEndretPgaInntektNesteAr"),
    brevmalUtInnvilgelseMedEndring("brevmalUtInnvilgelseMedEndring"),
    brevmalUtInnvilgelseTrygdeavtale("brevmalUtInnvilgelseTrygdeavtale"),
    brevmalUtOmregningUfoerepensjonTilUfoeretrygd("brevmalOmregningUfoerepensjonTilUfoeretrygd"),
    brevmalUtVedtakBlankMal("brevmalUtVedtakBlankMal"),
    brevmalUtsattKlagefristUT("brevmalUtsattKlagefristUT"),
    brukertestbrev2025("brukertestbrev2025"),
    orienteringOmForlengetSaksbehandlingstid("orienteringOmForlengetSaksbehandlingstid"),
    oversettelseAvDokumenter("oversettelseAvDokumenter"),
    paaminnelseLeveattest("paaminnelseLeveattest"),
    samletMeldingOmPensjonsvedtak("samletMeldingOmPensjonsvedtak"),
    vedtakAvslagPaaOmsorgsopptjening("vedtakAvslagPaaOmsorgsopptjening"),
    vedtakOmFjerningAvOmsorgspoeng("vedtakOmFjerningAvOmsorgspoeng"),
    vedtakOmInnvilgelseAvOmsorgspoeng("vedtakOmInnvilgelseAvOmsorgspoeng"),
    okningUforegrad("okninguforegrad"),
    okningUforegradV2("okninguforegrad.v2"),
    epsEndringIBarnetillegg("epsEndringIBarnetillegg"),
    infoSaksbehandlingstid("infoSaksbehandlingstid");


    val toggle = FeatureToggle(key)
}