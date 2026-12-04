package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.common.diff.shortestEditScript
import no.nav.pensjon.brev.skribenten.letter.v2.LetterTokensV2.Level
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.BlockEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.DeletedTextSegment
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.RowEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextOnlyEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextSegment

class EditLetterWordDiffV2 {

    fun diff(old: EditV2.Letter, new: EditV2.Letter): SplitDiffV2 = Alignment(old, new).splitDiff()

    fun unifiedDiff(old: EditV2.Letter, new: EditV2.Letter): UnifiedDiffV2 = UnifiedDiffBuilder(Alignment(old, new)).build()

    private class Run(val first: Int, val last: Int)

    private class Alignment(oldLetter: EditV2.Letter, newLetter: EditV2.Letter) {
        val old = LetterTokensV2.of(oldLetter)
        val new = LetterTokensV2.of(newLetter)
        val oldMatch = IntArray(old.tokens.size) { -1 }
        val newMatch = IntArray(new.tokens.size) { -1 }
        val newPartners: List<List<Int>>
        val oldPartners: List<List<Int>>

        init {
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

            val partners = ArrayList<List<Int>>(new.nodes.size)
            new.nodes.forEachIndexed { id, node -> partners += findPartners(id, node, partners) }
            newPartners = partners

            val inverse = List(old.nodes.size) { mutableListOf<Int>() }
            newPartners.forEachIndexed { id, olds -> olds.forEach { inverse[it] += id } }
            oldPartners = inverse
        }

        private fun findPartners(id: Int, node: LetterTokensV2.Node, partners: List<List<Int>>): List<Int> {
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

        fun insertRanges(node: Int): List<IntRange> {
            val words = new.wordTokens(node)
            return runs(new, newMatch, node).map { new.tokens[words[it.first]].start until new.tokens[words[it.last]].end }
        }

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

    private class PendingDelete(val commonPosition: Int, val order: Int, val text: String)

    private class UnifiedDiffBuilder(private val alignment: Alignment) {
        private val old = alignment.old
        private val new = alignment.new
        private val editedBlocks = mutableMapOf<Int, MutableBlockEdit>()
        private val deletedBlocks = mutableMapOf<Int, MutableList<EditV2.Block>>()
        private val deleted = BooleanArray(old.nodes.size)
        private val insertRanges = new.textNodes().associateWith { alignment.insertRanges(it) }
        private val pendingDeletes = mutableMapOf<Int, MutableList<PendingDelete>>()

        fun build(): UnifiedDiffV2 {
            old.nodes.forEachIndexed { id, node ->
                if (alignment.oldPartners[id].isEmpty()) {
                    val parentDeleted = node.parent?.let { deleted[it] } ?: false
                    deleted[id] = true
                    if (!parentDeleted) placeDeletedNode(id)
                }
            }
            old.textNodes().filterNot { deleted[it] }.forEach(::collectDeletedWords)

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

        private fun unchangedLengthBefore(node: Int, offset: Int): Int =
            offset - insertRanges.getValue(node).filter { it.last < offset }.sumOf { it.last + 1 - it.first }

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
