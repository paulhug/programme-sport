package com.programmesport.adaptive

import android.content.Context
import android.content.SharedPreferences
import com.programmesport.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Import Claude's IDs/dates from editorial-2027 prefs into the encrypted journal.
 * No quote text, no health data. Invalid input is an error, never an empty history.
 * Source is removed only after transaction commit; retry after interruption is idempotent. */
internal object EditorialInterimMigration {
    private val mutex = Mutex()
    private const val DONE = "work-journal-migrated-v1"
    private val keys = listOf("history", "favorites")
    fun preferences(context: Context): SharedPreferences = context.getSharedPreferences("editorial-2027", Context.MODE_PRIVATE)

    suspend fun migrate(context: Context, repository: Repository) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val prefs = preferences(context)
            if (prefs.getBoolean(DONE, false)) {
                check(keys.none(prefs::contains)) { "EDITORIAL_INTERIM_WRITER_AFTER_MIGRATION" }
                return@withLock
            }
            val source = prefs.all
            val before = keys.associateWith { key -> source[key] }
            fun raw(key: String): String? = before[key]?.let {
                check(it is String && it.length <= 16 * 1024 * 1024) { "EDITORIAL_INTERIM_INVALID_$key" }; it
            }
            val history = raw("history")?.let { Codec.json.decodeFromString<List<EditorialShown>>(it) }.orEmpty()
            val favorites = raw("favorites")?.let { Codec.json.decodeFromString<List<EditorialFavorite>>(it) }.orEmpty()
            repository.importEditorialInterim(EditorialUserState(history, favorites))
            // A stale old writer cannot have its newer values erased. It must be stopped at cutover.
            val current = prefs.all
            check(before == keys.associateWith { key -> current[key] }) { "EDITORIAL_INTERIM_CHANGED_DURING_IMPORT" }
            check(prefs.edit().remove("history").remove("favorites").putBoolean(DONE, true).commit()) { "EDITORIAL_INTERIM_CLEANUP_FAILED" }
        }
    }

    /** Explicit category erasure also prevents an old interim copy from reappearing later. */
    suspend fun eraseSource(context: Context) = withContext(Dispatchers.IO) {
        mutex.withLock {
            check(preferences(context).edit().remove("history").remove("favorites").putBoolean(DONE, true).commit()) { "EDITORIAL_INTERIM_ERASURE_FAILED" }
        }
    }
}
