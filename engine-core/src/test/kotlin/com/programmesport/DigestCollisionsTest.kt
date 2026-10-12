package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

/**
 * SPORT-S-01 et SPORT-S-02 — non-régression du digest des entrées.
 * (1) Le séparateur ne peut plus fusionner un id contenant `§` avec le champ suivant.
 * (2) `exerciseTarget` (charge visée) change l'empreinte : 60 kg ≠ 65 kg.
 *
 * Corps repris de `DigestCollisionsTest` au SHA `2e6cba8acc3e7fcf65b050bd691ec587835d32d7`.
 * L'appel vise `SportInputDigest` : le produit n'embarque pas l'objet `SportDecisions` du laboratoire.
 */
class DigestCollisionsTest {

    private val now = Instant.parse("2026-10-12T08:00:00Z").toEpochMilli()
    private val pack = ContentPack.load()

    private fun baseGoal(id: String, target: ExerciseGoalSpec? = null) = Goal(
        id = id,
        name = id,
        quality = "strength",
        metric = "general_$id",
        target = null,
        unit = "qualité",
        priority = 1.0,
        deadline = null,
        status = GoalStatus.ACTIVE,
        created = now,
        modified = now,
        exerciseTarget = target,
    )

    private fun input(goals: List<Goal>, activities: List<Activity> = emptyList()) =
        Input(activities, goals, emptyList(), emptyList(), Settings())

    @Test
    fun `SPORT-S-02 - charges differentes = digests differents`() {
        val spec60 = ExerciseGoalSpec("squat", GoalMeasure.LOAD, Load(LoadKind.BAR_TOTAL, 60.0, "bar", 20.0), reps = 5)
        val spec65 = spec60.copy(load = Load(LoadKind.BAR_TOTAL, 65.0, "bar", 20.0))
        val d60 = SportInputDigest.inputsDigest(pack, input(listOf(baseGoal("g1", spec60))), emptyList(), now)
        val d65 = SportInputDigest.inputsDigest(pack, input(listOf(baseGoal("g1", spec65))), emptyList(), now)
        assertNotEquals("60 kg et 65 kg doivent produire des empreintes distinctes", d60, d65)
    }

    @Test
    fun `SPORT-S-02 - toute evolution de l'objectif d'exercice change le digest`() {
        val spec = ExerciseGoalSpec("pullup", GoalMeasure.REPS, reps = 8)
        val dReps8 = SportInputDigest.inputsDigest(pack, input(listOf(baseGoal("g1", spec))), emptyList(), now)
        val dReps10 = SportInputDigest.inputsDigest(pack, input(listOf(baseGoal("g1", spec.copy(reps = 10)))), emptyList(), now)
        assertNotEquals(dReps8, dReps10)
        val dSide = SportInputDigest.inputsDigest(pack, input(listOf(baseGoal("g1", spec.copy(perSide = true)))), emptyList(), now)
        assertNotEquals(dReps8, dSide)
    }

    @Test
    fun `SPORT-S-01 - identifiant contenant le separateur ne fusionne plus les champs`() {
        // Avant la correction : id « g§1 » + nom « x » == id « g » + nom « 1§x » sous le
        // même digest. L'encodage longueur-préfixe rend la frontière inambiguë.
        val g1 = baseGoal("g\u00a71").copy(name = "x", quality = "strength")
        val g2 = baseGoal("g").copy(name = "1\u00a7x", quality = "strength")
        val d1 = SportInputDigest.inputsDigest(pack, input(listOf(g1)), emptyList(), now)
        val d2 = SportInputDigest.inputsDigest(pack, input(listOf(g2)), emptyList(), now)
        assertNotEquals("id§champ ne doit pas fusionner avec id|champ", d1, d2)
    }

    @Test
    fun `digest - determinisme et sensibilite aux cibles`() {
        val target = Step("s1", "squat", Block.MAIN, 3, reps = 8,
            load = Load(LoadKind.BAR_TOTAL, 60.0, "bar", 20.0), rest = 90, instruction = "i", purpose = "p")
        val a1 = Activity("a1", "strength", now - 86_400_000L, "Europe/Paris",
            sources = listOf(Source(Origin.MANUAL, "test", at = now)), targets = listOf(target))
        val d1 = SportInputDigest.inputsDigest(pack, input(emptyList(), listOf(a1)), emptyList(), now)
        val d2 = SportInputDigest.inputsDigest(pack, input(emptyList(), listOf(a1)), emptyList(), now)
        assertEquals("déterminisme", d1, d2)
        val a1bis = a1.copy(targets = listOf(target.copy(load = Load(LoadKind.BAR_TOTAL, 65.0, "bar", 20.0))))
        val d3 = SportInputDigest.inputsDigest(pack, input(emptyList(), listOf(a1bis)), emptyList(), now)
        assertNotEquals("une cible différente change l'empreinte", d1, d3)
    }
}
