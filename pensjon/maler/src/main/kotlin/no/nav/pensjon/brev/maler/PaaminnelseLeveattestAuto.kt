package no.nav.pensjon.brev.maler

import no.nav.brev.skjema.LeveattestSkjema
import no.nav.brev.skjema.Skjemakatalog
import no.nav.pensjon.brev.api.model.maler.PaaminnelseLeveattestAutoDto
import no.nav.pensjon.brev.api.model.maler.Pesysbrevkoder
import no.nav.pensjon.brev.api.model.maler.selectors.paaminnelseLeveattestAutoDto.foersteside
import no.nav.pensjon.brev.api.model.maler.selectors.paaminnelseLeveattestAutoDto.frist
import no.nav.pensjon.brev.maler.fraser.PaaminnelseLeveattestTekst
import no.nav.pensjon.brev.maler.fraser.PaaminnelseLeveattestTittel
import no.nav.pensjon.brev.template.AutobrevTemplate
import no.nav.pensjon.brev.template.Foerstesidetema
import no.nav.pensjon.brev.template.Language.Bokmal
import no.nav.pensjon.brev.template.createTemplate
import no.nav.pensjon.brev.template.dsl.helpers.TemplateModelHelpers
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brevbaker.api.model.LetterMetadata

@TemplateModelHelpers
object PaaminnelseLeveattestAuto : AutobrevTemplate<PaaminnelseLeveattestAutoDto> {

    override val kode = Pesysbrevkoder.AutoBrev.PE_PAAMINNELSE_LEVEATTEST_AUTO

    override val template = createTemplate(
        languages = languages(Bokmal),
        letterMetadata = LetterMetadata(
            displayTitle = "Påminnelse om leveattest",
            distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
            brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
        )
    ) {
        title { includePhrase(PaaminnelseLeveattestTittel) }
        outline { includePhrase(PaaminnelseLeveattestTekst(frist)) }
        includeSkjema(Skjemakatalog.LEVEATTEST) { _, felles ->
            LeveattestSkjema(
                LeveattestSkjema.Pensjonist(
                    navn = listOfNotNull(felles.bruker.fornavn, felles.bruker.mellomnavn, felles.bruker.etternavn).joinToString(" "),
                    foedselsnummer = felles.bruker.foedselsnummer.value,
                )
            )
        }
        includeFoerstesideIfNotNull(Foerstesidetema.PEN, foersteside)
    }
}
