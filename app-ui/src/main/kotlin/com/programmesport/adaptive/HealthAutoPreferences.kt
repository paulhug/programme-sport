package com.programmesport.adaptive

import android.content.Context
import com.programmesport.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.jsonObject

/** Private non-secret consent/scheduling metadata only. No records, tokens, or health values. */
class HealthAutoPreferences(context: Context) : HealthAutoStore {
    private val prefs = context.getSharedPreferences("health-auto-v1", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(read())
    val state = mutable.asStateFlow()

    private fun read(): HealthAutoState {
        val value = prefs.getString("state", null) ?: return HealthAutoState()
        return try {
            require(value.length <= 16_384)
            val stored = Codec.json.parseToJsonElement(value).jsonObject
            // Consent must be a complete decision written by save(), never serializer defaults.
            require(stored.keys.containsAll(listOf("version", "generation", "config")))
            require(stored.getValue("config").jsonObject.keys.containsAll(
                listOf("enabled", "background", "categories", "days", "windows")
            ))
            Codec.json.decodeFromString<HealthAutoState>(value).also {
                require(
                    it.version == 1 && it.generation.length in 1..80 && it.pendingCount in 0..5000
                )
                it.config.validate()
            }
        } catch (_: Exception) {
            // A damaged preference can never turn consent on.
            HealthAutoState(status = HealthAutoStatus.DISABLED)
        }
    }

    override fun load(): HealthAutoState = synchronized(lock) { read() }

    override fun save(expectedGeneration: String, state: HealthAutoState): Boolean =
        synchronized(lock) {
            state.config.validate()
            if (read().generation != expectedGeneration) return@synchronized false
            check(prefs.edit().putString("state", Codec.json.encodeToString(state)).commit()) {
                "Impossible de conserver les réglages de synchronisation."
            }
            mutable.value = state
            true
        }

    companion object {
        private val lock = Any()
    }
}
