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
        val oldMatch = IntArray(old.tokens.size) { UNMATCHED }
        val newMatch = IntArray(new.tokens.size) { UNMATCHED }

        init {
            // Whitespace is left out of the diff itself. Otherwise a single matching space would count as
            // much as a matching word, and "foo bar" -> "foo  bar " could keep a space instead of "bar".
            //
            // The edit script only lists what was deleted and inserted. What is left on each side is the same
            // sequence of kept tokens, so the n-th kept old token matches the n-th kept new token.
            val oldTokens = old.tokens.indices.filterNot { old.tokens[it].isWhitespace }
            val newTokens = new.tokens.indices.filterNot { new.tokens[it].isWhitespace }
            val script = shortestEditScript(oldTokens.map { old.tokens[it] }, newTokens.map { new.tokens[it] })
            val deleted = script.deletes.mapTo(HashSet()) { it.position }
            val inserted = script.inserts.mapTo(HashSet()) { it.position }
            val keptOld = oldTokens.filterIndexed { position, _ -> position !in deleted }
            val keptNew = newTokens.filterIndexed { position, _ -> position !in inserted }
            keptOld.zip(keptNew).forEach { (i, j) -> match(i, j) }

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
            side.tokens.indices.reversed().filter { match.isMatched(it) }.forEach { kept ->
                val target = side.slideTarget(kept, nextKept)
                if (target != null) {
                    otherMatch[match[kept]] = target
                    match[target] = match[kept]
                    match[kept] = UNMATCHED
                }
                nextKept = target ?: kept
            }
        }

        /**
         * The token a kept start token at [kept] can slide to: the last non-whitespace token of the unmatched run
         * that follows it (ending at [nextKept]), if that is an equal start token. Null if there is nothing to slide to.
         */
        private fun LetterTokensV2.slideTarget(kept: Int, nextKept: Int): Int? {
            if (!tokens[kept].isStart || nextKept == tokens.size) return null
            val lastOfRun = (nextKept - 1 downTo kept + 1).firstOrNull { !tokens[it].isWhitespace }
            return lastOfRun?.takeIf { tokens[it] == tokens[kept] }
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
            val keptWords = old.tokens.indices.filter { oldMatch.isMatched(it) && old.tokens[it].isWord }
            keptWords.forEach { i ->
                val j = oldMatch[i]
                for (step in listOf(-1, 1)) {
                    if (isSameUnmatchedWhitespace(i + step, j + step, old.tokens[i].node, new.tokens[j].node)) match(i + step, j + step)
                }
            }
        }

        private fun isSameUnmatchedWhitespace(i: Int, j: Int, oldNode: Int, newNode: Int): Boolean {
            val oldToken = old.tokens.getOrNull(i) ?: return false
            val newToken = new.tokens.getOrNull(j) ?: return false
            return oldToken.isWhitespace && oldToken == newToken &&
                !oldMatch.isMatched(i) && !newMatch.isMatched(j) &&
                oldToken.node == oldNode && newToken.node == newNode
        }

        private fun match(i: Int, j: Int) {
            oldMatch[i] = j
            newMatch[j] = i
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
            (node.firstToken + 1 until node.endToken)
                .filterNot { match.isMatched(it) }
                .consecutiveRuns()
                .map { run -> DiffSegmentV2(node.index, side.tokens[run.first].start, side.tokens[run.last].end) }
        }
    }
}

internal const val UNMATCHED = -1

internal fun IntArray.isMatched(token: Int): Boolean = this[token] != UNMATCHED

/** Groups ascending numbers into runs of consecutive numbers: [1, 2, 3, 5, 6, 9] -> [1..3, 5..6, 9..9]. */
private fun List<Int>.consecutiveRuns(): List<IntRange> = fold(mutableListOf()) { runs, n ->
    val last = runs.lastOrNull()
    if (last != null && last.last == n - 1) runs[runs.lastIndex] = last.first..n else runs += n..n
    runs
}
