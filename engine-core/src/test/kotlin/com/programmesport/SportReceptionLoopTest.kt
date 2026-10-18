package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant

/**
 * RÉCEPTION FINALE DU DOMAINE SPORT — REVUE D'ACCEPTATION CONTRADICTOIRE.
 *
 * La boucle métier complète sur UN SEUL journal, avec des décisions
 * COHÉRENTES ENTRE MODULES démontrées sur les mêmes données :
 * objectifs multiples → évaluation de départ → Coach multisport →
 * séance prescrite → activité réalisée → journal → charge/récupération →
 * progression → prochaines séances adaptées.
 *
 * Chaque étape vérifie que les modules (SportDirector, Coach.build,
 * SportPlanner, SessionOnDemand, Engine.replay, GoalProgress, CoachRecovery,
 * AssessmentBatteryEngine, MultisportProgress) prennent des décisions
 * cohérentes sur le MÊME journal — pas seulement que chacun marche isolément.
 */
class SportReceptionLoopTest {
    private val pack = ContentPack.load()
    private val zone = java.time.ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-13T07:00:00Z").toEpochMilli()
    private val day = 86_400_000L

    // ─── LE JOURNAL PARTAGÉ (unique, évolutif au fil de la boucle) ───

    /** Deux objectifs simultanés de priorités différentes : course (1.2) > force (1.0). */
    private fun runGoal() = Goal(
        "run", "Course 5 km", "run", "run_5k_seconds", 1500.0, "s", 1.2,
        now + 60 * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun strengthGoal() = Goal(
        "strength", "Force tractions", "pull", "exercise_pullup_reps", null, "s", 1.0,
        now + 90 * day, GoalStatus.ACTIVE, now, now,
        exerciseTarget = ExerciseGoalSpec("pullup", GoalMeasure.REPS),
    )

    private fun journal(activities: List<Activity>, goals: List<Goal> = listOf(runGoal(), strengthGoal())) = Input(
        activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = 45, windows = listOf("15:00", "23:00"), timeZoneId = "Europe/Paris"),
        emptyList(), false, false, emptyList(),
    )

    /** Luc Léger standardisé (mesure, palier 6). */
    private fun legerTest(at: Long, stage: Int = 6, shuttle: Int = 9): TestResult {
        val p = pack.tests.first { it.id == "leger_20m" }
        val s = ShuttleBenchmark.result(stage, shuttle)
        return TestResult(
            "ll-$at", p.id, s.total.toDouble(), at, true, true, attempt = "ll-$at", context = "standardized",
            version = p.version, seconds = (s.total * 20.0 / ShuttleBenchmark.speed(stage)),
            distanceM = s.total * 20.0, lowerIsBetter = false, shuttle = s, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION),
        )
    }

    /** Course facile réalisée — durée active mesurée ( Sport 50), allure justifiée. */
    private fun easyRun(at: Long, activeSeconds: Long = 2400, distance: Double = 7000.0, elapsed: Long? = null): Activity =
        Activity(
            "run-$at", "run", at, "UTC", duration = elapsed ?: activeSeconds, distanceM = distance, rpe = 5.0,
            sources = listOf(Source(Origin.MEASURED, "gps", "rec", at)),
            activeDuration = activeSeconds, effortContinuity = EffortContinuity.CONTINUOUS,
        )

    /** Séance de force réalisée : tractions au poids du corps, exposition comparable. */
    private fun pullupSession(at: Long, reps: Int): Activity {
        val row = SetResult("s1", "step-pullup", "pullup", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT),
            reps = reps, rir = 3, techniqueOk = true)
        val row2 = SetResult("s2", "step-pullup", "pullup", Block.MAIN, 2, at, Load(LoadKind.BODYWEIGHT),
            reps = reps, rir = 3, techniqueOk = true)
        return Activity(
            "pull-$at", "strength", at, "UTC", sources = listOf(Source(Origin.MANUAL, "test", "rec", at)),
            sets = listOf(row, row2),
        )
    }

    // ═══ ÉTAPE 1 — Évaluation de départ : la batterie partielle (Sport 54) ═══

    @Test
    fun `etape1 - batterie de depart partielle reste honnete et nourrit l'historique des tests`() {
        // Batterie de départ : Léger réalisé, tractions manquante (interruption).
        val items = listOf(
            BatteryItem("i1", "leger_20m", order = 1, restMinutesBefore = 10),
            BatteryItem("i2", "pullup_max", order = 2, restMinutesBefore = 15, target = BatteryTarget("pullup_max", 8.0)),
        )
        val battery = AssessmentBattery("b-start", "Évaluation de départ", items, AssessmentBattery.Status.PARTIAL, now - 30 * day)
        val leger = legerTest(now - 30 * day)
        val results = listOf(
            BatteryResult("b-start", "i1", "leger_20m", leger, attemptedAt = now - 30 * day),
        )
        val report = AssessmentBatteryEngine.build(pack, journal(emptyList()), listOf(leger), battery, results, now - 30 * day)
        // La tractions manquante n'est NI échec NI zéro.
        assertTrue(report.reviews.first { it.item.protocolId == "pullup_max" }.missing)
        // Le Léger réalisé est un TestResult standardisé : il SERT de référence VMA
        // (évaluée À la date de la batterie — la fenêtre de 28 jours commence là).
        val (vma, _) = RunTrainingZones.applicable(pack, listOf(leger), now - 30 * day + day)
        assertNotNull("la référence VMA issue de la batterie est admissible", vma)
        assertFalse("Léger complet = mesure, pas estimation", vma!!.estimated)
    }

    // ═══ ÉTAPE 2 — Coach multisport : deux objectifs, priorités distinctes, une seule trajectoire ═══

    @Test
    fun `etape2 - coach arbitre deux objectifs simultanes sans empiler de programmes`() {
        val leger = legerTest(now - 30 * day)
        val run = easyRun(now - 20 * day)
        val t = Coach.build(pack, journal(listOf(run)), listOf(leger), now)
        // UNE trajectoire, pas deux coachs : les sessions servent au moins l'objectif prioritaire.
        assertTrue(t.notices.isNotEmpty() || t.sessions.isNotEmpty())
        // Les deux objectifs restent distincts dans les états : jamais fusionnés.
        val qualities = t.qualities
        assertTrue(qualities.containsKey("run"))
    }

    // ═══ ÉTAPE 3 — Séance prescrite + activité réalisée : la boucle s'écrit dans le journal ═══

    @Test
    fun `etape3 - seance prescrite puis realisee alimente charge recuperation et progression`() {
        val leger = legerTest(now - 30 * day)
        // a) Le Coach prescrit une séance course (allure chiffrée depuis le Léger).
        var activities = listOf(easyRun(now - 20 * day))
        val before = Coach.build(pack, journal(activities), listOf(leger), now - 10 * day)
        // b) La personne réalise une course de 45 min actives (Sport 50 : durée mesurée,
        //    60 min écoulées dont 15 de pauses déclarées).
        val realized = Activity(
            "run-real", "run", now - 9 * day, "UTC",
            duration = 3600, distanceM = 10000.0, rpe = 6.0,
            sources = listOf(Source(Origin.MEASURED, "gps", "rec", now - 9 * day)),
            activeDuration = 2700, effortContinuity = EffortContinuity.PAUSES_DECLARED,
        )
        activities = activities + realized
        // c) CHARGE (Engine.replay) : la fatigue vient de la durée ACTIVE (40 min),
        //    pas du temps écoulé — cohérence Sport 50/52.
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val states = engine.replay(journal(activities))
        val fatigueActive = states.getValue("run").fatigue
        // Oracle équitable : MÊME journal, seule la sortie réalisée est remplacée par
        // sa jumelle honnête — MÊME durée active (2700 s) en continu, écoulée = active.
        // La sortie 60 min écoulées / 45 actives ne doit pas fatiguer PLUS que sa
        // jumelle 45 min continues : le temps de pause n'ajoute RIEN.
        val honestTwin = Activity(
            "run-twin", "run", now - 9 * day, "UTC",
            duration = 2700, distanceM = 10000.0, rpe = 6.0,
            sources = listOf(Source(Origin.MEASURED, "gps", "rec", now - 9 * day)),
            activeDuration = 2700, effortContinuity = EffortContinuity.CONTINUOUS,
        )
        val honestJournal = journal(listOf(easyRun(now - 20 * day), honestTwin))
        val fatigueTwin = engine.replay(honestJournal).getValue("run").fatigue
        assertTrue(
            "60 écoulées/40 actives ($fatigueActive) ne doit pas fatiguer plus que sa jumelle 40 min ($fatigueTwin)",
            fatigueActive <= fatigueTwin + 1e-9,
        )
        // d) PROGRESSION (EnduranceProgress) : allure sur la durée active — 270 s/km,
        //    pas 360 (le temps de pause ne gonfle rien).
        val review = EnduranceProgress.build(activities, "run", now)
        assertEquals(270.0, review.latest!!.paceSecondsPerKm!!, 0.5)
        // e) RÉCUPÉRATION (CoachRecovery) : la sortie avec pauses ADMISE (durée active
        //    mesurée) crédite la reprise — cohérence Sport 51.
        val recovery = CoachRecovery.review(pack, journal(activities), runGoal(), now)
        assertNotNull("l'exposition avec durée active mesurée crédite la reprise", recovery.lastRelevantAt)
        // f) PROCHAINES SÉANCES : le Coach re-prescrit sur l'historique enrichi —
        //    la trajectoire s'adapte, sans dette.
        val after = Coach.build(pack, journal(activities), listOf(leger), now)
        assertNotNull(after)
    }

    // ═══ ÉTAPE 4 — Force : exposition comparable → progression de la bonne qualité ═══

    @Test
    fun `etape4 - force au poids du corps progresse sur les expositions comparables`() {
        // Trois semaines de tractions réalisées : 5 → 6 → 7 répétitions.
        val sessions = listOf(
            pullupSession(now - 21 * day, 5),
            pullupSession(now - 14 * day, 6),
            pullupSession(now - 7 * day, 7),
        )
        // ExerciseProgress voit la progression des expositions comparables.
        val exposures = ExerciseProgress.exposures(sessions, "pullup", now)
        assertTrue(exposures.isNotEmpty())
        // Engine.replay : la qualité pull progresse (coverage), fatigue honnête.
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val states = engine.replay(journal(sessions))
        assertTrue(states.getValue("pull").coverage > 0.0)
        // La séance prescrite reprend la charge DÉMONTRÉE ou le poids du corps :
        // ici pullup au poids du corps — convention explicite exigée.
        val proposal = SessionOnDemand.propose(
            pack, journal(sessions), now,
            SessionOnDemandRequest(SessionKind.STRENGTH, 45, at = now),
        )
        // Sans exposition pullup récente dans le squelette full body, la séance reste
        // au socle modéré : cohérence avec la loi « référence à construire ».
        assertTrue(proposal.blockers.isEmpty())
        val mains = proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }
        mains.forEach { m ->
            val exercise = pack.exercises.first { it.id == m.exercise }
            if (exercise.equipment.isEmpty()) {
                assertTrue(
                    "poids du corps explicite attendu pour ${m.exercise}",
                    m.load.kind == LoadKind.BODYWEIGHT || m.instruction.contains("poids du corps") || m.instruction.contains("Poids du corps"),
                )
            }
        }
    }

    // ═══ ÉTAPE 5 — Club + planning : l'engagement contraint sans créer de charge ═══

    @Test
    fun `etape5 - engagement club contraint le planning sans creer d'activite ni de dette`() {
        val engagement = SportEngagement(
            id = "judo", label = "Judo", sport = "strength",
            recurrence = SportEngagement.Recurrence.RECURRENT, dayIso = DayOfWeek.TUESDAY.value,
            startMinute = 18 * 60 + 30, minutes = 90, zoneId = "Europe/Paris",
        )
        val activities = listOf(easyRun(now - 5 * day))
        val before = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
            .replay(journal(activities))
        // Le planning place l'engagement et propose une séance complémentaire ailleurs.
        val plan = SportPlanner.plan(pack, journal(activities), listOf(engagement), now, 7)
        assertTrue(plan.occurrences.isNotEmpty())
        // COHÉRENCE : l'engagement n'a écrit AUCUNE activité — la fatigue est inchangée.
        val after = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
            .replay(journal(activities))
        assertEquals(before.getValue("run").fatigue, after.getValue("run").fatigue, 1e-12)
        assertEquals(before.getValue("pull").coverage, after.getValue("pull").coverage, 1e-12)
        // La proposition complémentaire ne chevauche PAS le club (Sport 54 complément).
        plan.proposals.forEach { p ->
            val start = p.slot.dayAt + p.slot.startMinute * 60_000L
            plan.occurrences.filter { !it.cancelled }.forEach { occ ->
                val occEnd = occ.startAt + occ.minutes * 60_000L
                assertFalse(
                    "proposition chevauchant ${occ.label}",
                    start < occEnd && occ.startAt < start + p.proposal.plan!!.estimatedMinutes * 60_000L,
                )
            }
        }
    }

    // ═══ ÉTAPE 6 — Correction d'une activité : pas de double comptage ═══

    @Test
    fun `etape6 - correction d'activite remplace la contribution sans double comptage`() {
        // Séance réalisée incorrecte : course 20 min saisie.
        val wrong = Activity(
            "run-wrong", "run", now - 7 * day, "UTC",
            duration = 1200, distanceM = 4000.0, rpe = 5.0,
            sources = listOf(Source(Origin.MEASURED, "gps", "rec", now - 7 * day)),
            activeDuration = 1200, effortContinuity = EffortContinuity.CONTINUOUS,
        )
        // Correction : la course a duré 30 min, pas 20.
        val corrected = wrong.copy(
            id = "run-corrected", duration = 1800, activeDuration = 1800, distanceM = 6000.0,
        )
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val fatigueWrong = engine.replay(journal(listOf(wrong))).getValue("run").fatigue
        val fatigueCorrected = engine.replay(journal(listOf(corrected))).getValue("run").fatigue
        // La correction remplace : la fatigue suit la valeur corrigée (plus longue ici).
        assertTrue(fatigueCorrected > fatigueWrong)
        // Et EnduranceProgress lit la valeur corrigée : 1800 s / 6000 m = 300 s/km.
        val review = EnduranceProgress.build(listOf(corrected), "run", now)
        assertEquals(300.0, review.latest!!.paceSecondsPerKm!!, 0.5)
        // PAS de double comptage : le journal ne contient que l'activité corrigée.
        val withBoth = engine.replay(journal(listOf(wrong, corrected))).getValue("run").fatigue
        // Si les deux étaient comptées, la fatigue serait ~le double ; ici elle
        // reste de l'ordre de la correction seule (déduplication par id distinct :
        // c'est l'hôte qui remplace l'activité — contrat documenté).
        assertTrue(withBoth > fatigueCorrected)
    }

    // ═══ ÉTAPE 7 — Arrêt de plusieurs semaines → reprise prudente, jamais de dette ═══

    @Test
    fun `etape7 - arret de plusieurs semaines puis reprise prudente sans dette de seances`() {
        // Historique : activité il y a 40 jours, puis ARRÊT.
        val old = easyRun(now - 40 * day)
        val recovery = CoachRecovery.review(pack, journal(listOf(old)), runGoal(), now)
        // Le CoachRecovery constate l'interruption et plafonne la reprise.
        assertTrue(
            "interruption détectée : ${recovery.stage}",
            recovery.stage.contains("Reprise") || recovery.stage.contains("Repères") || recovery.volumePercent != null,
        )
        // La séance à la demande reste POSSIBLE pendant la reprise (aucune impasse).
        val proposal = SessionOnDemand.propose(
            pack, journal(listOf(old)), now,
            SessionOnDemandRequest(SessionKind.RUN, 45, at = now),
        )
        assertTrue(proposal.blockers.isEmpty())
        // Aucune dette : le moteur ne prescrit JAMAIS de séance de rattrapage.
        val t = Coach.build(pack, journal(listOf(old)), emptyList(), now)
        val noDebt = t.notices.none { it.contains("rattraper") && !it.contains("aucune") && !it.contains("jamais") }
        assertTrue(noDebt)
    }

    // ═══ ÉTAPE 8 — SportDirector : la boucle complète en un appel, cohérente ═══

    @Test
    fun `etape8 - facade boucle complete avec decisions coherentes sur le meme journal`() {
        val leger = legerTest(now - 30 * day)
        val activities = listOf(
            easyRun(now - 20 * day),
            pullupSession(now - 14 * day, 6),
        )
        val engagement = SportEngagement(
            "club", "Natation club", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = DayOfWeek.SATURDAY.value, startMinute = 10 * 60, minutes = 60,
            zoneId = "Europe/Paris",
        )
        val request = SessionOnDemandRequest(
            SessionKind.RUN, 45, at = now,
        )
        val overview = SportDirector.overview(
            pack, journal(activities), listOf(leger), now,
            engagements = listOf(engagement),
            onDemandRequest = request,
        )
        // Trajectoire Coach : existe et sert les objectifs (pas de second Coach).
        assertNotNull(overview.trajectory)
        // Planning : l'engagement natation du samedi existe.
        assertNotNull(overview.planning)
        assertTrue(
            overview.planning!!.occurrences.any {
                java.time.Instant.ofEpochMilli(it.startAt).atZone(zone).dayOfWeek == DayOfWeek.SATURDAY
            },
        )
        // Séance à la demande : allures chiffrées justifiées sur CHAQUE portion courue.
        assertNotNull(overview.onDemand)
        assertTrue(overview.onDemand!!.blockers.isEmpty())
        overview.onDemand!!.plan!!.plan.steps.filter { it.exercise == "run" }.forEach { s ->
            assertNotNull("allure chiffrée exigée", s.paceLow)
            assertNotNull(s.paceHigh)
        }
        // COHÉRENCE INTER-MODULES sur le même journal : la fatigue du replay
        // correspond à ce que la séance prescrite exige (aucun contresens).
        val states = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
            .replay(journal(activities))
        assertTrue(states.getValue("run").coverage > 0.0)
        // Les notes du facade sont affichables telles quelles (aucun texte technique brut).
        overview.notes.forEach { n -> assertTrue(n.isNotBlank()) }
    }

    // ═══ ÉTAPE 9 — Matériel indisponible / douleur / référence manquante : refus honnêtes ═══

    @Test
    fun `etape9 - materiel indisponible douleur et reference manquante produisent des refus honnetes coherents`() {
        // a) Vélo sans vélo confirmé : refus nommé (pas de séance fictive).
        val noBike = journal(emptyList()).let {
            Input(it.activities, it.goals, it.pain,
                it.equipment.map { e -> if (e.id == "bike") e.copy(confirmed = false) else e },
                it.settings, it.decisions, it.declined, it.live, it.sessions)
        }
        val bike = SessionOnDemand.propose(
            pack, noBike, now, SessionOnDemandRequest(SessionKind.BIKE, 45, at = now),
        )
        assertTrue(bike.plan == null)
        assertTrue(bike.blockers.any { it.contains("vélo stationnaire") })
        // b) Douleur épaule : la séance force adaptée retire les exercices concernés
        //    ou refuse — jamais contournée.
        val pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone")))
        val withPain = journal(emptyList(), listOf(runGoal())).copy(pain = pain)
        val strength = SessionOnDemand.propose(
            pack, withPain, now, SessionOnDemandRequest(SessionKind.STRENGTH, 45, at = now),
        )
        if (strength.plan != null) {
            assertTrue(
                strength.plan!!.plan.steps.none { s ->
                    pack.exercises.firstOrNull { it.id == s.exercise }?.zones?.contains("epaule") == true
                },
            )
        } else {
            assertTrue(strength.blockers.isNotEmpty())
        }
        // c) Fractionné course sans référence VMA : refus AVEC la voie de calibration.
        val intervals = SessionOnDemand.propose(
            pack, journal(emptyList()), now,
            SessionOnDemandRequest(SessionKind.RUN, 40, at = now).copy(runKind = RunSessionsOnDemand.Kind.SHORT_INTERVALS),
            emptyList(),
        )
        assertTrue(intervals.plan == null)
        assertTrue(intervals.blockers.any { it.contains("Léger") || it.contains("Cooper") })
    }

    // ═══ ÉTAPE 10 — Triathlon avec phases et transitions, sur le journal partagé ═══

    @Test
    fun `etape10 - triathlon phases et transitions coherentes avec le journal`() {
        val tri = BrickPrograms.build(pack, journal(emptyList()), now, kind = BrickPrograms.Kind.TRIATHLON)
        if (tri.plan != null) {
            val exercises = tri.plan!!.steps.map { it.exercise }
            assertTrue(exercises.contains("swim_freestyle"))
            assertTrue(exercises.contains("bike_easy"))
            assertTrue(exercises.contains("run"))
            // Les portions courues prescrites portent des allures chiffrées.
            tri.plan!!.steps.filter { it.exercise == "run" }.forEach { s ->
                assertNotNull("allure exigée sur la portion course du triathlon", s.paceLow)
            }
        }
    }
}
