package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.BlockEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.RowEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextOnlyEdit
import no.nav.pensjon.brev.skribenten.letter.v2.UnifiedDiffV2.TextSegment
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EditLetterWordUnifiedDiffV2Test {

    private val wordDiff = EditLetterWordDiffV2()

    @Test
    fun `no change produces empty editedBlocks and deletedBlocks`() {
        val letter = editedLetter { paragraph { literal(text = "hello world") } }
        val diff = unifiedDiff(letter, letter)
        assertEquals(emptyMap<Int, BlockEdit>(), diff.editedBlocks)
        assertEquals(emptyMap<Int, List<EditV2.Block>>(), diff.deletedBlocks)
    }

    @Test
    fun `changed word produces insert and delete in the TextEdit for that content`() {
        val old = editedLetter { paragraph { literal(text = "hello world") } }
        val new = editedLetter { paragraph { literal(text = "hello goodbye") } }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(0 to textBlockEdit(unchanged(0, 6), deleted("world"), inserted(6, 13))),
            diff.editedBlocks,
        )
        assertEquals(emptyMap<Int, List<EditV2.Block>>(), diff.deletedBlocks)
    }

    @Test
    fun `added word produces insert and no delete`() {
        val old = editedLetter { paragraph { literal(text = "hello") } }
        val new = editedLetter { paragraph { literal(text = "hello world") } }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(0 to textBlockEdit(unchanged(0, 5), inserted(5, 11))),
            diff.editedBlocks,
        )
    }

    @Test
    fun `removed word produces no insert and delete with text`() {
        val old = editedLetter { paragraph { literal(text = "hello world") } }
        val new = editedLetter { paragraph { literal(text = "hello") } }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(0 to textBlockEdit(unchanged(0, 5), deleted(" world"))),
            diff.editedBlocks,
        )
    }

    @Test
    fun `consecutive changed words are merged into one delete segment with combined text`() {
        val old = editedLetter { paragraph { literal(text = "hello foo bar") } }
        val new = editedLetter { paragraph { literal(text = "hello aaa bbb") } }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(0 to textBlockEdit(unchanged(0, 6), deleted("foo bar"), inserted(6, 13))),
            diff.editedBlocks,
        )
    }

    @Test
    fun `changed word in item list produces delete in the item's TextOnlyEdit`() {
        val old = editedLetter { itemList { item { literal(text = "hello world") } } }
        val new = editedLetter { itemList { item { literal(text = "hello goodbye") } } }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(
                0 to BlockEdit.ListBlockEdit(
                    itemEdits = mapOf(0 to textOnlyEdit(unchanged(0, 6), deleted("world"), inserted(6, 13))),
                    deletedItems = emptyMap(),
                ),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `changed word in table body cell produces delete in the cell's TextOnlyEdit`() {
        val old = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row { cell { literal(text = "hello world") } }
            }
        }
        val new = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row { cell { literal(text = "hello goodbye") } }
            }
        }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(
                0 to tableEdit(
                    rowEdits = mapOf(
                        0 to RowEdit(
                            cellEdits = mapOf(0 to textOnlyEdit(unchanged(0, 6), deleted("world"), inserted(6, 13))),
                            deletedCells = emptyMap(),
                        ),
                    ),
                ),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `changed word in table header produces edit in the column spec's TextOnlyEdit`() {
        val old = editedLetter {
            table {
                header { colSpec { literal(text = "hello world") } }
                row { cell { literal(text = "body") } }
            }
        }
        val new = editedLetter {
            table {
                header { colSpec { literal(text = "hello goodbye") } }
                row { cell { literal(text = "body") } }
            }
        }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(0 to tableEdit(columnSpecEdits = mapOf(0 to textOnlyEdit(unchanged(0, 6), deleted("world"), inserted(6, 13))))),
            diff.editedBlocks,
        )
    }

    @Test
    fun `entirely deleted block is embedded in deletedBlocks at its unified position`() {
        val old = editedLetter {
            paragraph(id = 1) {
                literal(text = "abcdefg")
            }
            paragraph(id = 2) {
                literal(text = "hijklmn")
            }
            paragraph(id = 3) {
                literal(text = "opqrstu vwxyz")
            }
        }
        val new = editedLetter {
            paragraph(id = 2) {
                literal(text = "hijklmn")
            }
            paragraph(id = 3) {
                literal(text = "opqrstu")
            }
        }
        val diff = unifiedDiff(old, new)

        // block id=1 is entirely deleted; it retains its unified position (blockIndex 0), since it's the
        // first block in the merged view. block id=2 is unchanged, so it produces no editedBlocks entry.
        assertEquals(mapOf(0 to listOf(old.blocks[0])), diff.deletedBlocks)
        // block id=3 survives at blockIndex 1 in `new`, with "vwxyz" removed from its text.
        assertEquals(
            mapOf(1 to textBlockEdit(unchanged(0, 7), deleted(" vwxyz"))),
            diff.editedBlocks,
        )
    }

    @Test
    fun `entirely deleted content within a block is embedded in deletedContent at its unified position`() {
        // Old contentIndex: 0="alpha" (entirely deleted), 1=NewLine (entirely deleted), 2="beta gamma"
        // New contentIndex: 0="beta epsilon"
        val old = editedLetter {
            paragraph {
                literal(text = "alpha")
                newLine()
                literal(text = "beta gamma")
            }
        }
        val new = editedLetter {
            paragraph {
                literal(text = "beta epsilon")
            }
        }
        val diff = unifiedDiff(old, new)
        val oldContent = (old.blocks[0] as EditV2.Block.Paragraph).content

        // "beta epsilon" is the only content in the new block, so it - and everything sharing its unified
        // position - must use contentIndex 0, since there is no contentIndex 1 in the new document.
        assertEquals(
            mapOf(
                0 to textBlockEdit(
                    // "gamma" -> "epsilon" is a word-level change within the still-existing "beta ..." literal
                    unchanged(0, 5),
                    deleted("gamma"),
                    inserted(5, 12),
                    // "alpha" and the NewLine are entirely deleted content, embedded in full, retaining their
                    // unified position (contentIndex 0) rather than their old-document position (0 and 1)
                    deletedContent = mapOf(0 to listOf(oldContent[0], oldContent[1])),
                ),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `entirely deleted content within an item is embedded in deletedContent at its unified position`() {
        val old = editedLetter {
            itemList {
                item {
                    literal(text = "alpha")
                    newLine()
                    literal(text = "beta gamma")
                }
            }
        }
        val new = editedLetter {
            itemList {
                item {
                    literal(text = "beta epsilon")
                }
            }
        }
        val diff = unifiedDiff(old, new)
        val oldItemContent = (old.blocks[0] as EditV2.Block.ItemList).items[0].content

        assertEquals(
            mapOf(
                0 to BlockEdit.ListBlockEdit(
                    itemEdits = mapOf(
                        0 to textOnlyEdit(
                            unchanged(0, 5),
                            deleted("gamma"),
                            inserted(5, 12),
                            deletedContent = mapOf(0 to listOf(oldItemContent[0], oldItemContent[1])),
                        ),
                    ),
                    deletedItems = emptyMap(),
                ),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `entirely deleted content within a table cell is embedded in deletedContent at its unified position`() {
        val old = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row {
                    cell {
                        literal(text = "alpha")
                        newLine()
                        literal(text = "beta gamma")
                    }
                }
            }
        }
        val new = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row {
                    cell {
                        literal(text = "beta epsilon")
                    }
                }
            }
        }
        val diff = unifiedDiff(old, new)
        val oldCellContent = (old.blocks[0] as EditV2.Block.Table).rows[0].cells[0].content

        assertEquals(
            mapOf(
                0 to tableEdit(
                    rowEdits = mapOf(
                        0 to RowEdit(
                            cellEdits = mapOf(
                                0 to textOnlyEdit(
                                    unchanged(0, 5),
                                    deleted("gamma"),
                                    inserted(5, 12),
                                    deletedContent = mapOf(0 to listOf(oldCellContent[0], oldCellContent[1])),
                                ),
                            ),
                            deletedCells = emptyMap(),
                        ),
                    ),
                ),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `succeeding entire container deletions are correctly tracked at their unified positions`() {
        val old = editedLetter {
            title2 { literal(text = "alpha") }
            paragraph {
                literal(text = "beta")
                literal(text = "epsilon")
            }
            paragraph { literal(text = "hello") }
        }
        val new = editedLetter {
            paragraph {
                literal(text = "beta")
            }
            paragraph { literal(text = "hello") }
        }
        val diff = unifiedDiff(old, new)
        assertThat(diff.deletedBlocks[0]).contains(old.blocks[0])
        // "epsilon" is a trailing delete relative to the surviving "beta" (unified index 0), so it is correctly
        // attributed to unified index 1 - one past "beta" - rather than colliding with a leading delete at index 0.
        assertThat((diff.editedBlocks[0] as BlockEdit.TextBlockEdit).deletedContent[1])
            .contains((old.blocks[1] as EditV2.Block.Paragraph).content[1])
    }

    @Test
    fun `deletedContent distinguishes a leading delete from a trailing delete relative to the same survivor`() {
        // NewLine sits before the surviving "def" - a leading delete, sharing unified position 0 with "abc".
        val oldLeading = editedLetter {
            paragraph {
                literal(text = "abc")
                newLine()
                variable(text = "def")
            }
        }
        // NewLine sits after the surviving "def" - a trailing delete, at unified position 1 (one past "def").
        val oldTrailing = editedLetter {
            paragraph {
                literal(text = "abc")
                variable(text = "def")
                newLine()
            }
        }
        val new = editedLetter {
            paragraph {
                variable(text = "def")
            }
        }

        val leadingDiff = unifiedDiff(oldLeading, new)
        val leadingContent = (oldLeading.blocks[0] as EditV2.Block.Paragraph).content
        assertEquals(
            mapOf(0 to listOf(leadingContent[0], leadingContent[1])),
            (leadingDiff.editedBlocks[0] as BlockEdit.TextBlockEdit).deletedContent,
        )

        val trailingDiff = unifiedDiff(oldTrailing, new)
        val trailingContent = (oldTrailing.blocks[0] as EditV2.Block.Paragraph).content
        assertEquals(
            mapOf(0 to listOf(trailingContent[0]), 1 to listOf(trailingContent[2])),
            (trailingDiff.editedBlocks[0] as BlockEdit.TextBlockEdit).deletedContent,
        )
    }

    @Test
    fun `ItemList changed to NumberedList keeps word level edits in the ListBlockEdit`() {
        val old = editedLetter { itemList(id = 1) { item(id = 2) { literal(id = 3, text = "hello world") } } }
        val new = editedLetter { numberedList(id = 1) { item(id = 2) { literal(id = 3, text = "hello goodbye") } } }
        val diff = unifiedDiff(old, new)
        assertEquals(emptyMap<Int, List<EditV2.Block>>(), diff.deletedBlocks)
        assertEquals(
            mapOf(
                0 to BlockEdit.ListBlockEdit(
                    itemEdits = mapOf(0 to textOnlyEdit(unchanged(0, 6), deleted("world"), inserted(6, 13))),
                    deletedItems = emptyMap(),
                ),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `block changed to a different kind shows the old block as deleted and only inserts in the new block`() {
        val old = editedLetter { paragraph { literal(text = "hello") } }
        val new = editedLetter { itemList { item { literal(text = "world") } } }
        val diff = unifiedDiff(old, new)
        assertEquals(mapOf(0 to listOf(old.blocks[0])), diff.deletedBlocks)
        assertEquals(
            mapOf(
                0 to BlockEdit.ListBlockEdit(
                    itemEdits = mapOf(0 to textOnlyEdit(inserted(0, 5))),
                    deletedItems = emptyMap(),
                ),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `table replaced by paragraph shows the table as deleted and only inserts in the paragraph`() {
        val old = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row { cell { literal(text = "body") } }
            }
        }
        val new = editedLetter { paragraph { literal(text = "hello") } }
        val diff = unifiedDiff(old, new)
        assertEquals(mapOf(0 to listOf(old.blocks[0])), diff.deletedBlocks)
        assertEquals(mapOf(0 to textBlockEdit(inserted(0, 5))), diff.editedBlocks)
    }

    @Test
    fun `inserted list block produces inserts in a ListBlockEdit at its position`() {
        val old = editedLetter {
            paragraph { literal(text = "before") }
            paragraph { literal(text = "after") }
        }
        val new = editedLetter {
            paragraph { literal(text = "before") }
            itemList { item { literal(text = "new item") } }
            paragraph { literal(text = "after") }
        }
        val diff = unifiedDiff(old, new)
        assertEquals(emptyMap<Int, List<EditV2.Block>>(), diff.deletedBlocks)
        assertEquals(
            mapOf(
                1 to BlockEdit.ListBlockEdit(
                    itemEdits = mapOf(0 to textOnlyEdit(inserted(0, 8))),
                    deletedItems = emptyMap(),
                ),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `deleted list block is embedded in deletedBlocks at its unified position`() {
        val old = editedLetter {
            paragraph { literal(text = "before") }
            numberedList { item { literal(text = "old item") } }
            paragraph { literal(text = "after") }
        }
        val new = editedLetter {
            paragraph { literal(text = "before") }
            paragraph { literal(text = "after") }
        }
        val diff = unifiedDiff(old, new)
        assertEquals(mapOf(1 to listOf(old.blocks[1])), diff.deletedBlocks)
        assertEquals(emptyMap<Int, BlockEdit>(), diff.editedBlocks)
    }

    @Test
    fun `deleted trailing item is embedded in deletedItems at its unified position`() {
        val old = editedLetter {
            itemList {
                item { literal(text = "first") }
                item { literal(text = "second") }
            }
        }
        val new = editedLetter {
            itemList {
                item { literal(text = "first") }
            }
        }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(0 to BlockEdit.ListBlockEdit(itemEdits = emptyMap(), deletedItems = mapOf(1 to listOf((old.blocks[0] as EditV2.Block.ItemList).items[1])))),
            diff.editedBlocks,
        )
    }

    @Test
    fun `inserted table row produces inserts in the row's cell edits`() {
        val old = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row { cell { literal(text = "first") } }
            }
        }
        val new = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row { cell { literal(text = "first") } }
                row { cell { literal(text = "second") } }
            }
        }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(
                0 to tableEdit(
                    rowEdits = mapOf(1 to RowEdit(cellEdits = mapOf(0 to textOnlyEdit(inserted(0, 6))), deletedCells = emptyMap())),
                ),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `deleted table row is embedded in deletedRows at its unified position`() {
        val old = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row { cell { literal(text = "first") } }
                row { cell { literal(text = "second") } }
                row { cell { literal(text = "third") } }
            }
        }
        val new = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row { cell { literal(text = "first") } }
                row { cell { literal(text = "third") } }
            }
        }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(0 to tableEdit(deletedRows = mapOf(1 to listOf((old.blocks[0] as EditV2.Block.Table).rows[1])))),
            diff.editedBlocks,
        )
    }

    @Test
    fun `paragraph split and merge without edits only show the whitespace at the boundary`() {
        val whole = editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") } }
        val split = editedLetter {
            paragraph { literal(text = "aaa bbb") }
            paragraph { literal(text = "ccc ddd") }
        }
        assertEquals(
            UnifiedDiffV2(mapOf(0 to textBlockEdit(unchanged(0, 7), deleted(" "))), emptyMap()),
            unifiedDiff(whole, split),
        )
        assertEquals(
            UnifiedDiffV2(mapOf(0 to textBlockEdit(unchanged(0, 7), inserted(7, 8), unchanged(8, 15))), emptyMap()),
            unifiedDiff(split, whole),
        )
    }

    @Test
    fun `paragraph split with edit shows the change in the new paragraph`() {
        val old = editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") } }
        val new = editedLetter {
            paragraph { literal(text = "aaa bbb") }
            paragraph { literal(text = "ccc eee") }
        }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(
                0 to textBlockEdit(unchanged(0, 7), deleted(" ")),
                1 to textBlockEdit(unchanged(0, 4), deleted("ddd"), inserted(4, 7)),
            ),
            diff.editedBlocks,
        )
        assertEquals(emptyMap<Int, List<EditV2.Block>>(), diff.deletedBlocks)
    }

    @Test
    fun `paragraph merge with edit shows the change in the merged paragraph`() {
        val old = editedLetter {
            paragraph { literal(text = "aaa bbb") }
            paragraph { literal(text = "ccc ddd") }
        }
        val new = editedLetter { paragraph { literal(text = "aaa bbb ccc eee") } }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(0 to textBlockEdit(unchanged(0, 7), inserted(7, 8), unchanged(8, 12), deleted("ddd"), inserted(12, 15))),
            diff.editedBlocks,
        )
        assertEquals(emptyMap<Int, List<EditV2.Block>>(), diff.deletedBlocks)
    }

    @Test
    fun `inserted block before a changed block keeps edits at the new block index`() {
        val old = editedLetter {
            paragraph { literal(text = "hello world") }
            paragraph { literal(text = "foo bar") }
        }
        val new = editedLetter {
            paragraph { literal(text = "EXTRA") }
            paragraph { literal(text = "hello goodbye") }
            paragraph { literal(text = "foo bar") }
        }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(
                0 to textBlockEdit(inserted(0, 5)),
                1 to textBlockEdit(unchanged(0, 6), deleted("world"), inserted(6, 13)),
            ),
            diff.editedBlocks,
        )
    }

    @Test
    fun `multiple deleted runs in one text are placed in reading order`() {
        val old = editedLetter { paragraph { literal(text = "a x b y c") } }
        val new = editedLetter { paragraph { literal(text = "a b c") } }
        val diff = unifiedDiff(old, new)
        assertEquals(
            mapOf(0 to textBlockEdit(unchanged(0, 2), deleted("x "), unchanged(2, 4), deleted("y "), unchanged(4, 5))),
            diff.editedBlocks,
        )
    }

    @Test
    fun `deleted word next to a wider whitespace than in the new text stays between its neighbours`() {
        val old = editedLetter { paragraph { literal(text = "a    x b") } }
        val new = editedLetter { paragraph { literal(text = "a b") } }
        assertEquals(
            mapOf(0 to textBlockEdit(unchanged(0, 1), deleted("    x"), unchanged(1, 3))),
            unifiedDiff(old, new).editedBlocks,
        )
    }

    @Test
    fun `deleted words from merged paragraphs keep their order`() {
        val old = editedLetter {
            paragraph { literal(text = "a x") }
            paragraph { literal(text = "y b") }
        }
        val new = editedLetter { paragraph { literal(text = "a b") } }
        assertEquals(
            mapOf(0 to textBlockEdit(unchanged(0, 2), deleted("x"), deleted("y "), unchanged(2, 3))),
            unifiedDiff(old, new).editedBlocks,
        )
    }

    @Test
    fun `rewritten sentence is shown as one change instead of word by word`() {
        val old = editedLetter { paragraph { literal(text = "a b c d") } }
        val new = editedLetter { paragraph { literal(text = "x y z d") } }
        assertEquals(
            mapOf(0 to textBlockEdit(deleted("a b c"), inserted(0, 5), unchanged(5, 7))),
            unifiedDiff(old, new).editedBlocks,
        )
    }

    @Test
    fun `whitespace only change is shown`() {
        val old = editedLetter { paragraph { literal(text = "foo bar") } }
        val new = editedLetter { paragraph { literal(text = "foo  bar") } }
        assertEquals(
            mapOf(0 to textBlockEdit(unchanged(0, 3), deleted(" "), inserted(3, 5), unchanged(5, 8))),
            unifiedDiff(old, new).editedBlocks,
        )
    }

    @Test
    fun `deleted words wait for the next text when no text of the same kind is open yet`() {
        val old = editedLetter { paragraph { literal(text = "x a") } }
        val new = editedLetter { paragraph { variable(text = "a") } }
        assertEquals(
            mapOf(0 to textBlockEdit(deleted("x "), unchanged(0, 1))),
            unifiedDiff(old, new).editedBlocks,
        )
    }

    @Test
    fun `paragraph whose content is gone is deleted even when a merged paragraph follows`() {
        val old = editedLetter {
            paragraph { literal(text = "x") }
            paragraph { literal(text = "y z") }
        }
        val new = editedLetter { paragraph { literal(text = "y w") } }
        val diff = unifiedDiff(old, new)
        assertEquals(mapOf(0 to listOf(old.blocks[0])), diff.deletedBlocks)
        assertEquals(mapOf(0 to textBlockEdit(unchanged(0, 2), deleted("z"), inserted(2, 3))), diff.editedBlocks)
    }

    @Test
    fun `text where every word changed stays one text with a delete and an insert`() {
        val old = editedLetter { paragraph { literal(text = "hello") } }
        val new = editedLetter { paragraph { literal(text = "world") } }
        assertEquals(
            UnifiedDiffV2(mapOf(0 to textBlockEdit(deleted("hello"), inserted(0, 5))), emptyMap()),
            unifiedDiff(old, new),
        )
    }

    @Test
    fun `deleted words at the end of the last item stay in that item`() {
        val old = editedLetter {
            itemList { item { literal(text = "a x") } }
            paragraph { literal(text = "b") }
        }
        val new = editedLetter {
            itemList { item { literal(text = "a") } }
            paragraph { literal(text = "b") }
        }
        assertEquals(
            mapOf(0 to BlockEdit.ListBlockEdit(itemEdits = mapOf(0 to textOnlyEdit(unchanged(0, 1), deleted(" x"))), deletedItems = emptyMap())),
            unifiedDiff(old, new).editedBlocks,
        )
    }

    private fun unifiedDiff(old: EditV2.Letter, new: EditV2.Letter): UnifiedDiffV2 =
        wordDiff.unifiedDiff(old, new).also { assertSegmentsCoverNewText(it, new) }

    private fun assertSegmentsCoverNewText(diff: UnifiedDiffV2, new: EditV2.Letter) {
        fun check(edit: TextEdit, text: EditV2.Text) {
            val expected = when (text) {
                is EditV2.Text.Literal -> text.editedText ?: text.text
                is EditV2.Text.Variable -> text.text
                is EditV2.Text.NewLine -> ""
            }
            var offset = 0
            edit.segments.forEach { segment ->
                when (segment) {
                    is TextSegment.Unchanged -> assertEquals(offset, segment.startOffset).also { offset = segment.endOffset }
                    is TextSegment.Inserted -> assertEquals(offset, segment.startOffset).also { offset = segment.endOffset }
                    is TextSegment.Deleted -> {}
                }
            }
            assertEquals(expected.length, offset, "segments must cover the whole new text \"$expected\": ${edit.segments}")
        }

        fun checkAll(edits: TextOnlyEdit, content: List<EditV2.Text>) = edits.textEdits.forEach { (i, edit) -> check(edit, content[i]) }

        diff.editedBlocks.forEach { (b, blockEdit) ->
            when (val block = new.blocks[b]) {
                is EditV2.Block.TextBlock -> (blockEdit as BlockEdit.TextBlockEdit).textEdits.forEach { (i, edit) -> check(edit, block.content[i]) }
                is EditV2.Block.ListBlock -> (blockEdit as BlockEdit.ListBlockEdit).itemEdits.forEach { (i, edits) -> checkAll(edits, block.items[i].content) }
                is EditV2.Block.Table -> {
                    blockEdit as BlockEdit.TableEdit
                    blockEdit.columnSpecEdits.forEach { (i, edits) -> checkAll(edits, block.header.colSpec[i].content) }
                    blockEdit.rowEdits.forEach { (r, rowEdit) -> rowEdit.cellEdits.forEach { (c, edits) -> checkAll(edits, block.rows[r].cells[c].content) } }
                }
            }
        }
    }

    private fun unchanged(start: Int, end: Int) = TextSegment.Unchanged(start, end)
    private fun inserted(start: Int, end: Int) = TextSegment.Inserted(start, end)
    private fun deleted(text: String) = TextSegment.Deleted(text)

    private fun textBlockEdit(vararg segments: TextSegment, deletedContent: Map<Int, List<EditV2.Text>> = emptyMap()): BlockEdit.TextBlockEdit =
        BlockEdit.TextBlockEdit(textEdits = mapOf(0 to TextEdit(segments.toList())), deletedContent = deletedContent)

    private fun textOnlyEdit(vararg segments: TextSegment, deletedContent: Map<Int, List<EditV2.Text>> = emptyMap()): TextOnlyEdit =
        TextOnlyEdit(textEdits = mapOf(0 to TextEdit(segments.toList())), deletedContent = deletedContent)

    private fun tableEdit(
        columnSpecEdits: Map<Int, TextOnlyEdit> = emptyMap(),
        rowEdits: Map<Int, RowEdit> = emptyMap(),
        deletedRows: Map<Int, List<EditV2.Block.Table.Row>> = emptyMap(),
    ): BlockEdit.TableEdit =
        BlockEdit.TableEdit(columnSpecEdits = columnSpecEdits, deletedColumnSpecs = emptyMap(), rowEdits = rowEdits, deletedRows = deletedRows)
}
