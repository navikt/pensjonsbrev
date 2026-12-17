package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.BlockIndex

/**
 * Flattens a letter into one long list of tokens, so that two letters can be compared with an ordinary
 * sequence diff instead of a tree diff.
 *
 * Every element in the letter (block, list item, table column, row, cell and text) becomes an [Element].
 * Each element writes one "start" token when it begins, followed by the tokens of everything inside it.
 * Text elements additionally split their text into words and whitespace, so the text tokens of an element,
 * put back together, give exactly the element's text. There are no "end" tokens: where an element ends
 * is implied by where the next start token at the same or a higher level appears.
 *
 * Elements are stored in the order they appear in the letter (parents before their children), and each
 * element remembers the range of tokens it covers ([Element.firstToken] until [Element.endToken]).
 *
 * Example:
 * ```
 *   Letter                         token  key                         belongs to
 *   |                              -----  --------------------------  ----------
 *   +- Paragraph            (A)      0    Start(BLOCK, TEXT)          A
 *   |  +- Literal "Hei du"  (B)      1    Start(TEXT, LITERAL/TEXT)   B
 *   |                                2    Text("Hei")                 B
 *   |                                3    Text(" ")                   B
 *   |                                4    Text("du")                  B
 *   +- ItemList             (C)      5    Start(BLOCK, LIST)          C
 *      +- Item              (D)      6    Start(ITEM)                 D
 *         +- Literal "Ja"   (E)      7    Start(TEXT, LITERAL/LIST)   E
 *                                    8    Text("Ja")                  E
 *
 *   Token ranges:  A = 0 until 5    C = 5 until 9    E = 7 until 9
 *                  B = 1 until 5    D = 6 until 9
 * ```
 */
internal class LetterTokensV2 private constructor(val tokens: List<Token>, val elements: List<Element>) {

    enum class Level { BLOCK, ITEM, COLUMN, ROW, CELL, TEXT }

    enum class BlockKind { TEXT, LIST, TABLE }

    enum class WordContext { TEXT, LIST, TABLE_HEADER, TABLE_BODY }

    /** What the diff compares: either the start of an element ([StartKey]) or a word or whitespace ([TextKey]). */
    sealed interface TokenKey

    /**
     * Marks the start of an element. Each level carries whatever must be equal for two elements to count as
     * "the same kind of thing": the block kind, a column's alignment and span, or a text's type and context.
     */
    sealed class StartKey(val level: Level) : TokenKey {
        data class Block(val kind: BlockKind) : StartKey(Level.BLOCK)
        data object Item : StartKey(Level.ITEM)
        data class Column(val alignment: EditV2.Block.Table.ColumnAlignment, val span: Int) : StartKey(Level.COLUMN)
        data object Row : StartKey(Level.ROW)
        data object Cell : StartKey(Level.CELL)
        data class Text(val type: EditV2.Text.Type, val context: WordContext) : StartKey(Level.TEXT)
    }

    /**
     * A word or a run of whitespace. The [context] is part of the key so that the same word in, say, a
     * paragraph and a table cell is not considered a match by the diff.
     * ```
     *   paragraph "Sum"   -> TextKey("Sum", TEXT)
     *   table cell "Sum"  -> TextKey("Sum", TABLE_BODY)      not equal, so never matched with each other
     * ```
     */
    data class TextKey(val value: String, val context: WordContext) : TokenKey

    /**
     * One entry in the flattened letter. Only [key] is used when comparing tokens; [element] tells which
     * element the token belongs to, and for text tokens [start]/[end] are the character offsets in its text.
     */
    class Token(val key: TokenKey, val element: Element, val start: Int = 0, val end: Int = 0) {
        val isStart: Boolean get() = key is StartKey
        val isWhitespace: Boolean get() = key is TextKey && key.value.isBlank()
        val isWord: Boolean get() = key is TextKey && key.value.isNotBlank()

        override fun equals(other: Any?): Boolean = other is Token && key == other.key
        override fun hashCode(): Int = key.hashCode()
        override fun toString(): String = key.toString()
    }

    /**
     * One element of the letter: a block, list item, table column, row, cell or text.
     *
     * [startKey] is the key of the element's start token, and tells its level. [index] is where the element
     * lives in the letter, [positionInParent] is its place among its siblings, and [parent] is the element
     * that contains it (null for blocks). [content] is the element itself from the letter model. [text] is
     * only filled in for texts. [firstToken] is the element's own start token, and [endToken] is the first
     * token that no longer belongs to the element or its children.
     */
    class Element(
        val startKey: StartKey,
        val index: ContentIndexV2,
        val positionInParent: Int,
        val parent: Element?,
        val content: Any,
        val text: String,
        val firstToken: Int,
    ) {
        var endToken: Int = firstToken + 1
            internal set

        val level: Level get() = startKey.level

        /**
         * What kind of element this is, as far as showing deleted content goes: its level, plus the block
         * kind for blocks and the word context for texts. A deleted list item, for example, can only be
         * shown inside a block of kind (BLOCK, LIST). Unlike [startKey], a text's type is left out, so deleted
         * literal text can still be shown in a variable's text.
         */
        val kind: Kind
            get() = when (startKey) {
                is StartKey.Block -> Kind(level, blockKind = startKey.kind)
                is StartKey.Text -> Kind(level, context = startKey.context)
                else -> Kind(level)
            }

        override fun toString(): String = "$level $index"
    }

    data class Kind(val level: Level, val blockKind: BlockKind? = null, val context: WordContext? = null)

    fun texts(): List<Element> = elements.filter { it.level == Level.TEXT }

    companion object {
        fun of(letter: EditV2.Letter): LetterTokensV2 = Builder().apply { letter.blocks.forEachIndexed { position, block -> block(position, block) } }.build()

        private val WORD_OR_WHITESPACE = Regex("\\S+|\\s+")
    }

    private class Builder {
        private val tokens = mutableListOf<Token>()
        private val elements = mutableListOf<Element>()

        fun build() = LetterTokensV2(tokens, elements)

        // Registers an element, writes its start token, lets [children] write everything inside it, and then
        // records where the element's tokens end.
        private fun element(startKey: StartKey, index: ContentIndexV2, position: Int, parent: Element?, content: Any, text: String = "", children: (Element) -> Unit = {}) {
            val element = Element(startKey, index, position, parent, content, text, tokens.size)
            elements += element
            tokens += Token(startKey, element)
            children(element)
            element.endToken = tokens.size
        }

        fun block(position: Int, block: EditV2.Block) {
            val index = BlockIndex(position)
            element(StartKey.Block(block.type.kind()), index, position, null, block) { blockElement ->
                when (block) {
                    is EditV2.Block.TextBlock ->
                        block.content.forEachIndexed { c, text -> text(index.withContentIndex(c), c, blockElement, text, WordContext.TEXT) }

                    is EditV2.Block.ListBlock ->
                        block.items.forEachIndexed { i, item ->
                            val itemIndex = index.withItemIndex(i)
                            element(StartKey.Item, itemIndex, i, blockElement, item) { itemElement ->
                                item.content.forEachIndexed { c, text -> text(itemIndex.withTextContentIndex(c), c, itemElement, text, WordContext.LIST) }
                            }
                        }

                    is EditV2.Block.Table -> {
                        block.header.colSpec.forEachIndexed { i, column ->
                            val columnIndex = index.withColumnSpecIndex(i)
                            element(StartKey.Column(column.alignment, column.span), columnIndex, i, blockElement, column) { columnElement ->
                                column.content.forEachIndexed { c, text -> text(columnIndex.withTextContentIndex(c), c, columnElement, text, WordContext.TABLE_HEADER) }
                            }
                        }
                        block.rows.forEachIndexed { r, row ->
                            val rowIndex = index.withRowIndex(r)
                            element(StartKey.Row, rowIndex, r, blockElement, row) { rowElement ->
                                row.cells.forEachIndexed { i, cell ->
                                    val cellIndex = rowIndex.withCellIndex(i)
                                    element(StartKey.Cell, cellIndex, i, rowElement, cell) { cellElement ->
                                        cell.content.forEachIndexed { c, text -> text(cellIndex.withTextContentIndex(c), c, cellElement, text, WordContext.TABLE_BODY) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        private fun text(index: ContentIndexV2, position: Int, parent: Element, text: EditV2.Text, context: WordContext) {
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
            element(StartKey.Text(text.type, context), index, position, parent, text, value) { textElement ->
                WORD_OR_WHITESPACE.findAll(value).forEach { tokens += Token(TextKey(it.value, context), textElement, it.range.first, it.range.last + 1) }
            }
        }
    }
}

internal fun EditV2.Block.Type.kind(): LetterTokensV2.BlockKind = when (this) {
    EditV2.Block.Type.TITLE2, EditV2.Block.Type.TITLE3, EditV2.Block.Type.TITLE4, EditV2.Block.Type.PARAGRAPH -> LetterTokensV2.BlockKind.TEXT
    EditV2.Block.Type.ITEM_LIST, EditV2.Block.Type.NUMBERED_LIST -> LetterTokensV2.BlockKind.LIST
    EditV2.Block.Type.TABLE -> LetterTokensV2.BlockKind.TABLE
}
