package no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget

import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.Language.English
import no.nav.pensjon.brev.template.Language.Nynorsk
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.expression.not
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import no.nav.pensjon.etterlatte.EtterlatteBrevKode
import no.nav.pensjon.etterlatte.EtterlatteTemplate
import no.nav.pensjon.etterlatte.maler.Element
import no.nav.pensjon.etterlatte.maler.FerdigstillingBrevDTO
import no.nav.pensjon.etterlatte.maler.Hovedmal
import no.nav.pensjon.etterlatte.maler.OmstillingsstoenadBeregning
import no.nav.pensjon.etterlatte.maler.fraser.common.Felles
import no.nav.pensjon.etterlatte.maler.fraser.omstillingsstoenad.OmstillingsstoenadFellesFraser
import no.nav.pensjon.etterlatte.maler.fraser.omstillingsstoenad.OmstillingsstoenadForlengetFraser
import no.nav.pensjon.etterlatte.maler.fraser.omstillingsstoenad.OmstillingsstoenadInntektsjusteringFraser
import no.nav.pensjon.etterlatte.maler.konverterElementerTilBrevbakerformat
import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget.selectors.omstillingsstoenadForlengetInnvilgelseDTO.*
import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget.selectors.omstillingsstoenadForlengetInnvilgelseData.*
import no.nav.pensjon.etterlatte.maler.vedlegg.omstillingsstoenad.beregningAvOmstillingsstoenad

data class OmstillingsstoenadForlengetInnvilgelseData(
    val beregning: OmstillingsstoenadBeregning,
    val harUtbetaling: Boolean,
    val erEtterbetaling: Boolean,
    val bosattUtland: Boolean,
    val tidligereFamiliepleier: Boolean = false,
)

data class OmstillingsstoenadForlengetInnvilgelseDTO(
    override val innhold: List<Element>,
    override val data: OmstillingsstoenadForlengetInnvilgelseData,
) : FerdigstillingBrevDTO

@TemplateModelHelpers
object OmstillingsstoenadForlengetInnvilgelse : EtterlatteTemplate<OmstillingsstoenadForlengetInnvilgelseDTO>, Hovedmal {
    override val kode: EtterlatteBrevKode = EtterlatteBrevKode.OMSTILLINGSSTOENAD_FORLENGET_INNVILGELSE

    override val template =
        createTemplate(
            languages = languages(Bokmal, Nynorsk, English),
            letterMetadata =
                LetterMetadata(
                    displayTitle = "Vedtak - Forlenget omstillingsstønad",
                    distribusjonstype = LetterMetadata.Distribusjonstype.VEDTAK,
                    brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
                ),
        ) {
            title {
                text(
                    bokmal { +"Du får forlenget omstillingsstønad" },
                    nynorsk { +"Du får forlengd omstillingsstønad" },
                    english { +"Your adjustment allowance has been extended" },
                )
            }

            outline {
                konverterElementerTilBrevbakerformat(innhold)

                includePhrase(Felles.DuHarRettTilAaKlage)
                showIf(data.harUtbetaling) {
                    includePhrase(OmstillingsstoenadInntektsjusteringFraser.Utbetaling)
                    showIf(data.erEtterbetaling) {
                        includePhrase(OmstillingsstoenadForlengetFraser.Etterbetaling)
                    }
                    includePhrase(OmstillingsstoenadInntektsjusteringFraser.BetalerDuRiktigSkatt(data.bosattUtland))
                }
                includePhrase(OmstillingsstoenadForlengetFraser.MeldFraOmEndringer)
                includePhrase(OmstillingsstoenadInntektsjusteringFraser.InntektenDin)
                includePhrase(OmstillingsstoenadFellesFraser.Etteroppgjoer)
                includePhrase(Felles.DuHarRettTilInnsynISakenDin)
                includePhrase(Felles.DuHarRettigheterKnyttetTilPersonopplysninger)
                includePhrase(Felles.DuHarRettTilHjelpFraAndre)
                includePhrase(Felles.DuHarRettTilVeiledning)
                includePhrase(OmstillingsstoenadFellesFraser.HarDuSpoersmaal)
            }

            includeAttachment(
                beregningAvOmstillingsstoenad(tidligereFamiliepleier = true),
                data.beregning,
                data.tidligereFamiliepleier,
            )
            includeAttachment(
                beregningAvOmstillingsstoenad(tidligereFamiliepleier = false),
                data.beregning,
                data.tidligereFamiliepleier.not(),
            )
        }
}
