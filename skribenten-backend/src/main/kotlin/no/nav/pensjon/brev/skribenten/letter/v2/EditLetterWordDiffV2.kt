package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.common.diff.shortestEditScript

/**
 * Word-level diff between two V2 letters, typically the letter as rendered from the template ("old") and the
 * letter as edited by the caseworker ("new").
 *
 * How it works, in short:
 *  1. Both letters are flattened into token lists (see [LetterTokensV2]): one token for the start of every
 *     element, and one token per word and per run of whitespace.
 *  2. A standard shortest-edit-script diff is run on the words and start tokens. Tokens that are kept by the
 *     diff are "matched" between old and new; the rest are deleted (old only) or inserted (new only).
 *     Whitespace is matched afterwards, next to the kept words (see [Alignment]).
 *  3. The result is presented either as a split diff (inserts marked in new, deletes marked in old) or as a
 *     unified diff, built by walking through both token lists once, in order (see [UnifiedDiffWalk]).
 */
class EditLetterWordDiffV2 {

    fun diff(old: EditV2.Letter, new: EditV2.Letter): SplitDiffV2 = Alignment(old, new).splitDiff()

    fun unifiedDiff(old: EditV2.Letter, new: EditV2.Letter): UnifiedDiffV2 = UnifiedDiffWalk(Alignment(old, new)).build()

    /**
     * Works out which tokens correspond to each other in the old and new letter.
     *
     * [oldMatch] and [newMatch] map a token to its matching token on the other side, or -1 if the token
     * was deleted/inserted.
     *
     * Example, old paragraph "Hei du" edited to "Hei dere":
     * ```
     *   token   old                       new
     *   0       Start(BLOCK)        <-->  Start(BLOCK)
     *   1       Start(TEXT)         <-->  Start(TEXT)
     *   2       Text("Hei")         <-->  Text("Hei")
     *   3       Text(" ")           <-->  Text(" ")
     *   4       Text("du")                Text("dere")
     *
     *   oldMatch = [0, 1, 2, 3, -1]     "du" was deleted
     *   newMatch = [0, 1, 2, 3, -1]     "dere" was inserted
     * ```
     */
    internal class Alignment(oldLetter: EditV2.Letter, newLetter: EditV2.Letter) {
        val old = LetterTokensV2.of(oldLetter)
        val new = LetterTokensV2.of(newLetter)
        val oldMatch = IntArray(old.tokens.size) { -1 }
        val newMatch = IntArray(new.tokens.size) { -1 }

        init {
            // Whitespace is left out of the diff itself. Otherwise a single matching space would count as
            // much as a matching word, and "foo bar" -> "foo  bar " could keep a space instead of "bar".
            //
            // The edit script only lists what was deleted and inserted. Walk both token lists side by side,
            // skipping those, and every pair of tokens left over is a match.
            val oldTokens = old.tokens.indices.filterNot { old.tokens[it].isWhitespace }
            val newTokens = new.tokens.indices.filterNot { new.tokens[it].isWhitespace }
            val script = shortestEditScript(oldTokens.map { old.tokens[it] }, newTokens.map { new.tokens[it] })
            val deleted = script.deletes.mapTo(HashSet()) { it.position }
            val inserted = script.inserts.mapTo(HashSet()) { it.position }
            var i = 0
            var j = 0
            while (i < oldTokens.size || j < newTokens.size) {
                when {
                    i in deleted -> i++
                    j in inserted -> j++
                    else -> {
                        oldMatch[oldTokens[i]] = newTokens[j]
                        newMatch[newTokens[j]] = oldTokens[i]
                        i++
                        j++
                    }
                }
            }
            slideStartTokens(old, oldMatch, newMatch)
            slideStartTokens(new, newMatch, oldMatch)
            matchWhitespaceNextToKeptWords()
        }

        /**
         * The diff often has several equally short answers, and picks one without knowing about the letter's
         * structure. For start tokens that matters: it may keep the start of an element whose content is all
         * gone, and delete the start of an identical-looking element whose content survived.
         *
         * When a kept start token is followed by a run of removed tokens that ends with an equal start token,
         * the match is moved to that later token. The diff stays exactly as short, but now the kept start
         * belongs to the element that actually holds the following kept content. Going backwards through the
         * tokens lets a moved text start make room for its block start to move as well.
         * ```
         *   old:  Start(TEXT) "alfa"  Start(TEXT) "beta"          new:  Start(TEXT) "beta"
         *
         *   before:  Start(TEXT) kept,    "alfa" deleted,  Start(TEXT) deleted,  "beta" kept
         *   after:   Start(TEXT) deleted, "alfa" deleted,  Start(TEXT) kept,     "beta" kept
         *
         *   Now the "alfa" text has nothing kept and is shown as a whole deleted text, while the
         *   "beta" text is matched with the new text.
         * ```
         * The same is done on the new side, for runs of inserted tokens.
         */
        private fun slideStartTokens(side: LetterTokensV2, match: IntArray, otherMatch: IntArray) {
            var nextKept = side.tokens.size
            for (p in side.tokens.indices.reversed()) {
                if (match[p] < 0) continue
                var last = nextKept - 1
                while (last > p && side.tokens[last].isWhitespace) last--
                if (nextKept < side.tokens.size && last > p && side.tokens[p].isStart && side.tokens[last] == side.tokens[p]) {
                    otherMatch[match[p]] = last
                    match[last] = match[p]
                    match[p] = -1
                    nextKept = last
                } else {
                    nextKept = p
                }
            }
        }

        /**
         * Whitespace right before or after a kept word is kept too, if it is the same on both sides and belongs
         * to the same text as the word. All other whitespace counts as deleted or inserted, so it travels with
         * the words around it.
         * ```
         *   old:  "a    x b"        kept words: "a", "b"
         *   new:  "a b"
         *
         *   after "a":   "    " vs " "   different   -> deleted
         *   before "b":  " "    vs " "   same        -> kept
         *
         *   unified:  a[-    x-] b
         *
         *   old:  "a b c d"         kept words: "d"       -> only the space before "d" is kept
         *   new:  "x y z d"         unified:  [-a b c-][+x y z+] d
         * ```
         */
        private fun matchWhitespaceNextToKeptWords() {
            for (i in old.tokens.indices) {
                val j = oldMatch[i]
                if (j < 0 || old.tokens[i].isStart || old.tokens[i].isWhitespace) continue
                matchIfSameWhitespace(i - 1, j - 1, old.tokens[i].node, new.tokens[j].node)
                matchIfSameWhitespace(i + 1, j + 1, old.tokens[i].node, new.tokens[j].node)
            }
        }

        private fun matchIfSameWhitespace(i: Int, j: Int, oldNode: Int, newNode: Int) {
            val candidate = i in old.tokens.indices && j in new.tokens.indices && oldMatch[i] < 0 && newMatch[j] < 0
            if (candidate && old.tokens[i].isWhitespace && old.tokens[i] == new.tokens[j] && old.tokens[i].node == oldNode && new.tokens[j].node == newNode) {
                oldMatch[i] = j
                newMatch[j] = i
            }
        }

        /**
         * Inserts are marked in the new letter's text and deletes in the old letter's text, each in its own
         * offsets. Neighbouring changed tokens in the same text are joined into one segment.
         * ```
         *   old:  Hei gamle venn          "gamle" deleted  -> DiffSegmentV2(old index, 4, 9)
         *             -----
         *   new:  Hei nye venn            "nye" inserted   -> DiffSegmentV2(new index, 4, 7)
         *             +++
         * ```
         */
        fun splitDiff(): SplitDiffV2 = SplitDiffV2(inserts = changedRanges(new, newMatch), deletes = changedRanges(old, oldMatch))

        private fun changedRanges(side: LetterTokensV2, match: IntArray): List<DiffSegmentV2> = side.textNodes().flatMap { id ->
            val node = side.nodes[id]
            val ranges = mutableListOf<DiffSegmentV2>()
            var start = -1
            var end = -1
            for (t in node.firstToken + 1 until node.endToken) {
                if (match[t] < 0) {
                    if (start < 0) start = side.tokens[t].start
                    end = side.tokens[t].end
                } else if (start >= 0) {
                    ranges += DiffSegmentV2(node.index, start, end)
                    start = -1
                }
            }
            if (start >= 0) ranges += DiffSegmentV2(node.index, start, end)
            ranges
        }
    }
}
