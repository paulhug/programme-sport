package com.programmesport.experience.training

import com.programmesport.Load
import com.programmesport.LoadKind
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * « Changer ma séance » étendu (CV-SEANCE-3, 4, 7, 8) sur un catalogue de DÉMONSTRATION construit comme le raccord le
 * fera : les refus prévisibles viennent de `OnDemandWords.refusal`, les confirmations et le matériel de l'hôte.
 */
class SessionSwitchJourneyTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-18T16:00:00Z").toEpochMilli()
    private val lucLeger = Instant.parse("2026-10-03T08:00:00Z").toEpochMilli()

    private fun refused(cause: OnDemandRefusal2027, ctx: RefusalContext2027 = RefusalContext2027()) =
        OnDemandWords.refusal(listOf(Refusal2027(cause, engineText = "texte du moteur")), ctx)

    private fun catalogue(hasLucLeger: Boolean, savedEquipment: List<String> = emptyList(), stationaryBike: Boolean = false, hyroxGoal: Boolean = false) = listOf(
        SwitchSport(SwitchOption("strength", "Musculation"), emptyList(), listOf(20, 30, 45, 60, 90),
            practices = listOf(
                SwitchPractice(SwitchOption("strength", "Musculation"), listOf(SwitchOption("full", "Full Body"), SwitchOption("upper", "Haut du corps"))),
                SwitchPractice(SwitchOption("calisthenics", "Calisthenics"), listOf(SwitchOption("full", "Full Body"))),
            ),
            equipment = SwitchEquipment(savedEquipment, listOf(SwitchOption("dumbbells", "Paire d'haltères"), SwitchOption("kettlebell", "Kettlebell"))),
            otherMinutes = 15..120),
        SwitchSport(SwitchOption("run", "Course"), listOf(
            SwitchOption("easy", "Course facile"),
            SwitchOption("vma", "VMA", refusal = if (hasLucLeger) null else refused(OnDemandRefusal2027.RUN_TEST_MISSING, RefusalContext2027(cooperInHistory = true))),
            SwitchOption("long", "Sortie longue", OnDemandWords.LONG_RUN_CHIP_FR,
                refusal = refused(OnDemandRefusal2027.LONG_RUN_BASE_MISSING, RefusalContext2027(longestConfirmedRunMinutes = 32))),
        ), listOf(30, 45, 60)),
        SwitchSport(SwitchOption("bike", OnDemandWords.INDOOR_BIKE_FR), listOf(SwitchOption("endurance", "Endurance"), SwitchOption("intervals", "Fractionné")),
            listOf(30, 45, 60), confirmation = SwitchConfirmation(OnDemandConfirmation2027.INDOOR_BIKE, "J'ai un vélo d'appartement ou un home-trainer sous la main",
                "Cochez le vélo d'intérieur pour voir la séance.", preChecked = stationaryBike, elsewhereFr = "Pour une sortie dehors : Outdoor")),
        SwitchSport(SwitchOption("swim", "Natation"), listOf(SwitchOption("endurance", "Endurance")), listOf(30, 45),
            confirmation = SwitchConfirmation(OnDemandConfirmation2027.SUPERVISED_POOL, "Je nage aujourd'hui dans une piscine surveillée",
                "Cochez la piscine surveillée pour voir la séance.")),
        SwitchSport(SwitchOption("hyrox", "HYROX", refusal = if (hyroxGoal) null else refused(OnDemandRefusal2027.HYROX_NO_GOAL)),
            listOf(SwitchOption("goal", "Séance de l'objectif")), listOf(45, 60)),
    )

    private fun go(sports: List<SwitchSport>, vararg intents: SwitchIntent, checked: Boolean = false): SwitchChoice =
        intents.fold(SwitchChoice()) { c, i -> SessionSwitch.on(sports, c, i, checked)!! }

    @Test fun vmaWithAnAdmissibleReferenceReachesAProposalNamedVmaWithItsTestDate() {
        val sports = catalogue(hasLucLeger = true)
        val c = go(sports, SwitchIntent.Tile("run"), SwitchIntent.Tile("vma"), SwitchIntent.Tile("45"))
        val request = OnDemandRequest2027(OnDemandKind2027.RUN, 45, runKind = OnDemandRunKind2027.VMA)
        val title = OnDemandWords.sessionTitleFr(request)
        assertEquals("Course · VMA", title)
        assertFalse("une VMA ne s'appelle jamais « Course facile »", "facile" in title)
        val know = OnDemandWords.lines(OnDemandReport2027(request, 44, 45, paceTestAt = lucLeger), zone, now)
        val s = SessionSwitch.scene(sports, c, SwitchProposal.Ready(title, 44, null, listOf("Échauffement", "VMA", "Retour au calme"),
            listOf("Course · VMA · 8 × 1 min · 4:10 /km"), know = know), null)
        assertEquals(SwitchStep.PROPOSAL, s.step)
        assertTrue(s.canStart)
        assertEquals("Allures tirées de ton test Luc Léger du 3 oct.", know.linesFr.first())
        assertEquals("l'écart avec la durée choisie suit, une seule fois", "Plus courte que tes 45 min : la séance s'arrête à ce que ton historique justifie.", know.linesFr[1])
        assertEquals("Course · VMA · 45 min", s.crumbFr)
    }

    @Test fun vmaWithoutReferenceSaysWhyAtOnceWithTheTestAndAnEasyRunInstead() {
        val sports = catalogue(hasLucLeger = false)
        val c = go(sports, SwitchIntent.Tile("run"), SwitchIntent.Tile("vma"))
        val s = SessionSwitch.scene(sports, c, null, "Haut du corps")
        assertEquals(SwitchStep.REFUSED, s.step)
        assertEquals("Pas de séance guidée pour l'instant", s.questionFr)
        val r = s.refusal!!
        assertTrue(r.linesFr.single().startsWith("Ces séances demandent un test Luc Léger valide de moins de 28 jours ou un test de Cooper valide de moins de 8 semaines."))
        assertTrue("le Cooper est dit, sans servir d'allure", r.linesFr.single().contains("Cooper"))
        assertEquals(listOf(OnDemandAction2027.TAKE_LUC_LEGER, OnDemandAction2027.SEE_EASY_RUN), r.actions.map { it.action })
        assertTrue("prévisible : ni durée ni proposition", r.predictable)
        assertNull(s.proposal); assertFalse(s.canStart)
        assertEquals("Garder « Haut du corps »", s.keepFr)
        // Retour : le type se choisit de nouveau, la course reste choisie.
        val back = SessionSwitch.on(sports, c, SwitchIntent.Back)!!
        assertEquals(SwitchStep.TYPE, SessionSwitch.step(sports, back))
        assertEquals("run", back.sport)
    }

    @Test fun swimmingNeverStartsWithoutAnExplicitSupervisedPool() {
        val sports = catalogue(hasLucLeger = true)
        val c = go(sports, SwitchIntent.Tile("swim"))
        val s = SessionSwitch.scene(sports, c, null, null)
        assertEquals("un seul type : l'étape est passée", SwitchStep.CONFIRM, s.step)
        val box = s.confirm!!
        assertFalse("jamais cochée d'office", box.checked)
        assertFalse(box.continueEnabled)
        assertEquals("Cochez la piscine surveillée pour voir la séance.", box.requiredFr)
        // « Continuer » sans case : rien ne bouge.
        assertEquals(SwitchStep.CONFIRM, SessionSwitch.step(sports, SessionSwitch.on(sports, c, SwitchIntent.Continue, confirmChecked = false)!!))
        val ok = SessionSwitch.on(sports, c, SwitchIntent.Continue, confirmChecked = true)!!
        assertEquals(SwitchStep.DURATION, SessionSwitch.step(sports, ok))
        assertEquals(true, ok.confirmed)
        val scope = OnDemandWords.scopeFr(setOf(OnDemandConfirmation2027.SUPERVISED_POOL), emptyList())!!
        assertTrue("la portée est dite : cette séance seulement", scope.contains("cette séance"))
        assertEquals("Fermer sans commencer", s.keepFr)
    }

    @Test fun indoorBikeAsksUnlessTheBikeIsConfirmedAndPointsOutdoorsForARide() {
        val ask = catalogue(hasLucLeger = true, stationaryBike = false)
        var c = go(ask, SwitchIntent.Tile("bike"), SwitchIntent.Tile("intervals"))
        var s = SessionSwitch.scene(ask, c, null, null)
        assertEquals(SwitchStep.CONFIRM, s.step)
        assertEquals("Pour une sortie dehors : Outdoor", s.confirm!!.elsewhereFr)
        val known = catalogue(hasLucLeger = true, stationaryBike = true)
        c = go(known, SwitchIntent.Tile("bike"), SwitchIntent.Tile("intervals"))
        s = SessionSwitch.scene(known, c, null, null)
        assertEquals("vélo confirmé dans le matériel : la case est déjà cochée, l'étape passe", SwitchStep.DURATION, s.step)
        assertEquals("Vélo d'intérieur · fractionné", OnDemandWords.sessionTitleFr(OnDemandRequest2027(OnDemandKind2027.BIKE, multisportKind = OnDemandMultisportKind2027.INTERVALS)))
    }

    @Test fun strengthWithoutSavedEquipmentSaysSoAndOnSiteListsWhatIsAtHand() {
        val sports = catalogue(hasLucLeger = true, savedEquipment = emptyList())
        var c = go(sports, SwitchIntent.Tile("strength"))
        assertEquals(SwitchStep.PRACTICE, SessionSwitch.step(sports, c))
        c = go(sports, SwitchIntent.Tile("strength"), SwitchIntent.Tile("strength"), SwitchIntent.Tile("upper"), SwitchIntent.Tile("45"))
        var s = SessionSwitch.scene(sports, c, null, null)
        assertEquals(SwitchStep.EQUIPMENT, s.step)
        val saved = s.tiles.single { it.id == SessionSwitch.SAVED_EQUIPMENT_ID }
        assertFalse(saved.enabled); assertEquals("Aucun matériel enregistré", saved.detailFr)
        c = SessionSwitch.on(sports, c, SwitchIntent.Tile(SessionSwitch.ON_SITE_ID))!!
        s = SessionSwitch.scene(sports, c, null, null)
        assertEquals(SessionSwitch.ON_SITE_INTRO_FR, s.onSite!!.introFr)
        assertEquals(listOf("Paire d'haltères", "Kettlebell"), s.onSite!!.items.map { it.titleFr })
        c = SessionSwitch.on(sports, c, SwitchIntent.ToggleOnSite("dumbbells"))!!
        c = SessionSwitch.on(sports, c, SwitchIntent.Continue)!!
        s = SessionSwitch.scene(sports, c, SwitchProposal.Preparing, null)
        assertEquals(SwitchStep.PROPOSAL, s.step)
        assertEquals(setOf("dumbbells"), c.onSite)
        assertEquals("Musculation · Haut du corps · 45 min · Matériel sur place", s.crumbFr)
        // Avec du matériel enregistré, la tuile s'ouvre et le nomme.
        val withSaved = catalogue(hasLucLeger = true, savedEquipment = listOf("Barre", "Banc"))
        val s2 = SessionSwitch.scene(withSaved, go(withSaved, SwitchIntent.Tile("strength"), SwitchIntent.Tile("calisthenics"), SwitchIntent.Tile("30")), null, null)
        assertTrue(s2.tiles.single { it.id == SessionSwitch.SAVED_EQUIPMENT_ID }.enabled)
        assertEquals("Barre · Banc", s2.tiles.single { it.id == SessionSwitch.SAVED_EQUIPMENT_ID }.detailFr)
    }

    @Test fun hyroxWithoutAGoalOffersToCreateOne() {
        val sports = catalogue(hasLucLeger = true, hyroxGoal = false)
        val s = SessionSwitch.scene(sports, go(sports, SwitchIntent.Tile("hyrox")), null, null)
        assertEquals(SwitchStep.REFUSED, s.step)
        assertEquals(listOf("Les séances HYROX suivent ton objectif HYROX."), s.refusal!!.linesFr)
        assertEquals(OnDemandAction2027.CREATE_HYROX_GOAL, s.refusal!!.actions.single().action)
        assertEquals(SwitchStep.SPORT, SessionSwitch.step(sports, SessionSwitch.on(sports, go(sports, SwitchIntent.Tile("hyrox")), SwitchIntent.Back)!!))
    }

    @Test fun theLongRunRefusalGivesTheRuleAndTheLongestConfirmedRun() {
        val sports = catalogue(hasLucLeger = true)
        val s = SessionSwitch.scene(sports, go(sports, SwitchIntent.Tile("run"), SwitchIntent.Tile("long")), null, null)
        val line = s.refusal!!.linesFr.single()
        assertTrue(line.startsWith("La sortie longue s'ouvre après une course d'au moins 40 minutes sans arrêt"))
        assertTrue(line.endsWith("Ta plus longue course confirmée : 32 min."))
        assertEquals(OnDemandAction2027.SEE_EASY_RUN, s.refusal!!.actions.single().action)
        // Sous la puce, la condition est dite avant même de la toucher.
        assertEquals(OnDemandWords.LONG_RUN_CHIP_FR, SessionSwitch.scene(sports, go(sports, SwitchIntent.Tile("run")), null, null).tiles.single { it.id == "long" }.detailFr)
    }

    @Test fun aLoadNothingDeterminesIsToBeChosenOnSiteNeverInvented() {
        assertEquals("Charge à choisir sur place (Paire d'haltères) · par main, un seul haltère", Prescriptions.loadFr(Load(LoadKind.PAIR), "Paire d'haltères"))
        assertEquals("À choisir" to "sur place · affichés sur la machine · note la charge utilisée", Prescriptions.loadParts(Load(LoadKind.MACHINE), "Tirage vertical"))
        assertEquals("Charge à choisir sur place", Prescriptions.loadFr(Load(LoadKind.OBJECT), null))
        assertEquals("une charge connue reste dite", "2 × 12 kg (12 kg par main)", Prescriptions.loadFr(Load(LoadKind.PAIR, 12.0), "Paire d'haltères"))
        assertEquals("Poids du corps", Prescriptions.loadFr(Load(LoadKind.BODYWEIGHT), null))
        listOf(Load(LoadKind.PAIR), Load(LoadKind.MACHINE), Load(LoadKind.BAR_TOTAL)).forEach {
            val t = Prescriptions.loadFr(it, "lat_machine")
            assertFalse("jamais « inconnue »", "inconnu" in t)
        }
    }

    @Test fun thePlannedSessionCanBeKeptAtEveryStepAndBackClosesFromTheFirst() {
        val sports = catalogue(hasLucLeger = true, savedEquipment = listOf("Barre"))
        val path = listOf(SwitchIntent.Tile("strength"), SwitchIntent.Tile("strength"), SwitchIntent.Tile("full"), SwitchIntent.Tile("45"), SwitchIntent.Tile("saved"))
        var c = SwitchChoice()
        val seen = mutableListOf<SwitchStep>()
        for (i in path) {
            val s = SessionSwitch.scene(sports, c, null, "Haut du corps")
            seen += s.step
            assertEquals("Garder « Haut du corps »", s.keepFr)
            c = SessionSwitch.on(sports, c, i)!!
        }
        assertEquals(listOf(SwitchStep.SPORT, SwitchStep.PRACTICE, SwitchStep.TYPE, SwitchStep.DURATION, SwitchStep.EQUIPMENT), seen)
        assertEquals(SwitchStep.PROPOSAL, SessionSwitch.step(sports, c))
        // En arrière, une étape à la fois, jusqu'à fermer.
        val back = generateSequence(c) { SessionSwitch.back(sports, it) }.map { SessionSwitch.step(sports, it) }.toList()
        assertEquals(listOf(SwitchStep.PROPOSAL, SwitchStep.EQUIPMENT, SwitchStep.DURATION, SwitchStep.TYPE, SwitchStep.PRACTICE, SwitchStep.SPORT), back)
        assertNull(SessionSwitch.back(sports, SwitchChoice()))
        val s = SessionSwitch.scene(sports, SwitchChoice(), null, "Haut du corps")
        assertEquals(SessionSwitch.PROMISE_FR, s.promiseFr)
        assertEquals(5, SessionSwitch.scene(sports, c, null, null).questionCount)
    }

    @Test fun otherDurationStaysWithinTheEngineBounds() {
        val sports = catalogue(hasLucLeger = true)
        var c = go(sports, SwitchIntent.Tile("strength"), SwitchIntent.Tile("strength"), SwitchIntent.Tile("full"), SwitchIntent.Tile(SessionSwitch.OTHER_DURATION_ID))
        assertEquals(15..120, SessionSwitch.scene(sports, c, null, null).otherMinutes)
        assertNull("hors bornes : rien n'est choisi", SessionSwitch.on(sports, c, SwitchIntent.OtherMinutes(200))!!.minutes)
        c = SessionSwitch.on(sports, c, SwitchIntent.OtherMinutes(35))!!
        assertEquals(35, c.minutes)
        assertNotNull(SessionSwitch.scene(sports, c, null, null).tiles.firstOrNull { it.id == SessionSwitch.NO_EQUIPMENT_ID })
    }

    @Test fun aReviewedProposalStaysWhileTheCatalogueReloads() {
        assertTrue(SessionSwitch.keepReviewedProposal(false, false, false, false, false, false))
        assertTrue(SessionSwitch.keepReviewedProposal(true, true, true, true, true, true))
        assertFalse(SessionSwitch.keepReviewedProposal(true, true, false, true, true, true))
        assertFalse(SessionSwitch.keepReviewedProposal(true, true, true, false, true, true))
        assertFalse(SessionSwitch.keepReviewedProposal(true, true, true, true, false, true))
        assertFalse(SessionSwitch.keepReviewedProposal(true, true, true, true, true, false))
        assertFalse(SessionSwitch.keepReviewedProposal(true, false, true, true, true, true))
    }
}
