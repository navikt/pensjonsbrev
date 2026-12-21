package no.nav.pensjon.brev.skribenten.observability

import io.ktor.server.application.*
import io.ktor.server.plugins.di.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.util.getOrFail
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevkode
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevredigeringEntity
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.common.asSuccess
import no.nav.pensjon.brev.skribenten.db.BrevredigeringTable
import no.nav.pensjon.brev.skribenten.db.Transactional
import no.nav.pensjon.brev.skribenten.routes.respondSuccess
import org.jetbrains.exposed.v1.core.eq

context(app: Application)
fun Route.statistikkRoute() {
    val hentStatistikkHandler: HentStatistikkHandler by app.dependencies
    route("/statistikk") {
        get("/{brevkode}") {
            val rawBrevkode = call.parameters.getOrFail("brevkode")
            if (rawBrevkode.length > 50) {
                throw io.ktor.server.plugins.BadRequestException("Brevkode kan ikke være lengre enn 50 tegn.")
            }
            val brevkode = RedigerbarBrevkode(rawBrevkode)
            val statistikk = hentStatistikkHandler(HentStatistikkHandler.Request(brevkode))
            respondSuccess(statistikk.asSuccess()) { respond(it) }
        }
    }
}

data class StatistikkResponse(
    val brevkode: RedigerbarBrevkode,
    val antallKladder: Int,
)

class HentStatistikkHandler(private val transactional: Transactional) {
    data class Request(val brevkode: RedigerbarBrevkode)

    suspend operator fun invoke(request: Request): Outcome<StatistikkResponse, Nothing> =
        transactional.rollbackOnFailure {
            val count = BrevredigeringEntity.find { BrevredigeringTable.brevkode eq request.brevkode }.count().toInt()
            success(StatistikkResponse(request.brevkode, count))
        }
}