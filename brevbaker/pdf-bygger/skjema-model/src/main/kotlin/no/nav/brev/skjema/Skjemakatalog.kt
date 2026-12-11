package no.nav.brev.skjema

interface SkjemaModell

class SkjemaType<T : SkjemaModell>(val id: String, val tittel: String, val modelClass: Class<T>) {
    override fun toString() = "SkjemaType(id=$id)"
}

object Skjemakatalog {
    val LEVEATTEST = SkjemaType("LEVEATTEST", "Leveattest", LeveattestSkjema::class.java)
    val E001 = SkjemaType("E001", "E001 Anmodning om / meddelelse av opplysninger", E001Skjema::class.java)

    val alle: List<SkjemaType<*>> = listOf(LEVEATTEST, E001)
}
