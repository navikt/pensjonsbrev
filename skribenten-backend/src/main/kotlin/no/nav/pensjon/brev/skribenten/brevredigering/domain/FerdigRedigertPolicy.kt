package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.pensjon.brev.skribenten.Features
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.failure
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.letter.Edit
import no.nav.pensjon.brev.skribenten.letter.Edit.ParagraphContent.Text.Literal
import no.nav.pensjon.brev.skribenten.letter.EditLetterVisitor
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgMap
import no.nav.pensjon.brev.skribenten.model.SaksbehandlervalgVerdi
import no.nav.pensjon.brevbaker.api.model.ElementTags
import no.nav.pensjon.brevbaker.api.model.LetterMarkupWithDataUsage
import no.nav.pensjon.brevbaker.api.model.TemplateModelSpecification

class FerdigRedigertPolicy {

    suspend fun erFerdigRedigert(brev: Brevredigering): Outcome<Unit, IkkeFerdigRedigert> {
        val uredigerteFritekstfelter = brev.redigertBrev.uredigerteFritekstfelter()
        val alleDuplikateAvsnittErHaandtert = (!Features.hindreDuplikateAvsnitt.isEnabled()) || brev.redigertBrev.alleDuplikateAvsnittErHaandtert()
        return if (uredigerteFritekstfelter.none() && alleDuplikateAvsnittErHaandtert) {
            success(Unit)
        } else if (uredigerteFritekstfelter.any()) {
            failure(IkkeFerdigRedigert.FritekstFelterUredigert(uredigerteFritekstfelter))
        } else {
            failure(IkkeFerdigRedigert.DuplikatAvsnittUhaandtert)
        }
    }

    /**
     * Saksbehandler må svare på alle tekstvalg (enum-saksbehandlervalg) som brevet faktisk bruker, selv om de er nullable.
     * Hvilke valg som brukes avhenger av saksbehandlervalg og fagsystemdata, og leses fra [dataUsage] fra en ny rendring.
     */
    fun harBesvartTekstvalg(
        saksbehandlerValg: SaksbehandlervalgMap,
        tekstvalg: Map<String, TemplateModelSpecification.FieldType.Enum>,
        saksbehandlerValgType: String,
        dataUsage: Set<LetterMarkupWithDataUsage.Property>,
    ): Outcome<Unit, IkkeFerdigRedigert.TekstvalgUbesvart> {
        val brukteValg = dataUsage.filter { it.typeName == saksbehandlerValgType }.map { it.propertyName }.toSet()
        val ubesvarte = ubesvarteTekstvalg(saksbehandlerValg, tekstvalg).filterKeys { it in brukteValg }
        return if (ubesvarte.isEmpty()) {
            success(Unit)
        } else {
            failure(IkkeFerdigRedigert.TekstvalgUbesvart(ubesvarte.map { (navn, felt) -> felt.displayText ?: navn }))
        }
    }

    fun ubesvarteTekstvalg(
        saksbehandlerValg: SaksbehandlervalgMap,
        tekstvalg: Map<String, TemplateModelSpecification.FieldType.Enum>,
    ): Map<String, TemplateModelSpecification.FieldType.Enum> =
        tekstvalg.filter { (navn, felt) ->
            when (val verdi = saksbehandlerValg[navn]) {
                is SaksbehandlervalgVerdi.String ->
                    verdi.value.isBlank() || felt.values.none { it.value == verdi.value }
                else -> true
            }
        }

    sealed interface IkkeFerdigRedigert : BrevredigeringError {
        data class FritekstFelterUredigert(val ikkeredigerteFritekstfelter: List<String>) : IkkeFerdigRedigert
        data object DuplikatAvsnittUhaandtert : IkkeFerdigRedigert
        data class TekstvalgUbesvart(val tekstvalg: List<String>) : IkkeFerdigRedigert
    }

    private fun VersjonertBrev.uredigerteFritekstfelter(): List<String> = when (this) {
        is VersjonertBrev.V1 -> brev.literals.filter { it.tags.contains(ElementTags.FRITEKST) && it.editedText == null }.map { it.text }
        is VersjonertBrev.V2 -> brev.literals().filter { it.editBehaviour == EditV2.EditBehaviour.FRITEKST && it.editedText == null }.map { it.text }
    }

    private fun VersjonertBrev.alleDuplikateAvsnittErHaandtert(): Boolean = when (this) {
        is VersjonertBrev.V1 -> brev.blocks.none { block ->
            block.decision?.let { decision ->
                decision.type == Edit.Block.DecisionRequest.Type.MISSING_FROM_RENDERED &&
                        decision.status == Edit.Block.DecisionRequest.Decision.PENDING
            } == true
        }
        is VersjonertBrev.V2 -> brev.blocks.none { block ->
            block.decision?.let { decision ->
                decision.type == EditV2.Block.DecisionRequest.Type.MISSING_FROM_RENDERED &&
                        decision.status == EditV2.Block.DecisionRequest.Decision.PENDING
            } == true
        }
    }
}

private val Edit.Letter.literals: List<Literal>
    get() = object : EditLetterVisitor<Literal>(this) {
        override fun visit(content: Literal) = emit(content)
    }.build()