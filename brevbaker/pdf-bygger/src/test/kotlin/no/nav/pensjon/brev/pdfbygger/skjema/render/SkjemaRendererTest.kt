package no.nav.pensjon.brev.pdfbygger.skjema.render

import no.nav.pensjon.brev.pdfbygger.skjema.LeveattestDefinition
import no.nav.pensjon.brev.pdfbygger.skjema.MaxFilledModel
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaDefinition
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaModelSpec
import no.nav.pensjon.brev.pdfbygger.skjema.SkjemaRegistry
import no.nav.pensjon.brev.pdfbygger.skjema.TestSkjemaDefinition
import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjema
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.fasterxml.jackson.databind.node.ObjectNode
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.LeveattestSkjema
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.math.BigDecimal
import java.time.LocalDate

class SkjemaRendererTest {
    private val mapper = internalObjectMapper()
    private val renderer = SkjemaRenderer()

    private fun render(definition: SkjemaDefinition, model: Any, mode: RenderMode): Document =
        Jsoup.parse(renderer.render(definition, mapper.valueToTree(model), mode))

    private val filledLeveattest = LeveattestSkjema(
        LeveattestSkjema.Pensjonist(navn = "Ola Nordmann", foedselsnummer = "01019878910", adresse = "Linje 1\nLinje 2"),
        enhet = "4815",
    )

    private val filledTest = TestSkjema(
        navn = "Ola",
        status = TestSkjema.Status.AKTIV,
        bekreftet = true,
        perioder = listOf(TestSkjema.Periode(LocalDate.of(1961, 2, 23), BigDecimal("12345"), TestSkjema.Land.SE)),
    )

    private val alleSkjema = SkjemaRegistry.standard.definitions + TestSkjemaDefinition

    @Test
    fun `alle felter i modellen er koblet til en komponent og alle komponenter finnes i modellen`() {
        alleSkjema.forEach { definition ->
            val document = Jsoup.parse(renderer.render(definition, MaxFilledModel.create(definition.spec), RenderMode.FILL))
            val inTemplate = document.select("[data-path]").map { SkjemaModelSpec.normalize(it.attr("data-path")) }.toSet()
            val inModel = definition.spec.leafFields().map { it.path }.toSet()
            assertEquals(inModel, inTemplate, definition.id)
        }
    }

    @Test
    fun `LEVEATTEST rendres som to sider i begge visninger`() {
        RenderMode.entries.forEach { mode ->
            assertEquals(2, render(LeveattestDefinition, filledLeveattest, mode).select("section.skjema-page").size)
        }
    }

    @Test
    fun `utfylling gir samme modell tilbake`() {
        val document = render(LeveattestDefinition, filledLeveattest, RenderMode.FILL)
        val collected = LeveattestDefinition.normalize(mapper, collect(document))
        assertEquals(mapper.valueToTree<JsonNode>(filledLeveattest), collected)
    }

    @Test
    fun `utfylling av tabell gir samme modell tilbake`() {
        val model = TestSkjema(
            navn = "Ola",
            status = TestSkjema.Status.AKTIV,
            bekreftet = true,
            perioder = (1..4).map { TestSkjema.Periode(LocalDate.of(2020, 1, it), BigDecimal(it * 100), TestSkjema.Land.SE) },
        )
        val collected = TestSkjemaDefinition.normalize(mapper, collect(render(TestSkjemaDefinition, model, RenderMode.FILL)))
        assertEquals(mapper.valueToTree<JsonNode>(model), collected)
    }

    @ParameterizedTest
    @CsvSource("0,1,1", "2,1,1", "3,1,2", "4,2,2", "7,3,3")
    fun `tabellside gjentas etter kapasitet`(rows: Int, displayPages: Int, fillPages: Int) {
        val model = TestSkjema(navn = "Ola", perioder = List(rows) { TestSkjema.Periode(LocalDate.of(2020, 1, 1)) })
        assertEquals(1 + displayPages, render(TestSkjemaDefinition, model, RenderMode.DISPLAY).select("section.skjema-page").size)
        assertEquals(1 + fillPages, render(TestSkjemaDefinition, model, RenderMode.FILL).select("section.skjema-page").size)
    }

    @Test
    fun `display formaterer verdier`() {
        val document = render(TestSkjemaDefinition, filledTest, RenderMode.DISPLAY)
        fun value(path: String) = document.selectFirst("[data-path=\"$path\"]")!!.text()
        assertEquals("23.02.1961", value("perioder[0].fra"))
        assertEquals("Sverige", value("perioder[0].land"))
        assertEquals("12345kr", value("perioder[0].beloep").filter { it.isLetterOrDigit() })
        assertEquals(listOf("X", "X"), document.select(".skjema-check").map { it.text() }.filter { it.isNotEmpty() })
        assertTrue(document.select("input, select, textarea").isEmpty())
        assertTrue(document.select("script").isEmpty())
    }

    @Test
    fun `fill-visning reflekterer valideringer fra modellen`() {
        val document = render(LeveattestDefinition, filledLeveattest, RenderMode.FILL)
        val navn = document.selectFirst("textarea[data-path=pensjonist.navn], input[data-path=pensjonist.navn]")!!
        assertEquals("231", navn.attr("maxlength"))
        assertTrue(document.head().selectFirst("script")!!.data().contains("setCustomValidity"))
        assertTrue(navn.hasAttr("required"))
        assertEquals("[0-9]{11}", document.selectFirst("input[data-path=pensjonist.foedselsnummer]")!!.attr("pattern"))
        assertEquals("7", document.selectFirst("textarea[data-path=pensjonist.adresse]")!!.attr("rows"))

        val test = render(TestSkjemaDefinition, filledTest, RenderMode.FILL)
        assertEquals(listOf("", "NO", "SE"), test.select("select[data-path=perioder[0].land] option").map { it.attr("value") })
    }

    @Test
    fun `alle valideringsregler i modellen finnes som attributter i fill-html`() {
        alleSkjema.forEach { definition ->
            val fields = Jsoup.parse(renderer.render(definition, MaxFilledModel.create(definition.spec), RenderMode.FILL)).select("input[data-path], select[data-path], textarea[data-path]")
            assertTrue(fields.isNotEmpty())
            fields.forEach { field ->
                val path = field.attr("data-path")
                val spec = definition.spec.spec(path)!!
                val inList = path.contains('[')
                assertEquals(spec.required && !inList, field.hasAttr("required"), "${definition.id} required $path")
                assertEquals(spec.required && inList, field.hasAttr("data-required"), "data-required $path")
                assertEquals(spec.maxLength?.toString() ?: "", field.attr("maxlength"), "maxlength $path")
                assertEquals(spec.maxLines?.toString() ?: "", field.attr("data-max-lines"), "data-max-lines $path")
                assertEquals(spec.maxLineLength?.toString() ?: "", field.attr("data-max-line-length"), "data-max-line-length $path")
                spec.pattern?.let { assertEquals(it.regex, field.attr("pattern"), "pattern $path") }
            }
            val requiredPaths = definition.spec.leafFields().filter { it.required }.map { it.path }.toSet()
            val markedPaths = fields.filter { it.hasAttr("required") || it.hasAttr("data-required") }
                .map { SkjemaModelSpec.normalize(it.attr("data-path")) }.toSet()
            assertEquals(requiredPaths, markedPaths)
        }
    }

    @Test
    fun `strekkoder vises bare i display med verdier fra modellen`() {
        val display = render(LeveattestDefinition, filledLeveattest, RenderMode.DISPLAY)
        val strekkoder = display.select(".skjema-barcode")
        assertEquals(2, strekkoder.size)
        assertTrue(strekkoder.all { it.selectFirst("svg > path")!!.attr("d").startsWith("M0 0h2v1h-2z") })
        assertEquals("4815", display.selectFirst(".la-strekkode-side .skjema-barcode-label")!!.text())
        assertTrue(display.select("input").isEmpty())

        val fill = render(LeveattestDefinition, filledLeveattest, RenderMode.FILL)
        assertTrue(fill.select(".skjema-barcode").isEmpty())
        assertEquals("4815", fill.selectFirst("input[type=hidden][data-path=enhet]")!!.attr("value"))
        assertEquals(1, fill.select("[data-path=pensjonist.foedselsnummer]").size)

        val utenEnhet = render(LeveattestDefinition, filledLeveattest.copy(enhet = null), RenderMode.DISPLAY)
        assertTrue(utenEnhet.select(".skjema-barcode").isEmpty())
    }

    @Test
    fun `code128 gir riktige moduler med kontrollsiffer`() {
        val widths = Code128.widths("0101987891048150")
        assertEquals(listOf(2, 1, 1, 2, 1, 4), widths.take(6))
        assertEquals(listOf(2, 3, 3, 1, 1, 1, 2), widths.takeLast(7))
        assertEquals(11 * 18 + 13, widths.sum())
        assertThrows<SkjemaRenderException> { Code128.widths("æ") }
    }

    @Test
    fun `ukjent path i mal feiler`() {
        val definition = TestSkjemaDefinition
        val renderer = SkjemaRenderer { path -> if (path.endsWith("side1.html")) "<skjema-page><skjema-text path=\"finnesIkke\"/></skjema-page>" else "" }
        assertThrows<SkjemaRenderException> { renderer.render(definition, mapper.valueToTree(TestSkjema()), RenderMode.DISPLAY) }
    }

    @Test
    fun `textarea uten MaxLines feiler`() {
        val definition = TestSkjemaDefinition
        val renderer = SkjemaRenderer { path -> if (path.endsWith("side1.html")) "<skjema-page><skjema-textarea path=\"navn\"/></skjema-page>" else "" }
        assertThrows<SkjemaRenderException> { renderer.render(definition, mapper.valueToTree(TestSkjema()), RenderMode.DISPLAY) }
    }

    private fun collect(document: Document): ObjectNode {
        val root = JsonNodeFactory.instance.objectNode()
        document.select("input[data-path], select[data-path], textarea[data-path]")
            .filterNot { it.hasAttr("disabled") }
            .forEach { e ->
                val path = e.attr("data-path")
                val type = e.attr("data-type")
                val value: String? = when {
                    e.tagName() == "textarea" -> e.wholeText()
                    e.tagName() == "select" -> e.selectFirst("option[selected]")?.attr("value")
                    e.attr("type") == "radio" -> if (e.hasAttr("checked")) e.attr("value") else return@forEach
                    e.attr("type") == "checkbox" -> e.hasAttr("checked").toString()
                    else -> e.attr("value")
                }?.takeIf { it.isNotEmpty() }
                setValue(root, path, value, type)
            }
        removeEmptyRows(root)
        return root
    }

    private fun setValue(root: ObjectNode, path: String, value: String?, type: String) {
        val parts = path.split('.')
        var node: JsonNode = root
        parts.forEachIndexed { i, part ->
            val name = part.substringBefore('[')
            val index = part.substringAfter('[', "").removeSuffix("]").toIntOrNull()
            val isLast = i == parts.lastIndex
            val obj = node as ObjectNode
            if (index != null) {
                val list = obj.withArray(name) as ArrayNode
                while (list.size() <= index) list.addObject()
                node = list[index]
            } else if (isLast) {
                when {
                    value == null -> obj.putNull(name)
                    type == "boolean" -> obj.put(name, value.toBoolean())
                    type == "number" -> obj.put(name, BigDecimal(value.replace(',', '.')))
                    else -> obj.put(name, value)
                }
            } else {
                node = obj.get(name) ?: obj.putObject(name)
            }
        }
    }

    private fun removeEmptyRows(node: JsonNode) {
        node.properties().forEach { (_, barn) ->
            if (barn is ArrayNode) {
                val beholdes = barn.filter { row -> row.properties().any { !it.value.isNull } }
                barn.removeAll()
                beholdes.forEach { barn.add(it) }
            } else if (barn.isObject) {
                removeEmptyRows(barn)
            }
        }
    }
}
