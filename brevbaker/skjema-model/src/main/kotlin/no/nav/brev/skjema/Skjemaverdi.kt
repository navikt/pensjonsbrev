package no.nav.brev.skjema

/**
 * Typed text for skjema fields with a format, such as fødselsnummer.
 *
 * The types do not check the format, so a draft can hold what the user has typed so far
 * (`Skjemaverdi.Foedselsnummer("123")`). pdf-bygger checks the format when the skjema is validated.
 *
 * ```kotlin
 * Leveattest(navn = "Ola Nordmann", foedselsnummer = Skjemaverdi.Foedselsnummer("12345678901"), adresse = null, enhet = null)
 * ```
 *
 * A new type must also be added to the field types in pdf-bygger's `Skjemamodell.kt`, with its format.
 */
object Skjemaverdi {
    @JvmInline
    value class Foedselsnummer(val verdi: String)

    @JvmInline
    value class Enhetsnummer(val verdi: String)
}
