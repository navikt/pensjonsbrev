package no.nav.pensjon.brev.pdfbygger.skjema

import kotlinx.coroutines.runBlocking
import kotlinx.html.div
import kotlinx.html.p
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.skjema.Skjemaverdi
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

data class Broek(val teller: String?, val nevner: String?)

data class Kontakt(val navn: String?, val telefon: String?)

data class Testskjema(
    val navn: String?,
    val foedselsnummer: Skjemaverdi.Foedselsnummer?,
    val merknad: String?,
    val kontakt: Kontakt?,
    val ufoeregrad: Broek?,
    val enhet: Skjemaverdi.Enhetsnummer?,
)

internal object TestskjemaMal : Skjemamal<Testskjema>("TEST", Testskjema::class) {
    override val stoettedeSpraak = setOf(Markup.Spraak.BOKMAL)
    override val titler = mapOf(Markup.Spraak.BOKMAL to "Testskjema")
    override val css = ".test { color: red; }"

    override fun Regelbygger<Testskjema>.regler() {
        paakrevd(Testskjema::navn, Testskjema::kontakt)
        gruppe(Testskjema::kontakt) {
            paakrevd(Kontakt::navn)
            sjekk("Navn og telefon kan ikke være like") { it.navn != it.telefon }
        }
        gruppe(Testskjema::ufoeregrad) {
            paakrevd(Broek::teller, Broek::nevner)
        }
    }

    override fun Skjemabygger<Testskjema>.innhold() {
        side {
            felt(Testskjema::navn, "Navn")
            felt(Testskjema::foedselsnummer, "Fødselsnummer")
            felt(Testskjema::merknad, "Merknad", linjer = 3)
            div {
                gruppe(Testskjema::kontakt) {
                    felt(Kontakt::navn, "Navn på kontakt")
                    felt(Kontakt::telefon, "Telefon")
                }
            }
            gruppe(Testskjema::ufoeregrad) {
                felt(Broek::teller, "Teller")
                felt(Broek::nevner, "Nevner")
            }
            if (verdi(Testskjema::ufoeregrad) != null) p("har-ufoeregrad") { +"Har uføregrad" }
            strekkode("test-strekkode", data = verdi(Testskjema::foedselsnummer)?.verdi, modulMm = 0.2, hoeydeMm = 7.0)
        }
    }
}

internal object DobbeltFeltMal : Skjemamal<Testskjema>("DOBBELT", Testskjema::class) {
    override val stoettedeSpraak = setOf(Markup.Spraak.BOKMAL)
    override val titler = mapOf(Markup.Spraak.BOKMAL to "Dobbelt")
    override val css = ""

    override fun Regelbygger<Testskjema>.regler() {}

    override fun Skjemabygger<Testskjema>.innhold() {
        side { felt(Testskjema::navn, "Navn") }
        side { felt(Testskjema::navn, "Navn") }
    }
}

class SkjemamodellTest {
    private val gyldige = mapOf("navn" to "Ola", "kontakt.navn" to "Kari")

    private fun feil(verdier: Map<String, String>) =
        (TestskjemaMal.les(verdier) as Lest.Ugyldig).feil.associate { it.felt to it.melding }

    @Test
    fun `utfylt skjema overlever tur-retur`() {
        val skjema = Testskjema(
            navn = "Ola",
            foedselsnummer = Skjemaverdi.Foedselsnummer("12345678901"),
            merknad = "Linje 1\nLinje 2",
            kontakt = Kontakt("Kari", "12345678"),
            ufoeregrad = Broek("1", "2"),
            enhet = Skjemaverdi.Enhetsnummer("0000"),
        )
        assertEquals(Lest.Gyldig(skjema), TestskjemaMal.les(TestskjemaMal.modell.verdier(skjema)))
    }

    @Test
    fun `valgfrie felter og grupper kan vaere tomme`() {
        assertEquals(
            Lest.Gyldig(Testskjema("Ola", null, null, Kontakt("Kari", null), null, null)),
            TestskjemaMal.les(gyldige + mapOf("merknad" to "  ", "ufoeregrad.teller" to "")),
        )
    }

    @Test
    fun `alle feil meldes samlet`() {
        assertEquals(
            mapOf("navn" to "Må fylles ut", "foedselsnummer" to Felttyper.foedselsnummer.melding, "kontakt.navn" to "Må fylles ut"),
            feil(mapOf("foedselsnummer" to "123")),
        )
    }

    @Test
    fun `paabegynt valgfri gruppe maa fylles helt ut`() {
        assertEquals(mapOf("ufoeregrad.nevner" to "Må fylles ut"), feil(gyldige + ("ufoeregrad.teller" to "1")))
    }

    @Test
    fun `krav paa tvers av felter meldes paa gruppen`() {
        assertEquals(mapOf("kontakt" to "Navn og telefon kan ikke være like"), feil(gyldige + ("kontakt.telefon" to "Kari")))
    }

    @Test
    fun `alle felter maa vaere nullable uten standardverdi og ha gyldig navn`() {
        data class IkkeNullable(val navn: String)
        data class MedStandardverdi(val navn: String? = null)
        data class UgyldigNavn(val `fullt navn`: String?)

        assertThrows<IllegalStateException> { Skjemamodell(IkkeNullable::class) }
        assertThrows<IllegalStateException> { Skjemamodell(MedStandardverdi::class) }
        assertThrows<IllegalStateException> { Skjemamodell(UgyldigNavn::class) }
    }

    @Test
    fun `spraak som ikke stoettes avvises`() = runBlocking {
        assertFalse(TestskjemaMal.stoetter(Markup.Spraak.NYNORSK))
        assertThrows<IllegalStateException> { TestskjemaMal.tittel(Markup.Spraak.NYNORSK) }
        val resultat = SkjemaPdfService(WeasyPrintService("finnes-ikke")).lagPdf(TestskjemaMal, gyldige, Markup.Spraak.NYNORSK)
        assertEquals(SkjemaPdfService.Resultat.Ugyldig(listOf(TestskjemaMal.stoetterIkke(Markup.Spraak.NYNORSK))), resultat)
    }

    @Test
    fun `linjeskift fra nettleseren normaliseres`() {
        val lest = TestskjemaMal.les(gyldige + ("merknad" to "a\r\nb")) as Lest.Gyldig
        assertEquals("a\nb", lest.skjema.merknad)
    }
}

class SkjemarendererTest {
    private fun render(verdier: Map<String, String>, modus: Visningsmodus): Document =
        Jsoup.parse(Skjemarenderer.render(TestskjemaMal, verdier, Markup.Spraak.BOKMAL, modus))

    private fun Document.skjemaverdier() = forms().single().formData().associate { it.key() to it.value() }

    @Test
    fun `hvert modellfelt finnes noeyaktig en gang i editoren`() {
        val navn = render(emptyMap(), Visningsmodus.EDITOR).select("[name]:not(meta)").map { it.attr("name") }
        assertEquals(TestskjemaMal.modell.feltnavn.sorted(), navn.sorted())
    }

    @Test
    fun `html til nettleser har innebygde fonter, html til pdf har ikke`() {
        val nettleser = Skjemarenderer.render(TestskjemaMal, emptyMap(), Markup.Spraak.BOKMAL, Visningsmodus.VISNING)
        val pdf = Skjemarenderer.render(TestskjemaMal, emptyMap(), Markup.Spraak.BOKMAL, Visningsmodus.VISNING, fonter = "")
        assertEquals(2, Regex("data:font/woff2;base64,d09GMg").findAll(nettleser).count())
        assertFalse("@font-face" in pdf)
    }

    @Test
    fun `et felt kan bare skrives en gang`() {
        Visningsmodus.entries.forEach { modus ->
            assertThrows<IllegalStateException> { Skjemarenderer.render(DobbeltFeltMal, emptyMap(), Markup.Spraak.BOKMAL, modus) }
        }
    }

    @Test
    fun `ugyldig utkast beholdes, og felt uten plass paa siden blir skjult`() {
        val verdier = mapOf("navn" to "Ola", "foedselsnummer" to "12", "merknad" to "a\nb", "ufoeregrad.teller" to "1", "enhet" to "x")
        val editor = render(verdier, Visningsmodus.EDITOR)
        assertEquals(verdier, editor.skjemaverdier().filterValues { it.isNotEmpty() })
        assertEquals("hidden", editor.selectFirst("[name=enhet]")!!.attr("type"))
    }

    @Test
    fun `felter har ledetekst og hint fra modellen`() {
        val editor = render(emptyMap(), Visningsmodus.EDITOR)
        assertEquals("Navn på kontakt", editor.selectFirst("label[for=skjema-kontakt.navn]")!!.text())
        val foedselsnummer = editor.getElementById("skjema-foedselsnummer")!!
        assertEquals(Felttyper.foedselsnummer.moenster, foedselsnummer.attr("pattern"))
        assertFalse(foedselsnummer.hasAttr("required"))
        assertTrue(editor.getElementById("skjema-navn")!!.hasAttr("required"))
        assertTrue(editor.getElementById("skjema-kontakt.navn")!!.hasAttr("required"))
        assertFalse(editor.getElementById("skjema-ufoeregrad.teller")!!.hasAttr("required"))
    }

    @Test
    fun `visning har verdier uten skjemaelementer`() {
        val visning = render(mapOf("kontakt.navn" to "Kari"), Visningsmodus.VISNING)
        assertEquals("Kari", visning.selectFirst("[data-path=kontakt.navn] > .skjema-value")!!.text())
        assertEquals(0, visning.select("form, input, textarea, label").size)
    }

    @Test
    fun `innhold og strekkode avhenger av gyldige verdier`() {
        val uten = render(mapOf("foedselsnummer" to "123", "ufoeregrad.teller" to "1"), Visningsmodus.EDITOR)
        assertNull(uten.selectFirst(".har-ufoeregrad"))
        assertNull(uten.selectFirst(".test-strekkode svg"))

        val med = render(
            mapOf("foedselsnummer" to "12345678901", "ufoeregrad.teller" to "1", "ufoeregrad.nevner" to "2"),
            Visningsmodus.EDITOR,
        )
        assertEquals(1, med.select(".har-ufoeregrad").size)
        assertEquals(1, med.select(".test-strekkode svg").size)
    }

    @Test
    fun `verdier kan ikke bli til html`() {
        val farlig = "\"><script>alert(1)</script></textarea>"
        Visningsmodus.entries.forEach { modus ->
            val html = render(mapOf("navn" to farlig, "merknad" to farlig, "enhet" to farlig), modus)
            assertEquals(1, html.select("script").size)
            assertTrue(html.selectFirst("script")!!.data().contains("skjema-input"))
        }
    }
}
