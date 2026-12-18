package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjema
import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjemaType
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.brev.skjema.SkjemaType
import no.nav.brev.skjema.Skjemakatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SkjemakatalogTest {
    @Test
    fun `alle skjema i katalogen har ressurser og er registrert`() {
        assertEquals(Skjemakatalog.alle.map { it.id }.toSet(), SkjemaRegistry.standard.definitions.map { it.id }.toSet())
    }

    @Test
    fun `alle skjema har oppsett for alle spraak de har tittel paa`() {
        Skjemakatalog.alle.forEach { type ->
            type.spraak.forEach { spraak -> assertEquals(type.tittel(spraak), SkjemaRegistry.standard.get(type.id, spraak)?.title) }
        }
    }

    @Test
    fun `hver modellklasse brukes av kun ett skjema`() {
        assertEquals(Skjemakatalog.alle.size, Skjemakatalog.alle.map { it.modelClass }.toSet().size)
    }

    @Test
    fun `sider finnes ved konvensjon`() {
        assertEquals(listOf("side1.html", "side2.html"), TestSkjemaDefinition.pages)
    }

    @Test
    fun `spraakspesifikke sider brukes foer felles sider`() {
        val nynorsk = SkjemaDefinition(TestSkjemaType, SkjemaSpraak.NYNORSK)
        assertEquals("/skjema/TEST/side1.html", nynorsk.resourcePath("side1.html"))
        assertEquals("/skjema/TEST/nn/side2.html", nynorsk.resourcePath("side2.html"))
        assertEquals("/skjema/TEST/side2.html", TestSkjemaDefinition.resourcePath("side2.html"))
        assertEquals("nn", nynorsk.htmlLang)
        assertEquals("Testskjema nynorsk", nynorsk.title)
    }

    @Test
    fun `registeret har kun definisjoner for spraak skjemaet har tittel paa`() {
        val registry = SkjemaRegistry(listOf(TestSkjemaType))
        assertNull(registry.get("TEST", SkjemaSpraak.ENGELSK))
        assertEquals(SkjemaSpraak.NYNORSK, registry.get("TEST", SkjemaSpraak.NYNORSK)?.spraak)
    }

    @Test
    fun `skjema uten sider feiler ved oppstart`() {
        assertThrows<IllegalArgumentException> {
            SkjemaDefinition(SkjemaType("FINNES_IKKE", mapOf(SkjemaSpraak.BOKMAL to "Uten sider"), TestSkjema::class.java))
        }
    }

    @Test
    fun `skjema maa ha tittel og titlene kan ikke vaere tomme`() {
        assertThrows<IllegalArgumentException> { SkjemaType("X", emptyMap(), TestSkjema::class.java) }
        assertThrows<IllegalArgumentException> { SkjemaType("X", mapOf(SkjemaSpraak.BOKMAL to " "), TestSkjema::class.java) }
        assertThrows<IllegalArgumentException> { TestSkjemaType.tittel(SkjemaSpraak.ENGELSK) }
    }
}
