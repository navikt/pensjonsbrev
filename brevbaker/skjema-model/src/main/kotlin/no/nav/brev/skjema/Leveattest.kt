package no.nav.brev.skjema

data class Leveattest(
    val navn: String?,
    val foedselsnummer: Skjemaverdi.Foedselsnummer?,
    val adresse: String?,
    val enhet: Skjemaverdi.Enhetsnummer?,
) : Skjema {
    override val type get() = Skjematype.LEVEATTEST.name
}
