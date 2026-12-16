package no.nav.pensjon.brev.template.dsl

import no.nav.brev.skjema.SkjemaModell
import no.nav.brev.skjema.SkjemaType
import no.nav.pensjon.brev.api.model.maler.EmptyVedleggData
import no.nav.pensjon.brev.api.model.maler.FoerstesideData
import no.nav.pensjon.brev.api.model.maler.SaksbehandlervalgVerdi
import no.nav.pensjon.brev.api.model.maler.VedleggData
import no.nav.pensjon.brev.template.*
import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Text.FontType
import no.nav.pensjon.brev.template.dsl.LiteralOrExpressionBuilder.LiteralOrExpression
import no.nav.pensjon.brev.template.dsl.TextContentCreator.createTextContent
import no.nav.pensjon.brev.template.dsl.expression.*
import no.nav.pensjon.brev.template.validation.BrevTemplateValidator
import no.nav.pensjon.brev.template.validation.EmptyValidator
import no.nav.pensjon.brevbaker.api.model.BrevbakerFelles
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId

@LetterTemplateMarker
class TemplateRootScope<Lang : LanguageSupport, LetterData : Any> internal constructor(
    private val validator: BrevTemplateValidator = EmptyValidator,
) : TemplateGlobalScope<LetterData> {
    internal val title: List<TextElement<Lang>> field: MutableList<TextElement<Lang>> = mutableListOf()
    internal val outline: List<OutlineElement<Lang>> field: MutableList<OutlineElement<Lang>> = mutableListOf()
    internal val attachments: List<IncludeAttachment<Lang, *>> field: MutableList<IncludeAttachment<Lang, *>> = mutableListOf()
    internal val saksbehandlervalg: Map<String, SaksbehandlervalgVerdi<*>> field: MutableMap<String, SaksbehandlervalgVerdi<*>> = mutableMapOf()
    internal val skjemaer: List<IncludeSkjema<*>> field: MutableList<IncludeSkjema<*>> = mutableListOf()
    internal var foersteside: IncludeFoersteside? = null
        private set

    internal fun lagreSaksbehandlervalg(key: String, verdi: SaksbehandlervalgVerdi<*>) {
        require(saksbehandlervalg.containsKey(key).not()) { "Saksbehandlervalg med id $key allerede definert" }
        saksbehandlervalg[key] = verdi
    }

    fun title(init: PlainTextOnlyScope<Lang, LetterData>.() -> Unit) {
        title.addAll(PlainTextOnlyScope<Lang, LetterData>().apply(init).elements)
    }

    fun outline(init: OutlineOnlyScope<Lang, LetterData>.() -> Unit) {
        outline.addAll(OutlineOnlyScope<Lang, LetterData>(validator.subScope()).apply(init).elements)
    }

    fun <AttachmentData : VedleggData> includeAttachment(
        template: AttachmentTemplate<Lang, AttachmentData>,
        attachmentData: Expression<AttachmentData>,
        predicate: Expression<Boolean> = true.expr(),
    ) {
        attachments.add(IncludeAttachment(attachmentData, template, predicate))
    }

    fun includeAttachment(
        template: AttachmentTemplate<Lang, EmptyVedleggData>,
        predicate: Expression<Boolean> = true.expr(),
    ) {
        attachments.add(IncludeAttachment(EmptyVedleggData.expr(), template, predicate))
    }

    @RequiresOptIn(
        message = "Redigerbare vedlegg skal kun brukes etter avtale. Bruk @OptIn(RedigerbartVedlegg::class) på malen når bruken er avklart.",
        level = RequiresOptIn.Level.ERROR,
    )
    @Retention(AnnotationRetention.BINARY)
    @Target(AnnotationTarget.FUNCTION)
    annotation class RedigerbartVedlegg

    @RedigerbartVedlegg
    fun <AttachmentData : VedleggData> includeAttachmentRedigerbar(
        vedleggId: VedleggId,
        template: AttachmentTemplate<Lang, AttachmentData>,
        attachmentData: Expression<AttachmentData>,
        predicate: Expression<Boolean> = true.expr(),
    ) {
        attachments.add(IncludeAttachment(
            data = attachmentData,
            template = template,
            predicate = predicate,
            editableId = vedleggId
        ))
    }

    @RedigerbartVedlegg
    fun <AttachmentData : VedleggData> includeAttachmentRedigerbarIfNotNull(
        vedleggId: VedleggId,
        template: AttachmentTemplate<Lang, AttachmentData>,
        attachmentData: Expression<AttachmentData?>,
    ) {
        @Suppress("UNCHECKED_CAST")
        attachments.add(IncludeAttachment(
            data = attachmentData as Expression<AttachmentData>,
            template = template,
            predicate = attachmentData.notNull(),
            editableId = vedleggId
        ))
    }


    @RedigerbartVedlegg
    fun includeAttachmentRedigerbar(
        vedleggId: VedleggId,
        template: AttachmentTemplate<Lang, EmptyVedleggData>,
        predicate: Expression<Boolean> = true.expr(),
    ) {
        attachments.add(IncludeAttachment(EmptyVedleggData.expr(), template, predicate, vedleggId))
    }

    fun <M : SkjemaModell> includeSkjema(
        skjema: SkjemaType<M>,
        predicate: Expression<Boolean> = true.expr(),
        prefill: (data: LetterData, felles: BrevbakerFelles) -> M,
    ) {
        @Suppress("UNCHECKED_CAST")
        skjemaer.add(IncludeSkjema(skjema, predicate) { scope -> prefill(scope.argument as LetterData, scope.felles) })
    }

    fun includeFoersteside(tema: Foerstesidetema, data: Expression<FoerstesideData>) {
        leggTilFoersteside(IncludeFoersteside(tema, data))
    }

    fun includeFoerstesideIfNotNull(tema: Foerstesidetema, data: Expression<FoerstesideData?>) {
        leggTilFoersteside(IncludeFoersteside(tema, data))
    }

    private fun leggTilFoersteside(include: IncludeFoersteside) {
        require(foersteside == null) { "Malen kan bare inkludere én førsteside" }
        foersteside = include
    }

    fun <AttachmentData : VedleggData> includeAttachmentIfNotNull(
        template: AttachmentTemplate<Lang, AttachmentData>,
        attachmentData: Expression<AttachmentData?>,
    ) {
        @Suppress("UNCHECKED_CAST")
        attachments.add(IncludeAttachment(attachmentData as Expression<AttachmentData>, template, attachmentData.notNull()))
    }
}


@LetterTemplateMarker
class TemplateFormChoiceScope<Lang : LanguageSupport, LetterData : Any> internal constructor(
    val choices: MutableList<Element.OutlineContent.ParagraphContent.Text<Lang>> = mutableListOf()
) : TemplateGlobalScope<LetterData>

fun <Lang1 : Language, LetterData : Any> TemplateFormChoiceScope<LanguageSupport.Single<Lang1>, LetterData>.choice(
    lang1: Pair<Lang1, LiteralOrExpression>,
    fontType: FontType = FontType.PLAIN
) {
    createTextContent(lang1, fontType).also { choices.add(it)}
}

fun <Lang1 : Language, Lang2 : Language, LetterData : Any> TemplateFormChoiceScope<LanguageSupport.Double<Lang1, Lang2>, LetterData>.choice(
    lang1: Pair<Lang1, LiteralOrExpression>,
    lang2: Pair<Lang2, LiteralOrExpression>,
    fontType: FontType = FontType.PLAIN,
) {
    createTextContent(lang1, lang2, fontType).also { choices.add(it)}
}

fun <Lang1 : Language, Lang2 : Language, Lang3 : Language, LetterData : Any> TemplateFormChoiceScope<LanguageSupport.Triple<Lang1, Lang2, Lang3>, LetterData>.choice(
    lang1: Pair<Lang1, LiteralOrExpression>,
    lang2: Pair<Lang2, LiteralOrExpression>,
    lang3: Pair<Lang3, LiteralOrExpression>,
    fontType: FontType = FontType.PLAIN,
) {
    createTextContent(lang1, lang2, lang3, fontType).also { choices.add(it)}
}

@DslMarker
internal annotation class LetterTemplateMarker
