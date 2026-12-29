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

/**
 * A mal for one skjema: static text, layout and the fields Nav fills in.
 *
 * The same mal renders three ways: as an editor (HTML with inputs), as a read-only display and as the PDF.
 * Subclass it as an `object` and register it in `skjemamaler` and `malFor` in `Skjemamaler.kt`.
 *
 * ```kotlin
 * internal object EksempelskjemaMal : Skjemamal<Eksempelskjema>(Skjematype.EKSEMPELSKJEMA, Eksempelskjema::class) {
 *     override val stoettedeSpraak = setOf(Markup.Spraak.BOKMAL, Markup.Spraak.NYNORSK, Markup.Spraak.ENGLISH)
 *     override val titler = mapOf(
 *         Markup.Spraak.BOKMAL to "Eksempelskjema",
 *         Markup.Spraak.NYNORSK to "Eksempelskjema",
 *         Markup.Spraak.ENGLISH to "Example form",
 *     )
 *     override val css = ressurs("eksempelskjema.css")
 *
 *     override fun Regelbygger<Eksempelskjema>.regler() {
 *         paakrevd(Eksempelskjema::navn)
 *     }
 *
 *     override fun Skjemabygger<Eksempelskjema>.innhold() {
 *         side {
 *             h1 { +"Eksempelskjema" }
 *             felt(Eksempelskjema::navn, "Navn", linjer = 2)
 *         }
 *     }
 * }
 * ```
 *
 * @param T the data class from `skjema-model` that holds the fields.
 * @property type the JSON type name. pdf-bygger finds the mal by this name, so it must match [no.nav.brev.skjema.Skjema.type].
 * @property modell the fields of [T], read by reflection. Every field must be nullable without a default value, and be
 * a supported value type or a data class (a group).
 * @property skjemaregler the rules from [regler].
 */
internal abstract class Skjemamal<T : Any>(val type: String, klasse: KClass<T>) {
    constructor(type: Skjematype, klasse: KClass<T>) : this(type.name, klasse)

    val modell = Skjemamodell(klasse)

    val skjemaregler: Skjemaregler by lazy { Skjemaregler.bygg(modell) { regler() } }

    /**
     * The languages the skjema can be rendered in. Requests in any other language are rejected with 422,
     * both on the skjema endpoints and in letter orders.
     */
    abstract val stoettedeSpraak: Set<Markup.Spraak>

    /** The title per language, used for the HTML `<title>` and in the letter. Must have exactly the keys in [stoettedeSpraak]. */
    abstract val titler: Map<Markup.Spraak, String>

    fun stoetter(spraak: Markup.Spraak): Boolean = spraak in stoettedeSpraak

    /** @throws IllegalStateException if [spraak] is not supported, or [titler] does not match [stoettedeSpraak]. */
    fun tittel(spraak: Markup.Spraak): String {
        check(titler.keys == stoettedeSpraak) { "Skjema $type har titler på ${titler.keys}, men støtter $stoettedeSpraak" }
        return titler[spraak] ?: error("Skjema $type støtter ikke $spraak")
    }

    /**
     * CSS for this skjema only, added after the shared `skjema.css`.
     * Load it from a file next to the mal with [ressurs], e.g. `ressurs("eksempelskjema.css")`.
     */
    abstract val css: String

    /**
     * Declares which fields are required, and checks across fields. pdf-bygger owns all validation of the
     * skjema, so every rule lives here and not in the data class. See [Regelbygger].
     */
    abstract fun Regelbygger<T>.regler()

    /**
     * Writes the pages of the skjema. Called once per rendering.
     *
     * Use [Skjemabygger.side] for each A4 page, and kotlinx.html for static text and layout inside it.
     */
    abstract fun Skjemabygger<T>.innhold()

    /** Reads raw values into [T] and validates them against [skjemaregler]. Overflow is checked separately, when the PDF is made. */
    fun les(verdier: Map<String, String>): Lest<T> = modell.les(verdier, skjemaregler)
}

/**
 * Reads the resource [navn] from the same package as the receiver, e.g. a CSS file next to the mal.
 *
 * ```kotlin
 * override val css = ressurs("leveattest.css")
 * ```
 *
 * @throws IllegalArgumentException if the resource does not exist.
 */
internal fun Any.ressurs(navn: String): String = binaerressurs(navn).decodeToString()

internal fun Any.binaerressurs(navn: String): ByteArray =
    requireNotNull(javaClass.getResource(navn)) { "Fant ikke $navn ved siden av ${javaClass.name}" }.readBytes()

/** How a skjema is rendered. */
internal enum class Visningsmodus {
    /** HTML with inputs, used by the editor in Skribenten. */
    EDITOR,

    /** HTML without inputs, used for display and for the PDF. */
    VISNING,
}

/**
 * The state shared by all [Skjemabygger]s in one rendering.
 *
 * @property rot the element the pages are written into.
 * @property verdier the raw values, keyed by dotted field name (`verge.navn`).
 * @property skrevne the fields already written by [Skjemabygger.felt]. In the editor, fields not in this set get a
 * hidden input after rendering, so they survive editing.
 */
internal class Utfylling(val rot: FlowContent, val verdier: Map<String, String>, val modus: Visningsmodus) {
    val skrevne = mutableSetOf<String>()
}

/**
 * The receiver of [Skjemamal.innhold]. Writes pages, fields, groups and barcodes for the data class [T].
 *
 * Fields are referred to by property reference (`Eksempelskjema::navn`), so renaming a field in the model
 * fails at compile time instead of at runtime.
 *
 * ```kotlin
 * override fun Skjemabygger<Eksempelskjema>.innhold() {
 *     side {
 *         felt(Eksempelskjema::navn, "Navn")
 *         gruppe(Eksempelskjema::verge) {
 *             felt(Verge::navn, "Navn på verge")
 *         }
 *         if (verdi(Eksempelskjema::telefon) != null) {
 *             p { +"Vi ringer deg." }
 *         }
 *     }
 * }
 * ```
 *
 * @property spraak the language being rendered. Use it when static text varies by language.
 */
internal class Skjemabygger<T : Any>(
    val spraak: Markup.Spraak,
    private val modell: Skjemamodell<T>,
    private val regler: Skjemaregler,
    private val utfylling: Utfylling,
    private val prefiks: String = "",
) {
    /**
     * Writes one A4 page. Everything inside is plain kotlinx.html, plus [felt] and [strekkode].
     *
     * ```kotlin
     * side {
     *     h1 { +"Eksempelskjema" }
     *     felt(Eksempelskjema::navn, "Navn")
     * }
     * side("es-vedlegg") {
     *     p { +"Side to" }
     * }
     * ```
     *
     * @param klasse extra CSS classes for the page, in addition to `skjema-page`.
     */
    fun side(klasse: String = "", innhold: SECTION.() -> Unit) =
        utfylling.rot.section("skjema-page $klasse".trim(), innhold)

    /**
     * Writes the fields of a nested data class. Inside [innhold] the fields are those of [G].
     *
     * The fields get dotted names (`verge.navn`). If the group is not [Regelbygger.paakrevd],
     * its fields are not marked as required in the editor.
     *
     * ```kotlin
     * gruppe(Eksempelskjema::verge) {
     *     felt(Verge::navn, "Navn på verge")
     *     felt(Verge::adresse, "Adresse", linjer = 3)
     * }
     * ```
     *
     * Groups write no HTML of their own, so the fields can be placed anywhere in the layout.
     *
     * @throws IllegalStateException if [felt] is not a data class.
     */
    fun <G : Any> gruppe(felt: KProperty1<T, G?>, innhold: Skjemabygger<G>.() -> Unit) {
        val gruppe = modell.felt(felt.name) as? Skjemafelt.Gruppe ?: error("$prefiks${felt.name} er ikke en gruppe")

        @Suppress("UNCHECKED_CAST")
        val gruppemodell = gruppe.modell as Skjemamodell<G>
        Skjemabygger(spraak, gruppemodell, regler, utfylling, "$prefiks${felt.name}.").innhold()
    }

    /**
     * Returns the typed value of [felt], or `null` if it is missing or invalid.
     *
     * Use it for content that depends on the values, such as conditional text and barcodes.
     * For a group it returns the whole data class, or `null` if it is empty or breaks any of its rules.
     *
     * ```kotlin
     * val foedselsnummer = verdi(Eksempelskjema::foedselsnummer)?.verdi
     * if (verdi(Eksempelskjema::verge) != null) {
     *     p { +"Skjemaet er fylt ut av verge." }
     * }
     * ```
     */
    @Suppress("UNCHECKED_CAST")
    fun <V : Any> verdi(felt: KProperty1<T, V?>): V? {
        val navn = prefiks + felt.name
        val lest = when (val skjemafelt = modell.felt(felt.name)) {
            is Skjemafelt.Gruppe -> skjemafelt.modell
                .takeIf { it.erUtfylt(utfylling.verdier, "$navn.") }
                ?.les(utfylling.verdier, regler, "$navn.")
            is Skjemafelt.Verdi -> utfylling.verdier[navn]?.takeIf { it.isNotBlank() }?.let { skjemafelt.type.les(navn, it) }
        }
        return (lest as? Lest.Gyldig)?.skjema as V?
    }

    /**
     * Writes a label followed by the field [felt].
     *
     * In [Visningsmodus.EDITOR] the field is an input (or a textarea when [linjer] is more than 1), with
     * `required` (from [Skjemamal.regler]) and the format pattern from the value type. In [Visningsmodus.VISNING] it is plain text.
     * Each field can be written only once. To show a value again, use [verdi].
     * The input's `name` is the dotted field name (`kontakt.navn`), and its `id` is that name prefixed with `skjema-`.
     *
     * The size of the field comes from the CSS of the mal. Text that does not fit shrinks, and if it still
     * does not fit the field is reported as invalid.
     *
     * ```kotlin
     * felt(Eksempelskjema::foedselsnummer, "Fødselsnummer")
     * felt(Eksempelskjema::adresse, "Adresse", linjer = 4)
     * ```
     *
     * @param ledetekst the label shown above the field.
     * @param linjer the number of lines the field has room for.
     * @throws IllegalStateException if [felt] is a group (use [gruppe] instead), or if it is already written.
     */
    fun FlowContent.felt(felt: KProperty1<T, *>, ledetekst: String, linjer: Int = 1) {
        val navn = prefiks + felt.name
        val skjemafelt = modell.felt(felt.name) as? Skjemafelt.Verdi ?: error("$navn er en gruppe, bruk gruppe(...)")
        check(utfylling.skrevne.add(navn)) { "$navn er skrevet mer enn én gang, bruk verdi(...) for å vise verdien igjen" }
        val tekst = utfylling.verdier[navn].orEmpty()
        val redigerbar = utfylling.modus == Visningsmodus.EDITOR
        val maaFyllesUt = regler.maaAlltidFyllesUt(navn)
        val elementId = "skjema-$navn"

        if (redigerbar) {
            label("skjema-label") {
                htmlFor = elementId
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
                    id = elementId
                    name = navn
                    rows = linjer.toString()
                    required = maaFyllesUt
                    attributes["wrap"] = "off"
                    +tekst
                }

                else -> input(type = InputType.text, name = navn, classes = "skjema-input") {
                    id = elementId
                    value = tekst
                    required = maaFyllesUt
                    skjemafelt.type.moenster?.let { pattern = it }
                    skjemafelt.type.melding?.let { title = it }
                }
            }
        }
    }

    /**
     * Writes a Code 128 barcode as SVG.
     *
     * When [data] is `null` a placeholder of the same height is shown instead, so the layout does not move.
     * Pass `null` when the values the barcode is built from are missing or invalid.
     *
     * ```kotlin
     * val foedselsnummer = verdi(Eksempelskjema::foedselsnummer)?.verdi
     * strekkode("es-strekkode", data = foedselsnummer, modulMm = 0.25, hoeydeMm = 8.0, etikett = foedselsnummer)
     * ```
     *
     * @param klasse CSS class for positioning the barcode.
     * @param data the text to encode. Only ASCII 32–126.
     * @param modulMm the width of the narrowest bar in mm.
     * @param hoeydeMm the height of the bars in mm.
     * @param etikett optional text below the barcode.
     */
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
