package no.nav.brev.brevbaker

import no.nav.brev.brevbaker.template.render.Letter2Markup
import no.nav.brev.brevbaker.template.render.Letter2MarkupV2
import no.nav.brev.brevbaker.template.render.LetterWithAttachmentsMarkup
import no.nav.brev.brevbaker.template.render.LetterWithAttachmentsMarkupV2
import no.nav.brev.brevbaker.template.render.toMarkup
import no.nav.brev.brevbaker.template.toScope
import no.nav.pensjon.brev.api.model.LetterResponse
import no.nav.pensjon.brev.api.model.maler.BrevbakerBrevdata
import no.nav.pensjon.brev.template.Letter
import no.nav.pensjon.brev.template.toCode
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId
import no.nav.pensjon.brevbaker.api.model.LetterMarkup
import no.nav.brev.brevbaker.markup.LetterMarkup as MarkupLetterMarkup
import no.nav.brev.brevbaker.markup.Attachment as MarkupAttachment
import no.nav.brev.brevbaker.pdfbygger.api.Foersteside
import no.nav.brev.brevbaker.pdfbygger.api.Skjemabestilling
import no.nav.brev.brevbaker.pdfbygger.api.letterPDFRequest
import no.nav.pensjon.brevbaker.api.model.PDFVedleggTittel

internal class BrevbakerPDF(
    private val pdfByggerService: PDFByggerService,
) {
    suspend fun renderPDF(
        letter: Letter<BrevbakerBrevdata>,
        redigertBrev: LetterMarkup? = null,
        redigerteVedlegg: Map<VedleggId, LetterMarkup.Attachment> = emptyMap(),
        pdfVedleggTitler: List<PDFVedleggTittel> = listOf(),
    ): LetterResponse =
        renderCompleteMarkup(letter, redigertBrev, redigerteVedlegg).let { markup ->
            pdfByggerService.producePDF(
                PDFRequest(
                    letterMarkup = markup.letterMarkup,
                    attachments = markup.attachments,
                    language = letter.language.toCode(),
                    brevtype = letter.template.letterMetadata.brevtype,
                    pdfVedlegg = Letter2Markup.renderPDFTitle(letter.toScope(), pdfVedleggTitler),
                    skjemaer = skjemaer(letter),
                    foersteside = foersteside(letter, markup.letterMarkup.title.joinToString("") { it.text }),
                ),
            )
        }.let { pdf ->
            LetterResponse(
                file = pdf.bytes,
                contentType = ContentTypes.PDF,
                letterMetadata = letter.template.letterMetadata,
            )
        }

    private fun renderCompleteMarkup(
        letter: Letter<BrevbakerBrevdata>,
        redigertBrev: LetterMarkup? = null,
        redigerteVedlegg: Map<VedleggId, LetterMarkup.Attachment> = emptyMap(),
    ): LetterWithAttachmentsMarkup = letter.toScope().let { scope ->
        LetterWithAttachmentsMarkup(
            redigertBrev ?: Letter2Markup.renderLetterOnly(scope, letter.template),
            Letter2Markup.renderAttachmentsOnly(scope, letter.template, redigerteVedlegg),
        )
    }

    suspend fun renderPDFV2(
        letter: Letter<BrevbakerBrevdata>,
        redigertBrev: MarkupLetterMarkup? = null,
        redigerteVedlegg: Map<VedleggId, MarkupAttachment> = emptyMap(),
        pdfVedlegg: List<PDFVedleggTittel> = listOf(),
    ): LetterResponse =
        renderCompleteMarkupV2(letter, redigertBrev, redigerteVedlegg).let { markup ->
            pdfByggerService.producePDFV2(
                letterPDFRequest(
                    letterMarkup = markup.letterMarkup,
                    attachments = markup.attachments,
                    pdfVedlegg = Letter2MarkupV2.renderPDFTitle(letter.toScope(), pdfVedlegg),
                    spraak = letter.language.toCode().toMarkup(),
                    brevtype = letter.template.letterMetadata.brevtype.toMarkup(),
                    skjemaer = skjemaer(letter),
                    foersteside = foersteside(letter, markup.letterMarkup.title1.joinToString("") { it.text }),
                ),
            )
        }.let { pdf ->
            LetterResponse(
                file = pdf.bytes,
                contentType = ContentTypes.PDF,
                letterMetadata = letter.template.letterMetadata
            )
        }

    private fun skjemaer(letter: Letter<BrevbakerBrevdata>): List<Skjemabestilling> =
        letter.toScope().let { scope ->
            letter.template.skjemaer
                .filter { it.predicate.eval(scope) }
                .map { Skjemabestilling(it.skjema.id, it.prefill(scope)) }
        }

    private fun foersteside(letter: Letter<BrevbakerBrevdata>, tittel: String): Foersteside? =
        letter.template.foersteside?.let { include ->
            include.data.eval(letter.toScope())?.let { data ->
                Foersteside(
                    tema = include.tema.name,
                    enhetsnummer = data.enhetsnummer,
                    tittel = tittel,
                    brukerId = letter.felles.bruker.foedselsnummer.value,
                    saksnummer = letter.felles.saksnummer,
                )
            }
        }

    private fun renderCompleteMarkupV2(
        letter: Letter<BrevbakerBrevdata>,
        redigertBrev: MarkupLetterMarkup? = null,
        redigerteVedlegg: Map<VedleggId, MarkupAttachment> = emptyMap(),
    ): LetterWithAttachmentsMarkupV2 = letter.toScope().let { scope ->
        LetterWithAttachmentsMarkupV2(
            redigertBrev ?: Letter2MarkupV2.renderLetterOnly(scope, letter.template),
            Letter2MarkupV2.renderAttachmentsOnly(scope, letter.template, redigerteVedlegg),
        )
    }
}