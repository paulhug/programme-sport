package com.programmesport.experience.training

import com.programmesport.Block
import com.programmesport.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * CV-SEANCE-1, 2 et 3 (convergence du 18 octobre 2026) : les titres, « À savoir » et les refus d'une séance à la demande.
 * Les étapes reproduisent celles des moteurs Work (`MultisportOnDemand`, `RunSessionsOnDemand`, `HyroxPrograms`, `f7602b1a`)
 * et les phrases sont leurs textes exacts : chaque reconnaissance de [OnDemandPhrases] est couverte ici.
 */
class OnDemandWordsTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = LocalDate.of(2026, 10, 18).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
    private fun at(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()

    private fun step(id: String, exercise: String, block: Block, sets: Int = 1, seconds: Int? = null, reps: Int? = null) =
        Step(id, exercise, block, sets, reps = reps, seconds = seconds, rest = 0, instruction = "", purpose = "")

    private fun req(kind: OnDemandKind2027, run: OnDemandRunKind2027? = null, multi: OnDemandMultisportKind2027? = null,
                    focus: OnDemandFocus2027? = null, minutes: Int? = 45) = OnDemandRequest2027(kind, minutes, run, multi, focus)

    /** `RunSessionsOnDemand.build` : marche, cheville, footing, effort, retour au calme, respiration. */
    private val runSteps = listOf(
        step("r-walk", "walk", Block.WARMUP, seconds = 180), step("r-ankle", "ankle", Block.WARMUP, reps = 8),
        step("r-jog", "run", Block.WARMUP, seconds = 300), step("r-main", "run", Block.MAIN, sets = 6, seconds = 60),
        step("r-cool", "run", Block.COOLDOWN, seconds = 300), step("r-breathe", "breathing", Block.COOLDOWN, seconds = 120),
    )
    private val catalog = mapOf("run" to "Course facile", "walk" to "Marche facile", "bike_easy" to "Vélo stationnaire facile",
        "swim_freestyle" to "Crawl en piscine", "ankle" to "Mobilité de cheville", "breathing" to "Respiration calme")

    private fun titles(r: OnDemandRequest2027, steps: List<Step>) = steps.map { OnDemandWords.stepTitleFr(r, it, steps, catalog[it.exercise]) }

    @Test fun aSessionIsNamedByItsDisciplineAndItsTypeNeverOnDemandNorRuck() {
        assertEquals("Course · tempo", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.RUN, OnDemandRunKind2027.TEMPO)))
        assertEquals("Vélo d'intérieur · fractionné", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.BIKE, multi = OnDemandMultisportKind2027.INTERVALS)))
        assertEquals("Marche · randonnée vallonnée", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.WALK, multi = OnDemandMultisportKind2027.HILLY_WALK)))
        assertEquals("Marche chargée · endurance", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.RUCK)))
        assertEquals("Natation · endurance", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.SWIM)))
        assertEquals("Musculation · haut du corps", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.STRENGTH, focus = OnDemandFocus2027.UPPER_BODY)))
        assertEquals("HYROX · Printemps 2027", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.HYROX), "Printemps 2027"))
        assertEquals("HYROX", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.HYROX), " "))
        assertEquals("Mobilité", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.MOBILITY)))
        assertEquals("Course facile", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.RUN)))
        assertEquals("Course · sortie longue", OnDemandWords.sessionTitleFr(req(OnDemandKind2027.RUN, OnDemandRunKind2027.LONG_RUN)))
        val all = OnDemandKind2027.entries.flatMap { k ->
            (OnDemandRunKind2027.entries + null).flatMap { r -> (OnDemandMultisportKind2027.entries + null).flatMap { m ->
                (OnDemandFocus2027.entries + null).map { f -> OnDemandWords.sessionTitleFr(req(k, r, m, f), "Objectif") } } }
        }.distinct()
        all.forEach { t ->
            assertFalse(t, "à la demande" in t.lowercase() || "ruck" in t.lowercase() || "_" in t)
            assertTrue(t, t.first().isUpperCase())
        }
    }

    @Test fun aStepSaysItsActivityAndItsRoleAndEasyOnlyForAnEasyRun() {
        // Le cas de la décision : une VMA ne s'appelle plus « Course facile · 6 séries · 1 min ».
        assertEquals(listOf("Marche · échauffement", "Mobilité de cheville", "Course · échauffement", "Course · VMA", "Course · retour au calme", "Respiration calme"),
            titles(req(OnDemandKind2027.RUN, OnDemandRunKind2027.VMA), runSteps))
        val byKind = mapOf(
            OnDemandRunKind2027.TEMPO to "Course · tempo", OnDemandRunKind2027.THRESHOLD to "Course · seuil",
            OnDemandRunKind2027.SHORT_INTERVALS to "Course · fractionné court", OnDemandRunKind2027.LONG_INTERVALS to "Course · fractionné long",
            OnDemandRunKind2027.LONG_RUN to "Course · sortie longue", OnDemandRunKind2027.EASY to "Course facile",
        )
        byKind.forEach { (k, title) -> assertEquals(title, titles(req(OnDemandKind2027.RUN, k), runSteps)[3]) }
        assertEquals("sans type : la course facile du moteur", "Course facile", titles(req(OnDemandKind2027.RUN), runSteps)[3])
        OnDemandRunKind2027.entries.filter { it != OnDemandRunKind2027.EASY }.forEach { k ->
            assertFalse(titles(req(OnDemandKind2027.RUN, k), runSteps).any { "facile" in it.lowercase() && it != "Respiration calme" })
        }
        // Marche : fractionné (`…-warm-walk` puis `…-fast-walk`), vallonnée, endurance ; marche chargée.
        val walkIntervals = listOf(step("w-ankle", "ankle", Block.WARMUP, reps = 8), step("w-warm-walk", "walk", Block.MAIN, seconds = 300),
            step("w-fast-walk", "walk", Block.MAIN, sets = 4, seconds = 120))
        assertEquals(listOf("Mobilité de cheville", "Marche · échauffement", "Marche rapide"), titles(req(OnDemandKind2027.WALK, multi = OnDemandMultisportKind2027.INTERVALS), walkIntervals))
        assertEquals(listOf("Mobilité de cheville", "Marche · échauffement", "Marche chargée"), titles(req(OnDemandKind2027.RUCK, multi = OnDemandMultisportKind2027.INTERVALS), walkIntervals))
        val walk = listOf(step("w-walk", "walk", Block.MAIN, seconds = 1800))
        assertEquals(listOf("Marche en terrain vallonné"), titles(req(OnDemandKind2027.WALK, multi = OnDemandMultisportKind2027.HILLY_WALK), walk))
        assertEquals(listOf("Marche"), titles(req(OnDemandKind2027.WALK), walk))
        assertEquals(listOf("Marche chargée"), titles(req(OnDemandKind2027.RUCK, multi = OnDemandMultisportKind2027.HILLY_WALK), walk))
        // Vélo d'intérieur.
        val bikeIntervals = listOf(step("b-warm-ride", "bike_easy", Block.MAIN, seconds = 300), step("b-fast-ride", "bike_easy", Block.MAIN, sets = 4, seconds = 240))
        assertEquals(listOf("Vélo d'intérieur · échauffement", "Vélo d'intérieur · effort soutenu"), titles(req(OnDemandKind2027.BIKE, multi = OnDemandMultisportKind2027.INTERVALS), bikeIntervals))
        assertEquals(listOf("Vélo d'intérieur · endurance"), titles(req(OnDemandKind2027.BIKE), listOf(step("b-ride", "bike_easy", Block.MAIN, seconds = 1800))))
        // Natation, HYROX.
        assertEquals(listOf("Crawl en piscine"), titles(req(OnDemandKind2027.SWIM), listOf(step("s-swim", "swim_freestyle", Block.MAIN, seconds = 1200))))
        val hyrox = listOf(step("h-jog", "run", Block.WARMUP, seconds = 300), step("h-run-open", "run", Block.MAIN, seconds = 240),
            step("h-station", "burpee", Block.MAIN, reps = 10), step("h-cool", "run", Block.COOLDOWN, seconds = 240))
        assertEquals(listOf("Course · échauffement", "Course · entre les stations", "Burpee", "Course · retour au calme"),
            hyrox.map { OnDemandWords.stepTitleFr(req(OnDemandKind2027.HYROX), it, hyrox, if (it.exercise == "burpee") "Burpee" else catalog[it.exercise]) })
        // Le nom du catalogue reste celui de la fiche ; un exercice sans nom ne montre jamais son identifiant.
        val squat = step("m-squat", "goblet_squat", Block.MAIN, sets = 3, reps = 10)
        assertEquals("Squat gobelet", OnDemandWords.stepTitleFr(req(OnDemandKind2027.STRENGTH), squat, listOf(squat), "Squat gobelet"))
        assertEquals(OnDemandWords.UNNAMED_STEP_FR, OnDemandWords.stepTitleFr(req(OnDemandKind2027.STRENGTH), squat, listOf(squat), null))
    }

    @Test fun aSingleContinuousCardioStepIsDosedInOneGo() {
        assertEquals("30 min d'affilée", OnDemandWords.continuousDoseFr(step("w", "walk", Block.MAIN, seconds = 1800)))
        assertEquals("1 h 05 d'affilée", OnDemandWords.continuousDoseFr(step("r", "run", Block.MAIN, seconds = 3900)))
        assertEquals("type du catalogue", "20 min d'affilée", OnDemandWords.continuousDoseFr(step("x", "rower", Block.MAIN, seconds = 1200), "cardio"))
        assertNull("efforts répétés : dose habituelle", OnDemandWords.continuousDoseFr(step("r", "run", Block.MAIN, sets = 6, seconds = 60)))
        assertNull("répétitions", OnDemandWords.continuousDoseFr(step("a", "ankle", Block.WARMUP, reps = 8)))
        assertNull("gainage tenu : pas du cardio", OnDemandWords.continuousDoseFr(step("p", "plank", Block.CORE, seconds = 30), "core"))
    }

    private val walkNotices = listOf(
        "Volume borné par votre dernier walk démontré (40 min × 1.25), dans votre budget du jour.",
        "Discipline(s) explicitement écartée(s) aujourd'hui : run. Aucun contenu de ces disciplines n'est ajouté, même pour compléter la séance.",
        "Budget demandé (60 min) supérieur au budget indicatif des réglages (45 min) : la séance reste fondée sur la demande du jour.",
        "Fractionné en marche : 4 efforts de 2 min en marche rapide (conversation hachée), récupération 2 min en marche lente — borné par durées et perception, AUCUNE vitesse de référence inventée.",
    )

    @Test fun theVolumeBasisSaysWhyThisDurationInOneLine() {
        val prudent = OnDemandWords.lines(OnDemandReport2027(req(OnDemandKind2027.WALK, minutes = 45), 45, 45, VolumeBasis2027("walk", 1800),
            notices = listOf("Aucune sortie walk démontrée : volume prudent de démarrage (30 min), aucune performance supposée.")), zone, now)
        assertEquals("À savoir", prudent.titleFr)
        assertEquals(listOf("30 min : une durée prudente pour commencer, sans marche enregistrée."), prudent.linesFr)
        assertTrue("la phrase du moteur est rendue, pas répétée", prudent.engineFr.isEmpty())
        val last = OnDemandWords.lines(OnDemandReport2027(req(OnDemandKind2027.WALK, minutes = 60), 60, 60,
            VolumeBasis2027("walk", 3000, 2400, at(10, 12)), notices = walkNotices + walkNotices), zone, now)
        assertEquals(listOf("50 min : un quart de plus que votre dernière marche (40 min, le 12 oct.)."), last.linesFr)
        assertTrue("identifiants, facteur, budget, détail du fractionné : diagnostic seulement", last.engineFr.isEmpty())
        // Le budget raccourcit l'effort : c'est la durée choisie qui décide.
        val capped = OnDemandWords.volumeFr(VolumeBasis2027("walk", 33 * 60, 2400, at(10, 12)), 45, zone, now)
        assertEquals("33 min : ce que laissent vos 45 min, échauffement et retour au calme compris.", capped)
        assertEquals("vélo et natation s'accordent", "30 min : une durée prudente pour commencer, sans séance de vélo enregistrée.",
            OnDemandWords.volumeFr(VolumeBasis2027("bike", 1800), 45, zone, now))
        assertEquals("sortie longue", "56 min : un quart de plus que votre dernière course sans arrêt (45 min, le 1er oct.).",
            OnDemandWords.volumeFr(VolumeBasis2027("run", 56 * 60 + 15, 45 * 60, at(10, 1), continuous = true), 75, zone, now))
        assertEquals("autre année", "50 min : un quart de plus que votre dernière marche chargée (40 min, le 3 mars 2025).",
            OnDemandWords.volumeFr(VolumeBasis2027("ruck", 3000, 2400, at(3, 3, 2025)), 60, zone, now))
        assertEquals("date inconnue : rien d'inventé", "50 min : un quart de plus que votre dernière marche (40 min).",
            OnDemandWords.volumeFr(VolumeBasis2027("walk", 3000, 2400), 60, zone, now))
        listOf(prudent, last).flatMap { it.linesFr }.forEach { assertFalse(it, "démontré" in it || "walk" in it || "1.25" in it) }
    }

    @Test fun theGapWithTheChosenDurationOnlyWhenItExists() {
        assertEquals("Plus courte que vos 45 min : la séance s'arrête à ce que votre historique justifie.", OnDemandWords.gapFr(45, 38))
        assertEquals("Vous aviez 45 min : environ 3 min de plus.", OnDemandWords.gapFr(45, 48))
        assertNull(OnDemandWords.gapFr(45, 45))
        assertNull("aucune durée choisie", OnDemandWords.gapFr(null, 38))
        val shorter = "Durée estimée 38 min pour un budget de 45 min : les prescriptions sûres du catalogue et vos restrictions actuelles plafonnent la séance à cette durée. Le reliquat n'est pas comblé artificiellement ; allongez les repos au ressenti ou demandez une seconde discipline aujourd'hui."
        val l = OnDemandWords.lines(OnDemandReport2027(req(OnDemandKind2027.STRENGTH, minutes = 45), 38, 45, notices = listOf(shorter)), zone, now)
        assertEquals(listOf("Plus courte que vos 45 min : la séance s'arrête à ce que votre historique justifie."), l.linesFr)
        assertTrue(l.engineFr.isEmpty())
        val noChoice = OnDemandWords.lines(OnDemandReport2027(req(OnDemandKind2027.STRENGTH, minutes = null), 38, 45, notices = listOf(shorter)), zone, now)
        assertEquals("sans durée choisie, la phrase reste celle du moteur", listOf(OnDemandWords.engineSaysFr(shorter)), noChoice.engineFr)
    }

    @Test fun aConfirmationHoldsForThisSessionOnlyAndTheBagIsSaidSafely() {
        val swim = OnDemandWords.lines(OnDemandReport2027(req(OnDemandKind2027.SWIM, minutes = 30), 30, 30, VolumeBasis2027("swim", 1200),
            confirmations = setOf(OnDemandConfirmation2027.SUPERVISED_POOL), replacedPlannedFr = "Haut du corps",
            notices = listOf(
                "Aucune séance de natation démontrée : durée prudente de démarrage, AUCUNE distance ni compétence aquatique supposée.",
                "Piscine surveillée obligatoire (règle du pack) ; le pack ne couvre pas la natation en eau libre.",
                "Matériel de la séance : pool — confirmation valable pour CETTE séance uniquement ; l'inventaire permanent n'est pas modifié. Les exercices sont sélectionnés sur ce matériel en priorité.",
                "Matériel utilisé sans confirmation permanente (pool) : valable pour cette séance ; confirmez-le dans le matériel si vous l'utilisez régulièrement.",
            )), zone, now)
        assertEquals(listOf(
            "20 min : une durée prudente pour commencer, sans séance de natation enregistrée.",
            "Piscine surveillée confirmée pour cette séance seulement ; votre matériel enregistré ne change pas.",
            "« Haut du corps » reste prévue : rien à rattraper.",
        ), swim.linesFr)
        assertTrue("« pool », « (règle du pack) » ne s'affichent plus", swim.engineFr.isEmpty())
        assertEquals("Vélo d'intérieur confirmé pour cette séance seulement ; votre matériel enregistré ne change pas.",
            OnDemandWords.scopeFr(setOf(OnDemandConfirmation2027.INDOOR_BIKE), emptyList()))
        assertEquals("Matériel confirmé pour cette séance seulement : haltères, barre de traction, TRX ; votre matériel enregistré ne change pas.",
            OnDemandWords.scopeFr(emptySet(), listOf("Haltères", "Barre de traction", "TRX")))
        assertEquals("Poids du sac inconnu : commencez léger, au plus 20 % de votre poids, et notez le poids réel à la fin.", OnDemandWords.carriedFr(CarriedLoad2027(null)))
        assertEquals("Sac : 8 kg, comme votre dernière marche chargée. Notez le poids réel à la fin.", OnDemandWords.carriedFr(CarriedLoad2027(8.0)))
        assertEquals("Sac : 7,5 kg, comme votre dernière marche chargée. Notez le poids réel à la fin.", OnDemandWords.carriedFr(CarriedLoad2027(7.5)))
        // Trois lignes au plus : la base et le sac restent ; l'écart puis le rappel de la séance prévue s'effacent.
        val ruck = OnDemandWords.lines(OnDemandReport2027(req(OnDemandKind2027.RUCK, minutes = 45), 48, 45, VolumeBasis2027("ruck", 1800),
            carried = CarriedLoad2027(null), replacedPlannedFr = "Haut du corps",
            notices = listOf("Aucune sortie ruck démontrée : volume prudent de démarrage (30 min), aucune performance supposée.",
                "Charge portée inconnue : méthode de choix prudente donnée, saisie réelle exigée — jamais 0 kg ni une charge inventée.")), zone, now)
        assertEquals(listOf(
            "30 min : une durée prudente pour commencer, sans marche chargée enregistrée.",
            "Vous aviez 45 min : environ 3 min de plus.",
            "Poids du sac inconnu : commencez léger, au plus 20 % de votre poids, et notez le poids réel à la fin.",
        ), ruck.linesFr)
        assertTrue(ruck.engineFr.isEmpty())
        assertEquals(OnDemandNotice2027.CARRIED_KNOWN,
            OnDemandPhrases.notice("Charge portée reprise de votre dernier ruck démontré (8.0 kg déclarés) — aucune extrapolation ; saisie réelle exigée à la validation."))
    }

    @Test fun anUnknownSentenceIsShownOnceInSmallAndTheCalculationOnlyInDiagnostics() {
        val coverage = "Couverture incomplète assumée : aucun mouvement de tirage ne peut être travaillé de façon sûre dans ce contexte (aucun tirage modéré sans matériel dans le catalogue, barre ou exposition de tractions absente). La séance reste un Full Body partiel — poussée, jambes, chaîne postérieure, mollets — et ne se présente pas comme équilibrée en tirage."
        val details = listOf(
            "Volume fondé sur vos capacités démontrées : 2 passages. La durée demandée ne justifie jamais à elle seule une augmentation de volume.",
            "pushup : aucune exposition réalisée comparable — « poids du corps » et méthode de choix explicite (RIR 3) ; aucune performance supposée.",
            "goblet_squat : charge INCONNUE (équipement dumbbells) — aucune exposition réalisée comparable ; la charge réellement utilisée sera saisie, jamais estimée ni remplacée par 0 kg.",
            "Couverture complète : poussée, tirage, jambes, chaîne postérieure et gainage sont tous présents dans cette séance.",
        )
        val report = OnDemandReport2027(req(OnDemandKind2027.STRENGTH), 45, 45, notices = (details + coverage) + (details + coverage))
        val l = OnDemandWords.lines(report, zone, now)
        assertTrue(l.linesFr.isEmpty())
        assertEquals("une seule fois, malgré la liste passée deux fois", listOf("Le moteur indique : « $coverage »"), l.engineFr)
        assertTrue(l.diagnosticFr.isEmpty())
        assertEquals((details + coverage), OnDemandWords.lines(report, zone, now, diagnostics = true).diagnosticFr)
        // Une phrase connue dont le fait n'est pas fourni reste les mots du moteur : rien ne disparaît sans être dit.
        val prudent = "Aucune sortie walk démontrée : volume prudent de démarrage (30 min), aucune performance supposée."
        assertEquals(listOf(OnDemandWords.engineSaysFr(prudent)), OnDemandWords.lines(OnDemandReport2027(req(OnDemandKind2027.WALK), notices = listOf(prudent)), zone, now).engineFr)
        listOf(
            "Randonnée vallonnée : le relief réel est inconnu — l'intensité est bornée par perception (montée : conversation difficile acceptée ; descente : prudence, appuis sûrs), aucun dénivelé n'est inventé ni requis.",
            "Endurance à intensité conversation uniquement : le catalogue ne définit aucune zone de puissance vélo, aucun travail ciblé n'est inventé ; une séance libre reste enregistrable à toute intensité réelle.",
            "Fractionné vélo : 3 efforts de 4 min à intensité soutenue (la conversation devient hachée), récupération 2 min facile — borné par durées et perception, AUCUNE puissance ni vitesse inventée.",
            "Endurance fondamentale à l'allure facile déclarée, conversation possible ; aucune VMA n'est déduite d'une sortie longue.",
            "Aucune durée demandée : le budget indicatif des réglages (45 min) est utilisé.",
        ).forEach { assertEquals(it, OnDemandNotice2027.CALCULATION, OnDemandPhrases.notice(it)) }
        assertEquals(OnDemandNotice2027.VOLUME_FROM_LAST, OnDemandPhrases.notice("Volume borné par votre dernière sortie vélo démontrée (40 min × 1.25)."))
        assertEquals(OnDemandNotice2027.VOLUME_FROM_LAST, OnDemandPhrases.notice("Durée bornée par votre dernière séance démontrée (20 min × 1.25) ; aucune distance imposée."))
        assertEquals(OnDemandNotice2027.VOLUME_FROM_LAST, OnDemandPhrases.notice("Sortie longue bornée par votre niveau démontré : dernière sortie continue 45 min × 1.25 → plafond 56 min, dans votre budget (60 min)."))
        assertEquals(OnDemandNotice2027.VOLUME_PRUDENT, OnDemandPhrases.notice("Aucune sortie vélo démontrée : volume prudent de démarrage, aucune puissance ni vitesse supposée."))
        assertEquals(OnDemandNotice2027.UNKNOWN, OnDemandPhrases.notice("Aucune allure facile enregistrée : plage prudente par défaut pour l'échauffement et le retour au calme, dite comme telle ; aucune performance supposée."))
        // Les allures d'un type de course : la base est le test.
        val zones = "Zones issues du test Luc Léger (Luc Léger : dernier palier entièrement réussi 9 (12.5 km/h))."
        val tempo = OnDemandWords.lines(OnDemandReport2027(req(OnDemandKind2027.RUN, OnDemandRunKind2027.TEMPO), 45, 45, paceTestAt = at(10, 3), notices = listOf(zones)), zone, now)
        assertEquals(listOf("Allures tirées de votre test Luc Léger du 3 oct."), tempo.linesFr)
        assertTrue(tempo.engineFr.isEmpty())
    }

    private fun scene(vararg texts: String, sessionOpen: Boolean = true, context: RefusalContext2027 = RefusalContext2027()) =
        OnDemandWords.refusal(texts.map { OnDemandPhrases.refusal(it, sessionOpen) }, context)

    @Test fun aKnownRefusalLeadsToAnAction() {
        val climb = scene("Escalade : le catalogue ne définit aucune fiche technique d'escalade permettant une prescription structurée sûre (aucune compétence d'escalade supposée). La pratique libre d'escalade reste enregistrable dans le journal ; une prescription structurée exigerait des fiches techniques réelles au catalogue.")
        assertEquals("Pas de séance guidée pour l'instant", climb.titleFr)
        assertEquals(listOf("L'application n'a pas encore de séances guidées d'escalade. Vous pouvez noter votre séance après l'avoir faite."), climb.linesFr)
        assertEquals(listOf(RefusalAction2027(OnDemandAction2027.LOG_CLIMB, "Noter une séance d'escalade")), climb.actions)
        assertTrue("dès la puce", climb.predictable)
        assertTrue(climb.engineFr.isEmpty())

        val swim = scene("Fractionné en natation : le catalogue ne définit aucune allure ni distance de référence en piscine permettant de borner honnêtement des efforts. Endurance en piscine surveillée reste proposable ; la pratique libre reste enregistrable.",
            "Voie réellement disponible : des fiches techniques de natation avec allures de référence (comme le Luc Léger pour la course) — aucune n'existe encore au catalogue.")
        assertEquals(listOf("Fractionné en natation : pas encore proposé."), swim.linesFr)
        assertTrue(swim.actions.isEmpty())

        val goal = scene("Définissez un objectif actif de qualité hybride (course + force alternées).")
        assertEquals(listOf("Les séances HYROX suivent votre objectif HYROX."), goal.linesFr)
        assertEquals(listOf("Créer un objectif HYROX"), goal.actions.map { it.labelFr })
        assertEquals(OnDemandRefusal2027.HYROX_NO_GOAL, OnDemandPhrases.refusal("Le format hybride requiert un objectif hyrox actif : créez-le pour obtenir les stations réelles ; aucune séance fictive n'est inventée.").cause)
        val pace = scene("Renseignez une allure facile actuelle dans Profil → Préférences : l’alternance course-force part de l’endurance.")
        assertEquals(listOf("Il manque votre allure facile actuelle."), pace.linesFr)
        assertEquals(listOf(RefusalAction2027(OnDemandAction2027.SET_EASY_PACE, "Renseigner mon allure")), pace.actions)

        // Tempo sans test : trois phrases du moteur qui disent la même chose, une seule ligne et deux actions.
        val noTest = arrayOf(
            "Aucun test de course valide dans les 28 derniers jours : aucune zone ni allure spécifique ne peut être prescrite ; passez un Luc Léger complet. La conversion Cooper en zones n’est pas qualifiée et ne prescrit aucune allure.",
            "Voie réellement disponible : passez un test Luc Léger complet depuis la section Tests ; la conversion Cooper en zones n’est pas qualifiée — c'est la seule façon d'obtenir des allures tempo/seuil/VMA chiffrées et comparables.",
            "La course facile reste disponible : elle est toujours proposable prudemment, sans référence.",
        )
        val tempo = scene(*noTest)
        assertEquals(listOf("Ces séances se calculent avec un test Luc Léger de moins de 28 jours."), tempo.linesFr)
        assertEquals(listOf("Faire le test Luc Léger", "Voir une course facile"), tempo.actions.map { it.labelFr })
        assertTrue(tempo.engineFr.isEmpty())
        assertTrue(tempo.predictable)
        assertEquals(listOf("Ces séances se calculent avec un test Luc Léger de moins de 28 jours. Votre test Cooper reste dans votre historique, mais il ne sert pas encore à calculer des allures."),
            scene(*noTest, context = RefusalContext2027(cooperInHistory = true)).linesFr)

        val long = scene("Sortie longue : votre dernière sortie continue démontrée est de 32 min. Une sortie longue demande une base d'endurance d'au moins 40 min déjà réalisées ; allongez d'abord la course facile — aucune longue distance n'est inventée.",
            "La course facile reste disponible : elle est toujours proposable prudemment, sans référence.", context = RefusalContext2027(longestConfirmedRunMinutes = 32))
        assertEquals(listOf("La sortie longue s'ouvre après une course d'au moins 40 minutes sans arrêt, confirmée, dans les 28 derniers jours. Votre plus longue course confirmée : 32 min."), long.linesFr)
        assertEquals(listOf(OnDemandAction2027.SEE_EASY_RUN), long.actions.map { it.action })
        assertEquals("sans course confirmée, rien d'inventé", listOf("La sortie longue s'ouvre après une course d'au moins 40 minutes sans arrêt, confirmée, dans les 28 derniers jours."),
            scene("Sortie longue : aucun effort continu récent de course confirmé dans votre historique (la durée totale d’une activité ne suffit pas). Une sortie longue se construit — commencez par une course facile d'environ 40 minutes, puis allongez progressivement ; aucune longue distance n'est inventée.").linesFr)
        assertEquals("après une course de 40 min sans arrêt", OnDemandWords.LONG_RUN_CHIP_FR)

        val short = scene("Budget de 20 minutes insuffisant : la séance complète la plus réduite possible (échauffement, travail, retour au calme) demande 28 minutes dans ce contexte. Une séance tronquée ne serait pas honnête ; demandez au moins 28 minutes ou une autre discipline.")
        assertEquals(listOf("Cette séance demande au moins 28 min."), short.linesFr)
        assertEquals(listOf(RefusalAction2027(OnDemandAction2027.SEE_WITH_MINUTES, "Voir la séance en 28 min", 28)), short.actions)
        assertFalse("dépend de la durée", short.predictable)

        val open = scene("Une séance est en direct ou refusée dans ce contexte : la demande à la demande est suspendue pour ne pas écrire deux fois le même jour.",
            "Terminez ou interrompez explicitement la séance en cours avant d'en préparer une autre.")
        assertEquals(listOf("Une séance est déjà en cours. Terminez-la ou arrêtez-la avant d'en commencer une autre."), open.linesFr)
        assertEquals(listOf(RefusalAction2027(OnDemandAction2027.RESUME_SESSION, "Reprendre la séance")), open.actions)
        assertEquals("sans séance ouverte, « refusée » n'est pas « en cours »", OnDemandRefusal2027.UNKNOWN,
            OnDemandPhrases.refusal("Une séance est en direct ou refusée dans ce contexte : la demande à la demande est suspendue pour ne pas écrire deux fois le même jour.", sessionOpen = false).cause)

        val paused = scene("La marche est en pause ou indisponible dans vos préférences.")
        assertEquals(listOf("Ce sport est en pause dans vos préférences."), paused.linesFr)
        assertEquals(listOf("Ouvrir les préférences"), paused.actions.map { it.labelFr })
    }

    @Test fun anUnknownRefusalInventsNothingAndARedFlagRemovesEveryAction() {
        val anatomy = "Charge anatomique récente élevée sur Épaule : le travail difficile demandé recouvre ces zones aujourd'hui. Une mobilité légère reste possible sur demande."
        val unknown = scene(anatomy)
        assertEquals(listOf("Aucune séance compatible pour l'instant : rien n'est inventé, rien n'est à rattraper."), unknown.linesFr)
        assertEquals(listOf("Le moteur indique : « $anatomy »"), unknown.engineFr)
        assertTrue(unknown.actions.isEmpty())
        assertFalse(unknown.predictable)
        val red = scene("Terminez ou interrompez explicitement la séance en cours avant d'en préparer une autre.", "Signal d'alerte actif : aucune proposition d'effort.")
        assertTrue("aucune action d'effort, quelle que soit l'autre attente", red.actions.isEmpty())
        assertTrue(red.linesFr.contains("Un signal d'alerte est actif : aucune proposition d'effort."))
        val pain = "Douleur signalée avec signe d'alerte : aucune séance d'entraînement n'est proposée. Consultez un professionnel de santé ; cette restriction ne se contourne pas."
        assertEquals("le conseil du moteur reste visible", listOf(OnDemandWords.engineSaysFr(pain)), scene(pain).engineFr)
        // « Moteur » ne sert de sujet qu'à la citation (CV-COMMUN-3).
        val all = listOf(unknown, red, scene(pain)) + listOf(
            "Définissez un objectif actif de qualité hybride (course + force alternées).",
            "Budget de 20 minutes insuffisant : la séance complète la plus réduite possible (échauffement, travail, retour au calme) demande 28 minutes dans ce contexte.",
        ).map { scene(it) }
        all.forEach { s -> (s.linesFr + s.actions.map { it.labelFr } + s.titleFr).forEach { assertFalse(it, "moteur" in it.lowercase()) } }
        assertTrue(OnDemandWords.refusal(listOf(OnDemandPhrases.refusal(anatomy)), diagnostics = true).diagnosticFr.contains(anatomy))
        assertTrue(unknown.diagnosticFr.isEmpty())
    }

    private val vousWord = Regex("\\b([Vv]ous|[Vv]otre|[Vv]os)\\b")

    /** CV-SEANCE-11 : l'Assistant dit les mêmes faits au tutoiement ; mêmes règles, seuls les mots changent. */
    @Test fun theAssistantSaysTheSameFactsWithTu() {
        val tu = Address2027.TU
        val walk = VolumeBasis2027("walk", 50 * 60L, 40 * 60L, at(10, 12))
        assertEquals("50 min : un quart de plus que ta dernière marche (40 min, le 12 oct.).", OnDemandWords.volumeFr(walk, 60, zone, now, tu))
        assertEquals("30 min : ce que laissent tes 30 min, échauffement et retour au calme compris.",
            OnDemandWords.volumeFr(VolumeBasis2027("walk", 30 * 60L, 40 * 60L, at(10, 12)), 30, zone, now, tu))
        assertEquals("Plus courte que tes 45 min : la séance s'arrête à ce que ton historique justifie.", OnDemandWords.gapFr(45, 38, tu))
        assertEquals("Tu avais 45 min : environ 3 min de plus.", OnDemandWords.gapFr(45, 48, tu))
        assertEquals("Piscine surveillée confirmée pour cette séance seulement ; ton matériel enregistré ne change pas.",
            OnDemandWords.scopeFr(setOf(OnDemandConfirmation2027.SUPERVISED_POOL), emptyList(), tu))
        assertEquals("Poids du sac inconnu : commence léger, au plus 20 % de ton poids, et note le poids réel à la fin.", OnDemandWords.carriedFr(CarriedLoad2027(null), tu))
        assertEquals("Sac : 8 kg, comme ta dernière marche chargée. Note le poids réel à la fin.", OnDemandWords.carriedFr(CarriedLoad2027(8.0), tu))
        assertEquals("Allures tirées de ton test Luc Léger du 3 oct.", OnDemandWords.paceTestFr(at(10, 3), zone, now, tu))
        // Les mêmes lignes, dans le même ordre, sous la même limite : seule la voix change.
        val report = OnDemandReport2027(req(OnDemandKind2027.WALK, minutes = 45), 48, 45, walk, carried = CarriedLoad2027(null),
            notices = listOf("Paragraphe inconnu du moteur."))
        val vous = OnDemandWords.lines(report, zone, now)
        val toi = OnDemandWords.lines(report, zone, now, address = tu)
        assertEquals(vous.linesFr.size, toi.linesFr.size)
        assertEquals(listOf("50 min : un quart de plus que ta dernière marche (40 min, le 12 oct.).", "Tu avais 45 min : environ 3 min de plus.",
            "Poids du sac inconnu : commence léger, au plus 20 % de ton poids, et note le poids réel à la fin."), toi.linesFr)
        assertEquals("les mots du moteur restent les siens", vous.engineFr, toi.engineFr)
        toi.linesFr.forEach { line -> assertFalse(line, vousWord.containsMatchIn(line) || "moteur" in line) }

        fun refusal(cause: OnDemandRefusal2027, c: RefusalContext2027 = RefusalContext2027(), address: Address2027 = tu) =
            OnDemandWords.refusal(listOf(Refusal2027(cause, if (cause == OnDemandRefusal2027.DURATION_TOO_SHORT) 28 else null)), c, address = address)
        assertEquals(listOf("L'application n'a pas encore de séances guidées d'escalade. Tu peux noter ta séance après l'avoir faite."), refusal(OnDemandRefusal2027.CLIMB_NOT_GUIDED).linesFr)
        assertEquals(listOf("Les séances HYROX suivent ton objectif HYROX."), refusal(OnDemandRefusal2027.HYROX_NO_GOAL).linesFr)
        assertEquals(listOf("Il manque ton allure facile actuelle."), refusal(OnDemandRefusal2027.HYROX_NO_EASY_PACE).linesFr)
        assertEquals(listOf("Ces séances se calculent avec un test Luc Léger de moins de 28 jours. Ton test Cooper reste dans ton historique, mais il ne sert pas encore à calculer des allures."),
            refusal(OnDemandRefusal2027.RUN_TEST_MISSING, RefusalContext2027(cooperInHistory = true)).linesFr)
        assertEquals(listOf("La sortie longue s'ouvre après une course d'au moins 40 minutes sans arrêt, confirmée, dans les 28 derniers jours. Ta plus longue course confirmée : 32 min."),
            refusal(OnDemandRefusal2027.LONG_RUN_BASE_MISSING, RefusalContext2027(longestConfirmedRunMinutes = 32)).linesFr)
        assertEquals(listOf("Une séance est déjà en cours. Termine-la ou arrête-la avant d'en commencer une autre."), refusal(OnDemandRefusal2027.SESSION_OPEN).linesFr)
        assertEquals(listOf("Ce sport est en pause dans tes préférences."), refusal(OnDemandRefusal2027.SPORT_PAUSED).linesFr)
        // Aucune phrase au tutoiement ne garde « vous » ; les actions sont celles de l'écran, mot pour mot.
        OnDemandRefusal2027.entries.forEach { cause ->
            val t = refusal(cause, RefusalContext2027(cooperInHistory = true, longestConfirmedRunMinutes = 32))
            assertEquals(cause.name, refusal(cause, RefusalContext2027(cooperInHistory = true, longestConfirmedRunMinutes = 32), Address2027.VOUS).actions, t.actions)
            t.linesFr.forEach { line -> assertFalse(line, vousWord.containsMatchIn(line)) }
        }
    }
}
