package com.programmesport

import kotlin.math.roundToInt

/** Dated standardized references only. D-44 Cooper approximations and measured Léger
 * stage references retain separate fractions and explicit km/h to m/s conversion. */
object RunTrainingZones {
    private const val DAY = 86_400_000L

    /** Fenêtre de validité du test servant de référence (28 j, même règle que le spécifique course). */
    const val WINDOW_DAYS = 28
    const val COOPER_WINDOW_DAYS = 56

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
            "${kind.label} : ${RunningGoals.paceLabel(fastestSecondsPerKm.toDouble())} à ${RunningGoals.paceLabel(slowestSecondsPerKm.toDouble())}" +
                " · ${"%.1f".format(slowestKmh)} à ${"%.1f".format(fastestKmh)} km/h"
    }

    data class VmaReference(
        /** VMA en m/s. */
        val vmaMs: Double,
        val at: Long,
        val basis: String,
        /** D-44 Cooper is an approximation; a complete Léger is a measured stage. */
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

    /** D-44 arithmetic only. Protocol, date, competing sources and pain need caller guards. */
    fun fromCooper(distanceM: Double, at: Long): VmaReference? {
        val kmh = CooperEstimate.trainingVmaKmh(distanceM) ?: return null
        return VmaReference(kmh / 3.6, at,
            "Cooper : $distanceM m en 12 min, VMA estimée $kmh km/h (approximation D-44)", estimated = true)
    }

    data class Selection(val reference: VmaReference?, val test: TestResult?,
        /** A more recent direct performance is kept as itself, never converted into a Léger. */
        val preferredTenKm: TestResult? = null, val reason: String? = null)

    /**
     * Référence applicable depuis un test standardisé daté ; null avec raison si absent,
     * périmé ou d'un protocole non-course. Aucune invention.
     */
    fun applicable(pack: Pack, tests: List<TestResult>, now: Long): Pair<VmaReference?, String?> {
        val selection = select(pack, tests, now)
        return selection.reference to selection.reason
    }

    /** Canonical arbitration retains the actual test identity. No clock, writes or 10 km formula. */
    fun select(pack: Pack, tests: List<TestResult>, now: Long): Selection {
        val leger = pack.tests.firstOrNull { it.id == "leger_20m" }
        val cooper = pack.tests.firstOrNull { it.id == "cooper_720" }
        val tenKm = pack.tests.firstOrNull { it.id == "run_10k" && it.guided?.mode == BenchmarkMode.RUN_TIME && it.guided?.distanceM == 10_000.0 }
        val protocols = setOfNotNull(leger?.id, cooper?.id, tenKm?.id)
        if (tests.groupBy { it.id }.values.any { rows -> rows.any { it.protocol in protocols } && rows.distinct().size > 1 })
            return Selection(null, null, reason = "Résultats contradictoires du même identifiant : résoudre les sources avant toute allure.")
        val valid = tests.filter { t ->
            t.at in 0..now && t.attempt == t.id && t.context == "standardized" &&
                t.warmupDone && t.respected && t.deviations.isEmpty() && BenchmarkReducer.validResult(t)
        }.distinct()
        val candidates = valid.mapNotNull { test ->
            val ref = when {
                leger != null && test.protocol == leger.id && test.version == leger.version && test.at >= now - WINDOW_DAYS * DAY &&
                    test.shuttle != null && test.shuttle!!.stage > 0 &&
                    leger.guided?.mode == BenchmarkMode.SHUTTLE &&
                    test.conditions?.sound == true && test.conditions?.audioVersion == ShuttleBenchmark.VERSION &&
                    test.audio == ShuttleBenchmark.VERSION && test.conditions?.course?.surface != "treadmill" &&
                    test.seconds?.let { it > 0 } == true ->
                    fromShuttle(test.shuttle!!.stage, test.shuttle!!.shuttle, test.at)
                cooper != null && cooper.guided?.mode == BenchmarkMode.RUN_DISTANCE && cooper.guided?.capSeconds == 720 &&
                    test.at >= now - COOPER_WINDOW_DAYS * DAY && RunningGoals.eligible(cooper, test, now) ->
                    test.distanceM?.let { fromCooper(it, test.at) }
                else -> null
            }
            ref?.let { test to it }
        }
        val newest = candidates.maxWithOrNull(compareBy<Pair<TestResult, VmaReference>> { it.first.at }
            .thenBy { !it.second.estimated }.thenBy { it.first.id })
        if (newest != null) {
            val tied = candidates.filter { it.first.at == newest.first.at && it.second.estimated == newest.second.estimated }
            if (tied.map { it.second.vmaMs }.distinct().size > 1)
                return Selection(null, null, reason = "Les derniers repères de même date se contredisent ; aucune allure n'est choisie arbitrairement.")
            val direct = if (newest.second.estimated) valid
                .filter { tenKm != null && RunningGoals.eligible(tenKm, it, now) && now-it.at in 0 until WINDOW_DAYS*DAY && it.at >= newest.first.at }
                .maxWithOrNull(compareBy<TestResult> { it.at }.thenBy { it.id }) else null
            if (direct != null) return Selection(null, direct, direct,
                "Un 10 km chronométré plus récent ou de même date est une référence plus directe ; aucune zone Cooper ne lui est substituée.")
            return Selection(newest.second, newest.first)
        }
        return Selection(null, null, reason =
            "Aucun Léger valide dans les $WINDOW_DAYS derniers jours ni Cooper complet, plat et valide dans les $COOPER_WINDOW_DAYS derniers jours : aucune allure spécifique ne peut être prescrite.")
    }

    /** Fenêtre d'allure d'une zone depuis la VMA ; null si la référence manque. */
    fun paceWindow(reference: VmaReference?, kind: ZoneKind): PaceWindow? {
        val vma = reference ?: return null
        // Allure (s/km) = 1000 / (fraction × VMA m/s). Plus la fraction est haute, plus l'allure est rapide.
        val (low, high) = if (vma.estimated) when (kind) {
            ZoneKind.ENDURANCE -> 0.60 to 0.70
            ZoneKind.TEMPO -> 0.75 to 0.80
            ZoneKind.SEUIL -> 0.80 to 0.88
            ZoneKind.VMA -> 0.95 to 1.00
        } else kind.lowFraction to kind.highFraction
        val fastest = (1000.0 / (high * vma.vmaMs)).roundToInt()
        val slowest = (1000.0 / (low * vma.vmaMs)).roundToInt()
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
