package no.nav.brev.skjema

interface SkjemaModell

enum class SkjemaSpraak { BOKMAL, NYNORSK, ENGELSK }

class SkjemaType<T : SkjemaModell>(val id: String, val tittel: Map<SkjemaSpraak, String>, val modelClass: Class<T>) {
    val spraak: Set<SkjemaSpraak> = tittel.keys

    init {
        require(id.isNotBlank()) { "Skjema må ha id" }
        require(tittel.isNotEmpty()) { "Skjema $id må ha tittel på minst ett språk" }
        require(tittel.values.none { it.isBlank() }) { "Skjema $id har tom tittel" }
    }

    fun tittel(spraak: SkjemaSpraak): String =
        tittel[spraak] ?: throw IllegalArgumentException("Skjema $id støtter ikke språk $spraak")

    override fun toString() = "SkjemaType(id=$id)"
}

object Skjemakatalog {
    val LEVEATTEST = SkjemaType(
        "LEVEATTEST",
        mapOf(
            SkjemaSpraak.BOKMAL to "Leveattest",
            SkjemaSpraak.NYNORSK to "Leveattest",
            SkjemaSpraak.ENGELSK to "Life certificate",
        ),
        LeveattestSkjema::class.java,
    )
    val E001 = SkjemaType(
        "E001",
        mapOf(
            SkjemaSpraak.BOKMAL to "E001 Anmodning om / meddelelse av opplysninger",
            SkjemaSpraak.NYNORSK to "E001 Oppmoding om / melding av opplysningar",
            SkjemaSpraak.ENGELSK to "E001 Request for / notification of information",
        ),
        E001Skjema::class.java,
    )

    val alle: List<SkjemaType<*>> = listOf(LEVEATTEST, E001)

    fun get(id: String): SkjemaType<*>? = alle.firstOrNull { it.id == id }
}
