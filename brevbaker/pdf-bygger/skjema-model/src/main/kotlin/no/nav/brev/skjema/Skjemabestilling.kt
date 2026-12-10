package no.nav.brev.skjema

import java.util.Objects

class Skjemabestilling(
    val foersteside: Foersteside? = null,
    val skjemaer: List<Skjema> = emptyList(),
) {
    override fun equals(other: Any?) = other is Skjemabestilling && foersteside == other.foersteside && skjemaer == other.skjemaer
    override fun hashCode() = Objects.hash(foersteside, skjemaer)
    override fun toString() = "Skjemabestilling(foersteside=$foersteside, skjemaer=$skjemaer)"

    class Foersteside(
        val tema: String,
        val enhetsnummer: String,
        val tittel: String,
    ) {
        override fun equals(other: Any?) =
            other is Foersteside && tema == other.tema && enhetsnummer == other.enhetsnummer && tittel == other.tittel
        override fun hashCode() = Objects.hash(tema, enhetsnummer, tittel)
        override fun toString() = "Foersteside(tema=$tema, enhetsnummer=$enhetsnummer, tittel=$tittel)"
    }

    class Skjema(val id: String, val data: Any) {
        override fun equals(other: Any?) = other is Skjema && id == other.id && data == other.data
        override fun hashCode() = Objects.hash(id, data)
        override fun toString() = "Skjema(id=$id)"

        companion object {
            fun leveattest(data: LeveattestSkjema) = Skjema(LeveattestSkjema.ID, data)
            fun e001(data: E001Skjema) = Skjema(E001Skjema.ID, data)
        }
    }
}
