package no.nav.pensjon.brev.maler.redigerbar

import no.nav.brev.brevbaker.LetterTestImpl
import no.nav.brev.brevbaker.LetterTestRenderer
import no.nav.pensjon.brev.Fixtures
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Avtaletype
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Institusjonsopphold.JustertPeriodeCode
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarResultat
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
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDate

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
    @EnumSource(Avtaletype::class)
    fun `velger bostedstekst og hjemmel etter avtaletype`(avtaletype: Avtaletype) {
        val tekst = renderTekst(dto.pesysData.copy(avtaletype = avtaletype))

        assertEquals(avtaletype == Avtaletype.EOS_NORDISK, tekst.contains("og at ditt senter for livsinteresser nå er der."))
        assertEquals(avtaletype == Avtaletype.EOS_NORDISK, tekst.contains("EØS-forordning 987/2009"))
        assertEquals(avtaletype == Avtaletype.AVTALELAND_UTENFOR_EOS, tekst.contains("trygdeavtalen mellom Norge og"))
        assertEquals(avtaletype == Avtaletype.ANNET, tekst.contains("Vedtaket er gjort etter folketrygdloven §§ 2-1, 2-14, 12-3 og 21-6."))
    }

    @ParameterizedTest
    @CsvSource(
        "EOS_NORDISK, false, false, IKKE_OPPFYLT, '§ 12-3'",
        "EOS_NORDISK, true, false, IKKE_OPPFYLT, '§§ 12-3, 12-15, 12-16'",
        "EOS_NORDISK, false, true, IKKE_OPPFYLT, '§§ 12-3, 12-18'",
        "EOS_NORDISK, false, false, OPPFYLT, '§§ 12-3, 12-13'",
        "EOS_NORDISK, false, false, IKKE_VURDERT, '§ 12-3'",
        "EOS_NORDISK, true, true, OPPFYLT, '§§ 12-3, 12-13, 12-15, 12-16, 12-18'",
        "AVTALELAND_UTENFOR_EOS, true, true, OPPFYLT, '§§ 12-3, 12-13, 12-15, 12-16, 12-18'",
        "ANNET, true, true, OPPFYLT, '§§ 12-3, 12-13, 12-15, 12-16, 12-18'",
    )
    fun `legger til aktuelle tilleggshjemler uavhengig av avtaletype`(
        avtaletype: Avtaletype,
        harBarnetillegg: Boolean,
        harGjenlevendetillegg: Boolean,
        ungUforResultat: VilkarResultat,
        forventedeHjemler: String,
    ) {
        val data = dto.pesysData.copy(
            avtaletype = avtaletype,
            barnetillegg = dto.pesysData.barnetillegg.copy(
                btFellesbarn = fellesbarn.copy(innvilget = harBarnetillegg, netto = Kroner(0)),
            ),
            tillegg = dto.pesysData.tillegg.copy(gjenlevendetilleggInnvilget = harGjenlevendetillegg),
            ungUforResultat = ungUforResultat,
            konvertertFraUforepensjon = true,
        )
        val tekst = renderTekst(data)

        val fortsettelse = when (avtaletype) {
            Avtaletype.EOS_NORDISK -> ", EØS-forordning"
            Avtaletype.AVTALELAND_UTENFOR_EOS -> " og trygdeavtalen"
            Avtaletype.ANNET -> ", og forskrift om uføretrygd"
        }
        assertTrue(tekst.contains("Vedtaket er gjort etter folketrygdloven $forventedeHjemler$fortsettelse"))
    }

    @Test
    fun `legger tilleggshjemler inn blant de generelle hjemlene`() {
        val data = dto.pesysData.copy(
            avtaletype = Avtaletype.ANNET,
            barnetillegg = dto.pesysData.barnetillegg.copy(btFellesbarn = fellesbarn.copy(innvilget = true)),
            tillegg = dto.pesysData.tillegg.copy(gjenlevendetilleggInnvilget = true),
            ungUforResultat = VilkarResultat.OPPFYLT,
            konvertertFraUforepensjon = false,
        )

        assertTrue(renderTekst(data).contains("Vedtaket er gjort etter folketrygdloven §§ 2-1, 2-14, 12-3, 12-13, 12-15, 12-16, 12-18 og 21-6."))
    }

    @ParameterizedTest
    @EnumSource(VilkarResultat::class)
    fun `tilpasser EOS-hjemmel til ung ufor`(resultat: VilkarResultat) {
        val tekst = renderTekst(dto.pesysData.copy(ungUforResultat = resultat))

        assertEquals(resultat == VilkarResultat.OPPFYLT, tekst.contains("artikkel 70 og vedlegg"))
        assertFalse(tekst.contains("[ved ung ufør:"))
    }

    @ParameterizedTest
    @EnumSource(VilkarResultat::class)
    fun `velger hjemmel for avtaleland og konvertert ung ufor`(resultat: VilkarResultat) {
        val data = dto.pesysData.copy(
            avtaletype = Avtaletype.ANNET,
            ungUforResultat = resultat,
            konvertertFraUforepensjon = true,
        )

        assertEquals(resultat == VilkarResultat.OPPFYLT, renderTekst(data).contains("forskrift om uføretrygd § 7-6"))
        assertFalse(renderTekst(data.copy(konvertertFraUforepensjon = false)).contains("forskrift om uføretrygd § 7-6"))
        val tekst = renderTekst(data.copy(avtaletype = Avtaletype.AVTALELAND_UTENFOR_EOS))
        assertTrue(tekst.contains("trygdeavtalen mellom Norge og"))
        assertFalse(tekst.contains("forskrift om uføretrygd § 7-6"))
    }

    @Test
    fun `omtaler bare innvilget gjenlevendetillegg og bruker endringsflagget`() {
        val data = dto.pesysData.copy(
            gjenlevendetillegg = dto.pesysData.gjenlevendetillegg.copy(erEndret = true, belop = Kroner(1_234)),
        )
        assertFalse(renderTekst(data).contains("gjenlevendetilleggets", ignoreCase = true))

        val innvilget = data.copy(tillegg = data.tillegg.copy(gjenlevendetilleggInnvilget = true))
        assertTrue(renderTekst(innvilget).contains("Gjenlevendetilleggets nye månedlige beløp før skatt er 1\u00a0234 kroner."))
        val uendret = innvilget.copy(gjenlevendetillegg = innvilget.gjenlevendetillegg.copy(erEndret = false))
        assertTrue(renderTekst(uendret).contains("forblir også uendret"))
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
    fun `bruker beregningens virkningsdato ved mulig tilbakekreving`() {
        val data = dto.pesysData.copy(
            muligTilbakekrevingVarsel = true,
            beregning = dto.pesysData.beregning.copy(virkFom = LocalDate.of(2026, 3, 4)),
        )

        assertTrue(renderTekst(data).contains("Vi har endret uføretrygden din fra første mulige utbetaling, som er 4.\u00a0mars\u00a02026."))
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