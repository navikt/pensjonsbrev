package no.nav.pensjon.brev.maler

import no.nav.brev.brevbaker.AllTemplates
import no.nav.pensjon.brev.api.model.maler.AutobrevData
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevdata
import no.nav.pensjon.brev.maler.adhoc.*
import no.nav.pensjon.brev.maler.adhoc.fullmakterbprof.AdHocVarselUgyldiggjoringFullmaktsgiver
import no.nav.pensjon.brev.maler.adhoc.fullmakterbprof.AdHocVarselUgyldiggjoringFullmektig
import no.nav.pensjon.brev.maler.klagebrev.AnkeOrienteringOmSaksbehandling
import no.nav.pensjon.brev.maler.klagebrev.AnkeTilsvarTilAnkendePart
import no.nav.pensjon.brev.maler.klagebrev.KlageBegrunnelseForVedtakUT
import no.nav.pensjon.brev.maler.klagebrev.KlageBeslutningOmAaIkkeGjoereOmVedtaketUT
import no.nav.pensjon.brev.maler.klagebrev.KlageBeslutningOmVedtaketSkalIverksettesPE
import no.nav.pensjon.brev.maler.klagebrev.KlageInnhentingAvOpplysningerUT
import no.nav.pensjon.brev.maler.klagebrev.KlageOrienteringOmOversendelseTilKlageinstans
import no.nav.pensjon.brev.maler.klagebrev.KlageOrienteringOmSaksbehandlingstidPE
import no.nav.pensjon.brev.maler.klagebrev.KlageUtsattKlagefristUT
import no.nav.pensjon.brev.maler.klagebrev.KlageVedtakAvvisningAvKlagePE
import no.nav.pensjon.brev.maler.klagebrev.KlageVedtakAvvisningAvKlageUT
import no.nav.pensjon.brev.maler.klagebrev.OrienteringOmSvartidKlageUT
import no.nav.pensjon.brev.maler.klagebrev.OversendelsesbrevTilKlageinstansPE
import no.nav.pensjon.brev.maler.klagebrev.OversendelsesbrevTilKlageinstansUT
import no.nav.pensjon.brev.maler.legacy.gjenlevendepensjon.AvslagGjenlevendepensjon
import no.nav.pensjon.brev.maler.legacy.gjenlevendepensjon.AvslagGjenlevendepensjonUtland
import no.nav.pensjon.brev.maler.legacy.gjenlevendepensjon.InnvilgelseGjenlevendepensjonBosattNorgeEtterUtland
import no.nav.pensjon.brev.maler.legacy.gjenlevendepensjon.OpphoerGjenlevendepensjon
import no.nav.pensjon.brev.maler.redigerbar.*
import no.nav.pensjon.brev.maler.ufore.endring.EndretUfoeretrygdPGAInntektRedigerbar
import no.nav.pensjon.brev.maler.ufore.endring.EndretUfoeretrygdPGAInntektAuto
import no.nav.pensjon.brev.maler.ufore.endring.EndretUforetrygdPGAInntektNesteArAuto
import no.nav.pensjon.brev.maler.ufore.endring.EndretUforetrygdPGAInntektNesteArRedigerbar
import no.nav.pensjon.brev.maler.ufore.adhoc.FeilBelopInntekstendringsbrev.FeilBelopInntekstendringsbrev
import no.nav.pensjon.brev.maler.ufore.adhoc.FeilBelopInntekstendringsbrev_AvkortetTil0.FeilBelopInntekstendringsbrev_AvkortetTil0
import no.nav.pensjon.brev.maler.ufore.hvilenderett.HvilendeRettInfo4Aar
import no.nav.pensjon.brev.maler.ufore.hvilenderett.HvilendeRettMidlertidigOppHoer
import no.nav.pensjon.brev.maler.ufore.hvilenderett.HvilendeRettOppHoer
import no.nav.pensjon.brev.maler.ufore.hvilenderett.HvilendeRettVarselOpphoer
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.minstesats.ReverseringLavereMinstesatsAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.oktbunnfradrag.VedtakOmEndringBTEPSOktoberAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmEndringBarnetilleggEPSAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.minstesats.VedtakOmEndringBarnetilleggEPSRevAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.minstesats.VedtakOmLavereMinstesatsAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmLavereReduksjonsprosentAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.oktbunnfradrag.VedtakOmOktBunnfradragAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.oktbunnfradrag.VedtakOmOktFribelopAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmOktMinsteIFUAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmOktMinsteIFULavereReduksjonsprosentAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.minstesats.ReverseringLavereMinstesatsRedigerbar
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.oktbunnfradrag.VedtakOmEndringBTEPSRedigerbar
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.minstesats.VedtakOmLavereMinstesatsRedigerbar
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmLavereReduksjonsprosentRedigerbar
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.oktbunnfradrag.VedtakOmOktBunnfradragRedigerbar
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.oktbunnfradrag.VedtakOmOktFribelopRedigerbar
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmOktMinsteIFULavereReduksjonsprosentRedigerbar
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmOktMinsteIFURedigerbar
import no.nav.pensjon.brev.maler.ufore.etteroppgjor.ForhaandsvarselEtteroppgjoerUfoeretrygdAuto
import no.nav.pensjon.brev.maler.ufore.barnetillegg.OpphoerBarnetilleggAuto
import no.nav.pensjon.brev.maler.ufore.UfoerOmregningEnslig
import no.nav.pensjon.brev.maler.ufore.UngUfoerAuto
import no.nav.pensjon.brev.maler.ufore.avslag.AvslagUfoerepensjonRedigerbar
import no.nav.pensjon.brev.maler.ufore.barnetillegg.EPSEndringIBarnetilleggAuto
import no.nav.pensjon.brev.maler.ufore.barnetillegg.EPSEndringIBarnetilleggRedigerbar
import no.nav.pensjon.brev.maler.ufore.barnetillegg.EndretBarnetilleggUfoerertrygdAuto
import no.nav.pensjon.brev.maler.ufore.diverse.BekreftelsePaaUfoeretrygdRedigerbar
import no.nav.pensjon.brev.maler.ufore.diverse.EndretUforetrygdPGAOpptjeningLegacy
import no.nav.pensjon.brev.maler.ufore.diverse.InformasjonOmSaksbehandlingstidUTRedigerbar
import no.nav.pensjon.brev.maler.ufore.diverse.OmregningUfoerepensjonTilUfoeretrygdRedigerbar
import no.nav.pensjon.brev.maler.ufore.diverse.VedtakBlankMalRedigerbar
import no.nav.pensjon.brev.maler.ufore.diverse.VedtakOmEtterbetalingOpphor2026Redigerbar
import no.nav.pensjon.brev.maler.ufore.endring.EndringUforetrygdRedigerbar
import no.nav.pensjon.brev.maler.ufore.endring.EndringUforetrygdRedigerbarV2
import no.nav.pensjon.brev.maler.ufore.endring.OktBunnfradragNesteArRedigerbar
import no.nav.pensjon.brev.maler.ufore.endring.bunnfradragNesteAr.InntektOgAldersovergangNesteArAuto
import no.nav.pensjon.brev.maler.ufore.endring.bunnfradragNesteAr.InntektOgAldersovergangNesteArRedigerbar
import no.nav.pensjon.brev.maler.ufore.endring.bunnfradragNesteAr.OktBunnfradragNesteArAuto
import no.nav.pensjon.brev.maler.ufore.etteroppgjor.EtteroppgjoerEtterbetalingAutoLegacy
import no.nav.pensjon.brev.maler.ufore.innvilgelse.InnvilgelseUforetrygdBosattNorgeEtterUtlandRedigerbar
import no.nav.pensjon.brev.maler.ufore.innvilgelse.InnvilgelseUforetrygdMedEndringRedigerbar
import no.nav.pensjon.brev.maler.ufore.innvilgelse.InnvilgelseUforetrygdMellombehandlingRedigerbar
import no.nav.pensjon.brev.maler.ufore.innvilgelse.InnvilgelseUforetrygdRedigerbar
import no.nav.pensjon.brev.maler.ufore.innvilgelse.InnvilgelseUforetrygdTrygdeavtaleRedigerbar
import no.nav.pensjon.brev.maler.ufore.innvilgelse.InnvilgelseUforetrygdUtlandRedigerbar
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmEtterbetalingOpphor2026Auto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmEtterbetalingOpphor2026LavereReduksjonsprosentAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.VedtakOmEtterbetalingOpphor2026OktIfuAuto
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.oktbunnfradrag.VedtakOmOktBunnfradragInstAuto
import no.nav.pensjon.brev.maler.ufore.uforegrad.OkningUforegradRedigerbar
import no.nav.pensjon.brev.maler.ufore.uforegrad.OkningUforegradRedigerbarV2
import no.nav.pensjon.brev.maler.ufore.utland.DelvisEksportAvUforetrygdRedigerbar
import no.nav.pensjon.brev.maler.vedlegg.alltidValgbare.skjemaForBankopplysninger
import no.nav.pensjon.brev.template.AlltidValgbartVedlegg
import no.nav.pensjon.brev.template.AutobrevTemplate
import no.nav.pensjon.brev.template.RedigerbarTemplate

object ProductionTemplates : AllTemplates {
    private val autobrev: Set<AutobrevTemplate<AutobrevData>> = setOf(
        AdHocVarselUgyldiggjoringFullmaktsgiver,
        AdHocVarselUgyldiggjoringFullmektig,
        AdhocFeilEtteroppgjoer2023,
        AdhocInformasjonHvilendeRett4Aar,
        AdhocInformasjonOpphorGjenlevendepensjon,
        AdhocMidlertidigOpphoerHvilenderett10Aar,
        AdhocUfoeretrygdEtterbetalingDagpenger,
        AdhocUfoeretrygdKombiDagpenger,
        AdhocUfoeretrygdKombiDagpengerInntektsavkorting,
        AdhocUfoeretrygdVarselOpphoerEktefelletillegg,
        AdhocVarselOpphoerMedHvilendeRett,
        EndretBarnetilleggUfoerertrygdAuto,
        EndretUfoeretrygdPGAInntektAuto,
        EndretUforetrygdPGAInntektNesteArAuto,
        EndretUforetrygdPGAOpptjeningLegacy,
        VedtakOmEtterbetalingOpphor2026Auto,
        VedtakOmEtterbetalingOpphor2026OktIfuAuto,
        VedtakOmEtterbetalingOpphor2026LavereReduksjonsprosentAuto,
        EtteroppgjoerEtterbetalingAutoLegacy,
        ForhaandsvarselEtteroppgjoerUfoeretrygdAuto,
        OmsorgEgenAuto,
        OpphoerBarnetilleggAuto,
        OpptjeningVedForhoeyetHjelpesats,
        UfoerOmregningEnslig,
        UngUfoerAuto,
        FeilBelopInntekstendringsbrev,
        FeilBelopInntekstendringsbrev_AvkortetTil0,
        HvilendeRettInfo4Aar,
        HvilendeRettMidlertidigOppHoer,
        HvilendeRettOppHoer,
        HvilendeRettVarselOpphoer,
        VedtakOmLavereMinstesatsAuto,
        VedtakOmOktBunnfradragAuto,
        VedtakOmOktBunnfradragInstAuto,
        VedtakOmOktFribelopAuto,
        VedtakOmOktMinsteIFUAuto,
        VedtakOmLavereReduksjonsprosentAuto,
        VedtakOmOktMinsteIFULavereReduksjonsprosentAuto,
        VedtakOmEndringBarnetilleggEPSAuto,
        ReverseringLavereMinstesatsAuto,
        VedtakOmEndringBarnetilleggEPSRevAuto,
        VedtakOmEndringBTEPSOktoberAuto,
        EPSEndringIBarnetilleggAuto,
        OktBunnfradragNesteArAuto,
        InntektOgAldersovergangNesteArAuto
    )

    private val redigerbare: Set<RedigerbarTemplate<out RedigerbarBrevdata<*>>> = setOf(
        AnkeOrienteringOmSaksbehandling,
        AnkeTilsvarTilAnkendePart,
        AvslagGjenlevendepensjon,
        AvslagGjenlevendepensjonUtland,
        AvslagUfoerepensjonRedigerbar,
        BekreftelsePaaFlyktningstatus,
        BekreftelsePaaPensjon,
        BekreftelsePaaUfoeretrygdRedigerbar,
        BrukerTestBrev,
        BrukerTestVedtaksbrev,
        DelvisEksportAvUforetrygdRedigerbar,
        EndretUfoeretrygdPGAInntektRedigerbar,
        EndretUforetrygdPGAInntektNesteArRedigerbar,
        EndringUforetrygdRedigerbar,
        EndringUforetrygdRedigerbarV2,
        ForespoerselOmDokumentasjonAvBotidINorgeEtterlatte,
        InformasjonOmGjenlevenderettigheter,
        InformasjonOmSaksbehandlingstid,
        InformasjonOmSaksbehandlingstidUTRedigerbar,
        InnhentingDokumentasjonFraBruker,
        InnhentingOpplysningerFraBruker,
        InnvilgelseGjenlevendepensjonBosattNorgeEtterUtland,
        InnvilgelseUforetrygdTrygdeavtaleRedigerbar,
        InnvilgelseUforetrygdBosattNorgeEtterUtlandRedigerbar,
        InnvilgelseUforetrygdMedEndringRedigerbar,
        InnvilgelseUforetrygdMellombehandlingRedigerbar,
        InnvilgelseUforetrygdRedigerbar,
        InnvilgelseUforetrygdUtlandRedigerbar,
        KlageBegrunnelseForVedtakUT,
        KlageBeslutningOmAaIkkeGjoereOmVedtaketUT,
        KlageBeslutningOmVedtaketSkalIverksettesPE,
        KlageInnhentingAvOpplysningerUT,
        KlageOrienteringOmOversendelseTilKlageinstans,
        KlageOrienteringOmSaksbehandlingstidPE,
        KlageUtsattKlagefristUT,
        KlageVedtakAvvisningAvKlagePE,
        KlageVedtakAvvisningAvKlageUT,
        OkningUforegradRedigerbar,
        OkningUforegradRedigerbarV2,
        OmregningUfoerepensjonTilUfoeretrygdRedigerbar,
        OmsorgEgenManuell,
        OpphoerGjenlevendepensjon,
        OrienteringOmForlengetSaksbehandlingstid,
        OrienteringOmSvartidKlageUT,
        OversendelsesbrevTilKlageinstansPE,
        OversendelsesbrevTilKlageinstansUT,
        OversettelseAvDokumenter,
        ReverseringLavereMinstesatsRedigerbar,
        SamletMeldingOmPensjonsvedtakV2,
        TilbakekrevingAvFeilutbetaltBeloep,
        VarselOmMuligAvslag,
        VarselRevurderingAvPensjon,
        VarselTilbakekrevingAvFeilutbetaltBeloep,
        VedtakAvslagPaaOmsorgsopptjening,
        VedtakBlankMalRedigerbar,
        VedtakOmEndringBTEPSRedigerbar,
        VedtakOmEtterbetalingOpphor2026Redigerbar,
        VedtakOmFjerningAvOmsorgsopptjening,
        VedtakOmInnvilgelseAvOmsorgspoeng,
        VedtakOmLavereMinstesatsRedigerbar,
        VedtakOmLavereReduksjonsprosentRedigerbar,
        VedtakOmOktBunnfradragRedigerbar,
        VedtakOmOktFribelopRedigerbar,
        VedtakOmOktMinsteIFULavereReduksjonsprosentRedigerbar,
        VedtakOmOktMinsteIFURedigerbar,
        EPSEndringIBarnetilleggRedigerbar,
        OktBunnfradragNesteArRedigerbar,
        InntektOgAldersovergangNesteArRedigerbar
    )

    override fun hentAutobrevmaler() = autobrev

    override fun hentRedigerbareMaler() = redigerbare

    override fun hentAlltidValgbareVedlegg(): Set<AlltidValgbartVedlegg<*>> = setOf(
        AlltidValgbartVedlegg(
            skjemaForBankopplysninger,
            Pesysbrevkoder.AlltidValgbareVedlegg.SKJEMA_FOR_BANKOPPLYSNINGER,
        ),
    )
}