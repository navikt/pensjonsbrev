package no.nav.pensjon.brev.template

import no.nav.pensjon.brev.template.LocalizedFormatter.DateFormatWithLocale
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.format.FormatStyle
import java.util.Locale

class DateFormatWithLocaleTest {
    private val dato = LocalDate.of(2099, 1, 19)

    private fun formater(locale: Locale) = DateFormatWithLocale(locale, FormatStyle.LONG).apply(dato, Language.Bokmal).replace('\u00A0', ' ')

    @Test
    fun `formaterer med gitt locale uavhengig av brevets spraak`() {
        assertThat(formater(Locale.UK)).isEqualTo("19 January 2099")
        assertThat(formater(Locale.GERMAN)).isEqualTo("19. Januar 2099")
        assertThat(formater(Locale.FRENCH)).isEqualTo("19 janvier 2099")
        assertThat(formater(Locale.forLanguageTag("es"))).isEqualTo("19 de enero de 2099")
    }

    @Test
    fun `likhet og stabil hash avhenger av locale og stil`() {
        assertThat(DateFormatWithLocale(Locale.UK, FormatStyle.LONG)).isEqualTo(DateFormatWithLocale(Locale.UK, FormatStyle.LONG))
        assertThat(DateFormatWithLocale(Locale.UK, FormatStyle.LONG)).isNotEqualTo(DateFormatWithLocale(Locale.GERMAN, FormatStyle.LONG))
        assertThat(DateFormatWithLocale(Locale.UK, FormatStyle.LONG).stableHashCode())
            .isNotEqualTo(DateFormatWithLocale(Locale.UK, FormatStyle.SHORT).stableHashCode())
    }
}
