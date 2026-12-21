package no.nav.pensjon.brev.pdfbygger.skjema.render

import com.fasterxml.jackson.databind.JsonNode
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaDefinition
import org.jsoup.Jsoup
import org.jsoup.nodes.DataNode
import org.jsoup.nodes.Element

class SkjemaRenderer(
    private val readResource: (String) -> String = { path ->
        SkjemaRenderer::class.java.getResource(path)?.readText(Charsets.UTF_8)
            ?: throw SkjemaRenderException("Fant ikke ressurs $path")
    },
) {
    private val fillScript by lazy { readResource("/skjema/common/fill.js") }
    private val fillScriptHash by lazy { sha256Source(fillScript) }
    private val selfClosing = Regex("""<(skjema-[a-z-]+)(\s[^<>]*?)?\s*/>""")

    fun contentSecurityPolicy(mode: RenderMode): String = contentSecurityPolicy(mode, fillScriptHash)

    fun render(definition: SkjemaDefinition, model: JsonNode, mode: RenderMode): String {
        val document = Jsoup.parse(
            """<!DOCTYPE html><html><head><meta charset="utf-8"></head><body></body></html>"""
        )
        document.selectFirst("html")?.attr("lang", definition.htmlLang)
        document.outputSettings().prettyPrint(false)
        document.head().appendElement("meta")
            .attr("http-equiv", "Content-Security-Policy")
            .attr("content", contentSecurityPolicy(mode))
        document.title(definition.title)
        val stylesheets = listOf(readResource("/skjema/common/components.css")) +
            definition.css.map { readResource(definition.resourcePath(it)) }
        document.head().appendElement("style").appendChild(DataNode(stylesheets.joinToString("\n")))
        if (mode == RenderMode.FILL) {
            document.head().appendElement("script").appendChild(DataNode(fillScript))
        }
        val body = document.body()
        body.addClass(CssClass.SKJEMA).addClass(mode.cssClass)

        val context = RenderContext(definition, model, mode)
        definition.pages.forEach { page ->
            parse(readResource(definition.resourcePath(page))).children().forEach { root ->
                if (root.tagName() != SkjemaTag.PAGE.tagName) {
                    throw SkjemaRenderException(
                        "$page: rotelement må være ${SkjemaTag.PAGE.tagName}, fant ${root.tagName()}",
                    )
                }
                renderPage(root, context).forEach { body.appendChild(it) }
            }
        }
        if (mode == RenderMode.FILL) barcodeHiddenInputs(body, context)
        body.select("*").firstOrNull { it.tagName().startsWith("skjema-") }?.let {
            throw SkjemaRenderException("Ukjent komponent <${it.tagName()}>")
        }
        return document.outerHtml()
    }

    private fun parse(html: String): Element {
        val expanded = html.replace(selfClosing) { match ->
            val (tag, attributes) = match.destructured
            "<$tag$attributes></$tag>"
        }
        return Jsoup.parseBodyFragment(expanded).body()
    }

    private fun renderPage(template: Element, context: RenderContext): List<Element> {
        val repeatFor = template.attrOrNull(TemplateAttribute.REPEAT_FOR)
            ?: return listOf(renderCopy(template.clone(), context, null, 0))
        val capacity = context.listCapacity(repeatFor)
        val count = context.count(repeatFor)
        val rows = if (context.mode == RenderMode.FILL) count + 1 else count
        val pages = maxOf(1, (rows + capacity - 1) / capacity)
        return (0 until pages).map { pageIndex ->
            renderCopy(template.clone(), context, repeatFor, pageIndex * capacity)
        }
    }
}
