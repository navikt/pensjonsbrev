package no.nav.pensjon.brev.maler.klagebrev

import no.nav.pensjon.brev.api.model.Sakstype
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder
import no.nav.pensjon.brev.maler.FeatureToggles
import no.nav.pensjon.brev.maler.fraser.common.Constants.KLAGE_URL
import no.nav.pensjon.brev.maler.fraser.common.Constants.KONTAKT_URL
import no.nav.pensjon.brev.maler.fraser.common.Constants.NAV_KLAGEINSTANS
import no.nav.pensjon.brev.maler.fraser.common.Constants.SAKSBEHANDLINGSTID_URL
import no.nav.pensjon.brev.maler.fraser.common.Felles
import no.nav.pensjon.brev.maler.fraser.common.Felles.fulltNavn
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.Barnetillegg
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.BeregningAvUfoeretrygd
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.EoesArtikkel57
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.FastsettelseIFUIEU
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.FastsettelseIFUIEU.*
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.FastsettelseUfoeregrad
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.HensiktsmessigBehandlingOgArbeidsrettedeTiltak
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.HensiktsmessigBehandlingOgArbeidsrettedeTiltak.HensiktsmessigBehandlingOgArbeidsrettedeTiltakValg
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.HovedAarsakTilSykdom
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.HovedregelForMedlemskap
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.InnvilgetUfoeretrygd
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.KlagersAnfoersler
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.KlippInnFraVedtak
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.Medlemskap
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.NedsattInntekstsevne
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.NedsattInntekstsevne.NedsattInntektsevneValg
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.OppholdIinstitusjon
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.OversittetKlagefrist
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.ReduksjonAvBarnetillegg
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.ReduksjonPaaGrunnAvInntekt
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.Straffegjennomfoering
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.Tilbakekreving
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.Trygdetid
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.Ufoeretidspunkt
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.UngUfoer
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.ViHarVurdertKlagen
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.Virkningstidspunkt
import no.nav.pensjon.brev.maler.klagebrev.tekstNAY.OversendelsesbrevTilKlageinstansTekst.Yrkesskade
import no.nav.pensjon.brev.model.Brevkategori
import no.nav.pensjon.brev.model.format
import no.nav.pensjon.brev.template.Language
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.expression.and
import no.nav.pensjon.brev.template.dsl.expression.notNull
import no.nav.pensjon.brev.template.dsl.expression.or
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brev.template.saksbehandlervalg
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import no.nav.pensjon.brevbaker.api.model.selectors.brevbakerFelles.bruker
import no.nav.pensjon.brevbaker.api.model.selectors.brevbakerFelles.bruker.foedselsnummer

@TemplateModelHelpers
object OversendelsesbrevTilKlageinstansUT : RedigerbarTemplate<EmptyRedigerbarBrevdata> {

    override val featureToggle = FeatureToggles.brevmalKlageOversendelsesbrevTilKlageinstansUT.toggle

    override val kode = Pesysbrevkoder.Redigerbar.UT_KLAGE_OVERSENDELSESBREV_TIL_KLAGEINSTANS
    override val kategori = Brevkategori.KLAGE_OG_OMGJOERING
    override val brevkontekst = TemplateDescription.Brevkontekst.ALLE
    override val sakstyper = setOf(Sakstype.UFOREP, Sakstype.ALDER)

    override val template = createTemplate(
        languages = languages(Language.Bokmal),
        letterMetadata = LetterMetadata(
            displayTitle = "Klage - oversendelse til Nav klageinstans",
            distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
        )
    ) {
        val oversittetKlagefrist = saksbehandlervalg("oversittetKlagefrist", "Fvl. § 31 Oversittet klagefrist").bool()
        val medlemskap = saksbehandlervalg("medlemskap", "§ 12-2 Medlemskap").bool()
        val hensiktsmessigBehandlingOgArbeidsrettedeTiltak = saksbehandlervalg("hensiktsmessigBehandlingOgArbeidsrettedeTiltak", "§ 12-5 Hensiktsmessig behandling og arbeidsrettede tiltak").bool()
        val hovedAarsakTilSykdom = saksbehandlervalg("hovedAarsakTilSykdom", "§ 12-6 Hovedårsak til sykdom").bool()
        val nedsattInntekstsevne = saksbehandlervalg("nedsattInntekstsevne", "§ 12-7 Nedsatt innteksevne").bool()
        val ufoeretidspunkt = saksbehandlervalg("ufoeretidspunkt", "§ 12-8 Uføretidspunkt").bool()
        val fastsettelseInntekt = saksbehandlervalg("fastsettelseInntekt", "§ 12-9 Fastsettelse av Inntekt").bool()
        val fastsettelseUfoeregrad = saksbehandlervalg("fastsettelseUfoeregrad", "§ 12-10 Fastsettelse av Uføregrad").bool()
        val beregningAvUfoeretrygd = saksbehandlervalg("beregningAvUfoeretrygd", "§ 12-11 Beregning av uføretrygd").bool()
        val trygdetid = saksbehandlervalg("trygdetid", "§ 12-12 Trygdetid").bool()
        val ungufoer = saksbehandlervalg("ungufoer", "§ 12-13 Ung ufør").bool()
        val reduksjonPaaGrunnAvInntekt = saksbehandlervalg("reduksjonPaaGrunnAvInntekt", "§ 12-14 Reduksjon på grunn av inntekt").bool()
        val barnetillegg = saksbehandlervalg("barnetillegg", "§ 12-15 Barnetillegg").bool()
        val reduksjonAvBarnetillegg = saksbehandlervalg("reduksjonAvBarnetillegg", "§ 12-16 Reduksjon av barnetillegg").bool()
        val yrkesskade = saksbehandlervalg("yrkesskade", "§ 12-17 Yrkesskade").bool()
        val oppholdIinstitusjon = saksbehandlervalg("oppholdIinstitusjon", "§ 12-19 Opphold i institusjon").bool()
        val straffegjennomfoering = saksbehandlervalg("straffegjennomfoering", "§ 12-20 Straffegjennomføring").bool()
        val virkningstidspunkt = saksbehandlervalg("virkningstidspunkt", "§ 22-12/22-13 Virkningstidspunkt").bool()
        val tilbakekreving = saksbehandlervalg("tilbakekreving", "§ 22-15 Tilbakekreving").bool()
        val eosArtikkel57 = saksbehandlervalg("eosArtikkel57", "EØS-trygdeforordningen artikkel 57 Trygdetid eller botid under ett år").bool()
        val ufoeretidspunktMedregnes = saksbehandlervalg("ufoertidspunktMedregnes", "Klager har anført at tid etter uføretidspunktet skal medregnes").bool()

        val avslagsbegrunnelseParagraf12_5 = saksbehandlervalg("avslagsbegrunnelseParagraf12_5", "Velg avslagsbegrunnelse:").enum<HensiktsmessigBehandlingOgArbeidsrettedeTiltakValg>()
        val avslagsbegrunnelseParagraf12_7 = saksbehandlervalg("avslagsbegrunnelseParagraf12_7", "Velg avslagsbegrunnelse:").enum<NedsattInntektsevneValg>()
        val avslagsbegrunnelseParagraf12_9 = saksbehandlervalg("avslagsbegrunnelseParagraf12_9", "Velg avslagsbegrunnelse:").enum<FastsettelseInntektValg>()
        val avslagsbegrunnelseParagraf12_13 = saksbehandlervalg("avslagsbegrunnelseParagraf12_13", "Velg avslagsbegrunnelse:").enum< UngUfoer.Ufoertidspunkt>()
        val avslagsbegrunnelseParagraf12_14 = saksbehandlervalg("avslagsbegrunnelseParagraf12_14", "Velg avslagsbegrunnelse:").enum<ReduksjonPaaGrunnAvInntekt.ReduksjonPaaGrunnAvInntektValg>()
        val avslagsbegrunnelseParagraf12_17 = saksbehandlervalg("avslagsbegrunnelseParagraf12_17", "Velg avslagsbegrunnelse:").enum<Yrkesskade.Avslag>()

        title { text(bokmal { +"Oversendelse til $NAV_KLAGEINSTANS - Uføretrygd" }) }

        outline {

            paragraph {
                text(bokmal { +"Klager: " })
                text(bokmal { +felles.bruker.fulltNavn() + " " })
                text(bokmal { +felles.bruker.foedselsnummer.format() })
            }

            paragraph {
                text(bokmal {
                    +"Vi viser til din klage av "
                    +fritekst("dato") + " på vedtak av "
                    +fritekst("dato") + "."
                })
            }
            paragraph { text(bokmal { +"Vi har vurdert vedtaket vårt på nytt, men har ikke endret det." }) }
            paragraph {
                text(bokmal {
                    +"Klagesaken er derfor oversendt til $NAV_KLAGEINSTANS for behandling. "
                    +"Kopi av innstillingen vår er vedlagt nedenfor."
                })
            }
            paragraph {
                text(bokmal {
                    +"Klageinstansen vurderer alle sider av saken på selvstendig grunnlag. "
                    +"Resultatet av klagebehandlingen kan bli at vårt vedtak ikke blir endret, eller at det blir endret helt eller delvis. "
                    +"Klageinstansen kan også oppheve vedtaket vårt og sende saken tilbake til oss for helt eller delvis ny behandling. "
                })
            }
            paragraph { text(bokmal { +"Du får melding fra $NAV_KLAGEINSTANS når de har mottatt saken." }) }
            paragraph {
                text(bokmal {
                    +"Du finner oversikt over saksbehandlingstidene på $SAKSBEHANDLINGSTID_URL. "
                    +"Du får beskjed fra $NAV_KLAGEINSTANS dersom de trenger mer tid."
                })
            }
            paragraph {
                text(bokmal {
                    +"Du kan sende merknader og dokumentasjon til $NAV_KLAGEINSTANS. "
                    +"Du kan logge deg inn på $KONTAKT_URL og sende skriftlig melding der. "
                    +"Hvis du ønsker å ettersende dokumentasjon, kan du gå til $KLAGE_URL og trykke på 'Ettersend dokumentasjon' for det saken gjelder."
                })
            }

            includePhrase(Felles.HarDuSpoersmaal.ufoeretrygd)

            title1 { text(bokmal { +"Innstillingen til $NAV_KLAGEINSTANS - uføretrygd" }) }

            title1 { text(bokmal { +"Hva klagesaken gjelder" }) }

            val harBegrunnelseForBehandling =
                hensiktsmessigBehandlingOgArbeidsrettedeTiltak and avslagsbegrunnelseParagraf12_5.notNull()
            val harBegrunnelseForNedsattInntektsevne =
                nedsattInntekstsevne and avslagsbegrunnelseParagraf12_7.notNull()
            val harBegrunnelseForFastsettelseAvInntekt =
                fastsettelseInntekt and avslagsbegrunnelseParagraf12_9.notNull()
            val harBegrunnelseForInntektsreduksjon =
                reduksjonPaaGrunnAvInntekt and avslagsbegrunnelseParagraf12_14.notNull()
            val harVurderingMedKlippFraVedtak =
                medlemskap or harBegrunnelseForBehandling or hovedAarsakTilSykdom or ufoeretidspunkt or
                    harBegrunnelseForFastsettelseAvInntekt or fastsettelseUfoeregrad or beregningAvUfoeretrygd or
                    trygdetid or harBegrunnelseForInntektsreduksjon or barnetillegg or reduksjonAvBarnetillegg or
                    yrkesskade or oppholdIinstitusjon or straffegjennomfoering or virkningstidspunkt or tilbakekreving or eosArtikkel57
            val harVurderingAvVilkår = harVurderingMedKlippFraVedtak or harBegrunnelseForNedsattInntektsevne or ungufoer

            showIf(harBegrunnelseForFastsettelseAvInntekt or fastsettelseUfoeregrad) {
                includePhrase(InnvilgetUfoeretrygd)
            }
            showIf(oversittetKlagefrist or harVurderingAvVilkår) {
                includePhrase(ViHarVurdertKlagen)
                showIf(harVurderingAvVilkår) { includePhrase(KlagersAnfoersler) }
                title1 { text(bokmal { +"Vurdering av klagen" }) }
            }
            showIf(medlemskap or eosArtikkel57) { includePhrase(HovedregelForMedlemskap) }

            showIf(oversittetKlagefrist) { includePhrase(OversittetKlagefrist) }
            showIf(medlemskap) { includePhrase(Medlemskap) }
            showIf(hensiktsmessigBehandlingOgArbeidsrettedeTiltak) { includePhrase(HensiktsmessigBehandlingOgArbeidsrettedeTiltak(avslagsbegrunnelseParagraf12_5)) }
            showIf(hovedAarsakTilSykdom) { includePhrase(HovedAarsakTilSykdom) }
            showIf(nedsattInntekstsevne) { includePhrase(NedsattInntekstsevne(avslagsbegrunnelseParagraf12_7)) }
            showIf(ufoeretidspunkt) { includePhrase(Ufoeretidspunkt) }
            showIf(fastsettelseInntekt) { includePhrase(FastsettelseIFUIEU(avslagsbegrunnelseParagraf12_9)) }
            showIf(fastsettelseUfoeregrad) { includePhrase(FastsettelseUfoeregrad) }
            showIf(beregningAvUfoeretrygd) { includePhrase(BeregningAvUfoeretrygd) }
            showIf(trygdetid) { includePhrase(Trygdetid) }
            showIf(ungufoer) { includePhrase(UngUfoer(avslagsbegrunnelseParagraf12_13)) }
            showIf(reduksjonPaaGrunnAvInntekt) { includePhrase(ReduksjonPaaGrunnAvInntekt(avslagsbegrunnelseParagraf12_14)) }
            showIf(barnetillegg) { includePhrase(Barnetillegg) }
            showIf(reduksjonAvBarnetillegg) { includePhrase(ReduksjonAvBarnetillegg) }
            showIf(yrkesskade) { includePhrase(Yrkesskade(avslagsbegrunnelseParagraf12_17)) }
            showIf(oppholdIinstitusjon) { includePhrase(OppholdIinstitusjon) }
            showIf(straffegjennomfoering) { includePhrase(Straffegjennomfoering) }
            showIf(virkningstidspunkt) { includePhrase(Virkningstidspunkt) }
            showIf(tilbakekreving) { includePhrase(Tilbakekreving) }
            showIf(eosArtikkel57) { includePhrase(EoesArtikkel57(ufoeretidspunktMedregnes)) }

            showIf(harVurderingMedKlippFraVedtak or nedsattInntekstsevne or (ungufoer and avslagsbegrunnelseParagraf12_13.notNull())) {
                includePhrase(KlippInnFraVedtak)
            }

            paragraph { text(bokmal { +"Klagen har ikke ført til at vedtak blir endret." }) }
            paragraph { text(bokmal { +"Vedtaket opprettholdes og klagen oversendes til $NAV_KLAGEINSTANS for videre behandling." }) }
        }
    }
}


