package no.nav.pensjon.brev.ufore.maler.innhentingopplysninger.bruker

import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Language.Nynorsk
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brev.ufore.api.model.Ufoerebrevkoder.Redigerbar.UT_INNH_OPPL_ENDRING_AV_BUNNFRADRAG
import no.nav.pensjon.brev.ufore.api.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.ufore.api.model.maler.Sakstype
import no.nav.pensjon.brev.ufore.maler.Brevkategori
import no.nav.pensjon.brev.ufore.maler.fraser.Felles
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

@TemplateModelHelpers
object EndringAvBunnfradrag : RedigerbarTemplate<EmptyRedigerbarBrevdata> {
    override val kode = UT_INNH_OPPL_ENDRING_AV_BUNNFRADRAG
    override val kategori = Brevkategori.INNHENTE_OPPLYSNINGER
    override val brevkontekst = TemplateDescription.Brevkontekst.SAK
    override val sakstyper = setOf(Sakstype.UFOREP)

    override val template = createTemplate(
        languages = languages(Bokmal, Nynorsk),
        letterMetadata = LetterMetadata(
            displayTitle = "Endring av bunnfradrag - innhenting av opplysninger",
            distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
        ),
    ) {
        title {
            text(
                bokmal { +"Vi trenger flere opplysninger til din søknad om endring av bunnfradrag" },
                nynorsk { +"Vi treng fleire opplysningar til søknaden din om endring av botnfrådrag" },
            )
        }
        outline {
            paragraph {
                text(
                    bokmal { +"Vi har den " + fritekst("dato") + " mottatt søknaden din om endring av bunnfradrag." },
                    nynorsk { +"Vi har den " + fritekst("dato") + " mottatt søknaden din om endring av botnfrådrag." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Søknaden vil bli behandlet så snart som mulig, og senest innen " + fritekst("antall") + " måneder." },
                    nynorsk { +"Søknaden vil bli behandla så snart som mogleg, og seinast innan " + fritekst("antall") + " månader." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Vi behøver bekreftede opplysninger fra din arbeidsgiver om inntekt i full stilling. Følgende må være dokumentert av din arbeidsgiver:" },
                    nynorsk { +"Vi treng stadfesta opplysningar frå arbeidsgivaren din om inntekt i full stilling. Følgjande må vere dokumentert av arbeidsgivaren din:" },
                )
            }
            paragraph {
                numberedList {
                    item {
                        text(
                            bokmal { +"Hva din inntekt er i dag i din graderte stilling, og hva din inntekt ville vært dersom du hadde jobbet i en 100 prosent stilling." },
                            nynorsk { +"Kva inntekta di er i dag i den graderte stillinga di, og kva inntekta di ville vore dersom du hadde jobba i ei 100 prosent stilling." },
                        )
                    }
                    item {
                        text(
                            bokmal { +"Hvor stor grunnlønn og tilleggslønn du har i dag, og hvor stor grunnlønn og tilleggslønn du ville hatt i en 100 prosent stilling." },
                            nynorsk { +"Kor stor grunnlønn og tilleggslønn du har i dag, og kor stor grunnlønn og tilleggslønn du ville hatt i ei 100 prosent stilling." },
                        )
                    }
                    item {
                        text(
                            bokmal { +"For å kunne vurdere og endre din inntekt før uførhet, må det være dokumentert at inntektsøkning ikke skyldes økt stillingsandel eller økt arbeidsinnsats. Dette må dokumenteres av din arbeidsgiver." },
                            nynorsk { +"For å kunne vurdere og endre inntekta di før uførleik, må det vere dokumentert at inntektsauken ikkje skuldast auka stillingsdel eller auka arbeidsinnsats. Dette må dokumenterast av arbeidsgivaren din." },
                        )
                    }
                    item {
                        text(
                            bokmal { +"Arbeidsgiver må også opplyse fra hvilken dato du har fått endret inntekt." },
                            nynorsk { +"Arbeidsgivar må òg opplyse frå kva dato du har fått endra inntekt." },
                        )
                    }
                }
            }
            paragraph {
                text(
                    bokmal { +"Vi ber om at opplysningene sendes oss innen " + fritekst("sett inn frist") + "." },
                    nynorsk { +"Vi ber om at opplysningane blir sende oss innan " + fritekst("sett inn frist") + "." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Dersom vi ikke mottar nødvendige opplysninger innen fristen, kan søknaden bli avslått på grunn av manglende opplysninger. Gi oss beskjed dersom det tar lenger tid å innhente opplysningene. Folketrygdloven § 21-3 omhandler opplysningsplikten din til Nav." },
                    nynorsk { +"Dersom vi ikkje mottar nødvendige opplysningar innan fristen, kan søknaden bli avslått på grunn av manglande opplysningar. Gi oss beskjed dersom det tek lenger tid å innhente opplysningane. Folketrygdlova § 21-3 omhandlar opplysningsplikta di til Nav." },
                )
            }
            includePhrase(Felles.MeldFraOmEndringer)
            includePhrase(Felles.RettTilInnsyn)
            includePhrase(Felles.HarDuSporsmal)
        }
    }
}
