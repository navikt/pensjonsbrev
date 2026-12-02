package no.nav.pensjon.brev.fixtures.redigerbar

import no.nav.brev.brevbaker.lagSaksbehandlervalg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Barnetillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.utland.EksportAvUforetrygdDto
import no.nav.pensjon.brev.fixtures.createDineRettigheterOgPlikterUforeDto
import no.nav.pensjon.brev.fixtures.createMaanedligUfoeretrygdFoerSkattDto
import no.nav.pensjon.brev.fixtures.createPEgruppe10
import no.nav.pensjon.brev.maler.ufore.utland.Arsak
import no.nav.pensjon.brev.maler.ufore.utland.FlyktningArsak
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Kroner
import java.time.LocalDate

fun createEksportAvUforetrygdDto(): EksportAvUforetrygdDto {
    val fellesdata = createOkningUforegradV2Dto().pesysData
    return EksportAvUforetrygdDto(
        saksbehandlerValg = lagSaksbehandlervalg(
            "arsak" to Arsak.FLYTTEDATOFRABRUKER,
            "flyktningArsak" to FlyktningArsak.IKKEFLYKTNING,
            "tyveArNorgeFullEksport" to true,
        ),
        pesysData = EksportAvUforetrygdDto.PesysData(
            pe = createPEgruppe10(),
            fullEksport = true,
            beregning = fellesdata.beregning.copy(totalNetto = Kroner(25_000)),
            barnetillegg = Barnetillegg(btFellesbarn = null, btSerkullsbarn = null, antallForekomsterAvBarnetillegg = 0),
            institusjonsopphold = fellesdata.institusjonsopphold,
            tillegg = fellesdata.tillegg.copy(ektefelletilleggInnvilget = false, gjenlevendetilleggInnvilget = false),
            innvilgetUngUfor = false,
            innvilgetUngUforKonvertertFraUP = false,
            avtalelandUtenforEOS = false,
            virkningstidspunkt = LocalDate.of(2026, 1, 1),
            muligTilbakekrevingVarsel = false,
            ensligOgMinstesats = true,
            minstesatsTilBruker = 2.48,
            barnetilleggAvtaleland = true,
            gjtEndret = false,
            gjtUendret = false,
            gjtAvkortet = 0,
            eosNordisk = true,
            maanedligUfoeretrygdFoerSkatt = createMaanedligUfoeretrygdFoerSkattDto(),
            dineRettigheterOgPlikterUfore = createDineRettigheterOgPlikterUforeDto().copy(utland = true),
        ),
    )
}
