package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.letter.v2.LetterTokensV2.Level
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.BlockEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.RowEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextOnlyEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextSegment

/** A segment of a new text, plus which old text node it came from if it is deleted text. */
private class Piece(val segment: TextSegment, val oldNode: Int?)

/** One step of the diff, in reading order. */
private sealed interface Step {
    /** A new token that is also in the old letter. */
    data class Kept(val newToken: Int) : Step

    /** A new token that is not in the old letter. */
    data class Inserted(val newToken: Int) : Step

    /** An old word or whitespace that is gone. */
    data class DeletedText(val oldToken: Int) : Step

    /** An old element that is gone together with everything inside it. */
    data class DeletedNode(val oldNode: Int) : Step
}

/**
 * Builds the unified view: the new letter, plus what was deleted and where to show it.
 *
 * It happens in two parts:
 *  1. [steps] reads the alignment as a sequence of [Step]s in reading order: kept, inserted, or deleted.
 *  2. Each step is placed in the new letter: kept and inserted tokens open elements and fill in their
 *     text, and deleted content goes into the element that is open at that point.
 *
 * Because the steps follow reading order, everything is emitted where it belongs, without having to
 * calculate positions afterwards.
 *
 * Example:
 * ```
 *   old letter                 new letter                 unified view
 *   ----------                 ----------                 ------------
 *   P "Hei gamle venn"         P "Hei nye venn"           P "Hei [-gamle-][+nye+] venn"
 *   P "Dette er borte"                                    [- P "Dette er borte" -]
 *   P "Ha det"                 P "Ha det"                 P "Ha det"
 * ```
 */
internal class UnifiedDiffWalk(alignment: EditLetterWordDiffV2.Alignment) {
    private val old = alignment.old
    private val new = alignment.new
    private val oldMatch = alignment.oldMatch
    private val newMatch = alignment.newMatch
    private val editedBlocks = mutableMapOf<Int, MutableBlockEdit>()
    private val deletedBlocks = mutableMapOf<Int, MutableList<EditV2.Block>>()
    private val segments = mutableMapOf<Int, MutableList<Piece>>()
    private val lastEntered = mutableMapOf<Pair<Level, Any?>, Int>()
    private val lastChildPosition = mutableMapOf<Pair<Int?, Level>, Int>()
    private val waitingNodes = mutableMapOf<Pair<Level, Any?>, MutableList<Int>>()
    private val waitingText = mutableMapOf<Pair<Level, Any?>, MutableList<Int>>()

    fun build(): UnifiedDiffV2 {
        steps().forEach { step ->
            when (step) {
                is Step.Kept -> newToken(step.newToken, inserted = false)
                is Step.Inserted -> newToken(step.newToken, inserted = true)
                is Step.DeletedText -> deleteText(step.oldToken)
                is Step.DeletedNode -> deleteNode(step.oldNode)
            }
        }
        check(waitingNodes.isEmpty() && waitingText.isEmpty()) { "Deleted content without a place in the new letter" }

        segments
            .filterValues { pieces -> pieces.any { it.segment !is TextSegment.Unchanged } }
            .forEach { (node, pieces) ->
                val (edit, position) = textOnlyEditFor(new.nodes[node].index)
                edit.textEdits[position] = TextEdit(pieces.map { it.segment })
            }
        return UnifiedDiffV2(
            editedBlocks = editedBlocks.mapValues { it.value.build() },
            deletedBlocks = deletedBlocks.mapValues { it.value.toList() },
        )
    }

    /**
     * Goes through the old and new tokens together, one step at a time:
     *  - the next old token is unmatched: it was deleted, move on in the old letter
     *  - otherwise, the next new token is unmatched: it was inserted, move on in the new letter
     *  - otherwise, the two tokens are a kept pair: move on in both
     *
     * Deletes come before inserts, so removed text ends up in front of the text that replaced it.
     *
     * An unmatched start token is one of two things:
     *  - an element with nothing kept inside it: the whole element was deleted, and everything inside it is
     *    skipped.
     *  - an element that still has kept content inside it: the element was merged into the one before it
     *    (e.g. two paragraphs joined). No step is emitted for this yet; this is the place to emit a
     *    "joined here" step once there is a way to show it.
     * ```
     *   old:  P "Hei"  P "Borte"  P "du der"          new:  P "Hei du der"
     *
     *   Start(P "Borte")    nothing kept inside    -> DeletedNode
     *   Start(P "du der")   "du der" is kept       -> merged, no step
     * ```
     */
    private fun steps(): Sequence<Step> = sequence {
        var i = 0
        var j = 0
        while (i < old.tokens.size || j < new.tokens.size) {
            when {
                i < old.tokens.size && !oldMatch.isMatched(i) -> {
                    val token = old.tokens[i]
                    when {
                        !token.isStart -> yield(Step.DeletedText(i++))
                        hasKeptContent(token.node) -> i++
                        else -> {
                            yield(Step.DeletedNode(token.node))
                            i = old.nodes[token.node].endToken
                        }
                    }
                }
                j < new.tokens.size && !newMatch.isMatched(j) -> yield(Step.Inserted(j++))
                else -> {
                    yield(Step.Kept(j++))
                    i++
                }
            }
        }
    }

    private fun hasKeptContent(oldNode: Int): Boolean =
        old.nodes[oldNode].let { node -> (node.firstToken + 1 until node.endToken).any { oldMatch.isMatched(it) } }

    /** A kept or inserted new token: a start token opens that element, a text token is added to its text. */
    private fun newToken(j: Int, inserted: Boolean) {
        val token = new.tokens[j]
        when {
            token.isStart -> enter(token.node)
            inserted -> append(token.node, TextSegment.Inserted(token.start, token.end))
            else -> append(token.node, TextSegment.Unchanged(token.start, token.end))
        }
    }

    /**
     * Opens a new element. It becomes the most recent element of its kind, which is where deleted content
     * of that kind goes from now on. Deleted content that came before any element of the kind existed was
     * kept waiting, and is placed at the start of this one.
     */
    private fun enter(id: Int) {
        val node = new.nodes[id]
        val slot = new.slot(id)
        lastChildPosition[node.parent to node.level] = node.position
        lastEntered[slot] = id
        if (node.level == Level.TEXT) segments[id] = mutableListOf()
        waitingNodes.remove(slot)?.forEach(::deleteNode)
        waitingText.remove(slot)?.forEach(::deleteText)
    }

    /**
     * Adds a segment to a new text, joining it with the previous segment if they are of the same type.
     * Deleted text from different old texts is kept apart, since those texts were not next to each other.
     */
    private fun append(node: Int, segment: TextSegment, oldNode: Int? = null) {
        val pieces = segments.getValue(node)
        val previous = pieces.lastOrNull()?.segment
        val joined = when {
            previous is TextSegment.Unchanged && segment is TextSegment.Unchanged -> TextSegment.Unchanged(previous.startOffset, segment.endOffset)
            previous is TextSegment.Inserted && segment is TextSegment.Inserted -> TextSegment.Inserted(previous.startOffset, segment.endOffset)
            previous is TextSegment.Deleted && segment is TextSegment.Deleted && pieces.last().oldNode == oldNode -> TextSegment.Deleted(previous.text + segment.text)
            else -> null
        }
        if (joined != null) pieces[pieces.lastIndex] = Piece(joined, oldNode) else pieces += Piece(segment, oldNode)
    }

    /** Deleted text goes into the most recently opened new text of the same kind, at the current end of it. */
    private fun deleteText(t: Int) {
        val token = old.tokens[t]
        val slot = old.slot(token.node)
        val target = lastEntered[slot]
        if (target == null) {
            waitingText.getOrPut(slot) { mutableListOf() } += t
            return
        }
        append(target, TextSegment.Deleted(old.nodes[token.node].text.substring(token.start, token.end)), token.node)
    }

    /**
     * Places a whole deleted element in the most recently opened new element that can hold it, right after
     * the children that have been opened in it so far. The key is the position among those children.
     * ```
     *   old blocks:   A   B   C           B is deleted
     *   new blocks:   A   C
     *
     *   when the walk reaches B, only A has been opened (position 0)
     *   -> deletedBlocks[0 + 1] = [B]
     *
     *   unified view:   A
     *                   B   (deleted)
     *                   C
     * ```
     */
    private fun deleteNode(id: Int) {
        val node = old.nodes[id]
        val parentSlot = node.parent?.let(old::slot)
        val newParent = parentSlot?.let { lastEntered[it] }
        if (parentSlot != null && newParent == null) {
            waitingNodes.getOrPut(parentSlot) { mutableListOf() } += id
            return
        }
        val key = lastChildPosition[newParent to node.level]?.plus(1) ?: 0
        val parentIndex = newParent?.let { new.nodes[it].index }
        when (node.level) {
            Level.BLOCK -> deletedBlocks.getOrPut(key) { mutableListOf() }.add(node.element as EditV2.Block)
            Level.ITEM -> listBlockEdit(parentIndex!!.blockIndex).deletedItems.getOrPut(key) { mutableListOf() }.add(node.element as EditV2.Item)
            Level.COLUMN -> tableEdit(parentIndex!!.blockIndex).deletedColumnSpecs.getOrPut(key) { mutableListOf() }.add(node.element as EditV2.Block.Table.ColumnSpec)
            Level.ROW -> tableEdit(parentIndex!!.blockIndex).deletedRows.getOrPut(key) { mutableListOf() }.add(node.element as EditV2.Block.Table.Row)
            Level.CELL -> {
                val rowIndex = parentIndex as ContentIndexV2.TableRowIndex
                rowEdit(rowIndex.blockIndex, rowIndex.rowIndex).deletedCells.getOrPut(key) { mutableListOf() }.add(node.element as EditV2.Block.Table.Cell)
            }
            Level.TEXT -> {
                val (edit, contentPosition) = textOnlyEditFor(contentIndexIn(parentIndex!!, key))
                edit.deletedContent.getOrPut(contentPosition) { mutableListOf() }.add(node.element as EditV2.Text)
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
