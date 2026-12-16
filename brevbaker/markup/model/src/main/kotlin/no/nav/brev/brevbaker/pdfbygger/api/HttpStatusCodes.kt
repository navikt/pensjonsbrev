package no.nav.brev.brevbaker.pdfbygger.api

enum class HttpStatusCodes(val code: Int, val description: String) {
    BadRequest(400, "Bad Request"),
    UnprocessableEntity(422, "Unprocessable Entity"),
    InternalServerError(500, "Internal Server Error"),
    BadGateway(502, "Bad Gateway"),
    ServiceUnavailable(503, "Service Unavailable")
}