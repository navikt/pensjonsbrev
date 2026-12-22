package no.nav.brev.brevbaker.serialization

import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.module.kotlin.readValue
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.pdfbygger.api.letterPDFRequest
import no.nav.brev.skjema.Enhetsnummer
import no.nav.brev.skjema.Foedselsnummer
import no.nav.brev.skjema.Leveattest
import no.nav.brev.skjema.Skjema
import no.nav.brev.skjema.Utkast
import no.nav.brev.skjema.utkast
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SkjemaJacksonModuleTest {
    private val mapper = internalObjectMapper()

    private val eksempler: Map<String, Skjema> = mapOf(
        "LEVEATTEST" to Leveattest(
            navn = "Fiktiv Testperson",
            foedselsnummer = Foedselsnummer("12345678901"),
            adresse = "Testveien 0\n0000 TESTBY\nTestland",
            enhet = Enhetsnummer("0000"),
        ),
    )

    @Test
    fun `json-kontrakten for hvert skjema er uendret`() {
        assertEquals(skjematyper.keys, eksempler.keys)
        eksempler.forEach { (type, skjema) ->
            val json = javaClass.getResource("/skjema/$type.json")!!.readText()
            assertEquals(mapper.readTree(json), mapper.readTree(mapper.writerFor(Skjema::class.java).writeValueAsString(skjema)))
            assertEquals(skjema, mapper.readValue<Skjema>(json))
        }
    }

    @Test
    fun `alle skjemaer har et typenavn`() {
        assertEquals(Skjema::class.java.permittedSubclasses.toSet(), skjematyper.values.map { it.java }.toSet())
    }

    @Test
    fun `skjemaer foelger med i brevbestillingen`() {
        val bestilling = letterPDFRequest(
            letterMarkup = MarkupGoldenFixture.request().letterMarkup,
            spraak = Markup.Spraak.BOKMAL,
            brevtype = Markup.Brevtype.INFORMASJONSBREV,
            skjemaer = eksempler.values.toList(),
        )
        val json = mapper.valueToTree<ObjectNode>(bestilling)

        assertEquals("LEVEATTEST", json["skjemaer"][0]["type"].asText())
        assertEquals(bestilling, mapper.treeToValue(json, LetterPDFRequest::class.java))
        json.remove("skjemaer")
        assertEquals(emptyList<Skjema>(), mapper.treeToValue(json, LetterPDFRequest::class.java).skjemaer)
    }

    @Test
    fun `utkast er et flatt objekt`() {
        val utkast = utkast<Leveattest> { sett(Leveattest::foedselsnummer, "123") }

        assertEquals("""{"foedselsnummer":"123"}""", mapper.writeValueAsString(utkast))
        assertEquals(utkast, mapper.readValue<Utkast<Leveattest>>("""{"foedselsnummer":"123"}"""))
    }
}
