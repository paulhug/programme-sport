package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.Block
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.PlanEdit
import com.programmesport.PlanEditKind
import com.programmesport.Stage
import com.programmesport.experience.training.TrainingDemo.Driver
import com.programmesport.experience.training.TrainingDemo.exercises
import com.programmesport.experience.training.TrainingDemo.run
import com.programmesport.experience.training.TrainingDemo.upper
import com.programmesport.experience.training.TrainingDemo.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingEngineTest {

    @Test fun aTimedStrengthSetDoesNotInventRepetitionsAndRejectsAnInvalidOptionalCount() {
        val step = com.programmesport.Step("timed", "pushup", com.programmesport.Block.MAIN, 1,
            seconds = 180, rest = 0, instruction = "", purpose = "")
        val draft = SetDraft.seed(step, 1, null)
        assertNull(draft.reps)
        assertNull(draft.build("without-count", 1_000)!!.reps)
        assertEquals(96, draft.copy(reps = 96).build("counted", 1_000)!!.reps)
        assertEquals(180, draft.copy(reps = 96).build("counted", 1_000)!!.seconds)
        assertNotNull(draft.copy(reps = 0).blockerFr)
        assertNull(draft.copy(reps = 0).build("invalid", 1_000))
    }

    @Test fun kilogramDifferencesRequireTheSameEquipmentConventionAndSides() {
        val step = com.programmesport.Step("step", "bench", com.programmesport.Block.MAIN, 2, reps = 8,
            load = Load(LoadKind.OBJECT, 20.0, "object"), rest = 60, instruction = "", purpose = "")
        val base = com.programmesport.SetResult("result", step.id, step.exercise, step.block, 1, 1_000,
            step.load.copy(kg = 25.0), reps = 6)
        assertEquals("−2 rép. · +5 kg par rapport à la cible", TrainingReports.delta(step, base))
        for (changed in listOf(base.copy(load = base.load.copy(kind = LoadKind.PAIR)),
                base.copy(load = base.load.copy(equipment = "another-object")))) {
            val delta = requireNotNull(TrainingReports.delta(step, changed))
            assertTrue(delta.contains("Charge non comparable"))
            assertFalse(delta.contains("+5 kg"))
            assertTrue(delta.contains("−2 rép."))
        }
        val sides = requireNotNull(TrainingReports.delta(step, base.copy(perSide = true)))
        assertTrue(sides.contains("convention par côté"))
        assertFalse(sides.contains("+5 kg"))
        assertFalse(sides.contains("−2 rép."))
    }

    @Test fun everyPrescriptionSaysItsLoadItsPaceAndWhatIsMissing() {
        val bench = Prescriptions.of(upper.steps[2], exercises["bench"])
        assertEquals("3 séries × 8 répétitions", bench.doseFr)
        assertEquals("60 kg au total, barre comprise", bench.loadFr)
        assertEquals("Garder 2 répétitions en réserve (RIR 2)", bench.rirFr)
        assertEquals("2 min entre les séries", bench.restFr)
        assertEquals("Tempo 3-1-1 : retour 3 s · pause 1 s · effort 1 s", bench.tempo?.textFr)
        assertTrue(bench.issues.isEmpty())
        val row = Prescriptions.of(upper.steps[3], exercises["db_row"])
        assertEquals("3 séries × 10 répétitions par côté", row.doseFr)
        assertEquals("22 kg", row.loadFr)
        val pull = Prescriptions.of(upper.steps[4], exercises["pullup"])
        assertEquals("Poids du corps", pull.loadFr)
        assertEquals("Garder 1 répétition en réserve (RIR 1)", pull.rirFr)
        assertEquals("Paire", "2 × 12 kg (12 kg par main)", Prescriptions.loadFr(Load(LoadKind.PAIR, 12.0)))
        assertEquals("Poids du corps + 10 kg", Prescriptions.loadFr(Load(LoadKind.BODYWEIGHT_PLUS, 10.0)))
        // Une charge manquante est dite, jamais remplacée.
        val unknown = Prescriptions.of(upper.steps[2].copy(load = Load(LoadKind.BAR_TOTAL, null, "bar20", 20.0)), exercises["bench"])
        assertEquals("Charge totale à choisir, barre comprise", unknown.loadFr)
        assertTrue(PrescriptionIssue.LOAD_MISSING in unknown.issues)
        // Course : allure chiffrée, ou le manque est signalé.
        val easy = Prescriptions.of(run.steps[1], exercises["run"])
        assertEquals("5:45 à 6:05 /km", easy.paceFr)
        assertEquals("20 min d'affilée", easy.doseFr)
        val cool = Prescriptions.of(run.steps[2], exercises["run"])
        assertNull(cool.paceFr)
        assertTrue(PrescriptionIssue.PACE_MISSING in cool.issues)
        val preview = PlanPreviews.of(run, exercises)
        assertEquals(listOf(PrescriptionIssue.PACE_MISSING.messageFr), preview.issuesFr)
        assertTrue(preview.run)
        // La ligne complète ne perd aucune information.
        assertEquals("3 séries × 8 répétitions · 60 kg au total, barre comprise · tempo 3-1-1 · Garder 2 répétitions en réserve (RIR 2) · repos 2 min entre les séries", bench.lineFr)
    }

    @Test fun thePreviewGroupsBlocksInOrderAndCallsItsDurationAnEstimate() {
        val p = PlanPreviews.of(upper, exercises)
        assertEquals(listOf(Block.WARMUP, Block.MAIN, Block.CORE, Block.COOLDOWN), p.blocks.map { it.block })
        assertEquals(2, p.blocks.first().steps.size)
        assertEquals("Développé couché à la barre", p.blocks.first().steps[1].preparesFr)
        assertTrue(p.estimatedFr.endsWith("estimation"))
        assertEquals(0f, p.blocks.first().start)
        assertEquals(1f, p.blocks.last().end, 1e-4f)
        assertTrue(p.blocks.zipWithNext().all { (a, b) -> a.end == b.start })
        assertEquals("7 étapes · 14 séries", p.stepsFr)
    }

    @Test fun aSessionLivesStepByStepAndOnlyOffersWhatTheReducerAccepts() {
        val d = Driver(upper)
        var scene = d.scene()
        // Échauffement minuté : le minuteur ne valide rien.
        val warm = scene.focus as Focus.Work
        assertEquals("w1", warm.step.id)
        assertEquals("Échauffement", warm.stageFr)
        assertTrue(scene.actions.startTimer)
        assertFalse(scene.actions.ready)
        assertFalse("Rien à annuler", scene.actions.undoLast)
        assertEquals(StepStatus.WAITING, scene.rail.first { it.id == "m1" }.status)
        d.act(ActionKind.START_TIMER); d.wait(60)
        assertEquals(Stage.WARMUP, d.session.stage)
        d.validate()
        scene = d.scene()
        // Sans repos prescrit : transition, et l'étape suivante est annoncée avec sa prescription.
        val t = scene.focus as Focus.Transition
        assertEquals("w2", t.next?.step?.id)
        assertEquals("Ensuite : Développé couché à la barre · 4 répétitions · 40 kg au total, barre comprise", t.next?.textFr)
        assertTrue(scene.actions.ready)
        d.act(ActionKind.READY)
        d.validate()
        // Repos après l'échauffement spécifique ; l'étape débloquée est la suivante.
        val rest = d.scene().focus as Focus.Rest
        assertEquals("w2", rest.after.id)
        assertEquals("m1", rest.next?.step?.id)
        assertFalse(rest.next!!.sameStep)
        assertTrue(d.scene().actions.extend)
        d.wait(150) // repos dépassé : rien n'avance tout seul
        assertEquals(Stage.REST, d.session.stage)
        d.act(ActionKind.READY)
        // Première série du développé couché : la saisie part de la cible.
        var work = d.scene().focus as Focus.Work
        assertEquals(1, work.ordinal)
        assertEquals(8, work.draft.reps)
        assertEquals(60.0, work.draft.load.kg!!, 0.0)
        assertTrue(work.draft.matchesTarget)
        assertEquals("8 rép. · 60 kg au total, barre comprise", work.draft.summaryFr)
        d.validate { it.stepLoad(up = false, inventory = emptyList()).stepReps(-1).withRir(1) }
        val after = d.scene()
        assertEquals("Série 1 de Développé couché à la barre : 7 rép. · 57,5 kg au total, barre comprise · RIR 1", after.lastSet?.textFr)
        assertTrue(after.actions.undoLast)
        val next = (after.focus as Focus.Rest).next!!
        assertTrue(next.sameStep)
        assertEquals("Ensuite : série 2 sur 3 · 8 répétitions · 60 kg au total, barre comprise", next.textFr)
        d.act(ActionKind.READY)
        // La série 2 reprend la charge réellement utilisée, et le dit.
        work = d.scene().focus as Focus.Work
        assertEquals(57.5, work.draft.load.kg!!, 0.0)
        assertTrue(work.draft.loadFromPrevious)
        assertEquals(8, work.draft.reps)
        assertNull("Aucun effort par défaut", work.draft.rir)
        assertEquals("3 séries sur 14 · 2 étapes terminées sur 7", d.scene().progress.textFr)
    }

    @Test fun occupiedSkipReturnPauseAndUndoKeepTheirExactMeaning() {
        val d = Driver(upper)
        repeat(2) { d.validate(); d.act(ActionKind.READY) } // w1, w2
        d.validate(); d.act(ActionKind.READY); d.validate(); d.act(ActionKind.READY); d.validate() // m1 × 3
        d.act(ActionKind.READY)
        assertEquals("m2", d.session.current)
        // Matériel occupé : l'étape attend, la suivante passe devant.
        assertTrue(d.scene().actions.occupied)
        d.act(ActionKind.OCCUPIED)
        var scene = d.scene()
        assertEquals(StepStatus.PENDING, scene.rail.first { it.id == "m2" }.status)
        assertEquals("Remise à plus tard", scene.rail.first { it.id == "m2" }.statusFr)
        assertEquals(listOf("m2"), scene.actions.returnTo)
        assertEquals("m3", (scene.focus as Focus.Transition).next?.step?.id)
        // Pause pendant la transition, reprise exacte.
        d.act(ActionKind.PAUSE)
        scene = d.scene()
        assertEquals(Focus.Paused("entre deux étapes"), scene.focus)
        assertTrue(scene.actions.resume)
        assertFalse(scene.actions.ready)
        assertTrue(scene.actions.returnTo.isEmpty())
        d.act(ActionKind.RESUME)
        // Retour à l'étape remise.
        d.act(ActionKind.RETURN, target = "m2")
        d.act(ActionKind.READY)
        val work = d.scene().focus as Focus.Work
        assertEquals("m2", work.step.id)
        assertTrue(work.draft.perSide)
        d.validate()
        // Annuler la dernière série : elle disparaît du réalisé, une correction est tracée.
        assertEquals("Série 1 de Tirage d’un haltère avec appui : 10 rép. par côté · 22 kg", d.scene().lastSet?.textFr)
        d.act(ActionKind.UNDO_LAST)
        scene = d.scene()
        assertEquals(0, scene.rail.first { it.id == "m2" }.setsDone)
        assertEquals(1, scene.corrections)
        // Passer une étape : « non effectuée », jamais « faite ».
        d.act(ActionKind.READY)
        d.act(ActionKind.SKIP)
        assertEquals("Non effectuée", d.scene().rail.first { it.id == "m2" }.statusFr)
    }

    @Test fun finishingSaysWhatWillCountAndTheReportComparesPlannedAndDone() {
        val d = Driver(upper)
        repeat(2) { d.validate(); d.act(ActionKind.READY) }
        d.validate { it.stepReps(-2) }; d.act(ActionKind.READY)
        d.validate(); d.act(ActionKind.READY)
        // Arrêt anticipé : la fin dit ce qui ne sera pas compté.
        val stop = d.scene().actions.finish
        assertEquals(ActionKind.ABORT, stop.kind)
        assertEquals("Seules les 4 séries validées seront comptées. 5 étapes non faites ne seront pas déclarées réalisées.", stop.bodyFr)
        d.act(stop.kind)
        assertEquals(Focus.Closed(complete = false), d.scene().focus)
        val report = TrainingReports.of(d.session, exercises, DurationView.Elapsed(26 * 60_000L), zone)
        assertEquals("Séance partiellement réalisée : tes 4 séries faites comptent, la séance ne compte pas comme réalisée", report.outcomeFr)
        assertEquals("26 min du début à la fin, pauses comprises", report.durationFr)
        val bench = report.lines.first { it.stepId == "m1" }
        assertEquals(LineStatus.PARTIAL, bench.status)
        assertEquals("Partiel · 2 sur 3", bench.statusFr)
        assertEquals("−2 rép. par rapport à la cible", bench.sets[0].deltaFr)
        assertNull(bench.sets[1].deltaFr)
        // Étape jamais atteinte parce que la séance s'est arrêtée : interrompue, pas « non faite » par l'utilisateur.
        assertEquals(LineStatus.INTERRUPTED, report.lines.first { it.stepId == "m3" }.status)
        assertEquals("Interrompu · la séance s'est arrêtée avant cette étape",
            report.lines.first { it.stepId == "m3" }.statusFr)
        // Volume calculé : séries de travail chargées seulement (60×6 + 60×8) ; l'échauffement spécifique n'y entre pas.
        assertEquals(360.0 + 480.0, report.totals.loadVolumeKg!!, 1e-9)
        assertEquals(4, report.totals.setsDone)
        assertTrue(report.timeline.first().textFr == "Début de la séance")
        assertTrue(report.timeline.any { it.textFr == "Séance arrêtée" })
        // Durée inconnue : dite, jamais estimée.
        assertEquals("Durée inconnue : origine de l'horloge perdue",
            TrainingReports.of(d.session, exercises, DurationView.Unknown("origine de l'horloge perdue"), zone).durationFr)
    }

    @Test fun theReportDistinguishesSkippedDeferredAndInterruptedSteps() {
        // 1. L'étape ignorée par l'utilisateur : décidée, pas subie.
        val skipped = Driver(upper)
        skipped.act(ActionKind.SKIP)
        val skippedId = skipped.session.skipped.first()
        skipped.act(ActionKind.ABORT)
        val skippedReport = TrainingReports.of(skipped.session, exercises, DurationView.Elapsed(60_000L), zone)
        assertEquals(LineStatus.SKIPPED, skippedReport.lines.first { it.stepId == skippedId }.status)
        assertEquals("Sauté · aucune série faite",
            skippedReport.lines.first { it.stepId == skippedId }.statusFr)

        // 2. Une étape jamais atteinte parce que la séance s'est arrêtée : interrompue.
        val interrupted = skippedReport.lines.first { it.status == LineStatus.INTERRUPTED }
        assertEquals("Interrompu · la séance s'est arrêtée avant cette étape", interrupted.statusFr)

        // 3. L'étape reportée (matériel occupé) : elle n'a pas été faite, et le bilan le dit.
        val deferred = Driver(upper)
        deferred.act(ActionKind.OCCUPIED)
        val deferredId = deferred.session.pending.first()
        deferred.act(ActionKind.ABORT)
        val deferredReport = TrainingReports.of(deferred.session, exercises, DurationView.Elapsed(60_000L), zone)
        assertEquals(LineStatus.DEFERRED, deferredReport.lines.first { it.stepId == deferredId }.status)
        assertEquals("Remis à plus tard · non fait", deferredReport.lines.first { it.stepId == deferredId }.statusFr)

        // 4. Une séance menée à son terme garde « Non fait » pour ce qui n'a pas été fait.
        val finished = Driver(upper)
        finished.act(ActionKind.SKIP)
        finished.act(ActionKind.FINISH)
        val finishedReport = TrainingReports.of(finished.session, exercises, DurationView.Elapsed(60_000L), zone)
        assertTrue(finishedReport.lines.any { it.status == LineStatus.NOT_DONE })
        assertEquals("Non fait", finishedReport.lines.first { it.status == LineStatus.NOT_DONE }.statusFr)
    }

    @Test fun aPerformedSetThenDeferredExerciseRemainsPartialAfterStopping() {
        val d = Driver(upper)
        repeat(2) { d.validate(); d.act(ActionKind.READY) }
        d.validate()
        d.act(ActionKind.READY)
        val performed = d.session.actual.toList()
        val benchSets = performed.filter { it.step == "m1" }
        assertEquals(1, benchSets.size)
        d.act(ActionKind.OCCUPIED)
        assertTrue("m1" in d.session.pending)
        d.act(ActionKind.ABORT)
        assertEquals(performed, d.session.actual)
        val report = TrainingReports.of(d.session, exercises, DurationView.Elapsed(60_000L), zone)
        val bench = report.lines.single { it.stepId == "m1" }
        assertEquals(LineStatus.PARTIAL, bench.status)
        assertEquals("Partiel · 1 sur 3", bench.statusFr)
        assertEquals(benchSets.map { it.id }, bench.sets.map { it.resultId })
        assertEquals(performed.size, report.totals.setsDone)
        assertTrue(report.lines.any { it.status == LineStatus.INTERRUPTED })
    }

    @Test fun aLiveReplacementIsReportedAndItsResultsAreKept() {
        val d = Driver(upper)
        repeat(2) { d.validate(); d.act(ActionKind.READY) }
        repeat(3) { d.validate(); d.act(ActionKind.READY) }
        d.validate() // tirage, série 1
        d.act(ActionKind.READY)
        val replacement = upper.steps[3].copy(id = "m2b", exercise = "low_row", perSide = false,
            load = Load(LoadKind.MACHINE, 50.0, "cable"))
        d.edit(PlanEdit(PlanEditKind.REPLACE, target = "m2", step = replacement))
        val scene = d.scene()
        val old = scene.rail.first { it.id == "m2" }
        assertEquals(StepStatus.RETIRED, old.status)
        assertEquals("Remplacée · 1 série conservée", old.statusFr)
        val added = scene.rail.first { it.id == "m2b" }
        assertTrue(added.addedLive)
        assertEquals("50 kg affichés sur la machine", added.prescription.loadFr)
        assertTrue("L'adaptation s'annule tant qu'aucune autre action n'a eu lieu", scene.actions.undoEdit)
        // Le total prévu garde la série faite sur l'exercice remplacé et compte le remplaçant.
        assertEquals(1 + 1 + 3 + 1 + 3 + 3 + 2 + 1, scene.progress.setsPlanned)
        d.act(ActionKind.ABORT)
        val report = TrainingReports.of(d.session, exercises, DurationView.Measured(40 * 60_000L, 3 * 60_000L), zone)
        assertEquals(listOf("Ajouté pendant la séance : Tirage horizontal à la poulie", "Retiré ou remplacé : Tirage d’un haltère avec appui"), report.changesFr)
        assertEquals(LineStatus.RETIRED, report.lines.first { it.stepId == "m2" }.status)
        assertEquals(1, report.lines.first { it.stepId == "m2" }.sets.size)
        assertEquals("40 min de séance hors pause, repos inclus · 3 min de pause", report.durationFr)
        assertTrue(report.timeline.any { it.textFr == "Séance adaptée" })
    }

    @Test fun cuesNeverReplayAndRespectWhatHappened() {
        val d = Driver(upper)
        val before = d.session
        d.validate()
        val cue = TrainingCues.forAction(ActionKind.VALIDATE, before, d.session) { exercises[it]?.fr ?: it }
        assertEquals(Haptic.CONFIRM, cue?.haptic)
        assertEquals("Série 1 enregistrée. Étape terminée.", cue?.announceFr)
        assertNull("Retour après l'échéance : aucun signal", TrainingCues.timerEnded(rest = true, wasVisibleBeforeEnd = false))
        assertEquals(Haptic.ATTENTION, TrainingCues.timerEnded(rest = true, wasVisibleBeforeEnd = true)?.haptic)
    }

    @Test fun loadStepsFollowTheRealInventoryThenTheUsualGrid() {
        val bar = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0)
        assertEquals(62.5, LoadSteps.next(bar, emptyList(), up = true)!!, 0.0)
        assertEquals(20.0, LoadSteps.next(bar.copy(kg = 21.0), emptyList(), up = false)!!, 0.0)
        assertNull("Jamais sous la barre", LoadSteps.next(bar.copy(kg = 20.0), emptyList(), up = false))
        val gear = com.programmesport.Equipment("db", "Haltères", LoadKind.PAIR, values = listOf(8.0, 10.0, 12.5, 15.0))
        assertEquals(12.5, LoadSteps.next(Load(LoadKind.PAIR, 10.0, "db"), listOf(gear), up = true)!!, 0.0)
        assertNull(LoadSteps.next(Load(LoadKind.PAIR, 15.0, "db"), listOf(gear), up = true))
        assertNull(LoadSteps.next(Load(LoadKind.BODYWEIGHT), emptyList(), up = true))
        val unknownPair = Load(LoadKind.PAIR, null, "db")
        assertEquals(8.0, LoadSteps.next(unknownPair, listOf(gear), up = true)!!, 0.0)
        assertNull("Descendre une charge inconnue ne fabrique pas 0 kg", LoadSteps.next(unknownPair, listOf(gear), up = false))
        assertNull("Un inventaire de zéros ne devient pas une charge", LoadSteps.next(unknownPair, listOf(gear.copy(values = listOf(0.0, 0.0))), up = true))
        assertNull("Une barre sans tare ne reçoit pas un poids inventé", LoadSteps.next(Load(LoadKind.BAR_TOTAL, null, "bar"), emptyList(), up = true))
        assertEquals(5.0, LoadSteps.next(Load(LoadKind.MACHINE, null, "cable"), emptyList(), up = true)!!, 0.0)
        assertEquals(20.0, LoadSteps.next(Load(LoadKind.BAR_TOTAL, null, "bar20", 20.0), emptyList(), up = true)!!, 0.0)
        val entered = SetDraft.seed(upper.steps[2].copy(load = unknownPair), 1, null).withLoad(12.5).build("entered", 0)
        assertEquals(12.5, entered!!.load.kg!!, 0.0)
        assertNotEquals(0.0, entered.load.kg)
        // Une saisie incomplète dit ce qui manque et ne fabrique rien.
        val draft = SetDraft.seed(upper.steps[2].copy(load = Load(LoadKind.BAR_TOTAL, null, "bar20", 20.0)), 1, null)
        assertEquals("Indique la charge réellement utilisée.", draft.blockerFr)
        assertNull(draft.build("x", 0))
        assertNotNull(draft.withLoad(50.0).build("x", 0))
    }

    @Test fun theHomeSaysWhatIsHappeningWhatComesAndWhatWasDone() {
        val now = java.time.Instant.ofEpochMilli(TrainingDemo.START).plusSeconds(3600)
        fun planned(p: com.programmesport.Plan, minutes: Int) = com.programmesport.experience.today.PlannedSession(p, minutes, "Modérée", "principale", listOf("Force"))
        val computing = TrainingHome.scene(TrainingHomeInputs(com.programmesport.experience.today.Trajectory.Computing, null, emptyList(), exercises, now, zone))
        assertTrue(computing.hero is TrainingHero.Computing)
        assertEquals("Aucune séance guidée cette semaine", computing.weekFr)
        // Une séance en cours se reprend depuis l'accueil.
        val live = Driver(upper)
        live.validate(); live.act(ActionKind.READY); live.validate()
        // Deux séances déjà faites : hier (terminée) et aujourd'hui (arrêtée).
        val yesterday = Driver(run).also { d -> d.session = d.session.copy(id = "y", started = TrainingDemo.START - 86_400_000L) }
        repeat(3) { yesterday.validate(); if (it < 2) yesterday.act(ActionKind.READY) }
        yesterday.act(ActionKind.FINISH)
        val today = Driver(upper).also { d -> d.session = d.session.copy(id = "t") }
        today.validate(); today.act(ActionKind.ABORT)
        val scene = TrainingHome.scene(TrainingHomeInputs(com.programmesport.experience.today.Trajectory.Ready(listOf(planned(upper, 45), planned(run, 32))),
            live.session, listOf(yesterday.session, today.session, live.session), exercises, now, zone))
        assertEquals("Séries 2/14", scene.live?.progressFr)
        assertEquals("en repos", scene.live?.momentFr)
        val next = scene.hero as TrainingHero.Next
        // La durée est celle de l'aperçu et de la partition (PlanDurations), pas la valeur transmise par la trajectoire.
        assertEquals("≈ ${com.programmesport.HumanDuration.minutes(PlanDurations.minutes(upper).toLong())} · modérée · 7 étapes · 14 séries", next.metaFr)
        assertTrue(PlanPreviews.of(upper, exercises).estimatedFr.startsWith(next.metaFr.substringBefore(" ·")))
        assertEquals("Sert : Force", next.goalsFr)
        assertEquals(listOf(TrajectoryItem(2, "demo-run", "Course facile (démonstration)", "≈ ${com.programmesport.HumanDuration.minutes(PlanDurations.minutes(run).toLong())} · modérée")), scene.trajectory)
        // Ce que le moteur dit du créneau (« Prévisionnelle ») : une piste, jamais un rendez-vous.
        val forecast = TrainingHome.scene(TrainingHomeInputs(com.programmesport.experience.today.Trajectory.Ready(listOf(planned(upper, 45),
            planned(run, 32).copy(stability = com.programmesport.experience.engines.SlotStability.FORECAST))), null, emptyList(), exercises, now, zone))
        assertEquals("≈ ${com.programmesport.HumanDuration.minutes(PlanDurations.minutes(run).toLong())} · modérée · piste, pas un rendez-vous", forecast.trajectory.single().metaFr)
        assertEquals(listOf("Aujourd'hui", "Hier"), scene.recent.map { it.dayFr })
        assertEquals(listOf("Partiellement réalisée", "Réalisée"), scene.recent.map { it.outcomeFr })
        assertEquals("3 séries faites sur 3", scene.recent[1].setsFr)
        assertEquals("1 séance guidée réalisée cette semaine · 1 partielle", scene.weekFr)
        assertFalse(scene.recent[0].complete)
        assertTrue(scene.recent[1].complete)
        // Sans séance proposable : on dit quoi faire, jamais une séance « en retard ».
        val empty = TrainingHome.scene(TrainingHomeInputs(com.programmesport.experience.today.Trajectory.Ready(emptyList()), null, emptyList(), exercises, now, zone))
        assertEquals("Choisir mes objectifs", (empty.hero as TrainingHero.Empty).actionFr)
    }

    @Test fun liveAdaptationIsOfferedOnlyWhereTheEditingEngineAcceptsIt() {
        val d = Driver(upper)
        var actions = d.scene().actions
        // Travail, gainage et mobilité se remplacent ; échauffement et retour au calme restent.
        assertEquals(setOf("m1", "m2", "m3", "c1"), actions.replaceable)
        assertEquals(setOf("m1", "m2", "m3", "c1"), actions.removable)
        assertTrue(actions.canAdd)
        assertTrue(actions.canReorder)
        // Une fois le retour au calme commencé, on n'ajoute ni ne remplace plus rien.
        val late = Driver(upper)
        late.session = late.session.copy(done = setOf("w1", "w2", "m1", "m2", "m3", "c1"), current = "cd", stage = com.programmesport.Stage.COOLDOWN)
        late.validate()
        actions = late.scene().actions
        assertTrue(actions.replaceable.isEmpty())
        assertFalse(actions.canAdd)
        // Une étape faite ne se remplace pas.
        d.validate(); d.act(ActionKind.READY); d.validate(); d.act(ActionKind.READY)
        repeat(3) { d.validate(); d.act(ActionKind.READY) }
        assertFalse("m1" in d.scene().actions.replaceable)
    }
}
