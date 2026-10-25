package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/**
 * Les questions types de l'Assistant, réponse du moteur seul : pour chacune, une longueur
 * maximale, le fait attendu, et aucune proposition d'écriture.
 *
 * La longueur se compte en unités : une ligne, ou une phrase dans une ligne. La ligne
 * « … et N autres, dites « tout » pour la liste. » n'en est pas une : elle dit ce qui reste.
 */
class AssistantQuestionRegressionTest {

    private val p = AssistantTestProfile
    private val day = 86_400_000L
    private fun manual(at: Long) = Source(Origin.MANUAL, "Saisie", at = at)

    private val gps = Activity("outdoor-r1", "run", p.NOW - 12 * 3_600_000L, p.zone.id, duration = 1980, distanceM = 6_000.0,
        sources = listOf(Source(Origin.MEASURED, OutdoorJournal.SOURCE, "outdoor:r1", p.NOW - 12 * 3_600_000L)),
        rawObservationIds = setOf("outdoor:r1"), notes = "Boucle du parc")
    private val bench = Activity("gym-1", "strength", p.NOW - 4 * day, p.zone.id, duration = 3600, sources = listOf(manual(p.NOW - 4 * day)),
        sets = listOf(SetResult("s1", "st1", "bench", Block.MAIN, 1, p.NOW - 4 * day, Load(LoadKind.BAR_TOTAL, 80.0, tare = 20.0), reps = 5)))
    private val planned = Activity("plan-swim", "swim", p.NOW + 2 * day, p.zone.id, duration = 2700, sources = listOf(manual(p.NOW)),
        state = ActivityState.PLANNED, notes = "Technique crawl")

    private val programs = (1..5).map { GoalProgram("p$it", "Programme $it", status = if (it == 5) GoalProgramStatus.PAUSED else GoalProgramStatus.ACTIVE, created = 1, modified = 1) }
    private val goals = listOf(p.goal) + (2..5).map { i ->
        p.goal.copy(id = "goal-$i", name = "Objectif $i", status = if (i == 5) GoalStatus.PAUSED else GoalStatus.ACTIVE)
    }

    private fun world(health: Boolean = true): AssistantWorld {
        val base = p.world(goals = goals, settings = p.settings.copy(assistantHealthAccess = health))
        val activities = base.activities + gps + bench + planned
        // Le monde tel que le modèle et le planificateur le reçoivent : filtré par le consentement.
        return AssistantModelPrivacy.world(base.copy(programs = programs, activities = activities,
            input = base.input.copy(activities = activities)))
    }

    private data class Case(
        val question: String,
        val expected: String,
        val maxUnits: Int = AssistantBrevity.MAX_ITEMS,
        val health: Boolean = true,
        val previous: String? = null,
        val maxCharacters: Int = 320,
    )

    private val cases = listOf(
        // Inventaire : en-tête + 3 lignes, puis « … et N autres ».
        Case("Quels sont mes programmes ?", "Programmes enregistrés : 5.", maxUnits = 4),
        Case("J'ai quels programmes ?", "… et 2 autres programmes", maxUnits = 4),
        Case("Quels programmes j'ai ?", "Programme 1 · actif", maxUnits = 4),
        Case("Mes programmes ?", "Programmes enregistrés : 5.", maxUnits = 4),
        Case("Montre-moi mes programmes enregistrés", "Programme 2 · actif", maxUnits = 4),
        Case("Qu'est-ce que j'ai comme programmes ?", "dites « tout »", maxUnits = 4),
        Case("Mes objectifs ?", "Objectifs enregistrés : 5.", maxUnits = 4),
        Case("Quels sont mes objectifs", "Course · 10 km en 40 min · actif", maxUnits = 4),
        Case("C'est quoi mes objectifs ?", "… et 2 autres objectifs", maxUnits = 4),
        Case("J'ai combien d'objectifs ?", "Objectifs enregistrés : 5.", maxUnits = 4),
        Case("Tous mes objectifs", "Objectif 5 · en pause", maxUnits = 6),
        Case("Tout", "Programme 5 · en pause", maxUnits = 6, previous = "Mes programmes ?"),
        // La semaine et le jour.
        Case("Qu'est-ce que je fais cette semaine ?", "natation"),
        Case("Qu'est-ce que j'ai prévu ?", "Technique crawl"),
        Case("Mon planning ?", "natation"),
        Case("J'ai quoi de prévu cette semaine ?", "Prévu sur 7 jours"),
        Case("Mes prochaines séances", "natation"),
        Case("C'est quoi le programme de la semaine ?", "natation"),
        Case("Qu'est-ce que je fais aujourd'hui ?", "aujourd'hui"),
        Case("Je fais quoi demain ?", "demain"),
        // La dernière séance.
        Case("Ma dernière séance ?", "6 km"),
        Case("C'était quoi ma dernière sortie ?", "6 km"),
        Case("J'ai fait quoi en dernier ?", "6 km"),
        Case("Ma dernière séance de muscu ?", "renforcement"),
        Case("Mon dernier footing ?", "6 km"),
        // Les records.
        Case("Mon record sur 10 km ?", "41 min 20 s"),
        Case("Quel est mon record au 10 km ?", "41 min 20 s"),
        Case("Mon meilleur temps sur 10 km ?", "41 min 20 s"),
        Case("Mon record au développé couché ?", "80 kg × 5"),
        Case("Mes records ?", "41 min 20 s"),
        Case("Mon record sur 5 km ?", "Aucun test chronométré"),
        Case("Ma plus longue sortie ?", "14 km"),
        // Santé, avec et sans consentement.
        Case("Mon sommeil cette semaine ?", "6,8 h"),
        Case("J'ai dormi combien cette semaine ?", "Sommeil sur 7 jours"),
        Case("Ma FC de repos cette semaine ?", "50,6 bpm"),
        Case("Mon pouls au repos ?", "bpm"),
        Case("Mon sommeil ?", "désactivé", health = false),
        Case("Ma FC de repos ?", "désactivé", health = false),
        // Les sorties.
        Case("Mes sorties ?", "6 km"),
        Case("Mes dernières sorties", "1 sortie sur 30 jours"),
        Case("Mes sorties vélo ?", "aucune sortie"),
        Case("Mes sorties ?", "14 km", health = false),
    )

    /** Unités lisibles : lignes, et phrases dans une ligne ; la ligne « … et N autres » est exclue. */
    private fun units(text: String): Int = text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("…") }
        .sumOf { line -> line.split(Regex("(?<=[.!?])\\s+(?=[A-ZÀ-Ü0-9«])")).count { it.isNotBlank() && !it.startsWith("…") } }

    @Test fun everyTypicalQuestionIsShortGroundedAndReadOnly() {
        assertTrue("au moins 40 questions types", cases.size >= 40)
        val failures = cases.mapNotNull { case ->
            val previous = case.previous?.let { listOf(p.turn(it)) } ?: emptyList()
            val plan = AssistantTurnPlanner.plan(case.question, world(case.health), previous)
            val shown = plan.fallback
            val problems = buildList {
                if (units(shown) > case.maxUnits) add("${units(shown)} unités > ${case.maxUnits}")
                if (shown.length > case.maxCharacters) add("${shown.length} caractères > ${case.maxCharacters}")
                if (!shown.contains(case.expected) && plan.facts.none { it.contains(case.expected) }) add("fait « ${case.expected} » absent")
                if (plan.proposal.intents.isNotEmpty()) add("écriture proposée : ${plan.proposal.intents}")
                if (plan.actions.any { it.kind == AssistantActions.REVIEW }) add("carte d'enregistrement")
                if (plan.accepted != null) add("action acceptée")
            }
            problems.takeIf { it.isNotEmpty() }?.let { "« ${case.question} » → ${it.joinToString(", ")}\n   réponse : $shown" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun shortenedListsSayHowManyRemainAndDetailShowsThem() {
        val short = AssistantTurnPlanner.plan("Mes programmes ?", world()).fallback
        assertEquals(3, short.lines().count { it.startsWith("Programme ") })
        assertTrue(short.contains("… et 2 autres programmes, dites « tout » pour la liste."))
        val full = AssistantTurnPlanner.plan("Détaille mes programmes", world()).fallback
        assertEquals(5, full.lines().count { it.startsWith("Programme ") })
        assertFalse(full.contains("…"))
    }

    @Test fun healthReadsNeverAppearWithoutConsent() {
        for (q in listOf("Mon sommeil cette semaine ?", "Ma FC de repos cette semaine ?", "Mon poids ?")) {
            val plan = AssistantTurnPlanner.plan(q, world(health = false))
            assertFalse(q, Regex("\\d+(?:,\\d+)? (?:h|bpm|kg)\\b").containsMatchIn(plan.fallback + plan.facts.joinToString()))
        }
        val hidden = AssistantTurnPlanner.plan("Mes sorties ?", world(health = false))
        assertFalse(hidden.fallback.contains("6 km"))
        assertTrue(hidden.facts.any { it.startsWith("Limite — les sorties mesurées") })
    }

    @Test fun readersLeaveStatementsPainAndCreationToTheirOwnPaths() {
        val w = world()
        assertEquals(AssistantTopic.PAIN, AssistantTurnPlanner.plan("Ma dernière séance m'a fait mal au genou", w).topic)
        assertTrue(AssistantTurnPlanner.plan("J'ai couru 10 km hier en 50 min", w).proposal.intents.isNotEmpty())
        assertNull(AssistantJournalReads.read("Crée un programme pour la semaine", w, AssistantProposal("", emptyList(), emptyList())))
        assertNull(AssistantJournalReads.read("Pourquoi je dors mal ?", w, AssistantProposal("", emptyList(), emptyList())))
        assertNull(AssistantAppInventory.read("Quels objectifs me conseilles-tu ?", w))
    }

    // ------------------------------------------------------------------------------------------
    // La brièveté sur la réponse du modèle
    // ------------------------------------------------------------------------------------------

    private fun <T> runSuspend(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return result!!.getOrThrow()
    }

    private class Echo(val text: String) : LocalChatBackend {
        override val modelId = "substitut"
        var seen: ChatConversation? = null
        var message: String? = null
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            seen = conversation; this.message = message
            return ChatReply(text)
        }
    }

    private val long = "Le sommeil compte beaucoup. Une nuit courte se rattrape mal. Garde des horaires réguliers. " +
        "Évite les écrans le soir. Une sieste courte aide. Écoute tes sensations."

    private fun answer(question: String, backend: Echo) = runSuspend {
        AssistantTurnRunner.run(question, p.world(), emptyList(), "conv", "Tu es un coach.", backend, modelEnabled = true)
    }

    @Test fun modelAnswersAreThreeSentencesUnlessDetailIsAsked() {
        val brief = Echo(long)
        val shown = answer("Le sommeil, c'est important ?", brief).answer
        assertEquals(3, AssistantBrevity.count(shown))
        assertTrue(shown.endsWith(AssistantBrevity.MORE_HINT))
        assertTrue(brief.message!!.contains("3 phrases au plus"))
        assertEquals(AssistantPromptBudget.BRIEF_OUTPUT_TOKENS, brief.seen!!.outputTokens)

        val detailed = Echo(long)
        assertEquals(long, answer("Explique-moi pourquoi le sommeil est important", detailed).answer)
        assertTrue(detailed.message!!.contains("demande le détail"))
        assertNull(detailed.seen!!.outputTokens)
    }

    @Test fun painAnswersAreNeverShortened() {
        val text = "Arrête l'effort qui déclenche la douleur. Fais-la examiner. Note quand elle apparaît. " +
            "Évite la course quelques jours. Reviens progressivement."
        val shown = answer("J'ai mal au genou quand je cours, 6/10", Echo(text))
        assertEquals(shown.report.detail, AssistantEngine.LOCAL_MODEL, shown.report.engine)
        assertEquals(text, shown.answer)
    }

    @Test fun brevityCountsListsAndSentences() {
        assertEquals("Un. Deux. Trois. ${AssistantBrevity.MORE_HINT}", AssistantBrevity.limit("Un. Deux. Trois. Quatre.", detail = false))
        assertEquals("- a\n- b\n- c\n${AssistantBrevity.MORE_HINT}", AssistantBrevity.limit("- a\n- b\n- c\n- d", detail = false))
        assertEquals("Allure 5:30/km, soit 6,5 km. Ensuite 8 × 400 m.", AssistantBrevity.limit("Allure 5:30/km, soit 6,5 km. Ensuite 8 × 400 m.", false))
        assertTrue(AssistantBrevity.detailRequested("Détaille"))
        assertTrue(AssistantBrevity.detailRequested("tout ?"))
        assertTrue(AssistantBrevity.detailRequested("Montre-moi tout"))
        assertFalse(AssistantBrevity.detailRequested("Pas du tout fatigué aujourd'hui"))
        assertFalse(AssistantBrevity.detailRequested("Je cours tout à l'heure"))
        val profile = InferenceBudget("equilibre", "Équilibré", "", 4096, 320, 60_000)
        assertEquals(AssistantPromptBudget.BRIEF_OUTPUT_TOKENS, AssistantPromptBudget.outputTokens(profile, detail = false))
        assertEquals(320, AssistantPromptBudget.outputTokens(profile, detail = true))
        assertEquals(128, AssistantPromptBudget.outputTokens(profile.copy(maxOutputToken = 128), detail = false))
    }
}
