package no.nav.pensjon.brev.alder.maler.endring

import no.nav.pensjon.brev.alder.maler.vedlegg.createMaanedligPensjonFoerSkattAlderspensjonDto
import no.nav.pensjon.brev.alder.maler.vedlegg.createOpplysningerBruktIBeregningAlderAP2025Dto
import no.nav.pensjon.brev.alder.maler.vedlegg.createOpplysningerBruktIBeregningAlderDto
import no.nav.pensjon.brev.alder.model.BorMedSivilstand
import no.nav.pensjon.brev.alder.model.endring.VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto
import no.nav.pensjon.brev.maler.vedlegg.createOrienteringOmRettigheterOgPlikterDto
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import java.time.LocalDate
import java.time.Month

fun createVedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto(
    epsPaInstitusjon: Boolean = false,
) =
    VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto(
        krav = VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.Krav(
            virkDatoFom = LocalDate.of(2020, Month.JULY, 1),
        ),
        alderspensjonVedVirk = VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.AlderspensjonVedVirk(
            totalPensjon = Kroner(20000),
        ),
        borMedSivilstand = BorMedSivilstand.EKTEFELLE,
        institusjonsopphold = VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto.Institusjonsopphold(
            epsPaInstitusjon = epsPaInstitusjon,
            fom = LocalDate.of(2020, Month.MAY, 15),
        ),
        etterbetaling = false,
        orienteringOmRettigheterOgPlikterDto = createOrienteringOmRettigheterOgPlikterDto(),
        maanedligPensjonFoerSkattAlderspensjonDto = createMaanedligPensjonFoerSkattAlderspensjonDto(),
        opplysningerBruktIBeregningenAlderDto = createOpplysningerBruktIBeregningAlderDto(),
        opplysningerBruktIBeregningenAlderAP2025Dto = createOpplysningerBruktIBeregningAlderAP2025Dto(),
    )

