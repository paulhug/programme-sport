package com.programmesport

import java.time.LocalDate

/** D38 declarations, never inferred from prose, an equipment exercise or a temperature threshold. */
enum class LoadedTerrain { FLAT, HILLY }
enum class CarryChange { INITIAL, MAINTAIN, LOAD, DURATION }
enum class LoadedHeat { UNKNOWN, NOT_STRONG, STRONG }

/** Already supplied voluntary statement or authorized classifier; no weather/Health read is made here. */
data class LoadedHeatSignal(val forCivilDay: LocalDate, val heat: LoadedHeat)

data class LoadedWalkRequest(val carriedKg: Double?, val terrain: LoadedTerrain?,
    val change: CarryChange, val durationSeconds: Long? = null, val heat: LoadedHeatSignal? = null)

/** Total is a prescription, not a measured performance; all carried weight stays outside Step.load. */
data class LoadedWalkDose(val totalSeconds: Long, val carriedKg: Double, val terrain: LoadedTerrain, val change: CarryChange)

data class LoadedWalkReport(val plan: Plan?, val dose: LoadedWalkDose?, val blockers: List<String>,
    val sources: List<SourceRef>, val notes: List<String>, val accompanied: Boolean = false) {
    val writes: Boolean get() = false
}

data class RaceKitRequest(val carriedKg: Double?, val deadline: SourceRef?, val heat: LoadedHeatSignal? = null)

data class RaceKitReport(val original: Plan?, val plan: Plan?, val carriedKg: Double?, val applied: Boolean,
    val blockers: List<String>, val sources: List<SourceRef>, val notes: List<String>) {
    val writes: Boolean get() = false
}
