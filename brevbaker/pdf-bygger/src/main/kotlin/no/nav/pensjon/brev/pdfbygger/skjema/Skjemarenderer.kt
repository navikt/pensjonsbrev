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
    val sourceSans3 = listOf("Regular" to 400, "Bold" to 700).joinToString("\n") { (navn, vekt) ->
        val data = Base64.getEncoder().encodeToString(binaerressurs("SourceSans3-$navn.woff2"))
        """@font-face { font-family: "Source Sans 3"; font-weight: $vekt; src: url("data:font/woff2;base64,$data") format("woff2"); }"""
    }
    private val contentSecurityPolicy = listOf(
        "default-src 'none'",
        "style-src 'unsafe-inline'",
        "font-src data:",
        "script-src 'sha256-${sha256(script)}'",
        "base-uri 'none'",
        "form-action 'none'",
    ).joinToString("; ")

    fun <T : Any> render(
        mal: Skjemamal<T>,
        verdier: Map<String, String>,
        spraak: Markup.Spraak,
        modus: Visningsmodus,
        fonter: String = sourceSans3,
    ): String =
        "<!DOCTYPE html>" + createHTML(prettyPrint = false).html {
            lang = spraak.tekstspraak.kode
            head {
                meta(charset = "utf-8")
                meta(content = contentSecurityPolicy) { httpEquiv = "Content-Security-Policy" }
                title(mal.tittel(spraak))
                if (fonter.isNotEmpty()) style { unsafe { +fonter } }
                style { unsafe { +"$css\n${mal.css}" } }
            }
            body("skjema") {
                when (modus) {
                    Visningsmodus.VISNING -> innhold(mal, Utfylling(this, verdier, modus), spraak)
                    Visningsmodus.EDITOR -> form(classes = "skjema-editor") {
                        attributes["autocomplete"] = "off"
                        val utfylling = Utfylling(this, verdier, modus)
                        innhold(mal, utfylling, spraak)
                        (mal.modell.feltnavn - utfylling.skrevne).forEach { navn ->
                            hiddenInput(name = navn) { value = verdier[navn].orEmpty() }
                        }
                    }
                }
                script { unsafe { +script } }
            }
        }

    private fun <T : Any> innhold(mal: Skjemamal<T>, utfylling: Utfylling, spraak: Markup.Spraak) {
        with(mal) { Skjemabygger(spraak, modell, skjemaregler, utfylling).innhold() }
    }

    private fun sha256(tekst: String): String =
        Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(tekst.toByteArray()))
}
