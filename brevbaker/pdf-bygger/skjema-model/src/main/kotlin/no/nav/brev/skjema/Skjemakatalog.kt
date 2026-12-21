package no.nav.brev.skjema

abstract class SkjemaModell : SkjemaFields()

enum class SkjemaSpraak { BOKMAL, NYNORSK, ENGELSK }

class SkjemaType<T : SkjemaModell>(val id: String, val tittel: Map<SkjemaSpraak, String>, val empty: () -> T) {
    val spraak: Set<SkjemaSpraak> = tittel.keys

    val modelClass: Class<out T> by lazy { empty().javaClass }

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
        ::LeveattestSkjema,
    )

    val alle: List<SkjemaType<*>> = listOf(LEVEATTEST)

    fun get(id: String): SkjemaType<*>? = alle.firstOrNull { it.id == id }
}
