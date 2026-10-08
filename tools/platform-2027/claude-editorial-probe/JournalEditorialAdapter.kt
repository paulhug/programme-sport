package com.programmesport.adaptive

import android.os.Looper
import com.programmesport.*
import com.programmesport.editorial.*
import kotlinx.coroutines.runBlocking

/** Boundary prototype, not installed in the product. Claude's synchronous API must run on a worker. */
internal class JournalEditorialAdapter(private val repo: Repository): EditorialStore {
    private fun <T> worker(block: suspend () -> T): T {
        check(Looper.myLooper() != Looper.getMainLooper()) { "EditorialStore requires a worker thread." }
        return runBlocking { block() }
    }
    override fun history(): List<ShownEntry> = worker {
        repo.editorialState().history.map { ShownEntry(it.entryId,it.day,Slot.valueOf(it.slot.name),it.isoWeek,it.programId) }
    }
    override fun record(shown: ShownEntry) = worker {
        val committed=repo.recordEditorialShown(EditorialShown(shown.entryId,shown.day,EditorialSlot.valueOf(shown.slot.name),shown.isoWeek,shown.programId))
        // Unit record() cannot tell show() that another candidate already won. Refuse false success.
        check(committed.entryId==shown.entryId) { "Selection already committed; reload history before displaying." }
        Unit
    }
    override fun favorites(): List<Favorite> = worker {
        repo.editorialState().favorites.map { Favorite(it.entryId,it.addedAt) }
    }
    override fun setFavorite(entryId: String,on: Boolean,at: String) = worker { repo.setEditorialFavorite(entryId,on,at);Unit }
}
