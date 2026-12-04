package no.nav.pensjon.brev.alder.maler.endring

import no.nav.brev.brevbaker.LetterTestImpl
import no.nav.brev.brevbaker.renderTestHtml
import no.nav.pensjon.brev.alder.Fixtures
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
    ) {
        LetterTestImpl(
            VedtakEndringAvAlderspensjonInstitusjonsoppholdAuto.template,
            createVedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto(epsPaInstitusjon),
            spraak,
            Fixtures.fellesAuto,
        ).renderTestHtml("PE_AP_ENDRING_INSTITUSJONSOPPHOLD_AUTO_${variant}_${spraak::class.simpleName}")
    }

    companion object {
        @JvmStatic
        fun varianterOgSpraak() = listOf(
            Pair("BRUKER", false),
            Pair("EPS", true),
        ).flatMap { (variant, eps) ->
            listOf(Language.Bokmal, Language.Nynorsk, Language.English).map { Arguments.of(variant, eps, it) }
        }
    }
}

