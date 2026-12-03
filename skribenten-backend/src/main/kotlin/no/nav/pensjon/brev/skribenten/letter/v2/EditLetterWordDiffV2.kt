package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.common.diff.shortestEditScript
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2.Block
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2.Block.Table.Cell
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2.Block.Table.ColumnSpec
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2.Block.Table.Row
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2.Item
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2.Text
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.BlockEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.DeletedTextSegment
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.RowEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextOnlyEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextSegment

class EditLetterWordDiffV2 {

    fun diff(old: EditV2.Letter, new: EditV2.Letter): SplitDiffV2 {
        val split = SplitCollector()
        split.containers(old.blocks, new.blocks, ::blockKey, ::blockSimilarity) { o, oi, n, ni -> split.block(o, oi, n, ni) }
        return SplitDiffV2(split.inserts.toList(), split.deletes.toList())
    }

    fun unifiedDiff(old: EditV2.Letter, new: EditV2.Letter): UnifiedDiffV2 {
        val (editedBlocks, deletedBlocks) = containerEdits(old.blocks, new.blocks, ::blockKey, ::blockSimilarity, ::blockEdit)
        return UnifiedDiffV2(editedBlocks, deletedBlocks)
    }

    private class SplitCollector {
        val inserts = mutableListOf<DiffSegmentV2>()
        val deletes = mutableListOf<DiffSegmentV2>()

        fun <T : Any> containers(old: List<T>, new: List<T>, key: (T) -> Any, similarity: (T, T) -> Int?, visit: (T?, Int, T?, Int) -> Unit) {
            for (aligned in align(old, new, key, similarity)) {
                when (aligned) {
                    is Aligned.Deleted -> visit(aligned.old, aligned.oldIndex, null, -1)
                    is Aligned.Match -> if (!aligned.unchanged) visit(aligned.old, aligned.oldIndex, aligned.new, aligned.newIndex)
                }
            }
        }

        fun block(old: Block?, oldIndex: Int, new: Block?, newIndex: Int) {
            when (new ?: old) {
                is Block.TextBlock -> texts(
                    (old as? Block.TextBlock)?.content.orEmpty(), (new as? Block.TextBlock)?.content.orEmpty(),
                    { ContentIndexV2.BlockContentIndex(oldIndex, it) }, { ContentIndexV2.BlockContentIndex(newIndex, it) },
                )
                is Block.ListBlock -> containers((old as? Block.ListBlock)?.items.orEmpty(), (new as? Block.ListBlock)?.items.orEmpty(), ::itemKey, ::itemSimilarity) { o, oi, n, ni ->
                    texts(o?.content.orEmpty(), n?.content.orEmpty(), { ContentIndexV2.ItemContentIndex(oldIndex, oi, it) }, { ContentIndexV2.ItemContentIndex(newIndex, ni, it) })
                }
                is Block.Table -> {
                    val oldTable = old as? Block.Table
                    val newTable = new as? Block.Table
                    containers(oldTable?.header?.colSpec.orEmpty(), newTable?.header?.colSpec.orEmpty(), ::columnSpecKey, ::columnSpecSimilarity) { o, oi, n, ni ->
                        texts(o?.content.orEmpty(), n?.content.orEmpty(), { ContentIndexV2.ColumnSpecContentIndex(oldIndex, oi, it) }, { ContentIndexV2.ColumnSpecContentIndex(newIndex, ni, it) })
                    }
                    containers(oldTable?.rows.orEmpty(), newTable?.rows.orEmpty(), ::rowKey, ::rowSimilarity) { oldRow, ri, newRow, nri ->
                        containers(oldRow?.cells.orEmpty(), newRow?.cells.orEmpty(), ::cellKey, ::cellSimilarity) { o, oi, n, ni ->
                            texts(o?.content.orEmpty(), n?.content.orEmpty(), { ContentIndexV2.TableCellContentIndex(oldIndex, ri, oi, it) }, { ContentIndexV2.TableCellContentIndex(newIndex, nri, ni, it) })
                        }
                    }
                }
                null -> Unit
            }
        }

        private fun texts(old: List<Text>, new: List<Text>, oldIndex: (Int) -> ContentIndexV2, newIndex: (Int) -> ContentIndexV2) {
            containers(old, new, ::textKey, ::textSimilarity) { o, oi, n, ni ->
                val (insertSpans, deleteSpans) = wordDiff(o?.effectiveText().orEmpty(), n?.effectiveText().orEmpty())
                insertSpans.mapTo(inserts) { DiffSegmentV2(newIndex(ni), it.first, it.last + 1) }
                deleteSpans.mapTo(deletes) { DiffSegmentV2(oldIndex(oi), it.first, it.last + 1) }
            }
        }
    }

    private companion object {
        private val wordPattern = Regex("[^ ]+")

        fun Text.effectiveText(): String = if (this is Text.Literal) editedText ?: text else text
        fun Text.effectiveFontType(): EditV2.FontType = if (this is Text.Literal) editedFontType ?: fontType else fontType

        fun words(text: String): List<MatchResult> = wordPattern.findAll(text).toList()
        fun words(content: List<Text>): List<String> = content.flatMap { text -> words(text.effectiveText()).map { it.value } }

        fun wordDiff(old: String, new: String): Pair<List<IntRange>, List<IntRange>> {
            val oldWords = words(old)
            val newWords = words(new)
            val script = shortestEditScript(oldWords.map { it.value }, newWords.map { it.value })
            return spans(newWords, script.inserts.map { it.position }) to spans(oldWords, script.deletes.map { it.position })
        }

        fun spans(words: List<MatchResult>, changed: List<Int>): List<IntRange> {
            val runs = mutableListOf<IntRange>()
            for (position in changed.sorted()) {
                val last = runs.lastOrNull()
                runs += if (last != null && last.last + 1 == position) {
                    runs.removeAt(runs.lastIndex).first..position
                } else {
                    position..position
                }
            }
            return runs.map { words[it.first].range.first..words[it.last].range.last }
        }

        fun textKey(text: Text): Any = Triple(text.type, text.effectiveText(), text.effectiveFontType())
        fun itemKey(item: Item): Any = item.content.map(::textKey)
        fun columnSpecKey(spec: ColumnSpec): Any = Triple(spec.content.map(::textKey), spec.alignment, spec.span)
        fun cellKey(cell: Cell): Any = cell.content.map(::textKey)
        fun rowKey(row: Row): Any = row.cells.map(::cellKey)
        fun blockKey(block: Block): Any = when (block) {
            is Block.TextBlock -> Pair(BlockEdit.Type.TEXT, block.content.map(::textKey))
            is Block.ListBlock -> Pair(BlockEdit.Type.LIST, block.items.map(::itemKey))
            is Block.Table -> Triple(BlockEdit.Type.TABLE, block.header.colSpec.map(::columnSpecKey), block.rows.map(::rowKey))
        }

        fun textSimilarity(old: Text, new: Text): Int? =
            if (old.type == new.type && old.effectiveFontType() == new.effectiveFontType()) {
                commonWordCount(words(old.effectiveText()).map { it.value }, words(new.effectiveText()).map { it.value }).takeIf { it > 0 }
            } else {
                null
            }

        fun itemSimilarity(old: Item, new: Item): Int = commonWordCount(words(old.content), words(new.content))
        fun columnSpecSimilarity(old: ColumnSpec, new: ColumnSpec): Int = commonWordCount(words(old.content), words(new.content))
        fun cellSimilarity(old: Cell, new: Cell): Int = commonWordCount(words(old.content), words(new.content))
        fun rowSimilarity(old: Row, new: Row): Int = commonWordCount(old.cells.flatMap { words(it.content) }, new.cells.flatMap { words(it.content) })

        fun blockWords(block: Block): List<String> = when (block) {
            is Block.TextBlock -> words(block.content)
            is Block.ListBlock -> block.items.flatMap { words(it.content) }
            is Block.Table -> block.header.colSpec.flatMap { words(it.content) } + block.rows.flatMap { row -> row.cells.flatMap { words(it.content) } }
        }

        fun blockSimilarity(old: Block, new: Block): Int? =
            if (blockKind(old) == blockKind(new)) commonWordCount(blockWords(old), blockWords(new)) else null

        fun blockKind(block: Block): BlockEdit.Type = when (block) {
            is Block.TextBlock -> BlockEdit.Type.TEXT
            is Block.ListBlock -> BlockEdit.Type.LIST
            is Block.Table -> BlockEdit.Type.TABLE
        }

        fun <T : Any, E : Any> containerEdits(
            old: List<T>,
            new: List<T>,
            key: (T) -> Any,
            similarity: (T, T) -> Int?,
            edit: (T?, T) -> E?,
        ): Pair<Map<Int, E>, Map<Int, List<T>>> {
            val edits = mutableMapOf<Int, E>()
            val deleted = mutableMapOf<Int, MutableList<T>>()
            for (aligned in align(old, new, key, similarity)) {
                when (aligned) {
                    is Aligned.Deleted -> deleted.getOrPut(aligned.newPosition) { mutableListOf() }.add(aligned.old)
                    is Aligned.Match -> if (!aligned.unchanged) edit(aligned.old, aligned.new)?.let { edits[aligned.newIndex] = it }
                }
            }
            return edits to deleted
        }

        fun textEdit(old: Text?, new: Text): TextEdit? {
            val oldText = old?.effectiveText().orEmpty()
            val (inserts, deletes) = wordDiff(oldText, new.effectiveText())
            return TextEdit(
                inserts = inserts.map { TextSegment(it.first, it.last + 1) },
                deletes = deletes.map { DeletedTextSegment(it.first, it.last + 1, oldText.substring(it)) },
            ).takeIf { it.inserts.isNotEmpty() || it.deletes.isNotEmpty() }
        }

        fun textOnlyEdit(old: List<Text>, new: List<Text>): TextOnlyEdit? {
            val (textEdits, deletedContent) = containerEdits(old, new, ::textKey, ::textSimilarity, ::textEdit)
            return TextOnlyEdit(textEdits, deletedContent).takeIf { textEdits.isNotEmpty() || deletedContent.isNotEmpty() }
        }

        fun rowEdit(old: Row?, new: Row): RowEdit? {
            val (cellEdits, deletedCells) = containerEdits(old?.cells.orEmpty(), new.cells, ::cellKey, ::cellSimilarity) { o, n -> textOnlyEdit(o?.content.orEmpty(), n.content) }
            return RowEdit(cellEdits, deletedCells).takeIf { cellEdits.isNotEmpty() || deletedCells.isNotEmpty() }
        }

        fun blockEdit(old: Block?, new: Block): BlockEdit? = when (new) {
            is Block.TextBlock -> textOnlyEdit((old as? Block.TextBlock)?.content.orEmpty(), new.content)
                ?.let { BlockEdit.TextBlockEdit(it.textEdits, it.deletedContent) }

            is Block.ListBlock -> {
                val (itemEdits, deletedItems) = containerEdits((old as? Block.ListBlock)?.items.orEmpty(), new.items, ::itemKey, ::itemSimilarity) { o, n ->
                    textOnlyEdit(o?.content.orEmpty(), n.content)
                }
                BlockEdit.ListBlockEdit(itemEdits, deletedItems).takeIf { itemEdits.isNotEmpty() || deletedItems.isNotEmpty() }
            }

            is Block.Table -> {
                val oldTable = old as? Block.Table
                val (columnSpecEdits, deletedColumnSpecs) = containerEdits(oldTable?.header?.colSpec.orEmpty(), new.header.colSpec, ::columnSpecKey, ::columnSpecSimilarity) { o, n ->
                    textOnlyEdit(o?.content.orEmpty(), n.content)
                }
                val (rowEdits, deletedRows) = containerEdits(oldTable?.rows.orEmpty(), new.rows, ::rowKey, ::rowSimilarity, ::rowEdit)
                BlockEdit.TableEdit(columnSpecEdits, deletedColumnSpecs, rowEdits, deletedRows)
                    .takeIf { columnSpecEdits.isNotEmpty() || deletedColumnSpecs.isNotEmpty() || rowEdits.isNotEmpty() || deletedRows.isNotEmpty() }
            }
        }
    }
}
