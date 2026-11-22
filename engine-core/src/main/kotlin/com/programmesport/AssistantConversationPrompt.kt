package com.programmesport

/**
 * Ce qui part réellement au modèle, dans une conversation PERSISTANTE.
 *
 * ## Le défaut que cette forme corrige
 *
 * En 0.41, chaque message ouvrait une conversation neuve du moteur d'inférence : les instructions
 * (1 600 à 5 000 caractères), le profil, quatre tours précédents et le message étaient préremplis
 * à CHAQUE tour. Sur le processeur d'un téléphone, ce préremplissage coûte l'essentiel du temps
 * — c'est la plus grande part de la minute mesurée sur Galaxy avec Ministral 3B.
 *
 * Désormais :
 *
 *  · la **préface** — instructions stables et date locale — est préremplie UNE fois, à
 *    l'ouverture de l'Assistant, pendant que la personne écrit ;
 *  · chaque **tour** n'envoie que le message et, quand le moteur a calculé quelque chose, un
 *    bloc « NOTES DU COACH » de quelques lignes ;
 *  · l'**historique** n'est rejoué que lorsque la conversation du moteur doit être reconstruite
 *    (processus relancé, profil modifié, fenêtre pleine) — et il l'est alors pour que « alors »
 *    garde son référent après une fermeture de l'application.
 */
object AssistantConversationPrompt {

    /** Ce que le profil peut occuper dans la préface. Au-delà, AthleteContext retire ce qui sert le moins. */
    const val PROFILE_CHARACTERS = 1600

    /** Tours rejoués quand la conversation du moteur est reconstruite. */
    const val REPLAYED_TURNS = 6

    /**
     * L'en-tête du bloc de faits sous un message. Jusqu'au premier banc réel il s'appelait
     * « MOTEUR » — et le modèle répondait « le moteur indique… » : un mot de la mécanique
     * interne dans la conversation. Des notes du coach sont, pour lui, ses propres notes.
     */
    const val NOTES = "NOTES DU COACH"

    /** Stable for one local day; current personal facts belong to the requesting turn. */
    fun preface(instructions: String, sources: AthleteSources, now: Long, zone: java.time.ZoneId): String {
        val day = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val consent = if (sources.settings.assistantHealthAccess) "Données santé locales : accès activé." else "Données santé locales : accès désactivé, aucune mesure ni douleur transmise."
        return "$instructions\n$consent\nDate actuelle : $day ($zone). Les faits des échanges anciens décrivent leur date, pas nécessairement la situation actuelle." +
            aboutMe(sources.settings.assistantAboutMe)
    }

    /** Ce que la personne a déclaré pour l'assistant : à appliquer, jamais à recopier ; borné et nettoyé. */
    fun aboutMe(text: String): String {
        val clean = text.replace(Regex("[\\u0000-\\u0008\\u000B-\\u001F]"), " ").trim().take(Settings.ABOUT_ME_MAX)
        return if (clean.isEmpty()) "" else "\nÀ savoir sur la personne, déclaré par elle (applique-le sans le recopier ni le citer) :\n$clean"
    }

    /** Refresh only relevant personal context, without putting it in the persistent prefix. */
    fun contextualize(text: String, plan: AssistantTurnPlan, world: AssistantWorld): AssistantTurnPlan {
        val model = AssistantModelPrivacy.readerWorld(world)
        val safePlan=AssistantModelPrivacy.markGoalFacts(plan,world)
        // V1.1 : « où j'en suis ? », « mon programme », « mes repères » reçoivent aussi le contexte des programmes.
        val aboutProgress = Regex("(?i)programme|objectif|progr[eè]s|rep[eè]re|o[uù] j.en suis|ambition|record|palier").containsMatchIn(text)
        if (!aboutProgress && !AssistantSignals.aboutSport(text) && plan.topic !in setOf(AssistantTopic.TODAY_ADVICE,
                AssistantTopic.ADAPT_SESSION, AssistantTopic.PAIN, AssistantTopic.PLAN_REQUEST,
                AssistantTopic.GOAL_FOLLOW_UP, AssistantTopic.RUNNING_GOAL, AssistantTopic.COMEBACK)) return safePlan
        val profile = AthleteContext.compose(text, AssistantModelPrivacy.sources(model.sources), PROFILE_CHARACTERS, model.now, model.zone)
        val date = java.time.Instant.ofEpochMilli(model.now).atZone(model.zone).toLocalDate()
        // V1.1 : l'IA connaît les programmes en cours et les repères à jour (déclarés, puis battus en séance).
        val programs = AssistantModelPrivacy.modelGoals(model.goals,model.settings.assistantHealthAccess).filter { com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(it) && Coach.active(it) }.take(2).mapNotNull { g ->
            val sheet = com.programmesport.programme.ProgramSheet.parse(g.name, date, model.pack.exercises)
            if (sheet.goals.isEmpty()) return@mapNotNull null
            val refs = com.programmesport.programme.ProgramReferences.read(sheet, model.input, model.tests, model.now, model.observations)
            "Programme en cours" + (sheet.deadline?.let { " (échéance $it)" } ?: "") + " :\n" +
                sheet.goals.joinToString("\n") { "- " + com.programmesport.programme.ProgramSheet.lineFr(it) } +
                (if (refs.isEmpty()) "" else "\nRepères actuels :\n" + refs.joinToString("\n") { "- " + com.programmesport.programme.ProgramReferences.lineFr(it) })
        }
        // Recette S21+ : les objectifs simples (hors ambitions) restaient invisibles de l'IA ; « où j'en suis ? » doit les voir.
        val visible = AssistantModelPrivacy.modelGoals(model.goals, model.settings.assistantHealthAccess)
        val titles = AssistantModelPrivacy.modelPrograms(model.programs, model.goals, model.settings.assistantHealthAccess).associate { it.id to it.title }
        val plain = visible.filter { Coach.active(it) && !com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(it) }
            .sortedByDescending { it.priority }.take(8)
        val goalsFact = if (!aboutProgress || plain.isEmpty()) null else "Objectifs actifs :\n" + plain.joinToString("\n") { g ->
            "- " + g.name.take(80) + (g.target?.let { t -> " · cible ${if (t % 1.0 == 0.0) t.toLong().toString() else t.toString()} ${g.unit}".trimEnd() } ?: "") +
                (g.deadline?.let { d -> " · échéance ${java.time.Instant.ofEpochMilli(d).atZone(model.zone).toLocalDate()}" } ?: "") +
                (g.programId?.let(titles::get)?.let { " · programme « ${it.take(60)} »" } ?: "")
        }
        val withPrograms = (if (programs.isEmpty()) safePlan else safePlan.copy(facts = safePlan.facts + programs))
            .let { if (goalsFact == null) it else it.copy(facts = it.facts + goalsFact) }
        return if (profile.isBlank()) withPrograms else withPrograms.copy(facts = withPrograms.facts + "Contexte personnel au $date (${model.zone}) :\n$profile")
    }

    /** Le message d'un tour : la phrase de la personne, puis les notes du moteur s'il y en a. */
    fun turn(text: String, plan: AssistantTurnPlan): String = text.trim() + notes(plan.facts, plan.actions)

    /**
     * Les faits, puis les boutons que la personne verra sous la réponse : le modèle sait ainsi
     * ce qu'un « oui » ouvrira, et il pose sa question sur ce que l'application fera vraiment
     * plutôt que de proposer ce qu'elle ne sait pas faire.
     */
    private fun notes(facts: List<String>, actions: List<AssistantAction>): String {
        val lines = facts.map { "- $it" } + listOfNotNull(actions.takeIf { it.isNotEmpty() }?.let { buttons ->
            "- Boutons sous ta réponse : " + buttons.joinToString(", ") { "« ${it.label} »" } +
                ". Un « oui » de la personne ouvre « ${buttons.first().label} »."
        })
        return if (lines.isEmpty()) "" else "\n\n$NOTES :\n" + lines.joinToString("\n")
    }

    /**
     * Ce que le rejeu peut occuper, en caractères. Depuis la 0.43 une réponse peut faire deux
     * paragraphes : quatre échanges complets ne tiennent plus toujours dans la fenêtre avec la
     * préface, et une conversation qui ne s'ouvre pas est pire qu'une conversation qui a oublié
     * le début d'une longue explication.
     */
    const val REPLAY_CHARACTERS = 4000
    /** IA en ligne : les 24 derniers échanges, 30 000 caractères au plus (≈ 8 000 jetons), réponses de 2 500 caractères. */
    const val ONLINE_REPLAYED_TURNS = 24
    const val ONLINE_REPLAY_CHARACTERS = 30_000
    private const val ONLINE_ANSWER_CHARACTERS = 2500
    private const val REPLAYED_ANSWER_CHARACTERS = 900

    /** Les échanges rejoués à la reconstruction, du plus ancien au plus récent, dans [REPLAY_CHARACTERS]. */
    fun replay(previous: List<AssistantTurn>, online: Boolean = false): List<Pair<String, String>> {
        val kept = ArrayDeque<Pair<String, String>>()
        var used = 0
        // Recette 19/11 : l'IA en ligne (fenêtre de plus de 100 000 jetons) garde bien plus du fil que le modèle du téléphone.
        val budget = if (online) ONLINE_REPLAY_CHARACTERS else REPLAY_CHARACTERS
        val answerMax = if (online) ONLINE_ANSWER_CHARACTERS else REPLAYED_ANSWER_CHARACTERS
        val recent = previous.takeLast(if (online) ONLINE_REPLAYED_TURNS else REPLAYED_TURNS)
        for (turn in recent.asReversed()) {
            if (turn.answer.isBlank()) continue
            // V1.1 lot 3 : seules les notes du dernier échange sont rejouées. Les répéter sous chaque ancien tour
            // remplissait la fenêtre du modèle local, qui jetait alors toute la conversation.
            val pair = if (turn !== recent.last()) turn.userText to shorten(turn.answer, answerMax) else {
                val datedFacts = listOf("Échange du ${java.time.Instant.ofEpochMilli(turn.at)} : ces faits décrivent cette date.") + turn.engineFacts
                (turn.userText + notes(datedFacts, turn.actions)) to shorten(turn.answer, answerMax)
            }
            val size = pair.first.length + pair.second.length
            if (kept.isNotEmpty() && used + size > budget) break
            kept.addFirst(pair)
            used += size
        }
        return kept.toList()
    }

    /** Une longue réponse rejouée garde ses premières phrases entières. */
    private fun shorten(answer: String, max: Int = REPLAYED_ANSWER_CHARACTERS): String {
        if (answer.length <= max) return answer
        val cut = answer.take(max)
        val end = cut.lastIndexOfAny(charArrayOf('.', '!', '?'))
        return (if (end > 200) cut.substring(0, end + 1) else cut) + " […]"
    }

    /**
     * Ce que le modèle doit apprendre du tour précédent quand la personne n'a pas lu ce qu'il a
     * écrit : une phrase retirée par le garde-fou, ou une réponse entière remplacée par celle du
     * moteur. Vide sinon.
     *
     * Jusqu'ici la conversation du moteur était alors abandonnée et reconstruite — juste, mais le
     * banc réel l'a chiffré : 7,8 s avant le premier mot du tour suivant, pour repréremplir
     * 900 jetons. Une ligne de note coûte quelques dizaines de jetons et garde le même effet :
     * le modèle sait ce que la personne a réellement lu.
     */
    fun correction(previous: List<AssistantTurn>): String {
        val last = previous.lastOrNull() ?: return ""
        val report = last.engineReport
        if (report.rawOutput.isBlank()) return ""
        val read = last.answer.trim().take(400)
        return when {
            report.engine == AssistantEngine.DETERMINISTIC && report.reason == AssistantFallbackReason.MODEL_OUTPUT_REJECTED ->
                "Ta réponse précédente n'a pas été montrée ; la personne a lu à la place : « $read »."
            report.checks.any { !it.blocking && it.stage != AssistantReplyGuard.STAGE_CLEANUP } ->
                "Ta réponse précédente a été raccourcie avant d'être lue ; la personne a lu seulement : « $read ». " +
                    "Si elle demande la suite ou le détail, développe ce qui manquait ; sinon, ne le répète pas."
            else -> ""
        }
    }

    /** [message] avec la note [correction] en tête de ses notes, ou dans un bloc à elle. */
    fun withCorrection(message: String, correction: String): String {
        if (correction.isBlank()) return message
        val header = "\n\n$NOTES :\n"
        val at = message.indexOf(header)
        return if (at < 0) "$message$header- $correction"
        else message.substring(0, at + header.length) + "- $correction\n" + message.substring(at + header.length)
    }

    /**
     * Tout ce que le modèle avait le droit de citer pour CE tour : le profil, les messages de la
     * personne et les calculs du moteur de la conversation, y compris celui du tour en cours.
     * C'est la référence du contrôle des chiffres ([AssistantReplyGuard]).
     */
    fun grounding(preface: String, previous: List<AssistantTurn>, text: String, plan: AssistantTurnPlan): String =
        buildString {
            appendLine(preface)
            previous.takeLast(12).forEach { turn ->
                appendLine(turn.userText)
                turn.engineFacts.forEach(::appendLine)
            }
            appendLine(text)
            plan.facts.forEach(::appendLine)
        }

    /** Empreinte stable de la préface : une préface changée exige une nouvelle conversation du moteur. */
    fun key(conversation: String, preface: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(preface.toByteArray(Charsets.UTF_8))
        return conversation + ":" + digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
