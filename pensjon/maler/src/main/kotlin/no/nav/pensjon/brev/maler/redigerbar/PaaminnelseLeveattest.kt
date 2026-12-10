package no.nav.pensjon.brev.maler.redigerbar

import no.nav.pensjon.brev.api.model.Sakstype
import no.nav.pensjon.brev.api.model.Sakstype.Companion.pensjon
import no.nav.pensjon.brev.api.model.TemplateDescription
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder
import no.nav.pensjon.brev.api.model.maler.redigerbar.PaaminnelseLeveattestDto
import no.nav.pensjon.brev.api.model.maler.redigerbar.selectors.paaminnelseLeveattestDto.pesysData
import no.nav.pensjon.brev.api.model.maler.redigerbar.selectors.paaminnelseLeveattestDto.pesysData.frist
import no.nav.pensjon.brev.maler.FeatureToggles
import no.nav.pensjon.brev.maler.fraser.PaaminnelseLeveattestTekst
import no.nav.pensjon.brev.maler.fraser.PaaminnelseLeveattestTittel
import no.nav.pensjon.brev.model.Brevkategori
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.RedigerbarTemplate
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

@TemplateModelHelpers
object PaaminnelseLeveattest : RedigerbarTemplate<PaaminnelseLeveattestDto> {

    override val featureToggle = FeatureToggles.paaminnelseLeveattest.toggle

    override val kode = Pesysbrevkoder.Redigerbar.PE_PAAMINNELSE_LEVEATTEST
    override val kategori = Brevkategori.LEVEATTEST
    override val brevkontekst: TemplateDescription.Brevkontekst = TemplateDescription.Brevkontekst.ALLE
    override val sakstyper: Set<Sakstype> = pensjon

    override val template = createTemplate(
        languages = languages(Bokmal),
        letterMetadata = LetterMetadata(
            displayTitle = "Påminnelse om leveattest",
            distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
        )
    ) {
        title { includePhrase(PaaminnelseLeveattestTittel) }
        outline { includePhrase(PaaminnelseLeveattestTekst(pesysData.frist)) }
    }
}
