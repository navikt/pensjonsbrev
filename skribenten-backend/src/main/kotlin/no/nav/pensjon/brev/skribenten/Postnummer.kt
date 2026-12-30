package no.nav.pensjon.brev.skribenten

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import no.nav.pensjon.brev.skribenten.brevredigering.domain.Poststed
import no.nav.pensjon.brev.skribenten.model.NorskPostnummer
import no.nav.pensjon.brev.skribenten.services.ServiceException

context(app: Application)
fun Route.postnummerRoute() {
    val service: PostnummerService by app.dependencies
    get("/postnummer/{postnummer}") {
        val postnummer = NorskPostnummer(call.parameters["postnummer"] ?: throw BadRequestException("Postnummer mangler"))
        val poststed = service.hentPoststed(postnummer)
        call.respond(poststed)
    }
}

class PostnummerService {
    private val postalCodeTable: Map<NorskPostnummer, Poststed> = javaClass.getResourceAsStream("/postnummer.tsv")?.bufferedReader()?.use { stream ->
        val tempMap = mutableMapOf<NorskPostnummer, Poststed>()
        stream.forEachLine {
            val deltPaaTab = it.split("\t".toRegex())
            tempMap[NorskPostnummer(deltPaaTab[0])] = Poststed(deltPaaTab[1])
        }
        tempMap
    } ?: emptyMap()

    fun hentPoststed(norskPostnummer: NorskPostnummer): Poststed = postalCodeTable[norskPostnummer] ?: throw PostnummerException("Ukjent postnummer: $norskPostnummer")
}

class PostnummerException(message: String) : ServiceException(message, status = HttpStatusCode.NotFound)