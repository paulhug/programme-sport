package com.programmesport

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

sealed interface AssistantIntent {
    data class Measurement(val metric: String, val value: Double, val unit: String, val at: Long? = null) : AssistantIntent
    data class PainReport(val zone: String, val side: String, val intensity: Int?, val at: Long? = null, val redFlag:Boolean = false) : AssistantIntent
    data class PlannedActivity(val sport: String, val at: Long?, val light: Boolean) : AssistantIntent
    data class CompletedActivity(val sport: String, val distanceM: Double?, val rpe: Double?, val at: Long? = null,
        val canonicalId: String? = null, val dateOnly: Boolean = false) : AssistantIntent
    data class ProgramCreate(val title:String,val description:String?,val newGoals:List<String>,val existingGoals:List<Goal>):AssistantIntent
    data class ProgramIdUpdate(val id:String,val status:GoalProgramStatus,val expected:GoalProgram):AssistantIntent
    data class GoalIdUpdate(val id: String, val status: GoalStatus, val expected: Goal? = null) : AssistantIntent
    data class GoalStatement(val text: String) : AssistantIntent
    data class FreeGoal(val name: String, val target: Double?, val unit: String, val lowerIsBetter: Boolean?) : AssistantIntent
    /** Timed running target carried in canonical units, so it can be materialised into a goal
     *  the roadmap engine is able to resolve. See RunningGoalRequest. */
    data class RunningGoal(val request: RunningGoalRequest, val planRequested: Boolean = false) : AssistantIntent
    data class GoalUpdate(val query: String, val status: GoalStatus? = null, val priority: Double? = null) : AssistantIntent
    /**
     * "I hurt here and here, but I would still like to train today."
     *
     * Not a refusal and not a plain session request: an explicit ask to *adapt* around declared
     * constraints. The 0.37 recette named this as the division of labour between the two engines
     * — the language layer understands the constraints, the deterministic engine builds around
     * them, the language layer explains the result. Carrying it as an intent is what lets the
     * deterministic engine do its half when the model is unavailable.
     */
    data class AdaptedSessionRequest(val constraints: List<PainMention>, val sameDay: Boolean) : AssistantIntent
}

data class AssistantProposal(
    val original: String,
    val intents: List<AssistantIntent>,
    val issues: List<String>,
) {
    val requiresConfirmation: Boolean get() = intents.size > 1 || issues.isNotEmpty()
}

/** Offline deterministic baseline. A future language layer may propose text, never bypass this review. */
object AssistantIntake {
    internal fun canonicalPainZone(value: String): String {
        val key = MemoryQuery.tokens(value).filterNot {it in setOf("gauche","droite","droit","bilateral","central")}.joinToString("_")
        return when(key) {
            "epaule", "shoulder" -> "epaule"
            "avant_bras" -> "avant_bras"
            else -> if(key in BodyLocation.zones) key else value
        }
    }
    internal fun canonicalPainSide(value: String): String = when(value.lowercase()) {
        "droite", "droit", "right" -> "droit"
        "gauche", "left" -> "gauche"
        "bilateral", "bilatéral", "both" -> "bilateral"
        "central" -> "central"
        else -> "unknown"
    }
    private val fat = Regex("(?:masse\\s+grasse|graisse)\\s+(?:est\\s+de\\s+|[:=]\\s*)?(\\d+(?:[.,]\\d+)?)\\s*(kg|%)", RegexOption.IGNORE_CASE)
    private val pain = Regex("(?:douleur|blessure|mal)\\s*(?:(?:à|a|au|dans|d['’])\\s+)?(?:(?:la|le)\\s+|l['’])?([a-zà-ÿ-]+)\\s*(gauche|droite|droit)?", RegexOption.IGNORE_CASE)
    private val runDistance = Regex("(?:fait|couru|réalisé)\\s+(?:un\\s+)?(\\d+(?:[.,]\\d+)?)\\s*km", RegexOption.IGNORE_CASE)
    private val rpe = Regex("rpe\\s*(?:de|[:=])?\\s*(\\d+(?:[.,]\\d+)?)", RegexOption.IGNORE_CASE)
    private val hour = Regex("(?:à|a)\\s*(\\d{1,2})\\s*h(?:\\s*(\\d{1,2}))?", RegexOption.IGNORE_CASE)
    private val objective = Regex("(?:mon\\s+objectif\\s*[:=]?|je\\s+vise|je\\s+veux\\s+atteindre)\\s+([^.;]+)", RegexOption.IGNORE_CASE)
    private val goalStatus = Regex("(?:mets?|passe)\\s+(?:l['’]objectif\\s+)?(.+?)\\s+(en pause|en maintien|comme (?:terminé|termine)|terminé|termine)(?:[.;]|$)", RegexOption.IGNORE_CASE)
    private val goalPriority = Regex("priorité\\s+(faible|moyenne|haute)\\s+(?:pour|sur)\\s+(?:l['’]objectif\\s+)?([^.;]+)", RegexOption.IGNORE_CASE)
    private val painIntensity = Regex("(?:intensité\\s*)?(10|[0-9])\\s*/\\s*10", RegexOption.IGNORE_CASE)
    /**
     * Demander un objectif ou un plan, par opposition a consigner une sortie a venir.
     *
     * **La forme interrogative en faisait partie sans etre reconnue.** « Comment courir un
     * 10 km en 40 min ? » — la question meme que la recette impose — ne produisait aucune
     * intention : elle ne contient ni « objectif », ni « je veux », ni aucun des declencheurs
     * ci-dessus. Le moteur rendait donc « aucune donnee structuree fiable reconnue » sur une
     * phrase qui porte une distance, un chrono et une demande de methode, pendant que « mon
     * objectif est 10 km en 40 min » creait l'objectif et sa feuille de route.
     *
     * La meme intention exprimee sous deux formes doit aboutir au meme endroit. Le declencheur
     * couvre donc la question directe (« comment courir/faire/boucler/tenir… ») et la question
     * de capacite (« comment je peux… », « que faut-il pour… ») ; la reconnaissance elle-meme
     * reste celle de [RunningGoalPhrases.parse], qui exige une distance exploitable et ne rend
     * rien sur « comment ca va ».
     */
    private val wantsGoalOrPlan = Regex(
        "\\bobjectif\\b|\\bprogramme\\b|\\bplan\\b|\\bpreparer\\b|\\bpreparation\\b|\\bentrainement\\b|" +
            "\\bje veux\\b|\\bje voudrais\\b|\\bj aimerais\\b|\\bje vise\\b|\\bje souhaite\\b|\\barriver a\\b|\\betre capable\\b|" +
            HOW_TO_REACH,
        RegexOption.IGNORE_CASE)

    /**
     * « Comment courir un 10 km en 40 min ? », « comment je peux faire un marathon en 4h ? »,
     * « que faut-il pour tenir 5:00/km sur semi ? » : la meme demande que « mon objectif
     * est… », posee en question. Partagee avec [wantsPlan] parce que demander COMMENT, c'est
     * demander la methode — donc la feuille de route, pas seulement l'enregistrement.
     */
    private const val HOW_TO_REACH =
        "\\bcomment\\s+(?:je\\s+)?(?:peux|pourrais|puis-je|faire|courir|boucler|tenir|realiser|" +
            "passer|descendre|ameliorer|progresser|atteindre|m\\W?entrainer)\\b|" +
            "\\bque\\s+faut-?il\\s+(?:pour|faire)\\b|\\bqu\\W?est-ce\\s+qu\\W?il\\s+faut\\b"

    /** Explicitly asking to see the plan/roadmap, not only to record the goal. */
    private val wantsPlan = Regex(
        "\\bprogramme\\b|\\bplan\\b|\\bpreparer\\b|\\bpreparation\\b|\\bentrainement\\b|" +
            "\\bfeuille de route\\b|" + HOW_TO_REACH,
        RegexOption.IGNORE_CASE)

    private fun withoutAccents(text: String) = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")

    fun isGreetingOrHelp(text: String): Boolean {
        val trimmed = text.trim().lowercase()
        val tokens = MemoryQuery.tokens(trimmed)
        if (tokens.isEmpty()) return false
        val greetings = setOf("bonjour", "salut", "coucou", "bonsoir", "hello", "hi", "hey", "merci", "aide", "help", "rebonjour", "yo")
        val politeModifiers = setOf("beaucoup", "bien", "infiniment", "a", "à", "toi", "vous", "merci", "tous")
        if (tokens.size <= 4 && tokens.all { it in greetings || it in politeModifiers }) return true
        if (tokens.size <= 6 && tokens.first() in greetings && tokens.any { it in setOf("ca", "va", "comment", "toi", "vous", "bien", "journee", "soiree", "monde") }) return true
        if (trimmed in setOf("aide", "aidez-moi", "aide moi", "help", "comment ça marche", "comment ca marche", "que peux-tu faire", "que sais-tu faire", "qui es-tu", "qui es tu", "menu", "options", "bonjour !", "salut !")) return true
        return false
    }

    fun greetingResponse(text: String): String {
        val trimmed = text.trim().lowercase()
        if (trimmed.contains("merci")) {
            return "Avec plaisir ! Je reste là pour adapter tes séances ou noter tes ressentis."
        }
        return "Bonjour ! Je suis ton coach. Tu peux me poser une question, me dire une séance faite (« j’ai couru 8 km en 42 min »), une douleur (« mal à l’épaule droite »), ou me demander d’adapter ta séance."
    }

    /**
     * Ce que le moteur deterministe dit quand il n'a rien reconnu.
     *
     * Nomme parce que c'est la seule remarque qui perd son sens quand c'est le MODELE qui
     * repond : derriere « Quelle est la capitale de la France ? », elle declencherait une
     * revue de confirmation sur un message de conversation. Toutes les autres remarques —
     * un RPE hors bornes, un objectif introuvable — restent valables quel que soit le
     * repondant, et ne doivent jamais etre filtrees.
     */
    const val NOTHING_RECOGNISED = "Aucune donnée structurée suffisamment fiable n’a été reconnue."

    fun parse(text: String, now: Long, zone: ZoneId = ZoneId.systemDefault(), goals: List<Goal> = emptyList(), pack: Pack? = null): AssistantProposal {
        require(text.length in 1..4000)
        val intents = mutableListOf<AssistantIntent>()
        val issues = mutableListOf<String>()
        fat.find(text)?.let { m ->
            val value = m.groupValues[1].replace(',', '.').toDouble()
            if (value > 0) intents += AssistantIntent.Measurement(if(m.groupValues[2]=="kg") "fat" else "fat_pct", value, m.groupValues[2])
        }
        // Every constrained zone of the sentence, not only the one carrying the pain keyword:
        // "mal à la hanche et à l'épaule gauche" used to yield the hip alone, and the engine
        // would then have adapted around the hip while programming the shoulder (PainPhrases).
        val painStatement = PainPhrases.parse(text)
        painStatement.mentions.forEach { mention ->
            intents += AssistantIntent.PainReport(mention.zone, mention.side, mention.intensity)
        }
        if (painStatement.wantsToTrainAnyway) {
            intents += AssistantIntent.AdaptedSessionRequest(painStatement.mentions, painStatement.sameDay)
        }
        runDistance.find(text)?.let { m ->
            val distance=m.groupValues[1].replace(',', '.').toDouble() * 1000.0
            val effort=rpe.find(text)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
            if(!distance.isFinite() || distance<=0) issues += "Précise une distance positive."
            if(effort!=null && (!effort.isFinite() || effort !in 0.0..10.0)) issues += "Le RPE doit être compris entre 0 et 10."
            intents += AssistantIntent.CompletedActivity("run",distance,effort)
        }
        // A timed running target ("courir 23 km en 1 h 45", "semi-marathon en 1 h 50") is a GOAL,
        // not a planned outing. Until 0.33 no rule produced one, so such a request could only be
        // read as plan_activity -> "Course prévue" (docs/DIAGNOSTIC-RECETTE-0.33.md, defect C).
        val flattened = withoutAccents(text)
        val runningGoal = if (wantsGoalOrPlan.containsMatchIn(flattened)) RunningGoalPhrases.parse(text) else null
        if (runningGoal != null) {
            intents += AssistantIntent.RunningGoal(runningGoal, planRequested = wantsPlan.containsMatchIn(flattened))
            if (runningGoal.targetSeconds == null)
                issues += "Temps cible non précisé : indique un chrono (par exemple « en 1 h 45 ») pour obtenir une allure et un plan chiffrés."
            else if (runningGoal.implausiblyFast) issues +=
                "Le chrono indiqué donne une allure de ${RunningGoals.paceLabel(runningGoal.secondsPerKm!!)}, plus rapide que tout record du monde : vérifie le temps saisi."
        }
        val future = text.contains("je compte", true) || text.contains("prévu", true) || text.contains("vais faire", true) ||
            text.contains("besoin d", true) || text.contains("souhaite", true) || text.contains("aimerais", true) || text.contains("séance", true)
        val strengthSport = text.contains("musculation", true) || text.contains("séance de muscu", true) ||
            text.contains("traction", true) || text.contains("pompe", true) || text.contains("squat", true) ||
            text.contains("renforcement", true) || text.contains("gainage", true)
        if (future && strengthSport)
            intents += AssistantIntent.PlannedActivity("strength", null, text.contains("petite", true) || text.contains("légère", true))
        if (runningGoal == null && future && (text.contains("courir", true) || text.contains("course", true))) {
            val at = hour.find(text)?.let { m ->
                val h=m.groupValues[1].toInt()
                val minute=m.groupValues[2].ifBlank { "0" }.toInt()
                if(h !in 0..23 || minute !in 0..59) {
                    issues += "Heure invalide : précise une heure entre 00 h 00 et 23 h 59."
                    return@let null
                }
                val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
                    .plusDays(if(text.contains("demain",true)) 1 else 0)
                    .withHour(m.groupValues[1].toInt()).withMinute(m.groupValues[2].ifBlank { "0" }.toInt())
                    .withSecond(0).withNano(0)
                local.atZone(zone).toInstant().toEpochMilli()
            }
            intents += AssistantIntent.PlannedActivity("run", at, false)
        }
        // Un objectif de course déjà compris n'est pas AUSSI une déclaration libre : les deux
        // ensemble créaient deux objectifs à la confirmation (« 10 km en 35 minutes »), ou la
        // faisaient échouer quand la déclaration libre ne se lisait pas (« c'est 10 km en 35 min »).
        if (runningGoal == null)
            objective.find(text)?.groupValues?.get(1)?.trim()?.takeIf {it.isNotBlank()}
                // V1.1 lot 1 : un objectif que le formulaire ne saurait pas enregistrer n'est plus proposé (puis refusé après le « oui »).
                ?.takeIf { statement -> pack == null || runCatching { GoalDrafts.parse(pack, statement, now).singleOrNull() != null }.getOrDefault(false) }
                ?.let {intents += AssistantIntent.GoalStatement(it)}
        goalStatus.find(text)?.let {m ->
            val status=when {
                m.groupValues[2].contains("pause",true) -> GoalStatus.PAUSED
                m.groupValues[2].contains("maintien",true) -> GoalStatus.MAINTAIN
                else -> GoalStatus.COMPLETE
            }
            intents += AssistantIntent.GoalUpdate(m.groupValues[1].trim(),status=status)
        }
        goalPriority.find(text)?.let {m ->
            val priority=when(m.groupValues[1].lowercase()) {"faible"->0.5;"haute"->1.5;else->1.0}
            intents += AssistantIntent.GoalUpdate(m.groupValues[2].trim(),priority=priority)
        }
        val invalidUpdates=intents.filterIsInstance<AssistantIntent.GoalUpdate>().filter {update ->
            val matches=matchingGoals(update.query,goals)
            if(matches.size!=1) issues += if(matches.isEmpty())
                "Objectif « ${update.query} » introuvable : aucune modification ne sera appliquée."
            else "Objectif « ${update.query} » ambigu : précise son nom."
            matches.size!=1
        }
        intents.removeAll(invalidUpdates.toSet())
        val isGreeting = isGreetingOrHelp(text)
        if (intents.isEmpty() && !isGreeting) issues += NOTHING_RECOGNISED
        return AssistantProposal(text, intents.distinct(), issues.distinct())
    }

    fun materialize(proposal: AssistantProposal, now: Long, zone: ZoneId, pack: Pack? = null, goals: List<Goal> = emptyList(), programs:List<GoalProgram> = emptyList(), id: () -> String = { UUID.randomUUID().toString() }): List<Any> {
        require(proposal.issues.isEmpty()) { "Corrige les informations à préciser avant enregistrement." }
        val currentGoals=goals.associateBy {it.id}.toMutableMap()
        val currentPrograms=programs.associateBy {it.id}.toMutableMap()
        return proposal.intents.flatMap { intent ->
            if(intent is AssistantIntent.ProgramCreate) {
                require(intent.newGoals.size+intent.existingGoals.size in 1..30)
                require(intent.existingGoals.map {it.id}.distinct().size==intent.existingGoals.size)
                intent.existingGoals.forEach {expected ->
                    require(currentGoals[expected.id]==expected && expected.programId==null) {"Un objectif a changé ou appartient déjà à un programme : relance l'analyse."}
                }
                val children=intent.existingGoals+intent.newGoals.map {name ->
                    require(name.isNotBlank() && name.length<=200)
                    Goal(id(),name,null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now)
                }
                val program=GoalProgram(id(),intent.title,intent.description,created=now,modified=now,goalOrder=children.map {it.id})
                require(GoalPrograms.valid(program))
                val attached=children.map {GoalPrograms.attach(program,it,now,inheritPriority=false,inheritDeadline=false)}
                attached.forEach {currentGoals[it.id]=it}
                currentPrograms[program.id]=program
                return@flatMap listOf<Any>(program)+attached
            }
            listOf(when (intent) {
                is AssistantIntent.ProgramCreate -> error("Programme traité séparément")
                // Nothing to record: asking for an adapted session changes what the engine
                // *proposes*, never what the journal holds. The constraints it carries are
                // already recorded as their own PainReport entries.
                is AssistantIntent.AdaptedSessionRequest -> error("Demande d'adaptation : aucune écriture au journal")
                is AssistantIntent.Measurement -> Observation(id(), intent.metric, intent.value, intent.unit, intent.at ?: now, zone.id,
                    Source(Origin.ASSISTANT, "Assistant", at = now), "declared")
                is AssistantIntent.PainReport -> Pain(id(), canonicalPainZone(intent.zone), canonicalPainSide(intent.side), intent.intensity, intent.at ?: now,
                    "Déclaré via assistant", setOf("zone"), note = "Douleur/blessure déclarée ; aucun diagnostic déduit.", redFlag=intent.redFlag)
                is AssistantIntent.PlannedActivity -> Activity(id(), intent.sport, intent.at ?: now, zone.id,
                    rpe = null, sources = listOf(Source(Origin.ASSISTANT, "Assistant", at = now)),
                    context = if (intent.light) "light" else "normal", state = ActivityState.PLANNED)
                is AssistantIntent.CompletedActivity -> RawActivityObservation(id(),
                    Activity(intent.canonicalId ?: id(), intent.sport, intent.at ?: now, zone.id, distanceM = intent.distanceM, rpe = intent.rpe,
                        context = if(intent.dateOnly) "Date déclarée ; heure inconnue" else "normal",
                        sources = listOf(Source(Origin.ASSISTANT, "Assistant", at = now))), receivedAt = now)
                is AssistantIntent.FreeGoal -> Goal(id(),intent.name,null,"custom_progress",intent.target,intent.unit,1.0,null,GoalStatus.ACTIVE,now,now,lowerIsBetter=intent.lowerIsBetter)
                is AssistantIntent.RunningGoal -> RunningGoals.timedGoal(
                    requireNotNull(pack) {"Pack requis pour créer un objectif de course."},intent.request,now,id())
                is AssistantIntent.GoalStatement -> GoalDrafts.parse(requireNotNull(pack) {"Pack requis pour créer un objectif."},intent.text,now)
                    .singleOrNull()?.goal ?: error("Objectif à préciser dans le formulaire structuré.")
                is AssistantIntent.GoalUpdate -> matchingGoals(intent.query,currentGoals.values.toList()).single().let {goal ->
                    goal.copy(status=intent.status ?: goal.status,priority=intent.priority ?: goal.priority,
                        inheritProgramPriority=if(intent.priority!=null) false else goal.inheritProgramPriority,modified=now).also {currentGoals[it.id]=it}
                }
                is AssistantIntent.ProgramIdUpdate -> requireNotNull(currentPrograms[intent.id]).let {current ->
                    require(current==intent.expected) {"Le programme a changé depuis l'aperçu : relance l'analyse."}
                    current.copy(status=intent.status,modified=now).also {currentPrograms[it.id]=it}
                }
                is AssistantIntent.GoalIdUpdate -> requireNotNull(currentGoals[intent.id]).let { current ->
                    require(intent.expected==null || current==intent.expected) {"L'objectif a changé depuis l'aperçu : relance l'analyse."}
                    current.copy(status=intent.status,modified=now).also {currentGoals[it.id]=it}
                }
            })
        }

    }

    private fun matchingGoals(query:String,goals:List<Goal>):List<Goal> {
        val words=query.lowercase().split(Regex("[^a-zà-ÿ0-9]+")) .filter {it.length>2 || it.any(Char::isDigit)}.toSet()
        if(words.isEmpty()) return emptyList()
        return goals.filter {goal ->
            val hay=goal.name.lowercase().split(Regex("[^a-zà-ÿ0-9]+" )).filter {it.length>2 || it.any(Char::isDigit)}.toSet()
            words.all {it in hay}
        }
    }
}
