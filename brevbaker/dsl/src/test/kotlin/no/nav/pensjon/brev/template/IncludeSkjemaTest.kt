package no.nav.pensjon.brev.template

import no.nav.brev.brevbaker.createTemplate
import no.nav.brev.skjema.LeveattestSkjema
import no.nav.brev.skjema.SkjemaModell
import no.nav.brev.skjema.SkjemaSpraak
import no.nav.brev.skjema.SkjemaType
import no.nav.brev.skjema.Skjemakatalog
import no.nav.pensjon.brev.api.model.maler.EmptyAutobrevdata
import no.nav.pensjon.brev.api.model.maler.FoerstesideData
import no.nav.pensjon.brev.template.dsl.expression.expr
import no.nav.pensjon.brev.template.dsl.languages
import no.nav.pensjon.brev.template.dsl.text
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class IncludeSkjemaTest {
    private val metadata = LetterMetadata("Test", LetterMetadata.Distribusjonstype.VIKTIG, LetterMetadata.Brevtype.INFORMASJONSBREV)

    private object BareBokmal : SkjemaModell

    private val bareBokmalSkjema = SkjemaType("BARE_BOKMAL", mapOf(SkjemaSpraak.BOKMAL to "Bare bokmål"), BareBokmal::class.java)

    @Test
    fun `includeSkjema og includeFoersteside legges paa malen`() {
        val template = createTemplate(EmptyAutobrevdata::class, languages(Language.Bokmal), metadata) {
            title { text(bokmal { +"Tittel" }) }
            outline { }
            includeSkjema(Skjemakatalog.LEVEATTEST) { _, _ -> LeveattestSkjema() }
            includeFoersteside(Foerstesidetema.PEN, FoerstesideData("4817").expr())
        }

        assertThat(template.skjemaer.map { it.skjema.id }).containsExactly("LEVEATTEST")
        assertThat(template.foersteside?.tema).isEqualTo(Foerstesidetema.PEN)
    }

    @Test
    fun `kan ikke inkludere mer enn en foersteside`() {
        assertThrows<IllegalArgumentException> {
            createTemplate(EmptyAutobrevdata::class, languages(Language.Bokmal), metadata) {
                title { text(bokmal { +"Tittel" }) }
                outline { }
                includeFoersteside(Foerstesidetema.PEN, FoerstesideData("4817").expr())
                includeFoerstesideIfNotNull(Foerstesidetema.UFO, null.expr<FoerstesideData?>())
            }
        }
    }

    @Test
    fun `skjema maa stoette alle spraakene til malen`() {
        assertThrows<IllegalArgumentException> {
            createTemplate(EmptyAutobrevdata::class, languages(Language.Bokmal, Language.English), metadata) {
                title { text(bokmal { +"Tittel" }, english { +"Title" }) }
                outline { }
                includeSkjema(bareBokmalSkjema) { _, _ -> BareBokmal }
            }
        }
    }

    @Test
    fun `equals og hash ignorerer prefill-lambda`() {
        val a = createTemplate(EmptyAutobrevdata::class, languages(Language.Bokmal), metadata) {
            title { text(bokmal { +"Tittel" }) }
            outline { }
            includeSkjema(Skjemakatalog.LEVEATTEST) { _, _ -> LeveattestSkjema() }
        }
        val b = createTemplate(EmptyAutobrevdata::class, languages(Language.Bokmal), metadata) {
            title { text(bokmal { +"Tittel" }) }
            outline { }
            includeSkjema(Skjemakatalog.LEVEATTEST) { _, _ -> LeveattestSkjema(LeveattestSkjema.Pensjonist(navn = "Annen")) }
        }

        assertThat(a).isEqualTo(b)
        assertThat(a.hashCode()).isEqualTo(b.hashCode())
    }
}
