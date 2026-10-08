package com.programmesport.adaptive

import android.content.Context
import com.programmesport.*
import kotlinx.serialization.encodeToString

internal class AssistantViewportStore(context: Context) {
    private val preferences = context.getSharedPreferences("assistant-viewport", Context.MODE_PRIVATE)
    private fun key(conversation: String) = java.security.MessageDigest.getInstance("SHA-256")
        .digest(conversation.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    private fun decode(value: Any?): AssistantViewport? = (value as? String)?.let {
        runCatching { Codec.json.decodeFromString<AssistantViewport>(it) }.getOrNull()
            ?.takeIf(AssistantViewportPolicy::valid)
    }
    fun load(conversation: String): AssistantViewport? = decode(preferences.all[key(conversation)])
    fun save(conversation: String, position: AssistantViewport) {
        if (!AssistantViewportPolicy.valid(position)) return
        val target = key(conversation)
        val previous = load(conversation)
        // A long absence may open recent messages; it must not erase the last historical anchor.
        fun historical(marker: AssistantViewport?) = marker?.takeIf { !it.atBottom }?.anchor?.let {
            AssistantHistoryAnchor(it, marker.offset, marker.loadedCount)
        }
        val kept = position.copy(historical = historical(position) ?: position.historical ?:
            previous?.historical ?: historical(previous))
        val editor = preferences.edit().putString(target, Codec.json.encodeToString(kept))
        preferences.all.entries.filter { it.key != target }.sortedByDescending { decode(it.value)?.lastSeen ?: 0L }
            .drop(31).forEach { editor.remove(it.key) }
        editor.apply()
    }
}
