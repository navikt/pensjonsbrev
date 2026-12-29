package no.nav.pensjon.brev.pdfbygger.skjema.render

import no.nav.brev.skjema.SkjemaField
import no.nav.brev.skjema.SkjemaField.Kind
import no.nav.brev.skjema.SkjemaField.Kind.Choice.Option
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

private const val NUMBER_PATTERN = "-?[0-9]+([.,][0-9]+)?"
private const val NUMBER_PATTERN_MESSAGE = "Må være et tall"
private const val CHECKED_MARK = "X"

internal enum class FieldTag(val tagName: String, private val acceptedKinds: (Kind<*>) -> Boolean) {
    TEXT("skjema-text", { it is Kind.Text }),
    TEXTAREA("skjema-textarea", { it is Kind.Multiline }),
    NUMBER("skjema-number", { it == Kind.Number }),
    DATE("skjema-date", { it == Kind.Date }),
    SELECT("skjema-select", { it is Kind.Choice }),
    RADIO("skjema-radio", { it is Kind.Choice }),
    CHECKBOX("skjema-checkbox", { it == Kind.Bool }),
    STATIC("skjema-static", { true }),
    ;

    fun accepts(kind: Kind<*>): Boolean = acceptedKinds(kind)
}

private class BoundField(
    val source: Element,
    val tag: FieldTag,
    val located: LocatedField,
    val editable: Boolean,
) {
    val path: String get() = located.path
    val kind: Kind<*> get() = located.kind
    val value: String? get() = located.text
}

internal fun renderFields(page: Element, context: RenderContext) =
    FieldTag.entries.forEach { tag ->
        page.select(tag.tagName).forEach { element ->
            element.replaceWith(renderField(bind(element, tag, context)))
        }
    }

internal fun hiddenInput(path: String, context: RenderContext): Element {
    val located = context.scalar(SkjemaTag.BARCODE.tagName, path)
    return inputElement(InputType.HIDDEN, located.text.orEmpty()).also { input -> constrain(input, located) }
}

private fun bind(element: Element, tag: FieldTag, context: RenderContext): BoundField {
    val path = element.requireAttr(TemplateAttribute.PATH)
    val located = context.scalar(tag.tagName, path)
    if (!tag.accepts(located.kind)) {
        throw SkjemaRenderException("<${tag.tagName} path=\"$path\"> passer ikke med felttype ${located.kind.name}")
    }
    return BoundField(
        source = element,
        tag = tag,
        located = located,
        editable = context.mode == RenderMode.FILL && tag != FieldTag.STATIC,
    )
}

private fun renderField(field: BoundField): Element {
    val wrapper = copyStyle(field.source, Element("span").addClass(CssClass.FIELD).addClass(field.tag.tagName))
    if (!field.editable) wrapper.attr(DataAttribute.PATH, field.path)
    val kind = field.kind
    if (field.tag == FieldTag.TEXTAREA && kind is Kind.Multiline) {
        wrapper.attr("style", "--skjema-lines: ${kind.lines};" + wrapper.attr("style"))
    }
    val content = when (field.tag) {
        FieldTag.CHECKBOX -> listOf(checkbox(field))
        FieldTag.RADIO if kind is Kind.Choice -> kind.options.map { option -> radioOption(field, option) }
        else -> listOf(if (field.editable) editableInput(field) else displayValue(field))
    }
    return wrapper.appendChildren(content)
}

private fun displayValue(field: BoundField): Element {
    val unit = field.source.attrOrNull(TemplateAttribute.UNIT)
    return Element("span").addClass(CssClass.VALUE).text(displayText(field.located.scalar.value, unit))
}

private fun editableInput(field: BoundField): Element {
    val value = field.value.orEmpty()
    val input = when (val kind = field.kind) {
        is Kind.Multiline -> Element("textarea")
            .attr("rows", kind.lines.toString())
            .attr("wrap", "off")
            .text(value)
        is Kind.Choice -> select(field, kind.options)
        Kind.Date -> inputElement(InputType.DATE, value)
        Kind.Number -> inputElement(InputType.TEXT, value).attr("inputmode", "decimal")
        is Kind.Text, Kind.Bool -> inputElement(InputType.TEXT, value)
    }
    return input.addClass(CssClass.INPUT).also { constrain(it, field.located) }
}

private fun select(field: BoundField, options: List<Option>): Element {
    val select = Element("select")
    select.appendElement("option").attr("value", "")
    options.forEach { option ->
        select.appendElement("option")
            .attr("value", option.value)
            .attr("selected", option.value == field.value)
            .text(option.displayName)
    }
    return select
}

private fun radioOption(field: BoundField, option: Option): Element {
    val label = Element("span").addClass(CssClass.OPTION_LABEL).text(option.displayName)
    val choice = choice(
        field = field,
        input = inputElement(InputType.RADIO, option.value),
        checked = option.value == field.value,
        label = listOf(label),
    )
    return Element("span").addClass(CssClass.RADIO_OPTION).appendChild(choice)
}

private fun checkbox(field: BoundField): Element {
    val labelNodes = field.source.childNodes().toList()
    val label = if (labelNodes.isEmpty()) {
        emptyList()
    } else {
        listOf(Element("span").addClass(CssClass.OPTION_LABEL).appendChildren(labelNodes))
    }
    return choice(
        field = field,
        input = inputElement(InputType.CHECKBOX),
        checked = field.value.toBoolean(),
        label = label,
    )
}

private fun choice(field: BoundField, input: Element, checked: Boolean, label: List<Node>): Element {
    val box = Element("span").addClass(CssClass.CHECK)
    if (field.editable) {
        identify(input, field.located)
        markRequired(input, field.located)
        box.appendChild(input.attr("checked", checked))
    } else if (checked) {
        box.text(CHECKED_MARK)
    }
    return Element("label").addClass(CssClass.CHOICE).appendChild(box).appendChildren(label)
}

private fun constrain(input: Element, located: LocatedField) {
    identify(input, located)
    markRequired(input, located)
    when (val kind = located.kind) {
        is Kind.Text -> {
            kind.maxLength?.let { input.attr("maxlength", it.toString()) }
            kind.pattern?.let { pattern(input, it) }
        }
        is Kind.Multiline -> {
            input.attr("maxlength", kind.maxLength.toString())
                .attr(DataAttribute.MAX_LINES, kind.lines.toString())
                .attr(DataAttribute.MAX_LINE_LENGTH, kind.lineLength.toString())
            kind.pattern?.let { pattern(input, it) }
        }
        Kind.Number -> input.attr("pattern", NUMBER_PATTERN).attr("title", NUMBER_PATTERN_MESSAGE)
        Kind.Date, Kind.Bool, is Kind.Choice -> Unit
    }
}

private fun pattern(input: Element, pattern: SkjemaField.Pattern): Element =
    input.attr("pattern", pattern.regex).attr("title", pattern.message)

private fun identify(input: Element, located: LocatedField) {
    input.attr("name", located.path)
        .attr(DataAttribute.PATH, located.path)
        .attr(DataAttribute.TYPE, located.kind.dataType.value)
}

private fun markRequired(input: Element, located: LocatedField) {
    if (!located.required) return
    if (isInList(located.path)) input.attr(DataAttribute.REQUIRED, true) else input.attr("required", true)
}

private fun isInList(path: String): Boolean = path.contains('[')
