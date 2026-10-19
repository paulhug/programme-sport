package com.programmesport.healtharchive

import kotlinx.serialization.json.*

/** Identité de lecture, pas preuve de couverture ni consentement. Jamais déduite du nom du producteur. */
data class HealthImportReadingScope(val source: HealthImportSource, val families: Set<String>) {
    override fun toString() = "HealthImportReadingScope(REDACTED)"
}

object HealthImportReadingScopes {
    fun of(run: HealthImportRun, taskId: String, key: RecordKey): HealthImportReadingScope? {
        if (run.status != HealthImportStatus.CONFIRMED) return null
        val task = run.tasks.singleOrNull { it.id == taskId } ?: return null
        val source = HealthImportIdentity.source(run)
        fun text(name: String) = (task.spec[name] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val families = when (source) {
            HealthImportSource.HEALTH_CONNECT -> {
                if (key.provider != "health_connect" || task.parent != null || text("type") != key.type ||
                    text("mode") !in setOf("snapshot", "changes")) return null
                setOf(key.type)
            }
            HealthImportSource.SAMSUNG_DIRECT -> {
                if (key.provider != "samsung_direct") return null
                val kind = text("kind")?.takeIf { it.length <= 160 } ?: return null
                if (kind == "ASSOCIATED_SLEEP") {
                    val parent=task.parent ?: return null
                    if (parent.provider != "samsung_direct" || parent.type != "SleepType" ||
                        text("child") !in setOf("BLOOD_OXYGEN", "SKIN_TEMPERATURE")) return null
                    setOf("RECORD:SLEEP", "RECORD:" + text("child"))
                } else {
                    if (task.parent != null || !kind.matches(Regex("(RECORD|CHANGES|TOTAL):[A-Z0-9_]+"))) return null
                    setOf(if (kind.startsWith("CHANGES:")) "RECORD:" + kind.substringAfter(':') else kind)
                }
            }
            HealthImportSource.LEGACY_ARCHIVE -> emptySet()
            HealthImportSource.UNKNOWN -> return null
        }
        return HealthImportReadingScope(source, families)
    }
}
