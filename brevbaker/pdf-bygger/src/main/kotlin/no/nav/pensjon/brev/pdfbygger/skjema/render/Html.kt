package no.nav.pensjon.brev.pdfbygger.skjema.render

import no.nav.brev.skjema.SkjemaField
import org.jsoup.nodes.Element

internal enum class SkjemaTag(val tagName: String) {
    PAGE("skjema-page"),
    BARCODE("skjema-barcode"),
}

internal enum class TemplateAttribute(val attributeName: String) {
    PATH("path"),
    UNIT("unit"),
    DATA("data"),
    MODULE("module"),
    HEIGHT("height"),
    LABEL("label"),
    REPEAT_FOR("repeat-for"),
    REPEAT("data-repeat"),
}

internal enum class DataAttribute(val attributeName: String) {
    PATH("data-path"),
    TYPE("data-type"),
    REQUIRED("data-required"),
    MAX_LINES("data-max-lines"),
    MAX_LINE_LENGTH("data-max-line-length"),
}

internal enum class CssClass(val className: String) {
    SKJEMA("skjema"),
    FILL("skjema-fill"),
    DISPLAY("skjema-display"),
    PAGE("skjema-page"),
    FIELD("skjema-field"),
    VALUE("skjema-value"),
    INPUT("skjema-input"),
    CHECK("skjema-check"),
    CHOICE("skjema-choice"),
    OPTION_LABEL("skjema-option-label"),
    RADIO_OPTION("skjema-radio-option"),
    BARCODE("skjema-barcode"),
    BARCODE_LABEL("skjema-barcode-label"),
}

internal enum class InputType(val value: String) {
    TEXT("text"),
    DATE("date"),
    HIDDEN("hidden"),
    RADIO("radio"),
    CHECKBOX("checkbox"),
}

internal enum class DataType(val value: String) {
    TEXT("text"),
    NUMBER("number"),
    DATE("date"),
    BOOLEAN("boolean"),
    ENUM("enum"),
}

internal val SkjemaField.Kind<*>.dataType: DataType
    get() = when (this) {
        is SkjemaField.Kind.Text, is SkjemaField.Kind.Multiline -> DataType.TEXT
        SkjemaField.Kind.Number -> DataType.NUMBER
        SkjemaField.Kind.Date -> DataType.DATE
        SkjemaField.Kind.Bool -> DataType.BOOLEAN
        is SkjemaField.Kind.Choice -> DataType.ENUM
    }

internal val SkjemaField.Kind<*>.name: String
    get() = this::class.simpleName.orEmpty()

internal val RenderMode.cssClass: CssClass
    get() = when (this) {
        RenderMode.FILL -> CssClass.FILL
        RenderMode.DISPLAY -> CssClass.DISPLAY
    }

internal fun Element.attrOrNull(attribute: TemplateAttribute): String? =
    attr(attribute.attributeName).takeIf { it.isNotBlank() }

internal fun Element.requireAttr(attribute: TemplateAttribute): String =
    attrOrNull(attribute) ?: throw SkjemaRenderException("<${tagName()}> mangler ${attribute.attributeName}")

internal fun Element.attr(attribute: DataAttribute, value: String): Element = attr(attribute.attributeName, value)

internal fun Element.attr(attribute: DataAttribute, value: Boolean): Element = attr(attribute.attributeName, value)

internal fun Element.addClass(cssClass: CssClass): Element = addClass(cssClass.className)

internal fun Element.selectTag(tag: SkjemaTag): List<Element> = select(tag.tagName)

internal fun inputElement(type: InputType, value: String? = null): Element =
    Element("input").attr("type", type.value).also { input -> value?.let { input.attr("value", it) } }

internal fun copyStyle(from: Element, to: Element): Element {
    from.classNames().forEach { to.addClass(it) }
    from.attr("style").takeIf { it.isNotBlank() }?.let { to.attr("style", it) }
    return to
}
