package no.nav.pensjon.brev.skribenten.brevredigering.domain

import no.nav.pensjon.brev.skribenten.Features
import no.nav.pensjon.brev.skribenten.common.Outcome
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.failure
import no.nav.pensjon.brev.skribenten.common.Outcome.Companion.success
import no.nav.pensjon.brev.skribenten.letter.Edit
import no.nav.pensjon.brev.skribenten.letter.Edit.ParagraphContent.Text.Literal
import no.nav.pensjon.brev.skribenten.letter.EditLetterVisitor
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2
import no.nav.pensjon.brev.skribenten.fagsystem.pesys.BrevdataResponse
import no.nav.pensjon.brevbaker.api.model.ElementTags

class FerdigRedigertPolicy(private val tekstvalgPolicy: TekstvalgPolicy) {

    suspend fun erFerdigRedigert(
        brev: Brevredigering,
        pesysData: BrevdataResponse.Data? = null,
    ): Outcome<Unit, BrevredigeringError> {
        kontrollerRedigertInnhold(brev).onError { return failure(it) }
        return kontrollerTekstvalg(brev, pesysData)
    }

    suspend fun kontrollerTekstvalg(brev: Brevredigering, pesysData: BrevdataResponse.Data? = null) =
        tekstvalgPolicy.alleValgErTatt(brev, pesysData)

    suspend fun kontrollerRedigertInnhold(brev: Brevredigering): Outcome<Unit, IkkeFerdigRedigert> {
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

    sealed interface IkkeFerdigRedigert : BrevredigeringError {
        data class FritekstFelterUredigert(val ikkeredigerteFritekstfelter: List<String>) : IkkeFerdigRedigert
        data object DuplikatAvsnittUhaandtert : IkkeFerdigRedigert
        data class TekstvalgUbesvart(val tekstvalg: List<TekstvalgVisningsnavn>) : IkkeFerdigRedigert
    }

    private fun VersjonertBrev.uredigerteFritekstfelter(): List<String> = when (this) {
        is VersjonertBrev.V1 -> brev.literals.filter { it.tags.contains(ElementTags.FRITEKST) && it.editedText == null }.map { it.text }
        is VersjonertBrev.V2 -> brev.literals().filter { it.editBehaviour == EditV2.EditBehaviour.FRITEKST && it.editedText == null }.map { it.text }
    }

    private fun VersjonertBrev.alleDuplikateAvsnittErHaandtert(): Boolean = when (this) {
        is VersjonertBrev.V1 -> brev.blocks.none { block ->
            block.decision?.let { decision ->
                (decision.type == Edit.Block.DecisionRequest.Type.MISSING_FROM_RENDERED ||
                        decision.type == Edit.Block.DecisionRequest.Type.REMOVED_IN_RENDERED) &&
                        decision.status == Edit.Block.DecisionRequest.Decision.PENDING
            } == true
        }
        is VersjonertBrev.V2 -> brev.blocks.none { block ->
            block.decision?.let { decision ->
                (decision.type == EditV2.Block.DecisionRequest.Type.MISSING_FROM_RENDERED ||
                        decision.type == EditV2.Block.DecisionRequest.Type.REMOVED_IN_RENDERED) &&
                        decision.status == EditV2.Block.DecisionRequest.Decision.PENDING
            } == true
        }
    }
}

private val Edit.Letter.literals: List<Literal>
    get() = object : EditLetterVisitor<Literal>(this) {
        override fun visit(content: Literal) = emit(content)
    }.build()