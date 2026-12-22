package no.nav.pensjon.brev.pdfbygger.skjema

import kotlinx.html.FlowContent
import kotlinx.html.body
import kotlinx.html.form
import kotlinx.html.head
import kotlinx.html.hiddenInput
import kotlinx.html.html
import kotlinx.html.lang
import kotlinx.html.meta
import kotlinx.html.script
import kotlinx.html.stream.createHTML
import kotlinx.html.style
import kotlinx.html.title
import kotlinx.html.unsafe
import no.nav.brev.brevbaker.markup.Markup
import java.security.MessageDigest
import java.util.Base64

internal object Skjemarenderer {
    private val css = ressurs("skjema.css")
    private val script = ressurs("skjema.js")
    private val contentSecurityPolicy = listOf(
        "default-src 'none'",
        "style-src 'unsafe-inline'",
        "script-src 'sha256-${sha256(script)}'",
        "base-uri 'none'",
        "form-action 'none'",
    ).joinToString("; ")

    fun <T : Any> render(side: Skjemaside<T>, verdier: Map<String, String>, spraak: Markup.Spraak, modus: Visningsmodus): String =
        "<!DOCTYPE html>" + createHTML(prettyPrint = false).html {
            lang = spraak.htmlLang
            head {
                meta(charset = "utf-8")
                meta(content = contentSecurityPolicy) { httpEquiv = "Content-Security-Policy" }
                title(side.titler.getValue(spraak))
                style { unsafe { +"$css\n${side.css}" } }
            }
            body("skjema") {
                when (modus) {
                    Visningsmodus.VISNING -> innhold(side, Utfylling(this, verdier, modus), spraak)
                    Visningsmodus.EDITOR -> form(classes = "skjema-editor") {
                        attributes["autocomplete"] = "off"
                        val utfylling = Utfylling(this, verdier, modus)
                        innhold(side, utfylling, spraak)
                        (side.modell.feltnavn - utfylling.redigerbare).forEach { navn ->
                            hiddenInput(name = navn) { value = verdier[navn].orEmpty() }
                        }
                    }
                }
                script { unsafe { +script } }
            }
        }

    private fun <T : Any> innhold(side: Skjemaside<T>, utfylling: Utfylling, spraak: Markup.Spraak) {
        with(side) { Skjemabygger(spraak, modell, utfylling).innhold() }
    }

    private fun ressurs(navn: String): String =
        requireNotNull(Skjemarenderer::class.java.getResource(navn)) { "Fant ikke $navn" }.readText()

    private fun sha256(tekst: String): String =
        Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(tekst.toByteArray()))
}

private val Markup.Spraak.htmlLang: String
    get() = when (this) {
        Markup.Spraak.BOKMAL -> "nb"
        Markup.Spraak.NYNORSK -> "nn"
        Markup.Spraak.ENGLISH -> "en"
    }
