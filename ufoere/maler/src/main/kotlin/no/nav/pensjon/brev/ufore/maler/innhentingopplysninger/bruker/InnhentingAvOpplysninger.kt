package no.nav.pensjon.brev.ufore.maler.innhentingopplysninger.bruker

import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.SaksbehandlerValgEnum
import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Text.FontType
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Language.Nynorsk
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.expression.equalTo
import no.nav.pensjon.brev.template.dsl.expression.ifElse
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brev.template.saksbehandlervalg
import no.nav.pensjon.brev.ufore.api.model.Ufoerebrevkoder
import no.nav.pensjon.brev.ufore.api.model.Ufoerebrevkoder.AlltidValgbareVedlegg.SKJEMA_FOR_BANKOPPLYSNINGER
import no.nav.pensjon.brev.ufore.api.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.ufore.api.model.maler.Sakstype
import no.nav.pensjon.brev.ufore.maler.Brevkategori
import no.nav.pensjon.brev.ufore.maler.FeatureToggles
import no.nav.pensjon.brev.ufore.maler.fraser.Felles
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

@TemplateModelHelpers
object InnhentingAvOpplysninger : RedigerbarTemplate<EmptyRedigerbarBrevdata> {
    override val kode = Ufoerebrevkoder.Redigerbar.UT_INNHENTING_AV_OPPLYSNINGER
    override val kategori = Brevkategori.INNHENTE_OPPLYSNINGER
    override val brevkontekst = TemplateDescription.Brevkontekst.SAK
    override val sakstyper = setOf(Sakstype.UFOREP)
    override val valgbareVedlegg = setOf(SKJEMA_FOR_BANKOPPLYSNINGER)
    override val featureToggle = FeatureToggles.innhentingOpplysningerForside.toggle

    override val template = createTemplate(
        languages = languages(Bokmal, Nynorsk),
        letterMetadata = LetterMetadata(
            displayTitle = "Manglende formkrav ved søknad eller klage",
            distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
        ),
    ) {
        val arsak = saksbehandlervalg("arsak", "Velg årsak:").enum<ArsakEnum>()

        title {
            text(
                bokmal { +"Vi har mottatt " + ifElse(arsak.equalTo(ArsakEnum.MANGLENDE_FORMKRAV_KLAGE), "klagen", "søknaden") + " din, dette må du gjøre" },
                nynorsk { +"Vi har motteke " + ifElse(arsak.equalTo(ArsakEnum.MANGLENDE_FORMKRAV_KLAGE), "klagen", "søknaden") + " din, dette må du gjere" },
            )
        }
        outline {
            showIf(arsak.equalTo(ArsakEnum.UNDER_18)) {
                paragraph {
                    text(
                        bokmal { +"Vi viser til søknaden din om uføretrygd. Du er under 18 år på søknadstidspunktet, og søknaden må derfor signeres av foreldre/verge for at den skal være gyldig." },
                        nynorsk { +"Vi viser til søknaden din om uføretrygd. Du er under 18 år på søknadstidspunktet, og søknaden må derfor signerast av foreldre/verje for at den skal vere gyldig." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Vi har sendt både brev, kopi av søknaden og forsideark til deg i posten." },
                        nynorsk { +"Vi har sendt både brev, kopi av søknaden og forsideark til deg i posten." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Vi ber om at du sender oss søknaden underskrevet av foresatte/verge innen to uker." },
                        nynorsk { +"Vi ber om at du sender oss søknaden underskriven av føresette/verje innan to veker." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Vi vil henlegge saken dersom vi ikke mottar etterspurt dokumentasjon innen fristen. Da må du søke om uføretrygd på nytt dersom det fortsatt er aktuelt." },
                        nynorsk { +"Vi vil leggje bort saka dersom vi ikkje mottek etterspurt dokumentasjon innan fristen. Da må du søkje om uføretrygd på nytt dersom det framleis er aktuelt." },
                    )
                }
            }.orShowIf(arsak.equalTo(ArsakEnum.UNDERSKREVET_AV_ANDRE)) {
                paragraph {
                    text(
                        bokmal { +"Vi viser til søknaden din om uføretrygd. Vi kan ikke behandle søknaden fordi du er over 18 år og søknaden ikke er skrevet under av deg." },
                        nynorsk { +"Vi viser til søknaden din om uføretrygd. Vi kan ikkje behandle søknaden fordi du er over 18 år og søknaden ikkje er skriven under av deg." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Hvis du ikke selv er i stand til å søke om uføretrygd, trenger vi dokumentasjon på at det finnes et gyldig vergeforhold eller fullmakt mellom deg og den som har underskrevet søknaden. Sender du dette, kan søknaden anses som gyldig." },
                        nynorsk { +"Dersom du ikkje sjølv er i stand til å søkje om uføretrygd, treng vi dokumentasjon på at det finst eit gyldig verjeforhold eller fullmakt mellom deg og den som har underskrive søknaden. Sender du dette, kan søknaden reknast som gyldig." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Vi har sendt både brev, kopi av søknaden og forsideark til deg i posten." },
                        nynorsk { +"Vi har sendt både brev, kopi av søknaden og forsideark til deg i posten." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Vi ber om at du sender oss søknaden underskrevet av deg selv eller bekreftelse på fullmakt/vergeforhold innen to uker." },
                        nynorsk { +"Vi ber om at du sender oss søknaden underskriven av deg sjølv eller stadfesting på fullmakt/verjeforhold innan to veker." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Vi vil henlegge saken dersom vi ikke mottar etterspurt dokumentasjon innen fristen. Da må du søke om uføretrygd på nytt dersom det fortsatt er aktuelt." },
                        nynorsk { +"Vi vil leggje bort saka dersom vi ikkje mottek etterspurt dokumentasjon innan fristen. Da må du søkje om uføretrygd på nytt dersom det framleis er aktuelt." },
                    )
                }
            }.orShowIf(arsak.equalTo(ArsakEnum.MANGLENDE_FORMKRAV_KLAGE)) {
                paragraph {
                    text(
                        bokmal { +"Vi har den " + fritekst("dato") + " mottatt klagen din over vedtaket vårt av " + fritekst("dato") + ". Klagen din er mangelfull." },
                        nynorsk { +"Vi har den " + fritekst("dato") + " motteke klagen din over vedtaket vårt av " + fritekst("dato") + ". Klagen din er mangelfull." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Det følger av forvaltningsloven § 32 at klagen skal være skriftlig og underskrevet. Klagen skal også nevne hvilket vedtak det klages på og hvilken endring som ønskes. Dersom manglene ikke blir rettet innen fristen og vilkårene for å behandle klagen ikke er oppfylt, skal klagen avvises. Dette følger av forvaltningsloven § 33." },
                        nynorsk { +"Det følgjer av forvaltningslova § 32 at klagen skal vere skriftleg og underskriven. Klagen skal også nemne kva vedtak det blir klaga på og kva endring som er ønskt. Dersom manglane ikkje blir retta innan fristen og vilkåra for å behandle klagen ikkje er oppfylte, skal klagen avvisast. Dette følgjer av forvaltningslova § 33." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +fritekst("Tilpass etter hva som er mangelen i klagen.") },
                        nynorsk { +fritekst("Tilpass etter kva som er mangelen i klagen.") },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Klagen må sendes inn til skanning sammen med vedlagte forside til adressen oppgitt på forsidearket. På nav.no kan du sende inn dokumenter elektronisk ved bruk av BankID. Det beste er om klagen sendes til oss på nytt på denne måten." },
                        nynorsk { +"Klagen må sendast inn til skanning saman med vedlagt forside til adressa oppgitt på forsidearket. På nav.no kan du sende inn dokument elektronisk ved bruk av BankID. Det beste er om klagen blir sendt til oss på nytt på denne måten." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Vi ber deg sende klagen innen " + fritekst("klagefristenes utløp/14 dager") + ". Dersom du trenger hjelp til å utforme klagen ber vi deg ta kontakt med ditt lokale Nav-kontor." },
                        nynorsk { +"Vi ber deg sende klagen innan " + fritekst("utløpet av klagefristen/14 dagar") + ". Dersom du treng hjelp til å utforme klagen ber vi deg ta kontakt med ditt lokale Nav-kontor." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Klagen din kan bli avvist dersom vi ikke mottar klagen innen fristen." },
                        nynorsk { +"Klagen din kan bli avvist dersom vi ikkje mottek klagen innan fristen." },
                    )
                }
            }.orShowIf(arsak.equalTo(ArsakEnum.MANGLENDE_UNDERSKRIFT)) {
                paragraph {
                    text(
                        bokmal { +"Vi viser til din søknad om uføretrygd. Du har ikke underskrevet søknaden." },
                        nynorsk { +"Vi viser til din søknad om uføretrygd. Du har ikkje underskrive søknaden." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Søknaden må underskrives slik at det sikres at rett person fremmer søknaden. Søknaden behandles på bakgrunn av de opplysningene som framkommer i skjemaet. Underskriften din bekrefter at disse opplysningene er korrekte." },
                        nynorsk { +"Søknaden må underskrivast slik at det blir sikra at rett person fremjar søknaden. Søknaden blir behandla på bakgrunn av dei opplysningane som kjem fram i skjemaet. Underskrifta di stadfestar at desse opplysningane er korrekte." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Vi ber deg om å underskrive på vedlagte kopi av søknadsskjemaet. Dette brevet kan du lese på Ditt Nav, men vi har sendt både brev, kopi av søknaden og forsideark til deg i posten." },
                        nynorsk { +"Vi ber deg om å underskrive på vedlagt kopi av søknadsskjemaet. Dette brevet kan du lese på Ditt Nav, men vi har sendt både brev, kopi av søknaden og forsideark til deg i posten." },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Du kan ettersende dokumentasjon digitalt eller i posten. Det er enklest og raskest å ettersende digitalt. Du finner skjemaoversikten og veiledning på våre nettsider nav.no/soknad eller nav.no/ettersende" },
                        nynorsk { +"Du kan ettersende dokumentasjon digitalt eller i posten. Det er enklast og raskast å ettersende digitalt. Du finn skjemaoversikta og rettleiing på nettsidene våre nav.no/soknad eller nav.no/ettersende" },
                    )
                }
                paragraph {
                    text(
                        bokmal { +"Dersom vi ikke mottar underskrevet søknadsskjema " },
                        nynorsk { +"Dersom vi ikkje mottek underskrive søknadsskjema " },
                    )
                    text(
                        bokmal { +"innen to uker" },
                        nynorsk { +"innan to veker" },
                        FontType.BOLD,
                    )
                    text(
                        bokmal { +" etter at du har mottatt dette brevet, vil saken henlegges. Du må da eventuelt søke på nytt." },
                        nynorsk { +" etter at du har motteke dette brevet, vil saka bli lagd bort. Du må da eventuelt søkje på nytt." },
                    )
                }
            }
            includePhrase(Felles.HarDuSporsmal)
        }
    }
}

enum class ArsakEnum(override val displayText: String) : SaksbehandlerValgEnum {
    UNDER_18("Under 18, må framsettes av foresatte/verge"),
    UNDERSKREVET_AV_ANDRE("Over 18, underskrevet av andre"),
    MANGLENDE_FORMKRAV_KLAGE("Manglende formkrav klage"),
    MANGLENDE_UNDERSKRIFT("Manglende underskrift"),
}
