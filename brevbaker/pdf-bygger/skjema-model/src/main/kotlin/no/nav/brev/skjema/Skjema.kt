package no.nav.brev.skjema

enum class Skjematype { LEVEATTEST }

sealed interface Skjema {
    val type: Skjematype
}
