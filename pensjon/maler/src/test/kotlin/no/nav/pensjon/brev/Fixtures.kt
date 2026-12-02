package no.nav.pensjon.brev

import no.nav.brev.brevbaker.LetterDataFactory
import no.nav.brev.brevbaker.SaksbehandlervalgIDSLTestImpl
import no.nav.pensjon.brev.api.model.maler.BrevbakerBrevdata
import no.nav.pensjon.brev.api.model.maler.EmptyAutobrevdata
import no.nav.pensjon.brev.api.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.api.model.maler.EmptyVedleggData
import no.nav.pensjon.brev.api.model.maler.OpptjeningVedForhoeyetHjelpesatsDto
import no.nav.pensjon.brev.api.model.maler.VedleggData
import no.nav.pensjon.brev.api.model.maler.legacy.pegruppe10.PEgruppe10
import no.nav.pensjon.brev.api.model.vedlegg.*
import no.nav.pensjon.brev.fixtures.*
import no.nav.pensjon.brev.fixtures.adhoc.fullmakterbprof.createFullmaktsgiverBprofAutoDto
import no.nav.pensjon.brev.fixtures.adhoc.fullmakterbprof.createFullmektigBprofAutoDto
import no.nav.pensjon.brev.fixtures.redigerbar.*
import no.nav.pensjon.brev.fixtures.redigerbar.createEksportAvUforetrygdDto
import no.nav.pensjon.brev.maler.redigerbar.createVedtakOmFjerningAvOmsorgsopptjeningDto
import no.nav.pensjon.brev.api.model.maler.redigerbar.OmsorgEgenManuellDto
import no.nav.pensjon.brev.maler.*
import no.nav.pensjon.brev.maler.adhoc.*
import no.nav.pensjon.brev.maler.adhoc.fullmakterbprof.AdHocVarselUgyldiggjoringFullmaktsgiver
import no.nav.pensjon.brev.maler.adhoc.fullmakterbprof.AdHocVarselUgyldiggjoringFullmektig
import no.nav.pensjon.brev.maler.example.EksempelbrevRedigerbart
import no.nav.pensjon.brev.maler.example.LetterExample
import no.nav.pensjon.brev.maler.example.TestVedleggDto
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
import no.nav.pensjon.brev.maler.klagebrev.OversendelsesbrevTilKlageinstansUT
import no.nav.pensjon.brev.maler.klagebrev.OrienteringOmSvartidKlageUT
import no.nav.pensjon.brev.maler.klagebrev.OversendelsesbrevTilKlageinstansPE
import no.nav.pensjon.brev.maler.legacy.gjenlevendepensjon.AvslagGjenlevendepensjon
import no.nav.pensjon.brev.maler.legacy.gjenlevendepensjon.AvslagGjenlevendepensjonUtland
import no.nav.pensjon.brev.maler.legacy.gjenlevendepensjon.InnvilgelseGjenlevendepensjonBosattNorgeEtterUtland
import no.nav.pensjon.brev.maler.legacy.gjenlevendepensjon.OpphoerGjenlevendepensjon
import no.nav.pensjon.brev.maler.redigerbar.*
import no.nav.pensjon.brev.maler.ufore.UfoerOmregningEnslig
import no.nav.pensjon.brev.maler.ufore.UngUfoerAuto
import no.nav.pensjon.brev.maler.ufore.adhoc.FeilBelopInntekstendringsbrev
import no.nav.pensjon.brev.maler.ufore.adhoc.FeilBelopInntekstendringsbrev_AvkortetTil0
import no.nav.pensjon.brev.maler.ufore.avslag.AvslagUfoerepensjonRedigerbar
import no.nav.pensjon.brev.maler.ufore.barnetillegg.EPSEndringIBarnetilleggAuto
import no.nav.pensjon.brev.maler.ufore.barnetillegg.EPSEndringIBarnetilleggRedigerbar
import no.nav.pensjon.brev.maler.ufore.barnetillegg.EndretBarnetilleggUfoerertrygdAuto
import no.nav.pensjon.brev.maler.ufore.barnetillegg.OpphoerBarnetilleggAuto
import no.nav.pensjon.brev.maler.ufore.diverse.*
import no.nav.pensjon.brev.maler.ufore.endring.EndretUfoeretrygdPGAInntektRedigerbar
import no.nav.pensjon.brev.maler.ufore.endring.EndretUfoeretrygdPGAInntektAuto
import no.nav.pensjon.brev.maler.ufore.endring.EndretUforetrygdPGAInntektNesteArAuto
import no.nav.pensjon.brev.maler.ufore.endring.EndretUforetrygdPGAInntektNesteArRedigerbar
import no.nav.pensjon.brev.maler.ufore.endring.EndringUforetrygdRedigerbar
import no.nav.pensjon.brev.maler.ufore.endring.OktBunnfradragNesteArRedigerbar
import no.nav.pensjon.brev.maler.ufore.endring.bunnfradragNesteAr.InntektOgAldersovergangNesteArAuto
import no.nav.pensjon.brev.maler.ufore.endring.bunnfradragNesteAr.InntektOgAldersovergangNesteArRedigerbar
import no.nav.pensjon.brev.maler.ufore.endring.bunnfradragNesteAr.OktBunnfradragNesteArAuto
import no.nav.pensjon.brev.maler.ufore.etteroppgjor.EtteroppgjoerEtterbetalingAutoLegacy
import no.nav.pensjon.brev.maler.ufore.etteroppgjor.ForhaandsvarselEtteroppgjoerUfoeretrygdAuto
import no.nav.pensjon.brev.maler.ufore.hvilenderett.HvilendeRettInfo4Aar
import no.nav.pensjon.brev.maler.ufore.hvilenderett.HvilendeRettMidlertidigOppHoer
import no.nav.pensjon.brev.maler.ufore.hvilenderett.HvilendeRettOppHoer
import no.nav.pensjon.brev.maler.ufore.hvilenderett.HvilendeRettVarselOpphoer
import no.nav.pensjon.brev.maler.ufore.innvilgelse.*
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.ifureduksjonsprosent.*
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.minstesats.*
import no.nav.pensjon.brev.maler.ufore.lovendringer2026.oktbunnfradrag.*
import no.nav.pensjon.brev.maler.ufore.uforegrad.OkningUforegradRedigerbar
import no.nav.pensjon.brev.maler.ufore.uforegrad.OkningUforegradRedigerbarV2
import no.nav.pensjon.brev.maler.ufore.utland.DelvisEksportAvUforetrygdRedigerbar
import no.nav.pensjon.brev.maler.ufore.utland.EksportAvUforetrygd
import no.nav.pensjon.brev.maler.vedlegg.createDineRettigheterOgMulighetTilAaKlageDto
import no.nav.pensjon.brev.maler.vedlegg.createOrienteringOmRettigheterOgPlikterDto
import no.nav.pensjon.brev.template.BrevTemplate
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Year
import kotlin.reflect.KClass

object Fixtures : LetterDataFactory {

    val felles = no.nav.brev.brevbaker.FellesFactory.felles

    val fellesAuto = no.nav.brev.brevbaker.FellesFactory.fellesAuto

    @Suppress("UNCHECKED_CAST")
    override fun <T : BrevbakerBrevdata> create(templateType: KClass<out BrevTemplate<T, *>>): T =
        when (templateType) {
            AdHocVarselUgyldiggjoringFullmaktsgiver::class -> createFullmaktsgiverBprofAutoDto() as T
            AdHocVarselUgyldiggjoringFullmektig::class -> createFullmektigBprofAutoDto() as T
            AdhocFeilEtteroppgjoer2023::class -> EmptyAutobrevdata as T
            AdhocInformasjonHvilendeRett4Aar::class -> EmptyAutobrevdata as T
            AdhocMidlertidigOpphoerHvilenderett10Aar::class -> EmptyAutobrevdata as T
            AdhocInformasjonOpphorGjenlevendepensjon::class -> EmptyAutobrevdata as T
            AdhocUfoeretrygdEtterbetalingDagpenger::class -> EmptyAutobrevdata as T
            AdhocUfoeretrygdKombiDagpenger::class -> EmptyAutobrevdata as T
            AdhocUfoeretrygdKombiDagpengerInntektsavkorting::class -> EmptyAutobrevdata as T
            AdhocUfoeretrygdVarselOpphoerEktefelletillegg::class -> EmptyAutobrevdata as T
            AdhocVarselOpphoerMedHvilendeRett::class -> EmptyAutobrevdata as T
            AnkeOrienteringOmSaksbehandling::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            AnkeTilsvarTilAnkendePart::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            AvslagGjenlevendepensjon::class -> createAvslagGjenlevendepensjonDto() as T
            AvslagGjenlevendepensjonUtland::class -> createAvslagGjenlevendepensjonUtlandDto() as T
            AvslagUfoerepensjonRedigerbar::class -> createAvslagUfoerepensjonDto() as T
            BekreftelsePaaFlyktningstatus::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            BekreftelsePaaPensjon::class -> createBekreftelsePaaPensjonDto() as T
            BekreftelsePaaUfoeretrygdRedigerbar::class -> createBekreftelsePaaUfoeretrygdDto() as T
            BrukerTestBrev::class -> createBrukerTestBrevDto() as T
            BrukerTestVedtaksbrev::class -> createBrukerTestVedtaksbrevDto() as T
            InntektOgAldersovergangNesteArAuto::class -> createInntektOgAldersovergangNesteArAutoDto() as T
            InntektOgAldersovergangNesteArRedigerbar::class -> createInntektOgAldersovergangNesteArRedigerbarDto() as T
            DelvisEksportAvUforetrygdRedigerbar::class -> createEndringUfoeretrygdFlyttingUtlandDto() as T
            EksempelbrevRedigerbart::class -> createEksempelbrevRedigerbartDto() as T
            EndretBarnetilleggUfoerertrygdAuto::class -> createEndretBarnetilleggUfoeretrygdDto() as T
            EndretUfoeretrygdPGAInntektAuto::class -> createEndretUTPgaInntektDtoV2() as T
            EndretUfoeretrygdPGAInntektRedigerbar::class -> createEndretUfoeretrygdPGAInntektRedigerbarDto() as T
            EndretUforetrygdPGAInntektNesteArAuto::class -> createEndretUforetrygdPGAInntektNesteArDto() as T
            EndretUforetrygdPGAInntektNesteArRedigerbar::class -> createEndretUforetrygdPGAInntektNesteArRedigerbarDto() as T
            OktBunnfradragNesteArRedigerbar::class -> createOktBunnfradragNesteArRedigerbarDto() as T
            OktBunnfradragNesteArAuto::class -> createOktBunnfradragNesteArDto() as T
            EndretUforetrygdPGAOpptjeningLegacy::class -> createEndretUforetrygdPGAOpptjeningLegacyDto() as T
            EndringUforetrygdRedigerbar::class -> createEndringUfoeretrygdDto() as T
            EtteroppgjoerEtterbetalingAutoLegacy::class -> createEtteroppgjoerEtterbetalingAuto() as T
            FeilBelopInntekstendringsbrev.FeilBelopInntekstendringsbrev::class -> EmptyAutobrevdata as T
            FeilBelopInntekstendringsbrev_AvkortetTil0.FeilBelopInntekstendringsbrev_AvkortetTil0::class -> EmptyAutobrevdata as T
            ForespoerselOmDokumentasjonAvBotidINorgeEtterlatte::class -> createForespoerselOmDokumentasjonAvBotidINorgeDto() as T
            ForhaandsvarselEtteroppgjoerUfoeretrygdAuto::class -> createForhaandsvarselEtteroppgjoerUfoeretrygdDto() as T
            HvilendeRettInfo4Aar::class -> createHvilendeRettUforetrygdDto() as T
            HvilendeRettMidlertidigOppHoer::class -> createHvilendeRettUforetrygdDto() as T
            HvilendeRettOppHoer::class -> createHvilendeRettUforetrygdDto() as T
            HvilendeRettVarselOpphoer::class -> createHvilendeRettUforetrygdDto() as T
            InformasjonOmGjenlevenderettigheter::class -> createInformasjonOmGjenlevenderettigheterDto() as T
            InformasjonOmSaksbehandlingstid::class -> createInformasjonOmSaksbehandlingstidDto() as T
            InformasjonOmSaksbehandlingstidUTRedigerbar::class -> createInformasjonOmSaksbehandlingstidUtDto() as T
            InnhentingDokumentasjonFraBruker::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            InnhentingOpplysningerFraBruker::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            InnvilgelseGjenlevendepensjonBosattNorgeEtterUtland::class -> createInnvilgelseGjenlevendepensjonBosattNorgeEtterUtlandDto() as T
            InnvilgelseUforetrygdBosattNorgeEtterUtlandRedigerbar::class -> createInnvilgelseUforetrygdBosattNorgeEtterUtlandDto() as T
            InnvilgelseUforetrygdMedEndringRedigerbar::class -> createInnvilgelseUforetrygdMedEndringDto() as T
            InnvilgelseUforetrygdMellombehandlingRedigerbar::class -> createInnvilgelseUforetrygdMellombehandlingDto() as T
            InnvilgelseUforetrygdTrygdeavtaleRedigerbar::class -> createInnvilgelseUfoeretrygdTrygdeavtaleDto() as T
            InnvilgelseUforetrygdRedigerbar::class -> createInnvilgelseUfoeretrygdDto() as T
            InnvilgelseUforetrygdUtlandRedigerbar::class -> createInnvilgelseUfoeretrygdUtlandDto() as T
            KlageBegrunnelseForVedtakUT::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            KlageBeslutningOmAaIkkeGjoereOmVedtaketUT::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            KlageBeslutningOmVedtaketSkalIverksettesPE::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            KlageInnhentingAvOpplysningerUT::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            KlageOrienteringOmOversendelseTilKlageinstans::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            KlageOrienteringOmSaksbehandlingstidPE::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            KlageUtsattKlagefristUT::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            KlageVedtakAvvisningAvKlagePE::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            LetterExample::class -> createLetterExampleDto() as T
            OkningUforegradRedigerbar::class -> createOkningUforegradDto() as T
            OkningUforegradRedigerbarV2::class -> createOkningUforegradV2Dto() as T
            OmregningUfoerepensjonTilUfoeretrygdRedigerbar::class -> createOmregningUfoerepensjonTilUfoeretrygdDto() as T
            OmsorgEgenAuto::class -> createOmsorgEgenAutoDto() as T
            OmsorgEgenManuell::class -> createOmsorgManuellDto() as T
            OpphoerBarnetilleggAuto::class -> createOpphoerBarnetilleggAutoDto() as T
            OpphoerGjenlevendepensjon::class -> createOpphoerGjenlevendepensjonDto() as T
            OpptjeningVedForhoeyetHjelpesats::class -> OpptjeningVedForhoeyetHjelpesatsDto(Year(2021), false) as T
            OrienteringOmForlengetSaksbehandlingstid::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            OrienteringOmSvartidKlageUT::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            OversendelsesbrevTilKlageinstansPE::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            OversendelsesbrevTilKlageinstansUT::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            OversettelseAvDokumenter::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            ReverseringLavereMinstesatsAuto::class -> createReverseringLavereMinstesatsAutoDto() as T
            ReverseringLavereMinstesatsRedigerbar::class -> createReverseringLavereMinstesatsRedigerbarDto() as T
            SamletMeldingOmPensjonsvedtakV2::class -> createSamletMeldingOmPensjonsvedtakV2Dto() as T
            TilbakekrevingAvFeilutbetaltBeloep::class -> createTilbakekrevingAvFeilutbetaltBeloepDto() as T
            UfoerOmregningEnslig::class -> createUfoerOmregningEnsligDto() as T
            UngUfoerAuto::class -> createUngUfoerAutoDto() as T
            VarselOmMuligAvslag::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            VarselRevurderingAvPensjon::class -> createVarselRevurderingAvPensjonDto() as T
            VarselTilbakekrevingAvFeilutbetaltBeloep::class -> createVarselTilbakekrevingAvFeilutbetaltBeloep() as T
            VedtakAvslagPaaOmsorgsopptjening::class -> createVedtakAvslagPaaOmsorgsopptjeningDto() as T
            VedtakBlankMalRedigerbar::class -> createVedtakBlankMalRedigerbarDto() as T
            VedtakOmEndringBTEPSOktoberAuto::class -> createVedtakOmEndringBarnetilleggEPSAutoDto() as T
            VedtakOmEndringBTEPSRedigerbar::class -> createVedtakOmEndringBarnetilleggEPSRedigerbarDto() as T
            VedtakOmEndringBarnetilleggEPSAuto::class -> createVedtakOmEndringBarnetilleggEPSAutoDto() as T
            VedtakOmEndringBarnetilleggEPSRevAuto::class -> createVedtakOmEndringBarnetilleggEPSAutoDto() as T
            EPSEndringIBarnetilleggRedigerbar::class -> createEPSEndringIBarnetilleggRedigerbarDto() as T
            EPSEndringIBarnetilleggAuto::class -> createEPSEndringIBarnetilleggAutoDto() as T
            VedtakOmEtterbetalingOpphor2026Auto::class -> createVedtakOmEtterbetalingOpphor2026AutoDto() as T
            VedtakOmEtterbetalingOpphor2026LavereReduksjonsprosentAuto::class -> createVedtakOmEtterbetalingOpphor2026AutoDto() as T
            VedtakOmEtterbetalingOpphor2026OktIfuAuto::class -> createVedtakOmEtterbetalingOpphor2026AutoDto() as T
            VedtakOmEtterbetalingOpphor2026Redigerbar::class -> createVedtakOmEtterbetalingOpphor2026RedigerbarDto() as T
            VedtakOmFjerningAvOmsorgsopptjening::class -> createVedtakOmFjerningAvOmsorgsopptjeningDto() as T
            VedtakOmInnvilgelseAvOmsorgspoeng::class -> createVedtakOmInnvilgelseAvOmsorgspoengDto() as T
            VedtakOmLavereMinstesatsAuto::class -> createVedtakOmLavereMinstesatsAutoDto() as T
            VedtakOmLavereMinstesatsRedigerbar::class -> createVedtakOmLavereMinstesatsRedigerbarDto() as T
            VedtakOmLavereReduksjonsprosentAuto::class -> createVedtakOmIFUReduksjonsprosentAutoDto() as T
            VedtakOmLavereReduksjonsprosentRedigerbar::class -> createVedtakOmIFUReduksjonsprosentRedigerbarDto() as T
            VedtakOmOktBunnfradragAuto::class -> createVedtakOmOktBunnfradragAutoDto() as T
            VedtakOmOktBunnfradragInstAuto::class -> createVedtakOmOktBunnfradragAutoDto() as T
            VedtakOmOktBunnfradragRedigerbar::class -> createVedtakOmOktBunnfradragRedigerbarDto() as T
            VedtakOmOktFribelopAuto::class -> createVedtakOmOktFribelopAutoDto() as T
            VedtakOmOktFribelopRedigerbar::class -> createVedtakOmOktFribelopRedigerbarDto() as T
            VedtakOmOktMinsteIFUAuto::class -> createVedtakOmIFUReduksjonsprosentAutoDto() as T
            VedtakOmOktMinsteIFULavereReduksjonsprosentAuto::class -> createVedtakOmIFUReduksjonsprosentAutoDto() as T
            VedtakOmOktMinsteIFULavereReduksjonsprosentRedigerbar::class -> createVedtakOmIFUReduksjonsprosentRedigerbarDto() as T
            VedtakOmOktMinsteIFURedigerbar::class -> createVedtakOmIFUReduksjonsprosentRedigerbarDto() as T
            EksportAvUforetrygd::class -> createEksportAvUforetrygdDto() as T
            KlageVedtakAvvisningAvKlageUT::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = SaksbehandlervalgIDSLTestImpl()) as T
            else -> throw IllegalArgumentException("Don't know how to construct: ${templateType.qualifiedName}")
        }

    @Suppress("UNCHECKED_CAST")
    override fun <T : VedleggData> createVedlegg(letterDataType: KClass<T>): T = when (letterDataType) {
        DineRettigheterOgMulighetTilAaKlageDto::class -> createDineRettigheterOgMulighetTilAaKlageDto() as T
        DineRettigheterOgPlikterUforeDto::class -> createDineRettigheterOgPlikterUforeDto() as T
        EgenerklaeringOmsorgsarbeidDto::class -> createEgenerklaeringOmsorgsarbeidDto() as T
        EmptyVedleggData::class -> EmptyVedleggData as T
        MaanedligUfoeretrygdFoerSkattDto::class -> createMaanedligUfoeretrygdFoerSkattDto() as T
        OmsorgEgenManuellDto::class -> createOmsorgManuellDto() as T
        OpplysningerBruktIBeregningUTDto::class -> createOpplysningerBruktIBeregningUTDto() as T
        OpplysningerOmEtteroppgjoeretDto::class -> createForhaandsvarselEtteroppgjoerUfoeretrygdDtoOpplysningerOmEtteroppgjoret() as T
        OrienteringOmRettigheterOgPlikterDto::class -> createOrienteringOmRettigheterOgPlikterDto() as T
        OrienteringOmRettigheterUfoereDto::class -> createOrienteringOmRettigheterUfoereDto() as T
        OversiktOverFeilutbetalingPEDto::class -> createOversiktOverFeilutbetalingPEDto() as T
        PEgruppe10::class -> createPEgruppe10() as T
        TestVedleggDto::class -> TestVedleggDto("a", "b") as T
        else -> throw IllegalArgumentException("Don't know how to construct: ${letterDataType.qualifiedName}")
    }
}