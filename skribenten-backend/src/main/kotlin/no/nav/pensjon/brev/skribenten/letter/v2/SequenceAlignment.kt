package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.common.diff.shortestEditScript

internal sealed interface Aligned<T : Any> {
    data class Match<T : Any>(val old: T?, val new: T, val oldIndex: Int, val newIndex: Int, val unchanged: Boolean) : Aligned<T>
    data class Deleted<T : Any>(val old: T, val oldIndex: Int, val newPosition: Int) : Aligned<T>
}

internal fun <T : Any> align(old: List<T>, new: List<T>, key: (T) -> Any, similarity: (T, T) -> Int?): List<Aligned<T>> {
    val script = shortestEditScript(old.map(key), new.map(key))
    val deleted = script.deletes.mapTo(HashSet()) { it.position }
    val inserted = script.inserts.mapTo(HashSet()) { it.position }
    val result = mutableListOf<Aligned<T>>()
    var i = 0
    var j = 0
    while (i < old.size || j < new.size) {
        if (i < old.size && j < new.size && i !in deleted && j !in inserted) {
            result += Aligned.Match(old[i], new[j], i, j, unchanged = true)
            i++
            j++
            continue
        }
        var oldEnd = i
        while (oldEnd < old.size && oldEnd in deleted) oldEnd++
        var newEnd = j
        while (newEnd < new.size && newEnd in inserted) newEnd++
        alignGap(old, i, oldEnd, new, j, newEnd, similarity, result)
        i = oldEnd
        j = newEnd
    }
    return result
}

private fun <T : Any> alignGap(
    old: List<T>, oldStart: Int, oldEnd: Int,
    new: List<T>, newStart: Int, newEnd: Int,
    similarity: (T, T) -> Int?,
    result: MutableList<Aligned<T>>,
) {
    val m = oldEnd - oldStart
    val n = newEnd - newStart
    val weight = (minOf(m, n) + 1).toLong()
    val pairScore = Array(m) { a -> LongArray(n) { b -> similarity(old[oldStart + a], new[newStart + b])?.let { it * weight + 1 } ?: -1 } }
    val best = Array(m + 1) { LongArray(n + 1) }
    for (a in m - 1 downTo 0) {
        for (b in n - 1 downTo 0) {
            val pair = pairScore[a][b].takeIf { it >= 0 }?.let { best[a + 1][b + 1] + it } ?: -1
            best[a][b] = maxOf(best[a + 1][b], best[a][b + 1], pair)
        }
    }

    var a = 0
    var b = 0
    var nextOld = 0
    var nextNew = 0
    fun emitUntil(oldUntil: Int, newUntil: Int) {
        while (nextOld < oldUntil) {
            result += Aligned.Deleted(old[oldStart + nextOld], oldStart + nextOld, newStart + nextNew)
            nextOld++
        }
        while (nextNew < newUntil) {
            result += Aligned.Match(null, new[newStart + nextNew], -1, newStart + nextNew, unchanged = false)
            nextNew++
        }
    }
    while (a < m && b < n) {
        val pair = pairScore[a][b]
        when {
            pair >= 0 && best[a][b] == best[a + 1][b + 1] + pair -> {
                emitUntil(a, b)
                result += Aligned.Match(old[oldStart + a], new[newStart + b], oldStart + a, newStart + b, unchanged = false)
                nextOld = ++a
                nextNew = ++b
            }
            best[a][b] == best[a + 1][b] -> a++
            else -> b++
        }
    }
    emitUntil(m, n)
}

internal fun commonWordCount(old: List<String>, new: List<String>): Int {
    val oldWords = old.filter { it.isNotEmpty() }
    val newWords = new.filter { it.isNotEmpty() }
    return (oldWords.size + newWords.size - shortestEditScript(oldWords, newWords).all.size) / 2
}
