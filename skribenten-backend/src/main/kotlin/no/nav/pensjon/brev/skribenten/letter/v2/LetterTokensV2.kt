package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.BlockIndex

/**
 * Flattens a letter into one long list of tokens, so that two letters can be compared with an ordinary
 * sequence diff instead of a tree diff.
 *
 * Every element in the letter (block, list item, table column, row, cell and text) becomes a [Node].
 * Each node writes one "start" token when it begins, followed by the tokens of everything inside it.
 * Text nodes additionally write one token per word. There are no "end" tokens: where an element ends is
 * implied by where the next start token at the same or a higher level appears.
 *
 * Nodes are stored in the order they appear in the letter (parents before their children), and each node
 * remembers the range of tokens it covers ([Node.firstToken] until [Node.endToken]).
 *
 * Example:
 * ```
 *   Letter                            token  key                     owned by node
 *   |                                 -----  ----------------------  -------------
 *   +- Paragraph            (node 0)    0    Start(BLOCK, TEXT)      0
 *   |  +- Literal "Hei du"  (node 1)    1    Start(TEXT, LITERAL)    1
 *   |                                   2    Word("Hei")             1
 *   |                                   3    Word("du")              1
 *   +- ItemList             (node 2)    4    Start(BLOCK, LIST)      2
 *      +- Item              (node 3)    5    Start(ITEM)             3
 *         +- Literal "Ja"   (node 4)    6    Start(TEXT, LITERAL)    4
 *                                       7    Word("Ja")              4
 *
 *   Token ranges:  node 0 = 0 until 4    node 2 = 4 until 8    node 4 = 6 until 8
 *                  node 1 = 1 until 4    node 3 = 5 until 8
 * ```
 */
internal class LetterTokensV2 private constructor(val tokens: List<Token>, val nodes: List<Node>) {

    enum class Level { BLOCK, ITEM, COLUMN, ROW, CELL, TEXT }

    enum class BlockKind { TEXT, LIST, TABLE }

    enum class WordContext { TEXT, LIST, TABLE_HEADER, TABLE_BODY }

    /**
     * Marks the start of an element. [detail] holds whatever must be equal for two elements to count as
     * "the same kind of thing", e.g. the block kind, the text type, or a column's alignment and span.
     */
    data class StartKey(val level: Level, val detail: Any?)

    /**
     * A single word. The [context] is part of the key so that the same word in, say, a paragraph and a
     * table cell is not considered a match by the diff.
     * ```
     *   paragraph "Sum"   -> WordKey("Sum", TEXT)
     *   table cell "Sum"  -> WordKey("Sum", TABLE_BODY)      not equal, so never matched with each other
     * ```
     */
    data class WordKey(val word: String, val context: WordContext)

    /**
     * One entry in the flattened letter. Only [key] is used when comparing tokens; [node] tells which node
     * the token belongs to, and for words [start]/[end] are the character offsets of the word in that
     * node's text.
     */
    class Token(val key: Any, val node: Int, val start: Int = 0, val end: Int = 0) {
        val isWord: Boolean get() = key is WordKey

        override fun equals(other: Any?): Boolean = other is Token && key == other.key
        override fun hashCode(): Int = key.hashCode()
        override fun toString(): String = key.toString()
    }

    /**
     * One element of the letter.
     *
     * [index] is where the element lives in the letter, [position] is its place among its siblings, and
     * [parent] is the node id of the element that contains it (null for blocks). [text] is only filled in
     * for text nodes. [firstToken] is the node's own start token, and [endToken] is the first token that no
     * longer belongs to the node or its children.
     */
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

    /** All nodes with the same parent and the same level as [node], in letter order, including [node] itself. */
    fun siblingsOf(node: Int): List<Int> = childrenByParent.getValue(nodes[node].parent to nodes[node].level)

    /** The ids of all word tokens inside [node], including words in its children. */
    fun wordTokens(node: Int): List<Int> = (nodes[node].firstToken + 1 until nodes[node].endToken).filter { tokens[it].isWord }

    /** Walks up from [node] (starting with the node itself) and returns the first node at [level], if any. */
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

        // Registers a node, writes its start token, lets [children] write everything inside it, and then
        // records where the node's tokens end.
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
            // The text uses what the user sees: the edited text if there is one. A word is any run of
            // non-whitespace characters, and each word keeps its character offsets in the text.
            //
            //   "Hei, du  der"
            //    012345678901
            //   Word("Hei,") 0 until 4   Word("du") 5 until 7   Word("der") 9 until 12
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
