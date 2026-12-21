package no.nav.pensjon.brev.pdfbygger.skjema.render

import no.nav.pensjon.brev.pdfbygger.skjema.EnumOption
import no.nav.pensjon.brev.pdfbygger.skjema.FieldSpec
import no.nav.pensjon.brev.pdfbygger.skjema.FieldType
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

private const val NUMBER_PATTERN = "-?[0-9]+([.,][0-9]+)?"
private const val NUMBER_PATTERN_MESSAGE = "Må være et tall"
private const val CHECKED_MARK = "X"

internal enum class FieldTag(val tagName: String, private val acceptedTypes: (FieldType) -> Boolean) {
    TEXT("skjema-text", { it == FieldType.TEXT }),
    TEXTAREA("skjema-textarea", { it == FieldType.TEXT }),
    NUMBER("skjema-number", { it == FieldType.NUMBER }),
    DATE("skjema-date", { it == FieldType.DATE }),
    SELECT("skjema-select", { it == FieldType.ENUM }),
    RADIO("skjema-radio", { it == FieldType.ENUM }),
    CHECKBOX("skjema-checkbox", { it == FieldType.BOOLEAN }),
    STATIC("skjema-static", { it.isScalar }),
    ;

    fun accepts(type: FieldType): Boolean = acceptedTypes(type)
}

private class BoundField(
    val source: Element,
    val tag: FieldTag,
    val path: String,
    val spec: FieldSpec,
    val value: String?,
    val editable: Boolean,
) {
    val lines: Int
        get() = spec.maxLines
            ?: throw SkjemaRenderException("<${tag.tagName} path=\"$path\"> krever @MaxLines på feltet")
}

internal fun renderFields(page: Element, context: RenderContext) =
    FieldTag.entries.forEach { tag ->
        page.select(tag.tagName).forEach { element ->
            element.replaceWith(renderField(bind(element, tag, context)))
        }
    }

internal fun hiddenInput(path: String, context: RenderContext): Element {
    val spec = context.scalarSpec(SkjemaTag.BARCODE.tagName, path)
    return inputElement(InputType.HIDDEN, context.value(path).orEmpty())
        .also { input -> constrain(input, spec, path) }
}

private fun bind(element: Element, tag: FieldTag, context: RenderContext): BoundField {
    val path = element.requireAttr(TemplateAttribute.PATH)
    val spec = context.fieldSpec(tag.tagName, path)
    if (!tag.accepts(spec.type)) {
        throw SkjemaRenderException("<${tag.tagName} path=\"$path\"> passer ikke med felttype ${spec.type}")
    }
    return BoundField(
        source = element,
        tag = tag,
        path = path,
        spec = spec,
        value = context.value(path),
        editable = context.mode == RenderMode.FILL && tag != FieldTag.STATIC,
    )
}

private fun renderField(field: BoundField): Element {
    val wrapper = copyStyle(field.source, Element("span").addClass(CssClass.FIELD).addClass(field.tag.tagName))
    if (!field.editable) wrapper.attr(DataAttribute.PATH, field.path)
    if (field.tag == FieldTag.TEXTAREA) {
        wrapper.attr("style", "--skjema-lines: ${field.lines};" + wrapper.attr("style"))
    }
    val content = when (field.tag) {
        FieldTag.CHECKBOX -> listOf(checkbox(field))
        FieldTag.RADIO -> field.spec.options.map { option -> radioOption(field, option) }
        else -> listOf(if (field.editable) editableInput(field) else displayValue(field))
    }
    return wrapper.appendChildren(content)
}

private fun displayValue(field: BoundField): Element {
    val unit = field.source.attrOrNull(TemplateAttribute.UNIT)
    return Element("span").addClass(CssClass.VALUE).text(formatValue(field.spec, field.value, unit))
}

private fun editableInput(field: BoundField): Element {
    val value = field.value.orEmpty()
    val input = when (field.tag) {
        FieldTag.TEXTAREA -> Element("textarea")
            .attr("rows", field.lines.toString())
            .attr("wrap", "off")
            .text(value)
        FieldTag.SELECT -> select(field)
        FieldTag.DATE -> inputElement(InputType.DATE, value)
        FieldTag.NUMBER -> inputElement(InputType.TEXT, value).attr("inputmode", "decimal")
        else -> inputElement(InputType.TEXT, value)
    }
    return input.addClass(CssClass.INPUT).also { constrain(it, field.spec, field.path) }
}

private fun select(field: BoundField): Element {
    val select = Element("select")
    select.appendElement("option").attr("value", "")
    field.spec.options.forEach { option ->
        select.appendElement("option")
            .attr("value", option.value)
            .attr("selected", option.value == field.value)
            .text(option.displayName)
    }
    return select
}

private fun radioOption(field: BoundField, option: EnumOption): Element {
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
        identify(input, field.spec, field.path)
        markRequired(input, field.spec, field.path)
        box.appendChild(input.attr("checked", checked))
    } else if (checked) {
        box.text(CHECKED_MARK)
    }
    return Element("label").addClass(CssClass.CHOICE).appendChild(box).appendChildren(label)
}

private fun constrain(input: Element, spec: FieldSpec, path: String) {
    identify(input, spec, path)
    spec.maxLength?.let { input.attr("maxlength", it.toString()) }
    spec.maxLines?.let { input.attr(DataAttribute.MAX_LINES, it.toString()) }
    spec.maxLineLength?.let { input.attr(DataAttribute.MAX_LINE_LENGTH, it.toString()) }
    markRequired(input, spec, path)
    when {
        spec.pattern != null -> input.attr("pattern", spec.pattern.regex).attr("title", spec.pattern.message)
        spec.type == FieldType.NUMBER -> input.attr("pattern", NUMBER_PATTERN).attr("title", NUMBER_PATTERN_MESSAGE)
    }
}

private fun identify(input: Element, spec: FieldSpec, path: String) {
    input.attr("name", path)
        .attr(DataAttribute.PATH, path)
        .attr(DataAttribute.TYPE, spec.type.dataType.value)
}

private fun markRequired(input: Element, spec: FieldSpec, path: String) {
    if (!spec.required) return
    if (isInList(path)) input.attr(DataAttribute.REQUIRED, true) else input.attr("required", true)
}

private fun isInList(path: String): Boolean = path.contains('[')
