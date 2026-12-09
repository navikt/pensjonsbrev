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
import no.nav.pensjon.etterlatte.maler.Delmal
import no.nav.pensjon.etterlatte.maler.OmstillingsstoenadBeregning
import no.nav.pensjon.etterlatte.maler.RedigerbartUtfallBrevDTO
import no.nav.pensjon.etterlatte.maler.fraser.common.Vedtak
import no.nav.pensjon.etterlatte.maler.fraser.omstillingsstoenad.OmstillingsstoenadForlengetFraser
import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget.selectors.omstillingsstoenadForlengetInnvilgelseRedigerbartUtfallDTO.*
import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget.selectors.omstillingsstoenadForlengetInnvilgelseRedigerbartUtfallData.*
import java.time.LocalDate

data class OmstillingsstoenadForlengetInnvilgelseRedigerbartUtfallData(
    val virkningsdato: LocalDate,
    val tilOgMed: LocalDate,
    val harUtbetaling: Boolean,
    val beregning: OmstillingsstoenadBeregning,
    val tidligereFamiliepleier: Boolean = false,
)

data class OmstillingsstoenadForlengetInnvilgelseRedigerbartUtfallDTO(
    override val data: OmstillingsstoenadForlengetInnvilgelseRedigerbartUtfallData,
) : RedigerbartUtfallBrevDTO

@TemplateModelHelpers
object OmstillingsstoenadForlengetInnvilgelseRedigerbartUtfall :
    EtterlatteTemplate<OmstillingsstoenadForlengetInnvilgelseRedigerbartUtfallDTO>,
    Delmal {
    override val kode: EtterlatteBrevKode = EtterlatteBrevKode.OMSTILLINGSSTOENAD_FORLENGET_INNVILGELSE_UTFALL

    override val template =
        createTemplate(
            languages = languages(Bokmal, Nynorsk, English),
            letterMetadata =
                LetterMetadata(
                    displayTitle = "Vedtak - begrunnelse for forlenget omstillingsstønad",
                    distribusjonstype = LetterMetadata.Distribusjonstype.VEDTAK,
                    brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
                ),
        ) {
            title {
                text(
                    bokmal { +"" },
                    nynorsk { +"" },
                    english { +"" },
                )
            }
            outline {
                includePhrase(
                    OmstillingsstoenadForlengetFraser.Vedtak(
                        data.virkningsdato,
                        data.tilOgMed,
                        data.harUtbetaling,
                        data.beregning,
                    ),
                )
                includePhrase(Vedtak.BegrunnelseForVedtaket)
                includePhrase(OmstillingsstoenadForlengetFraser.BegrunnelseForVedtaket(data.tidligereFamiliepleier))
            }
        }
}
