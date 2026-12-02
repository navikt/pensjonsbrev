package no.nav.pensjon.brev.api.model.maler.ufoerApi.utland

import no.nav.pensjon.brev.api.model.maler.FagsystemBrevdata
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevdata
import no.nav.pensjon.brev.api.model.maler.SaksbehandlervalgIDSL
import no.nav.pensjon.brev.api.model.maler.legacy.pegruppe10.PEgruppe10
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Barnetillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Beregning
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Institusjonsopphold
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Tillegg
import no.nav.pensjon.brev.api.model.vedlegg.DineRettigheterOgPlikterUforeDto
import no.nav.pensjon.brev.api.model.vedlegg.MaanedligUfoeretrygdFoerSkattDto
import java.time.LocalDate

data class EksportAvUforetrygdDto(
    override val saksbehandlerValg: SaksbehandlervalgIDSL,
    override val pesysData: PesysData,
) : RedigerbarBrevdata<EksportAvUforetrygdDto.PesysData> {
    data class PesysData(
        val pe: PEgruppe10,
        val maanedligUfoeretrygdFoerSkatt: MaanedligUfoeretrygdFoerSkattDto?,
        val dineRettigheterOgPlikterUfore: DineRettigheterOgPlikterUforeDto,

        val beregning: Beregning,
        val barnetillegg: Barnetillegg,
        val institusjonsopphold: Institusjonsopphold,
        val tillegg: Tillegg,
        val innvilgetUngUfor: Boolean,
        val innvilgetUngUforKonvertertFraUP: Boolean,

        val fullEksport: Boolean,
        val virkningstidspunkt: LocalDate,
        val muligTilbakekrevingVarsel: Boolean,
        val ensligOgMinstesats: Boolean,
        val minstesatsTilBruker: Double,
        val barnetilleggAvtaleland: Boolean,
        val gjtEndret: Boolean,
        val gjtUendret: Boolean,
        val gjtAvkortet: Int,
        val eosNordisk: Boolean,
        val avtalelandUtenforEOS: Boolean,
    ) : FagsystemBrevdata
}
