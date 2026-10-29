# M6 — segments nommés inspectés

Empreinte body_sha256 selon le contrat C0/C1 existant : segment depuis @Test jusqu’au @Test suivant (ou fin du fichier). Il peut inclure des helpers ; file_sha256 fixe aussi le contexte. Aucun segment ne devient une admission dans technical_qualifications.

## RunningProgramsTest.EveryRunningGoalGetsSpecificWorkOnlyFromItsOwnStandardizedResult

`engine-core/src/test/kotlin/com/programmesport/RunningProgramsTest.kt` · SHA-256 `1b18388999898c633c4b8856960dc1abaa13061dfe1398a8d4f34f8345b0d83f`

```kotlin
@Test fun EveryRunningGoalGetsSpecificWorkOnlyFromItsOwnStandardizedResult() {
        val protocols=RunningGoals.protocols(pack)
        assertEquals(8,protocols.size)
        for(p in protocols) {
            val value=when(p.guided!!.mode){BenchmarkMode.RUN_TIME->1800.0;BenchmarkMode.RUN_DISTANCE->2500.0;BenchmarkMode.SHUTTLE->100.0;else->error("mode")}
            val r=result(p,value)
            val report=RunningPrograms.build(pack,input(goal(p,1.0)),listOf(r),now)
            val specific=report.plans.single{it.id.startsWith("custom-running-specific")}
            val main=specific.steps.single{it.block==Block.MAIN}
            assertTrue(p.id,main.hard);assertNotNull(main.paceLow);assertEquals(r,report.reference)
            assertTrue(Validator(pack).errors(specific,pack.equipment).isEmpty())
            val changedTarget=RunningPrograms.build(pack,input(goal(p,99999.0)),listOf(r),now).plans.single{it.id==specific.id}
            assertEquals(main,changedTarget.steps.single{it.block==Block.MAIN})
            assertTrue(RunningPrograms.build(pack,input(goal(p)),listOf(r.copy(context="free")),now).plans.none{it.id.startsWith("custom-running-specific")})
        }
    }
```

## RunningProgramsTest.DistancesHaveDistinctDosesAndLucLegerUsesMeasuredFortyMetreRepeatsWithoutAFalseScore

`engine-core/src/test/kotlin/com/programmesport/RunningProgramsTest.kt` · SHA-256 `c9bca3efaf74a093d5b76a1cfa40a0a5fd60ccb2cef40146d0a6629980edfb72`

```kotlin
@Test fun DistancesHaveDistinctDosesAndLucLegerUsesMeasuredFortyMetreRepeatsWithoutAFalseScore() {
        fun main(id:String,value:Double)=RunningPrograms.build(pack,input(goal(protocol(id))),listOf(result(protocol(id),value)),now).plans.single{it.id.startsWith("custom-running-specific")}.steps.single{it.block==Block.MAIN}
        assertEquals(6,main("run_5k",1200.0).sets);assertEquals(120,main("run_5k",1200.0).seconds)
        assertEquals(5,main("run_21k",7200.0).sets);assertEquals(180,main("run_21k",7200.0).seconds)
        assertEquals(4,main("run_42k",14400.0).sets);assertEquals(300,main("run_42k",14400.0).seconds)
        val ll=main("leger_20m",100.0);assertEquals(6,ll.sets);assertEquals(40.0,ll.distanceM!!,0.0);assertNull(ll.seconds)
    }
```

## RunSessionsOnDemandTest.tempo and short intervals are genuinely different with a valid reference

`engine-core/src/test/kotlin/com/programmesport/RunSessionsOnDemandTest.kt` · SHA-256 `42d4052d4749cbaec5a4840c0e154626760915caadbf8f9add1b2a437478d55d`

```kotlin
@Test
    fun `tempo and short intervals are genuinely different with a valid reference`() {
        val tests = listOf(legerTest())
        val tempo = SessionOnDemand.propose(pack, input(), now, request(RunSessionsOnDemand.Kind.TEMPO, 45), tests)
        val intervals = SessionOnDemand.propose(pack, input(), now, request(RunSessionsOnDemand.Kind.SHORT_INTERVALS, 45), tests)
        assertTrue(tempo.blockers.joinToString(" | "), tempo.blockers.isEmpty())
        assertTrue(intervals.blockers.joinToString(" | "), intervals.blockers.isEmpty())
        val tempoMain = mainStep(tempo)
        val intervalMain = mainStep(intervals)
        // Structure réellement différente : continu vs 8 × 45 s.
        assertEquals(1, tempoMain.sets)
        assertEquals(20 * 60, tempoMain.seconds!!)
        assertEquals(8, intervalMain.sets)
        assertEquals(45, intervalMain.seconds!!)
        assertEquals(75, intervalMain.rest)
        // Allures DISTINCTES : tempo en zone TEMPO, fractionné en zone VMA (plus rapide).
        assertTrue(
            "tempo plus lent que VMA attendu : ${tempoMain.paceLow} vs ${intervalMain.paceLow}",
            tempoMain.paceLow!! > intervalMain.paceLow!!,
        )
        // Les deux portent des allures chiffrées sourcées.
        assertTrue(tempo.notices.any { it.contains("Luc Léger") })
        assertTrue(intervals.notices.any { it.contains("Luc Léger") })
    }

    // 3. Fractionné sans référence : refus explicatif avec la voie de calibration.
```

## RunSessionsOnDemandTest.intervals without reference are refused with the real calibration path

`engine-core/src/test/kotlin/com/programmesport/RunSessionsOnDemandTest.kt` · SHA-256 `5d35f1e817221440a0c0680a428b69914e22bf2612c247fe47f2502923a4241b`

```kotlin
@Test
    fun `intervals without reference are refused with the real calibration path`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(RunSessionsOnDemand.Kind.SHORT_INTERVALS, 40))
        assertNull(p.plan)
        assertTrue(
            "refus VMA attendu : ${p.blockers}",
            p.blockers.any { it.contains("test") && (it.contains("Léger") || it.contains("Cooper")) },
        )
        assertTrue(p.blockers.any { it.contains("Voie réellement disponible") })
        // Aucune boucle : la course facile reste explicitement mentionnée comme disponible.
        assertTrue(p.blockers.any { it.contains("course facile reste disponible") })
    }

    // 4. Sortie longue compatible avec le niveau démontré — pas de 70 min rigides.
```

## RunSessionsOnDemandTest.typed run session writes nothing and creates no goal nor performance

`engine-core/src/test/kotlin/com/programmesport/RunSessionsOnDemandTest.kt` · SHA-256 `890335fcc56639358865da7bc3b18a20034b64842e2bcf78cf6621ddf55309f2`

```kotlin
@Test
    fun `typed run session writes nothing and creates no goal nor performance`() {
        val i = input()
        val before = i.goals.map { it.id }
        val p = SessionOnDemand.propose(
            pack, i, now, request(RunSessionsOnDemand.Kind.TEMPO, 45), listOf(legerTest()),
        )
        assertTrue(p.blockers.isEmpty())
        assertEquals(before, i.goals.map { it.id })
        assertEquals(0, i.activities.size)
        assertEquals(0, i.decisions.size)
        assertEquals(0, i.sessions.size)
        // La proposition ne prétend aucune performance réalisée.
        assertTrue(p.plan!!.reasons.none { it.endsWith("?") })
    }

    // 8. Seuil et VMA : types distincts, fenêtres sourcées distinctes.
```

## SportConsolidationTest.gripDoseComesFromAValidTestAndRejectsAMismatchedAttempt

`engine-core/src/test/kotlin/com/programmesport/SportConsolidationTest.kt` · SHA-256 `31630c0332872056c504c314129074c7ab56debbc9b82a261786209f036fdd07`

```kotlin
@Test fun gripDoseComesFromAValidTestAndRejectsAMismatchedAttempt() {
        val goal = Goal("gg", "Préhension", "grip", "hang_max", 75.0, "secondes", 1.0, null, GoalStatus.ACTIVE, now, now)
        val equipment = pack.equipment.map { it.copy(confirmed = true) }
        val input = Input(emptyList(), listOf(goal), emptyList(), equipment, Settings(easyPace = 420))
        val version = pack.tests.first { it.id == "hang_max" }.version
        val valid = TestResult(
            "tg", "hang_max", 44.0, now - day, true, true,
            context = "standardized", version = version, seconds = 44.0, attempt = null,
        )
        val served = GripPrograms.build(pack, input, listOf(valid), now)
        assertNotNull(served.plan)
        assertEquals(22, served.plan!!.steps.first { it.exercise == "dead_hang" }.seconds)
        val mismatched = valid.copy(id = "tg2", attempt = "autre")
        val refused = GripPrograms.build(pack, input, listOf(mismatched), now)
        assertNull(refused.plan)
        val trajectory = Coach.build(pack, input, listOf(valid), now)
        assertTrue(trajectory.sessions.any { s -> s.goals.any { it.id == "gg" } })
    }
```

## M6ExistingSolversEvidenceTest.gripUsesLatestEligibleProtocolAndRefusesStaleOrWrongProtocolWithoutChangingInput

`engine-core/src/test/kotlin/com/programmesport/M6ExistingSolversEvidenceTest.kt` · SHA-256 `6cf19e91d952cf72142176156e6b774838b27c9373189bf97aa31936d8ed5348`

```kotlin
@Test fun gripUsesLatestEligibleProtocolAndRefusesStaleOrWrongProtocolWithoutChangingInput() {
        val g = Goal("m6-grip", "SYNTHETIC hang", "grip", "hang_max", 90.0, "s", 1.0,
            null, GoalStatus.ACTIVE, now, now)
        val i = input().copy(goals = listOf(g))
        val protocol = pack.tests.single { it.id == "hang_max" }
        val ref = TestResult("m6-hang", protocol.id, 44.0, now - 86_400_000L, true, true,
            context = "standardized", version = protocol.version, seconds = 44.0)
        val older = ref.copy(id = "m6-older", value = 88.0, seconds = 88.0, at = now - 2 * 86_400_000L)
        val newerInvalid = ref.copy(id = "m6-invalid", protocol = "run_5k", at = now - 1000L)
        val served = GripPrograms.build(pack, i, listOf(older, ref, newerInvalid), now)
        assertNotNull(served.plan)
        val hang = served.plan!!.steps.single { it.exercise == "dead_hang" }
        assertEquals(22, hang.seconds); assertEquals(LoadKind.BODYWEIGHT, hang.load.kind)
        assertNull(hang.load.kg)
        for (bad in listOf(ref.copy(at = now - 28L * 86_400_000L), ref.copy(protocol = "run_5k"))) {
            val refused = GripPrograms.build(pack, i, listOf(bad), now)
            assertNull(refused.plan); assertTrue(refused.blockers.isNotEmpty())
        }
        assertEquals(listOf(g), i.goals); assertTrue(i.activities.isEmpty())
    }
}
```

## HyroxProgramsTest.seance hybride valide - alternance course et stations, allures explicites, blocs completes

`engine-core/src/test/kotlin/com/programmesport/HyroxProgramsTest.kt` · SHA-256 `45445faf1c40b0792b19e0e0ae8df740e36e6ca1b21e29e716939c9dce549245`

```kotlin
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
```

## HyroxProgramsTest.red flag ou restriction de course - blocage, aucune seance dangereuse

`engine-core/src/test/kotlin/com/programmesport/HyroxProgramsTest.kt` · SHA-256 `da63c9645ec60396d7d2d7ecf33c1abcf42f18d7c0ea26dbf517b409465936a2`

```kotlin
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
```

## SportReceptionLoopTest.etape10 - triathlon phases et transitions coherentes avec le journal

`engine-core/src/test/kotlin/com/programmesport/SportReceptionLoopTest.kt` · SHA-256 `366ced9e8b25549f6a40d6cd32c55cd2f61359d4661535fd419d3081fc5b5d6d`

```kotlin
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
```

## M6ExistingSolversEvidenceTest.triathlonBuildIsNonVacuousOrderedAndDoesNotInventTransitionTimes

`engine-core/src/test/kotlin/com/programmesport/M6ExistingSolversEvidenceTest.kt` · SHA-256 `aee93b3aad54f81c69dcad50842db0ef72afff1e066d13b685f63f6577c96e82`

```kotlin
@Test fun triathlonBuildIsNonVacuousOrderedAndDoesNotInventTransitionTimes() {
        val result = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.TRIATHLON)
        assertTrue(result.blockers.joinToString(), result.blockers.isEmpty())
        assertNotNull(result.plan); assertNotNull(result.session)
        val session = result.session!!
        assertEquals(listOf("swim", "bike", "run"), session.phases.map { it.discipline })
        assertEquals(listOf(1, 2, 3), session.phases.map { it.order })
        assertEquals(2, session.transitions.size)
        session.transitions.forEachIndexed { i, t ->
            assertEquals(session.phases[i].phaseId, t.fromPhaseId)
            assertEquals(session.phases[i + 1].phaseId, t.toPhaseId)
            assertNull(t.plannedSeconds)
        }
        assertNotNull(session.phases.last().metrics.paceSecondsPerKm)
        assertNull(session.phases.first().metrics.paceSecondsPer100m)
        assertNull(session.phases[1].metrics.watts)
        assertTrue(Validator(pack).errors(result.plan!!, input().equipment).isEmpty())
    }
```

## M6ExistingSolversEvidenceTest.swimrunKeepsRepeatedPhasesDistinctAndUnknownCompositionIsRefused

`engine-core/src/test/kotlin/com/programmesport/M6ExistingSolversEvidenceTest.kt` · SHA-256 `c321f8257e45786b47e8a0d293d34c52583089a49a156246dd7315e5742563bc`

```kotlin
@Test fun swimrunKeepsRepeatedPhasesDistinctAndUnknownCompositionIsRefused() {
        val result = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.SWIMRUN)
        assertTrue(result.blockers.joinToString(), result.blockers.isEmpty())
        assertNotNull(result.plan); assertNotNull(result.session)
        val phases = result.session!!.phases
        assertEquals(listOf("swim", "run", "swim", "run"), phases.map { it.discipline })
        assertEquals(4, phases.map { it.phaseId }.distinct().size)
        assertEquals(3, result.session!!.transitions.size)
        val refused = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.CUSTOM,
            customPhases = listOf("run", "SYNTHETIC-unknown"))
        assertNull(refused.plan); assertNull(refused.session); assertTrue(refused.blockers.isNotEmpty())
    }
```
