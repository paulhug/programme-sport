package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Read-only scope follows the same 31 families as the existing import request, never the 40 decoders. */
internal object HealthSportFacts {
    data class Family(val type: String, val label: String)
    val catalog: List<Family> get() = HealthConnectArchiveMapping.requested.mapNotNull { it.simpleName }
        .sorted().map { Family(it, labels[it] ?: it.removeSuffix("Record")) }
    private val labels = mapOf(
        "ActiveCaloriesBurnedRecord" to "Énergie active", "BasalMetabolicRateRecord" to "Métabolisme basal",
        "BloodPressureRecord" to "Tension artérielle", "BodyFatRecord" to "Masse grasse", "BodyTemperatureRecord" to "Température corporelle",
        "BodyWaterMassRecord" to "Masse d’eau corporelle", "BoneMassRecord" to "Masse osseuse", "CyclingPedalingCadenceRecord" to "Cadence cycliste",
        "DistanceRecord" to "Distance", "ElevationGainedRecord" to "Dénivelé positif", "ExerciseSessionRecord" to "Séances enregistrées",
        "FloorsClimbedRecord" to "Étages", "HeartRateRecord" to "Fréquence cardiaque", "HeartRateVariabilityRmssdRecord" to "VFC RMSSD",
        "HeightRecord" to "Taille", "HydrationRecord" to "Hydratation", "LeanBodyMassRecord" to "Masse maigre",
        "MindfulnessSessionRecord" to "Pleine conscience", "NutritionRecord" to "Nutrition", "OxygenSaturationRecord" to "Saturation en oxygène",
        "PowerRecord" to "Puissance", "RespiratoryRateRecord" to "Fréquence respiratoire", "RestingHeartRateRecord" to "Fréquence cardiaque au repos",
        "SkinTemperatureRecord" to "Température cutanée", "SleepSessionRecord" to "Sommeil", "SpeedRecord" to "Vitesse",
        "StepsCadenceRecord" to "Cadence des pas", "StepsRecord" to "Pas", "TotalCaloriesBurnedRecord" to "Énergie totale",
        "Vo2MaxRecord" to "VO₂ max fourni", "WeightRecord" to "Poids")
    private val cumulative = setOf("StepsRecord", "DistanceRecord", "ActiveCaloriesBurnedRecord", "TotalCaloriesBurnedRecord")
    private val limits = "Période choisie en jour civil de l’appareil ; sources séparées, sans diagnostic ni valeur inférée. Absence de mesure ≠ zéro."
    enum class State { OBSERVATIONS, IMPORTED_WITHOUT_USABLE_FACT, NOT_RECEIVED }
    data class Inventory(val counts: Map<String, Int>, val limited: Boolean) {
        override fun toString() = "HealthSportFacts.Inventory(REDACTED)"
    }
    data class FamilyState(val family: Family, val state: State, val records: Int) {
        override fun toString() = "HealthSportFacts.FamilyState(REDACTED)"
    }
    data class Series(val metric: String, val label: String, val unit: String, val source: String, val sourceKey: String,
        val count: Int, val days: Int, val first: HealthDashboardValue, val latest: HealthDashboardValue,
        val minimum: BigDecimal, val maximum: BigDecimal, val revisions: List<String>, val restored: Int,
        val providerRevised: Boolean) { override fun toString() = "HealthSportFacts.Series(REDACTED)" }
    data class Facts(val family: Family, val state: State, val importedRecords: Int,
        val daily: List<HealthConnectDailyTotal>, val series: List<Series>, val exclusions: Int?) {
        override fun toString() = "HealthSportFacts.Facts(REDACTED)"
    }

    /** Synthetic DTO ports exercise the exact same reader; production adapters call canonical archive readers only. */
    interface Port {
        suspend fun inventory(window: HealthFacts.Window, zone: ZoneId, types: Set<String>): Inventory
        suspend fun observations(day: LocalDate, zone: ZoneId, types: Set<String>): HealthMetricRead
        suspend fun daily(window: HealthFacts.Window, zone: ZoneId): List<HealthConnectDailyTotal>
    }
    fun archive(data: HealthDataStore): Port = object : Port {
        override suspend fun inventory(window: HealthFacts.Window, zone: ZoneId, types: Set<String>): Inventory = withContext(Dispatchers.IO) {
            val records = data.current(window.from.atStartOfDay(zone).toInstant(), window.through.plusDays(1).atStartOfDay(zone).toInstant(),
                limit = 2000, types = types, detailWindow = false)
            Inventory(records.records.filter { it.raw.key.provider == "health_connect" ||
                it.raw.key.provider == "samsung_direct" && it.raw.key.type == "HeartRateType" }
                .groupingBy { it.raw.key.type }.eachCount(), records.limited)
        }
        override suspend fun observations(day: LocalDate, zone: ZoneId, types: Set<String>) =
            readHealthMetricWindow(data, HealthMetricRange(day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant()),
                zone, types = types, includeEpisodes = false)
        override suspend fun daily(window: HealthFacts.Window, zone: ZoneId) = withContext(Dispatchers.IO) {
            data.healthConnectDailyTotals(window.from, window.through.plusDays(1), zone)
        }
    }
    private fun valid(window: HealthFacts.Window) = ChronoUnit.DAYS.between(window.from, window.through) in 0..89
    // Samsung's existing heart-rate archive belongs to the same family as Health Connect's
    // continuous heart rate; it must be discoverable wherever that family can be read.
    private fun archiveTypes(type: String) = setOf(type) +
        if (type == "HeartRateRecord") setOf("HeartRateType") else emptySet()
    private fun <T> refused(window: HealthFacts.Window, zone: ZoneId, reason: String) =
        HealthFacts.Read<T>(window, zone, null, true, reason, "Choisis au maximum 90 jours ou une période moins dense.", limits)

    suspend fun catalog(port: Port, window: HealthFacts.Window, zone: ZoneId): HealthFacts.Read<List<FamilyState>> {
        if (!valid(window)) return refused(window, zone, "Fenêtre trop longue : aucun état partiel publié.")
        val families = catalog
        val inventory = port.inventory(window, zone, families.flatMap { archiveTypes(it.type) }.toSet())
        if (inventory.limited) return refused(window, zone, "Lecture trop dense : la présence de chaque famille ne peut pas être établie.")
        val daily = port.daily(window, zone).filter { it.zone == zone.id && LocalDate.parse(it.day) in window.from..window.through && it.value != null }
        return HealthFacts.Read(window, zone, families.map { family ->
            val records = archiveTypes(family.type).sumOf { inventory.counts[it] ?: 0 }
            FamilyState(family, when {
                daily.any { it.type == family.type } -> State.OBSERVATIONS
                records > 0 -> State.IMPORTED_WITHOUT_USABLE_FACT
                else -> State.NOT_RECEIVED
            }, records)
        }, false, null, null, limits + " Le catalogue décrit les enregistrements Health Connect reçus dans cette fenêtre, et la fréquence cardiaque Samsung déjà importée ; l’import n’est jamais déclenché ici.")
    }

    suspend fun read(port: Port, type: String, window: HealthFacts.Window, zone: ZoneId): HealthFacts.Read<Facts> {
        val family = catalog.singleOrNull { it.type == type }
            ?: return refused(window, zone, "Cette famille ne fait pas partie des familles sport autorisées.")
        if (!valid(window)) return refused(window, zone, "Fenêtre trop longue : aucun chiffre partiel publié.")
        val types = archiveTypes(type)
        val inventory = port.inventory(window, zone, types)
        if (inventory.limited) return refused(window, zone, "Fenêtre trop dense : aucun chiffre partiel publié.")
        val records = inventory.counts.filterKeys { it in types }.values.sum()
        if (type in cumulative) {
            val daily = port.daily(window, zone).filter { it.type == type && it.zone == zone.id &&
                LocalDate.parse(it.day) in window.from..window.through }.groupBy { it.day }
                .values.map { values -> values.maxBy { Instant.parse(it.readAt) } }.sortedBy { it.day }
            return HealthFacts.Read(window, zone, Facts(family, when {
                daily.any { it.value != null } -> State.OBSERVATIONS
                records > 0 -> State.IMPORTED_WITHOUT_USABLE_FACT
                else -> State.NOT_RECEIVED
            }, records, daily, emptyList(), null), false, null, null,
                limits + " Totaux journaliers Health Connect reçus seulement ; priorité Samsung existante, autres producteurs les jours sans Samsung. " +
                    "Le producteur individuel n’est pas fourni par ce total conservé. Aucun intervalle brut n’est additionné.")
        }
        val values = linkedMapOf<String, HealthDashboardValue>()
        var excluded = 0
        var exclusionsKnown = true
        var day = window.from
        while (day <= window.through) {
            val read = port.observations(day, zone, types)
            if (read.limited) return refused(window, zone, "Une journée est trop dense ou illisible : aucun chiffre de la fenêtre n’est publié.")
            if (!read.exclusions.complete) exclusionsKnown = false else excluded += read.exclusions.excluded ?: 0
            read.values.filter { value -> value.recordKey?.let { key -> key.type in types &&
                (key.provider == "health_connect" || key.provider == "samsung_direct" && key.type == "HeartRateType") } == true && value.at.atZone(zone).toLocalDate() == day &&
                value.personalDecision != HealthPointDecision.EXCLUDED }.forEach { values[it.observationKey ?: it.id] = it }
            if (values.size > 20_000) return refused(window, zone, "Trop d’observations : aucun extrait partiel publié.")
            day = day.plusDays(1)
        }
        val groups = values.values.groupBy { Triple(it.metric, it.unit, it.sourceKey) }
        if (groups.size > 32) return refused(window, zone, "Trop de séries distinctes : aucun extrait partiel publié.")
        val series = groups.values.map { observations ->
            val sorted = observations.sortedWith(compareBy<HealthDashboardValue> { it.at }.thenBy { it.id })
            val first = sorted.first(); val last = sorted.last()
            Series(first.metric, first.label, first.unit, first.source, first.sourceKey, sorted.size,
                sorted.map { it.at.atZone(zone).toLocalDate() }.distinct().size, first, last,
                sorted.minOf { it.value }, sorted.maxOf { it.value }, sorted.map { it.revision }.distinct(),
                sorted.count { it.personalDecision == HealthPointDecision.RESTORED }, sorted.any { it.revisionInfo?.providerRevised == true })
        }
        return HealthFacts.Read(window, zone, Facts(family, when {
            series.isNotEmpty() -> State.OBSERVATIONS
            records > 0 -> State.IMPORTED_WITHOUT_USABLE_FACT
            else -> State.NOT_RECEIVED
        }, records, emptyList(), series, excluded.takeIf { exclusionsKnown }), false, null, null, limits)
    }
}
