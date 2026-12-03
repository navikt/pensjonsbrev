package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.common.EqualityBy
import no.nav.pensjon.brev.skribenten.common.diff.Change
import no.nav.pensjon.brev.skribenten.common.diff.DiffEntry
import no.nav.pensjon.brev.skribenten.common.diff.EditScript
import no.nav.pensjon.brev.skribenten.common.diff.ReplaceAwareEditScriptCursor
import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.BlockIndex
import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.ItemIndex
import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.TableCellIndex
import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.TableRowIndex
import no.nav.pensjon.brev.skribenten.letter.v2.EditLetterWordTokenizerV2.BlockKind
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2.FontType

class EditLetterWordTokenizerV2 : EditLetterTokenizerV2<EditLetterWordTokenizerV2.Token> {

    // Equality intentionally excludes id so that it doesn't affect the diff algorithm
    sealed interface Token {
        class Block(val id: Int?, val type: EditV2.Block.Type) : Token, EqualityBy<Block>(Block::type)

        sealed interface BlockChild : Token {
            val id: Int?
        }

        sealed interface TextContent : BlockChild

        class Item(override val id: Int?) : BlockChild, EqualityBy<Item>()

        class TableHeader(val id: Int?) : Token, EqualityBy<TableHeader>()
        class ColumnSpec(val id: Int?, val alignment: EditV2.Block.Table.ColumnAlignment, val span: Int) :
            Token, EqualityBy<ColumnSpec>(ColumnSpec::alignment, ColumnSpec::span)

        class Row(override val id: Int?) : BlockChild, EqualityBy<Row>()
        class Cell(val id: Int?) : Token, EqualityBy<Cell>()

        sealed class Text : TextContent, EqualityBy<Text>(Text::fontType, Text::blockKind) {
            abstract val fontType: FontType
            abstract val blockKind: BlockKind

            class Literal(override val id: Int?, override val fontType: FontType, override val blockKind: BlockKind = BlockKind.TEXT) : Text()
            class Variable(override val id: Int?, override val fontType: FontType, override val blockKind: BlockKind = BlockKind.TEXT) : Text()
        }

        class NewLine(override val id: Int?, val blockKind: BlockKind = BlockKind.TEXT) : TextContent, EqualityBy<NewLine>(NewLine::blockKind)
        data class Word(val word: String, val blockKind: BlockKind = BlockKind.TEXT) : Token
    }

    enum class BlockKind { TEXT, LIST, TABLE }

    override fun tokenize(letter: EditV2.Letter): List<Token> = Tokenizer(letter).build()

    override fun <R> parseTokens(editScript: EditScript<Token>, producer: DiffProducerV2<R>): R {
        val cursor = ReplaceAwareEditScriptCursor(editScript)
        val contentIndices = ReplaceAwareEditScriptCursor.StableIndexState()
        var insertBlockIdx = 0
        var deleteBlockIdx = 0
        var insertBlockIndex = BlockIndex(0)
        var deleteBlockIndex = BlockIndex(0)
        while (true) {
            val entry = cursor.consumeBlock() ?: break
            if (entry !is DiffEntry.Delete) {
                insertBlockIndex = BlockIndex(insertBlockIdx)
                contentIndices.resetInsertSide()
            }
            if (entry !is DiffEntry.Insert) {
                deleteBlockIndex = BlockIndex(deleteBlockIdx)
                contentIndices.resetDeleteSide()
            }
            entry.toChange { DiffProducerV2.BlockInfo(it.id, it.type) }?.let {
                producer.block(BlockIndex(insertBlockIdx), BlockIndex(deleteBlockIdx), it)
            }
            BlockParser(insertBlockIndex, deleteBlockIndex, cursor, producer, entry is DiffEntry.Insert).parse(contentIndices)
            if (entry !is DiffEntry.Delete) insertBlockIdx++
            if (entry !is DiffEntry.Insert) deleteBlockIdx++
        }
        require(!cursor.hasNext) { "Not all tokens were consumed, next: ${cursor.peek()}" }
        return producer.build()
    }

    private fun ReplaceAwareEditScriptCursor<Token>.consumeBlock(): DiffEntry<Token.Block>? {
        val insertPeek = insertCursor.peekBoth<Token.Block>()
        val deletePeek = deleteCursor.peekBoth<Token.Block>()
        if (insertPeek?.second != null && deletePeek?.second != null && insertPeek.first.type.kind() != deletePeek.first.type.kind()) {
            deleteCursor.requireAndConsume<Token.Block>()
            return DiffEntry.Delete(deletePeek.first)
        }
        return consumeIf<Token.Block>()
    }

    private class BlockParser(
        private val insertIndex: BlockIndex,
        private val deleteIndex: BlockIndex,
        private val cursor: ReplaceAwareEditScriptCursor<Token>,
        private val producer: DiffProducerV2<*>,
        private val insertedBlock: Boolean,
    ) {
        fun parse(contentIndices: ReplaceAwareEditScriptCursor.StableIndexState) {
            consumeTableHeader()
            cursor.forEachIndexedStable<Token.BlockChild>(contentIndices) { indices, entry ->
                when (entry.token) {
                    is Token.TextContent ->
                        consumeTextContent(
                            insertIndex.withContentIndex(indices.insertIndex),
                            deleteIndex.withContentIndex(indices.rawDeleteIndex),
                            deleteIndex.withContentIndex(indices.stableDeleteIndex),
                            entry.narrow(),
                        )

                    is Token.Item -> {
                        consumeItem(insertIndex.withItemIndex(indices.insertIndex), deleteIndex.withItemIndex(indices.rawDeleteIndex), entry.narrow())
                        false
                    }

                    is Token.Row -> {
                        consumeRow(insertIndex.withRowIndex(indices.insertIndex), deleteIndex.withRowIndex(indices.rawDeleteIndex), entry.narrow())
                        false
                    }
                }
            }
        }

        // Fires textContent for the whole node (Text or NewLine); for Text nodes, also diffs the words within it.
        //
        // A Text node's word-level diff must always be folded from the cursor (it can't be skipped, or its
        // "genuinely fully deleted" status decided, based on the content-level Change alone): Token.Text equality
        // only compares fontType (see Token.Text's EqualityBy), so the shortest edit script may pair this node
        // with an unrelated node elsewhere purely because their fontType matches, then classify it as content-level
        // Unchanged/Replace even though none of its actual words survive - or, conversely, classify it as a
        // content-level Delete while one of its words is, word-for-word, reused by an unrelated new node elsewhere
        // (e.g. old "beta gamma" being classified as a content-level Delete while its "beta" word is reused by new
        // "beta epsilon"). Only the resulting word-level changes reveal whether this node's text is genuinely,
        // entirely gone (in which case reporting its words individually would only duplicate the full node already
        // conveyed via the textContent Delete, so we suppress them) or whether some of its words survived elsewhere
        // (in which case the word-level segments are the only place that information is captured, so we emit them
        // instead of a textContent Delete). Similarly, a node that keeps some of its own words as-is (e.g. "hello
        // world" -> "hello", where "hello" survives Unchanged within this very node's fold) is not genuinely gone
        // either, even though the resulting changes are delete-only - hence the additional collector.hasUnchanged
        // check.
        //
        // insertIndex is decoy-corrected (see ReplaceAwareEditScriptCursor.StableIndices), so it's safe to use both
        // for the node's own textContent report (distinguishing leading/trailing siblings) and for nested
        // textSegment reporting (anchoring to an already-established position). deleteIndex/stableDeleteIndex keep
        // their original distinction: deleteIndex (this entry's own position) for the node's own report,
        // stableDeleteIndex (the last real position) for nested reporting - relevant when entry is a genuine Insert,
        // which doesn't itself consume any delete-side position.
        //
        // Returns whether this entry's insert-side pairing turned out to be a decoy (isWholeNodeGone despite the
        // entry's own classification suggesting otherwise, e.g. an ambiguous Unchanged/Replace match) - see
        // ReplaceAwareEditScriptCursor.forEachIndexedStable's doc for why the caller needs to know this.
        private fun consumeTextContent(
            insertIndex: ContentIndexV2,
            deleteIndex: ContentIndexV2,
            stableDeleteIndex: ContentIndexV2,
            entry: DiffEntry<Token.TextContent>,
        ): Boolean {
            when (entry.token) {
                is Token.NewLine -> {
                    entry.toChange { DiffProducerV2.TextContentInfo(it.id) }?.let { producer.textContent(insertIndex, deleteIndex, it) }
                    return false
                }

                is Token.Text -> {
                    val collector = cursor.fold(WordDiffCollector(), WordDiffCollector::addEntry)
                    val changes = collector.changes()
                    val isWholeNodeGone = when {
                        entry is DiffEntry.Insert || collector.hasUnchanged -> false
                        changes.isEmpty() -> entry is DiffEntry.Delete
                        else -> changes.all { it is Change.Delete }
                    }
                    if (isWholeNodeGone) {
                        producer.textContent(insertIndex, deleteIndex, Change.Delete(DiffProducerV2.TextContentInfo(entry.token.id)))
                    } else {
                        changes.forEach {
                            producer.textSegment(insertIndex, stableDeleteIndex, it, insertionOnlyAnchor = insertedBlock && it is Change.Insert)
                        }
                    }
                    return isWholeNodeGone && entry !is DiffEntry.Delete
                }
            }
        }

        private fun consumeItem(insertItemIndex: ItemIndex, deleteItemIndex: ItemIndex, entry: DiffEntry<Token.Item>) {
            entry.toChange { DiffProducerV2.ItemInfo(it.id) }?.let {
                producer.item(insertItemIndex, deleteItemIndex, it)
            }
            consumeTextOnlyContent(
                makeInsertIndex = insertItemIndex::withTextContentIndex,
                makeDeleteIndex = deleteItemIndex::withTextContentIndex,
            )
        }

        private fun consumeTableHeader() {
            cursor.consumeIf<Token.TableHeader>() ?: return
            cursor.forEachIndexed<Token.ColumnSpec> { insertColumnIdx, deleteColumnIdx, columnEntry ->
                val insertColumnIndex = insertIndex.withColumnSpecIndex(insertColumnIdx)
                val deleteColumnIndex = deleteIndex.withColumnSpecIndex(deleteColumnIdx)
                columnEntry.toChange { DiffProducerV2.ColumnSpecInfo(it.id, it.alignment, it.span) }?.let {
                    producer.columnSpec(insertColumnIndex, deleteColumnIndex, it)
                }
                consumeTextOnlyContent(
                    makeInsertIndex = insertColumnIndex::withTextContentIndex,
                    makeDeleteIndex = deleteColumnIndex::withTextContentIndex,
                )
            }
        }

        private fun consumeRow(insertRowIndex: TableRowIndex, deleteRowIndex: TableRowIndex, entry: DiffEntry<Token.Row>) {
            entry.toChange { DiffProducerV2.RowInfo(it.id) }?.let {
                producer.row(insertRowIndex, deleteRowIndex, it)
            }
            cursor.forEachIndexed<Token.Cell> { insertCellIdx, deleteCellIdx, cellEntry ->
                val insertCellIndex = insertRowIndex.withCellIndex(insertCellIdx)
                val deleteCellIndex = deleteRowIndex.withCellIndex(deleteCellIdx)
                cellEntry.toChange { DiffProducerV2.CellInfo(it.id) }?.let {
                    producer.cell(insertCellIndex, deleteCellIndex, it)
                }
                consumeCell(insertCellIndex, deleteCellIndex)
            }
        }

        private fun consumeCell(insertIndex: TableCellIndex, deleteIndex: TableCellIndex) =
            consumeTextOnlyContent(
                makeInsertIndex = insertIndex::withTextContentIndex,
                makeDeleteIndex = deleteIndex::withTextContentIndex,
            )

        private fun consumeTextOnlyContent(makeInsertIndex: (Int) -> ContentIndexV2, makeDeleteIndex: (Int) -> ContentIndexV2) =
            cursor.forEachIndexedStable<Token.TextContent> { indices, entry ->
                consumeTextContent(
                    makeInsertIndex(indices.insertIndex),
                    makeDeleteIndex(indices.rawDeleteIndex),
                    makeDeleteIndex(indices.stableDeleteIndex),
                    entry,
                )
            }
    }

    private class Tokenizer(letter: EditV2.Letter) : EditLetterVisitorV2<Token>(letter.blocks) {

        private var blockKind = BlockKind.TEXT

        override fun visit(block: EditV2.Block) {
            blockKind = block.type.kind()
            emit(Token.Block(block.id, block.type))
            super.visit(block)
        }

        override fun visit(item: EditV2.Item) {
            emit(Token.Item(item.id))
            super.visit(item)
        }

        override fun visit(header: EditV2.Block.Table.Header) {
            emit(Token.TableHeader(header.id))
            super.visit(header)
        }

        override fun visit(colSpec: EditV2.Block.Table.ColumnSpec) {
            emit(Token.ColumnSpec(colSpec.id, colSpec.alignment, colSpec.span))
            super.visit(colSpec)
        }

        override fun visit(row: EditV2.Block.Table.Row) {
            emit(Token.Row(row.id))
            super.visit(row)
        }

        override fun visit(cell: EditV2.Block.Table.Cell) {
            emit(Token.Cell(cell.id))
            super.visit(cell)
        }

        override fun visit(text: EditV2.Text.Literal) {
            emit(Token.Text.Literal(text.id, text.editedFontType ?: text.fontType, blockKind))
            emitWords(text.editedText ?: text.text)
            super.visit(text)
        }

        override fun visit(text: EditV2.Text.Variable) {
            emit(Token.Text.Variable(text.id, text.fontType, blockKind))
            emitWords(text.text)
            super.visit(text)
        }

        override fun visit(text: EditV2.Text.NewLine) {
            emit(Token.NewLine(text.id, blockKind))
            super.visit(text)
        }

        private fun emitWords(text: String) =
            text.split(' ').forEach { word -> emit(Token.Word(word, blockKind)) }
    }

    @ConsistentCopyVisibility
    private data class WordDiffCollector private constructor(
        private val inserts: RangeState,
        private val deletes: RangeState,
        // Tracks whether any of this node's own words were seen as Unchanged (i.e. genuinely still present,
        // as-is, in both old and new) - see consumeTextContent's doc for why this matters.
        val hasUnchanged: Boolean,
    ) {
        constructor() : this(RangeState(), RangeState(), false)

        fun addEntry(entry: DiffEntry<Token.Word>): WordDiffCollector = when (entry) {
            is DiffEntry.Insert -> copy(inserts = inserts.extend(entry.new.word))
            is DiffEntry.Delete -> copy(deletes = deletes.extend(entry.old.word))
            is DiffEntry.Replace -> copy(inserts = inserts.extend(entry.new.word), deletes = deletes.extend(entry.old.word))
            is DiffEntry.Unchanged -> copy(inserts = inserts.skip(entry.value.word), deletes = deletes.skip(entry.value.word), hasUnchanged = true)
        }

        fun changes(): List<Change<DiffProducerV2.TextSegment>> =
            inserts.segments().map { Change.Insert(it) } +
                    deletes.segments().map { Change.Delete(it) }

        private data class RangeState(
            private val textLength: Int = 0,
            private val current: DiffProducerV2.TextSegment? = null,
            private val completed: List<DiffProducerV2.TextSegment> = emptyList(),
        ) {
            private fun spaceLength() = if (textLength == 0) 0 else 1

            fun extend(word: String): RangeState {
                val wordStart = textLength + spaceLength()
                val newLength = wordStart + word.length
                return if (current?.endOffset == textLength)
                    copy(textLength = newLength, current = current.copy(endOffset = newLength, text = current.text + " " + word))
                else
                    copy(
                        textLength = newLength,
                        current = DiffProducerV2.TextSegment(wordStart, newLength, word),
                        completed = completed + listOfNotNull(current),
                    )
            }

            fun skip(word: String): RangeState =
                copy(textLength = textLength + spaceLength() + word.length)

            fun segments(): List<DiffProducerV2.TextSegment> = completed + listOfNotNull(current)
        }
    }
}

private fun EditV2.Block.Type.kind(): BlockKind = when (this) {
    EditV2.Block.Type.TITLE2, EditV2.Block.Type.TITLE3, EditV2.Block.Type.TITLE4, EditV2.Block.Type.PARAGRAPH -> BlockKind.TEXT
    EditV2.Block.Type.ITEM_LIST, EditV2.Block.Type.NUMBERED_LIST -> BlockKind.LIST
    EditV2.Block.Type.TABLE -> BlockKind.TABLE
}
