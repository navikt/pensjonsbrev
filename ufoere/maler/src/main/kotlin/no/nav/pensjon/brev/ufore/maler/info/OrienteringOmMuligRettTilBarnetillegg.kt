package no.nav.pensjon.brev.ufore.maler.info

import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Language.Nynorsk
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brev.ufore.api.model.Ufoerebrevkoder.Redigerbar.UT_ORIENTERING_OM_MULIG_RETT_TIL_BARNETILLEGG
import no.nav.pensjon.brev.ufore.api.model.maler.EmptyRedigerbarBrevdata
import no.nav.pensjon.brev.ufore.api.model.maler.Sakstype
import no.nav.pensjon.brev.ufore.maler.Brevkategori
import no.nav.pensjon.brev.ufore.maler.fraser.Constants.NAV_URL
import no.nav.pensjon.brev.ufore.maler.fraser.Constants.UFORE_TILLEGG_URL
import no.nav.pensjon.brev.ufore.maler.fraser.Felles
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

@TemplateModelHelpers
object OrienteringOmMuligRettTilBarnetillegg : RedigerbarTemplate<EmptyRedigerbarBrevdata> {
    override val kode = UT_ORIENTERING_OM_MULIG_RETT_TIL_BARNETILLEGG
    override val kategori = Brevkategori.INFORMASJONSBREV
    override val brevkontekst = TemplateDescription.Brevkontekst.SAK
    override val sakstyper = setOf(Sakstype.UFOREP)

    override val template = createTemplate(
        languages = languages(Bokmal, Nynorsk),
        letterMetadata = LetterMetadata(
            displayTitle = "Orientering om mulig rett til barnetillegg",
            distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
        ),
    ) {
        title {
            text(
                bokmal { +"Orientering om mulig rett til barnetillegg" },
                nynorsk { +"Orientering om mogleg rett til barnetillegg" },
            )
        }
        outline {
            paragraph {
                text(
                    bokmal { +"Vi har mottatt melding fra folkeregisteret om at du har fått barn. Det er mulig at du har rett til barnetillegg i uføretrygden din." },
                    nynorsk { +"Vi har motteke melding frå folkeregisteret om at du har fått barn. Det er mogleg at du har rett til barnetillegg i uføretrygda di." },
                )
            }
            paragraph {
                text(
                    bokmal { +"For at vi skal kunne vurdere om du har rett til barnetillegg, må du sette frem et krav om dette. Vi oppfordrer deg i så fall til å søke om barnetillegg så snart som mulig, fordi vi vanligvis kun kan etterbetale barnetillegg tre måneder forut for kravdato dersom vilkårene er oppfylt. Størrelsen på barnetillegget påvirkes av din (og din ektefelle/partner/samboers) inntekt." },
                    nynorsk { +"For at vi skal kunne vurdere om du har rett til barnetillegg, må du setje fram eit krav om dette. Vi oppmodar deg i så fall til å søkje om barnetillegg så snart som mogleg, fordi vi vanlegvis berre kan etterbetale barnetillegg tre månader føre kravdato dersom vilkåra er oppfylte. Storleiken på barnetillegget blir påverka av di (og di ektefelle/partnar/sambuar si) inntekt." },
                )
            }
            paragraph {
                text(
                    bokmal { +"Du kan lese mer om barnetillegg her: $UFORE_TILLEGG_URL" },
                    nynorsk { +"Du kan lese meir om barnetillegg her: $UFORE_TILLEGG_URL" },
                )
            }
            paragraph {
                text(
                    bokmal { +"Du kan sette frem krav om barnetillegg ved å fylle ut og sende skjema NAV 12-15.01 til oss, skjemaet finner du på $NAV_URL" },
                    nynorsk { +"Du kan setje fram krav om barnetillegg ved å fylle ut og sende skjema NAV 12-15.01 til oss, skjemaet finn du på $NAV_URL" },
                )
            }
            paragraph {
                text(
                    bokmal { +"Du kan også sette frem krav om barnetillegg ved å gå inn på $UFORE_TILLEGG_URL" },
                    nynorsk { +"Du kan òg setje fram krav om barnetillegg ved å gå inn på $UFORE_TILLEGG_URL" },
                )
            }
            includePhrase(Felles.RettTilInnsyn)
            includePhrase(Felles.HarDuSporsmal)
        }
    }
}
