package no.nav.pensjon.brev.template

import no.nav.brev.brevbaker.createTemplate
import no.nav.brev.skjema.Leveattest
import no.nav.pensjon.brev.api.model.maler.EmptyAutobrevdata
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class IncludeSkjemaTest {
    private val metadata = LetterMetadata("Test", LetterMetadata.Distribusjonstype.VIKTIG, LetterMetadata.Brevtype.INFORMASJONSBREV)

    private fun malMedLeveattest(navn: String?) =
        createTemplate(EmptyAutobrevdata::class, languages(Language.Bokmal), metadata) {
            title { text(bokmal { +"Tittel" }) }
            outline { }
            includeSkjema { _, _ -> Leveattest(navn, null, null, null) }
        }

    @Test
    fun `includeSkjema legges paa malen`() {
        assertThat(malMedLeveattest(null).skjemaer.map { it.skjemaklasse }).containsExactly(Leveattest::class)
    }

    @Test
    fun `equals og hash ignorerer prefill-lambda`() {
        val a = malMedLeveattest(null)
        val b = malMedLeveattest("Annen")

        assertThat(a).isEqualTo(b)
        assertThat(a.hashCode()).isEqualTo(b.hashCode())
        assertThat(a.stableHashCode()).isEqualTo(b.stableHashCode())
    }
}
