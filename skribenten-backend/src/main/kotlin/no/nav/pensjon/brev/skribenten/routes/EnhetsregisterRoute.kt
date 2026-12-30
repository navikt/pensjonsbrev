package no.nav.pensjon.brev.skribenten.routes

import io.ktor.http.*
import io.ktor.server.application.Application
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterUtilgjengelig
import no.nav.pensjon.brev.skribenten.services.EregServicesClient

class EnhetssoekRequest(soeketekst: String) {
    val soeketekst: String = soeketekst.trim()
}

data class EnhetsoppslagRequest(val organisasjonsnummer: OrgNr)

context(app: Application)
fun Route.enhetsregisterRoute() {
    val eregClient: EregServicesClient by app.dependencies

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
                    eregClient.hent(orgnr)
                } else {
                    eregClient.soek(soeketekst)
                }
                call.respond(resultat)
            } catch (_: EnhetsregisterUtilgjengelig) {
                call.respondText("Enhetsregisteret er utilgjengelig", status = HttpStatusCode.BadGateway)
            }
        }

        post("/oppslag") {
            val orgnr = call.receive<EnhetsoppslagRequest>().organisasjonsnummer
            try {
                call.respond(eregClient.hent(orgnr))
            } catch (_: EnhetsregisterUtilgjengelig) {
                call.respondText("Enhetsregisteret er utilgjengelig", status = HttpStatusCode.BadGateway)
            }
        }
    }
}
