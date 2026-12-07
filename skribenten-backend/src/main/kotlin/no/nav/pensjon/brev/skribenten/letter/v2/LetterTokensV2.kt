package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.BlockIndex

/**
 * Flattens a letter into one long list of tokens, so that two letters can be compared with an ordinary
 * sequence diff instead of a tree diff.
 *
 * Every element in the letter (block, list item, table column, row, cell and text) becomes a [Node].
 * Each node writes one "start" token when it begins, followed by the tokens of everything inside it.
 * Text nodes additionally split their text into words and whitespace, so the text tokens of a node,
 * put back together, give exactly the node's text. There are no "end" tokens: where an element ends
 * is implied by where the next start token at the same or a higher level appears.
 *
 * Nodes are stored in the order they appear in the letter (parents before their children), and each node
 * remembers the range of tokens it covers ([Node.firstToken] until [Node.endToken]).
 *
 * Example:
 * ```
 *   Letter                            token  key                         owned by node
 *   |                                 -----  --------------------------  -------------
 *   +- Paragraph            (node 0)    0    Start(BLOCK, TEXT)          0
 *   |  +- Literal "Hei du"  (node 1)    1    Start(TEXT, LITERAL/TEXT)   1
 *   |                                   2    Text("Hei")                 1
 *   |                                   3    Text(" ")                   1
 *   |                                   4    Text("du")                  1
 *   +- ItemList             (node 2)    5    Start(BLOCK, LIST)          2
 *      +- Item              (node 3)    6    Start(ITEM)                 3
 *         +- Literal "Ja"   (node 4)    7    Start(TEXT, LITERAL/LIST)   4
 *                                       8    Text("Ja")                  4
 *
 *   Token ranges:  node 0 = 0 until 5    node 2 = 5 until 9    node 4 = 7 until 9
 *                  node 1 = 1 until 5    node 3 = 6 until 9
 * ```
 */
internal class LetterTokensV2 private constructor(val tokens: List<Token>, val nodes: List<Node>) {

    enum class Level { BLOCK, ITEM, COLUMN, ROW, CELL, TEXT }

    enum class BlockKind { TEXT, LIST, TABLE }

    enum class WordContext { TEXT, LIST, TABLE_HEADER, TABLE_BODY }

    /**
     * Marks the start of an element. [detail] holds whatever must be equal for two elements to count as
     * "the same kind of thing", e.g. the block kind, the text type and context, or a column's alignment and span.
     */
    data class StartKey(val level: Level, val detail: Any?)

    /**
     * A word or a run of whitespace. The [context] is part of the key so that the same word in, say, a
     * paragraph and a table cell is not considered a match by the diff.
     * ```
     *   paragraph "Sum"   -> TextKey("Sum", TEXT)
     *   table cell "Sum"  -> TextKey("Sum", TABLE_BODY)      not equal, so never matched with each other
     * ```
     */
    data class TextKey(val value: String, val context: WordContext)

    /**
     * One entry in the flattened letter. Only [key] is used when comparing tokens; [node] tells which node
     * the token belongs to, and for text tokens [start]/[end] are the character offsets in that node's text.
     */
    class Token(val key: Any, val node: Int, val start: Int = 0, val end: Int = 0) {
        val isStart: Boolean get() = key is StartKey
        val isWhitespace: Boolean get() = key is TextKey && key.value.isBlank()
        val isWord: Boolean get() = key is TextKey && !key.value.isBlank()

        override fun equals(other: Any?): Boolean = other is Token && key == other.key
        override fun hashCode(): Int = key.hashCode()
        override fun toString(): String = key.toString()
    }

    /**
     * One element of the letter.
     *
     * [index] is where the element lives in the letter, [position] is its place among its siblings, and
     * [parent] is the node id of the element that contains it (null for blocks). [text] and [context] are
     * only filled in for text nodes. [firstToken] is the node's own start token, and [endToken] is the
     * first token that no longer belongs to the node or its children.
     */
    class Node(
        val level: Level,
        val index: ContentIndexV2,
        val position: Int,
        val parent: Int?,
        val element: Any,
        val text: String,
        val context: WordContext?,
        val firstToken: Int,
    ) {
        var endToken: Int = firstToken + 1
            internal set
    }

    fun textNodes(): List<Int> = nodes.indices.filter { nodes[it].level == Level.TEXT }

    /**
     * What kind of container a node is, as far as placing deleted content goes: its level, plus the block
     * kind for blocks and the word context for texts. A deleted list item, for example, can only be shown
     * inside a node whose slot is (BLOCK, LIST).
     */
    fun slot(node: Int): Pair<Level, Any?> = nodes[node].let { n ->
        n.level to when (n.level) {
            Level.BLOCK -> (n.element as EditV2.Block).type.kind()
            Level.TEXT -> n.context
            else -> null
        }
    }

    companion object {
        fun of(letter: EditV2.Letter): LetterTokensV2 = Builder().apply { letter.blocks.forEachIndexed(::block) }.build()

        private val WORD_OR_WHITESPACE = Regex("\\S+|\\s+")
    }

    private class Builder {
        private val tokens = mutableListOf<Token>()
        private val nodes = mutableListOf<Node>()

        fun build() = LetterTokensV2(tokens, nodes)

        // Registers a node, writes its start token, lets [children] write everything inside it, and then
        // records where the node's tokens end.
        private fun node(level: Level, index: ContentIndexV2, position: Int, parent: Int?, element: Any, detail: Any?, text: String = "", context: WordContext? = null, children: (Int) -> Unit = {}) {
            val id = nodes.size
            nodes += Node(level, index, position, parent, element, text, context, tokens.size)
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
            // The text uses what the user sees: the edited text if there is one. It is split into words and
            // runs of whitespace, each keeping its character offsets, so together they cover the whole text.
            //
            //   "Hei, du  der"
            //    012345678901
            //   "Hei," 0 until 4   " " 4 until 5   "du" 5 until 7   "  " 7 until 9   "der" 9 until 12
            node(Level.TEXT, index, position, parent, text, text.type to context, value, context) { id ->
                WORD_OR_WHITESPACE.findAll(value).forEach { tokens += Token(TextKey(it.value, context), id, it.range.first, it.range.last + 1) }
            }
        }
    }
}

internal fun EditV2.Block.Type.kind(): LetterTokensV2.BlockKind = when (this) {
    EditV2.Block.Type.TITLE2, EditV2.Block.Type.TITLE3, EditV2.Block.Type.TITLE4, EditV2.Block.Type.PARAGRAPH -> LetterTokensV2.BlockKind.TEXT
    EditV2.Block.Type.ITEM_LIST, EditV2.Block.Type.NUMBERED_LIST -> LetterTokensV2.BlockKind.LIST
    EditV2.Block.Type.TABLE -> LetterTokensV2.BlockKind.TABLE
}
