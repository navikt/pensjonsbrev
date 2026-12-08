package no.nav.pensjon.etterlatte.fixtures

import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget.OmstillingsstoenadForlengetInnvilgelseDTO
import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget.OmstillingsstoenadForlengetInnvilgelseData
import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget.OmstillingsstoenadForlengetInnvilgelseRedigerbartUtfallDTO
import no.nav.pensjon.etterlatte.maler.omstillingsstoenad.forlenget.OmstillingsstoenadForlengetInnvilgelseRedigerbartUtfallData
import java.time.LocalDate

fun createOmstillingsstoenadForlengetInnvilgelseDTO() =
    OmstillingsstoenadForlengetInnvilgelseDTO(
        innhold = createPlaceholderForRedigerbartInnhold(),
        data =
            OmstillingsstoenadForlengetInnvilgelseData(
                beregning = createOmstillingsstoenadInntektsjusteringVedtakDTO().data.beregning,
                harUtbetaling = true,
                erEtterbetaling = true,
                bosattUtland = false,
                tidligereFamiliepleier = false,
            ),
    )

fun createOmstillingsstoenadForlengetInnvilgelseRedigerbartUtfallDTO() =
    OmstillingsstoenadForlengetInnvilgelseRedigerbartUtfallDTO(
        data =
            OmstillingsstoenadForlengetInnvilgelseRedigerbartUtfallData(
                virkningsdato = LocalDate.of(2025, 1, 1),
                tilOgMed = LocalDate.of(2025, 6, 30),
                harUtbetaling = true,
                beregning = createOmstillingsstoenadInntektsjusteringVedtakDTO().data.beregning,
            ),
    )
