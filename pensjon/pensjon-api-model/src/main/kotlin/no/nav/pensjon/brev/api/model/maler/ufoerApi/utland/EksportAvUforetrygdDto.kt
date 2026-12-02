package no.nav.pensjon.brev.api.model.maler.ufoerApi.utland

import no.nav.pensjon.brev.api.model.maler.FagsystemBrevdata
import no.nav.pensjon.brev.api.model.maler.RedigerbarBrevdata
import no.nav.pensjon.brev.api.model.maler.SaksbehandlervalgIDSL
import no.nav.pensjon.brev.api.model.maler.legacy.pegruppe10.PEgruppe10
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Avtaletype
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Barnetillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Beregning
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Gjenlevendetillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Institusjonsopphold
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.Tillegg
import no.nav.pensjon.brev.api.model.maler.ufoerApi.felles.VilkarResultat
import no.nav.pensjon.brev.api.model.vedlegg.DineRettigheterOgPlikterUforeDto
import no.nav.pensjon.brev.api.model.vedlegg.MaanedligUfoeretrygdFoerSkattDto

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
        val gjenlevendetillegg: Gjenlevendetillegg,
        val ungUforResultat: VilkarResultat,
        val konvertertFraUforepensjon: Boolean,

        val fullEksport: Boolean,
        val muligTilbakekrevingVarsel: Boolean,
        val ensligOgMinstesats: Boolean,
        val minstesatsTilBruker: Double,
        val barnetilleggAvtaleland: Boolean,
        val avtaletype: Avtaletype,
    ) : FagsystemBrevdata
}
