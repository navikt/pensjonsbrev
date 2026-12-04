package no.nav.pensjon.brev.alder.model.endring

import no.nav.pensjon.brev.alder.model.BorMedSivilstand
import no.nav.pensjon.brev.alder.model.vedlegg.MaanedligPensjonFoerSkattAlderspensjonDto
import no.nav.pensjon.brev.alder.model.vedlegg.OpplysningerBruktIBeregningenAlderAP2025Dto
import no.nav.pensjon.brev.alder.model.vedlegg.OpplysningerBruktIBeregningenAlderDto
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
    val opplysningerBruktIBeregningenAlderDto: OpplysningerBruktIBeregningenAlderDto?,
    val opplysningerBruktIBeregningenAlderAP2025Dto: OpplysningerBruktIBeregningenAlderAP2025Dto?,
) : AutobrevData {
    data class Krav(
        val virkDatoFom: LocalDate,
    )

    data class AlderspensjonVedVirk(
        val totalPensjon: Kroner,
    )

    data class Institusjonsopphold(
        val epsPaInstitusjon: Boolean,
        val fom: LocalDate,
    )
}

