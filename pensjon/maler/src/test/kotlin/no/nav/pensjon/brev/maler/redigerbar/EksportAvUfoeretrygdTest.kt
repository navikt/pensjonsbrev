package no.nav.pensjon.brev.maler.redigerbar

import no.nav.brev.brevbaker.LetterTestImpl
import no.nav.brev.brevbaker.LetterTestRenderer
import no.nav.pensjon.brev.Fixtures
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Institusjonsopphold.JustertPeriodeCode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.utland.EksportAvUforetrygdDto
import no.nav.pensjon.brev.fixtures.redigerbar.createOkningUforegradV2Dto
import no.nav.pensjon.brev.maler.ufore.utland.EksportAvUforetrygd
import no.nav.pensjon.brev.template.Language
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import no.nav.pensjon.brevbaker.api.model.LetterMarkup
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource

class EksportAvUfoeretrygdTest {
    private val dto = Fixtures.create(EksportAvUforetrygd::class)
    private val fellesbarn = requireNotNull(createOkningUforegradV2Dto().pesysData.barnetillegg.btFellesbarn)

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `skiller mellom innvilget barnetillegg med og uten utbetaling`(utbetalt: Boolean) {
        val data = dto.pesysData.copy(
            barnetillegg = dto.pesysData.barnetillegg.copy(
                btFellesbarn = fellesbarn.copy(innvilget = true, netto = Kroner(if (utbetalt) 100 else 0)),
                antallForekomsterAvBarnetillegg = 2,
            ),
        )
        val tekst = renderTekst(data)

        assertTrue(tekst.contains("Du får fortsatt 25\u00a0000 kroner i uføretrygd og barnetillegg per måned før skatt."))
        assertEquals(utbetalt, tekst.contains("Du har også utbetalt barnetillegg."))
        assertEquals(!utbetalt, tekst.contains("Du er også innvilget barnetillegg i uføretrygden som ikke kommer til utbetaling"))
        assertTrue(tekst.contains("Du fyller fremdeles kravet til forsørgelse av barna."))
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `tilpasser EOS-hjemmel til ung ufor`(ungUfor: Boolean) {
        val tekst = renderTekst(dto.pesysData.copy(innvilgetUngUfor = ungUfor))

        assertEquals(ungUfor, tekst.contains("artikkel 70 og vedlegg"))
        assertFalse(tekst.contains("[ved ung ufør:"))
    }

    @Test
    fun `velger hjemmel for avtaleland og konvertert ung ufor`() {
        val data = dto.pesysData.copy(eosNordisk = false, innvilgetUngUforKonvertertFraUP = true)

        assertTrue(renderTekst(data).contains("forskrift om uføretrygd § 7-6"))
        val tekst = renderTekst(data.copy(avtalelandUtenforEOS = true))
        assertTrue(tekst.contains("trygdeavtalen mellom Norge og"))
        assertFalse(tekst.contains("forskrift om uføretrygd § 7-6"))
    }

    @Test
    fun `omtaler bare innvilget gjenlevendetillegg og bruker endringsflagget`() {
        val data = dto.pesysData.copy(gjtEndret = true)
        assertFalse(renderTekst(data).contains("gjenlevendetilleggets", ignoreCase = true))

        val innvilget = data.copy(tillegg = data.tillegg.copy(gjenlevendetilleggInnvilget = true))
        assertTrue(renderTekst(innvilget).contains("Gjenlevendetilleggets nye månedlige beløp"))
        assertTrue(renderTekst(innvilget.copy(gjtEndret = false)).contains("forblir også uendret"))
    }

    @ParameterizedTest
    @EnumSource(JustertPeriodeCode::class, names = ["REDUKSJON_HS", "REDUKSJON_FO"])
    fun `bruker saertekst ved institusjon og straffegjennomforing`(type: JustertPeriodeCode) {
        val data = dto.pesysData.copy(
            institusjonsopphold = dto.pesysData.institusjonsopphold.copy(erAnvendt = true, type = type),
        )
        val tekst = renderTekst(data)

        assertTrue(tekst.contains(if (type == JustertPeriodeCode.REDUKSJON_HS) "innlagt på institusjon" else "under straffegjennomføring"))
        assertFalse(tekst.contains("Du får fortsatt"))
        assertTrue(tekst.contains("I denne perioden vil du få utbetalt"))
    }

    @Test
    fun `renderer brevet med vedlegg og med valgfritt maanedsvedlegg utelatt`() {
        val brev = LetterTestImpl(EksportAvUforetrygd.template, dto, Language.Bokmal, Fixtures.fellesAuto)
        val medVedlegg = LetterTestRenderer.render(brev)
        val utenMaanedsvedlegg = LetterTestRenderer.render(
            brev.copy(argument = dto.copy(pesysData = dto.pesysData.copy(maanedligUfoeretrygdFoerSkatt = null))),
        )

        assertEquals(medVedlegg.attachments.size - 1, utenMaanedsvedlegg.attachments.size)
        assertTrue(medVedlegg.attachments.any { vedlegg ->
            vedlegg.title.joinToString("") { it.text } == "Dine rettigheter og plikter"
        })
    }

    private fun renderTekst(data: EksportAvUforetrygdDto.PesysData): String =
        LetterTestRenderer.renderLetterOnly(
            LetterTestImpl(EksportAvUforetrygd.template, dto.copy(pesysData = data), Language.Bokmal, Fixtures.fellesAuto),
        ).blocks.filterIsInstance<LetterMarkup.Block.Paragraph>().joinToString("\n") { paragraph ->
            paragraph.content.filterIsInstance<LetterMarkup.ParagraphContent.Text>().joinToString("") { it.text }
        }
}