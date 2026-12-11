package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.letter.v2.LetterTokensV2.Element
import no.nav.pensjon.brev.skribenten.letter.v2.LetterTokensV2.Level
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.BlockEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.RowEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextOnlyEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextSegment

/**
 * One step of the diff, in reading order. A deleted step remembers [shownBefore]: the token in redigert brev
 * that the walk had come to. The deleted content is shown right in front of it.
 */
private sealed interface Step {
    /** A token in redigert brev that is also in rendret brev. */
    data class Unchanged(val redigertToken: Int) : Step

    /** A token in redigert brev that is not in rendret brev. */
    data class Inserted(val redigertToken: Int) : Step

    /** A word or whitespace in rendret brev that is gone. */
    data class DeletedText(val rendretToken: Int, val shownBefore: Int) : Step

    /** An element in rendret brev that is gone together with everything inside it. */
    data class DeletedElement(val rendretElement: Element, val shownBefore: Int) : Step
}

/** A segment of a text in redigert brev, plus which text in rendret brev it was deleted from, if it is deleted. */
private data class TextPiece(val redigertText: Element, val segment: TextSegment, val deletedFrom: Element? = null)

/** Where a deleted element is shown: among the children of [redigertParent] (null for blocks), at [shownAt]. */
private class DeletedElementPlacement(val rendretElement: Element, val redigertParent: ContentIndexV2?, val shownAt: Int)

/**
 * Builds the unified view: redigert brev, plus what was deleted from rendret brev and where to show it.
 *
 * It happens in three parts, where only the last one collects into mutable builders:
 *  1. [steps] reads the alignment as a sequence of [Step]s in reading order: unchanged, inserted, or deleted.
 *  2. Each step is turned into what it adds to the unified view: a [TextPiece], or a
 *     [DeletedElementPlacement]. Where deleted content is shown only depends on how far the walk had come in
 *     redigert brev, so this is a plain function of the step ([redigertElementFor], [shownAtAmongChildren]).
 *  3. The pieces of each text are joined into its segments, and everything is collected into the nested
 *     [UnifiedDiffV2].
 *
 * Example:
 * ```
 *   rendret brev               redigert brev              unified view
 *   ------------               -------------              ------------
 *   P "Hei gamle venn"         P "Hei nye venn"           P "Hei [-gamle-][+nye+] venn"
 *   P "Dette er borte"                                    [- P "Dette er borte" -]
 *   P "Ha det"                 P "Ha det"                 P "Ha det"
 * ```
 */
internal class UnifiedDiffWalk(private val alignment: EditLetterWordDiffV2.Alignment) {
    private val rendretBrev = alignment.rendretBrev
    private val redigertBrev = alignment.redigertBrev
    private val redigertElementsByKind = redigertBrev.elements.groupBy { it.kind }
    private val redigertChildren = redigertBrev.elements.groupBy { it.parent to it.level }

    fun build(): UnifiedDiffV2 {
        val steps = steps().toList()
        val textEdits = steps
            .mapNotNull(::textPieceFor)
            .groupBy { it.redigertText }
            .mapValues { (_, pieces) -> pieces.joinIntoSegments() }
            .filterValues { segments -> segments.any { it !is TextSegment.Unchanged } }
        val deletedElements = steps.filterIsInstance<Step.DeletedElement>().map(::placementFor)

        return UnifiedDiffCollector().apply {
            textEdits.forEach { (text, segments) -> addTextEdit(text.index, TextEdit(segments)) }
            deletedElements.forEach(::addDeleted)
        }.build()
    }

    /**
     * Goes through rendret and redigert brev together, one token at a time:
     *  - the next token in rendret brev is deleted: move on in rendret brev
     *  - otherwise, the next token in redigert brev is inserted: move on in redigert brev
     *  - otherwise, the two tokens are unchanged: move on in both
     *
     * Deletes come before inserts, so deleted text ends up in front of the text that replaced it.
     *
     * A deleted start token is one of two things:
     *  - an element with nothing unchanged inside it: the whole element was deleted, and everything inside it
     *    is skipped.
     *  - an element that still has unchanged content inside it: the element was merged into the one before it
     *    (e.g. two paragraphs joined). No step is emitted for this yet; this is the place to emit a
     *    "joined here" step once there is a way to show it.
     * ```
     *   rendret brev:  P "Hei"  P "Borte"  P "du der"          redigert brev:  P "Hei du der"
     *
     *   Start(P "Borte")    nothing unchanged inside    -> DeletedElement
     *   Start(P "du der")   "du der" is unchanged       -> merged, no step
     * ```
     */
    private fun steps(): Sequence<Step> = sequence {
        var nextRendret = 0
        var nextRedigert = 0
        while (nextRendret < rendretBrev.tokens.size || nextRedigert < redigertBrev.tokens.size) {
            when {
                nextRendret < rendretBrev.tokens.size && alignment.isDeleted(nextRendret) -> {
                    val token = rendretBrev.tokens[nextRendret]
                    when {
                        !token.isStart -> yield(Step.DeletedText(nextRendret++, shownBefore = nextRedigert))
                        hasUnchangedContent(token.element) -> nextRendret++
                        else -> {
                            yield(Step.DeletedElement(token.element, shownBefore = nextRedigert))
                            nextRendret = token.element.endToken
                        }
                    }
                }
                nextRedigert < redigertBrev.tokens.size && alignment.isInserted(nextRedigert) -> yield(Step.Inserted(nextRedigert++))
                else -> {
                    yield(Step.Unchanged(nextRedigert++))
                    nextRendret++
                }
            }
        }
    }

    private fun hasUnchangedContent(rendretElement: Element): Boolean =
        (rendretElement.firstToken + 1 until rendretElement.endToken).any { !alignment.isDeleted(it) }

    /**
     * The piece of text a step adds, if any. Unchanged and inserted words go into their own text. Deleted
     * words go into the text in redigert brev that [redigertElementFor] picks, at the point where the walk is.
     */
    private fun textPieceFor(step: Step): TextPiece? = when (step) {
        is Step.Unchanged -> redigertBrev.tokens[step.redigertToken].takeUnless { it.isStart }
            ?.let { TextPiece(it.element, TextSegment.Unchanged(it.start, it.end)) }
        is Step.Inserted -> redigertBrev.tokens[step.redigertToken].takeUnless { it.isStart }
            ?.let { TextPiece(it.element, TextSegment.Inserted(it.start, it.end)) }
        is Step.DeletedText -> rendretBrev.tokens[step.rendretToken].let { token ->
            TextPiece(
                redigertText = redigertElementFor(token.element, step.shownBefore),
                segment = TextSegment.Deleted(token.element.text.substring(token.start, token.end)),
                deletedFrom = token.element,
            )
        }
        is Step.DeletedElement -> null
    }

    /**
     * Places a whole deleted element in the element in redigert brev that can hold it, right after the
     * children of it that the walk has passed.
     * ```
     *   rendret brev:   A   B   C           B is deleted
     *   redigert brev:  A   C
     *
     *   when the walk reaches B, only A has been passed (position 0)
     *   -> deletedBlocks[0 + 1] = [B]
     *
     *   unified view:   A
     *                   B   (deleted)
     *                   C
     * ```
     */
    private fun placementFor(step: Step.DeletedElement): DeletedElementPlacement {
        val deleted = step.rendretElement
        val redigertParent = deleted.parent?.let { redigertElementFor(it, step.shownBefore) }
        return DeletedElementPlacement(deleted, redigertParent?.index, shownAtAmongChildren(redigertParent, deleted.level, step.shownBefore))
    }

    /**
     * The element in redigert brev that shows deleted content from [rendretElement]: the most recent element of
     * the same kind that the walk has passed. If the walk has not passed any yet, it is the first one, and the
     * content is shown at its start.
     * ```
     *   elements of the kind in redigert brev:   X1 ........ X2 ........ X3
     *   walk is here:                                   ^
     *   -> shown in X1, after what has been passed of it
     *
     *   walk is here:                         ^
     *   -> nothing passed yet, shown in X1, at its start
     * ```
     */
    private fun redigertElementFor(rendretElement: Element, shownBefore: Int): Element =
        redigertElementsByKind[rendretElement.kind]?.let { candidates -> candidates.lastOrNull { it.firstToken < shownBefore } ?: candidates.first() }
            ?: error("Deleted content without a place in redigert brev")

    /** Where among the children of [redigertParent] at [level] a deleted element is shown: right after the last one passed. */
    private fun shownAtAmongChildren(redigertParent: Element?, level: Level, shownBefore: Int): Int =
        redigertChildren[redigertParent to level]?.lastOrNull { it.firstToken < shownBefore }?.let { it.positionInParent + 1 } ?: 0
}

/**
 * Joins neighbouring pieces of the same type into one segment. Text deleted from different texts in rendret
 * brev is kept apart, since those texts were not next to each other.
 * ```
 *   Unchanged("Hei")  Unchanged(" ")  Deleted("gamle")  Deleted(" ")  Inserted("nye")
 *   -> Unchanged("Hei ")  Deleted("gamle ")  Inserted("nye")
 * ```
 */
private fun List<TextPiece>.joinIntoSegments(): List<TextSegment> =
    fold(emptyList<TextPiece>()) { joined, piece ->
        joined.lastOrNull()?.joinedWith(piece)?.let { joined.dropLast(1) + it } ?: (joined + piece)
    }.map { it.segment }

private fun TextPiece.joinedWith(next: TextPiece): TextPiece? {
    val a = segment
    val b = next.segment
    return when {
        a is TextSegment.Unchanged && b is TextSegment.Unchanged -> copy(segment = TextSegment.Unchanged(a.startOffset, b.endOffset))
        a is TextSegment.Inserted && b is TextSegment.Inserted -> copy(segment = TextSegment.Inserted(a.startOffset, b.endOffset))
        a is TextSegment.Deleted && b is TextSegment.Deleted && deletedFrom == next.deletedFrom -> copy(segment = TextSegment.Deleted(a.text + b.text))
        else -> null
    }
}

/** Collects the results of the walk into the nested [UnifiedDiffV2]. */
private class UnifiedDiffCollector {
    private val editedBlocks = mutableMapOf<Int, MutableBlockEdit>()
    private val deletedBlocks = mutableMapOf<Int, MutableList<EditV2.Block>>()

    fun build() = UnifiedDiffV2(
        editedBlocks = editedBlocks.mapValues { it.value.build() },
        deletedBlocks = deletedBlocks.mapValues { it.value.toList() },
    )

    fun addTextEdit(index: ContentIndexV2, edit: TextEdit) {
        val (textOnlyEdit, position) = textOnlyEditFor(index)
        textOnlyEdit.textEdits[position] = edit
    }

    fun addDeleted(deleted: DeletedElementPlacement) {
        val content = deleted.rendretElement.content
        val shownAt = deleted.shownAt
        val redigertParent = deleted.redigertParent
        when (deleted.rendretElement.level) {
            Level.BLOCK -> deletedBlocks.getOrPut(shownAt) { mutableListOf() }.add(content as EditV2.Block)
            Level.ITEM -> listBlockEdit(redigertParent!!.blockIndex).deletedItems.getOrPut(shownAt) { mutableListOf() }.add(content as EditV2.Item)
            Level.COLUMN -> tableEdit(redigertParent!!.blockIndex).deletedColumnSpecs.getOrPut(shownAt) { mutableListOf() }.add(content as EditV2.Block.Table.ColumnSpec)
            Level.ROW -> tableEdit(redigertParent!!.blockIndex).deletedRows.getOrPut(shownAt) { mutableListOf() }.add(content as EditV2.Block.Table.Row)
            Level.CELL -> {
                val rowIndex = redigertParent as ContentIndexV2.TableRowIndex
                rowEdit(rowIndex.blockIndex, rowIndex.rowIndex).deletedCells.getOrPut(shownAt) { mutableListOf() }.add(content as EditV2.Block.Table.Cell)
            }
            Level.TEXT -> {
                val (edit, contentPosition) = textOnlyEditFor(contentIndexIn(redigertParent!!, shownAt))
                edit.deletedContent.getOrPut(contentPosition) { mutableListOf() }.add(content as EditV2.Text)
            }
        }
    }

    private fun contentIndexIn(parent: ContentIndexV2, position: Int): ContentIndexV2 = when (parent) {
        is ContentIndexV2.BlockIndex -> parent.withContentIndex(position)
        is ContentIndexV2.ItemIndex -> parent.withTextContentIndex(position)
        is ContentIndexV2.ColumnSpecIndex -> parent.withTextContentIndex(position)
        is ContentIndexV2.TableCellIndex -> parent.withTextContentIndex(position)
        else -> error("Text content cannot be placed in $parent")
    }

    private inline fun <reified E : MutableBlockEdit> blockEdit(blockIndex: Int, create: () -> E): E =
        editedBlocks.getOrPut(blockIndex, create) as E

    private fun textBlockEdit(blockIndex: Int) = blockEdit(blockIndex) { MutableBlockEdit.TextBlockEdit() }
    private fun listBlockEdit(blockIndex: Int) = blockEdit(blockIndex) { MutableBlockEdit.ListBlockEdit() }
    private fun tableEdit(blockIndex: Int) = blockEdit(blockIndex) { MutableBlockEdit.TableEdit() }

    private fun rowEdit(blockIndex: Int, rowIndex: Int): MutableRowEdit =
        tableEdit(blockIndex).rowEdits.getOrPut(rowIndex) { MutableRowEdit() }

    /**
     * Finds (or creates) the edit object that holds the text content at [index], and returns it together
     * with the text's position inside its container.
     */
    private fun textOnlyEditFor(index: ContentIndexV2): Pair<MutableTextOnlyEdit, Int> = when (index) {
        is ContentIndexV2.BlockContentIndex ->
            textBlockEdit(index.blockIndex).edit to index.contentIndex
        is ContentIndexV2.ItemContentIndex ->
            listBlockEdit(index.blockIndex).itemEdits.getOrPut(index.itemIndex) { MutableTextOnlyEdit() } to index.itemContentIndex
        is ContentIndexV2.ColumnSpecContentIndex ->
            tableEdit(index.blockIndex).columnSpecEdits.getOrPut(index.columnIndex) { MutableTextOnlyEdit() } to index.columnContentIndex
        is ContentIndexV2.TableCellContentIndex ->
            rowEdit(index.blockIndex, index.rowIndex).cellEdits.getOrPut(index.cellIndex) { MutableTextOnlyEdit() } to index.cellContentIndex
        else -> error("textOnlyEditFor called with unexpected index: $index")
    }
}

private sealed class MutableBlockEdit {
    abstract fun build(): BlockEdit

    class TextBlockEdit : MutableBlockEdit() {
        val edit = MutableTextOnlyEdit()

        override fun build() = edit.build().let { BlockEdit.TextBlockEdit(textEdits = it.textEdits, deletedContent = it.deletedContent) }
    }

    class ListBlockEdit : MutableBlockEdit() {
        val itemEdits = mutableMapOf<Int, MutableTextOnlyEdit>()
        val deletedItems = mutableMapOf<Int, MutableList<EditV2.Item>>()

        override fun build() = BlockEdit.ListBlockEdit(
            itemEdits = itemEdits.mapValues { it.value.build() },
            deletedItems = deletedItems.mapValues { it.value.toList() },
        )
    }

    class TableEdit : MutableBlockEdit() {
        val columnSpecEdits = mutableMapOf<Int, MutableTextOnlyEdit>()
        val deletedColumnSpecs = mutableMapOf<Int, MutableList<EditV2.Block.Table.ColumnSpec>>()
        val rowEdits = mutableMapOf<Int, MutableRowEdit>()
        val deletedRows = mutableMapOf<Int, MutableList<EditV2.Block.Table.Row>>()

        override fun build() = BlockEdit.TableEdit(
            columnSpecEdits = columnSpecEdits.mapValues { it.value.build() },
            deletedColumnSpecs = deletedColumnSpecs.mapValues { it.value.toList() },
            rowEdits = rowEdits.mapValues { it.value.build() },
            deletedRows = deletedRows.mapValues { it.value.toList() },
        )
    }
}

private class MutableRowEdit {
    val cellEdits = mutableMapOf<Int, MutableTextOnlyEdit>()
    val deletedCells = mutableMapOf<Int, MutableList<EditV2.Block.Table.Cell>>()

    fun build() = RowEdit(
        cellEdits = cellEdits.mapValues { it.value.build() },
        deletedCells = deletedCells.mapValues { it.value.toList() },
    )
}

private class MutableTextOnlyEdit {
    val textEdits = mutableMapOf<Int, TextEdit>()
    val deletedContent = mutableMapOf<Int, MutableList<EditV2.Text>>()

    fun build() = TextOnlyEdit(
        textEdits = textEdits.toMap(),
        deletedContent = deletedContent.mapValues { it.value.toList() },
    )
}
