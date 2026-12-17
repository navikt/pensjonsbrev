package no.nav.pensjon.brev.skribenten.brevredigering.application.redigering

import no.nav.brev.InternKonstruktoer
import no.nav.pensjon.brev.skribenten.auth.withPrincipal
import no.nav.pensjon.brev.skribenten.brevredigering.application.BrevredigeringHandlerTestBase
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MarkupVersjon
import no.nav.pensjon.brev.skribenten.brevredigering.domain.TekstvalgVisningsnavn
import no.nav.pensjon.brev.skribenten.brevredigering.domain.UgyldigModelspesifikasjon
import no.nav.pensjon.brev.skribenten.isFailure
import no.nav.pensjon.brev.skribenten.isSuccess
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.SaksId
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgVerdi
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class KontrollerTekstvalgHandlerTest : BrevredigeringHandlerTestBase() {

    private suspend fun kontroller(brevId: BrevId) = withPrincipal(saksbehandler1Principal) {
        kontrollerTekstvalg(KontrollerTekstvalgHandler.Request(brevId = brevId, saksId = sak1.saksId))
    }

    private suspend fun kontroller(brev: Dto.Brevredigering) = kontroller(brev.info.id)

    @Test
    suspend fun `gir ubesvarte tekstvalg som brukes i brevet`() {
        stageTekstvalgKake(brukt = true)
        val brev = opprettBrev().resultOrFail()

        assertThat(kontroller(brev)).isSuccess { assertThat(it).containsExactly(TekstvalgVisningsnavn("Velg kake")) }
    }

    @Test
    suspend fun `gir ingen ubesvarte tekstvalg naar ubesvart tekstvalg ikke brukes i brevet`() {
        stageTekstvalgKake(brukt = false)
        val brev = opprettBrev().resultOrFail()

        assertThat(kontroller(brev)).isSuccess { assertThat(it).isEmpty() }
    }

    @Test
    suspend fun `rendrer ikke brevet naar alle tekstvalg er besvart`() {
        stageTekstvalgKake(brukt = true)
        val brev = opprettBrev(
            saksbehandlerValg = SaksbehandlervalgMap(listOf("kake" to SaksbehandlervalgVerdi.String("OSTEKAKE"))),
        ).resultOrFail()
        val renderKall = brevbakerService.renderMarkupKall.size

        assertThat(kontroller(brev)).isSuccess { assertThat(it).isEmpty() }
        assertThat(brevbakerService.renderMarkupKall).hasSize(renderKall)
    }

    @Test
    suspend fun `reserverer ikke brevet`() {
        stageTekstvalgKake(brukt = true)
        val brev = opprettBrev().resultOrFail()

        assertThat(kontroller(brev)).isSuccess()
        assertThat(hentBrev(brev.info.id)).isSuccess { assertThat(it.info.redigeresAv).isNull() }
    }

    @Test
    suspend fun `kontrollerer ikke tekstvalg i arkivert brev`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(arkiverBrev(brev)).isSuccess()
        stageTekstvalgKake(brukt = true)

        assertThat(kontroller(brev)).isSuccess { assertThat(it).isEmpty() }
    }

    @Test
    suspend fun `gir ubesvarte tekstvalg som brukes i v2-brev`() {
        stageMarkupV2()
        stageTekstvalgKake(brukt = true)
        val brev = opprettBrev(markupVersjon = MarkupVersjon.V2).resultOrFail()

        assertThat(kontroller(brev)).isSuccess { assertThat(it).containsExactly(TekstvalgVisningsnavn("Velg kake")) }
    }

    @Test
    @OptIn(InternKonstruktoer::class)
    suspend fun `gir feil heller enn tom liste naar modellspesifikasjonen er ugyldig`() {
        val brev = opprettBrev().resultOrFail()
        brevbakerService.modelSpecificationResultat = TemplateModelSpecification(
            types = mapOf("BrevData" to mapOf("saksbehandlerValg" to TemplateModelSpecification.FieldType.Object(false, "UkjentValgType"))),
            letterModelTypeName = "BrevData",
        )

        assertThat(kontroller(brev)).isFailure<UgyldigModelspesifikasjon, _, _>()
    }

    @Test
    suspend fun `gir null for brev som ikke finnes`() {
        assertThat(kontroller(BrevId(Long.MAX_VALUE))).isNull()
    }

    @Test
    suspend fun `gir null for brev som tilhoerer en annen sak`() {
        val brev = opprettBrev().resultOrFail()
        val resultat = withPrincipal(saksbehandler1Principal) {
            kontrollerTekstvalg(KontrollerTekstvalgHandler.Request(brev.info.id, SaksId(Long.MAX_VALUE)))
        }

        assertThat(resultat).isNull()
    }
}
