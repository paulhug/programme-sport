package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/**
 * SPORT 54 — PARCOURS D'ÉVALUATION MULTI-ÉPREUVES : démonstration complète et
 * déterministe — création → préparation → exécution de plusieurs épreuves →
 * interruption → bilan daté → comparaison ultérieure.
 */
class AssessmentBatteryTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal() =
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(pain: List<Pain> = emptyList(), easyPace: Int? = 390) = Input(
        emptyList(), listOf(goal()), pain, pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = easyPace, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    /** Batterie de sélection réaliste : Léger → tractions → gainage, cibles personnelles. */
    private fun battery(): AssessmentBattery {
        val items = listOf(
            BatteryItem("i1", "leger_20m", order = 1, restMinutesBefore = 10),
            BatteryItem("i2", "pullup_max", order = 2, restMinutesBefore = 15, target = BatteryTarget("pullup_max", 8.0)),
            BatteryItem("i3", "plank_120", order = 3, restMinutesBefore = 5, target = BatteryTarget("plank_120", 120.0)),
        )
        // Cible Léger dans l'UNITÉ DU RÉSULTAT (total de navettes cumulées) : le
        // palier seul n'est pas la valeur enregistrée — aucune conversion cachée.
        // Cible volontairement AU-DESSUS du résultat réalisé du test (palier 6,
        // navette 9) pour vérifier un écart négatif honnête.
        val realizedTotal = ShuttleBenchmark.result(6, 9).total
        return AssessmentBattery(
            "b1", "Sélection automne", items, AssessmentBattery.Status.PLANNED, now,
            personalTargets = mapOf("leger_20m" to BatteryTarget("leger_20m", (realizedTotal + 10).toDouble())),
        )
    }

    private fun legerResult(at: Long, stage: Int = 6, shuttle: Int = 9): TestResult {
        val p = pack.tests.first { it.id == "leger_20m" }
        val s = ShuttleBenchmark.result(stage, shuttle)
        return TestResult(
            "ll-$at", p.id, s.total.toDouble(), at, true, true, attempt = "ll-$at", context = "standardized",
            version = p.version, seconds = (s.total * 20.0 / ShuttleBenchmark.speed(stage)),
            distanceM = s.total * 20.0, lowerIsBetter = false, shuttle = s, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION),
        )
    }

    private fun pullupResult(at: Long, reps: Double): TestResult {
        val p = pack.tests.first { it.id == "pullup_max" }
        return TestResult(
            "pu-$at", p.id, reps, at, true, true, attempt = "pu-$at", context = "standardized",
            version = p.version, lowerIsBetter = false,
            conditions = BenchmarkConditions("Barre fixe, prise pronation", warmupDose = 2),
        )
    }

    private fun plankResult(at: Long, seconds: Double): TestResult {
        val p = pack.tests.first { it.id == "plank_120" }
        return TestResult(
            "pl-$at", p.id, seconds, at, true, true, attempt = "pl-$at", context = "standardized",
            version = p.version, seconds = seconds, lowerIsBetter = false,
            conditions = BenchmarkConditions("Sol stable", warmupDose = 1),
        )
    }

    // — 1. Création : la procédure complète est construite, protocoles réels uniquement —
    @Test
    fun `battery build produces a complete ordered procedure with real protocols`() {
        val report = AssessmentBatteryEngine.build(pack, input(), emptyList(), battery(), emptyList(), now)
        // Trois étapes dans l'ordre choisi.
        assertEquals(listOf("leger_20m", "pullup_max", "plank_120"), report.stages.map { it.item.protocolId })
        // Chaque étape porte briefing et préparation, avec récupération déclarée.
        report.stages.forEach { s ->
            assertTrue(s.briefing.contains(s.protocol.name))
            assertTrue(s.preparation.isNotEmpty())
            assertTrue(s.briefing.contains("R\u00e9cup\u00e9ration pr\u00e9vue"))
        }
        assertEquals(10, report.stages[0].restMinutesBefore)
    }

    // — 2. Course préparatoire : allure chiffrée JUSTIFIÉE, jamais fabriquée —
    @Test
    fun `run protocol preparation cites the declared easy pace never an invented one`() {
        val items = listOf(BatteryItem("i1", "cooper_720", order = 1))
        val b = AssessmentBattery("b", "Cooper", items, AssessmentBattery.Status.PLANNED, now)
        val withPace = AssessmentBatteryEngine.build(pack, input(easyPace = 390), emptyList(), b, emptyList(), now)
        assertTrue(
            withPace.stages.single().preparation.any { it.contains("JUSTIFI\u00c9E par tes r\u00e9glages") },
        )
        // Sans allure déclarée : aucune allure chiffrée fabriquée — dit honnêtement.
        val noPace = AssessmentBatteryEngine.build(pack, input(easyPace = null), emptyList(), b, emptyList(), now)
        assertTrue(
            noPace.stages.single().preparation.any { it.contains("aucune allure chiffr\u00e9e fabriqu\u00e9e") },
        )
    }

    // — 3. Musculation : poids du corps explicite, aucune charge présumée —
    @Test
    fun `strength events state bodyweight explicitly`() {
        val report = AssessmentBatteryEngine.build(pack, input(), emptyList(), battery(), emptyList(), now)
        val pullupStage = report.stages.first { it.item.protocolId == "pullup_max" }
        assertTrue(pullupStage.preparation.any { it.contains("POIDS DU CORPS") })
    }

    // — 4. Interruption : les épreuves non effectuées restent manquantes, ni échec ni zéro —
    @Test
    fun `interrupted battery keeps missing events as missing never as failures or zeros`() {
        // Seul le Léger a été réalisé ; la personne interrompt (pullup, plank non faits).
        val done = listOf(BatteryResult("b1", "i1", "leger_20m", legerResult(now - day), attemptedAt = now - day))
        val partial = battery().copy(status = AssessmentBattery.Status.IN_PROGRESS)
        val report = AssessmentBatteryEngine.build(pack, input(), emptyList(), partial, done, now)
        val missingReviews = report.reviews.filter { it.missing }
        assertEquals(2, missingReviews.size)
        missingReviews.forEach { r ->
            assertNull(r.result)
            assertTrue(r.summary.contains("manquante"))
            // Jamais transformées en échec ni en résultat nul : le texte le dit.
            assertTrue(r.summary.contains("ni échec ni résultat nul"))
        }
        assertTrue(report.overall.contains("la batterie reste partielle"))
        assertTrue(report.overall.contains("aucune \u00e9preuve transform\u00e9e en \u00e9chec"))
    }

    // — 5. Bilan complet avec cibles personnelles : écarts calculés, jamais de score global —
    @Test
    fun `completed battery reviews each event with target deltas and no global score`() {
        val done = listOf(
            BatteryResult("b1", "i1", "leger_20m", legerResult(now - day), attemptedAt = now - day),
            BatteryResult("b1", "i2", "pullup_max", pullupResult(now - day, 6.0), attemptedAt = now - day),
            BatteryResult("b1", "i3", "plank_120", plankResult(now - day, 135.0), attemptedAt = now - day),
        )
        val b = battery().copy(status = AssessmentBattery.Status.COMPLETED)
        val report = AssessmentBatteryEngine.build(pack, input(), emptyList(), b, done, now)
        // Toutes les épreuves effectuées.
        assertTrue(report.reviews.none { it.missing })
        // Cibles : Léger palier 6 vs cible 7 → manquant ; pullup 6 vs 8 → manquant ;
        // plank 135 vs 120 → atteinte.
        val leger = report.reviews.first { it.item.protocolId == "leger_20m" }
        // Total de navettes réalisé vs cible 60 : manquant, delta négatif.
        assertTrue(leger.targetDelta!! < 0)
        assertTrue(leger.summary.contains("cible personnelle non atteinte"))
        val pullup = report.reviews.first { it.item.protocolId == "pullup_max" }
        assertEquals(-2.0, pullup.targetDelta!!, 0.01)
        assertTrue(pullup.summary.contains("cible personnelle non atteinte"))
        val plank = report.reviews.first { it.item.protocolId == "plank_120" }
        assertEquals(15.0, plank.targetDelta!!, 0.01)
        assertTrue(plank.summary.contains("cible personnelle atteinte"))
        // Aucun score global fictif : le bilan le dit explicitement.
        assertTrue(report.overall.contains("aucun score global"))
    }

    // — 6. Évolution réelle : comparaison au MÊME protocole dans l'historique —
    @Test
    fun `evolution compares only the same protocol history never across protocols`() {
        // Historique antérieur : Léger palier 5 il y a 30 jours.
        val history = listOf(legerResult(now - 30 * day, stage = 5, shuttle = 5))
        val done = listOf(
            BatteryResult("b1", "i1", "leger_20m", legerResult(now - day), attemptedAt = now - day),
        )
        val report = AssessmentBatteryEngine.build(pack, input(), history, battery(), done, now)
        val evolution = report.evolutions.firstOrNull { it.contains("Luc L\u00e9ger") || it.contains("L\u00e9ger") }
        assertNotNull("une \u00e9volution L\u00e9ger est attendue", evolution)
        assertTrue(evolution!!.contains("progression r\u00e9ellement d\u00e9montr\u00e9e"))
        // Aucune \u00e9volution invent\u00e9e pour les \u00e9preuves sans historique comparable.
        assertTrue(report.evolutions.none { it.contains("Gainage") || it.contains("Tractions") })
    }

    // — 7. Protocole inconnu : refusé, aucune épreuve inventée —
    @Test
    fun `unknown protocol is refused never invented`() {
        val items = listOf(BatteryItem("bad", "protocole_invente", order = 1))
        val b = AssessmentBattery("b", "Mauvaise", items, AssessmentBattery.Status.PLANNED, now)
        val report = AssessmentBatteryEngine.build(pack, input(), emptyList(), b, emptyList(), now)
        assertTrue(report.stages.isEmpty())
        // Le refus est porté par le bilan (aucun stage possible).
        assertTrue(report.reviews.first().summary.contains("non effectu\u00e9e"))
    }

    // — 8. Deux efforts maximaux : blocage de l'enchaînement, séparation proposée —
    @Test
    fun `chained maximal efforts are blocked with a separation proposal`() {
        // Léger (maximal) puis Cooper (maximal) sans récupération suffisante.
        val items = listOf(
            BatteryItem("i1", "leger_20m", order = 1, restMinutesBefore = 10),
            BatteryItem("i2", "cooper_720", order = 2, restMinutesBefore = 30),
        )
        val b = AssessmentBattery("b", "Double max", items, AssessmentBattery.Status.PLANNED, now)
        val report = AssessmentBatteryEngine.build(pack, input(), emptyList(), b, emptyList(), now)
        val cooperStage = report.stages.first { it.item.protocolId == "cooper_720" }
        assertTrue(
            "blocage de l'enchaînement attendu : ${cooperStage.blockers}",
            cooperStage.blockers.any { it.contains("au moins 4 h de r\u00e9cup\u00e9ration") || it.contains("s\u00e9parez les \u00e9preuves") },
        )
    }

    // — 9b. Complément Sport 54 : la PREMIÈRE épreuve maximale n'est jamais bloquée
    //        par des épreuves futures ; seule la récupération après un maximal
    //        ANTÉRIEUR contraint, et le champ de repos reste une consigne (pas une preuve).
    @Test
    fun `first maximal event is never blocked by later events and rest is a directive not a proof`() {
        // Léger (order 1) puis Cooper (order 2) : la PREMIÈRE épreuve (Léger)
        // ne doit porter AUCUN bloqueur d'enchaînement — le Cooper est futur.
        val items = listOf(
            BatteryItem("i1", "leger_20m", order = 1, restMinutesBefore = 10),
            BatteryItem("i2", "cooper_720", order = 2, restMinutesBefore = 30),
        )
        val b = AssessmentBattery("b", "Deux maximaux", items, AssessmentBattery.Status.PLANNED, now)
        val report = AssessmentBatteryEngine.build(pack, input(), emptyList(), b, emptyList(), now)
        val legerStage = report.stages.first { it.item.protocolId == "leger_20m" }
        assertTrue(
            "la première épreuve ne doit pas être bloquée par les futures : ${legerStage.blockers}",
            legerStage.blockers.none { it.contains("Effort maximal") },
        )
        // L'épreuve SUIVANTE reste contrainte par le maximal antérieur — et le
        // message dit que la récupération déclarée est une consigne, pas une preuve.
        val cooperStage = report.stages.first { it.item.protocolId == "cooper_720" }
        assertTrue(cooperStage.blockers.any { it.contains("consigne, elle ne prouve pas le repos effectué") })
        // Avec l'intervalle suffisant (≥ 4 h) déclaré, le bloqueur disparaît.
        val spaced = b.copy(items = listOf(
            items[0],
            items[1].copy(restMinutesBefore = 250),
        ))
        val reportSpaced = AssessmentBatteryEngine.build(pack, input(), emptyList(), spaced, emptyList(), now)
        val cooperSpaced = reportSpaced.stages.first { it.item.protocolId == "cooper_720" }
        assertTrue(cooperSpaced.blockers.none { it.contains("Effort maximal") })
    }

    // — 9. Douleur : les bloqueurs existants s'appliquent à l'épreuve (aucune dérogation) —
    @Test
    fun `active pain blocks the maximal events with existing rules`() {
        val pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone")))
        val report = AssessmentBatteryEngine.build(pack, input(pain), emptyList(), battery(), emptyList(), now)
        val pullupStage = report.stages.first { it.item.protocolId == "pullup_max" }
        assertTrue(pullupStage.blockers.isNotEmpty())
    }

    // — 10. Résultat conservé : protocole, date, conditions, provenance —
    @Test
    fun `each result keeps its protocol date conditions and provenance`() {
        val done = listOf(
            BatteryResult("b1", "i2", "pullup_max", pullupResult(now - day, 6.0), attemptedAt = now - day),
        )
        val report = AssessmentBatteryEngine.build(pack, input(), emptyList(), battery(), done, now)
        val review = report.reviews.first { it.item.protocolId == "pullup_max" }
        val r = review.result!!
        assertEquals("pullup_max", r.protocol)
        assertEquals(now - day, r.at)
        assertNotNull(r.conditions)
        assertEquals(6.0, r.value, 0.0)
        // La valeur non effectuée ne devient jamais 0 : manquante = null.
        val leger = report.reviews.first { it.item.protocolId == "leger_20m" }
        assertNull(leger.result)
        assertTrue(leger.missing)
    }

    // — 11. Comparaison ultérieure : une nouvelle batterie se compare à l'historique —
    @Test
    fun `later battery compares against earlier battery history`() {
        // Première batterie (il y a 30 jours) : pullup 5.
        val history = listOf(pullupResult(now - 30 * day, 5.0))
        // Batterie actuelle : pullup 7 — progression démontrée sur le même protocole.
        val done = listOf(
            BatteryResult("b2", "i2", "pullup_max", pullupResult(now - day, 7.0), attemptedAt = now - day),
        )
        val items = listOf(BatteryItem("i2", "pullup_max", order = 1))
        val b2 = AssessmentBattery("b2", "S\u00e9lection hiver", items, AssessmentBattery.Status.COMPLETED, now)
        val report = AssessmentBatteryEngine.build(pack, input(), history, b2, done, now)
        val evolution = report.evolutions.first()
        assertTrue(evolution.contains("7") && evolution.contains("5"))
        assertTrue(evolution.contains("progression r\u00e9ellement d\u00e9montr\u00e9e"))
    }
}
