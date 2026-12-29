package no.nav.pensjon.brev.pdfbygger.skjema.render

import java.security.MessageDigest
import java.util.Base64

internal fun sha256Source(script: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(script.toByteArray(Charsets.UTF_8))
    return "'sha256-${Base64.getEncoder().encodeToString(digest)}'"
}

internal fun contentSecurityPolicy(mode: RenderMode, fillScriptHash: String): String = listOf(
    "default-src 'none'",
    "style-src 'unsafe-inline'",
    "img-src 'none'",
    "font-src 'none'",
    "script-src ${if (mode == RenderMode.FILL) fillScriptHash else "'none'"}",
    "base-uri 'none'",
    "form-action 'none'",
).joinToString("; ")
