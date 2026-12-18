package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgVerdi
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification.FieldType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class TekstvalgPolicyTest {
    @Test
    fun `bare gyldige enum-strenger regnes som besvart`() {
        val verdier = mapOf(
            "tomt" to null,
            "blankt" to SaksbehandlervalgVerdi.String(" "),
            "boolsk" to SaksbehandlervalgVerdi.Boolean(false),
            "antall" to SaksbehandlervalgVerdi.Int(1),
            "ukjent" to SaksbehandlervalgVerdi.String("UKJENT"),
            "gyldig" to SaksbehandlervalgVerdi.String("A"),
        )
        val tekstvalg = verdier.mapValues { FieldType.Enum(true, listOf(FieldType.EnumEntry("A"))) }

        assertThat(ubesvarteTekstvalg(SaksbehandlervalgMap(verdier.toList()), tekstvalg).keys)
            .containsExactly("tomt", "blankt", "boolsk", "antall", "ukjent")
    }
}
