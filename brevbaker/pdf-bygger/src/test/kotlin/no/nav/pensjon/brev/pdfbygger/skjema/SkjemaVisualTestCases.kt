package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.pensjon.brev.pdfbygger.utvikling.TestSkjema
import com.fasterxml.jackson.databind.JsonNode
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.LeveattestSkjema
import no.nav.brev.skjema.SkjemaSpraak
import java.math.BigDecimal
import java.time.LocalDate

data class SkjemaVisualTestCase(
    val name: String,
    val definition: SkjemaDefinition,
    val model: JsonNode,
) {
    override fun toString(): String = name
}

object SkjemaVisualTestCases {
    private val mapper = internalObjectMapper()

    private val allSkjema: List<SkjemaDefinition> = SkjemaRegistry.utvikling.definitions.toList()

    val examples: List<SkjemaVisualTestCase> = listOf(
        SkjemaVisualTestCase(
            name = "LEVEATTEST_eksempel",
            definition = LeveattestDefinition,
            model = mapper.valueToTree(
                LeveattestSkjema(
                    pensjonist = LeveattestSkjema.Pensjonist(
                        navn = "TESTESEN, FIKTIV PERSON",
                        foedselsnummer = "00000000000",
                        adresse = "Eksempelgata 1\n0000 TESTBY\nTESTLAND",
                    ),
                    enhet = "0000",
                ),
            ),
        ),
        SkjemaVisualTestCase(
            name = "TEST_tabell_flere_sider",
            definition = TestSkjemaDefinition,
            model = mapper.valueToTree(
                TestSkjema(
                    navn = "Test",
                    status = TestSkjema.Status.AVSLUTTET,
                    bekreftet = true,
                    perioder = List(7) {
                        TestSkjema.Periode(
                            fra = LocalDate.of(2026, 1, 1).plusMonths(it.toLong()),
                            beloep = BigDecimal(12_500 + it * 250),
                            land = TestSkjema.Land.entries[it % TestSkjema.Land.entries.size],
                        )
                    },
                ),
            ),
        ),
    )

    val allCases: List<SkjemaVisualTestCase> =
        allSkjema.map { definition ->
            SkjemaVisualTestCase("${definition.navn()}_maks", definition, MaxFilledModel.create(definition.spec))
        } + examples
}

private fun SkjemaDefinition.navn() = if (spraak == SkjemaSpraak.BOKMAL) id else "${id}_$htmlLang"
