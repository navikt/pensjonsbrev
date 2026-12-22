package no.nav.pensjon.brev.skribenten.routes

import com.fasterxml.jackson.core.JacksonException
import io.ktor.http.*
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.UnsupportedMediaTypeException
import io.ktor.server.plugins.di.dependencies
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import no.nav.pensjon.brev.skribenten.FeatureToggleService
import no.nav.pensjon.brev.skribenten.Features
import no.nav.pensjon.brev.skribenten.brevredigering.domain.OrganisasjonsmottakerFeil
import no.nav.pensjon.brev.skribenten.model.OrgNr
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterService
import no.nav.pensjon.brev.skribenten.services.EnhetsregisterUtilgjengelig
import no.nav.pensjon.brev.skribenten.services.EnhetssoekResultat

data class EnhetssoekRequest(val soeketekst: String)
data class EnhetsoppslagRequest(val organisasjonsnummer: String)
data class EnhetsregisterProblem(val status: Int, val title: String, val type: String = "about:blank")

private val identifikator = Regex("[0-9](?:[\\p{Zs}.\\-]*[0-9]){10}")

context(app: Application)
fun Route.enhetsregisterRoute() {
    val service: EnhetsregisterService by app.dependencies
    val toggles: FeatureToggleService by app.dependencies

    route("/enhetsregister") {
        post("/soek") {
            if (!toggles.isEnabled(Features.brukEnhetsregisteret)) {
                return@post call.problem(HttpStatusCode.NotFound, "Enhetsregisteret er ikke aktivert")
            }
            val request = call.mottaForespoersel { call.receive<EnhetssoekRequest>() } ?: return@post
            val soeketekst = request.soeketekst.trim()
            val orgnr = OrgNr.validert(soeketekst)
            if (orgnr == null && (soeketekst.length !in 2..128 || identifikator.containsMatchIn(soeketekst) ||
                    !soeketekst.any(Char::isLetter) || soeketekst.any(Char::isISOControl))) {
                return@post call.problem(HttpStatusCode.BadRequest, "Oppgi et organisasjonsnavn eller et gyldig organisasjonsnummer")
            }
            try {
                val resultat = if (orgnr != null) {
                    val enheter = listOfNotNull(service.hent(orgnr))
                    EnhetssoekResultat(enheter, enheter.size)
                } else {
                    service.soek(soeketekst)
                }
                call.respond(resultat)
            } catch (_: EnhetsregisterUtilgjengelig) {
                call.problem(HttpStatusCode.BadGateway, "Enhetsregisteret er utilgjengelig")
            }
        }

        post("/oppslag") {
            if (!toggles.isEnabled(Features.brukEnhetsregisteret)) {
                return@post call.problem(HttpStatusCode.NotFound, "Enhetsregisteret er ikke aktivert")
            }
            val request = call.mottaForespoersel { call.receive<EnhetsoppslagRequest>() } ?: return@post
            val orgnr = OrgNr.validert(request.organisasjonsnummer.trim())
                ?: return@post call.problem(HttpStatusCode.BadRequest, "Oppgi et gyldig organisasjonsnummer")
            try {
                val enhet = service.hent(orgnr)
                    ?: return@post call.problem(HttpStatusCode.NotFound, "Fant ikke organisasjonen")
                call.respond(enhet)
            } catch (_: EnhetsregisterUtilgjengelig) {
                call.problem(HttpStatusCode.BadGateway, "Enhetsregisteret er utilgjengelig")
            }
        }
    }
}

suspend fun ApplicationCall.respondOrganisasjonsmottakerFeil(feil: OrganisasjonsmottakerFeil) {
    val (status, title) = when (feil) {
        OrganisasjonsmottakerFeil.IkkeAktivert -> HttpStatusCode.NotFound to "Enhetsregisteret er ikke aktivert"
        OrganisasjonsmottakerFeil.UgyldigOrganisasjonsnummer -> HttpStatusCode.BadRequest to "Oppgi et gyldig organisasjonsnummer"
        OrganisasjonsmottakerFeil.IkkeFunnet -> HttpStatusCode.UnprocessableEntity to "Fant ikke organisasjonen i Enhetsregisteret"
        OrganisasjonsmottakerFeil.RegisterUtilgjengelig -> HttpStatusCode.BadGateway to "Enhetsregisteret er utilgjengelig"
    }
    problem(status, title)
}

private suspend fun ApplicationCall.problem(status: HttpStatusCode, title: String) =
    respond(status, EnhetsregisterProblem(status.value, title))

private suspend inline fun <T> ApplicationCall.mottaForespoersel(motta: () -> T): T? = try {
    motta()
} catch (_: BadRequestException) {
    problem(HttpStatusCode.BadRequest, "Ugyldig forespørsel")
    null
} catch (_: JacksonException) {
    problem(HttpStatusCode.BadRequest, "Ugyldig forespørsel")
    null
} catch (_: UnsupportedMediaTypeException) {
    problem(HttpStatusCode.UnsupportedMediaType, "Forventet en forespørsel med JSON")
    null
}
