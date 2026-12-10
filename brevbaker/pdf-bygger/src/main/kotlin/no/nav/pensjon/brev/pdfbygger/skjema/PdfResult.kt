package no.nav.pensjon.brev.pdfbygger.skjema

sealed interface PdfResult {
    class Ok(val pdf: ByteArray) : PdfResult
    data class Overflow(val paths: List<String>) : PdfResult
    data class Failure(val reason: String, val details: String? = null) : PdfResult
}
