package no.nav.pensjon.brev.pdfbygger.skjema.render

import org.jsoup.nodes.Element

internal fun renderCopy(page: Element, context: RenderContext, repeatFor: String?, offset: Int): Element {
    expandRepeatedRows(page, context, repeatFor, offset)
    renderBarcodes(page, context)
    renderFields(page, context)
    return copyStyle(page, Element("section").addClass(CssClass.PAGE)).appendChildren(page.childNodes().toList())
}

private fun expandRepeatedRows(page: Element, context: RenderContext, repeatFor: String?, offset: Int) =
    page.select("[${TemplateAttribute.REPEAT.attributeName}]").forEach { template ->
        val list = template.requireAttr(TemplateAttribute.REPEAT)
        if (list != repeatFor) {
            val repeatForAttribute = TemplateAttribute.REPEAT_FOR.attributeName
            throw SkjemaRenderException("Gjentatt rad for $list må ligge på en side med $repeatForAttribute=\"$list\"")
        }
        template.removeAttr(TemplateAttribute.REPEAT.attributeName)
        (offset until offset + context.repeated(list).capacity).forEach { index ->
            template.before(rowFor(template, "$list[$index]"))
        }
        template.remove()
    }

private fun rowFor(template: Element, rowPath: String): Element =
    template.clone().also { row ->
        row.select("[${TemplateAttribute.PATH.attributeName}]").forEach {
            it.attr(TemplateAttribute.PATH.attributeName, "$rowPath.${it.attr(TemplateAttribute.PATH.attributeName)}")
        }
    }
