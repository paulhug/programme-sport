package com.programmesport.adaptive

import com.programmesport.BenchmarkConditions
import com.programmesport.ContentPack
import com.programmesport.ShuttleBenchmark
import com.programmesport.TestProtocol
import com.programmesport.TestResult
import com.programmesport.experience.programs.*
import java.time.LocalDateTime
import java.time.ZoneId

/*
 * Banc des batteries de tests : données de DÉMONSTRATION du prototype (jamais versées dans le produit ni dans le journal).
 * Jeudi 8 octobre 2026, Paris, tel que `AssessmentBatteryEngine.build` et le journal le rendraient :
 * - « Sélection automne » (Luc Léger → tractions → gainage), en cours : le Luc Léger fait à 18:20, repos de 15 min avant
 *   les tractions (une fois précédente le 11 septembre), gainage à faire ;
 * - « Bilan de rentrée », à faire : les tractions d'abord, bloquées faute de repère facile récent ;
 * - « Été », interrompue : la suspension corrigée après coup, le résultat des pompes supprimé du journal.
 */
object Battery2027Demo {
    val zone: ZoneId = ZoneId.of("Europe/Paris")
    val protocols: List<TestProtocol> by lazy { ContentPack.load().tests }
    fun at(s: String): Long = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private val p by lazy { protocols.associateBy { it.id } }

    private fun result(id: String, protocol: String, value: Double, at: Long, conditions: String? = null) =
        TestResult(id, protocol, value, at, true, true, attempt = id, conditions = conditions?.let { BenchmarkConditions(it, warmupDose = 2) })

    val legerTotal = ShuttleBenchmark.result(6, 9).total
    private val autumnItems = listOf(
        BatteryItem2027("a1", "leger_20m", 1, restMinutesBefore = 0),
        BatteryItem2027("a2", "pullup_max", 2, restMinutesBefore = 15, target = BatteryTarget2027("pullup_max", 8.0)),
        BatteryItem2027("a3", "plank_120", 3, restMinutesBefore = 5, target = BatteryTarget2027("plank_120", 120.0)),
    )
    private val autumn = Battery2027("autumn", "Sélection automne", autumnItems, Battery2027.Status.IN_PROGRESS, at("2026-10-01T09:00"),
        personalTargets = mapOf("leger_20m" to BatteryTarget2027("leger_20m", legerTotal + 10.0)))
    private val leger = result("ll", "leger_20m", legerTotal.toDouble(), at("2026-10-08T18:20"), "Gymnase, sol sec")
    private val pullupBefore = result("pu-old", "pullup_max", 5.0, at("2026-09-11T18:40"), "Barre fixe, prise pronation")

    /** Les résultats que « Préparer l'épreuve » note à la place du test guidé (prototype seulement). */
    fun demoResult(itemId: String): TestResult? = when (itemId) {
        "a2" -> result("pu", "pullup_max", 6.0, at("2026-10-08T18:38"), "Barre fixe, prise pronation")
        "a3" -> result("pl", "plank_120", 135.0, at("2026-10-08T18:52"), "Tapis, avant-bras")
        "r1" -> result("pu2", "pullup_max", 7.0, at("2026-10-08T19:10"))
        else -> null
    }

    private fun stages(items: List<BatteryItem2027>, blockers: Map<String, List<String>> = emptyMap()) = items.map {
        BatteryStage2027(it.id, p.getValue(it.protocolId), "", emptyList(), blockers[it.id].orEmpty(), it.restMinutesBefore)
    }

    val autumnInput: BatteryInput2027 by lazy {
        BatteryInput2027(BatteryReport2027(autumn, stages(autumnItems), listOf(
            BatteryReview2027("a1", "leger_20m", leger, false, -10.0, attemptedAt = leger.at),
            BatteryReview2027("a2", "pullup_max", null, true, null, previous = pullupBefore),
            BatteryReview2027("a3", "plank_120", null, true, null),
        )), protocols, 390, false, at("2026-10-08T18:26"), zone)
    }

    const val MARKER = "Un repère facile complet de moins de 7 jours est nécessaire sur ce mouvement exact, avec technique et marge connues. " +
        "Commencez par une prise de repères ou une séance facile."
    private val rentreeItems = listOf(
        BatteryItem2027("r1", "pullup_max", 1),
        BatteryItem2027("r2", "dips_max", 2, restMinutesBefore = 240),
        BatteryItem2027("r3", "hang_max", 3, restMinutesBefore = 10),
    )
    val rentreeInput: BatteryInput2027 by lazy {
        BatteryInput2027(BatteryReport2027(Battery2027("rentree", "Bilan de rentrée", rentreeItems, Battery2027.Status.PLANNED, at("2026-10-05T09:00")),
            stages(rentreeItems, mapOf("r1" to listOf(MARKER), "r2" to listOf(MARKER))),
            rentreeItems.map { BatteryReview2027(it.id, it.protocolId, null, true, null) }), protocols, 390, false, at("2026-10-08T18:00"), zone)
    }

    private val summerItems = listOf(
        BatteryItem2027("s1", "hang_max", 1),
        BatteryItem2027("s2", "pushup_max", 2, restMinutesBefore = 10),
    )
    private val hang = result("hg", "hang_max", 52.0, at("2026-07-02T10:15"), "Barre du parc, sans magnésie")
    val summerInput: BatteryInput2027 by lazy {
        BatteryInput2027(BatteryReport2027(Battery2027("summer", "Été", summerItems, Battery2027.Status.PARTIAL, at("2026-07-01T09:00")),
            stages(summerItems), listOf(
                BatteryReview2027("s1", "hang_max", hang, false, null, attemptedAt = hang.at, corrections = listOf("Chronomètre lancé trop tard")),
                BatteryReview2027("s2", "pushup_max", null, true, null, resultDeleted = true),
            )), protocols, 390, false, at("2026-10-08T18:00"), zone)
    }

    val all: List<BatteryInput2027> get() = listOf(autumnInput, rentreeInput, summerInput)

    /** Identifiants neufs du prototype (« demo-1 », « demo-2 »…), un compteur par hôte. */
    fun ids(): () -> String { var n = 0; return { "demo-${++n}" } }
}
