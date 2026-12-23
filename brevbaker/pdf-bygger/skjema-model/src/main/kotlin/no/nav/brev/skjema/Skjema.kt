package no.nav.brev.skjema

/**
 * The JSON type name of each skjema. pdf-bygger finds the mal by this name.
 *
 * Renaming an entry changes the wire format; renaming the data class does not.
 */
enum class Skjematype { LEVEATTEST }

/**
 * A skjema prefill model, sent to pdf-bygger and rendered as its own pages.
 *
 * The same data class is used for drafts and for the finished skjema. Every field is nullable and has
 * no default value: the compiler makes you pass every field, but a field can be left empty with `null`.
 * Which fields are required, and all other checks, are owned by the schema template in pdf-bygger.
 *
 * Fields are `String?`, a type from [Skjemaverdi], or a nested data class (a group) following the same rules.
 *
 * ```kotlin
 * data class Eksempelskjema(
 *     val navn: String?,
 *     val foedselsnummer: Skjemaverdi.Foedselsnummer?,
 *     val verge: Verge?,
 * ) : Skjema {
 *     override val type get() = Skjematype.EKSEMPELSKJEMA
 * }
 *
 * data class Verge(val navn: String?, val adresse: String?)
 *
 * val utkast = Eksempelskjema(navn = dto.navn, foedselsnummer = dto.foedselsnummer, verge = null)
 * ```
 */
sealed interface Skjema {
    /** Written to JSON as the type name. Must be a getter, so it is not a constructor field. */
    val type: Skjematype
}
