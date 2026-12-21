package no.nav.brev.skjema

class LeveattestSkjema(pensjonist: Pensjonist = Pensjonist(), enhet: String? = null) : SkjemaModell() {
    val pensjonist by group(pensjonist)
    val enhet by text(enhet, maxLength = 4, pattern = SkjemaField.Pattern("[0-9]{4}", "Enhet må være 4 siffer"))

    class Pensjonist(
        navn: String? = null,
        foedselsnummer: String? = null,
        adresse: String? = null,
    ) : SkjemaFields() {
        val navn by multiline(navn, required = true, lines = 2, lineLength = 115)
        val foedselsnummer by text(
            foedselsnummer,
            required = true,
            maxLength = 11,
            pattern = SkjemaField.Pattern("[0-9]{11}", "Fødselsnummer må være 11 siffer"),
        )
        val adresse by multiline(
            adresse,
            required = true,
            lines = 7,
            lineLength = 115,
            pattern = SkjemaField.Pattern("(?s).*\\S.*", "Adressen kan ikke være blank"),
        )
    }
}
