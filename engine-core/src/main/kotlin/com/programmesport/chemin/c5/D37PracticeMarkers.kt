package com.programmesport.chemin.c5

import java.time.LocalDate

/** Closed machine-ID decoder only. A marker is neither evidence of completion nor an admission/permission. */
object D37PracticeMarkers {
    enum class Kind { TECHNICAL_DESCENT, NIGHT_REHEARSAL }
    data class Marker(val kind: Kind, val originalStepId: String, val nightOf: LocalDate? = null,
        val terrainStage: TechnicalDescent.TerrainStage? = null)

    fun read(stepId: String): Marker? {
        if (stepId.startsWith(D37PracticeHistory.DESCENT)) {
            val remainder = stepId.removePrefix(D37PracticeHistory.DESCENT)
            val delimiter = remainder.indexOf('/')
            if (delimiter <= 0 || delimiter == remainder.lastIndex) return null
            val stage = TechnicalDescent.TerrainStage.entries.singleOrNull {
                it.name.lowercase() == remainder.substring(0, delimiter)
            } ?: return null
            val original = remainder.substring(delimiter + 1).takeIf(::validOriginal) ?: return null
            return Marker(Kind.TECHNICAL_DESCENT, original, terrainStage = stage)
        }
        if (!stepId.startsWith(D37PracticeHistory.NIGHT)) return null
        val remainder = stepId.removePrefix(D37PracticeHistory.NIGHT)
        val delimiter = remainder.indexOf('/')
        if (delimiter <= 0 || delimiter == remainder.lastIndex) return null
        val day = runCatching { LocalDate.parse(remainder.substring(0, delimiter)) }.getOrNull() ?: return null
        val original = remainder.substring(delimiter + 1).takeIf(::validOriginal) ?: return null
        return Marker(Kind.NIGHT_REHEARSAL, original, day)
    }
    private fun validOriginal(value: String) = value.isNotBlank() && value.length <= 1024 &&
        value.none { it.code < 32 } && !D37PracticeHistory.isPractice(value)
}
