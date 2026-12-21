package no.nav.pensjon.brev.pdfbygger.utvikling

import no.nav.brev.skjema.SkjemaDisplayName
import no.nav.brev.skjema.SkjemaFields
import no.nav.brev.skjema.SkjemaModell
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.brev.skjema.SkjemaType
import java.math.BigDecimal
import java.time.LocalDate

class TestSkjema(
    navn: String? = null,
    status: Status? = null,
    bekreftet: Boolean = false,
    perioder: List<Periode> = emptyList(),
) : SkjemaModell() {
    val navn by text(navn, required = true, maxLength = 10)
    val status by choice(status)
    val bekreftet by bool(bekreftet)
    val perioder by list(perioder, capacity = 3, empty = ::Periode)

    enum class Status(override val displayName: String) : SkjemaDisplayName {
        AKTIV("Aktiv"),
        AVSLUTTET("Avsluttet"),
    }

    enum class Land(override val displayName: String) : SkjemaDisplayName {
        NO("Norge"),
        SE("Sverige"),
    }

    class Periode(fra: LocalDate? = null, beloep: BigDecimal? = null, land: Land? = null) : SkjemaFields() {
        val fra by date(fra, required = true)
        val beloep by number(beloep)
        val land by choice(land)
    }
}

val TestSkjemaType = SkjemaType(
    "TEST",
    mapOf(SkjemaSpraak.BOKMAL to "Testskjema", SkjemaSpraak.NYNORSK to "Testskjema nynorsk"),
    ::TestSkjema,
)
