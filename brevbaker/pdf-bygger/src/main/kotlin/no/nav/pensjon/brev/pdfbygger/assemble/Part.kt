package no.nav.pensjon.brev.pdfbygger.assemble

import com.fasterxml.jackson.databind.JsonNode
import no.nav.pensjon.brev.pdfbygger.foersteside.GenererFoerstesideRequest.Spraakkode

sealed interface Part {
    data class Foersteside(
        val brukerId: String,
        val tema: String,
        val enhetsnummer: String,
        val saksnummer: String,
        val title: String,
        val spraak: Spraakkode = Spraakkode.NB,
    ) : Part

    data class Skjema(val id: String, val model: JsonNode) : Part

    class Pdf(val pdf: ByteArray) : Part
}

data class PartError(val part: Int, val message: String, val path: String? = null)
