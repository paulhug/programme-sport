package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * #300 — lot A : le moteur de « Ma séance suivante, réellement adaptée ».
 *
 * Ces tests portent sur le MOTEUR, pas sur l'écran : les trois durées ne sont jamais
 * confondues, la durée affichée est celle du contenu réel, l'écart est dit avec ce qu'il
 * faut mesurer, et aucune garde existante (douleur, matériel, charge) n'est contournée.
 */
class NextSportSessionTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun input(
        activities: List<Activity> = emptyList(),
        equipment: List<Equipment> = emptyList(),
        settings: Settings = Settings(),
        pain: List<Pain> = emptyList(),
        goals: List<Goal> = emptyList(),
    ) = Input(activities, goals, pain, equipment, settings)

    /** Une exposition MAIN réelle : c'est elle qui prouve une capacité. */
    private fun exposure(
        exercise: String,
        at: Long = now - day,
        sets: Int = 3,
        reps: Int = 8,
        load: Load = Load(LoadKind.BODYWEIGHT),
        block: Block = Block.MAIN,
    ): Activity {
        val results = (1..sets).map { i ->
            SetResult("s$i", "st", exercise, block, i, at + i * 60_000L, load, reps = reps, techniqueOk = true)
        }
        return Activity("a-${exercise}-${at}", "strength", at, "UTC", sources = emptyList(), sets = results)
    }

    @Test
    fun lesTroisDureesDemandablesOntChacuneLeurDureeAffichee() {
        val input = input()
        val proposals = NextSportSession.STANDARD_MINUTES.associateWith {
            NextSportSession.propose(pack, input, now, it, SessionKind.STRENGTH)
        }
        assertEquals(listOf(30, 45, 60), proposals.keys.toList())
        proposals.forEach { (requested, p) ->
            assertTrue("$requested min doit produire une séance, pas un refus : ${p.blockers}", p.accepted)
            val d = p.durations!!
            assertEquals(requested, d.requestedMinutes)
            // La durée AFFICHÉE est celle du contenu réel — pas celle du moteur.
            assertEquals(PlanDurationPresentation.minutes(p.plan!!), d.estimatedMinutes)
        }
    }

    @Test
    fun laDureeAfficheeComprendChaqueBlocReel() {
        val p = NextSportSession.propose(pack, input(), now, 45, SessionKind.STRENGTH)
        val plan = p.plan!!
        val blocks = NextSportSession.blocksOf(plan)
        // Chaque bloc réellement présent est listé, et la partition est EXHAUSTIVE.
        assertEquals(plan.steps.map { it.block }.distinct().size, blocks.size)
        assertEquals(PlanDurationPresentation.seconds(plan), blocks.sumOf { it.seconds })
        // Un échauffement et un retour au calme réels : rien n'est déclaré.
        assertTrue("échauffement manquant", blocks.any { it.block == Block.WARMUP })
        assertTrue("retour au calme manquant", blocks.any { it.block == Block.COOLDOWN })
        // Le travail porte les séries, les repos et les transitions : il n'est pas dérisoire.
        val main = blocks.first { it.block == Block.MAIN }
        assertTrue(main.seconds > 0)
    }

    @Test
    fun demandeEstimationEtDureeObserveeNeSontJamaisConfondues() {
        val p = NextSportSession.propose(pack, input(), now, 45, SessionKind.STRENGTH, observedMinutes = 26)
        val d = p.durations!!
        assertEquals(45, d.requestedMinutes)
        assertEquals(26, d.observedMinutes)
        assertTrue(d.observedKnown)
        // L'observée n'est PAS l'estimation : les deux chiffres existent séparément.
        assertNotEquals(d.estimatedMinutes, d.observedMinutes)
        // L'estimation brute du moteur reste distincte et disponible.
        assertEquals(Coach.estimateMinutes(p.plan!!), d.engineMinutes)
        assertEquals(PlanDurationPresentation.minutes(p.plan!!), d.estimatedMinutes)
    }

    @Test
    fun laDureeObserveeResteInconnueQuandElleNEstPasMesuree() {
        val plain = Session("s", Plan("p", "n", "strength", emptyList()), now, null, finished = now + 60_000L)
        assertNull("une séance sans mesure n'a pas de durée observée", NextSportSession.observedMinutes(plain))
        val legacy = Session("s", Plan("p", "n", "strength", emptyList()), now, null, finished = now + 60_000L,
            timing = SessionTiming(BenchmarkClock(now, now, "boot"), mapOf(Stage.WORK to 600_000L), SessionClockIssue.LEGACY_NO_ORIGIN))
        assertNull("une horloge d'origine inconnue reste inconnue", NextSportSession.observedMinutes(legacy))
        val measured = Session("s", Plan("p", "n", "strength", emptyList()), now, null, finished = now + 60_000L,
            timing = SessionTiming(BenchmarkClock(now, now, "boot"), mapOf(Stage.WORK to 600_000L, Stage.PAUSED to 60_000L)))
        // Les pauses ne sont pas du temps d'effort : 660 s au total − 60 s de pause = 600 s,
        // soit 10 minutes d'effort mesuré.
        assertEquals(10, NextSportSession.observedMinutes(measured))
    }

    @Test
    fun leCasQuaranteCinqDemandeesEstDitAvecCeQuIlFautMesurer() {
        val p = NextSportSession.propose(pack, input(), now, 45, SessionKind.STRENGTH)
        assertTrue(p.accepted)
        val d = p.durations!!
        // Le cas OBSERVÉ : « 45 minutes demandées, environ 26 minutes produites ».
        // 26 min : l'estimation de COMPOSITION du moteur (temps de travail et repos, sans
        // installation ni transitions). 36 min : la durée RÉELLEMENT VÉCUE — échauffement,
        // travail, séries, repos, installation des exercices, transitions et retour au calme.
        assertEquals("l'estimation de composition du moteur", 26, d.engineMinutes)
        assertEquals("la durée affichée, contenu réel compris", 36, d.estimatedMinutes)
        assertTrue(d.gapMinutes < 0)
        // L'écart est DIT avec la durée que la personne va vivre — pas avec celle du moteur.
        val gap = p.gapFr
        assertNotNull("l'écart doit être dit", gap)
        assertTrue(gap!!, gap.contains("45 min demandées"))
        assertTrue(gap, gap.contains("environ 36 min en tout"))
        // La CAUSE du moteur et la voie pour élargir sont reprises telles quelles.
        assertTrue(gap, gap.contains("exposition démontrée"))
        assertTrue(gap, gap.contains("enregistre tes séries réelles"))
        // Rien n'est comblé : la séance produite reste le contenu réel du plan.
        assertEquals(PlanDurationPresentation.minutes(p.plan!!), d.estimatedMinutes)
    }

    @Test
    fun uneSeancePlusLongueQueLaDemandeEstDite() {
        val p = NextSportSession.propose(pack, input(), now, 30, SessionKind.STRENGTH)
        val d = p.durations!!
        // Le contenu réel (échauffement, installation, transitions, retour au calme) peut dépasser
        // la demande : la durée affichée ne doit jamais être minorée pour tenir dans le budget.
        assertTrue("la durée réelle peut dépasser la demande : ${d.estimatedMinutes}", d.estimatedMinutes > 30)
        val gap = p.gapFr
        assertNotNull("l'écart doit être dit", gap)
        assertTrue(gap!!, gap.contains("30 min demandées"))
        assertTrue(gap, gap.contains("environ ${d.estimatedMinutes} min en tout"))
        assertTrue(gap, gap.contains("échauffement et retour au calme compris"))
        assertEquals(PlanDurationPresentation.minutes(p.plan!!), d.estimatedMinutes)
    }

    @Test
    fun aucunExerciceNEstAjoutePourRemplirUnQuota() {
        val input = input()
        val p = NextSportSession.propose(pack, input, now, 60, SessionKind.STRENGTH)
        val plan = p.plan!!
        // Toutes les étapes viennent du catalogue : aucune fiche inventée.
        val catalogue = pack.templates.flatMap { it.steps }.map { it.exercise }.toSet()
        plan.steps.forEach { step -> assertTrue("mouvement hors catalogue : ${step.exercise}", step.exercise in catalogue) }
        // Sans exposition démontrée, les séries restent celles du catalogue : elles ne sont pas gonflées.
        plan.steps.filter { it.block == Block.MAIN }.forEach { step ->
            val doses = pack.templates.flatMap { it.steps }
                .filter { it.exercise == step.exercise && it.block == Block.MAIN }.map { it.sets }
            assertTrue("séries gonflées sur ${step.exercise} : ${step.sets} > $doses", doses.isEmpty() || step.sets <= doses.max())
        }
    }

    @Test
    fun leMaterielIndisponibleRetireLesExercicesQuiLExigent() {
        val p = NextSportSession.propose(pack, input(equipment = emptyList()), now, 45, SessionKind.STRENGTH)
        val plan = p.plan!!
        plan.steps.forEach { step ->
            val needed = pack.exercises.firstOrNull { it.id == step.exercise }?.equipment.orEmpty()
            assertTrue("matériel absent mais exercice conservé : ${step.exercise} ($needed)", needed.isEmpty())
        }
    }

    @Test
    fun laDouleurActiveAvecSigneAlerteRefuseTouteSeance() {
        val red = Pain("p1", "epaule", "gauche", 8, now, "sport", setOf("zone"), redFlag = true)
        val p = NextSportSession.propose(pack, input(pain = listOf(red)), now, 45, SessionKind.STRENGTH)
        assertFalse("une séance ne doit pas être proposée sous signe d'alerte", p.accepted)
        assertTrue(p.blockers.any { it.contains("signe d'alerte") })
    }

    @Test
    fun laCourseAvecAllureDeclareeDonneUnePlageChiffree() {
        val p = NextSportSession.propose(pack, input(settings = Settings(easyPace = 390)), now, 30, SessionKind.RUN)
        assertTrue(p.accepted)
        val paces = p.plan!!.steps.mapNotNull { it.paceLow }
        assertTrue("une course prescrite porte une allure chiffrée", paces.isNotEmpty())
        // L'allure déclarée est celle de la personne : 6:30/km, jamais une valeur inventée.
        assertEquals(390, paces.min())
    }

    @Test
    fun laCourseSansReferenceNInventePasDAllureEtDitLaVoie() {
        val p = NextSportSession.propose(pack, input(settings = Settings(easyPace = null)), now, 30, SessionKind.RUN)
        assertTrue(p.accepted)
        // Une plage par défaut existe, mais elle est DITE comme repère prudent — jamais présentée
        // comme une allure issue d'une mesure.
        assertTrue(
            "la prudence doit être dite : ${p.notices}",
            p.notices.any { it.contains("prudent") || it.contains("aucune allure enregistrée") },
        )
        assertTrue(p.plan!!.steps.any { it.paceLow != null })
    }

    @Test
    fun lesChargesNeSontJamaisInventees() {
        val input = input()
        val p = NextSportSession.propose(pack, input, now, 45, SessionKind.STRENGTH)
        p.plan!!.steps.filter { it.block == Block.MAIN }.forEach { step ->
            if (step.load.kg == null) {
                // Sans donnée : le poids du corps ou une charge INCONNUE typée — jamais 0 kg.
                assertTrue("charge inexistante : ${step.load.kind}", step.load.kind in setOf(
                    LoadKind.BODYWEIGHT, LoadKind.EQUIPMENT_UNKNOWN, LoadKind.BAND,
                ))
            }
        }
    }

    @Test
    fun ceQuiChangeEstLuDansLeRealise() {
        val exercise = pack.templates.first { it.id == "foundation" }.steps
            .first { it.block == Block.MAIN }.exercise
        val realized = exposure(exercise, sets = 2, reps = 8)
        val input = input(activities = listOf(realized))
        val p = NextSportSession.propose(pack, input, now, 45, SessionKind.STRENGTH)
        val plan = p.plan!!
        // La suite peut servir le budget grâce à l'exposition démontrée.
        val changes = NextSportSession.changes(
            Session("s", plan, now, null, finished = now + 1_000L,
                actual = realized.sets),
            plan,
        )
        // Un changement n'est dit que si la dose DIFFÈRE réellement de ce qui a été fait.
        changes.forEach { c ->
            assertTrue("un changement sans différence : ${c.exerciseId}", c.before.sets != c.after.sets)
        }
        // La réserve et l'effort restent inconnus tant qu'ils ne sont pas déclarés.
        changes.forEach { c ->
            assertNull("RIR déduit sans déclaration", c.before.rir)
            assertNull("RPE déduit sans déclaration", c.before.rpe)
        }
    }

    @Test
    fun laSuiteSportiveNWriteRien() {
        val input = input()
        val before = input.activities.size
        NextSportSession.propose(pack, input, now, 45, SessionKind.STRENGTH)
        assertEquals("la proposition n'écrit rien dans le journal", before, input.activities.size)
    }

    @Test
    fun uneChargeDifferenteEstUnChangementMemeQuandLesRepetitionsRestentIdentiques() {
        val before = Load(LoadKind.BAR_TOTAL, 40.0, tare = 20.0)
        val after = before.copy(kg = 45.0)
        val step = Step("squat-main", "squat", Block.MAIN, 1, reps = 8, rest = 120,
            load = after, instruction = "", purpose = "")
        val plan = Plan("squat-next", "Force", "strength", listOf(step))
        val session = Session("done", plan, now - day, null, finished = now - day + 60_000,
            actual = listOf(SetResult("done-squat", step.id, "squat", Block.MAIN, 1, now - day, before, reps = 8)))
        val change = NextSportSession.changes(session, plan).single()
        assertEquals(before, change.before.load)
        assertEquals(after, change.after.load)
        assertTrue(NextSportSession.changes(session, plan.copy(steps = listOf(step.copy(load = before)))).isEmpty())
    }
}
