package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MISSION 47 — PERSONNALISATION RÉELLE DES SÉANCES.
 *
 * Le moteur ne propose plus une seule structure générique : le TYPE de séance
 * (SessionFocus) est un choix DISTINCT de la discipline, le matériel peut être
 * déclaré POUR LA SÉANCE COURANTE sans toucher l'inventaire permanent, et chaque
 * focus produit une composition RÉELLEMENT différente — jamais un Full Body
 * renommé.
 *
 * Rétrocompatibilité : sans focus ni matériel de séance, le comportement du
 * checkpoint 46 est conservé à l'identique (preuve : la suite cp46 reste verte).
 */
class SessionFocusTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal(id: String = "run", quality: String = "run") =
        Goal(id, id, quality, "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(
        activities: List<Activity> = emptyList(),
        pain: List<Pain> = emptyList(),
        equipment: List<Equipment> = pack.equipment.map { it.copy(confirmed = true) },
    ) = Input(
        activities, listOf(goal()), pain, equipment,
        Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    private fun request(
        kind: SessionKind = SessionKind.STRENGTH,
        minutes: Int? = 45,
        focus: SessionFocus? = null,
        sessionEquipment: Set<String> = emptySet(),
        gymSetup: Boolean = false,
    ) = SessionOnDemandRequest(kind, minutes, false, gymSetup, focus, sessionEquipment, emptySet(), now)

    private fun mains(proposal: SessionOnDemandProposal) =
        proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }.map { it.exercise }

    private fun zonesOfWork(proposal: SessionOnDemandProposal): Set<String> =
        proposal.plan!!.plan.steps
            .filter { it.block == Block.MAIN }
            .flatMap { pack.exercises.first { e -> e.id == it.exercise }.zones }
            .toSet()

    // — 1. Les focus produisent des compositions RÉELLEMENT différentes —
    @Test
    fun `each focus produces a genuinely different composition not a renamed full body`() {
        val results = SessionFocus.entries.associateWith { focus ->
            val p = SessionOnDemand.propose(pack, input(), now, request(focus = focus))
            assertTrue("focus ${focus.name} blockers: ${p.blockers}", p.blockers.isEmpty())
            assertNotNull(p.plan)
            p
        }
        // Chaque focus a un plan différent (exercices distincts) — pas des libellés.
        val byMain = results.mapValues { mains(it.value).toSet() }
        val distinctCompositions = byMain.values.toSet()
        assertTrue(
            "au moins 4 compositions distinctes attendues, trouvé ${distinctCompositions.size} : $byMain",
            distinctCompositions.size >= 4,
        )
        // Full Body reste le comportement cp46 (wall_pushup, squat, bridge, calf).
        assertEquals(setOf("wall_pushup", "squat", "bridge", "calf"), byMain.getValue(SessionFocus.FULL_BODY))
        // Chaque plan porte son nom de focus.
        results.forEach { (focus, p) ->
            assertTrue(
                "le plan doit porter son type : ${p.plan!!.plan.name}",
                p.plan!!.plan.name.contains(focus.label, ignoreCase = true) || focus == SessionFocus.FULL_BODY,
            )
        }
    }

    @Test
    fun `upper body session really works the upper body`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(focus = SessionFocus.UPPER_BODY))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val zones = zonesOfWork(p)
        // Le haut du corps est réellement couvert : épaules/coudes.
        assertTrue("épaule attendue : $zones", "epaule" in zones)
        assertTrue("coude attendu : $zones", "coude" in zones)
        // AUCUN exercice de jambes ne prédomine : pas un Full Body renommé.
        val legsCount = p.plan!!.plan.steps.count { s ->
            s.block == Block.MAIN && pack.exercises.first { e -> e.id == s.exercise }.transfers["legs"]?.let { it > 0 } == true
        }
        assertTrue("un focus haut du corps ne doit pas contenir de travail de jambes : ${mains(p)}", legsCount == 0)
    }

    @Test
    fun `lower body session really works the lower body`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(focus = SessionFocus.LOWER_BODY))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val zones = zonesOfWork(p)
        assertTrue("hanche attendue : $zones", "hanche" in zones)
        assertTrue("genou attendu : $zones", "genou" in zones)
        val upperCount = p.plan!!.plan.steps.count { s ->
            s.block == Block.MAIN && pack.exercises.first { e -> e.id == s.exercise }.transfers.let {
                (it["push"] ?: 0.0) > 0 || (it["pull"] ?: 0.0) > 0
            }
        }
        assertTrue("un focus bas du corps ne doit pas contenir de poussée/tirage : ${mains(p)}", upperCount == 0)
    }

    @Test
    fun `push focus contains pushing only and pull focus pulling only`() {
        val push = SessionOnDemand.propose(pack, input(), now, request(focus = SessionFocus.PUSH))
        val pull = SessionOnDemand.propose(pack, input(), now, request(focus = SessionFocus.PULL))
        assertTrue(push.blockers.isEmpty() && pull.blockers.isEmpty())
        fun transfers(p: SessionOnDemandProposal, q: String) =
            p.plan!!.plan.steps.filter { it.block == Block.MAIN }.count { s ->
                pack.exercises.first { e -> e.id == s.exercise }.transfers[q]?.let { it > 0 } == true
            }
        // Poussée : du push, pas de pull ; tirage : du pull, pas de push.
        assertTrue(transfers(push, "push") > 0)
        assertEquals(0, transfers(push, "pull"))
        assertTrue(transfers(pull, "pull") > 0)
        assertEquals(0, transfers(pull, "push"))
        // Les deux compositions diffèrent réellement.
        assertNotEquals(mains(push).toSet(), mains(pull).toSet())
    }

    // — 2. Matériel CHOISI pour la séance courante —
    @Test
    fun `session equipment restricts the selection without touching the permanent inventory`() {
        val i = input()
        val before = i.equipment.map { it.id to it.confirmed }
        // Séance avec haltères SEULEMENT : seuls les exercices compatibles entrent.
        val p = SessionOnDemand.propose(
            pack, i, now,
            request(focus = SessionFocus.UPPER_BODY, sessionEquipment = setOf("dumbbells")),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val required = p.plan!!.plan.steps.filter { it.block == Block.MAIN }.flatMap { s ->
            pack.exercises.first { e -> e.id == s.exercise }.equipment
        }.toSet()
        assertTrue("tout le matériel requis doit être haltères : $required", required.all { it == "dumbbells" })
        // L'inventaire permanent est INCHANGÉ.
        assertEquals(before, i.equipment.map { it.id to it.confirmed })
        // « Avec haltères » n'est pas « salle équipée » : sans barre déclarée,
        // aucun exercice à barre n'entre.
        assertTrue(mains(p).none { ex -> pack.exercises.first { e -> e.id == ex }.equipment.any { it == "bar20" } })
    }

    @Test
    fun `unavailable machine yields honest refusal or compatible alternative never a silent substitute`() {
        // Barre de traction NON confirmée : un focus tirage ne peut pas l'utiliser.
        val noPullbar = input().let {
            Input(it.activities, it.goals, it.pain,
                it.equipment.map { eq -> if (eq.id == "pullbar") eq.copy(confirmed = false) else eq },
                it.settings, it.decisions, it.declined, it.live, it.sessions)
        }
        val p = SessionOnDemand.propose(
            pack, noPullbar, now,
            request(focus = SessionFocus.PULL, sessionEquipment = emptySet()),
        )
        // Le tirage existe ailleurs (poulie/machines) : la séance doit se construire
        // SANS pullbar — et aucun exercice nécessitant la barre n'entre.
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        assertTrue(
            "aucun exercice à barre de traction : ${mains(p)}",
            mains(p).none { ex -> pack.exercises.first { e -> e.id == ex }.equipment.contains("pullbar") },
        )
        assertTrue(mains(p).isNotEmpty())
    }

    @Test
    fun `session equipment with no intersection falls back honestly to bodyweight`() {
        // Matériel déclaré non confirmé dans l'inventaire : la sélection retombe
        // sur le poids du corps, avec notice honnête.
        val p = SessionOnDemand.propose(
            pack, input(), now,
            request(focus = SessionFocus.UPPER_BODY, sessionEquipment = setOf("unconfirmed_thing")),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        assertTrue(p.notices.any { it.contains("inconnu du catalogue") })
        // Seuls des exercices sans matériel entrent.
        assertTrue(
            "poids du corps attendu : ${mains(p)}",
            mains(p).all { ex -> pack.exercises.first { e -> e.id == ex }.equipment.isEmpty() },
        )
    }

    // — 3. Durées croisées : le focus vise honnêtement le budget —
    @Test
    fun `focus compositions aim requested durations honestly across the range`() {
        listOf(20, 30, 45, 60, 90, 120).forEach { minutes ->
            val p = SessionOnDemand.propose(
                pack, input(), now, request(minutes = minutes, focus = SessionFocus.UPPER_BODY),
            )
            assertTrue("minutes=$minutes blockers=${p.blockers}", p.blockers.isEmpty())
            val est = p.plan!!.estimatedMinutes
            assertTrue("minutes=$minutes : estimation $est ne doit pas dépasser le budget", est <= minutes)
            // Séance complète à chaque durée : les blocs obligatoires existent.
            val blocks = p.plan!!.plan.steps.map { it.block }.toSet()
            assertTrue(Block.WARMUP in blocks && Block.MAIN in blocks && Block.COOLDOWN in blocks)
            // L'écart, s'il existe, est DIT avec les deux nombres.
            if (est < minutes)
                assertTrue(p.notices.any { it.contains("$est min") && it.contains("$minutes") })
        }
    }

    // — 4. Historique vide, partiel, riche —
    @Test
    fun `rich history lifts demonstrated series caps while unknowns stay unknown`() {
        // Historique riche : expositions sur pushup (hard, avec exposition récente).
        val sets = (1..3).map { n ->
            SetResult("r$n", "od-focus-push-0", "pushup", Block.MAIN, n, now - 2 * day,
                load = Load(LoadKind.BODYWEIGHT), reps = 8, techniqueOk = true)
        }
        val rich = listOf(
            Activity("a-push", "strength", now - 2 * day, "normal", sources = emptyList(), sets = sets),
        )
        val p = SessionOnDemand.propose(pack, input(rich), now, request(focus = SessionFocus.PUSH))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = p.plan!!.plan.steps.filter { it.block == Block.MAIN }
        assertTrue(main.isNotEmpty())
        // Le focus poussée avec historique peut inclure les exercices durs
        // démontrés — la loi d'exposition est satisfaite.
        val pushupOk = main.filter { it.exercise == "pushup" }.any { it.hard }
        if (mains(p).contains("pushup")) assertTrue(pushupOk)
        // Sans historique, aucun exercice hard n'entre (loi cp46 inchangée).
        val noHistory = SessionOnDemand.propose(pack, input(), now, request(focus = SessionFocus.PUSH))
        assertTrue(
            "sans historique aucun hard : ${mains(noHistory)}",
            noHistory.plan!!.plan.steps.none { it.hard },
        )
    }

    // — 5. Douleurs : le focus respecte les restrictions —
    @Test
    fun `focus session respects active pain on the worked zones`() {
        val pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone")))
        val p = SessionOnDemand.propose(
            pack, input(pain = pain), now, request(focus = SessionFocus.UPPER_BODY),
        )
        // Le haut du corps est entièrement couvert par la douleur épaule : le moteur
        // refuse HONNÊTEMENT plutôt que de dériver vers un autre type.
        if (p.plan != null) {
            assertTrue(
                "aucun exercice d'épaule attendu : ${mains(p)}",
                p.plan!!.plan.steps.none { s ->
                    pack.exercises.first { e -> e.id == s.exercise }.zones.contains("epaule")
                },
            )
        } else {
            assertTrue(p.blockers.isNotEmpty())
        }
    }

    // — 6. Rétrocompatibilité cp46 —
    @Test
    fun `no focus and no session equipment keeps the exact cp46 behaviour`() {
        val p = SessionOnDemand.propose(pack, input(), now, request())
        assertTrue(p.blockers.isEmpty())
        assertEquals(setOf("wall_pushup", "squat", "bridge", "calf"), mains(p).toSet())
        val gym = SessionOnDemand.propose(pack, input(), now, request(gymSetup = true))
        assertTrue(gym.blockers.isEmpty())
        assertTrue(mains(gym).containsAll(listOf("lat_pulldown", "low_row", "chest_press", "leg_press", "leg_curl")))
    }

    // — 7. Charges : conventions distinctes selon le matériel —
    @Test
    fun `loaded exercises carry their load convention and bodyweight stays explicit`() {
        val p = SessionOnDemand.propose(
            pack, input(), now,
            request(focus = SessionFocus.UPPER_BODY, sessionEquipment = setOf("dumbbells")),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val mainsSteps = p.plan!!.plan.steps.filter { it.block == Block.MAIN }
        mainsSteps.forEach { s ->
            val ex = pack.exercises.first { e -> e.id == s.exercise }
            if (ex.equipment.isEmpty()) {
                assertEquals(LoadKind.BODYWEIGHT, s.load.kind)
                assertTrue(s.instruction.contains("poids du corps"))
            } else {
                // Charge inconnue typée par l'équipement — jamais 0 kg.
                assertEquals(LoadKind.EQUIPMENT_UNKNOWN, s.load.kind)
                assertEquals(null, s.load.kg)
                assertEquals(ex.equipment.first(), s.load.equipment)
                assertTrue(s.instruction.contains("INCONNUE") || s.instruction.contains("inconnue"))
            }
        }
    }
}
