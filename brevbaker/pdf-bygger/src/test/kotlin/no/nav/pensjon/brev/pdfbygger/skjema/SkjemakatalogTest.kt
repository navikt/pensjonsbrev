package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.SkjemaType
import no.nav.brev.skjema.Skjemakatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SkjemakatalogTest {
    @Test
    fun `alle skjema i katalogen har ressurser og er registrert`() {
        assertEquals(Skjemakatalog.alle.map { it.id }.toSet(), SkjemaRegistry.standard.definitions.map { it.id }.toSet())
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
    fun `skjema uten sider feiler ved oppstart`() {
        assertThrows<IllegalArgumentException> { SkjemaDefinition(SkjemaType("FINNES_IKKE", "Uten sider", TestSkjema::class.java)) }
    }
}
