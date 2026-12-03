package no.nav.pensjon.brev.skribenten.letter.v2

import no.nav.pensjon.brev.skribenten.common.diff.DiffEntry
import no.nav.pensjon.brev.skribenten.common.diff.DiffEntry.Delete
import no.nav.pensjon.brev.skribenten.common.diff.DiffEntry.Insert
import no.nav.pensjon.brev.skribenten.common.diff.DiffEntry.Replace
import no.nav.pensjon.brev.skribenten.common.diff.DiffEntry.Unchanged
import no.nav.pensjon.brev.skribenten.common.diff.EditScript
import no.nav.pensjon.brev.skribenten.common.diff.EditScriptCursor
import no.nav.pensjon.brev.skribenten.common.diff.ReplaceAwareEditScriptCursor.StableIndexState
import no.nav.pensjon.brev.skribenten.common.diff.ReplaceAwareEditScriptCursor.StableIndices
import no.nav.pensjon.brev.skribenten.letter.v2.EditLetterWordTokenizerV2.Token

class TokenCursorV2(editScript: EditScript<Token>) {
    @PublishedApi internal val insertCursor = EditScriptCursor(editScript.new, editScript.inserts)
    @PublishedApi internal val deleteCursor = EditScriptCursor(editScript.old, editScript.deletes)

    val hasNext: Boolean get() = insertCursor.hasNext || deleteCursor.hasNext
    fun peek(): Token? = insertCursor.peek() ?: deleteCursor.peek()

    @PublishedApi
    internal fun canReplace(deleted: Token, inserted: Token): Boolean =
        deleted::class == inserted::class &&
            (deleted !is Token.Block || deleted.type.kind() == (inserted as Token.Block).type.kind())

    inline fun <reified E : Token> consumeIf(): DiffEntry<E>? {
        val insertPeek = insertCursor.peekBoth<E>()
        val deletePeek = deleteCursor.peekBoth<E>()

        return when {
            insertPeek?.second != null && deletePeek?.second != null && canReplace(deletePeek.first, insertPeek.first) -> {
                insertCursor.requireAndConsume<E>()
                deleteCursor.requireAndConsume<E>()
                Replace(deletePeek.first, insertPeek.first)
            }
            deletePeek?.second != null -> {
                deleteCursor.requireAndConsume<E>()
                Delete(deletePeek.first)
            }
            insertPeek?.second != null -> {
                insertCursor.requireAndConsume<E>()
                Insert(insertPeek.first)
            }
            insertPeek != null && deletePeek != null -> {
                require(insertPeek.first == deletePeek.first) {
                    "Cursors desynchronized: Unchanged tokens must be equal, but got insert=${insertPeek.first} and delete=${deletePeek.first}"
                }
                insertCursor.requireAndConsume<E>()
                deleteCursor.requireAndConsume<E>()
                Unchanged(insertPeek.first)
            }
            else -> null
        }
    }

    inline fun <reified E : Token> requireAndConsume(): E {
        val result = consumeIf<E>()
        require(result != null) { "Expected ${E::class.simpleName} token, got: ${peek()}" }
        return result.token
    }

    inline fun <reified E : Token> forEachIndexed(action: (insertIndex: Int, deleteIndex: Int, DiffEntry<E>) -> Unit) {
        var insertIndex = 0
        var deleteIndex = 0
        while (true) {
            val entry = consumeIf<E>() ?: break
            action(insertIndex, deleteIndex, entry)
            if (entry !is Delete) insertIndex++
            if (entry !is Insert) deleteIndex++
        }
    }

    inline fun <reified E : Token> forEachIndexedStable(
        state: StableIndexState = StableIndexState(),
        action: (indices: StableIndices, entry: DiffEntry<E>) -> Boolean,
    ) {
        while (true) {
            val entry = consumeIf<E>() ?: break
            val stableDeleteIndex = if (entry is Insert) state.lastDeleteIndex else state.deleteIndex
            val insertSideWasDecoy = action(StableIndices(state.insertIndex, state.deleteIndex, stableDeleteIndex), entry)
            if (entry !is Delete && !insertSideWasDecoy) state.insertIndex++
            if (entry !is Insert) {
                state.lastDeleteIndex = state.deleteIndex
                state.deleteIndex++
            }
        }
    }

    inline fun <reified E : Token, R> fold(initial: R, action: (R, DiffEntry<E>) -> R): R {
        var accumulator = initial
        while (true) {
            val entry = consumeIf<E>() ?: break
            accumulator = action(accumulator, entry)
        }
        return accumulator
    }
}
