package no.nav.pensjon.brev.maler.klagebrev

import no.nav.pensjon.brev.api.model.Sakstype
import no.nav.pensjon.brev.api.model.Sakstype.Companion.pensjon
import no.nav.pensjon.brev.api.model.TemplateDescription.Brevkontekst.*
import no.nav.pensjon.brev.api.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder.Redigerbar.*
import no.nav.pensjon.brev.maler.FeatureToggles
import no.nav.pensjon.brev.maler.fraser.common.Constants.KLAGE_URL
import no.nav.pensjon.brev.maler.fraser.common.Constants.KONTAKT_URL
import no.nav.pensjon.brev.maler.fraser.common.Constants.NAV_KONTAKTSENTER_OPEN_HOURS
import no.nav.pensjon.brev.maler.fraser.common.Constants.navKontaktsenterPensjon
import no.nav.pensjon.brev.maler.fraser.common.Felles.fulltNavn
import no.nav.pensjon.brev.model.Brevkategori.*
import no.nav.pensjon.brev.model.format
import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Text.FontType.BOLD
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brev.template.saksbehandlervalg
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import no.nav.pensjon.brevbaker.api.model.selectors.brevbakerFelles.bruker
import no.nav.pensjon.brevbaker.api.model.selectors.brevbakerFelles.bruker.foedselsnummer
import kotlin.collections.Set


@TemplateModelHelpers
object KlageOrienteringOmSaksbehandlingstidPE : RedigerbarTemplate<EmptyRedigerbarBrevdata> {

    override val featureToggle = FeatureToggles.brevmalKlageOrienteringOmSaksbehandlingstid.toggle

    override val kode = PE_KLAGE_ORIENTERING_OM_SAKSBEHANDLINGSTID
    override val kategori = KLAGE_OG_OMGJOERING
    override val brevkontekst = ALLE
    override val sakstyper: Set<Sakstype> = pensjon

    override val template = createTemplate(
        languages = languages(Bokmal),
        letterMetadata = LetterMetadata(
            displayTitle = "Klage - orientering om saksbehandlingstid",
            distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
        )


    ) {
        val harFullmektig = saksbehandlervalg("harFullmektig", "Klageren har fullmektig").bool()
        val foreloepigVedtak = saksbehandlervalg("foreloepigVedtak", "Det klages på et foreløpig vedtak (utland)").bool()
        val opplysninger = saksbehandlervalg("opplysninger", "Innhente opplysninger/dokumentasjon").bool()

        title { text(bokmal { +"Klage - " + fritekst("ytelse") + " - orientering om saksbehandlingstid" }) }

        outline {

            paragraph {
                text(bokmal { +"Klageren: " }, BOLD)
                text(bokmal { +felles.bruker.fulltNavn() + " " })
                text(bokmal { +felles.bruker.foedselsnummer.format() })
            }
            showIf(harFullmektig) {
                paragraph {
                    text(bokmal { +"Representert ved fullmektig: " }, BOLD)
                    text(bokmal { +fritekst("Fullmektigs navn") })
                }
            }
            paragraph {
                text(bokmal { +"Klagemotpart: " }, BOLD)
                text(bokmal { +"Nav familie- og pensjonsytelser" })
            }

            paragraph {
                text(bokmal {
                    +"Vi har "
                    +fritekst("dato") + " mottatt klagen over Nav familie- og pensjonsytelser sitt vedtak av "
                    +fritekst("dato") + "."
                })
            }

            title1 { text(bokmal { +"Behandlingstid" }) }
            showIf(foreloepigVedtak) {
                paragraph {
                    text(bokmal {
                        +"Det påklagede vedtaket er et foreløpig vedtak. "
                        +"Klagen din gjelder spørsmål som vi ikke kan ta stilling til før vi har fått nødvendig informasjon fra utlandet. "
                        +"Når vi har mottatt denne informasjonen vil vi se på saken din på nytt. "
                        +"Du vil få beskjed fra oss om resultatet i saken når det er klart."
                    })
                }
            }.orShow {
                paragraph {
                    text(bokmal {
                        +"Saksbehandlingstiden er vanligvis " + fritekst("antall dager/uker/måneder") + ". "
                        +"Hvis saken din ikke er ferdigbehandlet av oss i løpet av denne tiden, vil du få nærmere beskjed."
                    })
                }
            }

            showIf(opplysninger) {
                title1 { text(bokmal { +"Du må sende oss opplysninger" }) }
                paragraph {
                    text(bokmal {
                        +"For å kunne ta stilling til klagen din, "
                        +fritekst("beskriv hva vi har behov for av opplysninger/dokumentasjon") + "."
                    })
                }
                paragraph {
                    text(bokmal {
                        +"Du kan logge deg inn på $KONTAKT_URL og sende skriftlig melding der. "
                        +"Hvis du ønsker å ettersende dokumentasjon, kan du gå til $KLAGE_URL og trykke på " + quoted("Ettersend dokumentasjon") + " for det saken gjelder."
                    })
                }
                paragraph {
                    text(bokmal {
                        +"Vi ber om at du sender oss opplysningene innen "
                        +fritekst("antall") + " uker fra du mottok dette brevet. "
                        +"Hvis det er nødvendig, kan du få lenger svarfrist ved å kontakte oss. "
                        +"Du kan enten logge deg inn på $KONTAKT_URL og sende skriftlig forespørsel der, eller ringe oss på telefon $navKontaktsenterPensjon hverdager mellom kl. $NAV_KONTAKTSENTER_OPEN_HOURS."
                    })
                }
                paragraph {
                    text(bokmal {
                        +"Hvis du ikke sender oss de nødvendige opplysningene innen fristen, vil klagen bli behandlet med grunnlag i "
                        +fritekst("de opplysningene / den dokumentasjonen") + " vi har."
                    })
                }
            }

            title1 { text(bokmal { +"Meld fra om endringer" }) }
            paragraph {
                text(bokmal {
                    +"Vi ber om at du holder oss orientert om forhold som kan ha betydning for avgjørelsen av saken din. "
                    +"Det kan være endringer i medisinske forhold, arbeid, inntekt, sivilstand og lignende."
                })
            }
        }
    }
}
