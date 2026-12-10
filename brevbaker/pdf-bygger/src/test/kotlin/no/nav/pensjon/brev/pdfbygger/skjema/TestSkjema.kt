package no.nav.pensjon.brev.pdfbygger.skjema

import no.nav.brev.skjema.Capacity
import no.nav.brev.skjema.DisplayName
import no.nav.brev.skjema.MaxLength
import no.nav.brev.skjema.Required
import java.math.BigDecimal
import java.time.LocalDate

data class TestSkjema(
    @Required @MaxLength(10) val navn: String? = null,
    val status: Status? = null,
    @Capacity(3) val perioder: List<Periode> = emptyList(),
) {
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

object TestSkjemaDefinition : SkjemaDefinition<TestSkjema>(
    id = "TEST",
    title = "Testskjema",
    modelClass = TestSkjema::class.java,
    pages = listOf("side1.html", "tabell.html"),
)
