package no.nav.pensjon.brev.template.dsl

import no.nav.pensjon.brev.api.model.maler.EmptyVedleggData
import no.nav.pensjon.brev.api.model.maler.SaksbehandlervalgVerdi
import no.nav.pensjon.brev.api.model.maler.VedleggData
import no.nav.pensjon.brev.template.*
import no.nav.pensjon.brev.template.Element.OutlineContent.ParagraphContent.Text.FontType
import no.nav.pensjon.brev.template.dsl.LiteralOrExpressionBuilder.LiteralOrExpression
import no.nav.pensjon.brev.template.dsl.TextContentCreator.createTextContent
import no.nav.pensjon.brev.template.dsl.expression.*
import no.nav.pensjon.brev.template.validation.BrevTemplateValidator
import no.nav.pensjon.brev.template.validation.EmptyValidator
import no.nav.brev.skjema.Skjema
import no.nav.pensjon.brevbaker.api.model.BrevbakerFelles
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId
import kotlin.reflect.KClass

@LetterTemplateMarker
class TemplateRootScope<Lang : LanguageSupport, LetterData : Any> internal constructor(
    private val validator: BrevTemplateValidator = EmptyValidator,
) : TemplateGlobalScope<LetterData> {
    internal val title: List<TextElement<Lang>> field: MutableList<TextElement<Lang>> = mutableListOf()
    internal val outline: List<OutlineElement<Lang>> field: MutableList<OutlineElement<Lang>> = mutableListOf()
    internal val attachments: List<IncludeAttachment<Lang, *>> field: MutableList<IncludeAttachment<Lang, *>> = mutableListOf()
    internal val skjemaer: List<IncludeSkjema<*>> field: MutableList<IncludeSkjema<*>> = mutableListOf()
    internal val saksbehandlervalg: Map<String, SaksbehandlervalgVerdi<*>> field: MutableMap<String, SaksbehandlervalgVerdi<*>> = mutableMapOf()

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

    /**
     * Legger ved et skjema, ferdig utfylt med det Nav vet, bakerst i brevet.
     *
     * [prefill] lager skjemaet av brevdata og fellesdata. Skjemaet tas bare med når [predicate] er `true`.
     * pdf-bygger validerer skjemaet og svarer 422 om det er ugyldig, ikke får plass, eller ikke støtter brevets språk.
     *
     * ```
     * includeSkjema(predicate = harLeveattest) { data, felles ->
     *     Leveattest(
     *         navn = felles.bruker.fornavn + " " + felles.bruker.etternavn,
     *         foedselsnummer = Skjemaverdi.Foedselsnummer(felles.bruker.foedselsnummer.value),
     *         adresse = data.adresselinjer.joinToString("\n"),
     *         enhet = Skjemaverdi.Enhetsnummer(data.enhetsnummer),
     *     )
     * }
     * ```
     */
    inline fun <reified M : Skjema> includeSkjema(
        predicate: Expression<Boolean> = true.expr(),
        noinline prefill: (data: LetterData, felles: BrevbakerFelles) -> M,
    ) {
        includeSkjema(M::class, predicate, prefill)
    }

    @PublishedApi
    internal fun <M : Skjema> includeSkjema(
        skjemaklasse: KClass<M>,
        predicate: Expression<Boolean>,
        prefill: (data: LetterData, felles: BrevbakerFelles) -> M,
    ) {
        skjemaer.add(IncludeSkjema(skjemaklasse, predicate) { scope ->
            @Suppress("UNCHECKED_CAST")
            prefill(scope.argument as LetterData, scope.felles)
        })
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
