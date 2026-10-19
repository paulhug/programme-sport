package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CW-ENGINES-002 — défaut de sécurité démontré puis CORRIGÉ : unité de la VMA.
 *
 * RunTrainingZones lisait `ShuttleBenchmark.speed(palier)` (km/h, protocole Léger : 8 + 0,5 ×
 * palier) comme des m/s, et le Cooper `d × 105 / 12 000` donnait 22,75 m/s pour 2600 m.
 * Effet observé : fractionné prescrit à 87–99 s/km (Léger palier 6) et 42–48 s/km (Cooper
 * 2600 m). Ces tests étaient rouges sur `6a21b22` (anciennement ignorés dans cette référence du laboratoire) et sont verts après correctif.
 *
 * Bornes de plausibilité : elles ne fixent aucune règle nouvelle, elles découlent du protocole
 * lui-même — un palier Léger va de 8,5 à 18,5 km/h (paliers 1 à 21) et les zones vont de
 * 60 % à 105 % de la VMA (RunTrainingZones.ZoneKind).
 *
 * Consolidation canonique : RunTrainingZones suit la politique Android (dernier palier
 * entièrement réussi, aucune zone depuis un Cooper). Les tests Cooper visent désormais
 * l'estimation séparée [CooperEstimate], qui n'est pas branchée sur la prescription.
 */
class CwEngines002VmaUnitsDefectTest {
    private val S = CwEngines002Scenarios

    private val minKmh = RunTrainingZones.ZoneKind.ENDURANCE.lowFraction * ShuttleBenchmark.speed(1)
    private val maxKmh = RunTrainingZones.ZoneKind.VMA.highFraction * ShuttleBenchmark.speed(ShuttleBenchmark.STAGES)
    /** Allure la plus rapide admissible (s/km) : 105 % du palier 21. */
    private val fastestPace = (3600.0 / maxKmh).toInt()
    /** Allure la plus lente admissible pour une zone VMA (s/km) : 60 % du palier 1. */
    private val slowestPace = (3600.0 / minKmh).toInt() + 1

    @Test fun LegerVmaUsesTheStageSpeedInKmPerHour() {
        val ref = RunTrainingZones.fromShuttle(6, 9, S.NOW)!!
        assertEquals(ShuttleBenchmark.speed(6), ref.vmaKmh, 1e-9)
        val plan = RunSessionsOnDemand.explain(S.pack, S.input(S.history), listOf(S.leger()), S.NOW, RunSessionsOnDemand.Kind.VMA, 60).report.plan!!
        val fastest = plan.steps.filter { it.exercise == "run" }.mapNotNull { it.paceLow }.minOrNull()!!
        // Allure la plus rapide possible à 105 % de la VMA du palier, en s/km.
        assertTrue("allure prescrite $fastest s/km", fastest >= (1000.0 / (1.05 * ShuttleBenchmark.speed(6) / 3.6)).toInt() - 1)
    }

    @Test fun CooperVmaStaysInTheOrderOfTheMeasuredMeanSpeed() {
        val ref = CooperEstimate.estimate(2600.0)!!
        val meanMs = 2600.0 / 720.0
        // Une VMA estimée ne peut pas valoir plusieurs fois la vitesse moyenne tenue 12 minutes.
        assertTrue("VMA ${ref.vmaMs} m/s pour une moyenne de $meanMs m/s", ref.vmaMs < meanMs * 1.5)
        assertTrue(ref.vmaMs >= meanMs * 0.9)
    }

    @Test fun EveryStageGivesPaceWindowsInsideTheProtocolRange() {
        for (stage in 1..ShuttleBenchmark.STAGES) {
            val ref = RunTrainingZones.fromShuttle(stage, ShuttleBenchmark.count(stage), S.NOW)!!
            for (kind in RunTrainingZones.ZoneKind.values()) {
                val w = RunTrainingZones.paceWindow(ref, kind)!!
                assertTrue("palier $stage $kind ${w.fastestSecondsPerKm}", w.fastestSecondsPerKm >= fastestPace)
                assertTrue("palier $stage $kind ${w.slowestSecondsPerKm}", w.slowestSecondsPerKm <= slowestPace)
            }
        }
    }

    @Test fun CooperOverAPlausibleDistanceRangeStaysNearTheMeanSpeed() {
        // Domaine de validité de VO2 ≈ 3,5 × km/h (Léger & Mercier 1984) : 8 à 25 km/h, soit
        // environ 1760 à 4400 m au Cooper. En dessous, l'estimation sous-estime (limite dite,
        // non transformée en règle ici).
        for (d in 1800..4000 step 100) {
            val ref = CooperEstimate.estimate(d.toDouble())!!
            val mean = d / 720.0
            assertTrue("$d m : ${ref.vmaMs} m/s", ref.vmaMs in (mean * 0.75)..(mean * 1.2))
        }
    }

    @Test fun EveryVmaDerivedPaceOnTheScenarioMatrixIsPlausible() {
        val kinds = RunSessionsOnDemand.Kind.values().filter { it != RunSessionsOnDemand.Kind.EASY }
        var checked = 0
        for (c in S.contexts) for (k in kinds) for (m in listOf(30, 45, 60, 90)) {
            val tests = c.tests + listOf(S.leger())
            val plan = RunSessionsOnDemand.explain(S.pack, c.input, tests, S.NOW, k, m).report.plan ?: continue
            plan.steps.filter { it.exercise == "run" }.forEach { s ->
                listOfNotNull(s.paceLow, s.paceHigh).forEach { p ->
                    checked++
                    assertTrue("${c.id}/$k/$m ${s.id} : $p s/km", p >= fastestPace)
                }
            }
        }
        assertTrue(checked > 0)
    }
}
