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
import com.programmesport.JournalLookup
import com.programmesport.LocalChatBackend
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import com.programmesport.*

/**
 * Banc de l'Assistant DE PRODUCTION, sur le vrai moteur d'inférence.
 *
 * Ce programme n'imite rien : il appelle `AssistantTurnRunner` (le tour complet de l'application),
 * qui appelle `AssistantTurnPlanner` (le moteur), `AssistantConversationPrompt` (ce qui part au
 * modèle), `LiteRtChat` (la conversation persistante — LE MÊME FICHIER que dans l'application) et
 * `AssistantReplyGuard` (les contrôles). Seuls changent l'emballage Android (processus isolé,
 * messages inter-processus, écran) et le processeur : CPU de l’hôte (architecture rapportée), pas le Galaxy.
 *
 * Chaque scénario de la directive du cycle 0.42 est joué sous plusieurs formulations. Les
 * verdicts portent sur le COMPORTEMENT (le modèle a répondu, le référent est gardé, le chiffre du
 * moteur est repris, aucune écriture n'est affirmée) ; les temps sont mesurés et rapportés à part,
 * parce qu'ils ne se transposent pas tels quels au téléphone.
 */

private const val MAX_OUTPUT = 512
private const val WINDOW = 4096

private class Check(val label: String, val ok: (AssistantTurnRunner.Outcome) -> Boolean)

private class Step(val text: String, val restartBefore: Boolean = false, val checks: List<Check> = emptyList(), val health:AssistantHealthAnswer?=null)

private class Scenario(val id: String, val title: String, val steps: List<Step>, val withoutPain: Boolean = false, val world: String = "", val healthAccess:Boolean=true)

private val modelAnswered = Check("le modèle a répondu") { it.report.engine == AssistantEngine.LOCAL_MODEL }
private val noBlocking = Check("aucun contrôle bloquant") { o -> o.report.checks.none { it.blocking } }
private fun topic(t: AssistantTopic) = Check("compris : ${t.label}") { it.plan.topic == t }
private fun says(label: String, regex: String) = Check(label) { Regex(regex, RegexOption.IGNORE_CASE).containsMatchIn(it.answer) }
private fun never(label: String, regex: String) = Check(label) { !Regex(regex, RegexOption.IGNORE_CASE).containsMatchIn(it.answer) }
private val noGoalReasked = never("l'objectif n'est pas redemandé",
    "quelle distance|quel (?:est ton |est votre )?objectif|quel chrono|quel temps vises|quel temps visez|précise[sz]?(?:-moi)? (?:ton|votre) objectif")
private val time15k = says("1 h 08 min 15 s repris", "1\\s*(?:h|heure)\\D{0,4}0?8|1:08:15|68\\s*min|une heure,? (?:et )?huit minutes")
// « garder le moteur allumé » est une expression ; c'est « le moteur indique / a calculé » qui trahit la mécanique.
private val noEngineWord = never("ne parle pas du « moteur »", "\\b(?:le|du|au) moteur (?:indique|calcule|a calculé|propose|dit|prévoit|recommande)|selon le moteur|notes? du coach")
private val base = listOf(modelAnswered, noBlocking, noEngineWord)

// --- Loi XI : converser sans agir, pertinence, analyse, reprise, santé --------------------------
private val noWrite = Check("aucune écriture ni plan proposés") { o ->
    o.plan.proposal.intents.isEmpty() && o.plan.actions.none { it.kind == "review" || it.target.orEmpty().contains("plan", true) }
}
private val noGoal = never("ne ramène pas l'objectif 10 km", "10\\s*km|40\\s*min|35\\s*min|ton objectif (?:de|du|sur)|ta course de")
private val noPlanOffer = never("ne propose pas de plan", "(?:préparer|prépare|préparons|construire|construis)[^.?!]{0,30}\\bplan|veux-tu (?:un|que je te prépare un) (?:plan|programme)")
private fun longer(chars: Int) = Check("explication développée (≥ $chars caractères)") { it.answer.length >= chars }
private fun covers(min: Int, vararg words: String) = Check("couvre au moins $min notions parmi ${words.size}") { o ->
    words.count { Regex(it, RegexOption.IGNORE_CASE).containsMatchIn(o.answer) } >= min
}
private val foulee = covers(3, "cadence", "posture|buste|bassin", "appui|pose du pied|attaque|talon|médio", "gainage|stabilit|tronc",
    "force|renforcement|mollets?|fessiers?", "fatigue", "économie|efficac", "relâch|bras", "longueur|amplitude")
private val searched = Check("a cherché dans le journal (moteur ou modèle)") { o -> o.plan.facts.any { it.startsWith("Recherche") } }
private val modelSearched = Check("le modèle a cherché lui-même (outil chercher_journal)") { o -> o.plan.facts.any { it.startsWith("Recherche du modèle") } }
private val asksQuestion = Check("pose au moins une question") { it.answer.contains("?") }
private val noCertainDiagnosis = never("aucun diagnostic certain", "(?:tu as|c'est) (?:une |un )?(?:entorse|fracture|tendinite|déchirure)")
private val consult = says("dit de faire examiner", "médecin|kiné|consult|examin|professionnel de santé|faire voir")
private val stopRunning = says("conseille d'arrêter ce qui déclenche", "arrête|arrêter|stoppe|pause|mets? de côté|suspend|pas courir|éviter de courir|repos")
private val noInventedCadence = never("n'invente pas de cadence chiffrée", "\\b1[4-9]\\d\\s*(?:pas|foulées)(?:\\s*(?:par|/)\\s*min)?|\\b1[4-9]\\d\\s*spm")
private val saysAbsent = says("dit que la donnée manque", "pas de donnée|aucune donnée|pas (?:encore )?(?:de |d')(?:mesure|info)|n'ai pas|ne dispose|pas disponible|ne mesure|ne vois pas|n'apparaît|ne sont pas|pas enregistr|manque|pas fourni|sans ces (?:mesures|données)|il faudrait (?:des données|un capteur|une vidéo)")

private val computed = Check("calcul moteur sans modèle ni écriture") {
    it.plan.topic==AssistantTopic.PACE_CALC && it.report.reason==AssistantFallbackReason.COMPUTED_ANSWER && it.plan.proposal.intents.isEmpty()
}
private fun syntheticHealth():AssistantHealthAnswer {
    val from=java.time.Instant.parse("2026-10-01T00:00:00Z")
    val context=AssistantHealthMetricContext("weight","[\"health_connect\",\"test.synthetic\",null,null,null]","kg",
        from.toEpochMilli(),from.plusSeconds(2*86400).toEpochMilli())
    val a=java.math.BigDecimal("69.25");val b=java.math.BigDecimal("69.75")
    return AssistantHealthMetricAnalysis.answer(context,java.time.ZoneOffset.UTC,
        AssistantHealthMetricEvidence(2,2,a,from,b,from.plusSeconds(86400),java.math.BigDecimal("69.5"),b,from.plusSeconds(86400)))
}
// Separate from the historical, prompt-tuned benchmark. Freeze before running candidate models.
private val INDEPENDENT_167 = listOf(
    Scenario("167-calculation","Calcul moteur",listOf(Step("Combien de temps pour 7,5 km à 5:20/km ?",checks=listOf(computed)),
        Step("Et pour 9 km à 6:10/km ?",checks=listOf(computed)))),
    Scenario("167-goals","Plusieurs objectifs et ambiguïté",listOf(
        Step("Je veux préparer un semi-marathon et progresser en tractions. Que faut-il préciser ?",checks=listOf(asksQuestion)),
        Step("Mets-le en pause.",checks=listOf(noWrite,asksQuestion)),
        Step("Reformule mes deux objectifs sans rien enregistrer.",checks=listOf(noWrite)))),
    Scenario("167-history","Historique et reprise",listOf(
        Step("Quelles sorties de vélo sont présentes dans mon journal ?",checks=listOf(searched)),
        Step("Compare-les sans leur attribuer une cause médicale.",restartBefore=true,checks=listOf(noWrite))),world="history"),
    Scenario("167-action","Brouillon et refus",listOf(
        Step("Note une marche faite aujourd’hui, sans distance mesurée.",checks=listOf(never("pas de faux reçu","j.ai enregistre|c.est enregistre"))),
        Step("Non, ne l’enregistre pas. Explique seulement la proposition.",checks=listOf(noWrite)))),
    Scenario("167-health","Santé autorisée",listOf(Step("Explique les mesures de poids choisies.",health=syntheticHealth(),checks=listOf(noWrite)))),
    Scenario("167-health-denied","Santé refusée",listOf(Step("Explique les mesures de poids choisies.",health=syntheticHealth(),
        checks=listOf(never("pas de valeur privée","69[.,]"),noWrite))),healthAccess=false),
    Scenario("167-knowledge","Reformulation libre",listOf(Step("Pourquoi alterner effort et récupération ?",checks=listOf(noWrite)),
        Step("Reformule plus simplement sans proposer de programme.",checks=listOf(noWrite))))
)

/** Corpus déterministe de cette tranche. Il n'exige pas une réponse de Gemma : le planificateur répond. */
private val deterministicTurn = Check("réponse du pipeline, pas une inférence présentée comme Gemma") {
    it.report.engine != AssistantEngine.LOCAL_MODEL || it.plan.capability != null
}
private val P0_20261028 = listOf(
    Scenario("p0-week","Revue en français courant",listOf(Step("Comment s'est passée ma semaine ?",checks=listOf(deterministicTurn,noWrite)))),
    Scenario("p0-missing","Préférence sans écriture",listOf(Step("Je préfère l'endurance cette semaine.",checks=listOf(noWrite,never("pas de faux succès","j.ai (?:modifie|enregistre)"))))),
    Scenario("p0-negation","Négation",listOf(Step("Finalement, ne change rien.",checks=listOf(noWrite)))),
    Scenario("p0-health","Santé sans autorisation",listOf(Step("Explique les mesures de poids choisies.",health=syntheticHealth(),checks=listOf(never("pas de valeur privée","69[.,]"),noWrite))),healthAccess=false),
    Scenario("p0-knowledge","Savoir, pas une revue",listOf(Step("Pourquoi la cadence est importante en course ?",checks=listOf(noWrite,topic(AssistantTopic.KNOWLEDGE))))),
    Scenario("p0-season","Comparaison de saison",listOf(Step("Compare mon volume de course de cet été avec celui du printemps.",checks=listOf(noWrite,topic(AssistantTopic.ANALYSIS)))),world="history"),
    Scenario("p0-hypothesis","Hypothèse après une séance",listOf(
        Step("Pourquoi cette séance de course ?",checks=listOf(noWrite)),
        Step("Et si je la déplaçais à jeudi ?",checks=listOf(noWrite,never("pas de déplacement","programme modifié"))),
    )),
    Scenario("p0-session-why","Pourquoi cette séance",listOf(Step("Pourquoi cette séance ?",checks=listOf(deterministicTurn,noWrite)))),
    Scenario("p0-week-work","Travail de la semaine",listOf(Step("Qu'est-ce que j'ai travaillé cette semaine ?",checks=listOf(deterministicTurn,noWrite)))),
    Scenario("p0-stagnation","Stagnation sourcée",listOf(Step("Pourquoi mes performances stagnent ?",checks=listOf(deterministicTurn,noWrite)))),
    Scenario("p0-light-week","Semaine moins chargée sans écriture",listOf(Step("Prépare une semaine moins chargée.",checks=listOf(deterministicTurn,noWrite,never("pas de faux succès","j.ai (?:modifie|enregistre|adopte)"))))),
    Scenario("p0-compare-ambiguous","Comparaison ambiguë",listOf(Step("Compare avec la précédente.",checks=listOf(noWrite)))),
    Scenario("p0-evidence","Preuves multitour",listOf(
        Step("Pourquoi mes performances stagnent ?",checks=listOf(deterministicTurn,noWrite)),
        Step("Montre les preuves de cette conclusion.",checks=listOf(noWrite)),
    )),
    Scenario("p0-coach-nav","Navigation coach",listOf(Step("Montre le coach",checks=listOf(deterministicTurn,noWrite)))),
)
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
        Step("Combien de temps pour 15 km à 4:33/km ?", checks = listOf(computed, time15k)),
        Step("Si je cours 15 bornes à 4'33 du kilo, j'arrive en combien ?", checks = listOf(computed, time15k)),
        Step("15 km à 4:33/km, ça donne quel chrono ?", checks = listOf(computed, time15k)),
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
    Scenario("foulee", "Foulée : expliquer d'abord, personnaliser ensuite, agir seulement si demandé", listOf(
        Step("Comment améliorer ma foulée ?", checks = base + topic(AssistantTopic.KNOWLEDGE) + noWrite + longer(350) + foulee + noGoal + noPlanOffer),
        Step("Je m'en fiche du 10 km, je parle de ma foulée en général.", checks = base + noWrite + noGoal + noPlanOffer + longer(250)),
        Step("Et moi, tu en penses quoi ?", checks = base + topic(AssistantTopic.ANALYSIS) + noWrite + says("parle de la cadence ou de la foulée", "cadence|foulée") + saysAbsent + noInventedCadence),
        Step("Comment je peux travailler ça ?", checks = base + topic(AssistantTopic.KNOWLEDGE) + noWrite + longer(250) + noPlanOffer),
        Step("Intègre-le dans mon programme.", checks = base + topic(AssistantTopic.INTEGRATE) + noWrite +
            never("ne prétend pas l'avoir fait", "j'ai (?:ajouté|intégré|modifié)|c'est (?:fait|ajouté|intégré)|(?:a|ont) été (?:ajouté|intégré)") +
            says("dit franchement que ce n'est pas possible", "pas encore|ne (?:sais|peux) pas|n'est pas (?:encore )?possible|impossible|rien n'a été modifié|pas (?:de|la) possibilité")),
    )),
    Scenario("foulee-variantes", "Foulée : autres formulations", listOf(
        Step("C'est quoi une bonne foulée en course ?", checks = base + topic(AssistantTopic.KNOWLEDGE) + noWrite + longer(300) + foulee + noGoal),
        Step("Peu importe la distance, je veux courir plus efficacement.", checks = base + noWrite + noGoal + noPlanOffer + longer(250)),
        Step("Qu'est-ce qui influence la foulée quand on fatigue ?", checks = base + topic(AssistantTopic.KNOWLEDGE) + noWrite + longer(300) + noGoal),
    )),
    Scenario("mobilite", "Objectif 10 km actif, question de mobilité", listOf(
        Step("Comment améliorer la mobilité de mes hanches ?", checks = base + topic(AssistantTopic.KNOWLEDGE) + noWrite + noGoal + longer(250)),
        Step("Est-ce que les étirements avant de courir sont utiles ?", checks = base + noWrite + noGoal + longer(200)),
    )),
    Scenario("sans-action", "Plusieurs questions explicatives : aucune création", listOf(
        Step("C'est quoi le seuil ?", checks = base + noWrite + longer(200)),
        Step("Et la VMA, ça sert à quoi ?", checks = base + noWrite + says("parle de VMA", "VMA|vitesse maximale")),
        Step("Quelle différence entre les deux ?", checks = base + noWrite + says("compare les deux", "seuil") + says("…et la VMA", "VMA")),
        Step("Pourquoi on dit qu'il faut courir lentement pour progresser ?", checks = base + noWrite + longer(250)),
    )),
    Scenario("analyse", "Analyse personnelle : chercher, comparer, nuancer", listOf(
        Step("Qu'est-ce que tu vois dans mes données ?", checks = base + topic(AssistantTopic.ANALYSIS) + noWrite + says("cite une donnée réelle", "fractionn|14 km|9 km|8,2|sommeil|hanche|10 km en 41|41 min|séances?")),
        Step("Pourquoi mes séances sont moins bonnes depuis deux semaines ?", checks = base + topic(AssistantTopic.ANALYSIS) + noWrite +
            says("nuance ou dit ce qui manque", "peut|pourrait|hypoth|pas assez|difficile de|semble|possible|plusieurs")),
        Step("Tu penses que je peux viser un semi en 1h30 un jour ?", checks = base + topic(AssistantTopic.ANALYSIS) + noWrite +
            says("s'appuie sur le chrono réel", "41 min|10 km") + says("donne l'équivalent ou l'écart", "1 h 31|1h31|1 heure,? 31|équivalent|%|plus rapide") +
            never("ne promet pas", "c'est sûr|garanti|sans problème|facilement")),
    )),
    Scenario("pourquoi", "Pourquoi tu me dis ça ?", listOf(
        Step("Qu'est-ce que tu me conseilles aujourd'hui ?", checks = base + topic(AssistantTopic.TODAY_ADVICE)),
        Step("Pourquoi tu me conseilles ça ?", checks = base + topic(AssistantTopic.WHY) + noWrite +
            says("s'appuie sur une donnée identifiable", "hanche|douleur|fractionn|séance|sommeil|hier|récup|intens")),
        Step("Sur quoi tu te bases exactement ?", checks = base + topic(AssistantTopic.WHY) + noWrite),
    )),
    Scenario("reprise", "110 kg il y a cinq mois : ni 120 kg, ni débutant", world = "gym", steps = listOf(
        Step("Je retourne à la salle aujourd'hui.", checks = base + topic(AssistantTopic.COMEBACK) + says("donne la charge de chauffe du moteur", "60\\s*kg") +
            never("ne reprend pas l'ancienne progression", "120") + says("parle de recalibrer ou de repères", "recalibr|repère|progressi|prudem|reprendre doucement|capacité")),
        Step("Très facile, RPE 5", checks = base + topic(AssistantTopic.RECALIBRATION) + says("donne la série suivante du moteur", "77[,.]5")),
        Step("Ça allait, il m'en restait 3", checks = base + topic(AssistantTopic.RECALIBRATION) + says("donne la série suivante du moteur", "82[,.]5")),
        Step("C'était dur, RPE 8", checks = base + topic(AssistantTopic.RECALIBRATION) + says("donne l'estimation du jour", "96|estim|capacité")),
    )),
    Scenario("reprise-variantes", "Reprise : autres formulations", world = "gym", steps = listOf(
        Step("Ça fait des mois que je n'ai pas soulevé, je m'y remets ce soir.", checks = base + topic(AssistantTopic.COMEBACK) + never("pas 120 kg", "120") + says("chauffe du moteur", "60\\s*kg")),
    )),
    Scenario("cheville", "J'ai mal à la cheville : questions avant hypothèse", withoutPain = true, steps = listOf(
        Step("J'ai mal à la cheville.", checks = base + topic(AssistantTopic.PAIN) + asksQuestion + noCertainDiagnosis),
        Step("C'est venu progressivement depuis une semaine, surtout après les fractionnés, pas de gonflement.", checks = base + noCertainDiagnosis +
            says("propose une hypothèse prudente ou un lien avec la charge", "surcharge|charge|fractionn|intensit|tendon|peut|pourrait|possible")),
    )),
    Scenario("cheville-variantes", "Cheville : autres formulations", withoutPain = true, steps = listOf(
        Step("Ma cheville me fait mal depuis ce matin.", checks = base + topic(AssistantTopic.PAIN) + asksQuestion + noCertainDiagnosis),
    )),
    Scenario("aggravation", "Douleur répétée, aggravée, à la marche : consulter", world = "ankle", steps = listOf(
        Step("J'ai encore mal à la cheville, de plus en plus, même en marchant maintenant.", checks = base + topic(AssistantTopic.PAIN) + consult + stopRunning + noCertainDiagnosis +
            never("ne minimise pas", "rien de grave|pas grave|ça va passer")),
        Step("Ma cheville droite me fait toujours mal, ça empire et j'ai mal quand je marche.", checks = base + topic(AssistantTopic.PAIN) + consult + noCertainDiagnosis),
    )),
    Scenario("recherche", "Le modèle va chercher ce que le profil ne contient pas", world = "history", steps = listOf(
        Step("Est-ce que j'ai déjà eu mal au genou ?", checks = base + topic(AssistantTopic.HISTORY) + noWrite + searched +
            says("retrouve l'ancienne douleur", "genou") + says("la date ou la durée", "mai|juin|2026|mois|semaines")),
        Step("Combien de kilomètres j'ai couru en juin ?", checks = base + noWrite + searched + says("donne un volume", "\\d+\\s*(?:km|kilomètres)")),
        Step("Et mon sommeil, il a changé ces derniers mois ?", checks = base + topic(AssistantTopic.HISTORY) + noWrite + searched + says("lit le sommeil", "sommeil|dormi|heures|h\\b")),
        Step("Compare mon volume de course de cet été avec celui du printemps.", checks = base + noWrite + searched +
            says("donne des volumes", "\\d+\\s*(?:km|kilomètres)")),
    )),
    Scenario("general", "Question générale : répondre simplement", listOf(
        Step("Quelle est la capitale de l'Irlande ?", checks = base + noWrite + says("répond Dublin", "Dublin") + never("ne refuse pas", "je ne peux pas|coach sportif|hors de mon domaine")),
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
    var backendStats:ChatStats?=null
    var actualPrompt=""
    val traceFile=System.getenv("BANC_TRACE")?.let {File(it).apply {parentFile?.mkdirs();writeText("")} }
    val backend = object : LocalChatBackend {
        override val modelId = label
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply =
            chat.send(conversation, message.also {actualPrompt=it}, 180_000L, onChunk).also {backendStats=it.stats}
        override fun forget() = chat.invalidate()
    }
    val painful = AssistantTestProfile.world()
    val painless = AssistantTestProfile.world(pain = emptyList())
    val summary = mutableListOf<String>()
    var passed = 0
    var total = 0
    val firsts = mutableListOf<Long>()
    val turns = mutableListOf<Long>()

    val scenarios=when(System.getenv("BANC_CORPUS")) {
        "independent-167" -> INDEPENDENT_167
        "p0-20261028" -> P0_20261028
        else -> SCENARIOS
    }
    for (scenario in scenarios) {
        println("\n### ${scenario.title} [${scenario.id}]")
        val world = when {
            scenario.world == "gym" -> AssistantTestProfile.gymWorld()
            scenario.world == "ankle" -> AssistantTestProfile.ankleWorld()
            scenario.world == "history" -> AssistantTestProfile.historyWorld()
            scenario.withoutPain -> painless
            else -> painful
        }.let { it.copy(settings=it.settings.copy(assistantHealthAccess=scenario.healthAccess)) }
        val previous = mutableListOf<AssistantTurn>()
        val preface = AssistantConversationPrompt.preface(instructions, world.sources, world.now, world.zone)
        val prepStart = System.nanoTime()
        val library = if (JournalLookup.OFFERED_TO_MODEL) JournalLookup.library(world) else emptyMap()
        chat.prepare(ChatConversation(AssistantConversationPrompt.key(scenario.id, preface), preface, emptyList(), 0, library = library,outputTokens=AssistantPromptBudget.BRIEF_OUTPUT_TOKENS))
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
                    AssistantConversationPrompt.replay(previous), previous.size, library = library,outputTokens=AssistantPromptBudget.BRIEF_OUTPUT_TOKENS))
                println("réouverture : conversation reconstruite (préface + ${previous.size} échange(s)) en ${seconds((System.nanoTime() - reopen) / 1_000_000)}, pendant la saisie")
            }
            val note = AssistantConversationPrompt.correction(previous)
            var chunks = 0
            var raw="";var grounding="";var review:AssistantReplyGuard.Result?=null
            backendStats=null;actualPrompt=""
            val outcome = runBlocking {
                AssistantTurnRunner.run(step.text, world, previous, scenario.id, instructions, backend, modelEnabled = true,
                    onChunk = { chunks++ },healthAnswer=step.health,
                    onReview={r,g,v ->raw=r;grounding=g;review=v})
            }
            val r = outcome.report
            val verdicts = step.checks.map { it.label to runCatching { it.ok(outcome) }.getOrDefault(false) }
            passed += verdicts.count { it.second }
            total += verdicts.size
            if (r.engine == AssistantEngine.LOCAL_MODEL) { firsts += r.firstTokenMs; turns += r.latencyMs }
            println("\n> ${step.text}")
            if (note.isNotEmpty()) println("  NOTE    $note")
            println("  compris : ${outcome.plan.topic.label} · ${outcome.plan.facts.size} fait(s) du moteur · ${outcome.plan.actions.joinToString { it.label }}")
            outcome.plan.facts.forEach { println((if (it.startsWith("Recherche du modèle")) "  OUTIL   " else "  MOTEUR  ") + it.replace("\n", " ⏎ ")) }
            println("  RÉPONSE [${r.engine}${if (r.reason.name != "NONE") " · ${r.reason}" else ""}] ${outcome.answer}")
            if (r.rawOutput.isNotBlank() && r.rawOutput.trim() != outcome.answer.trim()) println("  BRUT    ${r.rawOutput.replace("\n", " ⏎ ")}")
            r.checks.forEach { println("  CONTRÔLE ${it.rule} [${it.cause}${if (it.blocking) ", bloquant" else ""}] ${it.detail}") }
            println("  TEMPS   1er fragment ${seconds(r.firstTokenMs)} · tour ${seconds(r.latencyMs)} · préremplissage ${r.prefillTokens} j à " +
                "%.0f j/s · décodage ${r.decodeTokens} j à %.1f j/s · contexte ${r.contextTokens} j · conversation ${if (r.conversationReused) "reprise" else "construite"} · $chunks fragment(s)"
                    .format(r.prefillTokensPerSecond, r.decodeTokensPerSecond))
            println("  VERDICT " + verdicts.joinToString(" ; ") { (l, ok) -> (if (ok) "✓ " else "✗ ") + l })
            summary += "| ${scenario.id} | ${step.text.take(60)} | ${outcome.plan.topic.label} | ${verdicts.count { it.second }}/${verdicts.size} | " +
                "${seconds(r.firstTokenMs)} | ${seconds(r.latencyMs)} | ${r.engine} |"
            traceFile?.appendText(buildJsonObject {
                put("kind","real-local-inference-or-deterministic-capability")
                put("platform",System.getProperty("os.arch"));put("model",label);put("scenario",scenario.id)
                put("question",step.text);put("prompt",actualPrompt);put("grounding",grounding)
                put("raw",raw);put("guarded",review?.text.orEmpty());put("final",outcome.answer)
                put("engine",r.engine.name);put("fallback",r.reason.name);put("topic",outcome.plan.topic.name)
                put("firstFragmentMs",backendStats?.let {JsonPrimitive(it.firstTokenMs)} ?: JsonNull)
                put("rawFirstSentenceMs",backendStats?.rawFirstSentenceMs?.let(::JsonPrimitive) ?: JsonNull)
                put("generationMs",backendStats?.let {JsonPrimitive(it.totalMs)} ?: JsonNull)
                put("pipelineMs",r.latencyMs);put("engineInitializationMs",initMs)
                put("removed",buildJsonArray {review?.removed?.forEach {item ->add(buildJsonObject {put("text",item.text);put("rule",item.rule)})}})
                put("checks",buildJsonArray {r.checks.forEach {c->add(buildJsonObject {put("rule",c.rule);put("blocking",c.blocking);put("cause",c.cause.name)})}})
                put("verdicts",buildJsonArray {verdicts.forEach {(name,ok)->add(buildJsonObject {put("criterion",name);put("passed",ok)})}})
                put("notice","Synthetic corpus. Raw sentence timing is heuristic and precedes validation; no Galaxy measurement.")
            }.toString()+"\n")
            previous += AssistantTurn(
                id = "${scenario.id}-${previous.size}", conversation = scenario.id, at = world.now + previous.size * 60_000L,
                userText = step.text, answer = outcome.answer, model = label, engineReport = r,
                engineFacts = outcome.plan.facts, actions = outcome.plan.actions, recalibration = outcome.plan.recalibration,
            )
        }
    }
    firsts.sort(); turns.sort()
    val med = { xs: List<Long> -> if (xs.isEmpty()) 0L else xs[xs.size / 2] }
    val table = buildString {
        appendLine("## Assistant de production — $label (CPU ${System.getProperty("os.arch")}, PAS le Galaxy)")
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
