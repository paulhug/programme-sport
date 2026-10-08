package com.programmesport.adaptive

import android.content.Context
import com.programmesport.*
import kotlinx.serialization.encodeToString

internal class AssistantViewportStore(context: Context) {
    private val preferences = context.getSharedPreferences("assistant-viewport", Context.MODE_PRIVATE)
    private fun key(conversation: String) = java.security.MessageDigest.getInstance("SHA-256")
        .digest(conversation.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    fun load(conversation: String): AssistantViewport? = preferences.getString(key(conversation), null)?.let {
        runCatching { Codec.json.decodeFromString<AssistantViewport>(it) }.getOrNull()
    }
    fun save(conversation: String, position: AssistantViewport) {
        val target = key(conversation)
        val previous = load(conversation)
        // A long absence may open recent messages; it must not erase the last historical anchor.
        fun historical(marker: AssistantViewport?) = marker?.takeIf { !it.atBottom }?.anchor?.let {
            AssistantHistoryAnchor(it, marker.offset, marker.loadedCount)
        }
        val kept = position.copy(historical = historical(position) ?: position.historical ?:
            previous?.historical ?: historical(previous))
        val editor = preferences.edit().putString(target, Codec.json.encodeToString(kept))
        preferences.all.keys.filter { it != target }.sortedByDescending { name ->
            runCatching { Codec.json.decodeFromString<AssistantViewport>(preferences.getString(name, null)!!).lastSeen }.getOrDefault(0L)
        }.drop(31).forEach(editor::remove)
        editor.apply()
    }
}
