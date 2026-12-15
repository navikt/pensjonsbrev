package no.nav.pensjon.brev.ufore.maler.innhentingopplysninger.bruker

import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Text.FontType.BOLD
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Language.Nynorsk
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brev.ufore.api.model.Ufoerebrevkoder.AlltidValgbareVedlegg.SKJEMA_FOR_BANKOPPLYSNINGER
import no.nav.pensjon.brev.ufore.api.model.Ufoerebrevkoder.Redigerbar.UT_INNH_OPPL_SOK_AVTALELAND
import no.nav.pensjon.brev.ufore.api.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.ufore.api.model.maler.Sakstype
import no.nav.pensjon.brev.ufore.maler.Brevkategori
import no.nav.pensjon.brev.ufore.maler.FeatureToggles
import no.nav.pensjon.brev.ufore.maler.fraser.Felles
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import no.nav.pensjon.brevbaker.api.model.LetterMetadata.Distribusjonstype.VIKTIG

@TemplateModelHelpers
object SoknadTilAvtaleland : RedigerbarTemplate<EmptyRedigerbarBrevdata> {

    override val kode = UT_INNH_OPPL_SOK_AVTALELAND
    override val kategori = Brevkategori.INNHENTE_OPPLYSNINGER
    override val brevkontekst = TemplateDescription.Brevkontekst.SAK
    override val sakstyper = setOf(Sakstype.UFOREP)
    override val valgbareVedlegg = setOf(SKJEMA_FOR_BANKOPPLYSNINGER)

    override val featureToggle = FeatureToggles.innhentingOpplysningerForside.toggle

    override val template = createTemplate(
        languages = languages(Bokmal, Nynorsk),
        letterMetadata = LetterMetadata(
            displayTitle = "Informasjon om søknad til avtaleland",
            distribusjonstype = VIKTIG,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV
        ),
    )
    {
        title {
            text(
                bokmal { + "Søknad til avtaleland" },
                nynorsk { + "Søknad til avtaleland" },
            )
        }
        outline {
            paragraph {
                text(
                    bokmal { + "Vi viser til din søknad om uføretrygd. Vi har registrert at du har bodd i " + fritekst("land") + ". Dette er et land Norge har inngått trygdeavtale med. " },
                    nynorsk { + "Vi viser til din søknad om uføretrygd. Vi har registrert at du har budd i " + fritekst("land") + ". Dette er eit land Noreg har inngått trygdeavtale med. " },
                )
            }

            paragraph {
                text(
                    bokmal { + "Vi ber om en tilbakemelding innen " + fritekst("2 uker frem i tid") + " på om du også ønsker å søke om uføreytelse i " + fritekst("land") + " eller ikke. Dersom vi ikke mottar tilbakemelding innen fristen, antar vi at du ikke ønsker å søke om uføreytelse i avtalelandet. "},
                    nynorsk { + "Vi ber om ei tilbakemelding innan " + fritekst("2 veker fram i tid") + " på om du også ønskjer å søkje om uføreyting i " + fritekst("land") + " eller ikkje. Dersom vi ikkje mottek tilbakemelding innan fristen, går vi ut frå at du ikkje ønskjer å søke om uføreyting i avtalelandet. " },
                )
            }

            paragraph {
                text(
                    bokmal { + "Hvert land har egne vilkår og krav for rett til uføreytelser. Dersom du har spørsmål om rettigheter i avtalelandet må du kontakte trygdemyndighetene der. " },
                    nynorsk { + "Kvart land har eigne vilkår og krav for rett til uføreyting. Dersom du har spørsmål om rettar i avtalelandet må du kontakte trygdemyndigheitene der. " },
                )
            }

            paragraph {
                text(
                    bokmal { + "Det er frivillig å søke uføreytelse til avtalelandet, og dette vil ikke ha innvirkning på behandlingen av søknaden din om uføretrygd i Norge. " },
                    nynorsk { + "Det er frivillig å søkje uføreyting til avtalelandet, og dette vil ikkje ha innverknad på behandling av din søknad om uføretrygd i Noreg. " },
                )
            }


            includePhrase(Felles.HarDuSporsmal)
        }
    }
}
