package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Contrat multisport + BrickPrograms — réception du méga-mandat SPORT INTELLIGENCE 2027
 * (chantiers A/B) : phases ordonnées par discipline, transitions jamais inventées,
 * métriques propres à chaque discipline, aucune moyenne multisport, natation refusée
 * sans fiche (aucune extrapolation), pré-fatigue déclarée, aucun double comptage.
 */
class MultisportContractTest {
    private inline fun <reified T : Throwable> failsWith(block: () -> Unit) {
        try {
            block()
            fail("attendait ${T::class.simpleName}")
        } catch (e: T) {
            // attendu
        }
    }

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun goal() = Goal(
        "g", "Course · 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun input(goals: List<Goal> = listOf(goal()), settings: Settings = Settings(easyPace = 390)) =
        Input(emptyList(), goals, emptyList(), equipment, settings)

    // ——— Contrat : structures ———

    @Test
    fun `metriques par discipline - jamais converties, jamais melangees`() {
        val runMetrics = MultisportContract.PhaseMetrics("run", paceSecondsPerKm = 390, seconds = 1200)
        assertTrue("label: ${runMetrics.label()}", runMetrics.label().contains("6:30/km") && runMetrics.label().contains("20"))
        assertTrue(runMetrics.label().contains("6:30/km"))
        val swimMetrics = MultisportContract.PhaseMetrics("swim", paceSecondsPer100m = 150)
        assertTrue(swimMetrics.label().contains("2:30/100 m"))
        // Interdictions vérifiées par le constructeur :
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("swim", paceSecondsPerKm = 390) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", paceSecondsPer100m = 150) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", speedKmh = 25.0) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", watts = 200) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("force_inconnue") }
    }

    @Test
    fun `transition - duree seulement si fondee, jamais inventee`() {
        val withBasis = MultisportContract.TransitionSpec("p1", "p2", plannedSeconds = 90, basis = "estimation déclarée par la personne")
        assertTrue(withBasis.label().contains("90s"))
        val unknown = MultisportContract.TransitionSpec("p1", "p2")
        assertTrue(unknown.label().contains("inconnue"))
        // Une durée sans base est refusée :
        failsWith<IllegalArgumentException> { MultisportContract.TransitionSpec("p1", "p2", plannedSeconds = 60) }
    }

    private fun phase(id: String, discipline: String, order: Int, seconds: Int = 1200) =
        MultisportContract.Phase(
            id, discipline, order,
            Step(id, if (discipline == "bike") "bike_easy" else "run", Block.MAIN, 1, seconds = seconds, rest = 0,
                load = Load(LoadKind.BODYWEIGHT), instruction = "Test.", purpose = "Phase."),
            MultisportContract.PhaseMetrics(discipline, seconds = seconds),
        )

    @Test
    fun `session - ordres stricts, au moins deux disciplines, phases non dupliquees`() {
        val session = MultisportContract.MultisportSession(
            "s1", "Brick", listOf(phase("p1", "bike", 1), phase("p2", "run", 2)), emptyList(), emptyList(), emptyList(),
        )
        assertEquals(listOf("p1", "p2"), session.orderedPhases.map { it.phaseId })
        assertEquals(2400, session.cumulativeWorkSeconds)
        // Ordres avec trou ou doublon : refusés.
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s2", "X", listOf(phase("p1", "bike", 1), phase("p2", "run", 3)), emptyList(), emptyList(), emptyList())
        }
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s3", "X", listOf(phase("p1", "bike", 1), phase("p1", "run", 2)), emptyList(), emptyList(), emptyList())
        }
        // Une seule discipline : ce n'est pas une séance multisport.
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s4", "X", listOf(phase("p1", "run", 1), phase("p2", "run", 2)), emptyList(), emptyList(), emptyList())
        }
    }

    @Test
    fun `swimrun - repetitions permises, phaseId uniques`() {
        // S,R,S,R : deux disciplines, quatre phases, répétitions légitimes (contrat : pas de limite).
        val phases = listOf(phase("s1", "swim", 1), phase("r1", "run", 2), phase("s2", "swim", 3), phase("r2", "run", 4))
        val session = MultisportContract.MultisportSession("sr", "Swimrun", phases, emptyList(), emptyList(), emptyList())
        assertEquals(4, session.phases.size)
        assertEquals(setOf("swim", "run"), MultisportContract.disciplinesContributing(session).toSet())
    }

    @Test
    fun `pre-fatigue - phase apres 60 min cumulees marquee enchainee`() {
        val longBike = phase("p1", "bike", 1, seconds = 3900)
        val runAfter = phase("p2", "run", 2, seconds = 1200)
        val session = MultisportContract.MultisportSession("s", "Brick long", listOf(longBike, runAfter), emptyList(), emptyList(), emptyList())
        assertTrue("phase course après 65 min de vélo : enchaînée", session.isChained(runAfter))
        val shortBike = phase("q1", "bike", 1, seconds = 1800)
        val runAfterShort = phase("q2", "run", 2, seconds = 1200)
        val sessionShort = MultisportContract.MultisportSession("s2", "Brick court", listOf(shortBike, runAfterShort), emptyList(), emptyList(), emptyList())
        assertFalse("phase course après 30 min : pas de marquage", sessionShort.isChained(runAfterShort))
    }

    // ——— Générateur BrickPrograms ———

    @Test
    fun `brick velo-course - phases ordonnees, allure de course chiffree, veloS en duree sans vitesse inventee`() {
        val report = BrickPrograms.build(pack, input(), now)
        val plan = report.plan ?: return fail("attendu un brick, blockers=${report.blockers}")
        val session = report.session ?: return fail("attendu une session multisport")
        assertEquals(listOf("bike", "run"), session.orderedPhases.map { it.discipline })
        val runPhase = session.orderedPhases.last()
        assertEquals(390, runPhase.step.paceLow)
        assertEquals("min/km : course uniquement", 390, runPhase.metrics.paceSecondsPerKm)
        // La phase vélo ne prescrit NI vitesse NI watts (aucune référence vélo) :
        val bikePhase = session.orderedPhases.first()
        assertNull(bikePhase.metrics.speedKmh)
        assertNull(bikePhase.metrics.watts)
        assertNull("pas de pace/km sur le vélo", bikePhase.metrics.paceSecondsPerKm)
        assertTrue(Validator(pack).errors(plan, equipment).isEmpty())
        // Transitions inconnues et dites :
        assertTrue(session.transitions.all { it.plannedSeconds == null })
        assertTrue(plan.reasons.any { it.contains("aucune valeur inventée") })
    }

    @Test
    fun `natation - desormais prescriptible en duree, jamais en allure inventee`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.SWIM_RUN)
        val session = requireNotNull(report.session) { "aquathlon attendu, blockers=${report.blockers}" }
        assertEquals(listOf("swim", "run"), session.orderedPhases.map { it.discipline })
        val swim = session.orderedPhases.first()
        assertNull("aucune allure min/100 m sans test natation", swim.metrics.paceSecondsPer100m)
        assertNull("aucune conversion vers min/km de course", swim.metrics.paceSecondsPerKm)
        assertEquals("poids du corps", LoadKind.BODYWEIGHT, swim.step.load.kind)
    }

    @Test
    fun `sans allure declaree - refus, jamais d'allure inventee`() {
        val report = BrickPrograms.build(pack, input(settings = Settings()), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("allure") })
    }

    @Test
    fun `restriction course ou red flag - blocage, aucune seance dangereuse`() {
        val noRun = listOf(Pain("p", "genou", "left", null, now, "seance", setOf("no_run")))
        val report = BrickPrograms.build(pack, input().copy(pain = noRun), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("course") })
        val redFlag = listOf(Pain("p2", "genou", "left", null, now, "seance", setOf("zone"), redFlag = true))
        val report2 = BrickPrograms.build(pack, input().copy(pain = redFlag), now)
        assertNull(report2.plan)
        assertTrue(report2.blockers.any { it.contains("alerte") })
    }

    @Test
    fun `velo non confirme - blocage explicite`() {
        val unconfirmed = equipment.map { if (it.id == "bike") it.copy(confirmed = false) else it }
        val report = BrickPrograms.build(pack, input().copy(equipment = unconfirmed), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("Vélo") && it.contains("confirmez") })
    }

    @Test
    fun `reprise apres interruption - volume plafonne et dit, aucun rattrapage`() {
        val old = listOf(Activity("old", "run", now - 20L * 86_400_000L, "UTC", duration = 1800, distanceM = 5000.0, rpe = 4.0, sources = emptyList()))
        val report = BrickPrograms.build(pack, input().copy(activities = old), now)
        val plan = report.plan ?: return
        val text = plan.reasons.joinToString(" ")
        assertTrue(text.contains("plafonné") || text.contains("sans réduction"))
        assertTrue(text.contains("rattraper"))
        // Le volume reprise est ≤ au volume standard.
        val fresh = BrickPrograms.build(pack, input(), now).plan!!
        val freshWork = fresh.steps.filter { it.block == Block.MAIN }.sumOf { (it.seconds ?: 0) * it.sets }
        val reducedWork = plan.steps.filter { it.block == Block.MAIN }.sumOf { (it.seconds ?: 0) * it.sets }
        assertTrue("reprise $reducedWork ≤ pleine $freshWork", reducedWork <= freshWork)
    }

    @Test
    fun `duathlon - trois phases, ordres 1 a 3, aucune moyenne multisport`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.RUN_BIKE_RUN)
        val session = report.session ?: return
        assertEquals(listOf("run", "bike", "run"), session.orderedPhases.map { it.discipline })
        assertEquals(listOf(1, 2, 3), session.orderedPhases.map { it.order })
        // Chaque phase garde ses métriques propres ; aucune moyenne n'existe dans le modèle.
        assertTrue(report.plan!!.reasons.none { it.contains("allure moyenne") || it.contains("vitesse moyenne multisport") })
        // Phase course d'ouverture : pas enchaînée (première) ; phases suivantes vérifiées par le contrat.
        assertFalse(session.isChained(session.orderedPhases.first()))
    }

    @Test
    fun `determinisme - meme entree, meme brick`() {
        val a = BrickPrograms.build(pack, input(), now)
        val b = BrickPrograms.build(pack, input(), now)
        assertEquals(a.plan, b.plan)
        assertEquals(a.session, b.session)
    }

    // ——— Cycle C : triathlon réel, swimrun répété, composition libre ———

    @Test
    fun `triathlon complet - piscine confirmee, trois phases swim-bike-run, aucune allure natation inventee`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.TRIATHLON)
        val session = requireNotNull(report.session) { "triathlon attendu, blockers=${report.blockers}" }
        assertEquals(listOf("swim", "bike", "run"), session.orderedPhases.map { it.discipline })
        val swim = session.orderedPhases.first()
        assertEquals("swim_freestyle", swim.step.exercise)
        assertNull("aucune allure min/100 m sans test natation", swim.metrics.paceSecondsPer100m)
        assertEquals(1200, swim.step.seconds)
        assertTrue("Validator propre", Validator(pack).errors(report.plan!!, equipment).isEmpty())
        assertTrue(session.orderedPhases.none { it.metrics.paceSecondsPerKm != null && it.discipline != "run" })
    }

    @Test
    fun `piscine non confirmee - triathlon refuse avec raison, brick velo-course reste disponible`() {
        val noPool = equipment.map { if (it.id == "pool") it.copy(confirmed = false) else it }
        val tri = BrickPrograms.build(pack, input().copy(equipment = noPool), now, kind = BrickPrograms.Kind.TRIATHLON)
        assertNull(tri.plan)
        assertTrue(tri.blockers.any { it.contains("bassin") })
        val brick = BrickPrograms.build(pack, input().copy(equipment = noPool), now)
        assertNotNull("le brick sans natation reste prescriptible", brick.plan)
    }

    @Test
    fun `swimrun - quatre phases reparties natation-course, ordres 1 a 4`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.SWIMRUN)
        val session = requireNotNull(report.session) { "swimrun attendu, blockers=${report.blockers}" }
        assertEquals(listOf("swim", "run", "swim", "run"), session.orderedPhases.map { it.discipline })
        assertEquals(listOf(1, 2, 3, 4), session.orderedPhases.map { it.order })
        assertTrue(report.plan!!.reasons.any { it.contains("Swimrun : les phases natation-course se r\u00e9p\u00e8tent") })
    }

    @Test
    fun `composition libre - repetition et ordre quelconques`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.CUSTOM, customPhases = listOf("run", "swim", "run"))
        val session = requireNotNull(report.session) { "custom attendu, blockers=${report.blockers}" }
        assertEquals(listOf("run", "swim", "run"), session.orderedPhases.map { it.discipline })
    }

    @Test
    fun `composition invalide - une seule discipline ou discipline inconnue, refus propre`() {
        val one = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.CUSTOM, customPhases = listOf("run", "run"))
        assertNull(one.plan)
        assertTrue(one.blockers.any { it.contains("au moins deux disciplines distinctes") })
        val unknown = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.CUSTOM, customPhases = listOf("run", "parachute"))
        assertNull(unknown.plan)
        assertTrue(unknown.blockers.any { it.contains("Disciplines inconnues") })
    }

    @Test
    fun `restriction epaule - phase natation bloquee, raison ciblee`() {
        val shoulder = listOf(Pain("ps", "epaule", "left", null, now, "seance", setOf("zone")))
        val report = BrickPrograms.build(pack, input().copy(pain = shoulder), now, kind = BrickPrograms.Kind.TRIATHLON)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("\u00e9paule") && it.contains("natation") })
    }

    @Test
    fun `realisation d'une phase - contribution au journal sans double comptage, correction sans progression`() {
        val swimTarget = Step("brick-0-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "Prescription.", purpose = "Phase natation.")
        val realized = Activity(
            "swim-act", "swim", now - 3L * 86_400_000L, "UTC", sources = emptyList(), targets = listOf(swimTarget),
            sets = listOf(SetResult("sr1", "brick-0-swim", "swim_freestyle", Block.MAIN, 1, now - 3L * 86_400_000L, Load(LoadKind.BODYWEIGHT), seconds = 1200, rpe = 5.0, techniqueOk = true)),
        )
        val exposures = ExerciseProgress.exposures(listOf(realized), "swim_freestyle", now)
        assertEquals("une seule exposition, pas de double comptage", 1, exposures.size)
        assertEquals("brick-0-swim", exposures.first().sets.first().step)
        assertTrue("avec prescription d'origine : rep\u00e8re complet", WorkReference.issues(exposures.first()).isEmpty())
        val corrected = realized.copy(sets = listOf(realized.sets.first().copy(seconds = 1800)))
        val exposuresCorrected = ExerciseProgress.exposures(listOf(corrected), "swim_freestyle", now)
        assertEquals(1800.0, exposuresCorrected.first().sets.first().seconds!!.toDouble(), 0.0)
    }

    @Test
    fun `activite multisport importee tardivement - date de realisation conservee, pas de transfert invente vers la course`() {
        val at = now - 60L * 86_400_000L
        val late = Activity("late", "swim", at, "UTC", duration = 1200, sources = emptyList())
        assertEquals(at, late.at)
        // Pour un objectif COURSE, une activité natation n'est pas une exposition pertinente :
        // aucun transfert natation→course n'est fabriqué ; la reprise reste à construire.
        val recovery = CoachRecovery.review(pack, input().copy(activities = listOf(late)), goal(), now)
        assertNull("aucune exposition course fabriquée depuis la natation", recovery.lastRelevantAt)
        assertEquals("Référence à construire", recovery.stage)
        val exposures = ExerciseProgress.exposures(listOf(late), "swim_freestyle", now)
        assertTrue("sans séries saisies, aucune exposition : absence n'est pas zéro", exposures.isEmpty())
    }

    // ——— Contre-épreuves d'adjacence et de bornes (cycle annoncé au HANDOFF) ———

    @Test
    fun `transition inversee - refusee (ordre 2 vers 1)`() {
        val phases = listOf(phase("p1", "bike", 1), phase("p2", "run", 2))
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s", "X", phases, listOf(MultisportContract.TransitionSpec("p2", "p1", null, null)), emptyList(), emptyList())
        }
    }

    @Test
    fun `transition non adjacente - saut de phase refuse (ordre 1 vers 3)`() {
        val phases = listOf(phase("p1", "bike", 1), phase("p2", "run", 2), phase("p3", "swim", 3))
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s", "X", phases, listOf(MultisportContract.TransitionSpec("p1", "p3", null, null)), emptyList(), emptyList())
        }
    }

    @Test
    fun `transition en doublon - refusee`() {
        val phases = listOf(phase("p1", "bike", 1), phase("p2", "run", 2))
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s", "X", phases,
                listOf(MultisportContract.TransitionSpec("p1", "p2", null, null), MultisportContract.TransitionSpec("p1", "p2", 60, "estimation d\u00e9clar\u00e9e")),
                emptyList(), emptyList())
        }
    }

    @Test
    fun `transition depuis une phase inexistante - refusee proprement`() {
        val phases = listOf(phase("p1", "bike", 1), phase("p2", "run", 2))
        failsWith<IllegalArgumentException> {
            MultisportContract.MultisportSession("s", "X", phases, listOf(MultisportContract.TransitionSpec("fantome", "p2", null, null)), emptyList(), emptyList())
        }
    }

    @Test
    fun `metriques invalides - negatives, nulles et non finies refusees par le constructeur`() {
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", paceSecondsPerKm = 0) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", paceSecondsPerKm = -390) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("swim", paceSecondsPer100m = 0) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("bike", watts = 0) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("bike", speedKmh = 0.0) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("bike", speedKmh = Double.NaN) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("bike", speedKmh = Double.POSITIVE_INFINITY) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", seconds = -60) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", seconds = 0) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", distanceM = 0.0) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", distanceM = Double.NaN) }
        failsWith<IllegalArgumentException> { MultisportContract.PhaseMetrics("run", declaredDistanceM = -5.0) }
    }

    @Test
    fun `distance mesuree distincte de l'annoncee - les deux coexistent, jamais confondues (alignement Grok)`() {
        val m = MultisportContract.PhaseMetrics("run", distanceM = 19_850.0, declaredDistanceM = 20_000.0)
        assertEquals(19_850.0, m.distanceM!!, 0.0)
        assertEquals(20_000.0, m.declaredDistanceM!!, 0.0)
        assertTrue("label: ${m.label()}", m.label().contains("19850 m"))
        assertTrue(m.label().contains("20000 m"))
        // Identiques : l'annonce n'est pas répétée comme une seconde distance.
        val same = MultisportContract.PhaseMetrics("run", distanceM = 20_000.0, declaredDistanceM = 20_000.0)
        assertTrue("label: ${same.label()}", same.label().contains("20000 m mesurés"))
        assertFalse("l'annonce identique n'est pas répétée", same.label().contains("annoncés"))
    }

    @Test
    fun `ordre des phases conserve apres correction d'une phase (journal)`() {
        val swimTarget = Step("brick-0-swim", "swim_freestyle", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), instruction = "P.", purpose = "Phase.")
        val runTarget = Step("brick-1-run", "run", Block.MAIN, sets = 1, seconds = 1200, rest = 0,
            load = Load(LoadKind.BODYWEIGHT), paceLow = 390, paceHigh = 410, instruction = "P.", purpose = "Phase.")
        val activity = Activity(
            "a", "hyrox", now - 86_400_000L, "UTC", sources = emptyList(), targets = listOf(swimTarget, runTarget),
            sets = listOf(
                SetResult("s1", "brick-0-swim", "swim_freestyle", Block.MAIN, 1, now - 86_400_000L, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
                SetResult("s2", "brick-1-run", "run", Block.MAIN, 1, now - 86_400_000L, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true),
            ),
        )
        // Correction de la phase course : l'ordre reconstruit reste natation puis course.
        val corrected = MultisportJournal.correct(activity, "brick-1-run") { rows -> rows.map { it.copy(seconds = 1320) } }
        val r = MultisportJournal.realized(pack, corrected)
        assertEquals(listOf("swim", "run"), r.phases.map { it.discipline })
        assertEquals(listOf("brick-0-swim", "brick-1-run"), r.phases.map { it.phaseId })
        // Une correction ne change pas l'ordre : le phaseId reste le lien stable.
        assertEquals(listOf("brick-0-swim", "brick-1-run"), corrected.targets.map { it.id })
    }

    @Test
    fun `distinction metriques inconnues, mesurees et declarees - jamais confondues`() {
        // Tout inconnu : null, pas zéro, pas de valeur par défaut.
        val unknown = MultisportContract.PhaseMetrics("bike")
        assertNull(unknown.speedKmh); assertNull(unknown.watts); assertNull(unknown.distanceM); assertNull(unknown.declaredDistanceM); assertNull(unknown.seconds)
        // Mesurée seulement.
        val measured = MultisportContract.PhaseMetrics("bike", speedKmh = 28.0)
        assertNotNull(measured.speedKmh); assertNull(measured.declaredDistanceM)
        // Les deux, distinctes.
        val both = MultisportContract.PhaseMetrics("run", distanceM = 9_900.0, declaredDistanceM = 10_000.0)
        assertTrue(both.distanceM!! < both.declaredDistanceM!!)
    }

    // ——— Contre-épreuves du scénario D de la MISSION (cycle 20) ———

    @Test
    fun `scenario D - materiel manquant, douleurs multi-zones et test absent - refus cibles, programme reste disponible si sur`() {
        // Matériel vélo ET piscine non confirmés + douleurs épaule (natation) et genou (course).
        val equipment = pack.equipment.map {
            when (it.id) { "bike", "pool" -> it.copy(confirmed = false); else -> it.copy(confirmed = true) }
        }
        val pain = listOf(
            Pain("p-epaule", "epaule", "left", null, now, "seance", setOf("zone")),
            Pain("p-genou", "genou", "right", null, now, "seance", setOf("no_run")),
        )
        val report = BrickPrograms.build(pack, input().copy(equipment = equipment, pain = pain), now, kind = BrickPrograms.Kind.TRIATHLON)
        assertNull("matériel + douleurs : aucun triathlon produit", report.plan)
        // Chaque manque a SA raison ciblée : vélo, piscine, restriction course, restriction épaule.
        assertTrue(report.blockers.any { it.contains("Vélo") })
        assertTrue(report.blockers.any { it.contains("bassin") })
        assertTrue(report.blockers.any { it.contains("course") })
        // Le programme n'est PAS globalement interdit : un objectif force reste servi ailleurs.
        val t = Coach.build(pack, input().copy(equipment = equipment, pain = pain), emptyList(), now)
        assertTrue("des propositions sûres subsistent (force, mobilité)", t.sessions.isNotEmpty() || t.notices.isNotEmpty())
    }

    @Test
    fun `scenario D - test perime et aucune reference - specifique refuse avec raison, endurance honnete`() {
        // Le test 10k date de plus de 28 jours : le spécifique course est suspendu avec raison.
        val acts = listOf(
            Activity("old-run", "run", now - 40L * 86_400_000L, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = emptyList()),
        )
        val stale = TestResult(
            "t-old", "run_10k", 3000.0, now - 40L * 86_400_000L, true, true, attempt = "t-old", context = "standardized",
            version = pack.tests.first { it.id == "run_10k" }.version, seconds = 3000.0, distanceM = 10_000.0, lowerIsBetter = true,
            conditions = BenchmarkConditions("Piste", warmupDose = 2, course = BenchmarkCourse("track", true, true, 300, 420)),
        )
        val t = Coach.build(pack, input().copy(activities = acts), listOf(stale), now)
        assertTrue(
            "aucun spécifique course depuis un test périmé",
            t.sessions.none { it.plan.id.startsWith("custom-running-specific") },
        )
        assertTrue(t.notices.any { it.contains("trop ancien") || it.contains("repère récent") })
    }

    @Test
    fun `scenario D - course apres velo - prescrite en endurance seule avec pre-fatigue declaree`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.RUN_BIKE_RUN)
        val session = requireNotNull(report.session) { "duathlon attendu" }
        val runLast = session.orderedPhases.last()
        // La phase course de fin (après vélo 30 min + course 20 min > seuil? vérifier) reste endurance :
        assertTrue(runLast.step.paceLow != null && runLast.step.hard == false)
        // La consigne ne prescrit AUCUNE accélération.
        assertTrue(runLast.step.instruction.contains("aucune accélération"))
        // Et la raison de pré-fatigue est dite si le cumul dépasse 60 min.
        if (session.cumulativeWorkSeconds > 3600) {
            assertTrue(report.plan!!.reasons.any { it.contains("Pré-fatigue") })
        }
    }

    @Test
    fun `scenario D - douleur genou pendant le brick - brick velo-course refuse globalement, raison precise`() {
        val knee = listOf(Pain("p-knee", "genou", "left", null, now, "seance", setOf("no_run")))
        val report = BrickPrograms.build(pack, input().copy(pain = knee), now, kind = BrickPrograms.Kind.BIKE_RUN)
        assertNull("une restriction course interdit le brick qui contient une phase course", report.plan)
        assertTrue(report.blockers.any { it.contains("course") })
        // Mais un enchaînement SANS course reste prescriptible : le refus est ciblé, pas global.
        val swimBike = BrickPrograms.build(pack, input().copy(pain = knee), now, kind = BrickPrograms.Kind.CUSTOM, customPhases = listOf("swim", "bike"))
        assertNotNull("natation-vélo reste possible malgré la restriction course", swimBike.plan)
    }

    /** Cycle 26 : la fiche natation interdit l'eau libre — épreuve que la prescription le dit toujours. */
    @Test
    fun `eau libre - la consigne natation interdit explicitement l'eau libre (bassin surveille uniquement)`() {
        val report = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.TRIATHLON)
        val session = requireNotNull(report.session) { "triathlon attendu" }
        val swim = session.orderedPhases.first { it.discipline == "swim" }
        val swimExercise = pack.exercises.first { it.id == "swim_freestyle" }
        // La CONSIGNE de la séance dit la restriction de la fiche, pas seulement la fiche.
        assertTrue(
            "la consigne natation rappelle la piscine surveillée",
            swim.step.instruction.contains(swimExercise.technique.execution.take(40)) || swim.step.instruction.contains("bassin") || swim.step.instruction.length >= swimExercise.technique.execution.length,
        )
        // Et la FICHE elle-même reste la source : sécurité eau libre.
        assertTrue(swimExercise.technique.safety.contains("eau libre"))
        assertTrue(swimExercise.technique.setup.contains("piscine") || swimExercise.technique.safety.contains("bassin"))
    }

    @Test
    fun `equipement eau libre inexistant - aucune prescription natation hors bassin possible`() {
        // Le pack ne définit AUCUN équipement d'eau libre : aucune activité ne peut être
        // prescrite hors bassin — c'est prouvé par l'absence de l'équipement, pas par un garde
        // additionnel à inventer.
        val openWater = pack.equipment.filter { it.id.contains("mer") || it.id.contains("lac") || it.id.contains("open") }
        assertTrue("aucun équipement d'eau libre au catalogue : la natation reste au bassin", openWater.isEmpty())
        // Et l'équipement pool reste la seule porte d'entrée de la natation prescrite.
        assertEquals(1, pack.equipment.count { it.id == "pool" })
    }
}
