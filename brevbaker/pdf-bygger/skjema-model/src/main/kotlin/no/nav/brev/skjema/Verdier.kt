package no.nav.brev.skjema

@JvmInline
value class Foedselsnummer(val verdi: String) {
    init {
        require(Regex(MOENSTER).matches(verdi)) { MELDING }
    }

    companion object {
        const val MOENSTER = "[0-9]{11}"
        const val MELDING = "Må være 11 siffer"
    }
}

@JvmInline
value class Enhetsnummer(val verdi: String) {
    init {
        require(Regex(MOENSTER).matches(verdi)) { MELDING }
    }

    companion object {
        const val MOENSTER = "[0-9]{4}"
        const val MELDING = "Må være 4 siffer"
    }
}
