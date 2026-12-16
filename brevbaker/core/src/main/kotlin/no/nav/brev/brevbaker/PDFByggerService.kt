package no.nav.brev.brevbaker

import no.nav.brev.brevbaker.pdfbygger.api.HttpStatusCodes.*
import no.nav.brev.brevbaker.pdfbygger.api.LetterPDFRequest
import no.nav.brev.brevbaker.pdfbygger.api.PDFCompilationOutput

class PDFCompileException(msg: String, cause: Throwable? = null) : Exception(msg, cause)
class PDFTimeoutException(msg: String, cause: Throwable? = null) : Exception(msg, cause)
class PDFInvalidException(msg: String, cause: Throwable? = null) : Exception(msg, cause)

class SkjemabestillingUgyldigException(msg: String) : Exception(msg)
class FoerstesideFeiletException(msg: String) : Exception(msg)

interface PDFByggerService {
    suspend fun producePDF(pdfRequest: PDFRequest): PDFCompilationOutput

    suspend fun producePDFV2(pdfRequest: LetterPDFRequest): PDFCompilationOutput

    suspend fun validateResponse(statusCode: Int, logWarning: (msg: String) -> Unit, getBody: suspend () -> String) {
        when (statusCode) {
            BadRequest.code -> {
                val body = getBody()
                logWarning("Rendered content is invalid, couldn't compile pdf: $body")
                throw PDFInvalidException("Rendered content is invalid, couldn't compile pdf: $body")
            }

            UnprocessableEntity.code -> {
                logWarning("Invalid skjemabestilling")
                throw SkjemabestillingUgyldigException(getBody())
            }

            BadGateway.code -> {
                if (getBody().contains("\"FOERSTESIDE\"")) {
                    logWarning("Couldn't produce foersteside")
                    throw FoerstesideFeiletException("Couldn't produce foersteside")
                }
            }

            InternalServerError.code -> {
                val body = getBody()
                logWarning("Couldn't compile pdf due to server error: $body")
                throw PDFCompileException("Couldn't compile pdf due to server error: $body")
            }

            ServiceUnavailable.code -> {
                val body = getBody()
                logWarning("Service unavailable - couldn't compile pdf: $body")
                throw PDFCompileException("Service unavailable - couldn't compile pdf: $body")
            }
        }
    }
}

