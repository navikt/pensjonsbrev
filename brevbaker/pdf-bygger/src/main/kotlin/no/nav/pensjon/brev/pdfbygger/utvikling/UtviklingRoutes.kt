package no.nav.pensjon.brev.pdfbygger.utvikling

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import no.nav.pensjon.brev.pdfbygger.skjema.PdfResult
import no.nav.pensjon.brev.pdfbygger.skjema.WeasyPrintService

fun Route.utviklingRoutes(weasyPrintService: WeasyPrintService) {
    post("/utvikling/weasyprint") {
        when (val result = weasyPrintService.createPdf(call.receiveText())) {
            is PdfResult.Ok -> call.respondBytes(result.pdf, ContentType.Application.Pdf)
            is PdfResult.Overflow -> call.respond(HttpStatusCode.UnprocessableEntity, result.paths)
            is PdfResult.Failure -> call.respondText(result.details ?: result.reason, status = HttpStatusCode.InternalServerError)
        }
    }
}
