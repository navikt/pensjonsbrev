package no.nav.pensjon.brev.alder.maler.endring

import no.nav.brev.brevbaker.LetterTestImpl
import no.nav.brev.brevbaker.renderTestHtml
import no.nav.pensjon.brev.alder.Fixtures
import no.nav.pensjon.brev.alder.model.AlderspensjonRegelverkType
import no.nav.pensjon.brev.template.Language
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

class VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoTest {

    @ParameterizedTest
    @MethodSource("varianterOgSpraak")
    fun `rendrer variant for bruker og eps paa institusjon`(
        variant: String,
        epsPaInstitusjon: Boolean,
        spraak: Language,
        regelverk: AlderspensjonRegelverkType
    ) {
        LetterTestImpl(
            VedtakEndringAvAlderspensjonInstitusjonsoppholdAuto.template,
            createVedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto(epsPaInstitusjon, regelverk),
            spraak,
            Fixtures.fellesAuto,
        ).renderTestHtml("PE_AP_ENDRING_INSTITUSJONSOPPHOLD_AUTO_${variant}_${regelverk}_${spraak::class.simpleName}")
    }

    companion object {
        @JvmStatic
        fun varianterOgSpraak() = listOf(
            Pair("BRUKER", false),
            Pair("EPS", true),
        ).flatMap { (variant, eps) ->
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
                    Arguments.of(variant, eps, language, regelverk)
                }
            }
        }
    }
}

