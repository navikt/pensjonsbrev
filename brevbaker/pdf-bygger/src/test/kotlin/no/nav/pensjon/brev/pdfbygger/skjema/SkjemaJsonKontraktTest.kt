package no.nav.pensjon.brev.pdfbygger.skjema

import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.serialization.internalObjectMapper
import no.nav.brev.skjema.Enhetsnummer
import no.nav.brev.skjema.Foedselsnummer
import no.nav.brev.skjema.Leveattest
import no.nav.brev.skjema.Skjema
import no.nav.brev.skjema.Skjematype
import no.nav.brev.skjema.Utkast
import no.nav.brev.skjema.utkast
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SkjemaJsonKontraktTest {
    private val mapper = internalObjectMapper().withSkjemaValidation()
    private val konsumentMapper = jacksonObjectMapper()

    private val eksempler: Map<Skjematype, Skjema> = mapOf(
        Skjematype.LEVEATTEST to Leveattest(
            navn = "Fiktiv Testperson",
            foedselsnummer = Foedselsnummer("12345678901"),
            adresse = "Testveien 0\n0000 TESTBY\nTestland",
            enhet = Enhetsnummer("0000"),
        ),
    )

    @Test
    fun `json-kontrakten for hvert skjema er uendret`() {
        assertEquals(Skjematype.entries.toSet(), eksempler.keys)
        eksempler.forEach { (type, skjema) ->
            assertEquals(type, skjema.type)
            assertEquals(type.name, malFor(skjema).type)
            val json = javaClass.getResource("/skjema/$type.json")!!.readText()
            assertEquals(mapper.readTree(json), mapper.readTree(mapper.writeValueAsString(skjema)))
            assertEquals(skjema, mapper.readValue<Skjema>(json))
        }
    }

    @Test
    fun `konsumenter lager riktig json uten egen konfigurasjon`() {
        eksempler.forEach { (type, skjema) ->
            val json = javaClass.getResource("/skjema/$type.json")!!.readText()
            assertEquals(mapper.readTree(json), konsumentMapper.readTree(konsumentMapper.writeValueAsString(listOf(skjema)))[0])
        }
        val utkast = utkast<Leveattest> { sett(Leveattest::foedselsnummer, "123") }
        assertEquals("""{"foedselsnummer":"123"}""", konsumentMapper.writeValueAsString(utkast))
    }

    @Test
    fun `skjemaer foelger med i brevbestillingen`() {
        val bestilling = bestillingV2(*eksempler.values.toTypedArray())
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
