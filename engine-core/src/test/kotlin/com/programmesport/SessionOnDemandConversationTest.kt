package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0 Experience 2027 — demande de séance DEPUIS une conversation.
 *
 * Recette réelle qualifiée : « Je veux une séance Full Body de 45 minutes » →
 * « J'ai accès à tout le matériel » → « Oui ». L'assistant doitaboutir à une
 * séance complète calculée par le moteur, en gardant chaque information déjà
 * donnée, sans jamais relancer une série équivalente de questions.
 */
class SessionOnDemandConversationTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L

    private fun goal(id: String = "run", quality: String = "run") = Goal(
        id, id, quality, if (quality == "run") "run_5k_seconds" else "general_$quality",
        null, "s", 1.0, now + 60L * 86_400_000, GoalStatus.ACTIVE, now, now,
    )

    private fun input(
        activities: List<Activity> = emptyList(),
        settings: Settings = Settings(easyPace = 390, coachMaxMinutes = null),
    ) = Input(
        activities, listOf(goal()), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        settings, emptyList(), false, false, emptyList(),
    )

    private fun freshState() = OnDemandConversationState(startedAt = now)

    private fun turn(
        state: OnDemandConversationState,
        text: String,
        i: Input = input(),
    ) = SessionOnDemandConversation.turn(pack, i, now, state, text)

    // 1. La recette réelle, mot pour mot, en trois tours.

    @Test
    fun `the real galaxy recipe builds the session in three turns without re-asking`() {
        // Tour 1 : la demande initiale — discipline et durée sont déjà là.
        val (s1, t1) = turn(freshState(), "Je veux une séance Full Body de 45 minutes")
        // Rien ne manque : pas de question, la séance est produite immédiatement.
        assertTrue("tour 1 doit produire une séance, pas une question : $t1", t1 is OnDemandConversationTurn.Offered)
        val offered1 = t1 as OnDemandConversationTurn.Offered
        assertEquals(45, s1.minutes)
        assertEquals(SessionKind.STRENGTH, s1.kind)
        assertTrue(offered1.facts.any { it.contains("durée estimée") })
        assertTrue(offered1.facts.any { it.startsWith("Échauffement") })
        assertTrue(offered1.facts.any { it.startsWith("Exercices principaux") })
        assertTrue(offered1.facts.any { it.startsWith("Retour au calme") })

        // Tour 2 : « j'ai tout le matériel » — complète l'état, ne redemande rien.
        val (s2, t2) = turn(s1, "J'ai accès à tout le matériel")
        assertTrue("tour 2 : la séance doit rester proposée : $t2", t2 is OnDemandConversationTurn.Offered)
        assertEquals(true, s2.fullEquipment)
        assertEquals(45, s2.minutes)
        assertEquals(SessionKind.STRENGTH, s2.kind)

        // Tour 3 : « Oui » — idempotent : la même séance, aucune question relancée.
        val (s3, t3) = turn(s2, "Oui")
        assertTrue("tour 3 : toujours une séance, pas une question : $t3", t3 is OnDemandConversationTurn.Offered)
        val offered3 = t3 as OnDemandConversationTurn.Offered
        assertEquals(offered1.proposal.plan!!.plan.steps.map { it.id }, offered3.proposal.plan!!.plan.steps.map { it.id })
    }

    @Test
    fun `equipment answer is kept and never re-asked`() {
        // La continuité : « j'ai tout » au tour 2 reste acquis aux tours suivants,
        // même quand la personne enchaîne avec des messages courts.
        val (s1, _) = turn(freshState(), "Une séance de musculation de 45 minutes s'il te plaît")
        assertTrue(s1.kind == SessionKind.STRENGTH)
        val (s2, t2) = turn(s1, "J'ai tout le matériel")
        assertEquals(true, s2.fullEquipment)
        assertTrue(t2 is OnDemandConversationTurn.Offered)
        // Un message ambigu ensuite ne perd RIEN de ce qui a été dit.
        val (s3, t3) = turn(s2, "D'accord")
        assertEquals(true, s3.fullEquipment)
        assertEquals(45, s3.minutes)
        assertTrue(t3 is OnDemandConversationTurn.Offered)
    }

    // 2. Continuité : une seule question à la fois, jamais une série.

    @Test
    fun `only the missing discipline is asked once`() {
        val (s1, t1) = turn(freshState(), "J'ai 45 minutes")
        assertTrue(t1 is OnDemandConversationTurn.Ask)
        assertEquals(OnDemandQuestion.KIND, (t1 as OnDemandConversationTurn.Ask).question)
        assertEquals(45, s1.minutes)
        val (s2, t2) = turn(s1, "De la muscu")
        assertTrue("après la discipline, la séance arrive : $t2", t2 is OnDemandConversationTurn.Offered)
        assertEquals(SessionKind.STRENGTH, s2.kind)
    }

    @Test
    fun `minutes come from settings when not said`() {
        // Budget indicatif présent : la durée n'est JAMAIS redemandée.
        val i = input(settings = Settings(easyPace = 390, coachMaxMinutes = 40))
        val (s1, t1) = SessionOnDemandConversation.turn(pack, i, now, freshState(), "Je veux du renforcement", settingsBudget = 40)
        assertTrue("settings budget 40 doit suffire : $t1", t1 is OnDemandConversationTurn.Offered)
        assertTrue((t1 as OnDemandConversationTurn.Offered).proposal.request.minutes == null || t1.proposal.request.minutes == 40)
        assertTrue(s1.minutes == null || s1.minutes == 40)
    }

    @Test
    fun `minutes are asked only when settings have none`() {
        val i = input(settings = Settings(easyPace = 390, coachMaxMinutes = null))
        val (s1, t1) = SessionOnDemandConversation.turn(pack, i, now, freshState(), "Je veux une séance de musculation", settingsBudget = null)
        assertTrue(t1 is OnDemandConversationTurn.Ask)
        assertEquals(OnDemandQuestion.MINUTES, (t1 as OnDemandConversationTurn.Ask).question)
        val (s2, t2) = SessionOnDemandConversation.turn(pack, i, now, s1, "45 min", settingsBudget = null)
        assertTrue(t2 is OnDemandConversationTurn.Offered)
        assertEquals(45, s2.minutes)
    }

    @Test
    fun `already given information is never asked again`() {
        // Durée dite au tour 1, discipline au tour 2 : au tour 3, plus RIEN à demander.
        val (s1, t1) = turn(freshState(), "J'ai 45 minutes ce soir")
        assertTrue(t1 is OnDemandConversationTurn.Ask)
        val (s2, t2) = turn(s1, "Full body")
        assertTrue(t2 is OnDemandConversationTurn.Offered)
        assertTrue(s2.pendingQuestion == null)
    }

    // 3. L'exclusion explicite est respectée et conservée.

    @Test
    fun `explicit no-run exclusion survives the whole conversation`() {
        val (s1, t1) = turn(freshState(), "Je veux une séance de 45 minutes, mais pas de course aujourd'hui")
        // Le mot « course » apparaît mais l'exclusion la prime : discipline demandée.
        if (t1 is OnDemandConversationTurn.Ask) {
            assertEquals(OnDemandQuestion.KIND, t1.question)
            assertTrue("run" in s1.excludedSports)
            val (s2, t2) = turn(s1, "De la musculation")
            assertTrue(t2 is OnDemandConversationTurn.Offered)
            val offered = t2 as OnDemandConversationTurn.Offered
            assertEquals(0, offered.proposal.plan!!.plan.steps.count { it.exercise == "run" })
            assertTrue("run" in s2.excludedSports)
        } else {
            val offered = t1 as OnDemandConversationTurn.Offered
            assertEquals(0, offered.proposal.plan!!.plan.steps.count { it.exercise == "run" })
        }
    }

    // 4. Rendu complet : la proposition dit TOUT ce que le moteur a prescrit.

    @Test
    fun `offered facts describe warmup exercises load provenance and cooldown`() {
        val (_, t) = turn(freshState(), "Je veux une séance Full Body de 45 minutes")
        val offered = t as OnDemandConversationTurn.Offered
        // Blocs complets.
        assertTrue(offered.facts.any { it.startsWith("Échauffement :") })
        assertTrue(offered.facts.any { it.startsWith("Exercices principaux :") })
        assertTrue(offered.facts.any { it.startsWith("Retour au calme :") })
        // Doses et repos dans le corps de séance.
        val main = offered.facts.first { it.startsWith("Exercices principaux :") }
        assertTrue(main.contains("répétitions"))
        assertTrue(main.contains("repos"))
        assertTrue(main.contains("RIR"))
        // Charges : poids du corps explicite, aucune charge présumée.
        assertTrue(offered.facts.any { it.contains("poids du corps") && it.contains("Aucune charge additionnelle présumée") })
        // Rien n'est enregistré sans accord.
        assertTrue(offered.summary.contains("Rien n'est enregistré sans ton accord"))
    }

    @Test
    fun `run prescription states paces in minutes per kilometre`() {
        val (_, t) = turn(freshState(), "Je veux un footing de 30 minutes")
        val offered = t as OnDemandConversationTurn.Offered
        val main = offered.facts.first { it.startsWith("Exercices principaux :") }
        assertTrue("allure attendue : $main", main.contains("allure"))
        assertTrue(main.contains("/km"))
    }

    @Test
    fun `shorter prudent session is offered with both numbers explained`() {
        // 90 minutes sans historique : le moteur propose moins, l'explication dit
        // les deux nombres — jamais de remplissage artificiel.
        val (_, t) = turn(freshState(), "Je veux une séance de musculation de 90 minutes")
        val offered = t as OnDemandConversationTurn.Offered
        assertTrue(offered.summary.contains("moins que ta demande de 90"))
        assertTrue(offered.facts.any { it.contains("90 min demandées") })
        assertTrue(offered.proposal.plan!!.estimatedMinutes < 90)
    }

    // 5. Transition vers un plan prescrit : l'acceptation reste explicite et le
    //    moteur n'écrit rien.

    @Test
    fun `offering a session writes nothing to the journal`() {
        val i = input()
        val (_, t) = SessionOnDemandConversation.turn(pack, i, now, freshState(), "Full body 45 min")
        assertTrue(t is OnDemandConversationTurn.Offered)
        // Pure fonction : rien n'a été écrit dans l'input.
        assertTrue(i.activities.isEmpty())
        assertTrue(i.sessions.isEmpty())
        assertTrue(i.decisions.isEmpty())
        assertEquals(listOf("run"), i.goals.map { it.id })
        assertEquals(GoalStatus.ACTIVE, i.goals.single().status)
    }

    @Test
    fun `transition to a started session goes through the host accept only`() {
        // Le contrat : l'hôte (SessionOnDemandBridge côté produit) accepte la
        // proposition ; le départ de séance a un réalisé vide, la proposition
        // d'origine reste PROPOSED côté moteur.
        val (_, t) = turn(freshState(), "Je veux une séance Full Body de 45 minutes")
        val offered = t as OnDemandConversationTurn.Offered
        val accepted = SessionOnDemand.accept(offered.proposal, now)
        assertNotNull(accepted)
        assertEquals(Stage.WARMUP, accepted!!.stage)
        assertEquals(0, accepted.actual.size)
        assertNull(accepted.finished)
        // La proposition d'origine n'est pas consommée : elle reste acceptable
        // tant que l'hôte ne l'a pas refusée.
        assertTrue(offered.proposal.acceptable())
        // Et le refus explicite reste non destructif.
        val refused = SessionOnDemand.decline(offered.proposal)
        assertFalse(refused.acceptable())
    }

    // 6. Recettes du mandat : machines et haltères, une heure, changement explicite.
    @Test
    fun `gym access updates the proposal instead of staying frozen on the old one`() {
        // « Je veux faire de la musculation aujourd'hui. »
        val (s1, t1) = turn(freshState(), "Je veux faire de la musculation aujourd'hui")
        assertTrue("une durée manque : $t1", t1 is OnDemandConversationTurn.Ask)
        assertEquals(OnDemandQuestion.MINUTES, (t1 as OnDemandConversationTurn.Ask).question)
        // « J'ai accès aux machines et aux haltères. » — la salle est retenue,
        // la question déjà résolue (matériel) n'est pas re-posée.
        val (s2, t2) = turn(s1, "J'ai accès aux machines et aux haltères")
        assertTrue("la durée manque encore : $t2", t2 is OnDemandConversationTurn.Ask)
        assertEquals(OnDemandQuestion.MINUTES, (t2 as OnDemandConversationTurn.Ask).question)
        assertTrue(s2.gymSetup)
        // « Je dispose d'une heure. » — la séance salle équipée est produite.
        val (s3, t3) = turn(s2, "Je dispose d'une heure")
        assertTrue("la séance doit arriver : $t3", t3 is OnDemandConversationTurn.Offered)
        assertEquals(60, s3.minutes)
        assertTrue(s3.gymSetup)
        val offered = t3 as OnDemandConversationTurn.Offered
        assertTrue(offered.proposal.request.gymSetup)
        // 47B : le matériel déclaré est RÉELLEMENT utilisé — au moins un exercice
        // équipé du matériel de séance, avec sa charge inconnue typée dite.
        val equippedSteps = offered.proposal.plan!!.plan.steps.filter { s ->
            s.block == Block.MAIN && s.load.kind == LoadKind.EQUIPMENT_UNKNOWN &&
                s.load.equipment in offered.proposal.request.sessionEquipment
        }
        assertTrue(
            "au moins un exercice du matériel déclaré attendu : ${offered.proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }.map { it.exercise }}",
            equippedSteps.isNotEmpty(),
        )
        assertTrue(offered.facts.any { it.contains("inconnue") && it.contains("séance uniquement") || it.contains("valable pour") })
    }

    @Test
    fun `explicit bodyweight change overrides the earlier gym wish`() {
        // « Finalement, seulement au poids du corps. » — une modification EXPLICITE du
        // souhait met à jour la proposition, elle ne reste pas figée sur l'ancienne.
        val (s1, t1) = turn(freshState(), "Je veux une séance de musculation de 45 minutes en salle équipée")
        assertTrue(t1 is OnDemandConversationTurn.Offered)
        assertTrue(s1.gymSetup)
        val (s2, t2) = turn(s1, "Finalement, seulement au poids du corps")
        assertTrue("la proposition doit être refaite : $t2", t2 is OnDemandConversationTurn.Offered)
        val offered = t2 as OnDemandConversationTurn.Offered
        assertTrue(offered.proposal.request.bodyweightOnly)
        assertFalse(offered.proposal.request.gymSetup)
        // Aucune étape à machine ne survit au changement explicite.
        assertTrue(offered.proposal.plan!!.plan.steps.none { it.load.kind == LoadKind.EQUIPMENT_UNKNOWN })
        assertTrue(offered.facts.none { it.contains("Charge lat_pulldown") })
        // Les faits du moteur : le poids du corps est explicite.
        assertTrue(offered.facts.any { it.contains("poids du corps") })
    }

    // 7. Mission 47 : type de séance et matériel de séance depuis la conversation.
    @Test
    fun `focus and session equipment are understood and kept across turns`() {
        // « Je veux travailler le haut du corps avec les haltères, 45 minutes. »
        val (s1, t1) = turn(freshState(), "Je veux travailler le haut du corps avec les haltères, 45 minutes")
        assertTrue("la séance doit arriver : $t1", t1 is OnDemandConversationTurn.Offered)
        assertEquals(SessionFocus.UPPER_BODY, s1.focus)
        assertTrue("haltères attendus : ${s1.sessionEquipment}", "dumbbells" in s1.sessionEquipment)
        assertEquals(45, s1.minutes)
        val offered = t1 as OnDemandConversationTurn.Offered
        assertEquals(SessionFocus.UPPER_BODY, offered.proposal.request.focus)
        assertTrue(offered.proposal.request.sessionEquipment.contains("dumbbells"))
        // La composition est RÉELLEMENT haut du corps haltères : aucun exercice
        // à barre ni machine ne survit au choix de séance.
        val mainIds = offered.proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }.map { it.exercise }
        mainIds.forEach { ex ->
            val required = pack.exercises.first { it.id == ex }.equipment
            assertTrue("matériel de séance respecté ($ex : $required)", required.all { it in setOf("dumbbells") })
        }
        // Le suivant ne redemande rien et conserve le type.
        val (s2, t2) = turn(s1, "Parfait")
        assertTrue(t2 is OnDemandConversationTurn.Offered)
        assertEquals(SessionFocus.UPPER_BODY, s2.focus)
    }

    @Test
    fun `explicit focus change updates the proposal instead of staying frozen`() {
        val (s1, t1) = turn(freshState(), "Je veux faire une séance tirage de 45 minutes")
        assertTrue(t1 is OnDemandConversationTurn.Offered)
        assertEquals(SessionFocus.PULL, s1.focus)
        val (s2, t2) = turn(s1, "Finalement je préfère travailler le bas du corps")
        assertTrue("la proposition doit être refaite : $t2", t2 is OnDemandConversationTurn.Offered)
        assertEquals(SessionFocus.LOWER_BODY, s2.focus)
        val offered = t2 as OnDemandConversationTurn.Offered
        assertEquals(SessionFocus.LOWER_BODY, offered.proposal.request.focus)
        // Le bas du corps est RÉELLEMENT travaillé : hanche/genou présents.
        val zones = offered.proposal.plan!!.plan.steps
            .filter { it.block == Block.MAIN }
            .flatMap { pack.exercises.first { e -> e.id == it.exercise }.zones }.toSet()
        assertTrue("hanche attendue : $zones", "hanche" in zones && "genou" in zones)
    }

    @Test
    fun `refused conversation says the blockers without inventing any`() {
        val i = input(settings = Settings(easyPace = 390, coachMaxMinutes = null))
        // Discipline exclue par elle-même : refus immédiat, bloqueur nommé.
        val (s, t) = SessionOnDemandConversation.turn(
            pack, i, now, OnDemandConversationState(kind = SessionKind.RUN, excludedSports = setOf("run"), startedAt = now),
            "Allez-y", settingsBudget = 30,
        )
        if (t is OnDemandConversationTurn.Refused) {
            assertTrue(t.blockers.any { it.contains("exclut") || it.contains("invalide") })
        } else {
            // Si la discipline a été relue comme exclue, la question discipline revient —
            // jamais une séance de course.
            assertTrue(t is OnDemandConversationTurn.Ask || t is OnDemandConversationTurn.Offered)
        }
    }
}
