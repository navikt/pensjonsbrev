package no.nav.pensjon.brev.skribenten.brevredigering.application.redigering

import no.nav.brev.InternKonstruktoer
import no.nav.pensjon.brev.skribenten.brevredigering.domain.asV1
import no.nav.pensjon.brev.skribenten.brevredigering.application.BrevredigeringHandlerTestBase
import no.nav.pensjon.brev.skribenten.Testbrevkoder
import no.nav.pensjon.brev.skribenten.brevredigering.domain.BrevreservasjonPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.FerdigRedigertPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.MarkupVersjon
import no.nav.pensjon.brev.skribenten.brevredigering.domain.RedigerBrevPolicy
import no.nav.pensjon.brev.skribenten.brevredigering.domain.UgyldigModelspesifikasjon
import no.nav.pensjon.brev.skribenten.isFailure
import no.nav.pensjon.brev.skribenten.isSuccess
import no.nav.pensjon.brev.skribenten.letter.editLetterBlocks
import no.nav.pensjon.brev.skribenten.letter.letter
import no.nav.pensjon.brev.skribenten.model.Dto
import no.nav.pensjon.brev.skribenten.model.VedtaksId
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification
import no.nav.pensjon.brevbaker.api.model.ElementTags
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.ParagraphImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.LiteralImpl
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class VeksleKlarStatusHandlerTest : BrevredigeringHandlerTestBase() {

    private val markupMedFritekst = letter(
        ParagraphImpl(
            1,
            true,
            listOf(
                LiteralImpl(12, "Vi har "),
                LiteralImpl(13, "dato", tags = setOf(ElementTags.FRITEKST)),
                LiteralImpl(14, " mottatt søknad.")
            )
        )
    )

    @Test
    suspend fun `informasjonsbrev faar status klar`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(brev.info.status).isEqualTo(Dto.BrevStatus.KLADD)

        assertThat(veksleKlarStatus(brev, true)).isSuccess {
            assertThat(it.status).isEqualTo(Dto.BrevStatus.KLAR)
        }

    }

    @Test
    suspend fun `aa markere et allerede klart brev som klart gir fortsatt status KLAR`() {
        val brev = opprettBrev().resultOrFail()
        assertThat(veksleKlarStatus(brev, true)).isSuccess()

        assertThat(veksleKlarStatus(brev, true)).isSuccess {
            assertThat(it.status).isEqualTo(Dto.BrevStatus.KLAR)
        }
    }

    @Test
    suspend fun `informasjonsbrev i vedtakskontekst faar status KLAR`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VARSELBREV, vedtaksId = VedtaksId(1)).resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isSuccess {
            assertThat(it.status).isEqualTo(Dto.BrevStatus.KLAR)
        }
    }

    @Test
    suspend fun `vedtaksbrev faar status ATTESTERING`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1)).resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isSuccess {
            assertThat(it.status).isEqualTo(Dto.BrevStatus.ATTESTERING)
        }
    }

    @Test
    suspend fun `attestering fjernes om brevet laases opp igjen`() {
        val brev = opprettBrev(brevkode = Testbrevkoder.VEDTAKSBREV, vedtaksId = VedtaksId(1)).resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isSuccess()

        val attestert = attester(brev, attestant = attestant1Principal, frigiReservasjon = true).resultOrFail()

        assertThat(attestert.info.status).isEqualTo(Dto.BrevStatus.KLAR)
        assertThat(attestert.info.attestertAv).isEqualTo(attestant1Principal.navIdent)
        assertThat(attestert.redigertBrev.asV1().signatur.attesterendeSaksbehandlerNavn).isEqualTo(attestant1Principal.fullName)

        assertThat(veksleKlarStatus(brev, false)).isSuccess {
            assertThat(it.status).isEqualTo(Dto.BrevStatus.KLADD)
            assertThat(it.attestertAv).isNull()
        }
        assertThat(hentBrev(brev.info.id)).isSuccess {
            assertThat(it.redigertBrev.asV1().signatur.attesterendeSaksbehandlerNavn).isNull()
        }
    }

    @Test
    suspend fun `kan ikke markere brev klar til sending om ikke alle fritekst er fylt ut`() {
        brevbakerService.renderMarkupResultat = { markupMedFritekst }
        val brev = opprettBrev().resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.FritekstFelterUredigert, _, _>()
    }

    @Test
    suspend fun `kan markere brev klar til sending om alle fritekst er fylt ut`() {
        brevbakerService.renderMarkupResultat = { markupMedFritekst }
        val brev = opprettBrev().resultOrFail()

        assertThat(
            oppdaterBrev(
                brevId = brev.info.id,
                nyttRedigertbrev = brev.redigertBrev.asV1().copy(
                    blocks = editLetterBlocks {
                        paragraph(id = 1) {
                            literal(id = 12, text = "Vi har ")
                            literal(id = 13, text = "dato", tags = setOf(ElementTags.FRITEKST), editedText = "redigert")
                            literal(id = 14, text = " mottatt søknad.")
                        }
                    }
                )
            )
        ).isSuccess()

        assertThat(veksleKlarStatus(brev = brev, klar = true)).isSuccess {
            assertThat(it.status).isEqualTo(Dto.BrevStatus.KLAR)
        }
    }

    @Test
    suspend fun `kan ikke markere brev klar naar et tekstvalg som brukes ikke er besvart`() {
        stageTekstvalgKake(brukt = true)
        val brev = opprettBrev().resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart, _, _> {
            assertThat(it.tekstvalg.map { navn -> navn.verdi }).containsExactly("Velg kake")
        }
        assertThat(hentBrev(brev.info.id)).isSuccess { assertThat(it.info.status).isEqualTo(Dto.BrevStatus.KLADD) }
    }

    @Test
    suspend fun `kan markere brev klar naar ubesvart tekstvalg ikke brukes i brevet`() {
        stageTekstvalgKake(brukt = false)
        val brev = opprettBrev().resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isSuccess { assertThat(it.status).isEqualTo(Dto.BrevStatus.KLAR) }
    }

    @Test
    suspend fun `kan ikke markere v2-brev klar naar et tekstvalg som brukes ikke er besvart`() {
        stageMarkupV2()
        stageTekstvalgKake(brukt = true)
        val brev = opprettBrev(markupVersjon = MarkupVersjon.V2).resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart, _, _> {
            assertThat(it.tekstvalg.map { navn -> navn.verdi }).containsExactly("Velg kake")
        }
        assertThat(hentBrev(brev.info.id)).isSuccess { assertThat(it.info.status).isEqualTo(Dto.BrevStatus.KLADD) }
    }

    @Test
    suspend fun `kan markere v2-brev klar naar ubesvart tekstvalg ikke brukes i brevet`() {
        stageMarkupV2()
        stageTekstvalgKake(brukt = false)
        val brev = opprettBrev(markupVersjon = MarkupVersjon.V2).resultOrFail()

        assertThat(veksleKlarStatus(brev, true)).isSuccess { assertThat(it.status).isEqualTo(Dto.BrevStatus.KLAR) }
    }

    @Test
    @OptIn(InternKonstruktoer::class)
    suspend fun `avviser modellspesifikasjon som mangler saksbehandlervalg-type`() {
        brevbakerService.modelSpecificationResultat = TemplateModelSpecification(
            types = mapOf(
                "BrevData" to mapOf(
                    "saksbehandlerValg" to TemplateModelSpecification.FieldType.Object(false, "UkjentValgType")
                )
            ),
            letterModelTypeName = "BrevData",
        )
        val brev = opprettBrev().resultOrFail()

        assertThat(veksleKlarStatus(brev, true))
            .isFailure<UgyldigModelspesifikasjon, _, _> {
                assertThat(it.manglendeType).isEqualTo("UkjentValgType")
            }
        assertThat(hentBrev(brev.info.id)).isSuccess { assertThat(it.info.status).isEqualTo(Dto.BrevStatus.KLADD) }
    }

    @Test
    suspend fun `kan ikke markere brev reservert av annen som klar til sending`() {
        val brev = opprettBrev(reserverForRedigering = true).resultOrFail()

        assertThat(veksleKlarStatus(brev, true, principal = saksbehandler2Principal))
            .isFailure<BrevreservasjonPolicy.ReservertAvAnnen, _, _>()
    }

    @Test
    suspend fun `kan ikke sette arkivert brev tilbake til kladd`() {
        val brev = opprettBrev().resultOrFail()
        arkiverBrev(brev).resultOrFail()

        assertThat(veksleKlarStatus(brev, false))
            .isFailure<RedigerBrevPolicy.KanIkkeRedigere.ArkivertBrev, _, _>()
    }

    @Test
    suspend fun `beholder ikke reservasjon`() {
        val brev = opprettBrev().resultOrFail()

        assertThat(veksleKlarStatus(brev, klar = true)).isSuccess {
            assertThat(it.redigeresAv).isNotEqualTo(saksbehandler1Principal.navIdent)
        }
    }
}