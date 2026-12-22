@file:OptIn(InternKonstruktoer::class, MarkupModelApi::class)

package no.nav.pensjon.brev.skribenten.brevredigering.application

import no.nav.pensjon.brev.skribenten.FeatureToggleService
import no.nav.pensjon.brev.skribenten.UnleashToggle

import io.ktor.http.*
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import no.nav.brev.InternKonstruktoer
import no.nav.brev.brevbaker.markup.Markup
import no.nav.brev.brevbaker.markup.MarkupModel
import no.nav.brev.brevbaker.markup.MarkupModelApi
import no.nav.brev.brevbaker.markup.LetterMarkup as MarkupV2
import no.nav.brev.brevbaker.markup.outline.Block as BlockV2
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2
import no.nav.pensjon.brev.skribenten.letter.v2.MarkupV2 as MarkupV2Dsl
import no.nav.pensjon.brev.skribenten.letter.v2.letter as letterV2
import no.nav.brev.brevbaker.StableHashCode
import no.nav.pensjon.brev.api.model.*
import no.nav.pensjon.brev.api.model.maler.*
import no.nav.pensjon.brev.skribenten.*
import no.nav.pensjon.brev.skribenten.auth.*
import no.nav.pensjon.brev.skribenten.brevbaker.RenderService
import no.nav.pensjon.brev.skribenten.foerstesidegenerator.FoerstesidegeneratorClient
import no.nav.pensjon.brev.skribenten.foerstesidegenerator.FoerstesidegeneratorClient.GenererFoerstesideResponse
import no.nav.pensjon.brev.skribenten.foerstesidegenerator.FoerstesidegeneratorClient.Loepenummer
import no.nav.pensjon.brev.skribenten.foerstesidegenerator.FoerstesidegeneratorSettings
import no.nav.pensjon.brev.skribenten.brevredigering.application.attestering.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.livssyklus.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.oppslag.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.p1.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.pdf.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.redigering.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.reservasjon.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.tilgang.*
import no.nav.pensjon.brev.skribenten.brevredigering.application.vedlegg.*
import no.nav.pensjon.brev.skribenten.brevredigering.domain.*
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.db.Transactional
import no.nav.pensjon.brev.skribenten.kryptering.KrypteringService
import no.nav.pensjon.brev.skribenten.fagsystem.*
import no.nav.pensjon.brev.skribenten.fagsystem.domain.Tema
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.BrevdataResponse
import no.nav.pensjon.brev.skribenten.letter.*
import no.nav.pensjon.brev.skribenten.model.*
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgVerdi
import no.nav.pensjon.brev.skribenten.services.*
import no.nav.pensjon.brev.skribenten.vedlegg.PDFVedleggAppender
import no.nav.pensjon.brevbaker.api.model.*
import no.nav.pensjon.brevbaker.api.model.BrevbakerFelles.*
import no.nav.pensjon.brevbaker.api.model.BrevbakerFelles.NavEnhet
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Foedselsnummer
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Pid
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.Telefonnummer
import no.nav.pensjon.brevbaker.api.model.BrevbakerType.VedleggId
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.BlockImpl.ParagraphImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.ParagraphContentImpl.TextImpl.LiteralImpl
import no.nav.pensjon.brevbaker.api.model.LetterMarkupImpl.SignaturImpl
import no.nav.pensjon.brevbaker.api.model.LetterMetadata
import org.apache.pdfbox.pdmodel.PDDocument
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.*
import org.opentest4j.AssertionFailedError
import java.time.LocalDate

/**
 * Har valgt å gjøre det på denne måten underveis for å understøtte steg-for-steg refaktorering med blanding mellom ny og gammel stil.
 * Felles fixtures tror jeg kommer til å være nyttig uansett, så det er spesielt service-mocks jeg ikke er sikker på.
 * Jeg er også usikker på om sluttresultatet tester helt ned mot database eller ei.
 */
abstract class BrevredigeringHandlerTestBase {

    @BeforeAll
    fun startDbOnce() {
        SharedPostgres.subscribeAndEnsureDatabaseInitialized(this)
    }

    @AfterAll
    fun kansellerDbAvhengighet() {
        SharedPostgres.cancelSubscription(this)
    }

    @BeforeEach
    fun clearMocks() {
        brevbakerService.renderMarkupKall.clear()
        brevbakerService.renderPdfV2Kall.clear()
        brevbakerService.renderPdfV2VedleggKall.clear()
        brevbakerService.renderMarkupStableHashCode = StableHashCode(123)
        brevbakerService.letterDataUsageResultat = emptySet()
        brevbakerService.sjekkSaksbehandlervalgVedRendring = null
        brevbakerService.modelSpecificationResultat = TemplateModelSpecification(types = emptyMap(), letterModelTypeName = null)
        brevbakerService.renderMarkupV2Resultat = { notYetStubbed("Mangler renderMarkupV2 stub") }
        brevbakerService.renderMarkupResultat = {
            letter.medSignatur(
                saksbehandler = it.signerendeSaksbehandlere?.saksbehandler,
                attestant = it.signerendeSaksbehandlere?.attesterendeSaksbehandler
            ).medAnnenMottakerNavn(it.annenMottakerNavn)
        }

        brevbakerService.redigerbareMaler[Testbrevkoder.INFORMASJONSBREV] = informasjonsbrev
        brevbakerService.redigerbareMaler[Testbrevkoder.VEDTAKSBREV] = vedtaksbrev
        brevbakerService.redigerbareMaler[Testbrevkoder.VARSELBREV] = varselbrevIVedtakskontekst
        brevbakerService.alltidValgbareVedleggResultat = emptySet()
        brevbakerService.redigerbareVedlegg = RedigerbareVedlegg.V1(emptyMap())
        brevbakerService.renderRedigerbartVedleggKall.clear()
        brevbakerService.harRedigerbareVedleggResultat = null
        stagePdf(stagetPDF)

        penService.pesysBrevdata = brevdataResponseData
        penService.sendBrevResponse = bestillBrevresponse
        penService.sendBrevException = null
        pdlService.brukerContext = null
    }


    protected val navAnsattService = FakeNavansattService(
        harTilgangTilEnhet = mapOf(
            Pair(saksbehandler1Principal.navIdent, PRINCIPAL_NAVENHET_ID) to true,
            Pair(saksbehandler2Principal.navIdent, PRINCIPAL_NAVENHET_ID) to true,
            Pair(attestant1Principal.navIdent, PRINCIPAL_NAVENHET_ID) to true,
            Pair(attestant2Principal.navIdent, PRINCIPAL_NAVENHET_ID) to true,
        ),
        navansatte = mapOf(
            saksbehandler1Principal.navIdent to saksbehandler1Principal.fullName,
            saksbehandler2Principal.navIdent to saksbehandler2Principal.fullName,
            attestant1Principal.navIdent to attestant1Principal.fullName,
            attestant2Principal.navIdent to attestant2Principal.fullName,
        )
    )

    protected val brevbakerService = BrevredigeringFakeBrevbakerService()
    protected val penService = FakePenClient()
    protected val pdlService = FakePDLService()
    protected val samhandlerService = FakeSamhandlerService(
        navn = mapOf(TssId("samhandler1") to "Sam Handler AS", SAMHANDLER_TSS_ID to "Advokat Handler AS"),
        typer = mapOf(SAMHANDLER_TSS_ID to SAMHANDLER_TYPE),
        idTyper = mapOf(SAMHANDLER_TSS_ID to "ORG"),
        offentligIder = mapOf(SAMHANDLER_TSS_ID to SAMHANDLER_ORGNR),
    )
    protected val brevmalService = BrevmalService(brevbakerService, penService, FakeBrevmetadataService())
    protected val brevdataService = BrevdataService(penService, samhandlerService)
    protected val brevService = BrevService(penService, LegacyBrevServiceStub())
    protected val redigerBrevPolicy = RedigerBrevPolicy()
    protected val brevreservasjonPolicy = BrevreservasjonPolicy()
    protected val attesterBrevPolicy = AttesterBrevPolicy()
    protected val tekstvalgPolicy = TekstvalgPolicy(brevmalService, brevdataService)
    protected val ferdigRedigertPolicy = FerdigRedigertPolicy(tekstvalgPolicy)
    protected val sendBrevPolicy = SendBrevPolicy(ferdigRedigertPolicy)
    protected val opprettBrevPolicy = OpprettBrevPolicy(brevmalService, navAnsattService)
    protected val slettBrevPolicy = SlettBrevPolicy(pdlService)
    protected val transactional by lazy { Transactional(SharedPostgres.database) }
    protected val brevtilgang by lazy {
        Brevtilgang(
            redigerBrevPolicy = redigerBrevPolicy,
            attesterBrevPolicy = attesterBrevPolicy,
            sendBrevPolicy = sendBrevPolicy,
            brevreservasjonPolicy = brevreservasjonPolicy,
            transactional = transactional,
        )
    }
    protected val reserverBrevHandler by lazy { ReserverBrevHandler(brevtilgang) }

    protected var brukEnhetsregisteret = false
    protected var enhetsoppslag: (OrgNr, Boolean) -> Registerenhet? = { _, _ -> error("Uventet enhetsoppslag") }
    private val verifiserOrganisasjonsmottaker = VerifiserOrganisasjonsmottaker(
        enhetsregister = object : EnhetsregisterClient {
            override suspend fun soek(navn: String): EnhetssoekResultat = error("Uventet navnesøk")
            override suspend fun hent(orgnr: OrgNr, oppdater: Boolean): Registerenhet? = enhetsoppslag(orgnr, oppdater)
        },
        toggles = object : FeatureToggleService {
            override suspend fun isEnabled(toggle: UnleashToggle) =
                toggle == Features.brukEnhetsregisteret && brukEnhetsregisteret

            override fun close() {}
        },
    )
    protected val endreMottaker by lazy { EndreMottakerHandler(brevtilgang, brevdataService, verifiserOrganisasjonsmottaker) }
    protected val endreDistribusjonstype by lazy { EndreDistribusjonstypeHandler(brevtilgang) }
    protected val leggVedFoersteside by lazy { LeggVedFoerstesideHandler(brevtilgang) }
    protected val veksleKlarStatus by lazy { VeksleKlarStatusHandler(brevtilgang, ferdigRedigertPolicy) }
    protected val kontrollerTekstvalg by lazy { KontrollerTekstvalgHandler(brevtilgang, tekstvalgPolicy) }
    protected val hentBrevAttestering by lazy { HentBrevAttesteringHandler(brevtilgang, brevmalService, brevdataService, navAnsattService) }
    protected val hentBrevInfoHandler by lazy { HentBrevInfoHandler(brevtilgang) }
    protected val hentBrevForSakHandler by lazy { HentBrevForSakHandler(transactional, brevreservasjonPolicy) }
    protected val hentBrevForAlleSakerHandler by lazy { HentBrevForAlleSakerHandler(transactional, brevreservasjonPolicy) }
    protected val hentBrev by lazy { HentBrevHandler(brevtilgang, brevmalService, brevdataService) }
    protected val attesterBrev by lazy { AttesterBrevHandler(brevtilgang, ferdigRedigertPolicy, brevmalService, brevdataService, navAnsattService) }
    protected val lagreAttestertBrev by lazy { LagreAttestertBrevHandler(brevtilgang, brevmalService, brevdataService) }
    protected val oppdaterBrev by lazy { OppdaterBrevHandler(brevtilgang, brevmalService, brevdataService) }
    protected val opprettBrev by lazy {
        OpprettBrevHandler(
            transactional = transactional,
            opprettBrevPolicy = opprettBrevPolicy,
            brevreservasjonPolicy = brevreservasjonPolicy,
            brevmalService = brevmalService,
            brevdataService = brevdataService,
            navansattService = navAnsattService,
            verifiserOrganisasjonsmottaker = verifiserOrganisasjonsmottaker,
        )
    }
    protected val tilbakestillBrev by lazy { TilbakestillBrevHandler(brevtilgang, brevmalService, brevdataService) }
    protected val endreValgteVedlegg by lazy { EndreValgteVedleggHandler(brevtilgang) }
    protected val redigerbareVedleggService by lazy { RedigerbareVedleggService(brevmalService, brevdataService) }
    protected val endreRedigertVedlegg by lazy { EndreRedigertVedleggHandler(brevtilgang, redigerbareVedleggService) }
    protected val tilbakestillRedigertVedlegg by lazy { TilbakestillRedigertVedleggHandler(brevtilgang, redigerbareVedleggService) }
    protected val hentRedigertVedlegg by lazy { HentRedigertVedleggHandler(brevtilgang, redigerbareVedleggService) }
    protected val hentRedigerbareVedlegg by lazy { HentRedigerbareVedleggHandler(brevtilgang, redigerbareVedleggService) }
    protected val hentRedigertVedleggAttestering by lazy { HentRedigertVedleggAttesteringHandler(brevtilgang, redigerbareVedleggService) }
    protected val hentRedigerbareVedleggAttestering by lazy { HentRedigerbareVedleggAttesteringHandler(brevtilgang, redigerbareVedleggService) }
    protected val lagreAttestertVedlegg by lazy { LagreAttestertVedleggHandler(brevtilgang, redigerbareVedleggService) }
    protected val brevPdfService by lazy {
        BrevPdfService(
            brevdataService = brevdataService,
            renderService = RenderService(brevbakerService),
            brevmalService = brevmalService,
            hentP1DataHandler = HentP1DataHandler(brevtilgang, PenClientStub()),
            genererFoerstesideHandler = GenererFoerstesideHandler(
                brevtilgang,
                FoerstesidegeneratorClient(
                    config = object : FoerstesidegeneratorSettings {
                        override val foerstesidegenerator = OboClientConfig(url = "http://localhost", scope = "test")
                    },
                    authService = FakeAuthService,
                    clientEngine = mockEngine(GenererFoerstesideResponse(foersteside = "førsteside".encodeToByteArray(), loepenummer = Loepenummer("123456789"))),
                ),
            ),
            pdfVedleggAppender = object : PDFVedleggAppender {
                override fun leggPaaVedlegg(pdfCompilationOutput: ByteArray, vedlegg: List<() -> PDDocument>) = pdfCompilationOutput
                override fun leggPaaFoersteside(brev: ByteArray, foersteside: ByteArray) = brev + foersteside
            },
        )
    }
    protected val hentEllerOpprettPdf by lazy { HentEllerOpprettPdfHandler(brevtilgang, brevPdfService) }
    protected val hentEllerOpprettAttesteringPdf by lazy { HentEllerOpprettAttesteringPdfHandler(brevtilgang, brevPdfService) }
    protected val metrikkRegistry = SimpleMeterRegistry()
    protected val metrikkScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    protected val sendtBrevMetrikker by lazy { SendtBrevMetrikker(samhandlerService, metrikkRegistry, metrikkScope) }
    protected val sendBrevHandler by lazy { SendBrevHandler(brevtilgang, brevService, brevmalService, sendtBrevMetrikker, samhandlerService) }
    protected val slettBrevHandler by lazy { SlettBrevHandler(brevtilgang, slettBrevPolicy) }

    companion object Fixtures {
        init {
            KrypteringService.init("ZBn9yGLDluLZVVGXKZxvnPun3kPQ2ccF")
            Features.override(UnleashToggle("må sørge for at det finnes en FeatureToggleService"), false)
            Features.override(Features.kunFlettVedUendretMal, true)
            initADGroups()
        }

        val PRINCIPAL_NAVENHET_ID = EnhetId("1234")
        val SAMHANDLER_TSS_ID = TssId("80000123456")
        const val SAMHANDLER_TYPE = "ADVO"
        const val SAMHANDLER_ORGNR = "987654321"
        val saksbehandler1Principal = MockPrincipal(NavIdent("Agent Smith"), "Hugo Weaving", setOf(ADGroups.pensjonSaksbehandler))
        val saksbehandler2Principal = MockPrincipal(NavIdent("Morpheus"), "Laurence Fishburne", setOf(ADGroups.pensjonSaksbehandler))
        val attestant1Principal = MockPrincipal(NavIdent("Key Maker"), "Randall Kim", mutableSetOf(ADGroups.pensjonSaksbehandler, ADGroups.attestant))
        val attestant2Principal = MockPrincipal(NavIdent("The Oracle"), "Gloria Foster", mutableSetOf(ADGroups.pensjonSaksbehandler, ADGroups.attestant))

        val sak1 = Pen.SakSelection(
            saksId = SaksId(1234L),
            foedselsdato = LocalDate.now().minusYears(42),
            navn = Pen.SakSelection.Navn("a", "b", "c"),
            sakType = Sakstype("ALDER"),
            pid = Pid("12345678910"),
            behandlingsnumre = listOf(),
            tema = Tema("tema1"),
        )

        val fagsak1 = Fagsak(
            saksId = sak1.saksId,
            foedselsdato = sak1.foedselsdato,
            navn = Fagsak.Navn(sak1.navn.fornavn, sak1.navn.mellomnavn, sak1.navn.etternavn),
            sakType = sak1.sakType,
            pid = sak1.pid,
            behandlingsnumre = sak1.behandlingsnumre,
            tema = sak1.tema,
        )

        val letter = letter(ParagraphImpl(1, true, listOf(LiteralImpl(1, "red pill"))))
            .medSignatur(saksbehandler = saksbehandler1Principal.fullName, attestant = null)

        val informasjonsbrev = TemplateDescription.Redigerbar(
            name = Testbrevkoder.INFORMASJONSBREV.kode(),
            letterDataClass = "template letter data class",
            languages = listOf(LanguageCode.ENGLISH),
            metadata = LetterMetadata(
                displayTitle = "Et informasjonsbrev",
                distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
                brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
            ),
            kategori = TemplateDescription.Redigerbar.Brevkategori("INFORMASJONSBREV"),
            brevkontekst = TemplateDescription.Brevkontekst.ALLE,
            sakstyper = setOf(TemplateDescription.Redigerbar.Sakstype("S1"), TemplateDescription.Redigerbar.Sakstype("S2")),
        )

        val vedtaksbrev = TemplateDescription.Redigerbar(
            name = Testbrevkoder.VEDTAKSBREV.kode(),
            letterDataClass = "template letter data class",
            languages = listOf(LanguageCode.ENGLISH),
            metadata = LetterMetadata(
                displayTitle = "Et vedtaksbrev",
                distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
                brevtype = LetterMetadata.Brevtype.VEDTAKSBREV,
            ),
            kategori = TemplateDescription.Redigerbar.Brevkategori("UFOEREPENSJON"),
            brevkontekst = TemplateDescription.Brevkontekst.VEDTAK,
            sakstyper = setOf(TemplateDescription.Redigerbar.Sakstype("S1"), TemplateDescription.Redigerbar.Sakstype("S2"))
        )

        private val varselbrevIVedtakskontekst = TemplateDescription.Redigerbar(
            name = Testbrevkoder.VARSELBREV.kode(),
            letterDataClass = "template letter data class",
            languages = listOf(LanguageCode.ENGLISH),
            metadata = LetterMetadata(
                displayTitle = "Et varselbrev",
                distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
                brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV,
            ),
            kategori = TemplateDescription.Redigerbar.Brevkategori("VARSEL"),
            brevkontekst = TemplateDescription.Brevkontekst.VEDTAK,
            sakstyper = setOf(TemplateDescription.Redigerbar.Sakstype("S1"), TemplateDescription.Redigerbar.Sakstype("S2")),
        )

        val stagetPDF = "nesten en pdf".encodeToByteArray()

        val brevdataResponseData = BrevdataResponse.Data(
            felles = BrevbakerFelles(
                dokumentDato = LocalDate.now(),
                saksnummer = sak1.saksId.toString(),
                avsenderEnhet = NavEnhet(
                    nettside = "nav.no",
                    navn = "Nav Familie- og pensjonsytelser Porsgrunn",
                    telefonnummer = Telefonnummer("55553334"),
                ),
                bruker = Bruker(
                    fornavn = "Test",
                    mellomnavn = "\"bruker\"",
                    etternavn = "Testerson",
                    foedselsnummer = Foedselsnummer("01019878910"),
                ),
                signerendeSaksbehandlere = SignerendeSaksbehandlere(
                    saksbehandler = "Ole Saksbehandler",
                    attesterendeSaksbehandler = "Per Attesterende"
                ),
                annenMottakerNavn = null,
            ),
            brevdata = Api.GeneriskBrevdata()
        )

        val bestillBrevresponse = Pen.BestillBrevResponse(JournalpostId(123), null)

        fun LetterMarkupImpl.medSignatur(saksbehandler: String?, attestant: String?) =
            copy(
                signatur = (signatur as SignaturImpl).copy(
                    saksbehandlerNavn = saksbehandler,
                    attesterendeSaksbehandlerNavn = attestant
                )
            )

        fun LetterMarkupImpl.medAnnenMottakerNavn(navn: String?) =
            copy(
                sakspart = (sakspart as LetterMarkupImpl.SakspartImpl).copy(
                    annenMottakerNavn = navn,
                )
            )

        class ResultFailure(error: BrevredigeringError) :
            AssertionFailedError(null, Outcome.Success::class.java, error::class.java)

        fun <T> Outcome<T, BrevredigeringError>?.resultOrFail(): T = when (this) {
            is Outcome.Success -> value
            is Outcome.Failure -> throw ResultFailure(error)
            null -> throw AssertionError("Resultat var null")
        }
    }

    protected suspend fun opprettBrev(
        principal: UserPrincipal = saksbehandler1Principal,
        reserverForRedigering: Boolean = false,
        mottaker: Mottakervalg? = null,
        saksbehandlerValg: SaksbehandlervalgMap = SaksbehandlervalgMap().apply {
            put(
                "valg",
                SaksbehandlervalgVerdi.Boolean(true)
            )
        },
        brevkode: RedigerbarBrevkode = Testbrevkoder.INFORMASJONSBREV,
        vedtaksId: VedtaksId? = null,
        sak: Pen.SakSelection = sak1,
        avsenderEnhetsId: EnhetId = PRINCIPAL_NAVENHET_ID,
        statiskFagsystemBrevdata: StatiskFagsystemBrevdata? = null,
        markupVersjon: MarkupVersjon = MarkupVersjon.V1,
    ): Outcome<Dto.Brevredigering, BrevredigeringError> = withPrincipal(principal) {
        opprettBrev.invoke(
            OpprettBrevHandler.Request(
                saksId = sak.saksId,
                vedtaksId = vedtaksId,
                brevkode = brevkode,
                spraak = LanguageCode.ENGLISH,
                avsenderEnhetsId = avsenderEnhetsId,
                saksbehandlerValg = saksbehandlerValg,
                reserverForRedigering = reserverForRedigering,
                mottaker = mottaker,
                statiskFagsystemBrevdata = statiskFagsystemBrevdata,
                markupVersjon = markupVersjon,
            )
        )
    }

    protected suspend fun oppdaterBrev(
        brevId: BrevId,
        nyeSaksbehandlerValg: SaksbehandlervalgMap? = null,
        nyttRedigertbrev: Edit.Letter? = null,
        frigiReservasjon: Boolean = false,
        principal: UserPrincipal = saksbehandler1Principal,
        saksId: SaksId = sak1.saksId,
    ): Outcome<Dto.Brevredigering, BrevredigeringError>? =
        oppdaterVersjonertBrev(brevId, nyeSaksbehandlerValg, nyttRedigertbrev?.let { VersjonertBrev.V1(it) }, frigiReservasjon, principal, saksId)

    protected suspend fun oppdaterBrevV2(
        brevId: BrevId,
        nyttRedigertbrev: EditV2.Letter,
        principal: UserPrincipal = saksbehandler1Principal,
    ): Outcome<Dto.Brevredigering, BrevredigeringError>? =
        oppdaterVersjonertBrev(brevId, null, VersjonertBrev.V2(nyttRedigertbrev), false, principal, sak1.saksId)

    private suspend fun oppdaterVersjonertBrev(
        brevId: BrevId,
        nyeSaksbehandlerValg: SaksbehandlervalgMap?,
        nyttRedigertbrev: VersjonertBrev?,
        frigiReservasjon: Boolean,
        principal: UserPrincipal,
        saksId: SaksId,
    ): Outcome<Dto.Brevredigering, BrevredigeringError>? = withPrincipal(principal) {
        oppdaterBrev.invoke(
            OppdaterBrevHandler.Request(
                brevId = brevId,
                saksId = saksId,
                nyeSaksbehandlerValg = nyeSaksbehandlerValg,
                nyttRedigertbrev = nyttRedigertbrev,
                frigiReservasjon = frigiReservasjon
            )
        )
    }

    protected fun stageMarkupV2(vararg blocks: BlockV2 = arrayOf(MarkupV2Dsl.paragraph(1, MarkupV2Dsl.literal(1, "red pill")))) {
        brevbakerService.renderMarkupV2Resultat = { felles ->
            letterV2(
                *blocks,
                signatur = MarkupV2Dsl.signatur(
                    saksbehandlerNavn = felles.signerendeSaksbehandlere?.saksbehandler,
                    attesterendeSaksbehandlerNavn = felles.signerendeSaksbehandlere?.attesterendeSaksbehandler,
                ),
            )
        }
    }

    protected suspend fun hentBrev(
        brevId: BrevId,
        reserverForRedigering: Boolean = false,
        principal: UserPrincipal = saksbehandler1Principal,
        saksId: SaksId = sak1.saksId,
    ): Outcome<Dto.Brevredigering, BrevredigeringError>? = withPrincipal(principal) {
        hentBrev(
            HentBrevHandler.Request(
                brevId = brevId,
                saksId = saksId,
                reserverForRedigering = reserverForRedigering,
            )
        )
    }

    protected suspend fun hentBrevInfo(brevId: BrevId): Outcome<Dto.BrevInfo, Nothing>? =
        hentBrevInfoHandler(HentBrevInfoHandler.Request(brevId))

    protected suspend fun hentBrevForSak(saksId: SaksId): Outcome<List<Dto.BrevInfo>, Nothing>? =
        hentBrevForSakHandler(HentBrevForSakHandler.Request(saksId))

    protected suspend fun hentBrevForAlleSaker(saksIder: Set<SaksId>): Outcome<List<Dto.BrevInfo>, Nothing>? =
        hentBrevForAlleSakerHandler(HentBrevForAlleSakerHandler.Request(saksIder))

    protected suspend fun slettBrev(
        brev: Dto.Brevredigering,
        principal: UserPrincipal = saksbehandler1Principal,
    ): Outcome<Unit, BrevredigeringError>? = slettBrev(brev.info.id, principal)

    protected suspend fun slettBrev(
        brevId: BrevId,
        principal: UserPrincipal = saksbehandler1Principal,
        saksId: SaksId = sak1.saksId,
    ): Outcome<Unit, BrevredigeringError>? = withPrincipal(principal) {
        slettBrevHandler(
            SlettBrevHandler.Request(
                brevId = brevId,
                saksId = saksId,
                pid = if (saksId == sak1.saksId) sak1.pid else error("Ukjent saksId i test: $saksId"),
                behandlingsnumre = if (saksId == sak1.saksId) sak1.behandlingsnumre else error("Ukjent saksId i test: $saksId")
            )
        )
    }

    protected suspend fun attester(
        brev: Dto.Brevredigering,
        attestant: UserPrincipal = attestant1Principal,
        frigiReservasjon: Boolean = false,
        nyttRedigertbrev: VersjonertBrev? = null,
        saksId: SaksId = sak1.saksId,
    ) = withPrincipal(attestant) {
        attesterBrev(
            AttesterBrevHandler.Request(
                brevId = brev.info.id,
                saksId = saksId,
                frigiReservasjon = frigiReservasjon,
                nyttRedigertbrev = nyttRedigertbrev,
            )
        )
    }

    protected suspend fun lagreAttestertBrev(
        brev: Dto.Brevredigering,
        nyttRedigertbrev: VersjonertBrev,
        attestant: UserPrincipal = attestant1Principal,
        frigiReservasjon: Boolean = false,
        saksId: SaksId = sak1.saksId,
    ) = withPrincipal(attestant) {
        lagreAttestertBrev(
            LagreAttestertBrevHandler.Request(
                brevId = brev.info.id,
                saksId = saksId,
                nyttRedigertbrev = nyttRedigertbrev,
                frigiReservasjon = frigiReservasjon,
            )
        )
    }

    protected suspend fun veksleKlarStatus(
        brev: Dto.Brevredigering,
        klar: Boolean,
        principal: UserPrincipal = saksbehandler1Principal,
        saksId: SaksId = sak1.saksId,
    ): Outcome<Dto.BrevInfo, BrevredigeringError>? = withPrincipal(principal) {
        veksleKlarStatus(
            VeksleKlarStatusHandler.Request(
                brevId = brev.info.id,
                saksId = saksId,
                klar = klar
            )
        )
    }

    protected suspend fun arkiverBrev(
        brev: Dto.Brevredigering,
        principal: UserPrincipal = saksbehandler1Principal,
    ): Outcome<Dto.SendBrevResult, BrevredigeringError>? = withPrincipal(principal) {
        assertThat(hentEllerOpprettPdf(brev, principal = principal)).isSuccess()
        assertThat(veksleKlarStatus(brev, true, principal = principal)).isSuccess()

        penService.sendBrevResponse = Pen.BestillBrevResponse(
            bestillBrevresponse.journalpostId,
            Pen.BestillBrevResponse.Error(null, "Distribuering feilet", null)
        )
        val result = sendBrev(brev, saksbehandler1Principal)
        penService.sendBrevResponse = bestillBrevresponse

        result
    }

    protected suspend fun hentEllerOpprettPdf(
        brev: Dto.Brevredigering,
        principal: UserPrincipal = saksbehandler1Principal,
        handler: HentEllerOpprettPdfHandler = hentEllerOpprettPdf,
        saksId: SaksId = sak1.saksId,
    ): Outcome<Dto.HentDocumentResult, BrevredigeringError>? =
        withPrincipal(principal) {
            handler(HentEllerOpprettPdfHandler.Request(brevId = brev.info.id, saksId = saksId, fagsak = fagsak1))
        }

    protected fun stagEndretMal() {
        brevbakerService.renderMarkupResultat = {
            letter(ParagraphImpl(1, true, listOf(LiteralImpl(1, "blue pill"))))
                .let { endret ->
                    endret.copy(
                        sakspart = (endret.sakspart as LetterMarkupImpl.SakspartImpl).copy(gjelderNavn = "Nytt Navn"),
                        signatur = (endret.signatur as SignaturImpl).copy(
                            hilsenTekst = "Ny hilsen",
                            navAvsenderEnhet = "Ny avsenderenhet",
                            saksbehandlerNavn = "Endret Saksbehandler",
                            attesterendeSaksbehandlerNavn = "Endret Attestant",
                        ),
                    )
                }
        }
        brevbakerService.renderMarkupV2Resultat = {
            letterV2(
                MarkupV2Dsl.paragraph(1, MarkupV2Dsl.literal(1, "blue pill")),
                saksinformasjon = MarkupV2Dsl.saksinformasjon(gjelderNavn = "Nytt Navn"),
                signatur = MarkupV2Dsl.signatur(
                    saksbehandlerNavn = "Endret Saksbehandler",
                    attesterendeSaksbehandlerNavn = "Endret Attestant",
                    navAvsenderEnhet = "Ny avsenderenhet",
                ),
            )
        }
    }

    protected fun rendretVedOpprettelse(versjon: MarkupVersjon): VersjonertBrev = when (versjon) {
        MarkupVersjon.V1 -> VersjonertBrev.V1(letter.toEdit())
        MarkupVersjon.V2 -> VersjonertBrev.V2(
            EditV2.Letter.from(
                letterV2(
                    MarkupV2Dsl.paragraph(1, MarkupV2Dsl.literal(1, "red pill")),
                    signatur = MarkupV2Dsl.signatur(saksbehandlerNavn = saksbehandler1Principal.fullName),
                )
            )
        )
    }

    protected suspend fun hentEllerOpprettAttesteringPdf(
        brev: Dto.Brevredigering,
        principal: UserPrincipal = attestant1Principal,
        saksId: SaksId = sak1.saksId,
    ): Outcome<Dto.HentDocumentResult, BrevredigeringError>? =
        withPrincipal(principal) {
            hentEllerOpprettAttesteringPdf(
                HentEllerOpprettAttesteringPdfHandler.Request(brevId = brev.info.id, saksId = saksId, fagsak = fagsak1)
            )
        }

    protected suspend fun endreDistribusjonstype(
        brevId: BrevId,
        nyDistribusjonstype: Distribusjon,
        principal: UserPrincipal = saksbehandler1Principal,
        saksId: SaksId = sak1.saksId,
    ): Outcome<Dto.BrevInfo, BrevredigeringError>? = withPrincipal(principal) {
        endreDistribusjonstype(
            EndreDistribusjonstypeHandler.Request(
                brevId = brevId,
                saksId = saksId,
                type = nyDistribusjonstype,
            )
        )
    }

    protected suspend fun leggVedFoersteside(
        brevId: BrevId,
        leggVedFoersteside: Boolean,
        principal: UserPrincipal = saksbehandler1Principal,
        saksId: SaksId = sak1.saksId,
    ): Outcome<Dto.BrevInfo, BrevredigeringError>? = withPrincipal(principal) {
        leggVedFoersteside(LeggVedFoerstesideHandler.Request(brevId = brevId, saksId = saksId, leggVedFoersteside = leggVedFoersteside))
    }

    protected suspend fun sendBrev(
        brev: Dto.Brevredigering,
        principal: UserPrincipal = saksbehandler1Principal,
        dokumentrevisjon: Dto.Dokumentrevisjon? = null,
    ): Outcome<Dto.SendBrevResult, BrevredigeringError>? =
        withPrincipal(principal) {
            sendBrevHandler(SendBrevHandler.Request(brevId = brev.info.id, saksId = sak1.saksId, dokumentrevisjon = dokumentrevisjon))
        }

    /** Malen har tekstvalget "kake", som bare brukes i brevet når [brukt] er true. */
    protected fun stageTekstvalgKake(brukt: Boolean) {
        brevbakerService.modelSpecificationResultat = TemplateModelSpecification(
            types = mapOf(
                "BrevData" to mapOf("saksbehandlerValg" to TemplateModelSpecification.FieldType.Object(false, "Valg")),
                "Valg" to mapOf(
                    "kake" to TemplateModelSpecification.FieldType.Enum(
                        nullable = true,
                        values = listOf(TemplateModelSpecification.FieldType.EnumEntry("OSTEKAKE")),
                        displayText = "Velg kake",
                    ),
                ),
            ),
            letterModelTypeName = "BrevData",
        )
        brevbakerService.letterDataUsageResultat =
            if (brukt) setOf(LetterMarkupWithDataUsageImpl.PropertyImpl("Valg", "kake")) else emptySet()
    }

    protected fun stagePdf(pdf: ByteArray) {
        brevbakerService.renderPdfResultat = LetterResponse(
            file = pdf,
            contentType = ContentType.Application.Pdf.toString(),
            letterMetadata = LetterMetadata(
                displayTitle = "En fin tittel",
                distribusjonstype = LetterMetadata.Distribusjonstype.VIKTIG,
                brevtype = LetterMetadata.Brevtype.INFORMASJONSBREV
            )
        )
    }

    sealed interface RedigerbareVedlegg {
        val titler: List<RedigerbareVedleggTitler.Vedlegg>

        data class V1(val vedlegg: Map<VedleggId, LetterMarkup.Attachment>) : RedigerbareVedlegg {
            override val titler get() = vedlegg.map { (id, vedlegg) -> RedigerbareVedleggTitler.Vedlegg(id, vedlegg.title.joinToString("") { it.text }) }
        }

        data class V2(val vedlegg: Map<VedleggId, no.nav.brev.brevbaker.markup.Attachment>) : RedigerbareVedlegg {
            override val titler get() = vedlegg.map { (id, vedlegg) -> RedigerbareVedleggTitler.Vedlegg(id, vedlegg.title1.joinToString("") { it.text }) }
        }
    }

    protected class BrevredigeringFakeBrevbakerService : FakeBrevbakerService() {
        lateinit var renderMarkupResultat: suspend ((f: BrevbakerFelles) -> LetterMarkup)
        var renderMarkupStableHashCode = StableHashCode(123)
        lateinit var renderMarkupV2Resultat: suspend ((f: BrevbakerFelles) -> MarkupV2)
        lateinit var renderPdfResultat: LetterResponse
        var modelSpecificationResultat: TemplateModelSpecification? = null
        var letterDataUsageResultat: Set<LetterMarkupWithDataUsage.Property> = emptySet()
        var sjekkSaksbehandlervalgVedRendring: ((SaksbehandlervalgIDSL) -> Unit)? = null
        var alltidValgbareVedleggResultat: Set<AlltidValgbartVedleggBrevkode> = emptySet()
        var alltidValgbareVedleggHook: (() -> Unit)? = null
        override var redigerbareMaler: MutableMap<RedigerbarBrevkode, TemplateDescription.Redigerbar> = mutableMapOf()
        val renderMarkupKall = mutableListOf<Pair<Brevkode.Redigerbart, LanguageCode>>()
        val renderPdfKall = mutableListOf<LetterMarkup>()
        val renderPdfV2Kall = mutableListOf<MarkupV2>()
        val renderPdfV2VedleggKall = mutableListOf<Map<VedleggId, no.nav.brev.brevbaker.markup.Attachment>>()
        val renderPdfRedigerteVedleggKall = mutableListOf<Map<VedleggId, LetterMarkup.Attachment>>()
        var redigerbareVedlegg: RedigerbareVedlegg = RedigerbareVedlegg.V1(emptyMap())
        val renderRedigerbartVedleggKall = mutableListOf<VedleggId>()
        var harRedigerbareVedleggResultat: Boolean? = null

        override suspend fun renderMarkup(
            brevkode: Brevkode.Redigerbart,
            spraak: LanguageCode,
            felles: BrevbakerFelles,
            fagsystemBrevdata: FagsystemBrevdata,
            saksbehandlervalg: SaksbehandlervalgIDSL,
        ): LetterMarkupWithDataUsage =
            renderMarkupResultat(felles)
                .also {
                    renderMarkupKall.add(Pair(brevkode, spraak))
                    sjekkSaksbehandlervalgVedRendring?.invoke(saksbehandlervalg)
                }
                .let { LetterMarkupWithDataUsageImpl(
                    markup = it,
                    letterDataUsage = letterDataUsageResultat,
                    brevtype = if (brevkode == Testbrevkoder.VEDTAKSBREV) LetterMetadata.Brevtype.VEDTAKSBREV else LetterMetadata.Brevtype.INFORMASJONSBREV,
                    stableHashCode = renderMarkupStableHashCode,
                ) }

        override suspend fun renderMarkupV2(
            brevkode: Brevkode.Redigerbart,
            spraak: LanguageCode,
            felles: BrevbakerFelles,
            fagsystemBrevdata: FagsystemBrevdata,
            saksbehandlervalg: SaksbehandlervalgIDSL,
        ) = MarkupModel.letterMarkupWithDataUsage(
            markup = renderMarkupV2Resultat(felles).also {
                renderMarkupKall.add(Pair(brevkode, spraak))
                sjekkSaksbehandlervalgVedRendring?.invoke(saksbehandlervalg)
            },
            letterDataUsage = letterDataUsageResultat
                .map { MarkupModel.letterMarkupWithDataUsageProperty(it.typeName, it.propertyName) }
                .toSet(),
            brevtype = if (brevkode == Testbrevkoder.VEDTAKSBREV) Markup.Brevtype.VEDTAKSBREV else Markup.Brevtype.INFORMASJONSBREV,
            stableHashCode = StableHashCode(123),
        )

        override suspend fun renderPdf(
            brevkode: Brevkode.Redigerbart,
            spraak: LanguageCode,
            fagsystemBrevdata: FagsystemBrevdata,
            saksbehandlervalg: SaksbehandlervalgIDSL,
            felles: BrevbakerFelles,
            redigertBrev: LetterMarkup,
            alltidValgbareVedlegg: List<AlltidValgbartVedleggBrevkode>,
            redigerteVedlegg: Map<VedleggId, LetterMarkup.Attachment>,
            pdfVedlegg: List<PDFVedleggTittel>,
        ) = renderPdfResultat.also {
            renderPdfKall.add(redigertBrev)
            renderPdfRedigerteVedleggKall.add(redigerteVedlegg)
        }

        override suspend fun renderPdfV2(
            brevkode: Brevkode.Redigerbart,
            spraak: LanguageCode,
            fagsystemBrevdata: FagsystemBrevdata,
            saksbehandlervalg: SaksbehandlervalgIDSL,
            felles: BrevbakerFelles,
            redigertBrev: MarkupV2,
            alltidValgbareVedlegg: List<AlltidValgbartVedleggBrevkode>,
            redigerteVedlegg: Map<VedleggId, no.nav.brev.brevbaker.markup.Attachment>,
            pdfVedlegg: List<PDFVedleggTittel>,
        ) = renderPdfResultat.also {
            renderPdfV2Kall.add(redigertBrev)
            renderPdfV2VedleggKall.add(redigerteVedlegg)
        }

        override suspend fun getRedigerbarTemplate(brevkode: Brevkode.Redigerbart) = redigerbareMaler[brevkode]
        override suspend fun getAlltidValgbareVedlegg(brevkode: Brevkode.Redigerbart): Set<AlltidValgbartVedleggBrevkode> {
            alltidValgbareVedleggHook?.invoke()
            return alltidValgbareVedleggResultat
        }

        override suspend fun hentRedigerbareVedleggTitler(
            brevkode: Brevkode.Redigerbart,
            spraak: LanguageCode,
            fagsystemBrevdata: FagsystemBrevdata,
            saksbehandlervalg: SaksbehandlervalgIDSL,
            felles: BrevbakerFelles,
        ): RedigerbareVedleggTitler = RedigerbareVedleggTitler(redigerbareVedlegg.titler)

        override suspend fun harRedigerbareVedlegg(brevkode: Brevkode.Redigerbart): Boolean =
            harRedigerbareVedleggResultat ?: redigerbareVedlegg.titler.isNotEmpty()

        override suspend fun renderRedigerbartVedleggV2(
            brevkode: Brevkode.Redigerbart,
            spraak: LanguageCode,
            fagsystemBrevdata: FagsystemBrevdata,
            saksbehandlervalg: SaksbehandlervalgIDSL,
            felles: BrevbakerFelles,
            vedleggId: VedleggId,
        ): no.nav.brev.brevbaker.markup.Attachment? = (redigerbareVedlegg as RedigerbareVedlegg.V2).vedlegg[vedleggId]
            .also { renderRedigerbartVedleggKall.add(vedleggId) }

        override suspend fun renderRedigerbartVedlegg(
            brevkode: Brevkode.Redigerbart,
            spraak: LanguageCode,
            fagsystemBrevdata: FagsystemBrevdata,
            saksbehandlervalg: SaksbehandlervalgIDSL,
            felles: BrevbakerFelles,
            vedleggId: VedleggId,
        ): LetterMarkup.Attachment? = (redigerbareVedlegg as RedigerbareVedlegg.V1).vedlegg[vedleggId]
            .also { renderRedigerbartVedleggKall.add(vedleggId) }

        override suspend fun getModelSpecification(brevkode: Brevkode.Redigerbart) = modelSpecificationResultat
    }

    protected class FakePenClient(
        var saker: MutableMap<SaksId, Pen.SakSelection> = mutableMapOf(),
        var pesysBrevdata: BrevdataResponse.Data? = null,
        var sendBrevResponse: Pen.BestillBrevResponse? = null,
        var sendBrevException: Exception? = null,
    ) : PenClientStub() {
        val utfoerteHentPesysBrevdataKall = mutableListOf<PesysBrevdatakallRequest>()

        data class PesysBrevdatakallRequest(
            val saksId: SaksId,
            val vedtaksId: VedtaksId?,
            val brevkode: Brevkode.Redigerbart,
            val avsenderEnhetsId: EnhetId?,
        )

        val utfoerteSendBrevKall = mutableListOf<Pair<Pen.SendRedigerbartBrevRequest, Boolean>>()

        override suspend fun hentSak(saksId: SaksId): Pen.SakSelection? = saker[saksId]

        override suspend fun hentPesysBrevdata(saksId: SaksId, vedtaksId: VedtaksId?, brevkode: Brevkode.Redigerbart, avsenderEnhetsId: EnhetId): BrevdataResponse.Data =
            pesysBrevdata.also {
                utfoerteHentPesysBrevdataKall.add(PesysBrevdatakallRequest(saksId, vedtaksId, brevkode, avsenderEnhetsId))
            } ?: notYetStubbed("Mangler pesysBrevdata stub")

        override suspend fun sendbrev(sendRedigerbartBrevRequest: Pen.SendRedigerbartBrevRequest, distribuer: Boolean) =
            sendBrevException?.let {
                utfoerteSendBrevKall.add(Pair(sendRedigerbartBrevRequest, distribuer))
                throw it
            } ?: sendBrevResponse?.also {
                utfoerteSendBrevKall.add(Pair(sendRedigerbartBrevRequest, distribuer))
            } ?: notYetStubbed("Mangler sendBrevResponse stub")

        fun verifyHentPesysBrevdata(
            saksId: SaksId,
            vedtaksId: VedtaksId?,
            brevkode: Brevkode.Redigerbart,
            avsenderEnhetsId: EnhetId?,
        ) {
            assertThat(utfoerteHentPesysBrevdataKall.distinct()).contains(PesysBrevdatakallRequest(saksId, vedtaksId, brevkode, avsenderEnhetsId))
        }

        fun verifySendBrev(
            sendRedigerbartBrevRequest: Pen.SendRedigerbartBrevRequest, distribuer: Boolean
        ) {
            assertThat(utfoerteSendBrevKall.distinct()).contains(Pair(sendRedigerbartBrevRequest, distribuer))
        }
    }
    protected class FakePDLService : PdlServiceStub() {
        var brukerContext: Pdl.PersonContext? = null

        override suspend fun hentBrukerContext(
            ident: Pid,
            behandlingsnumre: List<Behandlingsnummer>,
        ): Pdl.PersonContext? {
            return brukerContext
        }
    }
}
