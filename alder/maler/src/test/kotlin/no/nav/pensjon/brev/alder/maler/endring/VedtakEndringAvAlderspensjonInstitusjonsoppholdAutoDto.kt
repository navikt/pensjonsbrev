package no.nav.pensjon.brev.alder.maler.endring

import no.nav.pensjon.brev.alder.maler.vedlegg.createMaanedligPensjonFoerSkattAlderspensjonDto
import no.nav.pensjon.brev.alder.maler.vedlegg.createOpplysningerBruktIBeregningAlderAP2025Dto
import no.nav.pensjon.brev.alder.maler.vedlegg.createOpplysningerBruktIBeregningAlderDto
import no.nav.pensjon.brev.alder.model.AlderspensjonRegelverkType
import no.nav.pensjon.brev.alder.model.BorMedSivilstand
import no.nav.pensjon.brev.alder.model.endring.VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto
import no.nav.pensjon.brev.maler.vedlegg.createOrienteringOmRettigheterOgPlikterDto
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import java.time.LocalDate
import java.time.Month

fun createVedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto(
    regelverkType: AlderspensjonRegelverkType = AlderspensjonRegelverkType.AP2011,
    borMedSivilstand: BorMedSivilstand = BorMedSivilstand.EKTEFELLE,
) =
    VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto(
        krav = VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.Krav(
            virkDatoFom = LocalDate.of(2020, Month.JULY, 1),
        ),
        alderspensjonVedVirk = VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.AlderspensjonVedVirk(
            totalPensjon = Kroner(20000),
            regelverkType = regelverkType
        ),
        borMedSivilstand = borMedSivilstand,
        etterbetaling = false,
        orienteringOmRettigheterOgPlikterDto = createOrienteringOmRettigheterOgPlikterDto(),
        maanedligPensjonFoerSkattAlderspensjonDto = createMaanedligPensjonFoerSkattAlderspensjonDto(regelverkType),
        opplysningerBruktIBeregningenAlderDto = createOpplysningerBruktIBeregningAlderDto(), // Stotter kun AP2016
        opplysningerBruktIBeregningenAlderAP2025Dto = if (regelverkType == AlderspensjonRegelverkType.AP2025) createOpplysningerBruktIBeregningAlderAP2025Dto() else null,
    )

