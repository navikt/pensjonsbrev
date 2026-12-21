package no.nav.pensjon.brev.alder

import no.nav.brev.brevbaker.FellesFactory
import no.nav.brev.brevbaker.LetterDataFactory
import no.nav.brev.brevbaker.lagSaksbehandlervalg
import no.nav.pensjon.brev.alder.maler.AvslagUttakFoerNormertPensjonsalder
import no.nav.pensjon.brev.alder.maler.ForespoerselOmDokumentasjonAvBotidINorgeAlder
import no.nav.pensjon.brev.alder.maler.InnhentingInformasjonFraBruker
import no.nav.pensjon.brev.alder.maler.adhoc.*
import no.nav.pensjon.brev.alder.maler.adhoc.gjenlevenderett2027.*
import no.nav.pensjon.brev.alder.maler.afp.*
import no.nav.pensjon.brev.alder.maler.afpprivat.*
import no.nav.pensjon.brev.alder.maler.aldersovergang.*
import no.nav.pensjon.brev.alder.maler.aldersovergang.omregning.OmregningAlderUfore2016
import no.nav.pensjon.brev.alder.maler.aldersovergang.omregning.OmregningAlderUfore2016Auto
import no.nav.pensjon.brev.alder.maler.aldersovergang.omregning.createOmregningAlderUfore2016Dto
import no.nav.pensjon.brev.alder.maler.aldersovergang.omregning.createOmregningAlderUfore2016RedigerbarDto
import no.nav.pensjon.brev.alder.maler.avslag.AvslagForLiteTrygdetidAP
import no.nav.pensjon.brev.alder.maler.avslag.AvslagPaaGjenlevenderettIAlderspensjon
import no.nav.pensjon.brev.alder.maler.avslag.createAvslagPaaGjenlevenderettIAlderspensjon
import no.nav.pensjon.brev.alder.maler.avslag.gradsendring.*
import no.nav.pensjon.brev.alder.maler.avslag.uttak.*
import no.nav.pensjon.brev.alder.maler.createForespoerselOmDokumentasjonAvBotidINorgeAlderDto
import no.nav.pensjon.brev.alder.maler.endring.*
import no.nav.pensjon.brev.alder.maler.feilutbetaltbelop.VedtakFeilUtbetalingIngenTilbakekrevingAktsom
import no.nav.pensjon.brev.alder.maler.feilutbetaltbelop.VedtakFeilUtbetalingIngenTilbakekrevingRettsgebyr
import no.nav.pensjon.brev.alder.maler.feilutbetaltbelop.createVedtakFeilUtbetalingIngenTilbakekrevingAktsomDto
import no.nav.pensjon.brev.alder.maler.info.BekreftelseAvUtsendtKravTilUtlandet
import no.nav.pensjon.brev.alder.maler.info.afpprivatuforetrygdbrev.createAfpPrivatSokerUforeTrygdDto
import no.nav.pensjon.brev.alder.maler.info.afpprivatuforetrygdbrev.createAfpPrivatSokerUforeTrygdVedleggDto
import no.nav.pensjon.brev.alder.maler.info.afpprivatuforetrygdbrev.createUforeTrygdSokerAfpPrivatDto
import no.nav.pensjon.brev.alder.maler.info.afpprivatutforetrygdbrev.AfpPrivatSokerUforeTrygd
import no.nav.pensjon.brev.alder.maler.info.afpprivatutforetrygdbrev.UforetrygdSokerAfpPrivat
import no.nav.pensjon.brev.alder.maler.innvilgelse.InnvilgelseAvAlderspensjon
import no.nav.pensjon.brev.alder.maler.innvilgelse.InnvilgelseAvAlderspensjonAuto
import no.nav.pensjon.brev.alder.maler.innvilgelse.InnvilgelseAvAlderspensjonTrygdeavtale
import no.nav.pensjon.brev.alder.maler.sivilstand.*
import no.nav.pensjon.brev.alder.maler.sivilstand.createMaanedligPensjonFoerSkattAP2025Dto
import no.nav.pensjon.brev.alder.maler.stans.VedtakStansAlderspensjonFlyttingMellomLand
import no.nav.pensjon.brev.alder.maler.stans.createVedtakStansAlderspensjonFlyttingMellomLandDto
import no.nav.pensjon.brev.alder.maler.vedlegg.*
import no.nav.pensjon.brev.alder.maler.vedlegg.createOpplysningerOmAvdoedBruktIBeregningDto
import no.nav.pensjon.brev.alder.model.aldersovergang.InfoAldersovergangEps60AarAutoDto
import no.nav.pensjon.brev.alder.model.aldersovergang.InfoAldersovergangEps62AarAutoDto
import no.nav.pensjon.brev.alder.model.aldersovergang.Ytelse
import no.nav.pensjon.brev.alder.model.aldersovergang.YtelseType
import no.nav.pensjon.brev.alder.model.avslag.OpplysningerBruktIBeregningen
import no.nav.pensjon.brev.alder.model.endring.OpplysningerBruktIBeregningenAlderAP2025EndringPgaOpptjeningDto
import no.nav.pensjon.brev.alder.model.endring.OpplysningerBruktIBeregningenEndretUttaksgradDto
import no.nav.pensjon.brev.alder.model.info.afpprivatutforetrygdbrev.AFpPrivatSokerUforeTrygdVedleggDto
import no.nav.pensjon.brev.alder.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.alder.model.vedlegg.*
import no.nav.pensjon.brev.aldersovergang.InfoAldersovergang67AarAuto
import no.nav.pensjon.brev.api.model.maler.BrevbakerBrevdata
import no.nav.pensjon.brev.api.model.maler.EmptyAutobrevdata
import no.nav.pensjon.brev.api.model.maler.EmptyVedleggData
import no.nav.pensjon.brev.api.model.maler.VedleggData
import no.nav.pensjon.brev.fixtures.alder.*
import no.nav.pensjon.brev.fixtures.redigerbar.createAvslagForLiteTrygdetidAPDto
import no.nav.pensjon.brev.fixtures.redigerbar.createInnhentingInformasjonFraBrukerDto
import no.nav.pensjon.brev.fixtures.redigerbar.createInnvilgelseAvAlderspensjonDto
import no.nav.pensjon.brev.fixtures.redigerbar.createInnvilgelseAvAlderspensjonTrygdeavtaleDto
import no.nav.pensjon.brev.fixtures.redigerbar.createVedtakEndringAvAlderspensjonGjenlevenderettigheterDto
import no.nav.pensjon.brev.maler.vedlegg.createOrienteringOmRettigheterOgPlikterDto
import no.nav.pensjon.brev.template.BrevTemplate
import kotlin.reflect.KClass

object Fixtures : LetterDataFactory {
    val fellesAuto = FellesFactory.fellesAuto

    @Suppress("UNCHECKED_CAST")
    override fun <T : BrevbakerBrevdata> create(templateType: KClass<out BrevTemplate<T, *>>): T =
        when (templateType) {
            AdhocAFPInformasjonOekningToleransebeloep::class -> EmptyAutobrevdata as T
            AdhocAlderspensjonFraFolketrygden2::class -> EmptyAutobrevdata as T
            AdhocAlderspensjonFraFolketrygden::class -> EmptyAutobrevdata as T
            AdhocAlderspensjonGjtOpprydding::class -> createAlderspensjonGjtOppryddingAutoDto() as T
            AdhocAlderspensjonGjtVarselBrev::class -> EmptyAutobrevdata as T
            AdhocGjenlevendEtter1970::class -> EmptyAutobrevdata as T
            AdhocGjenlevendepensjonOpphoer::class -> EmptyAutobrevdata as T
            AdhocSkjermingstilleggFeilBeroertBruker::class -> EmptyAutobrevdata as T
            AdhocSkjermingstilleggFeilMottaker::class -> EmptyAutobrevdata as T
            AdhocTidligereUfoereGradertAP::class -> createAdhocTidligereUfoereGradertAPAutoDto() as T
            AdhocVarselTilBrukerForsoergingstilleggIkkeTilUtbetaling::class -> EmptyAutobrevdata as T
            AdhocVarselTilBrukerMedForsoergingstilleggTilUtbetaling::class -> EmptyAutobrevdata as T
            AfpPrivatSokerUforeTrygd::class -> createAfpPrivatSokerUforeTrygdDto() as T
            AvslagAfpGammel::class -> createAvslagAfpGammelDto() as T
            AvslagAfpPrivat::class -> createAvslagAfpPrivatDto() as T
            AvslagAfpPrivatAuto::class -> createAvslagAfpPrivatAutoDto() as T
            AvslagForLiteTrygdetidAP::class -> createAvslagForLiteTrygdetidAPDto() as T
            AvslagGradsendringFoerNormertPensjonsalder2016Auto::class -> createAvslagUttakFoerNormertPensjonsalderAP2016AutoDto() as T
            AvslagGradsendringFoerNormertPensjonsalder::class -> createAvslagUttakFoerNormertPensjonsalderDto() as T
            AvslagGradsendringFoerNormertPensjonsalderAP2016::class -> createAvslagUttakFoerNormertPensjonsalderAP2016Dto() as T
            AvslagGradsendringFoerNormertPensjonsalderAuto::class -> createAvslagUttakFoerNormertPensjonsalderAutoDto() as T
            AvslagGradsendringFoerNormertPensjonsalderFoerEttAar::class -> createAvslagGradsendringFoerNormertPensjonsalderFoerEttAarDto() as T
            AvslagGradsendringFoerNormertPensjonsalderFoerEttAarAuto::class -> createAvslagGradsendringFoerNormertPensjonsalderFoerEttAarAutoDto() as T
            AvslagPaaGjenlevenderettIAlderspensjon::class -> createAvslagPaaGjenlevenderettIAlderspensjon() as T
            AvslagUnder5AartrygdetidAuto::class -> createUnder5AarTrygdetidAutoDto() as T
            AvslagUttakFoerNormertPensjonsalder::class -> createAvslagUttakFoerNormertPensjonsalderDto() as T
            AvslagUttakFoerNormertPensjonsalderAP2016::class -> createAvslagUttakFoerNormertPensjonsalderAP2016Dto() as T
            AvslagUttakFoerNormertPensjonsalderAP2016Auto::class -> createAvslagUttakFoerNormertPensjonsalderAP2016AutoDto() as T
            AvslagUttakFoerNormertPensjonsalderAuto::class -> createAvslagUttakFoerNormertPensjonsalderAutoDto() as T
            BekreftelseAvUtsendtKravTilUtlandet::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = lagSaksbehandlervalg()) as T
            EndringAvAlderspensjonAvdodAuto::class -> createEndringAvAlderspensjonAvdodAuto() as T
            EndringAvAlderspensjonFordiDuFyller75AarAuto::class -> createEndringAvAlderspensjonFordiDuFyller75AarAutoDto() as T
            EndringAvAlderspensjonPgaGarantitillegg::class -> createEndringAvAlderspensjonGarantitilleggDto() as T
            EndringAvAlderspensjonSivilstand::class -> createEndringAvAlderspensjonSivilstandDto() as T
            EndringAvAlderspensjonSivilstandAuto::class -> createEndringAvAlderspensjonSivilstandAutoDto() as T
            EndringAvAlderspensjonSivilstandSaerskiltSats::class -> createEndringAvAlderspensjonSivilstandSaerskiltSatsDto() as T
            EndringAvUttaksgradAuto::class -> createEndringAvUttaksgradAutoDto() as T
            EndringPgaOpptjeningAuto::class -> createEndringPgaOpptjeningAutoDto() as T
            FeilUtsendingAvGjenlevenderett::class -> EmptyAutobrevdata as T
            ForespoerselOmDokumentasjonAvBotidINorgeAlder::class -> createForespoerselOmDokumentasjonAvBotidINorgeAlderDto() as T
            InfoAldersovergang67AarAuto::class -> createInfoAlderspensjonOvergang67AarAutoDto() as T
            InfoAldersovergangEps60AarAuto::class -> InfoAldersovergangEps60AarAutoDto(ytelse = Ytelse.ALDER) as T
            InfoAldersovergangEps62AarAuto::class -> InfoAldersovergangEps62AarAutoDto(ytelse = YtelseType.ALDER) as T
            InfoFyller67AarSaerskiltSats::class -> EmptyAutobrevdata as T
            InnhentingInformasjonFraBruker::class -> createInnhentingInformasjonFraBrukerDto() as T
            InnvilgelseAvAfp::class -> createInnvilgelseAvAfpDto() as T
            InnvilgelseAvAfpAuto::class -> createInnvilgelseAvAfpAutoDto() as T
            InnvilgelseAvAfpOffentligSektor::class -> createInnvilgelseAvAfpOffentligSektorDto() as T
            InnvilgelseAvAlderspensjon::class -> createInnvilgelseAvAlderspensjonDto() as T
            InnvilgelseAvAlderspensjonAuto::class -> createInnvilgelseAvAlderspensjonAutoDto() as T
            InnvilgelseAvAlderspensjonTrygdeavtale::class -> createInnvilgelseAvAlderspensjonTrygdeavtaleDto() as T
            OmregningAlderUfore2016::class -> createOmregningAlderUfore2016RedigerbarDto() as T
            OmregningAlderUfore2016Auto::class -> createOmregningAlderUfore2016Dto() as T
            UforetrygdSokerAfpPrivat::class -> createUforeTrygdSokerAfpPrivatDto() as T
            VarselAfpEtteroppgjoerForeloepig::class -> createVarselAfpEtteroppgjoerForeloepigDto() as T
            VarselAfpEtteroppgjoerForeloepigAuto::class -> createVarselAfpEtteroppgjoerForeloepigAutoDto() as T
            VarselGjpForlengetArskull6061::class -> createGjenlevenderett2027Dto() as T
            VarselGjpForlengetArskull6061Utland::class -> createGjenlevenderett2027Dto() as T
            VarselGjpForlengetArskull6270::class -> createGjenlevenderett2027Dto() as T
            VarselGjpForlengetArskull6270Utland::class -> createGjenlevenderett2027Dto() as T
            VarselGjpOpphorArskull6070::class -> createGjenlevenderett2027Dto() as T
            VarselGjpOpphorArskull6070Utland::class -> createGjenlevenderett2027Dto() as T
            VedtakAfpEtteroppgjoerEtterbetaling::class -> createVedtakAfpEtteroppgjoerEtterbetalingDto() as T
            VedtakAfpEtteroppgjoerEtterbetalingAuto::class -> createVedtakAfpEtteroppgjoerEtterbetalingAutoDto() as T
            VedtakAfpEtteroppgjoerEtterbetalingEtterSvar::class -> createVedtakAfpEtteroppgjoerEtterbetalingEtterSvarDto() as T
            VedtakAfpEtteroppgjoerIngenEndring::class -> createVedtakAfpEtteroppgjoerIngenEndringDto() as T
            VedtakAfpEtteroppgjoerIngenEndringAndreAvvik::class -> createVedtakAfpEtteroppgjoerIngenEndringAndreAvvikDto() as T
            VedtakAfpEtteroppgjoerIngenEndringAndreAvvikAuto::class -> createVedtakAfpEtteroppgjoerIngenEndringAndreAvvikAutoDto() as T
            VedtakAfpEtteroppgjoerIngenEndringAndreAvvikEtterSvar::class -> createVedtakAfpEtteroppgjoerIngenEndringAndreAvvikEtterSvarDto() as T
            VedtakAfpEtteroppgjoerIngenEndringAuto::class -> createVedtakAfpEtteroppgjoerIngenEndringAutoDto() as T
            VedtakAfpEtteroppgjoerIngenEndringEtterSvar::class -> createVedtakAfpEtteroppgjoerIngenEndringEtterSvarDto() as T
            VedtakAfpEtteroppgjoerTilbakekrevingAuto::class -> createVedtakAfpEtteroppgjoerTilbakekrevingAutoDto() as T
            VedtakAfpEtteroppgjoerTilbakekrevingNyeOpplysninger::class -> createVedtakAfpEtteroppgjoerTilbakekrevingNyeOpplysningerDto() as T
            VedtakAfpPrivatEndring::class -> createVedtakAfpPrivatEndringDto() as T
            VedtakAldersovergang67AarGarantitilleggAuto::class -> createVedtakAldersovergang67AarGarantitilleggAutoDto() as T
            VedtakEndringAFPEndretOpptjening::class -> createVedtakEndringAFPEndretOpptjeningDto() as T
            VedtakEndringAFPEndretOpptjeningAuto::class -> createVedtakEndringAFPEndretOpptjeningAutoDto() as T
            VedtakEndringAfpOffentligSektor::class -> createVedtakEndringAfpOffentligSektorDto() as T
            VedtakEndringAvAlderspensjonFordiOpptjeningErEndret::class -> createVedtakEndringAvAlderspensjonFordiOpptjeningErEndretDto() as T
            VedtakEndringAvAlderspensjonGjenlevenderettigheter::class -> createVedtakEndringAvAlderspensjonGjenlevenderettigheterDto() as T
            VedtakEndringAvAlderspensjonInstitusjonsopphold::class -> createVedtakEndringAvAlderspensjonInstitusjonsoppholdDto() as T
            VedtakEndringAvAlderspensjonInstitusjonsoppholdAuto::class -> createVedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto() as T
            VedtakEndringAvAlderspensjonInstitusjonsoppholdEPSAuto::class -> createVedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto() as T
            VedtakEndringAvUttaksgrad::class -> createVedtakEndringAvUttaksgradDto() as T
            VedtakEndringAvUttaksgradStansIkkeInitiertAvBrukerEllerVerge::class -> createVedtakEndringAvUttaksgradStansIkkeBrukerEllerVergeDto() as T
            VedtakEndringAvUttaksgradStansInitiertAvBrukerEllerVerge::class -> createVedtakEndringAvUttaksgradStansBrukerEllerVergeDto() as T
            VedtakEndringVedFlyttingMellomLand::class -> createVedtakEndringVedFlyttingMellomLandDto() as T
            VedtakFeilUtbetalingIngenTilbakekrevingAktsom::class -> createVedtakFeilUtbetalingIngenTilbakekrevingAktsomDto() as T
            VedtakFeilUtbetalingIngenTilbakekrevingRettsgebyr::class -> EmptyRedigerbarBrevdata(saksbehandlerValg = lagSaksbehandlervalg("brukerHarHattVarsel" to true, "mottattVia" to "telefon")) as T
            VedtakGjpForlengetArskull6061::class -> createGjenlevenderett2027Dto() as T
            VedtakGjpForlengetArskull6061Utland::class -> createGjenlevenderett2027Dto() as T
            VedtakGjpForlengetArskull6270::class -> createGjenlevenderett2027Dto() as T
            VedtakGjpForlengetArskull6270Utland::class -> createGjenlevenderett2027Dto() as T
            VedtakGjpOpphorArskull6070::class -> createGjenlevenderett2027Dto() as T
            VedtakGjpOpphorArskull6070Utland::class -> createGjenlevenderett2027Dto() as T
            VedtakOmOmgjoering::class -> createVedtakOmOmgjoeringDto() as T
            VedtakOmregningAFPTilEnsligPensjonistAuto::class -> createVedtakOmregningAFPTilEnsligPensjonistAutoDto() as T
            VedtakOmregningGjenlevendepensjonTilAlderspensjonAuto::class -> createVedtakOmregningGjenlevendepensjonTilAlderspensjonAutoDto() as T
            VedtakStansAlderspensjonFlyttingMellomLand::class -> createVedtakStansAlderspensjonFlyttingMellomLandDto() as T
            else -> throw IllegalArgumentException("Don't know how to construct: ${templateType.qualifiedName}")
        }

    @Suppress("UNCHECKED_CAST")
    override fun <T : VedleggData> createVedlegg(letterDataType: KClass<T>): T = when (letterDataType) {
        AFpPrivatSokerUforeTrygdVedleggDto::class -> createAfpPrivatSokerUforeTrygdVedleggDto() as T
        DineRettigheterOgMulighetTilAaKlageAfpPrivatDto::class -> createDineRettigheterOgMulighetTilAaKlageAfpPrivatDto() as T
        DineRettigheterOgMulighetTilAaKlageDto::class -> createDineRettigheterOgMulighetTilAaKlageDto() as T
        EmptyVedleggData::class -> EmptyVedleggData as T
        HvordanPensjonenErBeregnetAfpOffentligDto::class -> createHvordanPensjonenErBeregnetAfpOffentligDto() as T
        MaanedligPensjonFoerSkattAFPDto::class -> createMaanedligPensjonFoerSkattAFPDto() as T
        MaanedligPensjonFoerSkattAFPOffentligDto::class -> createMaanedligPensjonFoerSkattAFPOffentligDto() as T
        MaanedligPensjonFoerSkattAP2025Dto::class -> createMaanedligPensjonFoerSkattAP2025Dto() as T
        MaanedligPensjonFoerSkattAlderspensjonDto::class -> createMaanedligPensjonFoerSkattAlderspensjonDto() as T
        MaanedligPensjonFoerSkattDto::class -> createMaanedligPensjonFoerSkatt() as T
        OpplysningerBruktIBeregningen::class -> createOpplysningerBruktIBeregningen() as T
        OpplysningerBruktIBeregningenAlderAP2025Dto::class -> createOpplysningerBruktIBeregningAlderAP2025Dto() as T
        OpplysningerBruktIBeregningenAlderAP2025EndringPgaOpptjeningDto::class -> createOpplysningerBruktIBeregningenAlderAP2025EndringPgaOpptjeningDto() as T
        OpplysningerBruktIBeregningenAlderDto::class -> createOpplysningerBruktIBeregningAlderDto() as T
        OpplysningerBruktIBeregningenEndretUttaksgradDto::class -> createOpplysningerBruktIBeregningenEndretUttaksgradDto() as T
        OpplysningerOmAvdoedBruktIBeregningDto::class -> createOpplysningerOmAvdoedBruktIBeregningDto() as T
        OpplysningerOmBeregningenAfpDto::class -> createOpplysningerOmBeregningenAfpDto() as T
        OrienteringOmRettigheterOgPlikterDto::class -> createOrienteringOmRettigheterOgPlikterDto() as T
        OversiktOverPensjonenAfpDto::class -> createOversiktOverPensjonenAfpDto() as T
        OversiktOverPensjonenAfpPrivatDto::class -> createOversiktOverPensjonenAfpPrivatDto() as T
        DinAfpPrivatBeregningDto::class -> createDinAfpPrivatBeregningDto() as T
        else -> throw IllegalArgumentException("Don't know how to construct: ${letterDataType.qualifiedName}")
    }
}
