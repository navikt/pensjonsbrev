package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.fasterxml.jackson.databind.node.ObjectNode
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Definisjon
import no.nav.pensjon.brev.pdfbygger.skjema.e001.E001Skjema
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

    private fun render(definisjon: SkjemaDefinisjon<*>, modell: Any, visning: Visning): Document =
        Jsoup.parse(renderer.render(definisjon, mapper.valueToTree(modell), visning))

    private val utfyltE001 = E001Skjema(
        formaal = E001Skjema.Formaal.MEDDELELSE_AV_OPPLYSNINGER,
        angaaende = E001Skjema.Personkategori.PENSJONIST,
        mottakerInstitusjon = E001Skjema.Institusjon(navn = "ZUS", adresse = "Linje 1\nLinje 2"),
        trygdede = E001Skjema.Trygdede(etternavn = "Agent", fornavn = "Opprett", kjoenn = E001Skjema.Kjoenn.M),
        foedsel = E001Skjema.Foedsel(foedselsdato = LocalDate.of(1961, 2, 23)),
        personnummer = E001Skjema.Personnummer(senderInstitusjon = "12345678901"),
        anmodning = E001Skjema.Anmodning(type = E001Skjema.Anmodningstype.ANMODNING, gjelderFelt2 = true, blanketter = true, blankettListe = "E205"),
        endredeForutsetninger = E001Skjema.EndredeForutsetninger(totalBeloepFoerSkatt = BigDecimal("12345")),
        diverse = "Fritekst",
        utfyllendeInstitusjon = E001Skjema.UtfyllendeInstitusjon(betegnelse = "NAV", dato = LocalDate.of(2026, 12, 1)),
    )

    @Test
    fun `alle felter i E001-modellen er koblet til en komponent og alle komponenter finnes i modellen`() {
        val dokument = render(E001Definisjon, E001Skjema(), Visning.FILL)
        val iMal = dokument.select("[data-path]").map { SkjemaModellSpec.normaliser(it.attr("data-path")) }.toSet()
        val iModell = E001Definisjon.spec.bladfelter().map { it.path }.toSet()
        assertEquals(iModell, iMal)
    }

    @Test
    fun `E001 rendres som fem A4-sider i begge visninger`() {
        Visning.entries.forEach { visning ->
            assertEquals(5, render(E001Definisjon, utfyltE001, visning).select("section.skjema-page").size)
        }
    }

    @Test
    fun `utfylling gir samme modell tilbake`() {
        val dokument = render(E001Definisjon, utfyltE001, Visning.FILL)
        val samlet = E001Definisjon.normaliser(mapper, samle(dokument))
        assertEquals(mapper.valueToTree<JsonNode>(utfyltE001), samlet)
    }

    @Test
    fun `utfylling av tabell gir samme modell tilbake`() {
        val modell = TestSkjema(
            navn = "Ola",
            status = TestSkjema.Status.AKTIV,
            perioder = (1..4).map { TestSkjema.Periode(LocalDate.of(2020, 1, it), BigDecimal(it * 100), TestSkjema.Land.SE) },
        )
        val samlet = TestSkjemaDefinisjon.normaliser(mapper, samle(render(TestSkjemaDefinisjon, modell, Visning.FILL)))
        assertEquals(mapper.valueToTree<JsonNode>(modell), samlet)
    }

    @ParameterizedTest
    @CsvSource("0,1,1", "2,1,1", "3,1,2", "4,2,2", "7,3,3")
    fun `tabellside gjentas etter kapasitet`(rader: Int, displaySider: Int, fillSider: Int) {
        val modell = TestSkjema(navn = "Ola", perioder = List(rader) { TestSkjema.Periode(LocalDate.of(2020, 1, 1)) })
        assertEquals(1 + displaySider, render(TestSkjemaDefinisjon, modell, Visning.DISPLAY).select("section.skjema-page").size)
        assertEquals(1 + fillSider, render(TestSkjemaDefinisjon, modell, Visning.FILL).select("section.skjema-page").size)
    }

    @Test
    fun `display formaterer verdier`() {
        val dokument = render(E001Definisjon, utfyltE001, Visning.DISPLAY)
        fun verdi(path: String) = dokument.selectFirst("[data-path=\"$path\"]")!!.text()
        assertEquals("23.02.1961", verdi("foedsel.foedselsdato"))
        assertEquals("M", verdi("trygdede.kjoenn"))
        assertEquals("12345kr", verdi("endredeForutsetninger.totalBeloepFoerSkatt").filter { it.isLetterOrDigit() })
        assertEquals(listOf("X"), dokument.select(".skjema-option .skjema-check").map { it.text() }.filter { it.isNotEmpty() }.take(1))
        assertTrue(dokument.select("input, select, textarea").isEmpty())
    }

    @Test
    fun `fill-visning reflekterer valideringer fra modellen`() {
        val dokument = render(E001Definisjon, utfyltE001, Visning.FILL)
        val etternavn = dokument.selectFirst("input[data-path=trygdede.etternavn]")!!
        assertEquals("60", etternavn.attr("maxlength"))
        assertTrue(etternavn.hasAttr("required"))
        assertEquals("[0-9]{11}", dokument.selectFirst("input[data-path=personnummer.senderInstitusjon]")!!.attr("pattern"))
        assertEquals("2", dokument.selectFirst("textarea[data-path=mottakerInstitusjon.adresse]")!!.attr("rows"))
        assertEquals(listOf("", "M", "F"), dokument.select("select[data-path=trygdede.kjoenn] option").map { it.attr("value") })
        assertTrue(dokument.select("input[data-path^=delB]").isEmpty())
        assertTrue(dokument.selectFirst("[data-path=delB.svar.henvendelseAv]")!!.hasClass("skjema-readonly"))
    }

    @Test
    fun `alle valideringsregler i modellen finnes som attributter i fill-html`() {
        listOf(
            E001Definisjon to E001Skjema(),
            TestSkjemaDefinisjon to TestSkjema(perioder = listOf(TestSkjema.Periode())),
        ).forEach { (definisjon, modell) ->
            val felter = render(definisjon, modell, Visning.FILL).select("input[data-path], select[data-path], textarea[data-path]")
            assertTrue(felter.isNotEmpty())
            felter.forEach { felt ->
                val path = felt.attr("data-path")
                val spec = definisjon.spec.spec(path)!!
                val iListe = path.contains('[')
                assertEquals(spec.required && !iListe, felt.hasAttr("required"), "required $path")
                assertEquals(spec.required && iListe, felt.hasAttr("data-required"), "data-required $path")
                assertEquals(spec.maxLength?.toString() ?: "", felt.attr("maxlength"), "maxlength $path")
                assertEquals(spec.maxLines?.toString() ?: "", felt.attr("data-max-lines"), "data-max-lines $path")
                assertEquals(spec.maxLineLength?.toString() ?: "", felt.attr("data-max-line-length"), "data-max-line-length $path")
                spec.pattern?.let { assertEquals(it.regex, felt.attr("pattern"), "pattern $path") }
            }
            val paakrevde = definisjon.spec.bladfelter().filter { it.required && !it.readonly }.map { it.path }.toSet()
            val merket = felter.filter { it.hasAttr("required") || it.hasAttr("data-required") }
                .map { SkjemaModellSpec.normaliser(it.attr("data-path")) }.toSet()
            assertEquals(paakrevde, merket)
        }
    }

    @Test
    fun `ukjent path i mal feiler`() {
        val definisjon = object : SkjemaDefinisjon<TestSkjema>("TEST", "x", TestSkjema::class.java, listOf("side1.html")) {}
        val renderer = SkjemaRenderer { sti -> if (sti.endsWith("side1.html")) "<skjema-page><skjema-text path=\"finnesIkke\"/></skjema-page>" else "" }
        assertThrows<SkjemaRenderFeil> { renderer.render(definisjon, mapper.valueToTree(TestSkjema()), Visning.DISPLAY) }
    }

    private fun samle(dokument: Document): ObjectNode {
        val rot = JsonNodeFactory.instance.objectNode()
        dokument.select("input[data-path], select[data-path], textarea[data-path]")
            .filterNot { it.hasAttr("disabled") }
            .forEach { e ->
                val path = e.attr("data-path")
                val type = e.attr("data-type")
                val verdi: String? = when {
                    e.tagName() == "textarea" -> e.wholeText()
                    e.tagName() == "select" -> e.selectFirst("option[selected]")?.attr("value")
                    e.attr("type") == "radio" -> if (e.hasAttr("checked")) e.attr("value") else return@forEach
                    e.attr("type") == "checkbox" -> e.hasAttr("checked").toString()
                    else -> e.attr("value")
                }?.takeIf { it.isNotEmpty() }
                sett(rot, path, verdi, type)
            }
        fjernTommeRader(rot)
        return rot
    }

    private fun sett(rot: ObjectNode, path: String, verdi: String?, type: String) {
        val deler = path.split('.')
        var node: JsonNode = rot
        deler.forEachIndexed { i, del ->
            val navn = del.substringBefore('[')
            val indeks = del.substringAfter('[', "").removeSuffix("]").toIntOrNull()
            val siste = i == deler.lastIndex
            val obj = node as ObjectNode
            if (indeks != null) {
                val liste = obj.withArray(navn) as ArrayNode
                while (liste.size() <= indeks) liste.addObject()
                node = liste[indeks]
            } else if (siste) {
                when {
                    verdi == null -> obj.putNull(navn)
                    type == "boolean" -> obj.put(navn, verdi.toBoolean())
                    type == "number" -> obj.put(navn, BigDecimal(verdi.replace(',', '.')))
                    else -> obj.put(navn, verdi)
                }
            } else {
                node = obj.get(navn) ?: obj.putObject(navn)
            }
        }
    }

    private fun fjernTommeRader(node: JsonNode) {
        node.properties().forEach { (_, barn) ->
            if (barn is ArrayNode) {
                val beholdes = barn.filter { rad -> rad.properties().any { !it.value.isNull } }
                barn.removeAll()
                beholdes.forEach { barn.add(it) }
            } else if (barn.isObject) {
                fjernTommeRader(barn)
            }
        }
    }
}
