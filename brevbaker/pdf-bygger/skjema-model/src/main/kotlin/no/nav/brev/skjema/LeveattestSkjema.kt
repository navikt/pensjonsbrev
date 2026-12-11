package no.nav.brev.skjema

data class LeveattestSkjema(
    val pensjonist: Pensjonist = Pensjonist(),
) : SkjemaModell {
    data class Pensjonist(
        @Required @MaxLength(231) @MaxLines(2) @MaxLineLength(115) val navn: String? = null,
        @Required @MaxLength(11) @Pattern("[0-9]{11}", "Fødselsnummer må være 11 siffer") val foedselsnummer: String? = null,
        @MaxLength(811) @MaxLines(7) @MaxLineLength(115) val adresse: String? = null,
    )
}
