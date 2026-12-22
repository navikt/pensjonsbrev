package no.nav.brev.skjema

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows

class VerdierTest {
    @Test
    fun `foedselsnummer maa vaere 11 siffer`() {
        assertDoesNotThrow { Foedselsnummer("12345678901") }
        listOf("", "1234567890", "123456789012", "1234567890a", "123456 78901", "١٢٣٤٥٦٧٨٩٠١").forEach {
            assertEquals("Må være 11 siffer", assertThrows<IllegalArgumentException> { Foedselsnummer(it) }.message)
        }
    }

    @Test
    fun `enhetsnummer maa vaere 4 siffer`() {
        assertDoesNotThrow { Enhetsnummer("0001") }
        listOf("", "123", "12345", "12a4").forEach {
            assertEquals("Må være 4 siffer", assertThrows<IllegalArgumentException> { Enhetsnummer(it) }.message)
        }
    }
}
