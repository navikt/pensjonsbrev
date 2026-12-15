package no.nav.pensjon.brev.ufore.maler.innhentingopplysninger.bruker

import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Language.Nynorsk
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brev.ufore.api.model.Ufoerebrevkoder.Redigerbar.UT_INNH_OPPL_STYREVERV
import no.nav.pensjon.brev.ufore.api.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.ufore.api.model.maler.Sakstype
import no.nav.pensjon.brev.ufore.maler.Brevkategori
import no.nav.pensjon.brev.ufore.maler.fraser.Constants.ETTERSENDE_URL
import no.nav.pensjon.brev.ufore.maler.fraser.Constants.NAV_URL
import no.nav.pensjon.brev.ufore.maler.fraser.Constants.SOKNAD_URL
import no.nav.pensjon.brev.ufore.maler.fraser.Felles
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

@TemplateModelHelpers
object Styreverv : RedigerbarTemplate<EmptyRedigerbarBrevdata> {
    override val kode = UT_INNH_OPPL_STYREVERV
    override val kategori = Brevkategori.INNHENTE_OPPLYSNINGER
    override val brevkontekst = TemplateDescription.Brevkontekst.SAK
    override val sakstyper = setOf(Sakstype.UFOREP)

    override val template = createTemplate(
        languages = languages(Bokmal, Nynorsk),
        letterMetadata = LetterMetadata(
            displayTitle = "Innhenting av opplysninger om styreverv",
            distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
        ),
    ) {
        title {
            text(
                bokmal { +"Innhenting av opplysninger om styreverv" },
                nynorsk { +"Innhenting av opplysningar om styreverv" },
            )
        }
        outline {
            paragraph {
                text(
                    bokmal { +"Vi har mottatt søknaden din om uføretrygd." },
                    nynorsk { +"Vi har motteke søknaden din om uføretrygd." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Det kan se ut som at du har styreverv i " + fritekst("Navn") + ". Vi har derfor behov for ytterligere opplysninger for å vurdere inntektsevnen din." },
                    nynorsk { +"Det kan sjå ut som at du har styreverv i " + fritekst("Namn") + ". Vi har derfor behov for ytterlegare opplysningar for å vurdere inntektsevna di." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Vi ber deg oppgi følgende:" },
                    nynorsk { +"Vi ber deg oppgi følgjande:" },
                )
                list {
                    item {
                        text(
                            bokmal { +"arbeidsoppgavene du utfører i vervet" },
                            nynorsk { +"arbeidsoppgåvene du utfører i vervet" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"hva du har mottatt i styrehonorar eller annen godtgjørelse" },
                            nynorsk { +"kva du har motteke i styrehonorar eller annan godtgjersle" },
                        )
                    }
                    item {
                        text(
                            bokmal { +"fremtidig styrehonorar eller annen godtgjørelse" },
                            nynorsk { +"framtidig styrehonorar eller annan godtgjersle" },
                        )
                    }
                }
            }
            paragraph {
                text(
                    bokmal { +"Du kan oppgi opplysningene via skriv til oss funksjonen på $NAV_URL. Du kan også sende et fritekstbrev digitalt eller i posten. Det er enklest og raskest å ettersende digitalt. Du finner veiledning på våre nettsider $SOKNAD_URL eller $ETTERSENDE_URL." },
                    nynorsk { +"Du kan oppgi opplysningane via skriv til oss funksjonen på $NAV_URL. Du kan òg sende eit fritekstbrev digitalt eller i posten. Det er enklast og raskast å ettersende digitalt. Du finn rettleiing på nettsidene våre $SOKNAD_URL eller $ETTERSENDE_URL." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Vi ber om at opplysningene sendes oss innen " + fritekst("2 uker fram i tid") + "." },
                    nynorsk { +"Vi ber om at opplysningane blir sende oss innan " + fritekst("2 veker fram i tid") + "." },
                )
            }
            includePhrase(Felles.RettTilInnsyn)
            includePhrase(Felles.HarDuSporsmal)
        }
    }
}
