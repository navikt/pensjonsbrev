package no.nav.pensjon.brev.api.model.maler

import java.util.Objects

class FoerstesideData(val enhetsnummer: String) {
    override fun equals(other: Any?): Boolean = other is FoerstesideData && enhetsnummer == other.enhetsnummer
    override fun hashCode(): Int = Objects.hash(enhetsnummer)
    override fun toString(): String = "FoerstesideData(enhetsnummer=$enhetsnummer)"
}
