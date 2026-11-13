package com.programmesport.experience.training

import com.programmesport.Activity
import com.programmesport.Block
import com.programmesport.ContentPack
import com.programmesport.Equipment
import com.programmesport.Input
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.NextSportSession
import com.programmesport.Pack
import com.programmesport.Plan
import com.programmesport.Session
import com.programmesport.SessionKind
import com.programmesport.Settings
import com.programmesport.SetResult
import com.programmesport.Source
import com.programmesport.Origin
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

/**
 * #300 — lot B : le raccord de la suite sportive.
 *
 * Ces tests portent sur le GATHERING : les faits canoniques sont lus, la proposition vient du
 * moteur, le contenu vient de l'aperçu existant et le réalisé du bilan existant. Aucun mot
 * n'est inventé, aucune écriture n'a lieu.
 */
class NextSportSessionBindingTest {
    private val pack: Pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val zone: ZoneId = ZoneId.systemDefault()

    private fun input(
        activities: List<Activity> = emptyList(),
        equipment: List<Equipment> = emptyList(),
        settings: Settings = Settings(),
    ) = Input(activities, emptyList(), emptyList(), equipment, settings)

    @Test fun anExplicitBudgetIsNotRoundedAndARequestedExerciseMustBeInRealWork() {
        val facts=input(equipment=pack.equipment.map {it.copy(confirmed=true)})
        val focus=com.programmesport.SessionFocus.PUSH
        val scene=NextSportSessionBinding.of(pack,facts,now,null,75,zone=zone,focus=focus)
        assertEquals(75,scene.requestedMinutes)
        assertEquals(listOf(30,45,60,75),scene.choices.map {it.minutes})
        assertTrue(scene.selected.reasonFr,scene.selected.available)
        val shown=scene.proposal!!.plan!!
        val target=shown.steps.first {it.block==Block.MAIN && it.prepares==null}.exercise
        val targeted=NextSportSessionBinding.of(pack,facts,now,null,75,zone=zone,focus=focus,requiredExercise=target)
        assertTrue(targeted.selected.available)
        assertTrue(NextSportSessionStart.containsRequestedWork(targeted.proposal!!.plan!!,target))
        val absent=pack.exercises.first {!NextSportSessionStart.containsRequestedWork(shown,it.id)}.id
        val refused=NextSportSessionBinding.of(pack,facts,now,null,75,zone=zone,focus=focus,requiredExercise=absent)
        assertFalse(refused.selected.available)
        assertNull(refused.selected.proposal)
        assertNull(refused.selected.preview)
        assertTrue(requireNotNull(refused.selected.reasonFr).contains("travail demandé"))
        val invalid=NextSportSessionBinding.of(pack,facts,now,null,9,zone=zone)
        assertEquals(9,invalid.requestedMinutes)
        assertFalse(invalid.selected.available)
        val (run,activity)=doneRunSession()
        val unsupported=NextSportSessionBinding.of(pack,input(listOf(activity),settings=Settings(easyPace=390)),
            now,run,45,zone=zone,focus=focus)
        assertFalse(unsupported.selected.available)
        assertNull(unsupported.selected.preview)
        assertTrue(requireNotNull(unsupported.selected.reasonFr).contains("discipline"))
    }

    /** Une séance réellement faite : une série CHARGÉE et une série AU POIDS DU CORPS. */
    private fun doneSession(exercise: String, at: Long = now - 3_600_000L): Pair<Session, Activity> {
        val plan = Plan(
            "p-done", "Force", "strength",
            listOf(
                com.programmesport.Step("st-loaded", exercise, Block.MAIN, 2, 8, rest = 120, instruction = "", purpose = ""),
                com.programmesport.Step("st-body", "wall_pushup", Block.MAIN, 2, 10, rest = 60, instruction = "", purpose = ""),
            ),
        )
        val loaded = SetResult("r1", "st-loaded", exercise, Block.MAIN, 1, at, Load(LoadKind.BAR_TOTAL, 40.0, tare = 20.0), reps = 8)
        val body = SetResult("r2", "st-body", "wall_pushup", Block.MAIN, 1, at + 60_000L, Load(LoadKind.BODYWEIGHT), reps = 10)
        val session = Session("s-done", plan, at, null, stage = com.programmesport.Stage.COMPLETE,
            actual = listOf(loaded, body), done = setOf("st-loaded", "st-body"), finished = at + 1_800_000L)
        val activity = Activity("s-done", "strength", at, zone.id, 30, sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = at)),
            sets = listOf(loaded, body))
        return session to activity
    }

    /** Une sortie course réellement faite : la suite proposée est alors une course. */
    private fun doneRunSession(at: Long = now - day): Pair<Session, Activity> {
        val plan = Plan("p-run", "Course", "run", listOf(
            com.programmesport.Step("st-run", "run", Block.MAIN, 1, seconds = 1200, rest = 0, instruction = "", purpose = ""),
        ))
        val set = SetResult("rr1", "st-run", "run", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), seconds = 1200, techniqueOk = true)
        val session = Session("s-run", plan, at, null, stage = com.programmesport.Stage.COMPLETE,
            actual = listOf(set), done = setOf("st-run"), finished = at + 1_200_000L)
        val activity = Activity("s-run", "run", at, zone.id, 20,
            sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = at)), sets = listOf(set))
        return session to activity
    }

    @Test
    fun lesTroisDureesSontOffertesEtChacuneAfficineSaDureeReelle() {
        val scene = NextSportSessionBinding.of(pack, input(), now, null, 45, zone = zone)
        assertEquals(listOf(30, 45, 60), scene.choices.map { it.minutes })
        scene.choices.forEach { c ->
            assertTrue("${c.minutes} min doit être possible", c.available)
            assertNotNull("${c.minutes} min doit afficher sa durée", c.estimatedMinutes)
            assertNull(c.reasonFr)
        }
        assertEquals(45, scene.requestedMinutes)
        assertNotNull(scene.proposal)
        assertEquals(scene.proposal!!.durations!!.estimatedMinutes, scene.choices.first { it.minutes == 45 }.estimatedMinutes)
    }

    @Test
    fun chaqueDureePorteSaPropreProposition() {
        val scene = NextSportSessionBinding.of(pack, input(), now, null, 45, zone = zone)
        assertEquals(listOf(30, 45, 60), scene.variants.map { it.minutes })
        scene.variants.forEach { v ->
            assertNotNull("la durée ${v.minutes} doit avoir une proposition", v.proposal)
            assertNotNull("la durée ${v.minutes} doit avoir un contenu complet", v.preview)
            assertEquals(v.minutes, v.proposal!!.durations!!.requestedMinutes)
            assertEquals(v.estimatedMinutes, v.proposal!!.durations!!.estimatedMinutes)
        }
        // La scène demandée lit la variante demandée : une seule source, pas deux rédacteurs.
        assertEquals(45, scene.selected.minutes)
        assertEquals(scene.selected.proposal, scene.proposal)
    }

    @Test
    fun leRealiseEstDitSansInventerNiReserveNiEffort() {
        val (session, activity) = doneSession("squat")
        val scene = NextSportSessionBinding.of(pack, input(listOf(activity)), now, session, 45, zone = zone)
        val done = scene.doneSummaryFr
        assertNotNull(done)
        assertTrue(done!!, done.contains("2 séries faites sur 4"))
        assertTrue(done, done.contains("poids du corps"))
        // Ni la réserve ni l'effort ne sont déduits : ils n'ont pas été déclarés.
        assertTrue(done, done.contains("effort ressenti non noté"))
    }

    @Test
    fun leResumeNeDitPasQueLEffortEstAbsentQuandIlEstDeclare() {
        val (original, activity) = doneSession("squat")
        val withEffort = original.copy(actual = original.actual.map { it.copy(rpe = 7.0) })
        val effortKnown = NextSportSessionBinding.of(pack, input(listOf(activity.copy(sets = withEffort.actual))),
            now, withEffort, 45, zone = zone).doneSummaryFr!!
        assertFalse(effortKnown, effortKnown.contains("effort ressenti non noté"))
        assertTrue(withEffort.actual.all { it.rir == null })
        assertTrue(withEffort.actual.all { it.rpe == 7.0 })
        val withReserve = original.copy(actual = original.actual.map { it.copy(rir = 3) })
        val reserveKnown = NextSportSessionBinding.of(pack, input(listOf(activity.copy(sets = withReserve.actual))),
            now, withReserve, 45, zone = zone).doneSummaryFr!!
        assertTrue(reserveKnown, reserveKnown.contains("effort ressenti non noté"))
        assertTrue(withReserve.actual.all { it.rir == 3 })
        assertTrue(withReserve.actual.all { it.rpe == null })
    }

    @Test
    fun leContenuReprendLesChargesEtLesAlluresDuMoteur() {
        val (session, activity) = doneSession("squat")
        val scene = NextSportSessionBinding.of(pack, input(listOf(activity)), now, session, 45, zone = zone)
        val preview = scene.preview
        assertNotNull("la séance proposée doit avoir un contenu complet", preview)
        assertTrue(preview!!.blocks.isNotEmpty())
        // Chaque étape porte sa dose ET sa charge : rien n'est résumé au point de perdre la précision.
        preview.blocks.flatMap { it.steps }.forEach { step ->
            assertTrue(step.prescription.doseFr.isNotBlank())
            assertTrue(step.prescription.loadFr.isNotBlank())
        }
        // Sans matériel ni exposition, le POIDS DU CORPS est nommé explicitement — jamais un 0 kg
        // ni une charge devinée.
        val loads = preview.blocks.flatMap { it.steps }.map { it.prescription.loadFr }
        assertTrue("poids du corps non nommé : $loads", loads.any { it.contains("Poids du corps") })
        assertTrue("convention de charge absente : $loads", loads.all { it.isNotBlank() })
    }

    @Test
    fun uneChargeRepriseDUneExpositionReelleGardeSaConvention() {
        // Une exposition RÉELLE avec des haltères : 2 × 12 kg, 12 kg par main.
        // Les haltères sont confirmés ET la masse 12 kg y est disponible : sans cela, aucune
        // charge ne peut être reprise d'une exposition.
        val dumbbells = pack.equipment.first { it.id == "dumbbells" }
            .copy(confirmed = true, values = listOf(12.0))
        val at = now - day
        val set = SetResult("r-db", "st", "squat", Block.MAIN, 1, at, Load(LoadKind.PAIR, 12.0, equipment = "dumbbells"), reps = 10, techniqueOk = true)
        val activity = Activity("a-db", "strength", at, zone.id, 20,
            sources = listOf(Source(Origin.MEASURED, "Programme Sport", at = at)), sets = listOf(set))
        val scene = NextSportSessionBinding.of(
            pack,
            input(listOf(activity), equipment = listOf(dumbbells)),
            now, null, 45, zone = zone,
        )
        assertNotNull("la séance doit être proposée : ${scene.proposal?.blockers}", scene.preview)
        val loads = scene.preview!!.blocks.flatMap { it.steps }.map { it.prescription.loadFr }
        // La convention de la paire est dite : deux charges, et le chiffre par main.
        assertTrue("convention de la paire absente : $loads", loads.any { it.contains("par main") })
        assertTrue("la charge n'est pas reprise : $loads", loads.any { it.contains("12") })
    }

    @Test
    fun laCourseSansReferenceNePresentePasDAllureInventee() {
        val (session, activity) = doneRunSession()
        val scene = NextSportSessionBinding.of(pack, input(listOf(activity)), now, session, 30, zone = zone)
        assertNotNull(scene.proposal)
        assertEquals(SessionKind.RUN, scene.proposal!!.kind)
        // La prudence du moteur est reprise telle quelle : un repère, jamais une performance supposée.
        assertTrue(
            "la prudence doit être dite : ${scene.notices}",
            scene.notices.any { it.contains("prudent") || it.contains("aucune allure enregistrée") }
                || scene.reasons.any { it.contains("prudent") || it.contains("aucune allure enregistrée") },
        )
        // La séance porte bien une allure CHIFFRÉE : elle n'est jamais laissée en suspens.
        val paces = scene.preview!!.blocks.flatMap { it.steps }.mapNotNull { it.prescription.paceFr }
        assertTrue("une course prescrite porte une allure chiffrée : $paces", paces.isNotEmpty())
    }

    @Test
    fun laCourseAvecAllureDeclareeReprendLeChiffreDeclare() {
        val (session, activity) = doneRunSession()
        val scene = NextSportSessionBinding.of(
            pack, input(listOf(activity), settings = Settings(easyPace = 390)), now, session, 30, zone = zone,
        )
        val paces = scene.preview!!.blocks.flatMap { it.steps }.mapNotNull { it.prescription.paceFr }
        assertTrue("l'allure déclarée doit être reprise : $paces", paces.any { it.contains("6:30") })
    }

    @Test
    fun unJournalVideNeProduitNiChangementNiFaitInvent() {
        val scene = NextSportSessionBinding.of(pack, input(), now, null, 45, zone = zone)
        assertTrue("sans séance, rien n'est comparé", scene.changes.isEmpty())
        assertNull("sans séance, rien n'est résumé", scene.doneSummaryFr)
        assertNull("sans mesure, la durée observée reste inconnue", scene.proposal!!.durations!!.observedMinutes)
    }

    @Test
    fun lEcartEstDitEtNEstJamaisComble() {
        val scene = NextSportSessionBinding.of(pack, input(), now, null, 60, zone = zone)
        val proposal = scene.proposal!!
        assertNotNull("l'écart doit être dit", scene.gapFr)
        assertTrue(scene.gapFr!!.contains("60 min demandées"))
        val durations = proposal.durations!!
        val gapFr = scene.gapFr
        assertTrue("l'écart dit la durée réellement produite", gapFr!!.contains("environ ${durations.estimatedMinutes} min en tout"))
        // Le reliquat n'est pas comblé : la durée affichée reste celle du contenu réel.
        assertEquals(
            com.programmesport.PlanDurationPresentation.minutes(proposal.plan!!),
            durations.estimatedMinutes,
        )
    }

    @Test
    fun laSeanceObserveeResteInconnueSansHorlogeProuvee() {
        val (session, activity) = doneSession("squat")
        val scene = NextSportSessionBinding.of(pack, input(listOf(activity)), now, session, 45, zone = zone)
        assertNull("une séance sans mesure n'a pas de durée observée", scene.observedMinutes)
        assertNull(scene.proposal!!.durations!!.observedMinutes)
    }

    @Test
    fun laDisciplineSuivanteSuitLaSeanceQuiVient() {
        val runPlan = Plan("p-run", "Course", "run", listOf(
            com.programmesport.Step("st-run", "run", Block.MAIN, 1, seconds = 1200, rest = 0, instruction = "", purpose = ""),
        ))
        val run = Session("s-run", runPlan, now - day, null, stage = com.programmesport.Stage.COMPLETE, finished = now - day + 1_200_000L)
        assertEquals(com.programmesport.SessionKind.RUN, NextSportSession.kindOf(run))
        val scene = NextSportSessionBinding.of(pack, input(), now, run, 30, zone = zone)
        assertEquals(com.programmesport.SessionKind.RUN, scene.proposal!!.kind)
    }
    @Test fun typedPreviewIdsKeepEveryEngineFieldAndAllThreeBudgetsDistinct() {
        val facts=input()
        val scene=NextSportSessionBinding.of(pack,facts,now,null,45,zone=zone)
        assertEquals(3,scene.variants.map {it.proposal!!.plan!!.id}.toSet().size)
        scene.variants.forEach {variant ->
            val raw=NextSportSession.propose(pack,facts,now,variant.minutes).plan!!
            val shown=variant.proposal!!.plan!!
            assertEquals("next-sport-strength-${variant.minutes}-$now",shown.id)
            assertEquals(raw.copy(id=shown.id),shown)
            assertEquals(com.programmesport.PlanDurationPresentation.minutes(raw),variant.estimatedMinutes)
        }
    }

}
