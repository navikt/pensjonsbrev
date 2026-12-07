package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.common.diff.shortestEditScript
import no.nav.pensjon.brev.skribenten.letter.v2.LetterTokensV2.Level
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.BlockEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.DeletedTextSegment
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.RowEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextOnlyEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextSegment

/**
 * Word-level diff between two V2 letters, typically the letter as rendered from the template ("old") and the
 * letter as edited by the caseworker ("new").
 *
 * How it works, in short:
 *  1. Both letters are flattened into token lists (see [LetterTokensV2]): one token for the start of every
 *     element, and one token per word.
 *  2. A standard shortest-edit-script diff is run on the two token lists. Tokens that are kept by the diff
 *     are "matched" between old and new; the rest are deleted (old only) or inserted (new only).
 *  3. Elements (blocks, items, rows, ...) are paired up between old and new, mostly by looking at where
 *     their matched words ended up.
 *  4. The result is presented either as a split diff (inserts marked in new, deletes marked in old) or as a
 *     unified diff (the new letter, with deleted elements and words placed where they used to be).
 */
class EditLetterWordDiffV2 {

    fun diff(old: EditV2.Letter, new: EditV2.Letter): SplitDiffV2 = Alignment(old, new).splitDiff()

    fun unifiedDiff(old: EditV2.Letter, new: EditV2.Letter): UnifiedDiffV2 = UnifiedDiffBuilder(Alignment(old, new)).build()

    /** A run of consecutive unmatched words, given as first and last position in a node's word list. */
    private class Run(val first: Int, val last: Int)

    /**
     * Works out which tokens and which elements correspond to each other in the old and new letter.
     *
     * [oldMatch] and [newMatch] map a token to its matching token on the other side, or -1 if the token
     * was deleted/inserted. [newPartners] lists, for every new node, the old nodes it corresponds to, and
     * [oldPartners] is the same relation seen from the old side. A node usually has zero or one partner,
     * but can have several when elements were merged or split (e.g. two paragraphs joined into one).
     * A node without partners was inserted (new side) or deleted (old side) as a whole.
     *
     * Example, old paragraph "Hei du" edited to "Hei dere":
     * ```
     *   token   old                       new
     *   0       Start(BLOCK, TEXT)  <-->  Start(BLOCK, TEXT)
     *   1       Start(TEXT, LITERAL)<-->  Start(TEXT, LITERAL)
     *   2       Word("Hei")         <-->  Word("Hei")
     *   3       Word("du")                Word("dere")
     *
     *   oldMatch = [0, 1, 2, -1]     "du" was deleted
     *   newMatch = [0, 1, 2, -1]     "dere" was inserted
     * ```
     */
    private class Alignment(oldLetter: EditV2.Letter, newLetter: EditV2.Letter) {
        val old = LetterTokensV2.of(oldLetter)
        val new = LetterTokensV2.of(newLetter)
        val oldMatch = IntArray(old.tokens.size) { -1 }
        val newMatch = IntArray(new.tokens.size) { -1 }
        val newPartners: List<List<Int>>
        val oldPartners: List<List<Int>>

        init {
            // The edit script only lists what was deleted and inserted. Walk both token lists side by side,
            // skipping those, and every pair of tokens left over is a match.
            val script = shortestEditScript(old.tokens, new.tokens)
            val deleted = script.deletes.mapTo(HashSet()) { it.position }
            val inserted = script.inserts.mapTo(HashSet()) { it.position }
            var i = 0
            var j = 0
            while (i < old.tokens.size || j < new.tokens.size) {
                when {
                    i in deleted -> i++
                    j in inserted -> j++
                    else -> {
                        oldMatch[i] = j
                        newMatch[j] = i
                        i++
                        j++
                    }
                }
            }

            // Nodes are in letter order, so a node's parent always gets its partners before the node itself.
            // findPartners relies on that.
            val partners = ArrayList<List<Int>>(new.nodes.size)
            new.nodes.forEach { node -> partners += findPartners(node, partners) }
            newPartners = partners

            val inverse = List(old.nodes.size) { mutableListOf<Int>() }
            newPartners.forEachIndexed { id, olds -> olds.forEach { inverse[it] += id } }
            oldPartners = inverse
        }

        /**
         * Finds the old nodes that a new node corresponds to.
         *
         * First choice: follow the node's matched words back to the old letter and take the old elements at
         * the same level that contain them. If a paragraph kept words from two old paragraphs, both are
         * partners.
         *
         * Fallback, for nodes with no matched words (empty text, a line break, or text where every word was
         * changed): if the node's own start token was matched, use the old node that owns that start token.
         * This is only accepted if the old node sits inside a partner of this node's parent, so we do not
         * pair elements across unrelated parents, and if the old node has no matched words of its own,
         * because then it already belongs to some other new node.
         *
         * Example, two paragraphs merged into one:
         * ```
         *   old:  P0 "Hei du."      P1 "Ha det."
         *              |   |              |   |
         *   new:  P0 "Hei du.             Ha det."
         *
         *   The words of new P0 come from old P0 and old P1, so newPartners[P0] = [P0, P1].
         * ```
         */
        private fun findPartners(node: LetterTokensV2.Node, partners: List<List<Int>>): List<Int> {
            val byWords = (node.firstToken until node.endToken)
                .filter { new.tokens[it].isWord && newMatch[it] >= 0 }
                .mapNotNull { old.ancestorAt(old.tokens[newMatch[it]].node, node.level) }
                .distinct()
                .sorted()
            if (byWords.isNotEmpty()) return byWords

            val matchedStart = newMatch[node.firstToken]
            if (matchedStart < 0) return emptyList()
            val candidate = old.tokens[matchedStart].node
            val parentMatches = node.parent == null || old.nodes[candidate].parent in partners[node.parent]
            return if (parentMatches && !hasMatchedWords(old, oldMatch, candidate)) listOf(candidate) else emptyList()
        }

        private fun hasMatchedWords(side: LetterTokensV2, match: IntArray, node: Int): Boolean =
            (side.nodes[node].firstToken until side.nodes[node].endToken).any { side.tokens[it].isWord && match[it] >= 0 }

        /**
         * Groups the unmatched words of [node] into runs of consecutive words, so "a b c" deleted together becomes one run.
         * ```
         *   word index:   0     1      2     3     4
         *   words:        Hei   kjaere gode  venn  du
         *   matched:      yes   no     no    yes   no
         *                       \_________/        \/
         *   runs:               Run(1, 2)          Run(4, 4)
         * ```
         */
        fun runs(side: LetterTokensV2, match: IntArray, node: Int): List<Run> {
            val result = mutableListOf<Run>()
            var first = -1
            val words = side.wordTokens(node)
            words.forEachIndexed { i, token ->
                if (match[token] < 0) {
                    if (first < 0) first = i
                } else if (first >= 0) {
                    result += Run(first, i - 1)
                    first = -1
                }
            }
            if (first >= 0) result += Run(first, words.size - 1)
            return result
        }

        /**
         * Character ranges of inserted text in a new text node. Each range goes from the start of the first
         * inserted word in a run to the end of the last, so the spaces between them are included.
         * ```
         *   Hei nye gode venn
         *   01234567890123456
         *       ++++++++          "nye gode" inserted -> range 4..11 (offsets 4 until 12)
         * ```
         */
        fun insertRanges(node: Int): List<IntRange> {
            val words = new.wordTokens(node)
            return runs(new, newMatch, node).map { new.tokens[words[it.first]].start until new.tokens[words[it.last]].end }
        }

        /**
         * Inserts are marked in the new letter's text and deletes in the old letter's text, each in its own offsets.
         * ```
         *   old:  Hei gamle venn          "gamle" deleted  -> DiffSegmentV2(old index, 4, 9)
         *             -----
         *   new:  Hei nye venn            "nye" inserted   -> DiffSegmentV2(new index, 4, 7)
         *             +++
         * ```
         */
        fun splitDiff(): SplitDiffV2 {
            val inserts = new.textNodes().flatMap { node ->
                insertRanges(node).map { DiffSegmentV2(new.nodes[node].index, it.first, it.last + 1) }
            }
            val deletes = old.textNodes().flatMap { node ->
                val words = old.wordTokens(node)
                runs(old, oldMatch, node).map {
                    DiffSegmentV2(old.nodes[node].index, old.tokens[words[it.first]].start, old.tokens[words[it.last]].end)
                }
            }
            return SplitDiffV2(inserts, deletes)
        }
    }

    /**
     * Deleted text waiting to be attached to a new text node.
     *
     * [commonPosition] is where the deleted text belongs, counted in characters of text that is unchanged
     * between old and new (inserted text is not counted). [order] keeps deletes at the same position in
     * their original order. [text] is the deleted text itself.
     */
    private class PendingDelete(val commonPosition: Int, val order: Int, val text: String)

    /**
     * Builds the unified view: the new letter, plus information about what was deleted and where to show it.
     *
     * Deleted elements (a whole block, item, row, cell, ...) are placed next to the nearest sibling that
     * still exists. Deleted words inside text that still exists are attached to the matching text in the new
     * letter, at the place where they used to be.
     *
     * Example:
     * ```
     *   old letter                 new letter                 unified view
     *   ----------                 ----------                 ------------
     *   P "Hei gamle venn"         P "Hei nye venn"           P "Hei [-gamle-] [+nye+] venn"
     *   P "Dette er borte"                                    [- P "Dette er borte" -]
     *   P "Ha det"                 P "Ha det"                 P "Ha det"
     * ```
     */
    private class UnifiedDiffBuilder(private val alignment: Alignment) {
        private val old = alignment.old
        private val new = alignment.new
        private val editedBlocks = mutableMapOf<Int, MutableBlockEdit>()
        private val deletedBlocks = mutableMapOf<Int, MutableList<EditV2.Block>>()
        private val deleted = BooleanArray(old.nodes.size)
        private val insertRanges = new.textNodes().associateWith { alignment.insertRanges(it) }
        private val pendingDeletes = mutableMapOf<Int, MutableList<PendingDelete>>()

        fun build(): UnifiedDiffV2 {
            // An old element with no partner in the new letter was deleted. If its parent was deleted too, it
            // is already shown as part of the parent, so only the topmost deleted element is placed.
            // This works because parents come before their children in the node list.
            //
            //   old: ItemList            new: (gone)        ItemList has no partner -> placed as a deleted block
            //        +- Item "a"                            Item "a" has no partner, but its parent is already
            //        +- Item "b"                            deleted, so it is not placed separately
            old.nodes.forEachIndexed { id, node ->
                if (alignment.oldPartners[id].isEmpty()) {
                    val parentDeleted = node.parent?.let { deleted[it] } ?: false
                    deleted[id] = true
                    if (!parentDeleted) placeDeletedNode(id)
                }
            }
            old.textNodes().filterNot { deleted[it] }.forEach(::collectDeletedWords)

            // Every new text node with inserted or deleted words gets a TextEdit at its place in the letter.
            new.textNodes().forEach { node ->
                val inserts = insertRanges.getValue(node).map { TextSegment(it.first, it.last + 1) }
                val deletes = deletedSegments(node)
                if (inserts.isNotEmpty() || deletes.isNotEmpty()) {
                    val (edit, position) = textOnlyEditFor(new.nodes[node].index)
                    edit.textEdits[position] = MutableTextEdit().apply {
                        this.inserts += inserts
                        this.deletes += deletes
                    }
                }
            }

            return UnifiedDiffV2(
                editedBlocks = editedBlocks.mapValues { it.value.build() },
                deletedBlocks = deletedBlocks.mapValues { it.value.toList() },
            )
        }

        /**
         * Decides where in the new letter a deleted element should be shown.
         *
         * Look among the element's old siblings for the closest one before it that still exists, and place
         * the deleted element right after that sibling's counterpart in the new letter. If there is none,
         * use the closest existing sibling after it and place the element right before that one. If no
         * sibling survived, place it first inside the new counterpart of its old parent.
         *
         * The resulting key is the position in the new parent's child list where the deleted element should
         * appear. The element is then stored in the map that matches its level (deleted blocks, items, ...).
         * ```
         *   old blocks:   0:A   1:B   2:C           B has no partner
         *   new blocks:   0:A   1:C
         *
         *   closest surviving sibling before B is A, which is at position 0 in the new letter
         *   -> deletedBlocks[0 + 1] = [B]
         *
         *   unified view:   A
         *                   B   (deleted)
         *                   C
         *
         *   If B had been first (old: B A C), there is no surviving sibling before it, so the one after it
         *   is used instead: A is at position 0 -> deletedBlocks[0] = [B], shown before A.
         * ```
         */
        private fun placeDeletedNode(id: Int) {
            val node = old.nodes[id]
            val siblings = old.siblingsOf(id)
            val position = siblings.indexOf(id)
            val previous = siblings.subList(0, position).lastOrNull { alignment.oldPartners[it].isNotEmpty() }
            val next = siblings.subList(position + 1, siblings.size).firstOrNull { alignment.oldPartners[it].isNotEmpty() }
            val (newParent, key) = when {
                previous != null -> new.nodes[alignment.oldPartners[previous].last()].let { it.parent to it.position + 1 }
                next != null -> new.nodes[alignment.oldPartners[next].first()].let { it.parent to it.position }
                else -> node.parent?.let { alignment.oldPartners[it].first() } to 0
            }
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

        /**
         * Finds the deleted words in an old text that still exists, and decides which new text node and
         * which position each run of deleted words belongs to.
         *
         * The position is found from a nearby word that was kept ("anchor"):
         *  - If a kept word comes before the deleted run, the run goes after that word, plus the same gap
         *    (usually a space) that separated them in the old text.
         *  - Otherwise, if a kept word comes after the run, the run goes before that word, minus the gap.
         *  - If no word in the text was kept, the run goes into the text's first new counterpart, at the same
         *    offset it had in the old text.
         *
         * Positions are counted in unchanged text only (see [unchangedLengthBefore]), so inserted words in the
         * new text do not push the deleted words out of place.
         * ```
         *   old:  Hei gamle venn
         *         0123456789
         *             -----        deleted run "gamle" at 4 until 9, kept word before it is "Hei" (ends at 3)
         *
         *   new:  Hei nye venn
         *             +++          "Hei" was matched to "Hei" in the new text, which also ends at 3
         *
         *   unchanged text before offset 3 in new   = 3
         *   gap between "Hei" and "gamle" in old    = 4 - 3 = 1
         *   commonPosition                          = 3 + 1 = 4
         * ```
         */
        private fun collectDeletedWords(node: Int) {
            val words = old.wordTokens(node)
            val text = old.nodes[node].text
            alignment.runs(old, alignment.oldMatch, node).forEach { run ->
                val first = old.tokens[words[run.first]]
                val last = old.tokens[words[run.last]]
                val previous = words.subList(0, run.first).lastOrNull { alignment.oldMatch[it] >= 0 }
                val next = words.subList(run.last + 1, words.size).firstOrNull { alignment.oldMatch[it] >= 0 }
                val (target, commonPosition) = when {
                    previous != null -> {
                        val anchor = new.tokens[alignment.oldMatch[previous]]
                        anchor.node to unchangedLengthBefore(anchor.node, anchor.end) + (first.start - old.tokens[previous].end)
                    }
                    next != null -> {
                        val anchor = new.tokens[alignment.oldMatch[next]]
                        anchor.node to maxOf(0, unchangedLengthBefore(anchor.node, anchor.start) - (old.tokens[next].start - last.end))
                    }
                    else -> alignment.oldPartners[node].first() to first.start
                }
                pendingDeletes.getOrPut(target) { mutableListOf() } += PendingDelete(commonPosition, words[run.first], text.substring(first.start, last.end))
            }
        }

        /**
         * How many characters before [offset] in a new text node are not part of an insert.
         * ```
         *   Hei nye venn
         *   012345678901
         *       +++           insert 4..6 (3 characters)
         *           ^         offset 8 ("venn")
         *   unchangedLengthBefore(offset = 8) = 8 - 3 = 5
         * ```
         */
        private fun unchangedLengthBefore(node: Int, offset: Int): Int =
            offset - insertRanges.getValue(node).filter { it.last < offset }.sumOf { it.last + 1 - it.first }

        /**
         * Turns the pending deletes for a new text node into final segments.
         *
         * The offsets of a deleted segment are counted in a text made of the unchanged text plus the deleted
         * text, without the inserted text. Each delete is therefore shifted right by the length of all deleted
         * text placed before it. Deletes at the same position keep their original order.
         * ```
         *   pending deletes (commonPosition, text):   (4, "d")  (2, "b")
         *   sorted by position:                       (2, "b")  (4, "d")
         *
         *   "b": start = 2 + 0        = 2  -> DeletedTextSegment(2, 3, "b")
         *   "d": start = 4 + len("b") = 5  -> DeletedTextSegment(5, 6, "d")
         * ```
         */
        private fun deletedSegments(node: Int): List<DeletedTextSegment> {
            var deletedBefore = 0
            return pendingDeletes[node].orEmpty()
                .sortedWith(compareBy(PendingDelete::commonPosition, PendingDelete::order))
                .map { pending ->
                    val start = pending.commonPosition + deletedBefore
                    deletedBefore += pending.text.length
                    DeletedTextSegment(start, start + pending.text.length, pending.text)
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
        val textEdits = mutableMapOf<Int, MutableTextEdit>()
        val deletedContent = mutableMapOf<Int, MutableList<EditV2.Text>>()

        fun build() = TextOnlyEdit(
            textEdits = textEdits.mapValues { it.value.build() },
            deletedContent = deletedContent.mapValues { it.value.toList() },
        )
    }

    private class MutableTextEdit {
        val inserts = mutableListOf<TextSegment>()
        val deletes = mutableListOf<DeletedTextSegment>()

        fun build() = TextEdit(inserts.toList(), deletes.toList())
    }
}
