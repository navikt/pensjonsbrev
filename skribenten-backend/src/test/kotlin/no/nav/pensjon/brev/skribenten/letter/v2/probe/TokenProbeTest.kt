package no.nav.pensjon.brev.skribenten.letter.v2.probe

import no.nav.pensjon.brev.skribenten.letter.v2.EditLetterWordDiffV2
import no.nav.pensjon.brev.skribenten.letter.v2.EditV2
import no.nav.pensjon.brev.skribenten.letter.v2.editedLetter
import org.junit.jupiter.api.Test
import java.io.File

class TokenProbeTest {
    private val out = StringBuilder()

    private fun run(name: String, old: EditV2.Letter, new: EditV2.Letter) {
        out.append("## $name\n")
        val diff = EditLetterWordDiffV2()
        runCatching { diff.diff(old, new) }.fold(
            { out.append("split.inserts=${it.inserts}\nsplit.deletes=${it.deletes}\n") },
            { out.append("split ERROR ${it::class.simpleName}: ${it.message}\n") })
        runCatching { diff.unifiedDiff(old, new) }.fold(
            { u ->
                out.append("unified.edited=${u.editedBlocks}\n")
                out.append("unified.deletedBlocks=${u.deletedBlocks.mapValues { (_, v) -> v.map { it.type } }}\n")
            },
            { out.append("unified ERROR ${it::class.simpleName}: ${it.message}\n") })
        out.append("\n")
    }

    @Test
    fun probe() {
        run("1 paragraph split",
            editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") }; paragraph { literal(text = "zzz") } },
            editedLetter { paragraph { literal(text = "aaa bbb") }; paragraph { literal(text = "ccc ddd") }; paragraph { literal(text = "zzz") } })
        run("2 paragraph split with edit in second half",
            editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") } },
            editedLetter { paragraph { literal(text = "aaa bbb") }; paragraph { literal(text = "ccc eee") } })
        run("3 paragraph merge",
            editedLetter { paragraph { literal(text = "aaa bbb") }; paragraph { literal(text = "ccc ddd") } },
            editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") } })
        run("4 split into title + paragraph",
            editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") } },
            editedLetter { title2 { literal(text = "aaa bbb") }; paragraph { literal(text = "ccc ddd") } })
        run("5 list item split",
            editedLetter { itemList { item { literal(text = "aaa bbb ccc ddd") } } },
            editedLetter { itemList { item { literal(text = "aaa bbb") }; item { literal(text = "ccc ddd") } } })
        run("6 comment1 table -> paragraph",
            editedLetter { table { header { colSpec { literal(text = "col") } }; row { cell { literal(text = "body") } } } },
            editedLetter { paragraph { literal(text = "hello") } })
        run("7 paragraph -> list same text",
            editedLetter { paragraph { literal(text = "aaa bbb") } },
            editedLetter { itemList { item { literal(text = "aaa bbb") } } })
        run("8 comment3 inserted block before change",
            editedLetter { paragraph { literal(text = "hello world") }; paragraph { literal(text = "foo bar") } },
            editedLetter { paragraph { literal(text = "EXTRA") }; paragraph { literal(text = "hello goodbye") }; paragraph { literal(text = "foo bar") } })
        run("9 comment2 deleted block in split",
            editedLetter { paragraph { literal(text = "keep") }; paragraph { literal(text = "gone text") } },
            editedLetter { paragraph { literal(text = "keep") } })
        run("10 comment4 leading space",
            editedLetter { paragraph { literal(text = " foo bar") } },
            editedLetter { paragraph { literal(text = " foo baz") } })
        run("11 paragraph split, words shared with table cell",
            editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") }; table { header { colSpec { literal(text = "ccc") } }; row { cell { literal(text = "ddd") } } } },
            editedLetter { paragraph { literal(text = "aaa bbb") }; paragraph { literal(text = "ccc ddd") }; table { header { colSpec { literal(text = "ccc") } }; row { cell { literal(text = "ddd") } } } })
        run("12 paragraph merge with edit",
            editedLetter { paragraph { literal(text = "aaa bbb") }; paragraph { literal(text = "ccc ddd") } },
            editedLetter { paragraph { literal(text = "aaa bbb ccc eee") } })
        run("13 paragraph split with edit in first half",
            editedLetter { paragraph { literal(text = "aaa bbb ccc ddd") } },
            editedLetter { paragraph { literal(text = "aaa xxx") }; paragraph { literal(text = "ccc ddd") } })
        File(System.getProperty("probe.out") ?: "build/probe.txt").writeText(out.toString())
    }
}
