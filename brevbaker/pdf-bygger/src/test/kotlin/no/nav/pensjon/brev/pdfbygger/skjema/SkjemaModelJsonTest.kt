package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.LeveattestSkjema
import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjema
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal
import java.time.LocalDate

class SkjemaModelJsonTest {
    private val mapper = internalObjectMapper()

    private val leveattest = LeveattestSkjema(
        LeveattestSkjema.Pensjonist(navn = "Ola Nordmann", foedselsnummer = "01019878910", adresse = "Linje 1\nLinje 2"),
        enhet = "4815",
    )

    private val test = TestSkjema(
        navn = "Ola",
        status = TestSkjema.Status.AKTIV,
        bekreftet = true,
        perioder = listOf(TestSkjema.Periode(LocalDate.of(1961, 2, 23), BigDecimal("12345"), TestSkjema.Land.SE)),
    )

    @Test
    fun `serialiserer bare feltverdiene`() {
        assertEquals(
            """{"pensjonist":{"navn":"Ola Nordmann","foedselsnummer":"01019878910","adresse":"Linje 1\nLinje 2"},"enhet":"4815"}""",
            mapper.writeValueAsString(leveattest),
        )
        assertEquals(
            """{"navn":"Ola","status":"AKTIV","bekreftet":true,"perioder":[{"fra":"1961-02-23","beloep":12345,"land":"SE"}]}""",
            mapper.writeValueAsString(test),
        )
    }

    @Test
    fun `modellen overlever rundtur gjennom json`() {
        assertEquals(leveattest, LeveattestDefinition.read(mapper, mapper.valueToTree(leveattest)))
        assertEquals(test, TestSkjemaDefinition.read(mapper, mapper.valueToTree(test)))
    }

    @Test
    fun `manglende felter gir standardverdier`() {
        assertEquals(LeveattestSkjema(), LeveattestDefinition.read(mapper, mapper.readTree("{}")))
    }

    @Test
    fun `ukjente felter avvises`() {
        assertThrows<UnrecognizedPropertyException> { LeveattestDefinition.read(mapper, mapper.readTree("""{"ukjent":1}""")) }
    }
}
