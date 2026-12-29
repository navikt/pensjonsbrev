package no.nav.pensjon.brev.pdfbygger.skjema.render

import org.jsoup.nodes.Element
import java.util.Locale

private val placeholder = Regex("""\{([^{}]+)}""")

internal fun renderBarcodes(page: Element, context: RenderContext) =
    page.selectTag(SkjemaTag.BARCODE).forEach { element ->
        barcode(element, context)?.let { element.replaceWith(it) } ?: element.remove()
    }

internal fun barcodeHiddenInputs(body: Element, context: RenderContext) {
    val bound = body.select("[${DataAttribute.PATH.attributeName}]")
        .map { it.attr(DataAttribute.PATH.attributeName) }
        .toSet()
    (context.barcodePaths - bound).forEach { body.appendChild(hiddenInput(it, context)) }
}

private fun barcode(element: Element, context: RenderContext): Element? {
    val data = substitute(element.requireAttr(TemplateAttribute.DATA), context)
    val module = element.requireMillimeters(TemplateAttribute.MODULE)
    val height = element.requireMillimeters(TemplateAttribute.HEIGHT)
    val label = element.attrOrNull(TemplateAttribute.LABEL)?.let { substitute(it, context) }
    if (context.mode != RenderMode.DISPLAY || data == null) return null
    val wrapper = copyStyle(element, Element("div").addClass(CssClass.BARCODE))
    val modules = Code128.modules(data)
    wrapper.appendElement("svg")
        .attr("xmlns", "http://www.w3.org/2000/svg")
        .attr("role", "img")
        .attr("aria-label", "Strekkode")
        .attr("viewBox", "0 0 $modules 1")
        .attr("preserveAspectRatio", "none")
        .attr("shape-rendering", "crispEdges")
        .attr("width", millimeters(modules * module))
        .attr("height", "${height}mm")
        .appendElement("path").attr("d", Code128.path(data))
    label?.let { wrapper.appendElement("span").addClass(CssClass.BARCODE_LABEL).text(it) }
    return wrapper
}

private fun substitute(template: String, context: RenderContext): String? {
    val paths = placeholder.findAll(template).map { it.groupValues[1] }.toList()
    val values = paths.associateWith { context.scalar(SkjemaTag.BARCODE.tagName, it).text }
    context.barcodePaths += paths
    if (values.values.any { it == null }) return null
    return placeholder.replace(template) { match -> values[match.groupValues[1]].orEmpty() }
}

private fun Element.requireMillimeters(attribute: TemplateAttribute): Double =
    requireAttr(attribute).toDoubleOrNull()
        ?: throw SkjemaRenderException("<${tagName()}> ${attribute.attributeName} må være et tall (mm)")
private fun millimeters(value: Double): String = "${"%.3f".format(Locale.ROOT, value)}mm"
