package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.common.diff.shortestEditScript

/**
 * Word-level diff between two V2 letters: the letter as rendered from the template ("rendret brev") and the
 * letter as edited by the caseworker ("redigert brev").
 *
 * How it works, in short:
 *  1. Both letters are flattened into token lists (see [LetterTokensV2]): one token for the start of every
 *     element, and one token per word and per run of whitespace.
 *  2. A standard shortest-edit-script diff is run on the words and start tokens. Tokens the diff keeps are
 *     paired up as unchanged; the rest are deleted (only in rendret brev) or inserted (only in redigert brev).
 *     Whitespace is paired afterwards, next to the unchanged words (see [Alignment]).
 *  3. The result is presented either as a split diff (inserts marked in redigert brev, deletes marked in
 *     rendret brev) or as a unified diff, built by walking through both letters once, in order (see
 *     [UnifiedDiffWalk]).
 */
class EditLetterWordDiffV2 {

    fun diff(rendretBrev: EditV2.Letter, redigertBrev: EditV2.Letter): SplitDiffV2 =
        Alignment(LetterTokensV2.of(rendretBrev), LetterTokensV2.of(redigertBrev)).splitDiff()

    fun unifiedDiff(rendretBrev: EditV2.Letter, redigertBrev: EditV2.Letter): UnifiedDiffV2 =
        UnifiedDiffWalk(Alignment(LetterTokensV2.of(rendretBrev), LetterTokensV2.of(redigertBrev))).build()

    /**
     * Works out which tokens are unchanged between rendret and redigert brev, and pairs them up. A token in
     * rendret brev without a pair was deleted; a token in redigert brev without a pair was inserted.
     *
     * Example, "Hei du" edited to "Hei dere":
     * ```
     *   token   rendret brev              redigert brev
     *   0       Start(BLOCK)        <-->  Start(BLOCK)
     *   1       Start(TEXT)         <-->  Start(TEXT)
     *   2       Text("Hei")         <-->  Text("Hei")
     *   3       Text(" ")           <-->  Text(" ")
     *   4       Text("du")                Text("dere")
     *
     *   "du" is deleted, "dere" is inserted, the rest is unchanged
     * ```
     */
    internal class Alignment(val rendretBrev: LetterTokensV2, val redigertBrev: LetterTokensV2) {
        private val pairInRedigert = IntArray(rendretBrev.tokens.size) { UNPAIRED }
        private val pairInRendret = IntArray(redigertBrev.tokens.size) { UNPAIRED }

        fun isDeleted(rendretToken: Int): Boolean = !pairInRedigert.isPaired(rendretToken)

        fun isInserted(redigertToken: Int): Boolean = !pairInRendret.isPaired(redigertToken)

        init {
            // Whitespace is left out of the diff itself. Otherwise a single unchanged space would count as
            // much as an unchanged word, and "foo bar" -> "foo  bar " could keep a space instead of "bar".
            //
            // The edit script only lists what was deleted and inserted. What is left in each letter is the same
            // sequence of unchanged tokens, so the n-th one in rendret brev pairs with the n-th one in redigert brev.
            val rendretCompared = rendretBrev.tokens.indices.filterNot { rendretBrev.tokens[it].isWhitespace }
            val redigertCompared = redigertBrev.tokens.indices.filterNot { redigertBrev.tokens[it].isWhitespace }
            val script = shortestEditScript(rendretCompared.map { rendretBrev.tokens[it] }, redigertCompared.map { redigertBrev.tokens[it] })
            val deletedPositions = script.deletes.mapTo(HashSet()) { it.position }
            val insertedPositions = script.inserts.mapTo(HashSet()) { it.position }
            val unchangedInRendret = rendretCompared.filterIndexed { position, _ -> position !in deletedPositions }
            val unchangedInRedigert = redigertCompared.filterIndexed { position, _ -> position !in insertedPositions }
            unchangedInRendret.zip(unchangedInRedigert).forEach { (rendretToken, redigertToken) -> pairUnchanged(rendretToken, redigertToken) }

            slideStartTokens(rendretBrev, pairInRedigert, pairInRendret)
            slideStartTokens(redigertBrev, pairInRendret, pairInRedigert)
            pairWhitespaceNextToUnchangedWords()
        }

        /**
         * The diff often has several equally short answers, and picks one without knowing about the letter's
         * structure. For start tokens that matters: it may keep the start of an element whose content is all
         * gone, and delete the start of an identical-looking element whose content survived.
         *
         * When an unchanged start token is followed by a run of deleted tokens that ends with an equal start
         * token, the pair is moved to that later token. The diff stays exactly as short, but now the unchanged
         * start belongs to the element that actually holds the following unchanged content. Going backwards
         * through the tokens lets a moved text start make room for its block start to move as well.
         * ```
         *   rendret brev:  Start(TEXT) "alfa"  Start(TEXT) "beta"      redigert brev:  Start(TEXT) "beta"
         *
         *   before:  Start(TEXT) unchanged, "alfa" deleted,  Start(TEXT) deleted,    "beta" unchanged
         *   after:   Start(TEXT) deleted,   "alfa" deleted,  Start(TEXT) unchanged,  "beta" unchanged
         *
         *   Now the "alfa" text has nothing unchanged and is shown as a whole deleted text, while the
         *   "beta" text is paired with the text in redigert brev.
         * ```
         * The same is done in redigert brev, for runs of inserted tokens.
         */
        private fun slideStartTokens(brev: LetterTokensV2, pairInOther: IntArray, pairFromOther: IntArray) {
            var nextUnchanged = brev.tokens.size
            brev.tokens.indices.reversed().filter { pairInOther.isPaired(it) }.forEach { unchanged ->
                val target = brev.slideTarget(unchanged, nextUnchanged)
                if (target != null) {
                    pairFromOther[pairInOther[unchanged]] = target
                    pairInOther[target] = pairInOther[unchanged]
                    pairInOther[unchanged] = UNPAIRED
                }
                nextUnchanged = target ?: unchanged
            }
        }

        /**
         * The token an unchanged start token at [unchanged] can slide to: the last non-whitespace token of the
         * changed run that follows it (ending at [nextUnchanged]), if that is an equal start token. Null if there
         * is nothing to slide to.
         */
        private fun LetterTokensV2.slideTarget(unchanged: Int, nextUnchanged: Int): Int? {
            if (!tokens[unchanged].isStart || nextUnchanged == tokens.size) return null
            val lastOfRun = (nextUnchanged - 1 downTo unchanged + 1).firstOrNull { !tokens[it].isWhitespace }
            return lastOfRun?.takeIf { tokens[it] == tokens[unchanged] }
        }

        /**
         * Whitespace right before or after an unchanged word is unchanged too, if it is the same in both letters
         * and belongs to the same text as the word. All other whitespace counts as deleted or inserted, so it
         * travels with the words around it.
         * ```
         *   rendret brev:   "a    x b"        unchanged words: "a", "b"
         *   redigert brev:  "a b"
         *
         *   after "a":   "    " vs " "   different   -> deleted
         *   before "b":  " "    vs " "   same        -> unchanged
         *
         *   unified:  a[-    x-] b
         *
         *   rendret brev:   "a b c d"         unchanged words: "d"    -> only the space before "d" is unchanged
         *   redigert brev:  "x y z d"         unified:  [-a b c-][+x y z+] d
         * ```
         */
        private fun pairWhitespaceNextToUnchangedWords() {
            val unchangedWords = rendretBrev.tokens.indices.filter { !isDeleted(it) && rendretBrev.tokens[it].isWord }
            unchangedWords.forEach { rendretWord ->
                val redigertWord = pairInRedigert[rendretWord]
                for (offset in listOf(-1, 1)) {
                    val rendretNeighbour = rendretWord + offset
                    val redigertNeighbour = redigertWord + offset
                    if (isSameUnpairedWhitespace(rendretNeighbour, redigertNeighbour, rendretBrev.tokens[rendretWord].element, redigertBrev.tokens[redigertWord].element)) {
                        pairUnchanged(rendretNeighbour, redigertNeighbour)
                    }
                }
            }
        }

        private fun isSameUnpairedWhitespace(rendretToken: Int, redigertToken: Int, rendretText: LetterTokensV2.Element, redigertText: LetterTokensV2.Element): Boolean {
            val rendret = rendretBrev.tokens.getOrNull(rendretToken) ?: return false
            val redigert = redigertBrev.tokens.getOrNull(redigertToken) ?: return false
            return rendret.isWhitespace && rendret == redigert &&
                isDeleted(rendretToken) && isInserted(redigertToken) &&
                rendret.element == rendretText && redigert.element == redigertText
        }

        private fun pairUnchanged(rendretToken: Int, redigertToken: Int) {
            pairInRedigert[rendretToken] = redigertToken
            pairInRendret[redigertToken] = rendretToken
        }

        /**
         * Inserts are marked in redigert brev's text and deletes in rendret brev's text, each in its own
         * offsets. Neighbouring changed tokens in the same text are joined into one segment.
         * ```
         *   rendret brev:   Hei gamle venn     "gamle" deleted  -> DiffSegmentV2(rendret index, 4, 9)
         *                       -----
         *   redigert brev:  Hei nye venn       "nye" inserted   -> DiffSegmentV2(redigert index, 4, 7)
         *                       +++
         * ```
         */
        fun splitDiff(): SplitDiffV2 = SplitDiffV2(inserts = changedRanges(redigertBrev, ::isInserted), deletes = changedRanges(rendretBrev, ::isDeleted))

        private fun changedRanges(brev: LetterTokensV2, isChanged: (Int) -> Boolean): List<DiffSegmentV2> = brev.texts().flatMap { text ->
            (text.firstToken + 1 until text.endToken)
                .filter(isChanged)
                .consecutiveRuns()
                .map { run -> DiffSegmentV2(text.index, brev.tokens[run.first].start, brev.tokens[run.last].end) }
        }
    }
}

private const val UNPAIRED = -1

private fun IntArray.isPaired(token: Int): Boolean = this[token] != UNPAIRED

/** Groups ascending numbers into runs of consecutive numbers: [1, 2, 3, 5, 6, 9] -> [1..3, 5..6, 9..9]. */
private fun List<Int>.consecutiveRuns(): List<IntRange> = fold(mutableListOf()) { runs, n ->
    val last = runs.lastOrNull()
    if (last != null && last.last == n - 1) runs[runs.lastIndex] = last.first..n else runs += n..n
    runs
}
