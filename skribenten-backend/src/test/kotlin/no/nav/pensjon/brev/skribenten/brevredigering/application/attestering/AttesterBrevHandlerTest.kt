package no.nav.pensjon.brev.skribenten.brevredigering.application.attestering

import no.nav.brev.InternKonstruktoer
import no.nav.pensjon.brev.api.model.maler.SaksbehandlerValgEnum
import no.nav.pensjon.brev.api.model.maler.SaksbehandlervalgVerdi as DslSaksbehandlervalgVerdi
import no.nav.pensjon.brev.skribenten.brevredigering.domain.asV1
import no.nav.pensjon.brev.skribenten.brevredigering.application.BrevredigeringHandlerTestBase

import no.nav.pensjon.brev.skribenten.Testbrevkoder
import no.nav.pensjon.brev.skribenten.auth.withPrincipal
import no.nav.pensjon.brev.skribenten.brevredigering.domain.AttesterBrevPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.FerdigRedigertPolicy
import no.nav.pensjon.brev.skribenten.isFailure
import no.nav.pensjon.brev.skribenten.isSuccess
import no.nav.pensjon.brev.skribenten.model.BrevId
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgVerdi
import no.nav.pensjon.brev.skribenten.model.VedtaksId
import no.nav.pensjon.brev.template.BrevbakerDSLInternal
import no.nav.pensjon.brevbaker.api.model.ElementTags
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.ParagraphImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.LiteralImpl
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.*

private enum class AttesteringsKake(override val displayText: String) : SaksbehandlerValgEnum {
    OSTEKAKE("Ostekake")
}

class AttesterBrevHandlerTest : BrevredigeringHandlerTestBase() {

    @Test
    suspend fun `kan attestere vedtaksbrev som er klar`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1234)).resultOrFail()
        assertThat(veksleKlarStatus(brev, klar = true)).isSuccess {
            assertThat(it.status).isEqualTo(Dto.BrevStatus.ATTESTERING)
        }

        val resultat = attester(brev, attestant = attestant1Principal, frigiReservasjon = true)

        assertThat(resultat).isSuccess { attestert ->
            assertThat(attestert.info.attestertAv).isEqualTo(attestant1Principal.navIdent)
            assertThat(attestert.info.redigeresAv).isNull()
            assertThat(attestert.redigertBrev.asV1().signatur.attesterendeSaksbehandlerNavn).isEqualTo(attestant1Principal.fullName)
            assertThat(attestert.info.status).isEqualTo(Dto.BrevStatus.KLAR)
        }
    }

    @Test
    suspend fun `kan ikke attestere hvis ikke attestant`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1234)).resultOrFail()
        veksleKlarStatus(brev, klar = true).resultOrFail()

        val resultat = attester(brev, attestant = saksbehandler2Principal)
        assertThat(resultat).isFailure<AttesterBrevPolicy.KanIkkeAttestere.HarIkkeAttestantrolle, _, _>()
    }

    @Test
    suspend fun `kan ikke attestere informasjonsbrev`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.INFORMASJONSBREV, vedtaksId = VedtaksId(1234)).resultOrFail()
        veksleKlarStatus(brev, klar = true).resultOrFail()

        val resultat = attester(brev, attestant = attestant1Principal)
        assertThat(resultat).isFailure<AttesterBrevPolicy.KanIkkeAttestere.KanIkkeAttestereInformasjonsbrev, _, _>()
    }

    @Test
    suspend fun `kan attestere brev som ikke er klar ved aa markere det som klar automatisk`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1234)).resultOrFail()

        val resultat = attester(brev, attestant = attestant1Principal)
        assertThat(resultat).isSuccess {
            assertThat(it.info.status).isEqualTo(Dto.BrevStatus.KLAR)
            assertThat(it.info.attestertAv).isEqualTo(attestant1Principal.navIdent)
            assertThat(it.redigertBrev.asV1().signatur.attesterendeSaksbehandlerNavn).isEqualTo(attestant1Principal.fullName)
        }
    }

    @Test
    suspend fun `kan ikke attestere kladd med uredigerte fritekstfelter og brevet markeres ikke som klar`() {
        brevbakerService.renderMarkupResultat = { felles ->
            letter.copy(
                blocks = listOf(
                    ParagraphImpl(2, true, listOf(LiteralImpl(3, "fyll inn fritekst", tags = setOf(ElementTags.FRITEKST))))
                )
            ).medSignatur(
                saksbehandler = felles.signerendeSaksbehandlere?.saksbehandler,
                attestant = felles.signerendeSaksbehandlere?.attesterendeSaksbehandler,
            )
        }

        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1234)).resultOrFail()

        val resultat = attester(brev, attestant = attestant1Principal)
        assertThat(resultat).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.FritekstFelterUredigert, _, _>()

        val etterAttestForsoek = hentBrev(brev.info.id).resultOrFail()
        assertThat(etterAttestForsoek.info.status).isEqualTo(Dto.BrevStatus.KLADD)
        assertThat(etterAttestForsoek.info.attestertAv).isNull()
    }

    @Test
    suspend fun `kan ikke attestere brev med ubesvart tekstvalg som brukes`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1234)).resultOrFail()
        veksleKlarStatus(brev, klar = true).resultOrFail()
        stageTekstvalgKake(brukt = true)

        assertThat(attester(brev, attestant = attestant1Principal))
            .isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart, _, _>()
        assertThat(hentBrev(brev.info.id).resultOrFail().info.attestertAv).isNull()
    }

    @Test
    @OptIn(BrevbakerDSLInternal::class, InternKonstruktoer::class)
    suspend fun `attestering av ugyldig enum gir valideringsfeil foer brevet rendres`() {
        stageTekstvalgKake(brukt = true)
        val brev = opprettBrev(
            brevkode = Testbrevkoder.VEDTAKSBREV,
            vedtaksId = VedtaksId(1234),
            saksbehandlerValg = SaksbehandlervalgMap(
                listOf("kake" to SaksbehandlervalgVerdi.String("GAMMEL_VERDI"))
            ),
        ).resultOrFail()
        val enumValg = DslSaksbehandlervalgVerdi.Enum("kake", "Velg kake", AttesteringsKake::class)
        var enumEvaluert = false
        brevbakerService.sjekkSaksbehandlervalgVedRendring = { saksbehandlervalg ->
            enumEvaluert = true
            assertThat(enumValg.getValue(saksbehandlervalg)).isNull()
        }
        val renderKallFoerAttestering = brevbakerService.renderMarkupKall.size

        assertThat(attester(brev, attestant = attestant1Principal))
            .isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart, _, _> {
                assertThat(it.tekstvalg).containsExactly("Velg kake")
            }

        assertThat(enumEvaluert).isTrue()
        assertThat(brevbakerService.renderMarkupKall).hasSize(renderKallFoerAttestering + 1)
        brevbakerService.sjekkSaksbehandlervalgVedRendring = null
        assertThat(hentBrev(brev.info.id).resultOrFail().saksbehandlerValg["kake"])
            .isEqualTo(SaksbehandlervalgVerdi.String("GAMMEL_VERDI"))
    }

    @Test
    suspend fun `kan ikke attestere eget brev`() {
        val brev = opprettBrev(
            brevkode = Testbrevkoder.VEDTAKSBREV,
            vedtaksId = VedtaksId(1234),
            principal = attestant1Principal
        ).resultOrFail()

        veksleKlarStatus(brev, klar = true, principal = attestant1Principal).resultOrFail()

        val resultat = attester(brev, attestant = attestant1Principal)
        assertThat(resultat).isFailure<AttesterBrevPolicy.KanIkkeAttestere.KanIkkeAttestereEgetBrev, _, _>()
    }

    @Test
    suspend fun `kan ikke attestere brev som allerede er attestert av annen`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1234)).resultOrFail()
        veksleKlarStatus(brev, klar = true).resultOrFail()

        // Første attestering
        attester(brev, attestant = attestant1Principal, frigiReservasjon = true)

        // Forsøk på ny attestering med annen attestant
        val resultat = attester(brev, attestant = attestant2Principal)
        assertThat(resultat).isFailure<AttesterBrevPolicy.KanIkkeAttestere.AlleredeAttestertAvAnnen, _, _>()
    }

    @Test
    suspend fun `beholder reservasjon hvis frigiReservasjon er false`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1234)).resultOrFail()
        veksleKlarStatus(brev, klar = true).resultOrFail()

        val resultat = attester(brev, attestant = attestant1Principal, frigiReservasjon = false)

        assertThat(resultat).isSuccess { attestert ->
            assertThat(attestert.info.redigeresAv).isEqualTo(attestant1Principal.navIdent)
        }
    }

    @Test
    suspend fun `returnerer null hvis brev ikke finnes`() {
        val resultat = withPrincipal(attestant1Principal) {
            attesterBrev(AttesterBrevHandler.Request(brevId = BrevId(-9999L), saksId = sak1.saksId))
        }

        assertThat(resultat).isNull()
    }

    @Test
    suspend fun `kan redigerere attestant signatur`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1234), reserverForRedigering = true).resultOrFail()
        veksleKlarStatus(brev, klar = true).resultOrFail()

        val redigertAttestantSignatur = brev.redigertBrev.asV1().withSignaturAttestant("Ny attestant signatur")
        val attestert = attester(
            brev,
            nyttRedigertbrev = redigertAttestantSignatur,
            attestant = attestant1Principal,
            frigiReservasjon = true
        )
        assertThat(attestert).isSuccess {
            assertThat(it.redigertBrev.asV1().signatur.attesterendeSaksbehandlerNavn).isEqualTo("Ny attestant signatur")
        }
    }

    @Test
    suspend fun `attestering merger ikke inn endringer fra malen, men oppdaterer sakspart og malstyrt signatur`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1234)).resultOrFail()
        veksleKlarStatus(brev, klar = true).resultOrFail()

        stagEndretMal()

        assertThat(attester(brev, attestant = attestant1Principal)).isSuccess {
            assertThat(it.redigertBrev.asV1().blocks).isEqualTo(brev.redigertBrev.asV1().blocks)
            assertThat(it.redigertBrev.asV1().title).isEqualTo(brev.redigertBrev.asV1().title)
            assertThat(it.redigertBrev.asV1().sakspart.gjelderNavn).isEqualTo("Nytt Navn")
            assertThat(it.redigertBrev.asV1().signatur.hilsenTekst).isEqualTo("Ny hilsen")
            assertThat(it.redigertBrev.asV1().signatur.navAvsenderEnhet).isEqualTo("Ny avsenderenhet")
            assertThat(it.redigertBrev.asV1().signatur.saksbehandlerNavn).isEqualTo(brev.redigertBrev.asV1().signatur.saksbehandlerNavn)
            assertThat(it.redigertBrev.asV1().signatur.attesterendeSaksbehandlerNavn).isEqualTo(attestant1Principal.fullName)
        }
    }
}




