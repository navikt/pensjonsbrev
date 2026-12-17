package no.nav.pensjon.brev.pdfbygger.utvikling

import no.nav.brev.skjema.Capacity
import no.nav.brev.skjema.DisplayName
import no.nav.brev.skjema.MaxLength
import no.nav.brev.skjema.Readonly
import no.nav.brev.skjema.Required
import no.nav.brev.skjema.SkjemaModell
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.brev.skjema.SkjemaType
import java.math.BigDecimal
import java.time.LocalDate

data class TestSkjema(
    @Required @MaxLength(10) val navn: String? = null,
    val status: Status? = null,
    val bekreftet: Boolean = false,
    @Capacity(3) val perioder: List<Periode> = emptyList(),
    @Readonly val nav: NavFelt = NavFelt(),
) : SkjemaModell {
    data class NavFelt(
        val kommentar: String? = null,
        val godkjent: Boolean = false,
    )

    enum class Status(override val displayName: String) : DisplayName {
        AKTIV("Aktiv"),
        AVSLUTTET("Avsluttet"),
    }

    enum class Land(override val displayName: String) : DisplayName {
        NO("Norge"),
        SE("Sverige"),
    }

    data class Periode(
        @Required val fra: LocalDate? = null,
        val beloep: BigDecimal? = null,
        val land: Land? = null,
    )
}

val TestSkjemaType = SkjemaType(
    "TEST",
    mapOf(SkjemaSpraak.BOKMAL to "Testskjema", SkjemaSpraak.NYNORSK to "Testskjema nynorsk"),
    TestSkjema::class.java,
)
