package com.programmesport

import java.time.ZoneId

/**
 * Le « profil de test renseigné » que la batterie de la directive du cycle 0.42 exige pour
 * « Adapte ma séance » et « Qu'est-ce que tu me conseilles aujourd'hui ? » : un objectif de
 * course actif avec échéance, trois séances récentes dont un fractionné dur la veille, une
 * douleur ouverte à la hanche gauche, un test 10 km standardisé, une allure facile, du sommeil
 * et une fréquence cardiaque de repos.
 *
 * Partagé par les tests du planificateur et par le banc JVM qui exécute le vrai moteur
 * d'inférence : le même profil, pour que ce qui est vérifié ici soit ce qui est mesuré là-bas.
 */
object AssistantTestProfile {
    const val NOW = 1_790_000_000_000L
    private const val DAY = 86_400_000L
    val zone: ZoneId = ZoneId.of("Europe/Paris")
    val pack: Pack by lazy { ContentPack.load() }

    private fun source(at: Long) = Source(Origin.MANUAL, "Saisie", at = at)

    val goal: Goal by lazy {
        RunningGoals.timedGoal(pack, RunningGoalRequest(10_000.0, 2400.0, NOW + 63 * DAY), NOW - 30 * DAY, "goal-10k")
            .copy(priority = 1.5, modified = NOW - 30 * DAY)
    }

    val activities: List<Activity> by lazy {
        listOf(
            Activity("act-long", "run", NOW - 5 * DAY, zone.id, duration = 4690, distanceM = 14_000.0, rpe = 6.0, sources = listOf(source(NOW - 5 * DAY))),
            Activity("act-easy", "run", NOW - 3 * DAY, zone.id, duration = 2880, distanceM = 9_000.0, rpe = 4.0, sources = listOf(source(NOW - 3 * DAY))),
            Activity("act-intervals", "run", NOW - 1 * DAY, zone.id, duration = 2700, distanceM = 8_200.0, rpe = 8.0,
                notes = "8 × 400 m", sources = listOf(source(NOW - DAY))),
        )
    }

    val pain: List<Pain> by lazy {
        listOf(Pain("pain-hip", "hanche", "gauche", 3, NOW - 6 * DAY, "Déclaré", setOf("zone")))
    }

    val tests: List<TestResult> by lazy {
        val protocol = pack.tests.first { it.id == "run_10k" }
        listOf(
            TestResult("test-10k", protocol.id, 2480.0, NOW - 21 * DAY, true, true, context = "standardized", version = protocol.version,
                attempt = "test-10k", conditions = BenchmarkConditions("Piste mesurée", warmupDose = 1,
                    course = BenchmarkCourse("track", true, true, 248, 330)),
                seconds = 2480.0, distanceM = 10_000.0, lowerIsBetter = true),
        )
    }

    val observations: List<Observation> by lazy {
        (1..7).flatMap { d ->
            listOf(
                Observation("sleep-$d", "sleep", if (d % 2 == 0) 6.5 else 7.1, "h", NOW - d * DAY, zone.id, source(NOW - d * DAY)),
                Observation("rhr-$d", "rhr", if (d == 1) 54.0 else 50.0, "bpm", NOW - d * DAY, zone.id, source(NOW - d * DAY)),
            )
        }
    }

    val settings = Settings(easyPace = 330)

    fun world(
        now: Long = NOW,
        goals: List<Goal> = listOf(goal),
        pain: List<Pain> = this.pain,
        settings: Settings = this.settings,
        tests: List<TestResult> = this.tests,
    ): AssistantWorld = AssistantWorld(
        pack = pack,
        input = Input(activities, goals, pain, pack.equipment, settings),
        goals = goals,
        activities = activities,
        observations = observations,
        pain = pain,
        tests = tests,
        settings = settings,
        now = now,
        zone = zone,
    )

    /** Un tour précédent tel que l'application le stocke, pour les références (« alors »). */
    fun turn(user: String, answer: String = "", actions: List<AssistantAction> = emptyList(), at: Long = NOW - 60_000) =
        AssistantTurn("t-${user.hashCode()}", "conv-test", at, user, answer, "test", actions = actions)

    /**
     * Le profil « reprise » de la loi XI : six séances de développé couché, la dernière à
     * 110 kg × 3 à RIR 1 il y a [daysAgo] jours, et une note d'ancien programme qui visait 120 kg.
     * Aucune autre activité : la personne revient après une longue interruption.
     */
    fun gymWorld(daysAgo: Int = 150): AssistantWorld {
        val base = NOW - daysAgo * DAY
        val gym = (0 until 6).map { i ->
            val at = base - i * 4 * DAY
            Activity("gym-$i", "strength", at, zone.id, duration = 3600,
                sources = listOf(source(at)),
                sets = listOf(SetResult("b$i", "step-b$i", "bench", Block.MAIN, 1, at, Load(LoadKind.BAR_TOTAL, 110.0 - i * 2.5, tare = 20.0),
                    reps = 3, rir = 1, techniqueOk = true)),
                notes = "Programme : prochaine séance 120 kg")
        }
        return AssistantWorld(pack, Input(gym, emptyList(), emptyList(), pack.equipment, settings), emptyList(),
            activities = gym, observations = observations, settings = settings, now = NOW, zone = zone)
    }

    /** Le profil de test avec une cheville droite déjà signalée deux fois en trois semaines. */
    fun ankleWorld(): AssistantWorld {
        val history = listOf(
            Pain("ankle-1", "cheville", "droit", 3, NOW - 18 * DAY, "Déclaré", setOf("zone")),
            Pain("ankle-2", "cheville", "droit", 4, NOW - 9 * DAY, "Déclaré", setOf("zone")),
        )
        return world(pain = history)
    }

    /**
     * Un journal de huit mois : une sortie tous les quatre jours (8 km, 12 km une fois sur
     * quatre), une ancienne douleur au genou gauche il y a quatre mois, du sommeil sur six mois.
     * Ce que le profil compact ne contient pas — et que le modèle doit aller chercher.
     */
    fun historyWorld(): AssistantWorld {
        val runs = (2..240 step 4).mapIndexed { i, d ->
            val km = if (i % 4 == 0) 12.0 else 8.0
            Activity("h-run-$d", "run", NOW - d * DAY, zone.id, duration = (km * 330).toLong(), distanceM = km * 1000,
                rpe = if (i % 4 == 0) 6.0 else 4.0, sources = listOf(source(NOW - d * DAY)))
        }
        val knee = listOf(
            Pain("knee-1", "genou", "gauche", 4, NOW - 125 * DAY, "Déclaré", setOf("zone"), status = "resolved"),
            Pain("knee-2", "genou", "gauche", 3, NOW - 118 * DAY, "Déclaré", setOf("zone"), status = "resolved"),
        )
        val sleep = (1..180 step 3).map { d ->
            Observation("hs-$d", "sleep", if (d < 30) 6.4 else 7.3, "h", NOW - d * DAY, zone.id, source(NOW - d * DAY))
        }
        return AssistantWorld(pack, Input(runs, listOf(goal), knee, pack.equipment, settings), listOf(goal),
            activities = runs, observations = sleep, pain = knee, tests = tests, settings = settings, now = NOW, zone = zone)
    }
}

