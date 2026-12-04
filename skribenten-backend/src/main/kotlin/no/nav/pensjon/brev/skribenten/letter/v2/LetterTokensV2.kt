package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.BlockIndex

internal class LetterTokensV2 private constructor(val tokens: List<Token>, val nodes: List<Node>) {

    enum class Level { BLOCK, ITEM, COLUMN, ROW, CELL, TEXT }

    enum class BlockKind { TEXT, LIST, TABLE }

    enum class WordContext { TEXT, LIST, TABLE_HEADER, TABLE_BODY }

    data class StartKey(val level: Level, val detail: Any?)

    data class WordKey(val word: String, val context: WordContext)

    class Token(val key: Any, val node: Int, val start: Int = 0, val end: Int = 0) {
        val isWord: Boolean get() = key is WordKey

        override fun equals(other: Any?): Boolean = other is Token && key == other.key
        override fun hashCode(): Int = key.hashCode()
        override fun toString(): String = key.toString()
    }

    class Node(
        val level: Level,
        val index: ContentIndexV2,
        val position: Int,
        val parent: Int?,
        val element: Any,
        val text: String,
        val firstToken: Int,
    ) {
        var endToken: Int = firstToken + 1
            internal set
    }

    private val childrenByParent: Map<Pair<Int?, Level>, List<Int>> =
        nodes.indices.groupBy { nodes[it].parent to nodes[it].level }

    fun siblingsOf(node: Int): List<Int> = childrenByParent.getValue(nodes[node].parent to nodes[node].level)

    fun wordTokens(node: Int): List<Int> = (nodes[node].firstToken + 1 until nodes[node].endToken).filter { tokens[it].isWord }

    fun ancestorAt(node: Int, level: Level): Int? =
        generateSequence(node) { nodes[it].parent }.firstOrNull { nodes[it].level == level }

    fun textNodes(): List<Int> = nodes.indices.filter { nodes[it].level == Level.TEXT }

    companion object {
        fun of(letter: EditV2.Letter): LetterTokensV2 = Builder().apply { letter.blocks.forEachIndexed(::block) }.build()

        private val WORD = Regex("\\S+")
    }

    private class Builder {
        private val tokens = mutableListOf<Token>()
        private val nodes = mutableListOf<Node>()

        fun build() = LetterTokensV2(tokens, nodes)

        private fun node(level: Level, index: ContentIndexV2, position: Int, parent: Int?, element: Any, detail: Any?, text: String = "", children: (Int) -> Unit = {}) {
            val id = nodes.size
            nodes += Node(level, index, position, parent, element, text, tokens.size)
            tokens += Token(StartKey(level, detail), id)
            children(id)
            nodes[id].endToken = tokens.size
        }

        fun block(position: Int, block: EditV2.Block) {
            val index = BlockIndex(position)
            node(Level.BLOCK, index, position, null, block, block.type.kind()) { id ->
                when (block) {
                    is EditV2.Block.TextBlock ->
                        block.content.forEachIndexed { c, text -> textNode(index.withContentIndex(c), c, id, text, WordContext.TEXT) }

                    is EditV2.Block.ListBlock ->
                        block.items.forEachIndexed { i, item ->
                            val itemIndex = index.withItemIndex(i)
                            node(Level.ITEM, itemIndex, i, id, item, null) { itemId ->
                                item.content.forEachIndexed { c, text -> textNode(itemIndex.withTextContentIndex(c), c, itemId, text, WordContext.LIST) }
                            }
                        }

                    is EditV2.Block.Table -> {
                        block.header.colSpec.forEachIndexed { i, column ->
                            val columnIndex = index.withColumnSpecIndex(i)
                            node(Level.COLUMN, columnIndex, i, id, column, column.alignment to column.span) { columnId ->
                                column.content.forEachIndexed { c, text -> textNode(columnIndex.withTextContentIndex(c), c, columnId, text, WordContext.TABLE_HEADER) }
                            }
                        }
                        block.rows.forEachIndexed { r, row ->
                            val rowIndex = index.withRowIndex(r)
                            node(Level.ROW, rowIndex, r, id, row, null) { rowId ->
                                row.cells.forEachIndexed { i, cell ->
                                    val cellIndex = rowIndex.withCellIndex(i)
                                    node(Level.CELL, cellIndex, i, rowId, cell, null) { cellId ->
                                        cell.content.forEachIndexed { c, text -> textNode(cellIndex.withTextContentIndex(c), c, cellId, text, WordContext.TABLE_BODY) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        private fun textNode(index: ContentIndexV2, position: Int, parent: Int, text: EditV2.Text, context: WordContext) {
            val value = when (text) {
                is EditV2.Text.Literal -> text.editedText ?: text.text
                is EditV2.Text.Variable -> text.text
                is EditV2.Text.NewLine -> ""
            }
            node(Level.TEXT, index, position, parent, text, text.type, value) { id ->
                WORD.findAll(value).forEach { tokens += Token(WordKey(it.value, context), id, it.range.first, it.range.last + 1) }
            }
        }
    }
}

internal fun EditV2.Block.Type.kind(): LetterTokensV2.BlockKind = when (this) {
    EditV2.Block.Type.TITLE2, EditV2.Block.Type.TITLE3, EditV2.Block.Type.TITLE4, EditV2.Block.Type.PARAGRAPH -> LetterTokensV2.BlockKind.TEXT
    EditV2.Block.Type.ITEM_LIST, EditV2.Block.Type.NUMBERED_LIST -> LetterTokensV2.BlockKind.LIST
    EditV2.Block.Type.TABLE -> LetterTokensV2.BlockKind.TABLE
}
