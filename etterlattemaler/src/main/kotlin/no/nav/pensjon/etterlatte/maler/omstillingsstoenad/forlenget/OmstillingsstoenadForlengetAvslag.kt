package no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget

import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Language.English
import no.nav.pensjon.brev.template.Language.Nynorsk
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import no.nav.pensjon.etterlatte.EtterlatteBrevKode
import no.nav.pensjon.etterlatte.EtterlatteTemplate
import no.nav.pensjon.etterlatte.maler.Hovedmal
import no.nav.pensjon.etterlatte.maler.fraser.common.Felles
import no.nav.pensjon.etterlatte.maler.fraser.omstillingsstoenad.OmstillingsstoenadFellesFraser
import no.nav.pensjon.etterlatte.maler.konverterElementerTilBrevbakerformat
import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.avslag.OmstillingstoenadAvslagDTO
import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.avslag.selectors.omstillingstoenadAvslagDTO.*

@TemplateModelHelpers
object OmstillingsstoenadForlengetAvslag : EtterlatteTemplate<OmstillingstoenadAvslagDTO>, Hovedmal {
    override val kode: EtterlatteBrevKode = EtterlatteBrevKode.OMSTILLINGSSTOENAD_FORLENGET_AVSLAG

    override val template =
        createTemplate(
            languages = languages(Bokmal, Nynorsk, English),
            letterMetadata =
                LetterMetadata(
                    displayTitle = "Vedtak - Avslag på forlenget omstillingsstønad",
                    distribusjonstype = LetterMetadata.Distribusjonstype.VEDTAK,
                    brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
                ),
        ) {
            title {
                text(
                    bokmal { +"Vi har avslått søknaden din om forlenget omstillingsstønad" },
                    nynorsk { +"Vi har avslått søknaden din om forlenga omstillingsstønad" },
                    english { +"We have rejected your application for an extension of your adjustment allowance" },
                )
            }

            outline {
                konverterElementerTilBrevbakerformat(innhold)

                includePhrase(Felles.DuHarRettTilAaKlage)
                includePhrase(Felles.DuHarRettTilInnsynISakenDin)
                includePhrase(Felles.DuHarRettigheterKnyttetTilPersonopplysninger)
                includePhrase(Felles.DuHarRettTilHjelpFraAndre)
                includePhrase(Felles.DuHarRettTilVeiledning)
                includePhrase(OmstillingsstoenadFellesFraser.HarDuSpoersmaal)
            }
        }
}
