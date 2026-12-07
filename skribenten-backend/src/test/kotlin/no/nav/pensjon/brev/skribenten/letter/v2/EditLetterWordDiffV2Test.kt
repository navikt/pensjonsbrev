package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.BlockContentIndex
import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.ColumnSpecContentIndex
import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.ItemContentIndex
import no.nav.pensjon.brev.skribenten.letter.v2.ContentIndexV2.TableCellContentIndex
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EditLetterWordDiffV2Test {

    private val wordDiff = EditLetterWordDiffV2()

    @Test
    fun `first and only word has no phantom leading space in offset`() {
        // "foo" is 3 chars; the segment should be 0-3, not 0-4
        val old = editedLetter { paragraph { literal(text = "foo") } }
        val new = editedLetter { paragraph { literal(text = "bar") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 0, 3)), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 0, 3)), deletes)
    }

    @Test
    fun `second word offset reflects actual space position in text`() {
        // "foo bar": "foo"=3, space at 3, "bar" at 4-6
        // The segment for the changed word should start at 4 (after the space), not 3
        val old = editedLetter { paragraph { literal(text = "foo bar") } }
        val new = editedLetter { paragraph { literal(text = "foo baz") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 4, 7)), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 4, 7)), deletes)
    }

    @Test
    fun `no change produces empty diff segments`() {
        val letter = editedLetter { paragraph { literal(text = "hello world") } }
        val (inserts, deletes) = wordDiff.diff(letter, letter)
        assertEquals(emptyList<DiffSegmentV2>(), inserts)
        assertEquals(emptyList<DiffSegmentV2>(), deletes)
    }

    @Test
    fun `changed first word produces correct BlockContentIndex and offsets`() {
        val old = editedLetter { paragraph { literal(text = "hello world") } }
        val new = editedLetter { paragraph { literal(text = "goodbye world") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        // "goodbye"=7, "hello"=5 (no leading space on first word)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 0, 7)), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 0, 5)), deletes)
    }

    @Test
    fun `changed second word produces correct offsets after first word`() {
        val old = editedLetter { paragraph { literal(text = "hello world") } }
        val new = editedLetter { paragraph { literal(text = "hello goodbye") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        // "hello"=5, then " goodbye"=8: word starts at 6 → [6,13) and " world"=6: word starts at 6 → [6,11)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 6, 13)), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 6, 11)), deletes)
    }

    @Test
    fun `added word produces insert segment and empty delete segment`() {
        val old = editedLetter { paragraph { literal(text = "hello") } }
        val new = editedLetter { paragraph { literal(text = "hello world") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 5, 11)), inserts)
        assertEquals(emptyList<DiffSegmentV2>(), deletes)
    }

    @Test
    fun `removed word produces delete segment and empty insert segment`() {
        val old = editedLetter { paragraph { literal(text = "hello world") } }
        val new = editedLetter { paragraph { literal(text = "hello") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(emptyList<DiffSegmentV2>(), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 5, 11)), deletes)
    }

    @Test
    fun `consecutive changed words are merged into one DiffSegment`() {
        val old = editedLetter { paragraph { literal(text = "hello world foo") } }
        val new = editedLetter { paragraph { literal(text = "goodbye there foo") } }
        val (inserts, _) = wordDiff.diff(old, new)
        // "goodbye there" = 7 + 1 + 5 = 13 (space between is included when words merge)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 0, 13)), inserts)
    }

    @Test
    fun `non-consecutive changed words produce separate DiffSegments`() {
        val old = editedLetter { paragraph { literal(text = "hello world foo") } }
        val new = editedLetter { paragraph { literal(text = "goodbye world bar") } }
        val (inserts, _) = wordDiff.diff(old, new)
        // "goodbye"=[0,7), "bar" starts at 14 (after "goodbye world "=13) → [14,17)
        assertEquals(
            listOf(
                DiffSegmentV2(BlockContentIndex(0, 0), 0, 7),
                DiffSegmentV2(BlockContentIndex(0, 0), 14, 17),
            ),
            inserts
        )
    }

    @Test
    fun `changed word in second literal of block uses correct contentIndex and resets offsets`() {
        // Literal(contentIndex=0), NewLine(contentIndex=1), Literal(contentIndex=2)
        val old = editedLetter {
            paragraph {
                literal(text = "first")
                newLine()
                literal(text = "hello world")
            }
        }
        val new = editedLetter {
            paragraph {
                literal(text = "first")
                newLine()
                literal(text = "hello goodbye")
            }
        }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 2), 6, 13)), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 2), 6, 11)), deletes)
    }

    @Test
    fun `changed word in title4 produces BlockContentIndex`() {
        val old = editedLetter { title4 { literal(text = "hello world") } }
        val new = editedLetter { title4 { literal(text = "hello goodbye") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 6, 13)), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 6, 11)), deletes)
    }

    @Test
    fun `changed word in item list produces ItemContentIndex`() {
        val old = editedLetter { itemList { item { literal(text = "hello world") } } }
        val new = editedLetter { itemList { item { literal(text = "hello goodbye") } } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(ItemContentIndex(0, 0, 0), 6, 13)), inserts)
        assertEquals(listOf(DiffSegmentV2(ItemContentIndex(0, 0, 0), 6, 11)), deletes)
    }

    @Test
    fun `changed word in numbered list produces ItemContentIndex`() {
        val old = editedLetter { numberedList { item { literal(text = "hello world") } } }
        val new = editedLetter { numberedList { item { literal(text = "hello goodbye") } } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(ItemContentIndex(0, 0, 0), 6, 13)), inserts)
        assertEquals(listOf(DiffSegmentV2(ItemContentIndex(0, 0, 0), 6, 11)), deletes)
    }

    @Test
    fun `changed word in second item produces correct itemIndex`() {
        val old = editedLetter {
            itemList {
                item { literal(text = "unchanged") }
                item { literal(text = "hello world") }
            }
        }
        val new = editedLetter {
            itemList {
                item { literal(text = "unchanged") }
                item { literal(text = "hello goodbye") }
            }
        }
        val (inserts, _) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(ItemContentIndex(0, 1, 0), 6, 13)), inserts)
    }

    @Test
    fun `changed word in table body cell produces TableCellContentIndex`() {
        val old = editedLetter {
            table {
                header { colSpec() }
                row { cell { literal(text = "hello world") } }
            }
        }
        val new = editedLetter {
            table {
                header { colSpec() }
                row { cell { literal(text = "hello goodbye") } }
            }
        }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(TableCellContentIndex(0, 0, 0, 0), 6, 13)), inserts)
        assertEquals(listOf(DiffSegmentV2(TableCellContentIndex(0, 0, 0, 0), 6, 11)), deletes)
    }

    @Test
    fun `changed word in table header produces ColumnSpecContentIndex`() {
        val old = editedLetter {
            table {
                header { colSpec { literal(text = "hello world") } }
                row { cell() }
            }
        }
        val new = editedLetter {
            table {
                header { colSpec { literal(text = "hello goodbye") } }
                row { cell() }
            }
        }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(ColumnSpecContentIndex(0, 0, 0), 6, 13)), inserts)
        assertEquals(listOf(DiffSegmentV2(ColumnSpecContentIndex(0, 0, 0), 6, 11)), deletes)
    }

    @Test
    fun `inserted block before existing block with changed word uses correct blockIndex per side`() {
        // New has an extra block at index 0; the shared block with the changed word is at index 1 in new but 0 in old.
        val old = editedLetter {
            paragraph { literal(text = "hello world") }
            paragraph { literal(text = "foo bar") }
        }
        val new = editedLetter {
            paragraph { literal(text = "EXTRA") }
            paragraph { literal(text = "hello goodbye") }
            paragraph { literal(text = "foo bar") }
        }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(
            listOf(
                DiffSegmentV2(BlockContentIndex(0, 0), 0, 5), // "EXTRA" in new block 0
                DiffSegmentV2(BlockContentIndex(1, 0), 6, 13), // "goodbye" in new block 1
            ),
            inserts,
        )
        assertEquals(
            listOf(DiffSegmentV2(BlockContentIndex(0, 0), 6, 11)),
            deletes,
        )
    }

    @Test
    fun `inserted list block between paragraphs produces inserts with ItemContentIndex`() {
        val old = editedLetter {
            paragraph { literal(text = "before") }
            paragraph { literal(text = "after") }
        }
        val new = editedLetter {
            paragraph { literal(text = "before") }
            itemList { item { literal(text = "new item") } }
            paragraph { literal(text = "after") }
        }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(ItemContentIndex(1, 0, 0), 0, 8)), inserts)
        assertEquals(emptyList<DiffSegmentV2>(), deletes)
    }

    @Test
    fun `table replaced by paragraph reports inserts at the paragraph's index`() {
        val old = editedLetter {
            table {
                header { colSpec { literal(text = "col") } }
                row { cell { literal(text = "body") } }
            }
        }
        val new = editedLetter { paragraph { literal(text = "hello") } }
        val (inserts) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 0, 5)), inserts)
    }

    @Test
    fun `paragraph split without edits only reports the removed space`() {
        val old = editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") } }
        val new = editedLetter {
            paragraph { literal(text = "aaa bbb") }
            paragraph { literal(text = "ccc ddd") }
        }
        assertEquals(SplitDiffV2(emptyList(), listOf(DiffSegmentV2(BlockContentIndex(0, 0), 7, 8))), wordDiff.diff(old, new))
    }

    @Test
    fun `paragraph merge without edits only reports the added space`() {
        val old = editedLetter {
            paragraph { literal(text = "aaa bbb") }
            paragraph { literal(text = "ccc ddd") }
        }
        val new = editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") } }
        assertEquals(SplitDiffV2(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 7, 8)), emptyList()), wordDiff.diff(old, new))
    }

    @Test
    fun `list item split without edits only reports the removed space`() {
        val old = editedLetter { itemList { item { literal(text = "aaa bbb ccc ddd") } } }
        val new = editedLetter {
            itemList {
                item { literal(text = "aaa bbb") }
                item { literal(text = "ccc ddd") }
            }
        }
        assertEquals(SplitDiffV2(emptyList(), listOf(DiffSegmentV2(ItemContentIndex(0, 0, 0), 7, 8))), wordDiff.diff(old, new))
    }

    @Test
    fun `paragraph split with edit reports offsets in each side's own text`() {
        val old = editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") } }
        val new = editedLetter {
            paragraph { literal(text = "aaa bbb") }
            paragraph { literal(text = "ccc eee") }
        }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(1, 0), 4, 7)), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 7, 8), DiffSegmentV2(BlockContentIndex(0, 0), 12, 15)), deletes)
    }

    @Test
    fun `paragraph merge with edit reports offsets in each side's own text`() {
        val old = editedLetter {
            paragraph { literal(text = "aaa bbb") }
            paragraph { literal(text = "ccc ddd") }
        }
        val new = editedLetter { paragraph { literal(text = "aaa bbb ccc eee") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 7, 8), DiffSegmentV2(BlockContentIndex(0, 0), 12, 15)), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(1, 0), 4, 7)), deletes)
    }

    @Test
    fun `entirely deleted block is reported as deleted`() {
        val old = editedLetter {
            paragraph { literal(text = "keep") }
            paragraph { literal(text = "gone text") }
        }
        val new = editedLetter { paragraph { literal(text = "keep") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(emptyList<DiffSegmentV2>(), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(1, 0), 0, 9)), deletes)
    }

    @Test
    fun `leading and repeated whitespace does not shift offsets`() {
        val old = editedLetter { paragraph { literal(text = " foo  bar") } }
        val new = editedLetter { paragraph { literal(text = " foo  baz") } }
        val (inserts, deletes) = wordDiff.diff(old, new)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 6, 9)), inserts)
        assertEquals(listOf(DiffSegmentV2(BlockContentIndex(0, 0), 6, 9)), deletes)
    }

    @Test
    fun `whitespace only change is reported`() {
        val old = editedLetter { paragraph { literal(text = "foo bar") } }
        val new = editedLetter { paragraph { literal(text = "foo  bar ") } }
        assertEquals(
            SplitDiffV2(
                inserts = listOf(DiffSegmentV2(BlockContentIndex(0, 0), 3, 5), DiffSegmentV2(BlockContentIndex(0, 0), 8, 9)),
                deletes = listOf(DiffSegmentV2(BlockContentIndex(0, 0), 3, 4)),
            ),
            wordDiff.diff(old, new),
        )
    }

    @Test
    fun `font change produces no diff`() {
        val old = editedLetter { paragraph { literal(text = "foo bar") } }
        val new = editedLetter { paragraph { literal(text = "foo bar", editedFontType = EditV2.FontType.BOLD) } }
        assertEquals(SplitDiffV2(emptyList(), emptyList()), wordDiff.diff(old, new))
    }
}
