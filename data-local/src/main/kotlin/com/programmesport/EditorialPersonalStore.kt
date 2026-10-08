package com.programmesport

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** User metadata only. Corpus and selection policy belong to Editorial, not to this store. */
interface EditorialPersonalStore {
    suspend fun snapshot(): EditorialUserState
    /** Return the first committed value, including its original date/program, never the losing candidate. */
    suspend fun commit(shown: EditorialShown): EditorialShown
    suspend fun favorite(entryId: String, on: Boolean, at: String)
}

class JournalEditorialPersonalStore(private val repository: Repository) : EditorialPersonalStore {
    override suspend fun snapshot() = withContext(Dispatchers.IO) { repository.editorialState() }
    override suspend fun commit(shown: EditorialShown) = withContext(Dispatchers.IO) { repository.recordEditorialShown(shown) }
    override suspend fun favorite(entryId: String, on: Boolean, at: String) = withContext(Dispatchers.IO) {
        repository.setEditorialFavorite(entryId, on, at)
    }
}
