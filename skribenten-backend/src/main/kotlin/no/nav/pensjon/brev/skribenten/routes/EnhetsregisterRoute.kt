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

data class EnhetssoekRequest(val soeketekst: String)
data class EnhetsoppslagRequest(val organisasjonsnummer: String)
data class EnhetsregisterProblem(val status: Int, val title: String, val type: String = "about:blank")

private val identifikator = Regex("[0-9](?:[\\p{Zs}.\\-]*[0-9]){10}")

context(app: Application)
fun Route.enhetsregisterRoute() {
    val client: EnhetsregisterClient by app.dependencies

    route("/enhetsregister") {
        post("/soek") {
            val request = call.receive<EnhetssoekRequest>()
            val soeketekst = request.soeketekst.trim()
            val orgnr = OrgNr.validert(soeketekst)
            if (orgnr == null && (soeketekst.length !in 2..128 || identifikator.containsMatchIn(soeketekst) ||
                    !soeketekst.any(Char::isLetter) || soeketekst.any(Char::isISOControl))) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    EnhetsregisterProblem(HttpStatusCode.BadRequest.value, "Oppgi et organisasjonsnavn eller et gyldig organisasjonsnummer"),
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
                call.respond(
                    HttpStatusCode.BadGateway,
                    EnhetsregisterProblem(HttpStatusCode.BadGateway.value, "Enhetsregisteret er utilgjengelig"),
                )
            }
        }

        post("/oppslag") {
            val request = call.receive<EnhetsoppslagRequest>()
            val orgnr = OrgNr.validert(request.organisasjonsnummer.trim())
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    EnhetsregisterProblem(HttpStatusCode.BadRequest.value, "Oppgi et gyldig organisasjonsnummer"),
                )
            try {
                val enhet = client.hent(orgnr)
                    ?: return@post call.respond(
                        HttpStatusCode.NotFound,
                        EnhetsregisterProblem(HttpStatusCode.NotFound.value, "Fant ikke organisasjonen"),
                    )
                call.respond(enhet)
            } catch (_: EnhetsregisterUtilgjengelig) {
                call.respond(
                    HttpStatusCode.BadGateway,
                    EnhetsregisterProblem(HttpStatusCode.BadGateway.value, "Enhetsregisteret er utilgjengelig"),
                )
            }
        }
    }
}
