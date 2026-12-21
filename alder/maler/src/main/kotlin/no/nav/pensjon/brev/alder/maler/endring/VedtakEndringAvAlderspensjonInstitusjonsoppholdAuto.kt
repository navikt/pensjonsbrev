package no.nav.pensjon.brev.alder.maler.endring

import no.nav.pensjon.brev.alder.model.Aldersbrevkoder
import no.nav.pensjon.brev.alder.model.endring.VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto
import no.nav.pensjon.brev.template.AutobrevTemplate
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers

@TemplateModelHelpers
object VedtakEndringAvAlderspensjonInstitusjonsoppholdAuto : AutobrevTemplate<VedtakEndringAvAlderspensjonInstitusjonsoppholdAutoDto> {

    override val kode = Aldersbrevkoder.AutoBrev.PE_AP_ENDRING_INSTITUSJONSOPPHOLD_AUTO
    override val template = vedtakEndringAvAlderspensjonInstitusjonsoppholdTemplate(epsPaInstitusjon = false)
}
