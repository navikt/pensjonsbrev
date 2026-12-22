package no.nav.brev.skjema

data class Leveattest(
    val navn: String,
    val foedselsnummer: Foedselsnummer,
    val adresse: String,
    val enhet: Enhetsnummer,
) : Skjema {
    override val type get() = Skjematype.LEVEATTEST
}
