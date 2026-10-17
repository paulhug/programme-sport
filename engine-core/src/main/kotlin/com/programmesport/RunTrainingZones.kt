package com.programmesport

import kotlin.math.roundToInt

/** Zones from a valid, dated standardized shuttle test, using explicit km/h to m/s
 * conversion. The laboratory Cooper conversion is unqualified and returns no zones;
 * measured Cooper results stay available to the rest of the product unchanged. */
object RunTrainingZones {
    private const val DAY = 86_400_000L

    /** Fenêtre de validité du test servant de référence (28 j, même règle que le spécifique course). */
    const val WINDOW_DAYS = 28

    enum class ZoneKind(val label: String, val lowFraction: Double, val highFraction: Double) {
        ENDURANCE("Endurance fondamentale", 0.60, 0.72),
        TEMPO("Tempo / fond actif", 0.72, 0.82),
        SEUIL("Seuil", 0.82, 0.92),
        VMA("VMA", 0.92, 1.05),
    }

    data class PaceWindow(
        val kind: ZoneKind,
        /** Allure la plus rapide de la zone (s/km) — la plus petite valeur. */
        val fastestSecondsPerKm: Int,
        /** Allure la plus lente de la zone (s/km). */
        val slowestSecondsPerKm: Int,
    ) {
        init {
            require(fastestSecondsPerKm > 0 && slowestSecondsPerKm >= fastestSecondsPerKm) { "Fenêtre d'allure invalide." }
        }

        /** Vitesse haute de la zone en km/h (tapis). */
        val fastestKmh: Double = 3600.0 / fastestSecondsPerKm
        val slowestKmh: Double = 3600.0 / slowestSecondsPerKm

        fun labelFr(): String =
            "${kind.label} : ${RunningGoals.paceLabel(fastestSecondsPerKm.toDouble())} à ${RunningGoals.paceLabel(slowestSecondsPerKm.toDouble())}/km" +
                " · ${"%.1f".format(slowestKmh)} à ${"%.1f".format(fastestKmh)} km/h"
    }

    data class VmaReference(
        /** VMA en m/s. */
        val vmaMs: Double,
        val at: Long,
        val basis: String,
        /** Une VMA issue du Cooper (Astrand) est une ESTIMATION ; un Luc Léger complet est une mesure de palier. */
        val estimated: Boolean,
    ) {
        init {
            require(vmaMs.isFinite() && vmaMs > 0) { "VMA invalide." }
        }

        val vmaKmh: Double = vmaMs * 3.6
        val vmaSecondsPerKm: Int = (1000.0 / vmaMs).roundToInt()
    }

    /**
     * VMA depuis un test Luc Léger valide : vitesse du DERNIER PALIER COMPLÈTEMENT réussi.
     * Aucune extrapolation au-delà du protocole ; le palier courant sans navette complète
     * ne compte pas.
     */
    fun fromShuttle(stage: Int, shuttle: Int, at: Long): VmaReference? {
        if (stage !in 1..ShuttleBenchmark.STAGES || shuttle !in 1..ShuttleBenchmark.count(stage)) return null
        val completed = if (shuttle == ShuttleBenchmark.count(stage)) stage else stage - 1
        if (completed < 1) return null
        // ShuttleBenchmark.speed is km/h (its cadence uses 72000/speed ms per 20 m).
        val kmh = ShuttleBenchmark.speed(completed)
        return VmaReference(kmh / 3.6, at,
            "Luc Léger : dernier palier entièrement réussi $completed ($kmh km/h)", estimated = false)
    }

    /** No qualified Cooper-to-VMA conversion is available in this integration. */
    fun fromCooper(distanceM: Double, at: Long): VmaReference? {
        // The laboratory formula distanceM * 105 / 12000 was labelled m/s but
        // produces 24.5 m/s for 2800 m. No unverified replacement prescription.
        // Keep the measured Cooper result; only its zone conversion is unavailable.
        return null
    }

    /**
     * Référence applicable depuis un test standardisé daté ; null avec raison si absent,
     * périmé ou d'un protocole non-course. Aucune invention.
     */
    fun applicable(pack: Pack, tests: List<TestResult>, now: Long): Pair<VmaReference?, String?> {
        val leger = pack.tests.firstOrNull { it.id == "leger_20m" }
        val cooper = pack.tests.firstOrNull { it.id == "cooper_720" }
        val valid = tests.filter { t ->
            t.at in (now - WINDOW_DAYS * DAY)..now && t.attempt == t.id && t.context == "standardized" &&
                t.warmupDone && t.respected && t.deviations.isEmpty() && BenchmarkReducer.validResult(t)
        }
        val legerRef = valid
            .filter { leger != null && it.protocol == leger.id && it.shuttle != null && it.shuttle!!.stage > 0 }
            .maxByOrNull { it.at }
            ?.let { fromShuttle(it.shuttle!!.stage, it.shuttle!!.shuttle, it.at) }
        val cooperRef = valid
            .filter { cooper != null && it.protocol == cooper.id && it.distanceM != null }
            .maxByOrNull { it.at }
            ?.let { fromCooper(it.distanceM!!, it.at) }
        // Un Luc Léger complet (mesure de palier) prime sur un Cooper (estimation).
        val ref = legerRef ?: cooperRef
        return ref to if (ref == null)
            "Aucun test de course valide dans les $WINDOW_DAYS derniers jours : aucune zone ni allure spécifique ne peut être prescrite ; passez un Luc Léger complet. La conversion Cooper en zones n’est pas qualifiée et ne prescrit aucune allure."
        else null
    }

    /** Fenêtre d'allure d'une zone depuis la VMA ; null si la référence manque. */
    fun paceWindow(reference: VmaReference?, kind: ZoneKind): PaceWindow? {
        val vma = reference ?: return null
        // Allure (s/km) = 1000 / (fraction × VMA m/s). Plus la fraction est haute, plus l'allure est rapide.
        val fastest = (1000.0 / (kind.highFraction * vma.vmaMs)).roundToInt()
        val slowest = (1000.0 / (kind.lowFraction * vma.vmaMs)).roundToInt()
        return PaceWindow(kind, fastest.coerceAtLeast(1), slowest.coerceAtLeast(fastest.coerceAtLeast(1)))
    }

    /** Toutes les fenêtres, avec l'estimation transportée. */
    fun allWindows(reference: VmaReference?): Map<ZoneKind, PaceWindow> =
        if (reference == null) emptyMap() else ZoneKind.entries.associateWith { paceWindow(reference, it)!!.copy() }

    /** Conversion s/km → km/h (tapis), sans arrondi trompeur. */
    fun kmh(secondsPerKm: Int): Double {
        require(secondsPerKm > 0) { "Allure invalide." }
        return 3600.0 / secondsPerKm
    }

    /** Conversion km/h → s/km ; null si la valeur est incohérente. */
    fun secondsPerKm(kmh: Double): Int? {
        if (!kmh.isFinite() || kmh <= 0) return null
        return (3600.0 / kmh).roundToInt()
    }
}
