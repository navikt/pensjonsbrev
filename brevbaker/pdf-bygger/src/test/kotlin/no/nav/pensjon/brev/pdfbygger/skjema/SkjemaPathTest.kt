package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.LeveattestSkjema
import no.nav.brev.skjema.SkjemaField
import no.nav.brev.skjema.SkjemaField.Kind
import no.nav.brev.skjema.SkjemaField.Kind.Choice.Option
import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjema
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

class SkjemaPathTest {
    private val model = TestSkjema(
        navn = "Ola",
        perioder = listOf(TestSkjema.Periode(LocalDate.of(2020, 1, 1)), TestSkjema.Periode(LocalDate.of(2021, 1, 1))),
    )

    @Test
    fun `enkeltfelter har type i deklarasjonsrekkefoelge`() {
        assertEquals(
            listOf(
                "navn" to Kind.Text(maxLength = 10),
                "status" to Kind.Choice(listOf(Option("AKTIV", "Aktiv"), Option("AVSLUTTET", "Avsluttet"))),
                "bekreftet" to Kind.Bool,
                "perioder[].fra" to Kind.Date,
                "perioder[].beloep" to Kind.Number,
                "perioder[].land" to Kind.Choice(listOf(Option("NO", "Norge"), Option("SE", "Sverige"))),
            ),
            TestSkjema().scalarPaths().map { (path, field) -> path to field.kind },
        )
    }

    @Test
    fun `nestede grupper gir stier til enkeltfeltene`() {
        assertEquals(
            listOf("pensjonist.navn", "pensjonist.foedselsnummer", "pensjonist.adresse", "enhet"),
            LeveattestSkjema().scalarPaths().keys.toList(),
        )
    }

    @Test
    fun `field slaar opp verdier paa konkrete stier`() {
        assertEquals("Ola", (model.field("navn") as SkjemaField.Scalar<*>).value)
        assertEquals(LocalDate.of(2021, 1, 1), (model.field("perioder[1].fra") as SkjemaField.Scalar<*>).value)
        assertEquals(3, (model.field("perioder") as SkjemaField.Repeated).capacity)
    }

    @Test
    fun `rader utenfor dataene gir tomt felt`() {
        val field = model.field("perioder[5].fra") as SkjemaField.Scalar<*>
        assertEquals("fra", field.name)
        assertNull(field.value)
    }

    @Test
    fun `ugyldige stier gir null`() {
        listOf("finnesIkke", "perioder.fra", "perioder[0]", "navn[0]", "navn.mer", "perioder[0].finnesIkke").forEach {
            assertNull(model.field(it), it)
        }
    }

    @Test
    fun `flerlinjefelt utleder maks lengde`() {
        assertEquals(231, Kind.Multiline(lines = 2, lineLength = 115).maxLength)
        assertEquals(811, Kind.Multiline(lines = 7, lineLength = 115).maxLength)
    }
}
