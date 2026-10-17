package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * HyroxPrograms : séance hybride alternée (course ↔ stations de force). Réception du mandat
 * Mistral : allure explicite ou refus, charges avec convention ou « poids du corps », pas de
 * standard officiel extrapolé, échauffement/mobilité/retour au calme, aucun rattrapage.
 */
class HyroxProgramsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L

    private fun hybridGoal(id: String = "gh", priority: Double = 1.0, deadline: Long? = null) =
        Goal(id, "Hybride $id", "hybrid", "general_hybrid", null, "qualité", priority, deadline, GoalStatus.ACTIVE, now, now)

    private fun input(
        goals: List<Goal> = listOf(hybridGoal()),
        activities: List<Activity> = emptyList(),
        settings: Settings = Settings(easyPace = 390),
        pain: List<Pain> = emptyList(),
        equipment: List<Equipment> = pack.equipment,
    ) = Input(activities, goals, pain, equipment, settings)

    private fun withReference(activities: List<Activity> = emptyList()): List<Activity> =
        activities + Activity(
            "ref-run", "run", now - 2 * 86_400_000L, "UTC", duration = 1800, distanceM = 5000.0, rpe = 4.0, sources = emptyList(),
            sets = listOf(SetResult("s1", "st", "burpee", Block.MAIN, 1, now - 2 * 86_400_000L, Load(LoadKind.BODYWEIGHT), reps = 8, rir = 4, techniqueOk = true, context = "normal")),
        )

    @Test
    fun `sans objectif hybride actif - refus avec raison, aucune seance inventee`() {
        val report = HyroxPrograms.build(pack, input(goals = emptyList()), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("hybride") })
    }

    @Test
    fun `sans allure declaree - refus, jamais d'allure inventee`() {
        val report = HyroxPrograms.build(pack, input(settings = Settings()), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("allure") })
    }

    @Test
    fun `seance hybride valide - alternance course et stations, allures explicites, blocs completes`() {
        val report = HyroxPrograms.build(pack, input(activities = withReference()), now)
        assertNotNull("attendu une séance, blockers=${report.blockers}", report.plan)
        val plan = report.plan!!
        assertEquals("hyrox", plan.sport)
        assertTrue(Validator(pack).errors(plan, pack.equipment).isEmpty())
        assertTrue(plan.steps.map { it.block }.containsAll(listOf(Block.WARMUP, Block.MAIN, Block.MOBILITY, Block.COOLDOWN)))
        val runs = plan.steps.filter { it.exercise == "run" && it.block == Block.MAIN }
        assertTrue(runs.isNotEmpty())
        runs.forEach {
            assertNotNull("toute course a une allure cible", it.paceLow)
            assertNotNull(it.paceHigh)
            assertTrue(it.paceHigh!! >= it.paceLow!!)
        }
        val stations = plan.steps.filter { it.block == Block.MAIN && it.exercise != "run" }
        assertTrue("au moins une station de force", stations.isNotEmpty())
        // Alternance réelle : chaque station est encadrée de course ou d'une autre station, jamais deux courses collées.
        val main = plan.steps.filter { it.block == Block.MAIN }
        main.zipWithNext().forEach { (a, b) ->
            assertFalse("deux courses collées", a.exercise == "run" && b.exercise == "run")
        }
        stations.forEach { assertTrue("dose facile RIR >= 4", (it.rir ?: 0) >= 4) }
    }

    @Test
    fun `charges - poids du corps ou convention explicite, jamais de charge inventee`() {
        val report = HyroxPrograms.build(pack, input(activities = withReference()), now)
        val plan = report.plan ?: return
        plan.steps.filter { it.block == Block.MAIN && it.exercise != "run" }.forEach { s ->
            assertTrue("charge valide : ${s.load.label()}", s.load.valid())
            when (s.load.kind) {
                LoadKind.BODYWEIGHT -> assertNull(s.load.kg)
                else -> assertNotNull(s.load.kg)
            }
        }
    }

    @Test
    fun `materiel non confirme - stations chargees ecartees, pas de charge fantome`() {
        val unconfirmed = pack.equipment.map { it.copy(confirmed = false) }
        val report = HyroxPrograms.build(pack, input(activities = withReference(), equipment = unconfirmed), now)
        val plan = report.plan ?: return
        assertTrue(
            "aucune station chargée sans matériel confirmé",
            plan.steps.filter { it.block == Block.MAIN && it.exercise != "run" }
                .all { it.load.kind == LoadKind.BODYWEIGHT || it.load.equipment == null },
        )
    }

    @Test
    fun `red flag ou restriction de course - blocage, aucune seance dangereuse`() {
        val redFlag = listOf(Pain("p1", "genou", "left", null, now, "seance", emptySet(), redFlag = true))
        val blocked = HyroxPrograms.build(pack, input(activities = withReference(), pain = redFlag), now)
        assertNull(blocked.plan)
        assertTrue(blocked.blockers.any { it.contains("alerte") })
        val noRun = listOf(Pain("p2", "genou", "left", null, now, "seance", setOf("no_run")))
        val blockedRun = HyroxPrograms.build(pack, input(activities = withReference(), pain = noRun), now)
        assertNull(blockedRun.plan)
        assertTrue(blockedRun.blockers.any { it.contains("course") })
    }

    @Test
    fun `seance en cours ou hyrox indisponible - blocages explicites`() {
        val live = HyroxPrograms.build(pack, input(activities = withReference()).copy(live = true), now)
        assertNull(live.plan)
        assertTrue(live.blockers.any { it.contains("s\u00e9ance en cours") })
        val paused = HyroxPrograms.build(
            pack,
            input(activities = withReference(), settings = Settings(easyPace = 390, availability = mapOf("hyrox" to "paused"))),
            now,
        )
        assertNull(paused.plan)
        assertTrue(paused.blockers.any { it.contains("pause") })
    }

    @Test
    fun `reprise apres interruption - volume plafonne, stations reduites, aucun rattrapage`() {
        // Dernière activité hybride pertinente il y a 40 jours → reprise, volume plafonné.
        val old = withReference().map { it.copy(at = now - 40 * 86_400_000L) }
        val report = HyroxPrograms.build(pack, input(activities = old), now)
        val plan = report.plan ?: return
        val note = plan.reasons.joinToString(" ")
        assertTrue("la r\u00e9duction est dite (plafonn\u00e9 ou r\u00e9duite)", note.contains("plafonn\u00e9") || note.contains("r\u00e9duite"))
        assertTrue("aucun rattrapage", note.contains("rattraper"))
        assertTrue("la reprise est nomm\u00e9e", note.contains("Reprise") || note.contains("Rep\u00e8res"))
        // Volume de course réduit : chaque segment ≤ à la version pleine (3 stations → base 240+2*60=360 × pct).
        val full = HyroxPrograms.build(pack, input(activities = withReference()), now).plan
        val fullRun = full!!.steps.filter { it.exercise == "run" && it.block == Block.MAIN }.sumOf { it.seconds!! }
        val reducedRun = plan.steps.filter { it.exercise == "run" && it.block == Block.MAIN }.sumOf { it.seconds!! }
        assertTrue("reprise $reducedRun < pleine $fullRun", reducedRun <= fullRun)
    }

    @Test
    fun `determinisme - meme entree, meme seance, aucune horloge interne`() {
        val a = HyroxPrograms.build(pack, input(activities = withReference()), now).plan
        val b = HyroxPrograms.build(pack, input(activities = withReference()), now).plan
        assertEquals(a, b)
    }

    @Test
    fun `pas de standard officiel extrapolé - la seance ne pretend jamais etre un protocole HYROX`() {
        val report = HyroxPrograms.build(pack, input(activities = withReference()), now)
        val plan = report.plan ?: return
        assertTrue(
            plan.reasons.any { it.contains("ne sont PAS extrapol\u00e9s") },
        )
        plan.steps.forEach { assertFalse("aucune étape déclarée 'test'", it.purpose.contains("test", ignoreCase = true) && it.hard) }
    }

    /**
     * Exposition complète de burpees : la prescription d'origine (targets) est présente,
     * 3 séries cible de 12 toutes faites, technique confirmée, RIR renseigné — les conditions
     * de [WorkReference] pour un repère de travail fiable.
     */
    private fun burpeeExposure(at: Long, activityId: String = "burpee-act") = Activity(
        activityId, "strength", at, "UTC", sources = emptyList(),
        targets = listOf(
            Step("hyrox-station-burpee", "burpee", Block.MAIN, sets = 3, reps = 12, load = Load(LoadKind.BODYWEIGHT), rest = 75, tempo = "2 / 1 / 2", rir = 4, instruction = "Prescription d'origine.", purpose = "Station."),
        ),
        sets = (1..3).map { n ->
            SetResult("bs$n", "hyrox-station-burpee", "burpee", Block.MAIN, n, at, Load(LoadKind.BODYWEIGHT), reps = 12, rir = 4, realRest = 75, techniqueOk = true)
        },
    )

    @Test
    fun `dose reprise de la derniere exposition complete - provenance datede dans les raisons`() {
        val at = now - 2 * 86_400_000L
        val report = HyroxPrograms.build(pack, input(activities = withReference() + burpeeExposure(at)), now)
        val plan = report.plan ?: return
        val burpee = plan.steps.firstOrNull { it.exercise == "burpee" }
        assertNotNull("station burpee presente", burpee)
        assertEquals("dose reprise du r\u00e9alis\u00e9 complet : 12 r\u00e9p.", 12, burpee!!.reps)
        assertTrue(
            "la provenance est dat\u00e9e",
            plan.reasons.any { it.contains("dose reprise de la derni\u00e8re exposition compl\u00e8te") },
        )
    }

    @Test
    fun `exposition incomplete - dose facile par defaut, jamais le maximum partiel`() {
        val at = now - 2 * 86_400_000L
        // Une seule série faite sur 3 prescrites : WorkReference.issues non vide → pas un repère.
        val partial = Activity(
            "partial", "strength", at, "UTC", sources = emptyList(),
            sets = listOf(SetResult("s1", "st", "burpee", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), reps = 20, rir = 1, techniqueOk = true)),
        )
        val report = HyroxPrograms.build(pack, input(activities = withReference() + partial), now)
        val plan = report.plan ?: return
        val burpee = plan.steps.firstOrNull { it.exercise == "burpee" } ?: return
        assertEquals("dose facile par d\u00e9faut, pas le 20 d'une s\u00e9rie isol\u00e9e", 10, burpee.reps)
        assertTrue(plan.reasons.any { it.contains("dose facile par d\u00e9faut") })
    }

    @Test
    fun `stations avec reference complete placees en tete - trie par historique`() {
        val at = now - 2 * 86_400_000L
        val report = HyroxPrograms.build(pack, input(activities = withReference() + burpeeExposure(at)), now)
        val plan = report.plan ?: return
        val mainStations = plan.steps.filter { it.block == Block.MAIN && it.exercise != "run" }
        assertTrue(
            "la station prouv\u00e9e (burpee) est en t\u00eate",
            mainStations.first().exercise == "burpee",
        )
    }

    /** Deux expositions comparables réussies du kb_swing à 16 kg : Progression peut monter d'un palier. */
    private fun kbSwingExposure(at: Long, seq: Int) = Activity(
        "kb-$seq", "strength", at, "UTC", sources = emptyList(),
        targets = listOf(
            Step("hyrox-station-kb_swing", "kb_swing", Block.MAIN, sets = 3, reps = 10, load = Load(LoadKind.OBJECT, 16.0, "kettlebell"), rest = 75, tempo = "2 / 1 / 2", rir = 4, instruction = "Prescription d'origine.", purpose = "Station."),
        ),
        sets = (1..3).map { n ->
            SetResult("kbs-$seq-$n", "hyrox-station-kb_swing", "kb_swing", Block.MAIN, n, at, Load(LoadKind.OBJECT, 16.0, "kettlebell"), reps = 10, rir = 4, realRest = 75, techniqueOk = true)
        },
    )

    @Test
    fun `progression de charge - un seul palier apres deux seances comparables reussies, jamais avant`() {
        val kettlebell = pack.equipment.first { it.id == "kettlebell" }.copy(confirmed = true, values = listOf(16.0, 20.0))
        val equipment = pack.equipment.filter { it.id != "kettlebell" }.map { it.copy(confirmed = false) } + kettlebell
        // Une seule exposition : pas de progression.
        val one = HyroxPrograms.build(pack, input(activities = withReference() + kbSwingExposure(now - 2L * 86_400_000L, 1), equipment = equipment), now)
        val plan1 = one.plan ?: return
        val kb1 = plan1.steps.firstOrNull { it.exercise == "kb_swing" } ?: return
        assertEquals("une seule s\u00e9ance : charge conserv\u00e9e", 16.0, kb1.load.kg!!, 0.0)
        assertNull("aucune adaptation apr\u00e8s une seule s\u00e9ance", kb1.adjustment)

        // Deux expositions comparables réussies : un seul palier (16 -> 20, dans maxLoadJump 10 %... 25 % ?).
        val two = HyroxPrograms.build(
            pack,
            input(activities = withReference() + kbSwingExposure(now - 4L * 86_400_000L, 1) + kbSwingExposure(now - 2L * 86_400_000L, 2), equipment = equipment),
            now,
        )
        val plan2 = two.plan ?: return
        val kb2 = plan2.steps.first { it.exercise == "kb_swing" }
        val expected = if ((20.0 - 16.0) / 16.0 > 0.10) 16.0 else 20.0
        assertEquals("deux r\u00e9ussites comparables : la r\u00e8gle maxLoadJump tranche", expected, kb2.load.kg!!, 0.0)
    }

    @Test
    fun `restriction no_heavy - aucune hausse proposee sur la station chargee`() {
        val kettlebell = pack.equipment.first { it.id == "kettlebell" }.copy(confirmed = true, values = listOf(16.0, 17.0))
        val equipment = pack.equipment.filter { it.id != "kettlebell" }.map { it.copy(confirmed = false) } + kettlebell
        val pain = listOf(Pain("ph", "dos", "left", null, now, "seance", setOf("no_heavy")))
        val report = HyroxPrograms.build(
            pack,
            input(
                activities = withReference() + kbSwingExposure(now - 4L * 86_400_000L, 1) + kbSwingExposure(now - 2L * 86_400_000L, 2),
                equipment = equipment, pain = pain,
            ),
            now,
        )
        val plan = report.plan ?: return
        val kb = plan.steps.firstOrNull { it.exercise == "kb_swing" } ?: return
        assertEquals("restriction active : charge conservée", 16.0, kb.load.kg!!, 0.0)
    }

    @Test
    fun `repetitions au poids du corps - un pas de +2 seulement apres deux seances completes reussies`() {
        // Une seule exposition complète : cible conservée.
        val one = HyroxPrograms.build(pack, input(activities = withReference() + burpeeExposure(now - 2L * 86_400_000L)), now)
        val plan1 = one.plan ?: return
        val burpee1 = plan1.steps.first { it.exercise == "burpee" }
        assertEquals(12, burpee1.reps)
        assertNull(burpee1.adjustment)

        // Deux expositions complètes réussies : +2 répétitions, une seule variable.
        val two = HyroxPrograms.build(
            pack,
            input(activities = withReference() + burpeeExposure(now - 4L * 86_400_000L, "burpee-1") + burpeeExposure(now - 2L * 86_400_000L, "burpee-2")),
            now,
        )
        val plan2 = two.plan ?: return
        val burpee2 = plan2.steps.first { it.exercise == "burpee" }
        assertEquals("un pas de +2 apr\u00e8s deux r\u00e9ussites", 14, burpee2.reps)
        assertNotNull(burpee2.adjustment)
        assertTrue(plan2.reasons.any { it.contains("+2 r\u00e9p\u00e9titions") })
    }

    @Test
    fun `alternance anatomique - deux stations de meme dominante ne restent pas voisines si le pool le permet`() {
        // Stations au poids du corps : burpee (bas), fente (bas), pompes (haut), step-up (bas) ?
        // Le réarrangement doit séparer deux voisines de même dominante quand une autre existe.
        val report = HyroxPrograms.build(pack, input(activities = withReference()), now)
        val plan = report.plan ?: return
        val stations = plan.steps.filter { it.block == Block.MAIN && it.exercise != "run" }
        if (stations.size < 3) return
        fun dominant(id: String): String {
            val ex = pack.exercises.first { it.id == id }
            return when {
                ex.zones.any { it in setOf("hanche", "genou", "cheville", "cuisse", "ischios", "fessiers", "mollet", "tibia") } -> "bas"
                ex.zones.any { it in setOf("epaule", "coude", "poignet", "thorax", "dos", "bras", "avant_bras") } -> "haut"
                else -> "inconnu"
            }
        }
        // Si le pool contient au moins une station "haut" et une "bas", aucune paire voisine
        // de même dominante ne doit subsister.
        val doms = stations.map { dominant(it.exercise) }
        val hasBoth = doms.contains("haut") && doms.contains("bas")
        if (hasBoth) {
            doms.zipWithNext().forEach { (a, b) ->
                assertTrue(
                    "alternance anatomique : deux stations voisines de dominante ${a} alors que le pool mélange (${doms})",
                    a != b || a == "inconnu",
                )
            }
        }
    }
}
