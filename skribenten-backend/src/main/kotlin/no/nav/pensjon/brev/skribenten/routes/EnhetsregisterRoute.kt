package no.nav.pensjon.brev.skribenten.routes

import io.ktor.http.*
import io.ktor.server.application.Application
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterClient
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterUtilgjengelig
import no.nav.pensjon.brev.skribenten.services.EnhetssoekResultat

class EnhetssoekRequest(soeketekst: String) {
    val soeketekst: String = soeketekst.trim()
}

data class EnhetsoppslagRequest(val organisasjonsnummer: String)

context(app: Application)
fun Route.enhetsregisterRoute() {
    val client: EnhetsregisterClient by app.dependencies

    route("/enhetsregister") {
        post("/soek") {
            val soeketekst = call.receive<EnhetssoekRequest>().soeketekst
            val orgnr = OrgNr.validert(soeketekst)
            if (orgnr == null && (soeketekst.length !in 2..128 || !soeketekst.any(Char::isLetter) || soeketekst.any(Char::isISOControl))) {
                return@post call.respondText(
                    "Oppgi et organisasjonsnavn eller et gyldig organisasjonsnummer",
                    status = HttpStatusCode.BadRequest,
                )
            }
            try {
                val resultat = if (orgnr != null) {
                    val enheter = listOfNotNull(client.hent(orgnr))
                    EnhetssoekResultat(enheter, enheter.size)
                } else {
                    client.soek(soeketekst)
                }
                call.respond(resultat)
            } catch (_: EnhetsregisterUtilgjengelig) {
                call.respondText("Enhetsregisteret er utilgjengelig", status = HttpStatusCode.BadGateway)
            }
        }

        post("/oppslag") {
            val request = call.receive<EnhetsoppslagRequest>()
            val orgnr = OrgNr.validert(request.organisasjonsnummer.trim())
                ?: return@post call.respondText("Oppgi et gyldig organisasjonsnummer", status = HttpStatusCode.BadRequest)
            try {
                val enhet = client.hent(orgnr)
                    ?: return@post call.respondText("Fant ikke organisasjonen", status = HttpStatusCode.NotFound)
                call.respond(enhet)
            } catch (_: EnhetsregisterUtilgjengelig) {
                call.respondText("Enhetsregisteret er utilgjengelig", status = HttpStatusCode.BadGateway)
            }
        }
    }
}
