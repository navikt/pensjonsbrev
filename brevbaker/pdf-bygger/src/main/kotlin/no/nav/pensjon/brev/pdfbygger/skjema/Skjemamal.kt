package no.nav.pensjon.brev.pdfbygger.skjema

import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.SECTION
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.style
import kotlinx.html.textArea
import kotlinx.html.title
import kotlinx.html.unsafe
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.skjema.Skjematype
import kotlin.reflect.KClass
import kotlin.reflect.KProperty1

internal abstract class Skjemamal<T : Any>(val type: String, klasse: KClass<T>) {
    constructor(type: Skjematype, klasse: KClass<T>) : this(type.name, klasse)

    val modell = Skjemamodell(klasse)

    abstract val titler: Map<Markup.Spraak, String>
    abstract val css: String

    abstract fun Skjemabygger<T>.innhold()
}

internal fun Any.ressurs(navn: String): String =
    requireNotNull(javaClass.getResource(navn)) { "Fant ikke $navn ved siden av ${javaClass.name}" }.readText()

internal enum class Visningsmodus { EDITOR, VISNING }

internal class Utfylling(val rot: FlowContent, val verdier: Map<String, String>, val modus: Visningsmodus) {
    val redigerbare = mutableSetOf<String>()
}

internal class Skjemabygger<T : Any>(
    val spraak: Markup.Spraak,
    private val modell: Skjemamodell<T>,
    private val utfylling: Utfylling,
    private val prefiks: String = "",
    private val iPaakrevdGruppe: Boolean = true,
) {
    fun side(klasse: String = "", innhold: SECTION.() -> Unit) =
        utfylling.rot.section("skjema-page $klasse".trim(), innhold)

    fun <G : Any> gruppe(felt: KProperty1<T, G?>, innhold: Skjemabygger<G>.() -> Unit) {
        val gruppe = modell.felt(felt.name) as? Skjemafelt.Gruppe ?: error("$prefiks${felt.name} er ikke en gruppe")

        @Suppress("UNCHECKED_CAST")
        val gruppemodell = gruppe.modell as Skjemamodell<G>
        Skjemabygger(spraak, gruppemodell, utfylling, "$prefiks${felt.name}.", iPaakrevdGruppe && gruppe.paakrevd).innhold()
    }

    @Suppress("UNCHECKED_CAST")
    fun <V : Any> verdi(felt: KProperty1<T, V?>): V? {
        val navn = prefiks + felt.name
        val lest = when (val skjemafelt = modell.felt(felt.name)) {
            is Skjemafelt.Gruppe -> skjemafelt.modell.les(utfylling.verdier, "$navn.")
            is Skjemafelt.Verdi -> utfylling.verdier[navn]?.takeIf { it.isNotBlank() }?.let { skjemafelt.type.les(navn, it) }
        }
        return (lest as? Lest.Gyldig)?.skjema as V?
    }

    fun FlowContent.felt(felt: KProperty1<T, *>, ledetekst: String, linjer: Int = 1) {
        val navn = prefiks + felt.name
        val skjemafelt = modell.felt(felt.name) as? Skjemafelt.Verdi ?: error("$navn er en gruppe, bruk gruppe(...)")
        val tekst = utfylling.verdier[navn].orEmpty()
        val redigerbar = utfylling.modus == Visningsmodus.EDITOR && utfylling.redigerbare.add(navn)
        val maaFyllesUt = skjemafelt.paakrevd && iPaakrevdGruppe

        if (redigerbar) {
            label("skjema-label") {
                htmlFor = navn
                +ledetekst
            }
        } else {
            div("skjema-label") { +ledetekst }
        }
        div(if (linjer > 1) "skjema-field skjema-multiline" else "skjema-field") {
            if (linjer > 1) style = "--skjema-lines: $linjer"
            when {
                !redigerbar -> {
                    attributes["data-path"] = navn
                    span("skjema-value") { +tekst }
                }

                linjer > 1 -> textArea(classes = "skjema-input") {
                    id = navn
                    name = navn
                    rows = linjer.toString()
                    required = maaFyllesUt
                    attributes["wrap"] = "off"
                    +tekst
                }

                else -> input(type = InputType.text, name = navn, classes = "skjema-input") {
                    id = navn
                    value = tekst
                    required = maaFyllesUt
                    skjemafelt.type.moenster?.let { pattern = it }
                    skjemafelt.type.melding?.let { title = it }
                }
            }
        }
    }

    fun FlowContent.strekkode(klasse: String, data: String?, modulMm: Double, hoeydeMm: Double, etikett: String? = null) {
        div("skjema-barcode $klasse") {
            if (data == null) {
                div("skjema-barcode-placeholder") {
                    style = "height: ${hoeydeMm}mm"
                    +"Strekkode"
                }
            } else {
                unsafe { +Code128.svg(data, modulMm, hoeydeMm) }
                if (etikett != null) span("skjema-barcode-label") { +etikett }
            }
        }
    }
}
