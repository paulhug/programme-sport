package com.programmesport

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P8-E. Revue du dimanche, lectures de semaine, mur des records, voix, contrats de guides.
 * Données synthétiques. Les temps sont imprimés, jamais imposés.
 */
class SelfModelETest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val sunday = at("2026-11-08", "10:00")

    @Test fun dimancheSynthetiqueRevuePropositionEtActions() {
        val before = weekJournal(easyPace = 390)
        val started = System.nanoTime()
        val chapter = SelfModel.sundayChapter(pack, before, sunday)
        val elapsed = (System.nanoTime() - started) / 1_000_000
        println("P8e sundayChapter ms=$elapsed activities=${chapter.facts.recordedActivities} sessions=${chapter.proposal.sessions.size}")
        chapter.proposal.sessions.forEach { session ->
            val loads = session.loads.joinToString(" | ") { load ->
                "${load.exerciseId}:${load.loadKind}:kg=${load.kilograms}:bw=${load.bodyweight}:reps=${load.reps}:pace=${load.paceLowSecondsPerKm}-${load.paceHighSecondsPerKm}:${load.paceSource}:origin=${load.loadOrigin}:guide=${load.guideStatus}/${load.guideAvailable}"
            }
            println("P8e plan ${session.planId} ${session.sport} ${session.estimatedMinutes}min $loads")
        }
        chapter.proposal.excluded.forEach { item ->
            println("P8e excluded ${item.planId} ${item.rules} ${item.steps.joinToString { "${it.exerciseId}:${it.rules}" }}")
        }
        println("P8e coherence ${chapter.loadCoherenceFr}")
        assertEquals(before, weekJournal(easyPace = 390))
        assertEquals(SelfModel.sundayReview(pack, before, sunday), chapter.review)
        assertTrue(chapter.openedOnSunday)
        assertFalse(chapter.backgroundWork)
        assertFalse(chapter.scheduled)
        assertFalse(chapter.persisted)
        assertFalse(chapter.writes)
        assertFalse(chapter.simulatorCalled)
        assertTrue(chapter.cadenceFr.contains("arrière-plan"))
        assertEquals("2026-11-02", chapter.facts.civilFrom)
        assertEquals("2026-11-09", chapter.facts.civilUntilExclusive)
        assertTrue(chapter.facts.unfilledIsNotInactivity)
        assertTrue(chapter.facts.proseFr.contains("n'est pas une inactivité"))
        assertTrue(chapter.facts.recordedActivities >= 4)
        assertNotNull(chapter.facts.knownDurationSeconds)
        assertTrue(chapter.facts.durationMissing!! > 0)
        assertTrue(chapter.facts.knownDurationSeconds!! > 0)
        assertTrue(chapter.facts.families.any { it.eventId == "strength" })
        assertTrue(chapter.facts.families.any { it.eventId == "run" })
        assertTrue(chapter.facts.exercises.any { it.eventId == "back_squat" })
        assertTrue(chapter.facts.missing.any { it.startsWith("PACE_NOT_COMPUTABLE") })
        assertTrue(chapter.facts.missed.any { it.id == "prevue" && !it.motiveSupposed })
        assertTrue(chapter.facts.missed.any { it.id == "judo" && it.kind == "ENGAGEMENT" && !it.motiveSupposed })
        assertTrue(chapter.facts.restrictions.any { it.id == "genou" && !it.health && it.nature == EpistemicNature.DECLARATION })
        assertTrue(chapter.facts.recordsInWeek.none { it.status == RecordStatus.BEATEN && it.previousSourceId == null })
        val squatProgress = chapter.withheldByRestriction.filter {
            it.kind == LearnedKind.PROVED_PROGRESSION && it.subject.startsWith("exercise:back_squat|")
        }
        assertTrue(squatProgress.any { it.withheldRules == listOf("no_deep_squat") && it.certaintyFr == "étayée" })
        assertTrue(chapter.learned.none { it.subject.startsWith("exercise:back_squat|") && it.kind == LearnedKind.PROVED_PROGRESSION })
        assertTrue((chapter.learned + chapter.withheldByRestriction).all { it.certaintyFr.none(Char::isDigit) })
        assertEquals("2026-11-09", chapter.proposal.civilFrom)
        assertEquals("2026-11-16", chapter.proposal.civilUntilExclusive)
        assertFalse(chapter.proposal.writes)
        assertTrue(chapter.proposal.goals.any { it.eventId == "jambes" })
        assertTrue(chapter.proposal.goals.any { it.eventId == "course" })
        assertTrue(chapter.proposal.availability.any { it.eventId == "2026-11-09" && it.amount == 45.0 })
        assertTrue(chapter.proposal.availability.none { it.eventId == "2026-11-10" })
        assertTrue(chapter.proposal.club.any { it.engagementId == "judo" && !it.countedAsPerformed && it.civil == "2026-11-11" })
        assertPacesComeFromTheEngine(before, chapter)
        assertTrue(chapter.proposal.sessions.flatMap { it.loads }.none { RestrictionGate.isDeepSquat(it.exerciseId) })
        assertTrue(chapter.proposal.excluded.any { it.rules == listOf("no_deep_squat") && it.steps.any { step -> step.exerciseId == "squat" && step.bodyweight && step.kilograms == null && step.loadOrigin == "COACH_STEP" } })
        assertTrue(chapter.proposal.excluded.all { it.whyFr.contains("no_deep_squat") })
        assertTrue(chapter.proposal.sessions.flatMap { it.loads }.none { it.kilograms == 70.0 })
        assertTrue(chapter.proposal.sessions.flatMap { it.loads }.all { it.loadOrigin == "COACH_STEP" })
        val burpeeDose = chapter.proposal.sessions.flatMap { it.loads }.filter { it.exerciseId == "burpee" }
        assertTrue(burpeeDose.isNotEmpty())
        assertTrue(burpeeDose.all { it.reps == 10 && it.bodyweight && it.kilograms == null && !it.guideAvailable && it.guideStatus == "RESERVED" })
        assertTrue(burpeeDose.all { it.guideWhyFr.contains("non disponible") && it.guideWhyFr.contains("réservé") })
        assertTrue(chapter.loadCoherenceFr.contains("origine PLANNED_TARGET"))
        assertTrue(chapter.loadCoherenceFr.contains("origine COACH_STEP"))
        assertTrue(chapter.loadCoherenceFr.contains("70 kg"))
        assertTrue(chapter.loadCoherenceFr.contains("poids du corps"))
        assertTrue(chapter.loadCoherenceFr.contains("n'est recopiée"))
        val planned = chapter.tomorrow.loads.single()
        assertEquals("back_squat", planned.exerciseId)
        assertEquals(70.0, planned.kilograms)
        assertEquals("PLANNED_TARGET", planned.origin)
        assertEquals(listOf("no_deep_squat"), planned.incompatibleRules)
        assertFalse(chapter.tomorrow.compatible)
        assertFalse(chapter.tomorrow.invented)
        assertEquals(5, chapter.intents.size)
        assertTrue(chapter.intents.all { !it.executes && it.authority == "Codex-P4" })
        assertEquals(
            listOf("accept_week", "refuse_week", "compare_hypotheses", "modify_constraint", "restore_previous_week"),
            chapter.intents.map { it.capability },
        )
        assertTrue(chapter.week.readings.none { it.proseFr.contains("discipline", ignoreCase = true) })
        assertTrue(chapter.week.readings.any { it.kind == WeekReadingKind.AFTER_SESSION })
        assertTrue(chapter.week.readings.any { it.kind == WeekReadingKind.MISSED_SESSION && it.subject == "prevue" })
        assertTrue(chapter.week.readings.any { it.kind == WeekReadingKind.BEFORE_WEEK && !it.simulatorCalled && !it.adoption })
        assertFalse(chapter.week.adoption)
        assertFalse(chapter.week.executes)
        val other = SundayChapter.examineOther(pack, before, sunday, listOf(UnchangedHypothesis("une")), 7)
        assertFalse(other.reading.simulatorCalled)
        assertFalse(other.adoption)
        assertFalse(other.executes)
        assertNull(other.comparison)
        assertEquals(before, weekJournal(easyPace = 390))
    }

    @Test fun semaineVideNestPasInactiveEtChangementDHeure() {
        val empty = SelfJournal(Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings(timeZoneId = "Europe/Paris")))
        val chapter = SelfModel.sundayChapter(pack, empty, sunday)
        assertEquals(0, chapter.facts.recordedActivities)
        assertNull(chapter.facts.knownDurationSeconds)
        assertTrue(chapter.facts.missing.contains("WEEK_UNFILLED"))
        assertTrue(chapter.facts.proseFr.contains("Aucune activité enregistrée"))
        assertTrue(chapter.facts.proseFr.contains("n'est pas une inactivité"))
        assertFalse(chapter.proposal.writes)
        if (chapter.proposal.sessions.isEmpty()) assertNotNull(chapter.proposal.emptyReasonFr)
        assertTrue(chapter.proposal.sessions.flatMap { it.loads }.filter { it.bodyweight }.all { it.kilograms == null })
        val autumn = SelfModel.sundayReview(pack, empty, at("2026-10-25", "10:00"))
        assertEquals(7L * 86_400_000L + 3_600_000L, autumn.periodUntil - autumn.periodFrom)
        val spring = SelfModel.sundayReview(pack, empty, at("2026-03-29", "10:00"))
        assertEquals(7L * 86_400_000L - 3_600_000L, spring.periodUntil - spring.periodFrom)
    }

    @Test fun allureAbsenteNestPasRemplacee() {
        val journal = weekJournal(easyPace = null)
        val chapter = SelfModel.sundayChapter(pack, journal, sunday)
        assertNotNull(chapter.proposal.paceNoticeFr)
        assertTrue(chapter.proposal.paceNoticeFr!!.contains("insuffisantes") || chapter.proposal.paceNoticeFr!!.contains("absente"))
        chapter.proposal.sessions.flatMap { it.loads }.filter { it.exerciseId == "run" || it.paceSource != PrescribedPace.NOT_A_RUN }.forEach { load ->
            assertTrue(load.paceSource == PrescribedPace.STEP || load.paceSource == PrescribedPace.INSUFFICIENT)
            if (load.paceSource == PrescribedPace.INSUFFICIENT) {
                assertNull(load.paceLowSecondsPerKm)
                assertNull(load.paceHighSecondsPerKm)
            }
        }
        assertTrue(chapter.proposal.figures.filter { it.code.startsWith("pace_") }.all { it.amount == null || it.amount != 600.0 || paceIsOnAStep(journal, it) })
    }

    @Test fun restrictionEcarteLaCourseEtDeuxTrajectoiresNeSontPasAdoptees() {
        val journal = weekJournal(easyPace = 390).let { base ->
            base.copy(input = base.input.copy(pain = listOf(Pain("genou", "genou", "droit", 3, at("2026-11-01", "08:00"), "course", setOf("no_run")))))
        }
        val before = journal
        val chapter = SelfModel.sundayChapter(pack, journal, sunday)
        assertTrue(chapter.proposal.sessions.none { session -> session.loads.any { it.exerciseId == "run" } })
        assertTrue(chapter.proposal.excluded.all { "no_run" in it.rules } || chapter.proposal.sessions.none { it.sport == "run" })
        assertTrue(chapter.week.readings.any { it.kind == WeekReadingKind.ACTIVE_RESTRICTION })
        assertTrue(chapter.withheldByRestriction.all { it.findingId.contains("run") || it.proseFr.isNotBlank() })
        val comparison = SundayChapter.examineOther(
            pack, journal, sunday,
            listOf(UnchangedHypothesis("a"), UnchangedHypothesis("b")),
            7,
        )
        assertTrue(comparison.reading.simulatorCalled)
        assertFalse(comparison.adoption)
        assertFalse(comparison.executes)
        assertFalse(comparison.comparison!!.executes)
        assertEquals(before, journal)
    }

    @Test fun murDesRecordsCorpsEtDemain() {
        val journal = weekJournal(easyPace = 390)
        val wall = SelfModel.recordsWall(pack, journal, sunday)
        val squat = wall.rows.filter { it.exerciseOrDiscipline == "back_squat" && it.protocol.contains("BAR_TOTAL") && it.validation == "ADMITTED" }
        assertEquals(RecordStatus.FIRST_MARK, squat.minBy { it.at }.status)
        assertTrue(squat.any { it.status == RecordStatus.BEATEN && it.previousSourceId != null && it.previousValue != null })
        assertEquals(1, squat.count { it.value == 60.0 && it.at == at("2026-10-05", "18:10") })
        assertTrue(wall.rows.any { it.protocol.contains("MACHINE") && it.protocol.contains("back_squat") })
        assertTrue(squat.none { it.protocol.contains("MACHINE") })
        assertTrue(wall.rows.any { it.kind == "RUN" && it.status == RecordStatus.NOT_COMPARABLE && it.value == null })
        val years = SelfModel.bodyYears(pack, journal, sunday)
        assertFalse(years.digitalBodyOnBase)
        assertFalse(years.interpolated)
        assertEquals(listOf("2026-09", "2026-11"), years.months.map { it.yearMonth })
        assertTrue(years.months.all { it.sources.isNotEmpty() })
        assertTrue(years.months.none { it.figures.any { figure -> figure.code == "weight" } })
        val tomorrow = SelfModel.tomorrowPreview(pack, journal, sunday)
        assertFalse(tomorrow.empty)
        assertFalse(tomorrow.invented)
        assertEquals("PLANNED_ACTIVITY", tomorrow.kind)
        assertEquals("demain", tomorrow.id)
        assertEquals(2_400L, tomorrow.durationSeconds)
        assertTrue(tomorrow.equipment.contains("bar20"))
        assertTrue(tomorrow.instructions.any { it.contains("Barre sur le dos") })
        val plannedLoad = tomorrow.loads.single()
        assertEquals(70.0, plannedLoad.kilograms)
        assertEquals("BAR_TOTAL", plannedLoad.loadKind)
        assertEquals("PLANNED_TARGET", plannedLoad.origin)
        assertTrue(plannedLoad.originFr.contains("planifiée"))
        assertEquals(listOf("no_deep_squat"), plannedLoad.incompatibleRules)
        assertFalse(tomorrow.compatible)
        assertTrue(tomorrow.whyFr.contains("PLANNED_TARGET") || plannedLoad.origin == "PLANNED_TARGET")
        val slots = SelfModel.digitalBodyPeriods(pack, journal, sunday)
        assertEquals(listOf("2026-09", "2026-11"), slots.map { it.yearMonth })
        assertEquals(years.months.map { it.sceneKey }, slots.map { it.sceneKey })
        assertEquals("2026-09-01", slots.first().fromInclusive)
        assertEquals("2026-10-01", slots.first().untilExclusive)
        assertTrue(slots.first().fromIncluded)
        assertFalse(slots.first().untilIncluded)
        assertFalse(slots.any { it.matchesBodySpanMonth })
        assertEquals(DigitalBodyPeriods.BODY_SPAN_MONTH_DAYS, slots.first().bodySpanMonthDays)
        assertTrue(slots.all { it.sourceCount > 0 && !it.interpolated && it.spanCode == "CIVIL_MONTH" })
        assertTrue(slots.none { it.yearMonth == "2026-10" })
        val none = SelfModel.tomorrowPreview(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings(timeZoneId = "Europe/Paris"))), sunday)
        assertTrue(none.empty)
        assertFalse(none.invented)
        assertNull(none.label)
    }

    @Test fun voixHuitASoixante() {
        val classic = LoadUtteranceParser.parse("8 à 60", "back_squat")
        assertEquals(8, classic.reps)
        assertEquals(60.0, classic.load)
        assertEquals("kg", classic.unit)
        assertEquals(60.0, classic.kilograms)
        assertEquals("back_squat", classic.exerciseId)
        assertTrue(classic.ambiguities.contains("DEFAULT_UNIT_KG"))
        assertTrue(classic.confirmationRequired)
        assertFalse(classic.writes)
        assertFalse(classic.networked)
        val reversed = LoadUtteranceParser.parse("60 à 8", "back_squat")
        assertEquals(8, reversed.reps)
        assertEquals(60.0, reversed.load)
        assertTrue(reversed.ambiguities.contains("ORDER_REVERSED"))
        val pounds = LoadUtteranceParser.parse("8 à 60 livres", "back_squat")
        assertEquals("lb", pounds.unit)
        assertEquals(60.0, pounds.load)
        assertEquals(60.0 * LoadUnits.POUND_TO_KILOGRAM, pounds.kilograms)
        assertEquals(LoadUnits.POUND_TO_KILOGRAM, pounds.figures.first { it.code == "pound_to_kilogram" }.amount)
        assertTrue(pounds.ambiguities.contains("UNIT_LB"))
        assertTrue(pounds.ambiguities.contains("CONVERTED_FROM_LB"))
        assertTrue(pounds.figures.none { it.eventId == "NOT_CONVERTED" })
        val factor = LoadUnits.POUND_TO_KILOGRAM
        assertEquals(0.45359237, factor, 0.0)
        val declared = JournalNovelties.declaredRecords(
            listOf(
                DeclaredMark("back_squat", "BAR_TOTAL", 5, false, 60.0, "lb", at("2026-10-01", "18:00"), "lb60"),
                DeclaredMark("back_squat", "BAR_TOTAL", 5, false, 65.0, "lb", at("2026-10-08", "18:00"), "lb65"),
                DeclaredMark("back_squat", "BAR_TOTAL", 5, false, 60.0, "kg", at("2026-10-08", "18:10"), "kg60"),
            ),
            "Europe/Paris",
        )
        val lb60 = declared.rows.first { it.sourceId == "lb60" }
        val lb65 = declared.rows.first { it.sourceId == "lb65" }
        val kg60 = declared.rows.first { it.sourceId == "kg60" }
        assertEquals("lb", lb60.unit)
        assertEquals("lb", lb60.originalUnit)
        assertEquals(60.0, lb60.value)
        assertEquals(60.0 * factor, lb60.convertedKilograms)
        assertEquals(factor, lb60.conversionFactor)
        assertEquals(RecordStatus.FIRST_MARK, lb60.status)
        assertEquals(RecordStatus.BEATEN, lb65.status)
        assertEquals(60.0, lb65.previousValue)
        assertTrue(lb60.protocol != kg60.protocol)
        assertTrue(lb60.protocol.contains("unit:lb"))
        assertTrue(kg60.protocol.contains("unit:kg"))
        val refused = JournalNovelties.compareWithoutConversion(lb65, kg60)
        assertEquals(RecordStatus.NOT_COMPARABLE, refused.status)
        assertNull(refused.higherSourceId)
        assertNull(refused.leftKilograms)
        val converted = JournalNovelties.compareInKilograms(lb65, kg60)
        assertEquals("kg60", converted.higherSourceId)
        assertTrue(converted.factorApplied)
        assertTrue(converted.leftKilograms!! < converted.rightKilograms!!)
        assertEquals(65.0 * factor, converted.leftKilograms!!, 0.0)
        assertEquals(60.0, converted.rightKilograms!!, 0.0)
        val body = LoadUtteranceParser.parse("12 au poids du corps", "pushup")
        assertEquals(12, body.reps)
        assertNull(body.load)
        assertEquals("bodyweight", body.unit)
        val half = LoadUtteranceParser.parse("62 et demi", "back_squat")
        assertEquals(62.5, half.load)
        assertTrue(half.ambiguities.contains("REPS_ABSENT"))
        val words = LoadUtteranceParser.parse("huit à soixante", "back_squat")
        assertEquals(8, words.reps)
        assertEquals(60.0, words.load)
        val sixtyTwo = LoadUtteranceParser.parse("soixante-deux kilos", null)
        assertEquals(62.0, sixtyTwo.load)
        assertEquals("kg", sixtyTwo.unit)
        assertNull(sixtyTwo.exerciseId)
        assertTrue(sixtyTwo.ambiguities.contains("NO_CURRENT_EXERCISE"))
        assertTrue(sixtyTwo.confirmationRequired)
    }

    @Test fun guidesReservesEtProposes() {
        val reception = PedagogyContracts.reception()
        assertEquals(PedagogyContracts.SOURCE_COMMIT, reception.sourceCommit)
        assertFalse(reception.reimported)
        assertTrue(reception.readOnly)
        val burpee = PedagogyContracts.forExercise("burpee")!!
        assertEquals(PedagogyStatus.RESERVED, burpee.status)
        assertFalse(burpee.guideAvailable)
        assertTrue(burpee.availabilityFr.contains("non disponible"))
        assertTrue(burpee.availabilityFr.contains("réservé"))
        assertTrue(burpee.availabilityFr.contains("dose"))
        assertTrue(burpee.geometricDefect)
        assertEquals(PedagogyLoad.BODYWEIGHT, burpee.load)
        assertFalse(PedagogyContracts.forExercise("bulgarian_split")!!.guideAvailable)
        assertFalse(PedagogyContracts.forExercise("box_jump")!!.guideAvailable)
        assertFalse(PedagogyContracts.forExercise("farmer")!!.guideAvailable)
        assertTrue(PedagogyContracts.offer("farmer", admittedGuides=setOf("farmer")).guideAvailable)
        val blockedGuide = PedagogyContracts.offer("back_squat", listOf("no_deep_squat"))
        assertFalse(blockedGuide.guideAvailable)
        assertEquals(listOf("no_deep_squat"), blockedGuide.incompatibleRules)
        assertTrue(blockedGuide.whyFr.contains("Aucune substitution"))
        assertTrue(burpee.phases.any { it.id == "ph-plank" })
        val farmer = PedagogyContracts.forExercise("farmer")!!
        assertEquals(PedagogyStatus.ADMISSION_PROPOSED, farmer.status)
        assertFalse(farmer.geometricDefect)
        assertEquals(PedagogyLoad.KILOGRAMS_PER_HAND, farmer.load)
        assertEquals("L-CL-47", farmer.lot)
        assertTrue(reception.deferred.none { it.exerciseId == "burpee" })
        val bound = PedagogyContracts.bind(pack)
        assertTrue(bound.first { it.contract.exerciseId == "back_squat" }.inPack)
        assertTrue(bound.first { it.contract.exerciseId == "farmer" }.inPack)
    }

    private fun assertPacesComeFromTheEngine(journal: SelfJournal, chapter: SundayChapterReport) {
        val easy = journal.input.settings.easyPace
        chapter.proposal.sessions.forEach { session ->
            session.loads.forEach { load ->
                when (load.paceSource) {
                    PrescribedPace.NOT_A_RUN -> {
                        assertNull(load.paceLowSecondsPerKm)
                        assertNull(load.paceHighSecondsPerKm)
                    }
                    PrescribedPace.INSUFFICIENT -> {
                        assertNull(load.paceLowSecondsPerKm)
                        assertNull(load.paceHighSecondsPerKm)
                    }
                    PrescribedPace.DECLARED_EASY_PACE -> {
                        assertEquals(easy, load.paceLowSecondsPerKm)
                        assertNull(load.paceHighSecondsPerKm)
                    }
                    PrescribedPace.STEP -> assertTrue(load.paceLowSecondsPerKm != null || load.paceHighSecondsPerKm != null)
                }
                if (load.bodyweight) assertNull(load.kilograms)
            }
        }
        if (easy != null) {
            val run = chapter.proposal.sessions.flatMap { it.loads }.filter { it.exerciseId == "run" && it.paceSource == PrescribedPace.STEP }
            if (run.isNotEmpty()) assertTrue(run.all { it.paceLowSecondsPerKm != null })
        }
    }

    private fun paceIsOnAStep(journal: SelfJournal, figure: UsedValue): Boolean = false

    private fun weekJournal(easyPace: Int?): SelfJournal {
        val activities = listOf(
            squat("s1", "2026-10-05", 60.0),
            squat("s1b", "2026-10-05", 60.0, duplicate = true),
            squat("s2", "2026-10-19", 62.5),
            squat("s3", "2026-11-02", 65.0),
            squat("s4", "2026-11-06", 67.5),
            machine("m1", "2026-11-03", 80.0),
            run("r1", "2026-10-21", 5_000.0, 1_900),
            run("r2", "2026-11-04", 5_000.0, 1_800),
            run("r3", "2026-11-07", null, null),
            Activity(
                id = "prevue", sport = "run", at = at("2026-11-05", "07:00"), zone = "Europe/Paris", duration = 1_800,
                sources = manual("prevue"), state = ActivityState.PLANNED,
            ),
            Activity(
                id = "demain", sport = "strength", at = at("2026-11-09", "18:00"), zone = "Europe/Paris", duration = 2_400,
                sources = manual("demain"), state = ActivityState.PLANNED,
                targets = listOf(Step("demain-main", "back_squat", Block.MAIN, 5, reps = 5, load = Load(LoadKind.BAR_TOTAL, 70.0, "bar20", 20.0), rest = 180, instruction = "Barre sur le dos.", purpose = "Force.")),
            ),
        )
        val pain = listOf(Pain("genou", "genou", "droit", 2, at("2026-09-12", "08:00"), "squat", setOf("no_deep_squat")))
        val secret = Observation("poids", "weight", 81.25, "kg", at("2026-11-03", "07:00"), "Europe/Paris", Source(Origin.MEASURED, "synth", null, at("2026-11-03", "07:00"), SourceDataDomain.HEALTH))
        val waist = Observation("tour", "waist", 80.0, "cm", at("2026-11-03", "07:30"), "Europe/Paris", Source(Origin.MANUAL, "synthétique", "tour", 0, SourceDataDomain.USER_FILE))
        return SelfJournal(
            Input(
                activities,
                listOf(goal("jambes", "legs"), goal("course", "run")),
                pain,
                listOf(Equipment("bar20", "Barre", LoadKind.BAR_TOTAL, listOf(60.0, 62.5, 65.0, 67.5, 70.0), tare = 20.0, confirmed = true)),
                Settings(timeZoneId = "Europe/Paris", easyPace = easyPace, coachMaxMinutes = 75, weeklyMinutes = mapOf(1 to 45, 3 to 60)),
            ),
            observations = listOf(secret, waist),
            engagements = listOf(
                SportEngagement("judo", "Judo club", "judo", SportEngagement.Recurrence.RECURRENT, dayIso = 3, startMinute = 19 * 60, minutes = 90, zoneId = "Europe/Paris"),
            ),
        )
    }

    private fun goal(id: String, quality: String) =
        Goal(id, "Objectif $id", quality, quality, null, "qualité", 1.0, sunday + 40L * 86_400_000L, GoalStatus.ACTIVE, sunday, sunday)

    private fun manual(id: String) = listOf(Source(Origin.MANUAL, "synthétique", id, 0, SourceDataDomain.USER_FILE))

    private fun squat(id: String, date: String, kg: Double, duplicate: Boolean = false) = Activity(
        id = id, sport = "strength", at = at(date, "18:00"), zone = "Europe/Paris", duration = if (duplicate) null else 3_600, sources = manual(id),
        sets = listOf(
            SetResult("set-$id", "st", "back_squat", Block.MAIN, 1, at(date, "18:10"), Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 5, techniqueOk = true),
            SetResult("set-$id-copy", "st", "back_squat", Block.MAIN, 2, at(date, "18:10"), Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 5, techniqueOk = true),
        ),
    )

    private fun machine(id: String, date: String, kg: Double) = Activity(
        id = id, sport = "strength", at = at(date, "12:00"), zone = "Europe/Paris", duration = 1_800, sources = manual(id),
        sets = listOf(SetResult("set-$id", "st", "back_squat", Block.MAIN, 1, at(date, "12:10"), Load(LoadKind.MACHINE, kg), reps = 8, techniqueOk = true)),
    )

    private fun run(id: String, date: String, distance: Double?, duration: Long?) = Activity(
        id = id, sport = "run", at = at(date, "07:30"), zone = "Europe/Paris", duration = duration, distanceM = distance, sources = manual(id),
    )

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()
}
