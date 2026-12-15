package no.nav.pensjon.brev.alder.model.endring

import no.nav.pensjon.brev.alder.model.AlderspensjonRegelverkType
import no.nav.pensjon.brev.alder.model.BorMedSivilstand
import no.nav.pensjon.brev.alder.model.vedlegg.MaanedligPensjonFoerSkattAlderspensjonDto
import no.nav.pensjon.brev.alder.model.vedlegg.OrienteringOmRettigheterOgPlikterDto
import no.nav.pensjon.brev.api.model.maler.AutobrevData
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import java.time.LocalDate

data class VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto(
    val krav: Krav,
    val alderspensjonVedVirk: AlderspensjonVedVirk,
    val borMedSivilstand: BorMedSivilstand,
    val institusjonsopphold: Institusjonsopphold,
    val etterbetaling: Boolean,
    val orienteringOmRettigheterOgPlikterDto: OrienteringOmRettigheterOgPlikterDto,
    val maanedligPensjonFoerSkattAlderspensjonDto: MaanedligPensjonFoerSkattAlderspensjonDto?,
) : AutobrevData {
    data class Krav(
        val virkDatoFom: LocalDate,
    )

    data class AlderspensjonVedVirk(
        val totalPensjon: Kroner,
        val regelverkType: AlderspensjonRegelverkType
    )

    data class Institusjonsopphold(
        val epsPaInstitusjon: Boolean,
    )
}

