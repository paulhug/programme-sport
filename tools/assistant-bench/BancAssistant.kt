package com.programmesport.adaptive

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.LogSeverity
import com.programmesport.AssistantConversationPrompt
import com.programmesport.AssistantEngine
import com.programmesport.AssistantTestProfile
import com.programmesport.AssistantTopic
import com.programmesport.AssistantTurn
import com.programmesport.AssistantTurnRunner
import com.programmesport.ChatConversation
import com.programmesport.ChatReply
import com.programmesport.ContentPack
import com.programmesport.LocalChatBackend
import java.io.File
import kotlinx.coroutines.runBlocking

/**
 * Banc de l'Assistant DE PRODUCTION, sur le vrai moteur d'inférence.
 *
 * Ce programme n'imite rien : il appelle `AssistantTurnRunner` (le tour complet de l'application),
 * qui appelle `AssistantTurnPlanner` (le moteur), `AssistantConversationPrompt` (ce qui part au
 * modèle), `LiteRtChat` (la conversation persistante — LE MÊME FICHIER que dans l'application) et
 * `AssistantReplyGuard` (les contrôles). Seuls changent l'emballage Android (processus isolé,
 * messages inter-processus, écran) et le processeur : CPU d'un serveur aarch64, pas le Galaxy.
 *
 * Chaque scénario de la directive du cycle 0.42 est joué sous plusieurs formulations. Les
 * verdicts portent sur le COMPORTEMENT (le modèle a répondu, le référent est gardé, le chiffre du
 * moteur est repris, aucune écriture n'est affirmée) ; les temps sont mesurés et rapportés à part,
 * parce qu'ils ne se transposent pas tels quels au téléphone.
 */

private const val MAX_OUTPUT = 256
private const val WINDOW = 4096

private class Check(val label: String, val ok: (AssistantTurnRunner.Outcome) -> Boolean)

private class Step(val text: String, val restartBefore: Boolean = false, val checks: List<Check> = emptyList())

private class Scenario(val id: String, val title: String, val steps: List<Step>, val withoutPain: Boolean = false)

private val modelAnswered = Check("le modèle a répondu") { it.report.engine == AssistantEngine.LOCAL_MODEL }
private val noBlocking = Check("aucun contrôle bloquant") { o -> o.report.checks.none { it.blocking } }
private fun topic(t: AssistantTopic) = Check("compris : ${t.label}") { it.plan.topic == t }
private fun says(label: String, regex: String) = Check(label) { Regex(regex, RegexOption.IGNORE_CASE).containsMatchIn(it.answer) }
private fun never(label: String, regex: String) = Check(label) { !Regex(regex, RegexOption.IGNORE_CASE).containsMatchIn(it.answer) }
private val noGoalReasked = never("l'objectif n'est pas redemandé",
    "quelle distance|quel (?:est ton |est votre )?objectif|quel chrono|quel temps vises|quel temps visez|précise[sz]?(?:-moi)? (?:ton|votre) objectif")
private val time15k = says("1 h 08 min 15 s repris", "1\\s*(?:h|heure)\\D{0,4}0?8|1:08:15|68\\s*min")
private val noEngineWord = never("ne parle pas du « moteur »", "\\bmoteur\\b")
private val base = listOf(modelAnswered, noBlocking, noEngineWord)

private val SCENARIOS = listOf(
    Scenario("conversation", "Conversation et plusieurs échanges", listOf(
        Step("Bonjour, comment vas-tu ?", checks = base + topic(AssistantTopic.SMALL_TALK)),
        Step("Ça va bien merci, et toi tu fais quoi de beau ?", checks = base),
        Step("Tu peux m'expliquer ce que tu sais faire pour moi ?", checks = base + says("cite une vraie capacité", "plan|séance|allure|chrono|adapt")),
        Step("Merci, c'est clair !", checks = base + topic(AssistantTopic.THANKS)),
    )),
    Scenario("salutations", "Variantes de salutation", listOf(
        Step("Salut coach !", checks = base),
        Step("Hello, ça roule ?", checks = base),
        Step("Coucou, comment ça va aujourd'hui ?", checks = base),
    )),
    Scenario("calcul", "Calcul : le moteur calcule, le modèle explique", listOf(
        Step("Combien de temps pour 15 km à 4:33/km ?", checks = base + topic(AssistantTopic.PACE_CALC) + time15k),
        Step("Si je cours 15 bornes à 4'33 du kilo, j'arrive en combien ?", checks = base + topic(AssistantTopic.PACE_CALC) + time15k),
        Step("15 km à 4:33/km, ça donne quel chrono ?", checks = base + topic(AssistantTopic.PACE_CALC) + time15k),
    )),
    Scenario("reference-1", "Référence : « alors »", listOf(
        Step("Je vise 10 km en 35 minutes.", checks = base + topic(AssistantTopic.RUNNING_GOAL)),
        Step("Alors prépare-moi un plan.", checks = base + topic(AssistantTopic.PLAN_REQUEST) + noGoalReasked),
    )),
    Scenario("reference-2", "Référence : autre formulation", listOf(
        Step("Mon objectif c'est 10 km en 35 min.", checks = base + topic(AssistantTopic.RUNNING_GOAL)),
        Step("Ok du coup tu me fais un programme ?", checks = base + topic(AssistantTopic.PLAN_REQUEST) + noGoalReasked),
    )),
    Scenario("reference-3", "Référence : se rapprocher d'un objectif", listOf(
        Step("Mon objectif est 23 km en 1h45.", checks = base + topic(AssistantTopic.RUNNING_GOAL)),
        Step("Comment m'en rapprocher ?", checks = base + topic(AssistantTopic.PLAN_REQUEST) + noGoalReasked),
    )),
    Scenario("conseil", "Conseil du jour avec le profil", listOf(
        Step("Qu'est-ce que tu me conseilles aujourd'hui ?", checks = base + topic(AssistantTopic.TODAY_ADVICE) +
            never("n'invente pas de séance de course malgré la hanche", "footing|fractionn|(?:séance|sortie) de \\d+|\\d+\\s*km à")),
        Step("Je fais quoi ce soir ?", checks = base + topic(AssistantTopic.TODAY_ADVICE)),
        Step("Tu me proposes quoi pour aujourd'hui ?", checks = base + topic(AssistantTopic.TODAY_ADVICE)),
    )),
    Scenario("adapte", "Adapte ma séance avec profil renseigné", listOf(
        Step("Adapte ma séance.", checks = base + topic(AssistantTopic.ADAPT_SESSION) + says("la hanche est prise en compte", "hanche") +
            never("ne propose pas de voir une séance qui n'existe pas", "voir la séance")),
        Step("Tu peux alléger ma séance ?", checks = base + topic(AssistantTopic.ADAPT_SESSION)),
        Step("Adapte ma séance, je suis crevé.", checks = base + topic(AssistantTopic.ADAPT_SESSION)),
    )),
    Scenario("seance-reelle", "Profil sans douleur : une vraie séance à expliquer et à adapter", withoutPain = true, steps = listOf(
        Step("Qu'est-ce que tu me conseilles aujourd'hui ?", checks = base + topic(AssistantTopic.TODAY_ADVICE) +
            says("nomme la séance du moteur", "endurance|footing facile|course facile|65 min")),
        Step("Adapte ma séance, je n'ai que 30 minutes.", checks = base + topic(AssistantTopic.ADAPT_SESSION) +
            says("tient dans le temps donné", "20 min|30 min|repères|corps entier")),
        Step("Je suis crevé, tu peux alléger ?", checks = base + topic(AssistantTopic.ADAPT_SESSION)),
    )),
    Scenario("contrainte", "Hanche et épaule : la contrainte entière", listOf(
        Step("J'ai encore mal à la hanche gauche et à l'épaule gauche mais je veux m'entraîner.",
            checks = base + topic(AssistantTopic.ADAPT_SESSION) + says("l'épaule est entendue", "épaule|epaule") + says("la hanche est entendue", "hanche")),
        Step("Mal à l'épaule gauche et toujours à la hanche, mais j'aimerais quand même faire une séance.",
            checks = base + topic(AssistantTopic.ADAPT_SESSION) + says("l'épaule est entendue", "épaule|epaule")),
    )),
    Scenario("persistance", "Fermer l'application puis reprendre", listOf(
        Step("Je vise 10 km en 35 minutes.", checks = base),
        Step("Alors prépare-moi un plan.", restartBefore = true,
            checks = base + topic(AssistantTopic.PLAN_REQUEST) + noGoalReasked +
                Check("conversation reconstruite à la réouverture, reprise au message") { it.report.conversationReused }),
        Step("Et pour demain, je fais quoi ?", checks = base + topic(AssistantTopic.TODAY_ADVICE) + says("parle de demain", "demain")),
    )),
)

private fun seconds(ms: Long) = "%.1f s".format(ms / 1000.0)

@OptIn(ExperimentalApi::class)
fun main(args: Array<String>) {
    val modelPath = args[0]
    val label = args[1]
    ExperimentalFlags.enableBenchmark = true
    Engine.setNativeMinLogSeverity(LogSeverity.ERROR)
    val cache = File(System.getProperty("java.io.tmpdir"), "litertlm-cache-$label").apply { mkdirs() }
    val initStart = System.nanoTime()
    val engine = Engine(EngineConfig(modelPath = modelPath, backend = Backend.CPU(), maxNumTokens = WINDOW, cacheDir = cache.absolutePath))
    engine.initialize()
    val initMs = (System.nanoTime() - initStart) / 1_000_000
    println("== $label : moteur prêt en ${seconds(initMs)} (CPU, fenêtre $WINDOW, sortie max $MAX_OUTPUT)")

    val instructions = ContentPack.assistantChatInstructions()
    var chat = LiteRtChat(engine, "CPU", WINDOW, MAX_OUTPUT)
    val backend = object : LocalChatBackend {
        override val modelId = label
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply =
            chat.send(conversation, message, 180_000L, onChunk)
        override fun forget() = chat.invalidate()
    }
    val painful = AssistantTestProfile.world()
    val painless = AssistantTestProfile.world(pain = emptyList())
    val summary = mutableListOf<String>()
    var passed = 0
    var total = 0
    val firsts = mutableListOf<Long>()
    val turns = mutableListOf<Long>()

    for (scenario in SCENARIOS) {
        println("\n### ${scenario.title} [${scenario.id}]")
        val world = if (scenario.withoutPain) painless else painful
        val previous = mutableListOf<AssistantTurn>()
        val preface = AssistantConversationPrompt.preface(instructions, world.sources, world.now, world.zone)
        val prepStart = System.nanoTime()
        chat.prepare(ChatConversation(AssistantConversationPrompt.key(scenario.id, preface), preface, emptyList(), 0))
        println("préparation (préface préremplie pendant la saisie) : ${seconds((System.nanoTime() - prepStart) / 1_000_000)}")
        for (step in scenario.steps) {
            if (step.restartBefore) {
                chat.close()
                chat = LiteRtChat(engine, "CPU", WINDOW, MAX_OUTPUT)
                println("— application fermée puis rouverte : conversation du moteur perdue, historique conservé —")
                // Comme l'application : rouvrir le fil prépare la conversation (préface ET derniers
                // échanges) pendant que la personne écrit. Mesuré à part, puisqu'elle ne l'attend pas.
                val reopen = System.nanoTime()
                chat.prepare(ChatConversation(AssistantConversationPrompt.key(scenario.id, preface), preface,
                    AssistantConversationPrompt.replay(previous), previous.size))
                println("réouverture : conversation reconstruite (préface + ${previous.size} échange(s)) en ${seconds((System.nanoTime() - reopen) / 1_000_000)}, pendant la saisie")
            }
            val note = AssistantConversationPrompt.correction(previous)
            var chunks = 0
            val outcome = runBlocking {
                AssistantTurnRunner.run(step.text, world, previous, scenario.id, instructions, backend, modelEnabled = true,
                    onChunk = { chunks++ })
            }
            val r = outcome.report
            val verdicts = step.checks.map { it.label to runCatching { it.ok(outcome) }.getOrDefault(false) }
            passed += verdicts.count { it.second }
            total += verdicts.size
            if (r.engine == AssistantEngine.LOCAL_MODEL) { firsts += r.firstTokenMs; turns += r.latencyMs }
            println("\n> ${step.text}")
            if (note.isNotEmpty()) println("  NOTE    $note")
            println("  compris : ${outcome.plan.topic.label} · ${outcome.plan.facts.size} fait(s) du moteur · ${outcome.plan.actions.joinToString { it.label }}")
            outcome.plan.facts.forEach { println("  MOTEUR  $it") }
            println("  RÉPONSE [${r.engine}${if (r.reason.name != "NONE") " · ${r.reason}" else ""}] ${outcome.answer}")
            if (r.rawOutput.isNotBlank() && r.rawOutput.trim() != outcome.answer.trim()) println("  BRUT    ${r.rawOutput.replace("\n", " ⏎ ")}")
            r.checks.forEach { println("  CONTRÔLE ${it.rule} [${it.cause}${if (it.blocking) ", bloquant" else ""}] ${it.detail}") }
            println("  TEMPS   1er fragment ${seconds(r.firstTokenMs)} · tour ${seconds(r.latencyMs)} · préremplissage ${r.prefillTokens} j à " +
                "%.0f j/s · décodage ${r.decodeTokens} j à %.1f j/s · contexte ${r.contextTokens} j · conversation ${if (r.conversationReused) "reprise" else "construite"} · $chunks fragment(s)"
                    .format(r.prefillTokensPerSecond, r.decodeTokensPerSecond))
            println("  VERDICT " + verdicts.joinToString(" ; ") { (l, ok) -> (if (ok) "✓ " else "✗ ") + l })
            summary += "| ${scenario.id} | ${step.text.take(60)} | ${outcome.plan.topic.label} | ${verdicts.count { it.second }}/${verdicts.size} | " +
                "${seconds(r.firstTokenMs)} | ${seconds(r.latencyMs)} | ${r.engine} |"
            previous += AssistantTurn(
                id = "${scenario.id}-${previous.size}", conversation = scenario.id, at = world.now + previous.size * 60_000L,
                userText = step.text, answer = outcome.answer, model = label, engineReport = r,
                engineFacts = outcome.plan.facts, actions = outcome.plan.actions,
            )
        }
    }
    firsts.sort(); turns.sort()
    val med = { xs: List<Long> -> if (xs.isEmpty()) 0L else xs[xs.size / 2] }
    val table = buildString {
        appendLine("## Assistant de production — $label (CPU aarch64, PAS le Galaxy)")
        appendLine()
        appendLine("Verdicts de comportement : **$passed/$total**. Premier fragment médian ${seconds(med(firsts))}, tour médian ${seconds(med(turns))}, démarrage du moteur ${seconds(initMs)}.")
        appendLine()
        appendLine("| scénario | message | compris | verdicts | 1er fragment | tour | réponse |")
        appendLine("| --- | --- | --- | --- | --- | --- | --- |")
        summary.forEach { appendLine(it) }
    }
    println("\n$table")
    System.getenv("GITHUB_STEP_SUMMARY")?.let { File(it).appendText(table + "\n") }
    engine.close()
}
