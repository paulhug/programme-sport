package com.programmesport.editorial.citation

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Mémoire de cycle. Le fichier survit au redémarrage du processus. */
class CitationHistoryState(
    var cycleShown: MutableList<String> = mutableListOf(),
    var carry: MutableList<String> = mutableListOf(),
)

interface CitationHistoryStore {
    fun load(): CitationHistoryState
    fun save(history: CitationHistoryState)
}

class MemoryCitationHistory(var history: CitationHistoryState = CitationHistoryState()) : CitationHistoryStore {
    override fun load(): CitationHistoryState = history
    override fun save(history: CitationHistoryState) {
        this.history = history
    }
}

class JsonFileCitationHistory(private val path: Path) : CitationHistoryStore {
    override fun load(): CitationHistoryState {
        if (!Files.exists(path)) return CitationHistoryState()
        val raw = json.decodeFromString(CitationHistoryFile.serializer(), Files.readString(path))
        return CitationHistoryState(raw.cycleShown.toMutableList(), raw.carry.toMutableList())
    }

    override fun save(history: CitationHistoryState) {
        val parent = path.parent
        if (parent != null) Files.createDirectories(parent)
        val payload = json.encodeToString(
            CitationHistoryFile.serializer(),
            CitationHistoryFile(
                version = 1,
                cycleShown = history.cycleShown.toList(),
                carry = history.carry.toList(),
            ),
        ) + "\n"
        val temporary = path.resolveSibling(path.fileName.toString() + ".tmp")
        Files.writeString(temporary, payload)
        try {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private companion object {
        val json = Json { prettyPrint = true; prettyPrintIndent = "  "; encodeDefaults = true }
    }
}

@Serializable
internal data class CitationHistoryFile(
    val version: Int = 1,
    @SerialName("cycle_shown") val cycleShown: List<String> = emptyList(),
    val carry: List<String> = emptyList(),
)
