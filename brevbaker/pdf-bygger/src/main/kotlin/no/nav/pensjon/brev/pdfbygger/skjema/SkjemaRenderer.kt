package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.text.NumberFormat
import java.time.LocalDate
import java.security.MessageDigest
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.Locale

enum class RenderMode { FILL, DISPLAY }

class SkjemaRenderException(message: String) : RuntimeException(message)

class SkjemaRenderer(
    private val readResource: (String) -> String = { path ->
        SkjemaRenderer::class.java.getResource(path)?.readText(Charsets.UTF_8)
            ?: throw SkjemaRenderException("Fant ikke ressurs $path")
    },
) {
    private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val fillScript by lazy { readResource("/skjema/common/fill.js") }
    private val fillScriptHash by lazy {
        "'sha256-${Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(fillScript.toByteArray(Charsets.UTF_8)))}'"
    }

    fun contentSecurityPolicy(mode: RenderMode): String = listOf(
        "default-src 'none'",
        "style-src 'unsafe-inline'",
        "img-src 'none'",
        "font-src 'none'",
        "script-src ${if (mode == RenderMode.FILL) fillScriptHash else "'none'"}",
        "base-uri 'none'",
        "form-action 'none'",
    ).joinToString("; ")
    private val placeholder = Regex("""\{([^{}]+)}""")
    private val selfClosing = Regex("""<(skjema-[a-z-]+)(\s[^<>]*?)?\s*/>""")
    private val fieldTags = listOf(
        "skjema-text", "skjema-textarea", "skjema-number", "skjema-date", "skjema-select",
        "skjema-radio", "skjema-option", "skjema-checkbox", "skjema-static",
    )

    fun render(definition: SkjemaDefinition, model: JsonNode, mode: RenderMode): String {
        val document = Jsoup.parse(
            """<!DOCTYPE html><html><head><meta charset="utf-8"></head><body></body></html>"""
        )
        document.selectFirst("html")?.attr("lang", definition.htmlLang)
        document.outputSettings().prettyPrint(false)
        document.head().appendElement("meta").attr("http-equiv", "Content-Security-Policy").attr("content", contentSecurityPolicy(mode))
        document.title(definition.title)
        document.head().appendElement("style").appendChild(
            org.jsoup.nodes.DataNode(
                (listOf(readResource("/skjema/common/components.css")) + definition.css.map { readResource(definition.resourcePath(it)) })
                    .joinToString("\n")
            )
        )
        if (mode == RenderMode.FILL) {
            document.head().appendElement("script").appendChild(org.jsoup.nodes.DataNode(fillScript))
        }
        val body = document.body()
        body.addClass("skjema").addClass(if (mode == RenderMode.FILL) "skjema-fill" else "skjema-display")
        body.attr("data-skjema", definition.id)

        val context = Context(definition, model, mode)
        definition.pages.forEach { page ->
            parse(readResource(definition.resourcePath(page))).children().forEach { root ->
                if (root.tagName() != "skjema-page") throw SkjemaRenderException("$page: rotelement må være skjema-page, fant ${root.tagName()}")
                renderPage(root, context).forEach { body.appendChild(it) }
            }
        }
        body.select("section.skjema-page").forEachIndexed { i, page -> page.attr("data-side", (i + 1).toString()) }
        body.select("*").firstOrNull { it.tagName().startsWith("skjema-") }?.let {
            throw SkjemaRenderException("Ukjent komponent <${it.tagName()}>")
        }
        return document.outerHtml()
    }

    private class Context(val definition: SkjemaDefinition, val model: JsonNode, val mode: RenderMode) {
        val spec = definition.spec
    }

    private fun parse(html: String): Element =
        Jsoup.parseBodyFragment(html.replace(selfClosing) { m -> "<${m.groupValues[1]}${m.groupValues[2]}></${m.groupValues[1]}>" }).body()

    private fun renderPage(template: Element, k: Context): List<Element> {
        include(template, k)
        val repeatFor = template.attr("repeat-for").takeIf { it.isNotBlank() }
        if (repeatFor == null) return listOf(renderCopy(template.clone(), k, null, 0))
        val capacityOf = capacityOf(repeatFor, k)
        val count = SkjemaValues.count(k.model, repeatFor)
        val rows = if (k.mode == RenderMode.FILL) count + 1 else count
        val pages = maxOf(1, (rows + capacityOf - 1) / capacityOf)
        return (0 until pages).map { n -> renderCopy(template.clone(), k, repeatFor, n * capacityOf) }
    }

    private fun capacityOf(list: String, k: Context): Int {
        val spec = k.spec.spec(list) ?: throw SkjemaRenderException("Ukjent liste $list")
        if (spec.type != FieldType.LIST) throw SkjemaRenderException("$list er ikke en liste")
        return spec.capacity ?: throw SkjemaRenderException("Liste $list mangler kapasitet")
    }

    private fun include(root: Element, k: Context) {
        root.select("skjema-include").forEach { inclusion ->
            val content = parse(readResource(k.definition.resourcePath(inclusion.attr("src"))))
            content.childNodes().toList().forEach { inclusion.before(it) }
            inclusion.remove()
        }
    }

    private fun renderCopy(page: Element, k: Context, repeatFor: String?, offset: Int): Element {
        page.select("[data-repeat]").forEach { template ->
            val list = template.attr("data-repeat")
            if (list != repeatFor) throw SkjemaRenderException("Gjentatt rad for $list må ligge på en side med repeat-for=\"$list\"")
            val capacityOf = capacityOf(list, k)
            template.removeAttr("data-repeat")
            (offset until offset + capacityOf).forEach { i ->
                val row = template.clone()
                row.attr("data-row", "$list[$i]")
                row.select("[path]").forEach { it.attr("path", "$list[$i].${it.attr("path")}") }
                template.before(row)
            }
            template.remove()
        }
        page.select("skjema-hidden").forEach { e -> hidden(e, k)?.let { e.replaceWith(it) } ?: e.remove() }
        page.select("skjema-barcode").forEach { e -> barcode(e, k)?.let { e.replaceWith(it) } ?: e.remove() }
        fieldTags.forEach { tag -> page.select(tag).forEach { it.replaceWith(field(it, k)) } }
        page.select("skjema-row").forEach { it.replaceWith(row(it)) }
        page.select("skjema-section").forEach { it.replaceWith(section(it)) }
        page.select("skjema-box").forEach { it.replaceWith(copyStyle(it, Element("div").addClass("skjema-box")).appendChildren(it.childNodes().toList())) }
        return copyStyle(page, Element("section").addClass("skjema-page")).appendChildren(page.childNodes().toList())
    }

    private fun copyStyle(from: Element, to: Element): Element {
        from.classNames().forEach { to.addClass(it) }
        from.attr("style").takeIf { it.isNotBlank() }?.let { to.attr("style", it) }
        return to
    }

    private fun note(element: Element): Element? =
        element.attr("note").takeIf { it.isNotBlank() }?.let { Element("small").addClass("skjema-note").text("($it)") }

    private fun section(e: Element): Element {
        val head = Element("div").addClass("skjema-section-head")
        e.attr("nr").takeIf { it.isNotBlank() }?.let { head.appendElement("span").addClass("skjema-nr").text(it) }
        if (e.hasAttr("title")) {
            head.appendElement("span").addClass("skjema-title").text(e.attr("title")).also { title -> note(e)?.let { title.appendText(" ").appendChild(it) } }
        }
        e.children().filter { it.tagName() == "skjema-head" }.forEach { extra ->
            head.appendChildren(extra.childNodes().toList())
            extra.remove()
        }
        val body = Element("div").addClass("skjema-section-body").appendChildren(e.childNodes().toList())
        return copyStyle(e, Element("div").addClass("skjema-section")).appendChild(head).appendChild(body)
    }

    private fun row(e: Element): Element {
        val row = copyStyle(e, Element("div").addClass("skjema-row"))
        row.appendElement("span").addClass("skjema-row-nr").text(e.attr("nr"))
        val label = row.appendElement("span").addClass("skjema-row-label").text(e.attr("label"))
        note(e)?.let { label.appendText(" ").appendChild(it) }
        row.appendElement("span").addClass("skjema-row-content").appendChildren(e.childNodes().toList())
        return row
    }

    private fun field(e: Element, k: Context): Element {
        val tag = e.tagName()
        if (tag == "skjema-static" && !e.hasAttr("path")) {
            return copyStyle(e, Element("span").addClass("skjema-field").addClass("skjema-static")).text(e.attr("text"))
        }
        val path = e.attr("path").takeIf { it.isNotBlank() } ?: throw SkjemaRenderException("<$tag> mangler path")
        val spec = k.spec.spec(path) ?: throw SkjemaRenderException("<$tag path=\"$path\"> finnes ikke i modellen ${k.definition.modelClass.simpleName}")
        checkType(tag, spec)
        val wrapper = copyStyle(e, Element("span").addClass("skjema-field").addClass(tag))
        if (spec.readonly) wrapper.addClass("skjema-readonly")
        val value = if (spec.readonly) null else SkjemaValues.text(k.model, path)
        val fill = k.mode == RenderMode.FILL && !spec.readonly && tag != "skjema-static"
        if (!fill) wrapper.attr("data-path", path)

        when (tag) {
            "skjema-option" -> return renderOption(e, wrapper, spec, path, e.attr("value"), value, fill, k.mode)
            "skjema-checkbox" -> return renderCheckbox(e, wrapper, spec, path, value, fill, k.mode)
            "skjema-radio" -> {
                spec.options.forEach { option ->
                    wrapper.appendChild(renderOption(Element("skjema-option"), Element("span").addClass("skjema-radio-option"), spec, path, option.value, value, fill, k.mode))
                }
                return wrapper
            }
            "skjema-textarea" -> wrapper.attr("style", "--skjema-lines: ${spec.maxLines ?: 3};" + wrapper.attr("style"))
        }

        if (!fill) {
            return wrapper.appendChild(Element("span").addClass("skjema-value").text(formatValue(spec, value, e.attr("unit"))))
        }

        val input = when (tag) {
            "skjema-textarea" -> Element("textarea").attr("rows", (spec.maxLines ?: 3).toString()).attr("wrap", "off").text(value ?: "")
            "skjema-select" -> Element("select").also { select ->
                select.appendElement("option").attr("value", "").text("")
                spec.options.forEach { o ->
                    select.appendElement("option").attr("value", o.value).text(o.displayName).also { if (o.value == value) it.attr("selected", true) }
                }
            }
            "skjema-date" -> Element("input").attr("type", "date").attr("value", value ?: "")
            "skjema-number" -> Element("input").attr("type", "text").attr("inputmode", "decimal").attr("value", value ?: "")
            else -> Element("input").attr("type", "text").attr("value", value ?: "")
        }
        input.addClass("skjema-input")
        constrain(input, spec, path)
        e.attr("unit").takeIf { it.isNotBlank() }?.let { wrapper.attr("data-unit", it) }
        return wrapper.appendChild(input)
    }

    private fun constrain(input: Element, spec: FieldSpec, path: String) {
        input.attr("name", path).attr("data-path", path).attr("data-type", dataType(spec))
        spec.maxLength?.let { input.attr("maxlength", it.toString()) }
        spec.maxLines?.let { input.attr("data-max-lines", it.toString()) }
        spec.maxLineLength?.let { input.attr("data-max-line-length", it.toString()) }
        markRequired(input, spec, path)
        when {
            spec.pattern != null -> input.attr("pattern", spec.pattern.regex).attr("title", spec.pattern.message)
            spec.type == FieldType.NUMBER -> input.attr("pattern", "-?[0-9]+([.,][0-9]+)?").attr("title", "Må være et tall")
        }
    }

    private fun scalarSpec(tag: String, path: String, k: Context): FieldSpec {
        val spec = k.spec.spec(path) ?: throw SkjemaRenderException("<$tag> refererer til $path som ikke finnes i modellen ${k.definition.modelClass.simpleName}")
        if (spec.type == FieldType.OBJECT || spec.type == FieldType.LIST) throw SkjemaRenderException("<$tag> kan ikke referere til ${spec.type} $path")
        return spec
    }

    private fun hidden(e: Element, k: Context): Element? {
        val path = e.attr("path").takeIf { it.isNotBlank() } ?: throw SkjemaRenderException("<skjema-hidden> mangler path")
        val spec = scalarSpec("skjema-hidden", path, k)
        if (k.mode != RenderMode.FILL) return null
        return Element("input").attr("type", "hidden").attr("value", SkjemaValues.text(k.model, path) ?: "")
            .also { constrain(it, spec, path) }
    }

    private fun substitute(tag: String, template: String, k: Context): String? {
        var complete = true
        val text = placeholder.replace(template) { match ->
            val path = match.groupValues[1]
            scalarSpec(tag, path, k)
            SkjemaValues.text(k.model, path) ?: "".also { complete = false }
        }
        return text.takeIf { complete }
    }

    private fun barcode(e: Element, k: Context): Element? {
        val template = e.attr("data").takeIf { it.isNotBlank() } ?: throw SkjemaRenderException("<skjema-barcode> mangler data")
        val module = e.attr("module").toDoubleOrNull() ?: throw SkjemaRenderException("<skjema-barcode> mangler module (mm)")
        val height = e.attr("height").toDoubleOrNull() ?: throw SkjemaRenderException("<skjema-barcode> mangler height (mm)")
        val data = substitute("skjema-barcode", template, k)
        val label = e.attr("label").takeIf { it.isNotBlank() }?.let { substitute("skjema-barcode", it, k) }
        if (k.mode != RenderMode.DISPLAY || data == null) return null
        val wrapper = copyStyle(e, Element("div").addClass("skjema-barcode"))
        val modules = Code128.modules(data)
        wrapper.appendElement("svg")
            .attr("xmlns", "http://www.w3.org/2000/svg")
            .attr("role", "img")
            .attr("aria-label", "Strekkode")
            .attr("viewBox", "0 0 $modules 1")
            .attr("preserveAspectRatio", "none")
            .attr("shape-rendering", "crispEdges")
            .attr("width", "${"%.3f".format(Locale.ROOT, modules * module)}mm")
            .attr("height", "${height}mm")
            .appendElement("path").attr("d", Code128.path(data))
        label?.let { wrapper.appendElement("span").addClass("skjema-barcode-label").text(it) }
        return wrapper
    }

    private fun markRequired(input: Element, spec: FieldSpec, path: String) {
        if (!spec.required) return
        if (path.contains('[')) input.attr("data-required", true) else input.attr("required", true)
    }

    private fun checkType(tag: String, spec: FieldSpec) {
        val valid = when (tag) {
            "skjema-text", "skjema-textarea" -> spec.type == FieldType.TEXT
            "skjema-number" -> spec.type == FieldType.NUMBER
            "skjema-date" -> spec.type == FieldType.DATE
            "skjema-select", "skjema-radio", "skjema-option" -> spec.type == FieldType.ENUM
            "skjema-checkbox" -> spec.type == FieldType.BOOLEAN
            else -> spec.type != FieldType.OBJECT && spec.type != FieldType.LIST
        }
        if (!valid) throw SkjemaRenderException("<$tag path=\"${spec.path}\"> passer ikke med felttype ${spec.type}")
    }

    private fun dataType(spec: FieldSpec): String = when (spec.type) {
        FieldType.NUMBER -> "number"
        FieldType.DATE -> "date"
        FieldType.BOOLEAN -> "boolean"
        FieldType.ENUM -> "enum"
        else -> "text"
    }

    private fun renderOption(e: Element, wrapper: Element, spec: FieldSpec, path: String, value: String, selected: String?, fill: Boolean, mode: RenderMode): Element {
        val option = spec.options.firstOrNull { it.value == value } ?: throw SkjemaRenderException("<skjema-option path=\"$path\"> har ukjent verdi \"$value\"")
        val box = Element("span").addClass("skjema-check")
        if (fill) {
            box.appendElement("input").attr("type", "radio").attr("name", path).attr("data-path", path)
                .attr("data-type", "enum").attr("value", option.value)
                .also { if (option.value == selected) it.attr("checked", true) }
                .also { markRequired(it, spec, path) }
        } else {
            if (mode == RenderMode.FILL) box.addClass("skjema-readonly")
            if (option.value == selected) box.text("X")
        }
        val label = Element("label").addClass("skjema-choice")
        label.appendChild(box)
        if (!e.hasAttr("no-label")) {
            val text = Element("span").addClass("skjema-option-label")
            if (e.childNodeSize() > 0) text.appendChildren(e.childNodes().toList()) else text.text(option.displayName)
            label.appendChild(text)
        }
        return wrapper.appendChild(label)
    }

    private fun renderCheckbox(e: Element, wrapper: Element, spec: FieldSpec, path: String, value: String?, fill: Boolean, mode: RenderMode): Element {
        val box = Element("span").addClass("skjema-check")
        val checked = value == "true"
        if (fill) {
            box.appendElement("input").attr("type", "checkbox").attr("name", path).attr("data-path", path)
                .attr("data-type", "boolean")
                .also { if (checked) it.attr("checked", true) }
                .also { markRequired(it, spec, path) }
        } else {
            if (mode == RenderMode.FILL) box.addClass("skjema-readonly")
            if (checked) box.text("X")
        }
        val label = Element("label").addClass("skjema-choice").appendChild(box)
        if (e.childNodeSize() > 0) label.appendElement("span").addClass("skjema-option-label").appendChildren(e.childNodes().toList())
        return wrapper.appendChild(label)
    }

    private fun formatValue(spec: FieldSpec, value: String?, unit: String): String {
        if (value == null) return ""
        val text = when (spec.type) {
            FieldType.DATE -> runCatching { LocalDate.parse(value).format(dateFormat) }.getOrDefault(value)
            FieldType.NUMBER -> SkjemaValues.number(value)?.let { NumberFormat.getInstance(Locale.forLanguageTag("nb-NO")).format(it) } ?: value
            FieldType.ENUM -> spec.options.firstOrNull { it.value == value }?.displayName ?: value
            FieldType.BOOLEAN -> if (value == "true") "Ja" else "Nei"
            else -> value
        }
        return if (unit.isNotBlank()) "$text $unit" else text
    }
}
