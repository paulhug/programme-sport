// ADOPTÉ PAR CLAUDE (2026-10-09) : préparation Work `57467b9`, relue et intégrée au produit.

package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.editorial.*
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Prepared Android binding, compiled only in the isolated Claude overlay. No selector/corpus change. */
internal sealed interface EditorialReference {
    val shown: EditorialShown
    data class Present(override val shown: EditorialShown, val entry: EditorialEntry) : EditorialReference
    data class Missing(override val shown: EditorialShown) : EditorialReference
}
internal sealed interface EditorialFavoriteReference {
    val favorite: EditorialFavorite
    data class Present(override val favorite: EditorialFavorite,val entry: EditorialEntry): EditorialFavoriteReference
    data class Missing(override val favorite: EditorialFavorite): EditorialFavoriteReference
}

/** Claude's synchronous read API sees an immutable, already loaded snapshot, never a database. */
internal class ClaudeEditorialSnapshot(val data: EditorialUserState) : EditorialStore {
    private val shown = data.history.map { ShownEntry(it.entryId,it.day,Slot.valueOf(it.slot.name),it.isoWeek,it.programId) }
    private val favored = data.favorites.map { Favorite(it.entryId,it.addedAt) }
    val favoriteIds = favored.map { it.entryId }.toSet()
    override fun history() = shown
    override fun favorites() = favored
    override fun record(shown: ShownEntry): Unit = error("Use the suspend commit returning the winning reference")
    override fun setFavorite(entryId: String,on: Boolean,at: String): Unit = error("Use the suspend favorite transaction")
}

internal class ClaudeEditorialBinding(private val store: EditorialPersonalStore, val corpus: EditorialCorpus) {
    private val mutex = Mutex()
    private fun reference(shown: EditorialShown): EditorialReference = corpus[shown.entryId]?.let {
        EditorialReference.Present(shown,it)
    } ?: EditorialReference.Missing(shown)
    suspend fun snapshot() = withContext(Dispatchers.Default) { ClaudeEditorialSnapshot(store.snapshot()) }
    suspend fun select(day: LocalDate,slot: EditorialSlot,context: DayContext = DayContext()): EditorialReference = mutex.withLock {
        withContext(Dispatchers.Default) {
            val snapshot = snapshot()
            val key = EditorialShown("key",day.toString(),slot,EditorialUserData.week(day)).key
            // Even a removed/filtered reference stays committed: never silently substitute a new phrase.
            snapshot.data.history.firstOrNull { it.key == key }?.let { return@withContext reference(it) }
            val picked = when (slot) {
                EditorialSlot.DAILY -> DailySelector(corpus).pick(day,snapshot.history(),context)
                EditorialSlot.WEEK_TITLE -> WeekTitleSelector(corpus).pick(day,snapshot.history())
            }
            reference(store.commit(EditorialShown(picked.id,day.toString(),slot,EditorialUserData.week(day),context.programId)))
        }
    }
    suspend fun favorite(id: String,on: Boolean,at: String): ClaudeEditorialSnapshot = mutex.withLock {
        withContext(Dispatchers.IO) { store.favorite(id,on,at); snapshot() }
    }
    suspend fun sheet(entry: EditorialEntry,snapshot: EditorialStore): QuoteSheet = withContext(Dispatchers.Default) {
        QuoteSheet.of(entry,snapshot)
    }
    suspend fun references(): List<EditorialReference> = withContext(Dispatchers.Default) { store.snapshot().history.map(::reference) }
    suspend fun favoriteReferences(): List<EditorialFavoriteReference> = withContext(Dispatchers.Default) {
        store.snapshot().favorites.map {favorite->corpus[favorite.entryId]?.let {EditorialFavoriteReference.Present(favorite,it)} ?: EditorialFavoriteReference.Missing(favorite)}
    }
}
