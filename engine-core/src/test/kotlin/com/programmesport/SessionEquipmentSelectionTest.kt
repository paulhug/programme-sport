package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MISSION 47B — contre-épreuves OBLIGATOIRES sur le contenu EFFECTIF.
 *
 * Le défaut corrigé : une sélection de matériel explicite ne doit jamais produire
 * silencieusement une séance au poids du corps. Chaque test ci-dessous impose une
 * assertion POSITIVE (au moins un exercice utilise réellement le matériel
 * demandé) — un test ne peut pas réussir parce que la liste d'exercices équipés
 * est vide.
 *
 * Sémantique 47B (contrat raccord Work 46) : `sessionEquipment` est une
 * confirmation valable POUR CETTE SÉANCE uniquement — elle ne requiert aucune
 * écriture dans l'inventaire permanent, ne modifie jamais le profil, et le reste
 * de l'inventaire permanent est écarté pour la séance.
 */
class SessionEquipmentSelectionTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal() =
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    /** Rien n'est confirmé en permanence : le matériel vient de la séance seule. */
    private fun bareInput(activities: List<Activity> = emptyList()) = Input(
        activities, listOf(goal()), emptyList(),
        // Rien n'est confirmé en permanence ; les haltères portent les valeurs
        // réellement utilisables (le test d'historique démontre 2 × 22,5 kg).
        pack.equipment.map {
            if (it.id == "dumbbells") it.copy(confirmed = false, values = listOf(10.0, 22.5, 30.0))
            else it.copy(confirmed = false)
        },
        Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    private fun request(
        focus: SessionFocus? = null,
        sessionEquipment: Set<String> = emptySet(),
        minutes: Int = 45,
        bodyweightOnly: Boolean = false,
    ) = SessionOnDemandRequest(SessionKind.STRENGTH, minutes, bodyweightOnly, false, focus, sessionEquipment, emptySet(), now)

    private fun mainSteps(p: SessionOnDemandProposal) =
        p.plan!!.plan.steps.filter { it.block == Block.MAIN }

    private fun equipmentOf(exerciseId: String) =
        pack.exercises.first { it.id == exerciseId }.equipment

    // 1. Full Body avec haltères : AU MOINS un exercice haltères.
    @Test
    fun `full body with dumbbells actually uses at least one dumbbell exercise`() {
        val p = SessionOnDemand.propose(pack, bareInput(), now, request(sessionEquipment = setOf("dumbbells")))
        assertTrue("blockers: ${p.blockers}", p.blockers.isEmpty())
        assertNotNull(p.plan)
        val equipped = mainSteps(p).filter { equipmentOf(it.exercise).isNotEmpty() }
        assertTrue(
            "au moins un exercice haltères attendu, trouvé : ${mainSteps(p).map { it.exercise }}",
            equipped.isNotEmpty() && equipped.all { equipmentOf(it.exercise) == listOf("dumbbells") },
        )
        // Toutes les charges des exercices équipés sont inconnues typées — jamais 0 kg.
        equipped.forEach { s ->
            assertEquals(LoadKind.EQUIPMENT_UNKNOWN, s.load.kind)
            assertEquals(null, s.load.kg)
            assertEquals("dumbbells", s.load.equipment)
        }
    }

    // 2. Haut du corps avec haltères : haltères RÉELLEMENT utilisés, AUCUN exercice de jambes.
    @Test
    fun `upper body with dumbbells uses dumbbells for real and contains no leg work`() {
        val p = SessionOnDemand.propose(
            pack, bareInput(), now,
            request(focus = SessionFocus.UPPER_BODY, sessionEquipment = setOf("dumbbells")),
        )
        assertTrue("blockers: ${p.blockers}", p.blockers.isEmpty())
        val mains = mainSteps(p)
        assertTrue(
            "haltères réellement attendus : ${mains.map { it.exercise }}",
            mains.any { equipmentOf(it.exercise) == listOf("dumbbells") },
        )
        // Aucun travail de jambes : le focus est préservé avec le matériel demandé.
        assertTrue(
            "aucun exercice de jambes attendu : ${mains.map { it.exercise }}",
            mains.none { (pack.exercises.first { e -> e.id == it.exercise }.transfers["legs"] ?: 0.0) > 0 },
        )
    }

    // 3. Bas du corps avec machines : exercices COMPATIBLES avec ces machines.
    @Test
    fun `lower body with machines uses exercises compatible with those machines`() {
        val machines = setOf("leg_press_machine", "leg_curl_machine", "leg_extension_machine")
        val p = SessionOnDemand.propose(
            pack, bareInput(), now,
            request(focus = SessionFocus.LOWER_BODY, sessionEquipment = machines),
        )
        assertTrue("blockers: ${p.blockers}", p.blockers.isEmpty())
        val mains = mainSteps(p)
        val equipped = mains.filter { equipmentOf(it.exercise).isNotEmpty() }
        assertTrue(
            "des exercices machines attendus : ${mains.map { it.exercise }}",
            equipped.isNotEmpty(),
        )
        equipped.forEach { s ->
            assertTrue(
                "matériel requis compatible avec la sélection : ${equipmentOf(s.exercise)}",
                equipmentOf(s.exercise).all { it in machines },
            )
        }
        // Le focus bas du corps est préservé : hanche/genou travaillés, aucun push/pull.
        val zones = mains.flatMap { pack.exercises.first { e -> e.id == it.exercise }.zones }.toSet()
        assertTrue("genou attendu : $zones", "genou" in zones)
        assertTrue(
            "aucune poussée/tirage attendu : ${mains.map { it.exercise }}",
            mains.none { s ->
                val tr = pack.exercises.first { e -> e.id == s.exercise }.transfers
                (tr["push"] ?: 0.0) > 0 || (tr["pull"] ?: 0.0) > 0
            },
        )
    }

    // 4. Matériel déclaré uniquement pour cette séance : pris en compte SANS écriture permanente.
    @Test
    fun `session only equipment is used without any permanent profile write`() {
        val i = bareInput()
        val snapshot = i.equipment.map { it.id to it.confirmed }
        val p = SessionOnDemand.propose(
            pack, i, now,
            request(focus = SessionFocus.PUSH, sessionEquipment = setOf("dumbbells")),
        )
        assertTrue("blockers: ${p.blockers}", p.blockers.isEmpty())
        // Le haltère n'était PAS confirmé en permanence — il est pourtant utilisé :
        // la déclaration de séance suffit, sans écriture dans le profil.
        assertTrue(
            "haltères attendus sans confirmation permanente : ${mainSteps(p).map { it.exercise }}",
            mainSteps(p).any { equipmentOf(it.exercise) == listOf("dumbbells") },
        )
        assertTrue(
            "la notice doit dire le matériel non permanent : ${p.notices}",
            p.notices.any { it.contains("sans confirmation permanente") },
        )
        // Le profil permanent est INCHANGÉ, octet pour octet.
        assertEquals(snapshot, i.equipment.map { it.id to it.confirmed })
        assertEquals(0, i.decisions.size)
        assertEquals(0, i.activities.size)
    }

    // 5. Équipement indisponible/incompatible : réponse HONNÊTE, pas de prétention.
    @Test
    fun `unavailable equipment yields honest answer never a silent substitute`() {
        // Tirage demandé avec uniquement des haltères : le catalogue offre le curl
        // biceps (dumbbells, pull) — le tirage haltères existe, il doit être utilisé.
        val p = SessionOnDemand.propose(
            pack, bareInput(), now,
            request(focus = SessionFocus.PULL, sessionEquipment = setOf("dumbbells")),
        )
        assertTrue("blockers: ${p.blockers}", p.blockers.isEmpty())
        assertTrue(
            "tirage haltères attendu : ${mainSteps(p).map { it.exercise }}",
            mainSteps(p).any { equipmentOf(it.exercise) == listOf("dumbbells") },
        )
        // Id inconnu du catalogue : jamais inventé ni mobilisé — le moteur le DIT,
        // puis soit refuse honnêtement (le tirage n'a aucun modéré au poids du
        // corps au catalogue), soit retombe sur le poids du corps si le focus
        // reste couvrable. Aucune prétention de satisfaction de la demande.
        val unknown = SessionOnDemand.propose(
            pack, bareInput(), now,
            request(focus = SessionFocus.PULL, sessionEquipment = setOf("machine_inexistante")),
        )
        assertTrue(unknown.notices.any { it.contains("inconnu du catalogue") })
        if (unknown.plan != null) {
            assertTrue(
                "poids du corps uniquement après id inconnu : ${mainSteps(unknown).map { it.exercise }}",
                mainSteps(unknown).all { equipmentOf(it.exercise).isEmpty() },
            )
        } else {
            assertTrue(
                "refus justifié attendu : ${unknown.blockers}",
                unknown.blockers.any { it.contains("Tirage") || it.contains("matériel") },
            )
        }
    }

    // 6. Poids du corps explicitement demandé : AUCUN exercice chargé.
    @Test
    fun `explicit bodyweight request contains no loaded exercise`() {
        val p = SessionOnDemand.propose(
            pack, bareInput(), now,
            request(bodyweightOnly = true, focus = SessionFocus.UPPER_BODY),
        )
        assertTrue("blockers: ${p.blockers}", p.blockers.isEmpty())
        assertTrue(
            "aucun exercice équipé attendu : ${mainSteps(p).map { it.exercise }}",
            mainSteps(p).all { equipmentOf(it.exercise).isEmpty() },
        )
        assertTrue(mainSteps(p).all { it.load.kind == LoadKind.BODYWEIGHT })
    }

    // 7. Sans historique : charge inconnue typée, jamais 0 kg.
    @Test
    fun `no history means typed unknown load never zero`() {
        val p = SessionOnDemand.propose(
            pack, bareInput(), now,
            request(focus = SessionFocus.PUSH, sessionEquipment = setOf("dumbbells")),
        )
        val equipped = mainSteps(p).filter { it.load.kind == LoadKind.EQUIPMENT_UNKNOWN }
        assertTrue(equipped.isNotEmpty())
        equipped.forEach { s ->
            assertEquals(null, s.load.kg)
            assertFalse(s.load.label().contains("0"))
            assertTrue(s.instruction.contains("saisissez"))
        }
    }

    // 8. Avec historique : réutilisation UNIQUEMENT des charges démontrées, matériel confirmé.
    @Test
    fun `history reuses only demonstrated loads on confirmed equipment`() {
        val sets = (1..2).map { n ->
            SetResult("r$n", "od-focus-push-0", "floor_press", Block.MAIN, n, now - 2 * day,
                load = Load(LoadKind.PAIR, 22.5, "dumbbells"), reps = 10, techniqueOk = true)
        }
        val history = listOf(
            Activity("a-press", "strength", now - 2 * day, "normal", sources = emptyList(), sets = sets),
        )
        val transient = SessionOnDemand.propose(pack, bareInput(history), now,
            request(focus = SessionFocus.PUSH, sessionEquipment = setOf("dumbbells")))
        assertEquals(LoadKind.EQUIPMENT_UNKNOWN, mainSteps(transient).first { it.exercise == "floor_press" }.load.kind)
        // La performance passée ne confirme pas les masses disponibles aujourd’hui.
        val confirmed = bareInput(history).let { it.copy(equipment = it.equipment.map { e ->
            e.copy(confirmed = e.id == "dumbbells")
        }) }
        val p = SessionOnDemand.propose(
            pack, confirmed, now,
            request(focus = SessionFocus.PUSH, sessionEquipment = setOf("dumbbells")),
        )
        assertTrue("blockers: ${p.blockers}", p.blockers.isEmpty())
        val floor = mainSteps(p).filter { it.exercise == "floor_press" }
        assertTrue("floor_press attendu : ${mainSteps(p).map { it.exercise }}", floor.isNotEmpty())
        // La charge DÉMONTRÉE est reprise — pas une inconnue, pas une invention.
        floor.forEach { s ->
            assertEquals(LoadKind.PAIR, s.load.kind)
            assertEquals(22.5, s.load.kg!!, 0.0)
            assertTrue(s.instruction.contains("reprise de votre dernière exposition"))
        }
    }

    // 9. Rétrocompatibilité EXACTE du cp46 : aucun nouveau choix exprimé.
    @Test
    fun `no new choice keeps the exact cp46 behaviour`() {
        val allConfirmed = Input(
            emptyList(), listOf(goal()), emptyList(),
            pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
        )
        val p = SessionOnDemand.propose(
            pack, allConfirmed, now,
            SessionOnDemandRequest(SessionKind.STRENGTH, 45, false, false, null, emptySet(), emptySet(), now),
        )
        assertTrue(p.blockers.isEmpty())
        assertEquals(
            setOf("wall_pushup", "squat", "bridge", "calf"),
            p.plan!!.plan.steps.filter { it.block == Block.MAIN }.map { it.exercise }.toSet(),
        )
        // gymSetup cp46 : socle salle inchangé.
        val gym = SessionOnDemand.propose(
            pack, allConfirmed, now,
            SessionOnDemandRequest(SessionKind.STRENGTH, 45, false, true, null, emptySet(), emptySet(), now),
        )
        assertTrue(gym.blockers.isEmpty())
        val gymMains = gym.plan!!.plan.steps.filter { it.block == Block.MAIN }.map { it.exercise }
        assertTrue(gymMains.containsAll(listOf("lat_pulldown", "low_row", "chest_press", "leg_press", "leg_curl")))
    }

    // 10. Le matériel de séance ne réintroduit jamais un exercice douloureux.
    @Test
    fun `session equipment never reintroduces a painful exercise`() {
        val pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone")))
        val input = bareInput().let {
            Input(it.activities, it.goals, pain, it.equipment, it.settings, it.decisions, it.declined, it.live, it.sessions)
        }
        val p = SessionOnDemand.propose(
            pack, input, now,
            request(focus = SessionFocus.PUSH, sessionEquipment = setOf("dumbbells")),
        )
        // Poussée + douleur épaule : soit refus honnête, soit séance sans épaule.
        if (p.plan != null) {
            assertTrue(
                "aucun exercice d'épaule attendu : ${mainSteps(p).map { it.exercise }}",
                mainSteps(p).none { pack.exercises.first { e -> e.id == it.exercise }.zones.contains("epaule") },
            )
        } else {
            assertTrue(p.blockers.isNotEmpty())
        }
    }
}
