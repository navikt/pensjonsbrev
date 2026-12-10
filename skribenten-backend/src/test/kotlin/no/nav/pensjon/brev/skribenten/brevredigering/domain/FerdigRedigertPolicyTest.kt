package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.pensjon.brev.skribenten.Features
import no.nav.pensjon.brev.skribenten.db.Hash
import no.nav.pensjon.brev.skribenten.isFailure
import no.nav.pensjon.brev.skribenten.isSuccess
import no.nav.pensjon.brev.skribenten.letter.Edit
import no.nav.pensjon.brev.skribenten.letter.editedLetter
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2
import no.nav.pensjon.brev.skribenten.letter.v2.editedLetter as editedLetterV2
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgVerdi
import no.nav.pensjon.brev.skribenten.override
import no.nav.pensjon.brevbaker.api.model.ElementTags
import no.nav.pensjon.brevbaker.api.model.LetterMarkupWithDataUsageImpl
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class FerdigRedigertPolicyTest {

    private data class RedigertBrevStub(override val redigertBrev: VersjonertBrev) : BrevredigeringStub() {
        constructor(brev: Edit.Letter) : this(VersjonertBrev.V1(brev))
        constructor(brev: EditV2.Letter) : this(VersjonertBrev.V2(brev))

        override val redigertBrevHash: Hash<VersjonertBrev> get() = Hash.read(redigertBrev)
    }

    private val fritekst = setOf(ElementTags.FRITEKST)
    private val policy = FerdigRedigertPolicy().also {
        Features.override(Features.hindreDuplikateAvsnitt, false)
    }

    @Test
    suspend fun `tomt brev er klar til sending`() {
        val brev = RedigertBrevStub(editedLetter { })
        assertThat(policy.erFerdigRedigert(brev)).isSuccess()
    }

    @Test
    suspend fun `brev uten fritekst er klar til sending`() {
        val brev = RedigertBrevStub(editedLetter { paragraph { literal(text = "lit1") } })
        assertThat(policy.erFerdigRedigert(brev)).isSuccess()
    }

    @Test
    suspend fun `brev med redigert fritekst er klar til sending`() {
        val brev = RedigertBrevStub(
            editedLetter { paragraph { literal(text = "lit1", editedText = "hei", tags = fritekst) } }
        )
        assertThat(policy.erFerdigRedigert(brev)).isSuccess()
    }

    @Test
    suspend fun `brev med ikke redigert fritekst er ikke klar til sending`() {
        val brev = RedigertBrevStub(
            editedLetter {
                paragraph {
                    literal(text = "lit1", tags = fritekst)
                    literal(text = "lit2")
                }
            }
        )
        assertThat(policy.erFerdigRedigert(brev)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.FritekstFelterUredigert, _, _>()
    }

    @Test
    suspend fun `brev uten duplikat avsnitt er klar til sending`() {
        Features.override(Features.hindreDuplikateAvsnitt, true)
        val brev = RedigertBrevStub(
            editedLetter {
                paragraph(id = 1) { }
                paragraph(id = 2) { }
            }
        )
        assertThat(policy.erFerdigRedigert(brev)).isSuccess()
    }

    @Test
    suspend fun `brev med duplikat avsnitt er ikke klar til sending`() {
        Features.override(Features.hindreDuplikateAvsnitt, true)
        val brev = RedigertBrevStub(
            editedLetter {
                paragraph(
                    id = 1,
                    decision = Edit.Block.DecisionRequest(
                        Edit.Block.DecisionRequest.Type.MISSING_FROM_RENDERED,
                        Edit.Block.DecisionRequest.Decision.PENDING,
                    ),
                ) { }
                paragraph(id = 2) { }
            }
        )
        assertThat(policy.erFerdigRedigert(brev)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.DuplikatAvsnittUhaandtert, _, _>()
    }

    @Test
    suspend fun `v2-brev med redigert fritekst er klar til sending`() {
        val brev = RedigertBrevStub(
            editedLetterV2 { paragraph { literal(text = "lit1", editedText = "hei", editBehaviour = EditV2.EditBehaviour.FRITEKST) } }
        )
        assertThat(policy.erFerdigRedigert(brev)).isSuccess()
    }

    @Test
    suspend fun `v2-brev med ikke redigert fritekst er ikke klar til sending`() {
        val brev = RedigertBrevStub(
            editedLetterV2 {
                paragraph {
                    literal(text = "lit1", editBehaviour = EditV2.EditBehaviour.FRITEKST)
                    literal(text = "lit2")
                }
            }
        )
        assertThat(policy.erFerdigRedigert(brev)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.FritekstFelterUredigert, _, _>()
    }

    @Test
    suspend fun `v2-brev med ikke redigert fritekst i tittel er ikke klar til sending`() {
        val brev = RedigertBrevStub(
            editedLetterV2 {
                paragraph { literal(text = "lit2") }
            }.copy(
                title = EditV2.Title(
                    listOf(
                        EditV2.Text.Literal(id = 1, text = "Klage - "),
                        EditV2.Text.Literal(id = 2, text = "ytelse", editBehaviour = EditV2.EditBehaviour.FRITEKST),
                    )
                )
            )
        )
        assertThat(policy.erFerdigRedigert(brev)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.FritekstFelterUredigert, _, _>()
    }

    @Test
    suspend fun `v2-brev med redigert fritekst i tittel er klar til sending`() {
        val brev = RedigertBrevStub(
            editedLetterV2 {
                paragraph { literal(text = "lit2") }
            }.copy(
                title = EditV2.Title(
                    listOf(
                        EditV2.Text.Literal(id = 1, text = "Klage - "),
                        EditV2.Text.Literal(id = 2, text = "ytelse", editedText = "alderspensjon", editBehaviour = EditV2.EditBehaviour.FRITEKST),
                    )
                )
            )
        )
        assertThat(policy.erFerdigRedigert(brev)).isSuccess()
    }

    @Test
    suspend fun `v2-brev med duplikat avsnitt er ikke klar til sending`() {
        Features.override(Features.hindreDuplikateAvsnitt, true)
        val brev = RedigertBrevStub(
            editedLetterV2 {
                paragraph(id = 1, decision = EditV2.Block.DecisionRequest.missingFromRenderedPending) { }
                paragraph(id = 2) { }
            }
        )
        assertThat(policy.erFerdigRedigert(brev)).isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.DuplikatAvsnittUhaandtert, _, _>()
    }

    @Test
    fun `bare gyldige enum-strenger regnes som besvart`() {
        val tekstvalg = mapOf(
            "kake" to TemplateModelSpecification.FieldType.Enum(true, listOf(TemplateModelSpecification.FieldType.EnumEntry("A"))),
            "is" to TemplateModelSpecification.FieldType.Enum(true, listOf(TemplateModelSpecification.FieldType.EnumEntry("B")), "Velg is"),
            "boolsk" to TemplateModelSpecification.FieldType.Enum(true, listOf(TemplateModelSpecification.FieldType.EnumEntry("JA"))),
            "antall" to TemplateModelSpecification.FieldType.Enum(true, listOf(TemplateModelSpecification.FieldType.EnumEntry("EN"))),
            "ukjent" to TemplateModelSpecification.FieldType.Enum(true, listOf(TemplateModelSpecification.FieldType.EnumEntry("C"))),
            "ubrukt" to TemplateModelSpecification.FieldType.Enum(true, listOf(TemplateModelSpecification.FieldType.EnumEntry("C"))),
        )
        val bruk = setOf("kake", "is", "boolsk", "antall", "ukjent")
            .map { LetterMarkupWithDataUsageImpl.PropertyImpl("Valg", it) }
            .toSet()
        val valg = SaksbehandlervalgMap(
            listOf(
                "kake" to SaksbehandlervalgVerdi.String(" "),
                "boolsk" to SaksbehandlervalgVerdi.Boolean(false),
                "antall" to SaksbehandlervalgVerdi.Int(1),
                "ukjent" to SaksbehandlervalgVerdi.String("UKJENT"),
                "ubrukt" to SaksbehandlervalgVerdi.String("C"),
            )
        )

        assertThat(policy.harBesvartTekstvalg(valg, tekstvalg, "Valg", bruk))
            .isFailure<FerdigRedigertPolicy.IkkeFerdigRedigert.TekstvalgUbesvart, _, _> {
                assertThat(it.tekstvalg).containsExactly("kake", "Velg is", "boolsk", "antall", "ukjent")
            }

        assertThat(
            policy.harBesvartTekstvalg(
                SaksbehandlervalgMap(
                    listOf(
                        "kake" to SaksbehandlervalgVerdi.String("A"),
                        "is" to SaksbehandlervalgVerdi.String("B"),
                        "boolsk" to SaksbehandlervalgVerdi.String("JA"),
                        "antall" to SaksbehandlervalgVerdi.String("EN"),
                        "ukjent" to SaksbehandlervalgVerdi.String("C"),
                    )
                ),
                tekstvalg,
                "Valg",
                bruk,
            )
        ).isSuccess()
    }
}
