package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class Visning { FILL, DISPLAY }

class SkjemaRenderFeil(melding: String) : RuntimeException(melding)

class SkjemaRenderer(
    private val lesRessurs: (String) -> String = { sti ->
        SkjemaRenderer::class.java.getResource(sti)?.readText(Charsets.UTF_8)
            ?: throw SkjemaRenderFeil("Fant ikke ressurs $sti")
    },
) {
    private val datoFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val selvlukkende = Regex("""<(skjema-[a-z-]+)(\s[^<>]*?)?\s*/>""")
    private val felttagger = listOf(
        "skjema-text", "skjema-textarea", "skjema-number", "skjema-date", "skjema-select",
        "skjema-radio", "skjema-option", "skjema-checkbox", "skjema-static",
    )

    fun render(definisjon: SkjemaDefinisjon<*>, modell: JsonNode, visning: Visning): String {
        val dokument = Jsoup.parse(
            """<!DOCTYPE html><html lang="nb"><head><meta charset="utf-8"></head><body></body></html>"""
        )
        dokument.outputSettings().prettyPrint(false)
        dokument.title(definisjon.tittel)
        dokument.head().appendElement("style").appendChild(
            org.jsoup.nodes.DataNode(
                (listOf(lesRessurs("/skjema/common/components.css")) + definisjon.css.map { lesRessurs(definisjon.ressursSti(it)) })
                    .joinToString("\n")
            )
        )
        val body = dokument.body()
        body.addClass("skjema").addClass(if (visning == Visning.FILL) "skjema-fill" else "skjema-display")
        body.attr("data-skjema", definisjon.id)

        val kontekst = Kontekst(definisjon, modell, visning)
        definisjon.sider.forEach { side ->
            parse(lesRessurs(definisjon.ressursSti(side))).children().forEach { rot ->
                if (rot.tagName() != "skjema-page") throw SkjemaRenderFeil("$side: rotelement må være skjema-page, fant ${rot.tagName()}")
                rendreSide(rot, kontekst).forEach { body.appendChild(it) }
            }
        }
        body.select("section.skjema-page").forEachIndexed { i, side -> side.attr("data-side", (i + 1).toString()) }
        body.select("*").firstOrNull { it.tagName().startsWith("skjema-") }?.let {
            throw SkjemaRenderFeil("Ukjent komponent <${it.tagName()}>")
        }
        return dokument.outerHtml()
    }

    private class Kontekst(val definisjon: SkjemaDefinisjon<*>, val modell: JsonNode, val visning: Visning) {
        val spec = definisjon.spec
    }

    private fun parse(html: String): Element =
        Jsoup.parseBodyFragment(html.replace(selvlukkende) { m -> "<${m.groupValues[1]}${m.groupValues[2]}></${m.groupValues[1]}>" }).body()

    private fun rendreSide(mal: Element, k: Kontekst): List<Element> {
        inkluder(mal, k)
        val repeatFor = mal.attr("repeat-for").takeIf { it.isNotBlank() }
        if (repeatFor == null) return listOf(rendreKopi(mal.clone(), k, null, 0))
        val kapasitet = kapasitet(repeatFor, k)
        val antall = SkjemaVerdier.antall(k.modell, repeatFor)
        val rader = if (k.visning == Visning.FILL) antall + 1 else antall
        val sider = maxOf(1, (rader + kapasitet - 1) / kapasitet)
        return (0 until sider).map { n -> rendreKopi(mal.clone(), k, repeatFor, n * kapasitet) }
    }

    private fun kapasitet(liste: String, k: Kontekst): Int {
        val spec = k.spec.spec(liste) ?: throw SkjemaRenderFeil("Ukjent liste $liste")
        if (spec.type != FeltType.LIST) throw SkjemaRenderFeil("$liste er ikke en liste")
        return spec.capacity ?: throw SkjemaRenderFeil("Liste $liste mangler kapasitet")
    }

    private fun inkluder(rot: Element, k: Kontekst) {
        rot.select("skjema-include").forEach { inkludering ->
            val innhold = parse(lesRessurs(k.definisjon.ressursSti(inkludering.attr("src"))))
            innhold.childNodes().toList().forEach { inkludering.before(it) }
            inkludering.remove()
        }
    }

    private fun rendreKopi(side: Element, k: Kontekst, repeatFor: String?, offset: Int): Element {
        side.select("[data-repeat]").forEach { mal ->
            val liste = mal.attr("data-repeat")
            if (liste != repeatFor) throw SkjemaRenderFeil("Gjentatt rad for $liste må ligge på en side med repeat-for=\"$liste\"")
            val kapasitet = kapasitet(liste, k)
            mal.removeAttr("data-repeat")
            (offset until offset + kapasitet).forEach { i ->
                val rad = mal.clone()
                rad.attr("data-row", "$liste[$i]")
                rad.select("[path]").forEach { it.attr("path", "$liste[$i].${it.attr("path")}") }
                mal.before(rad)
            }
            mal.remove()
        }
        felttagger.forEach { tag -> side.select(tag).forEach { it.replaceWith(felt(it, k)) } }
        side.select("skjema-row").forEach { it.replaceWith(rad(it)) }
        side.select("skjema-section").forEach { it.replaceWith(seksjon(it)) }
        side.select("skjema-box").forEach { it.replaceWith(kopierStil(it, Element("div").addClass("skjema-box")).appendChildren(it.childNodes().toList())) }
        return kopierStil(side, Element("section").addClass("skjema-page")).appendChildren(side.childNodes().toList())
    }

    private fun kopierStil(fra: Element, til: Element): Element {
        fra.classNames().forEach { til.addClass(it) }
        fra.attr("style").takeIf { it.isNotBlank() }?.let { til.attr("style", it) }
        return til
    }

    private fun note(element: Element): Element? =
        element.attr("note").takeIf { it.isNotBlank() }?.let { Element("small").addClass("skjema-note").text("($it)") }

    private fun seksjon(e: Element): Element {
        val hode = Element("div").addClass("skjema-section-head")
        e.attr("nr").takeIf { it.isNotBlank() }?.let { hode.appendElement("span").addClass("skjema-nr").text(it) }
        if (e.hasAttr("title")) {
            hode.appendElement("span").addClass("skjema-title").text(e.attr("title")).also { tittel -> note(e)?.let { tittel.appendText(" ").appendChild(it) } }
        }
        e.children().filter { it.tagName() == "skjema-head" }.forEach { ekstra ->
            hode.appendChildren(ekstra.childNodes().toList())
            ekstra.remove()
        }
        val kropp = Element("div").addClass("skjema-section-body").appendChildren(e.childNodes().toList())
        return kopierStil(e, Element("div").addClass("skjema-section")).appendChild(hode).appendChild(kropp)
    }

    private fun rad(e: Element): Element {
        val rad = kopierStil(e, Element("div").addClass("skjema-row"))
        rad.appendElement("span").addClass("skjema-row-nr").text(e.attr("nr"))
        val etikett = rad.appendElement("span").addClass("skjema-row-label").text(e.attr("label"))
        note(e)?.let { etikett.appendText(" ").appendChild(it) }
        rad.appendElement("span").addClass("skjema-row-content").appendChildren(e.childNodes().toList())
        return rad
    }

    private fun felt(e: Element, k: Kontekst): Element {
        val tag = e.tagName()
        if (tag == "skjema-static" && !e.hasAttr("path")) {
            return kopierStil(e, Element("span").addClass("skjema-field").addClass("skjema-static")).text(e.attr("text"))
        }
        val path = e.attr("path").takeIf { it.isNotBlank() } ?: throw SkjemaRenderFeil("<$tag> mangler path")
        val spec = k.spec.spec(path) ?: throw SkjemaRenderFeil("<$tag path=\"$path\"> finnes ikke i modellen ${k.definisjon.modellKlasse.simpleName}")
        sjekkType(tag, spec)
        val wrapper = kopierStil(e, Element("span").addClass("skjema-field").addClass(tag))
        if (spec.readonly) wrapper.addClass("skjema-readonly")
        val verdi = if (spec.readonly) null else SkjemaVerdier.tekst(k.modell, path)
        val fill = k.visning == Visning.FILL && !spec.readonly && tag != "skjema-static"
        if (!fill) wrapper.attr("data-path", path)

        when (tag) {
            "skjema-option" -> return valg(e, wrapper, spec, path, e.attr("value"), verdi, fill, k.visning)
            "skjema-checkbox" -> return avkrysning(e, wrapper, spec, path, verdi, fill, k.visning)
            "skjema-radio" -> {
                spec.options.forEach { opsjon ->
                    wrapper.appendChild(valg(Element("skjema-option"), Element("span").addClass("skjema-radio-option"), spec, path, opsjon.value, verdi, fill, k.visning))
                }
                return wrapper
            }
            "skjema-textarea" -> wrapper.attr("style", "--skjema-lines: ${spec.maxLines ?: 3};" + wrapper.attr("style"))
        }

        if (!fill) {
            return wrapper.appendChild(Element("span").addClass("skjema-value").text(formater(spec, verdi, e.attr("unit"))))
        }

        val input = when (tag) {
            "skjema-textarea" -> Element("textarea").attr("rows", (spec.maxLines ?: 3).toString()).text(verdi ?: "")
            "skjema-select" -> Element("select").also { select ->
                select.appendElement("option").attr("value", "").text("")
                spec.options.forEach { o ->
                    select.appendElement("option").attr("value", o.value).text(o.displayName).also { if (o.value == verdi) it.attr("selected", true) }
                }
            }
            "skjema-date" -> Element("input").attr("type", "date").attr("value", verdi ?: "")
            "skjema-number" -> Element("input").attr("type", "text").attr("inputmode", "decimal").attr("value", verdi ?: "")
            else -> Element("input").attr("type", "text").attr("value", verdi ?: "")
        }
        input.addClass("skjema-input").attr("name", path).attr("data-path", path).attr("data-type", dataType(spec))
        spec.maxLength?.let { input.attr("maxlength", it.toString()) }
        spec.maxLines?.let { input.attr("data-max-lines", it.toString()) }
        spec.maxLineLength?.let { input.attr("data-max-line-length", it.toString()) }
        paakrevd(input, spec, path)
        when {
            spec.pattern != null -> input.attr("pattern", spec.pattern.regex).attr("title", spec.pattern.message)
            spec.type == FeltType.NUMBER -> input.attr("pattern", "-?[0-9]+([.,][0-9]+)?").attr("title", "Må være et tall")
        }
        e.attr("unit").takeIf { it.isNotBlank() }?.let { wrapper.attr("data-unit", it) }
        return wrapper.appendChild(input)
    }

    private fun paakrevd(input: Element, spec: FeltSpec, path: String) {
        if (!spec.required) return
        if (path.contains('[')) input.attr("data-required", true) else input.attr("required", true)
    }

    private fun sjekkType(tag: String, spec: FeltSpec) {
        val gyldig = when (tag) {
            "skjema-text", "skjema-textarea" -> spec.type == FeltType.TEXT
            "skjema-number" -> spec.type == FeltType.NUMBER
            "skjema-date" -> spec.type == FeltType.DATE
            "skjema-select", "skjema-radio", "skjema-option" -> spec.type == FeltType.ENUM
            "skjema-checkbox" -> spec.type == FeltType.BOOLEAN
            else -> spec.type != FeltType.OBJECT && spec.type != FeltType.LIST
        }
        if (!gyldig) throw SkjemaRenderFeil("<$tag path=\"${spec.path}\"> passer ikke med felttype ${spec.type}")
    }

    private fun dataType(spec: FeltSpec): String = when (spec.type) {
        FeltType.NUMBER -> "number"
        FeltType.DATE -> "date"
        FeltType.BOOLEAN -> "boolean"
        FeltType.ENUM -> "enum"
        else -> "text"
    }

    private fun valg(e: Element, wrapper: Element, spec: FeltSpec, path: String, verdi: String, valgt: String?, fill: Boolean, visning: Visning): Element {
        val opsjon = spec.options.firstOrNull { it.value == verdi } ?: throw SkjemaRenderFeil("<skjema-option path=\"$path\"> har ukjent verdi \"$verdi\"")
        val boks = Element("span").addClass("skjema-check")
        if (fill) {
            boks.appendElement("input").attr("type", "radio").attr("name", path).attr("data-path", path)
                .attr("data-type", "enum").attr("value", opsjon.value)
                .also { if (opsjon.value == valgt) it.attr("checked", true) }
                .also { paakrevd(it, spec, path) }
        } else {
            if (visning == Visning.FILL) boks.addClass("skjema-readonly")
            if (opsjon.value == valgt) boks.text("X")
        }
        val etikett = Element("label").addClass("skjema-choice")
        etikett.appendChild(boks)
        if (!e.hasAttr("no-label")) {
            val tekst = Element("span").addClass("skjema-option-label")
            if (e.childNodeSize() > 0) tekst.appendChildren(e.childNodes().toList()) else tekst.text(opsjon.displayName)
            etikett.appendChild(tekst)
        }
        return wrapper.appendChild(etikett)
    }

    private fun avkrysning(e: Element, wrapper: Element, spec: FeltSpec, path: String, verdi: String?, fill: Boolean, visning: Visning): Element {
        val boks = Element("span").addClass("skjema-check")
        val krysset = verdi == "true"
        if (fill) {
            boks.appendElement("input").attr("type", "checkbox").attr("name", path).attr("data-path", path)
                .attr("data-type", "boolean")
                .also { if (krysset) it.attr("checked", true) }
                .also { paakrevd(it, spec, path) }
        } else {
            if (visning == Visning.FILL) boks.addClass("skjema-readonly")
            if (krysset) boks.text("X")
        }
        val etikett = Element("label").addClass("skjema-choice").appendChild(boks)
        if (e.childNodeSize() > 0) etikett.appendElement("span").addClass("skjema-option-label").appendChildren(e.childNodes().toList())
        return wrapper.appendChild(etikett)
    }

    private fun formater(spec: FeltSpec, verdi: String?, enhet: String): String {
        if (verdi == null) return ""
        val tekst = when (spec.type) {
            FeltType.DATE -> runCatching { LocalDate.parse(verdi).format(datoFormat) }.getOrDefault(verdi)
            FeltType.NUMBER -> runCatching { NumberFormat.getInstance(Locale.forLanguageTag("nb-NO")).format(BigDecimal(verdi)) }.getOrDefault(verdi)
            FeltType.ENUM -> spec.options.firstOrNull { it.value == verdi }?.displayName ?: verdi
            FeltType.BOOLEAN -> if (verdi == "true") "Ja" else "Nei"
            else -> verdi
        }
        return if (enhet.isNotBlank()) "$tekst $enhet" else tekst
    }
}
