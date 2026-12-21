package no.nav.pensjon.brev.alder.maler.endring

import no.nav.brev.brevbaker.LetterTestImpl
import no.nav.brev.brevbaker.renderTestHtml
import no.nav.pensjon.brev.alder.Fixtures
import no.nav.pensjon.brev.alder.model.AlderspensjonRegelverkType
import no.nav.pensjon.brev.alder.model.endring.VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto
import no.nav.pensjon.brev.template.AutobrevTemplate
import no.nav.pensjon.brev.template.Language
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

class VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoTest {

    @ParameterizedTest
    @MethodSource("varianterOgSpraak")
    fun `rendrer varianter for bruker og eps`(
        template: AutobrevTemplate<VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto>,
        spraak: Language,
        regelverk: AlderspensjonRegelverkType
    ) {
        LetterTestImpl(
            template.template,
            createVedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto(regelverkType = regelverk),
            spraak,
            Fixtures.fellesAuto,
        ).renderTestHtml("${template.kode.kode()}_${regelverk}_${spraak::class.simpleName}")
    }

    companion object {
        @JvmStatic
        fun varianterOgSpraak() = listOf(
            VedtakEndringAvAlderspensjonInstitusjonsoppholdAuto,
            VedtakEndringAvAlderspensjonInstitusjonsoppholdEPSAuto,
        ).flatMap { template ->
            listOf(
                Language.Bokmal,
                Language.Nynorsk,
                Language.English
            ).flatMap { language ->
                listOf(
                    AlderspensjonRegelverkType.AP1967,
                    AlderspensjonRegelverkType.AP2011,
                    AlderspensjonRegelverkType.AP2016,
                    AlderspensjonRegelverkType.AP2025
                ).map { regelverk ->
                    Arguments.of(template, language, regelverk)
                }
            }
        }
    }
}

