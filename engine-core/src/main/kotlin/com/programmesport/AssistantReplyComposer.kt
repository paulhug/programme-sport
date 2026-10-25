package com.programmesport

/**
 * Splits what the assistant says from what it did.
 *
 * Until 0.33 the thread displayed the technical receipt — "0 modification(s) proposée(s), sans
 * enregistrement automatique" — because that string was stored in `AssistantTurn.answer` and
 * rendered as the reply. The model's own sentence existed (`AssistantLanguagePlan.answer`,
 * carried into `AssistantInterpretation.explanation`) but was never shown and never persisted.
 *
 * [reply] is what belongs in the bubble: a sentence in plain French. [receipt] is the technical
 * summary, shown afterwards and secondary. Both are pure functions of the interpretation, so
 * the wording is unit-tested rather than assembled inside a composable.
 */
object AssistantReplyComposer {

    /** The natural-language answer shown in the thread. Never a counter, never a receipt. */
    fun reply(interpretation: AssistantInterpretation, greeting: String? = null): String {
        if (greeting != null) return greeting
        val modelProse = interpretation.explanation.trim()
        if (modelProse.isNotEmpty() && !looksTechnical(modelProse)) return modelProse
        return describe(interpretation)
    }

    /**
     * La réponse du modèle telle qu'elle s'affiche : trois phrases ou trois éléments au plus, sauf
     * si [userText] demande le détail (« détaille », « explique », « pourquoi », « tout »). Ce qui
     * est retiré se retrouve en le demandant ; [describe], qui dit ce qui sera écrit après
     * confirmation, n'est jamais raccourci.
     */
    fun brief(answer: String, userText: String): String =
        AssistantBrevity.limit(answer, AssistantBrevity.detailRequested(userText))

    /** A fallback notice is not an answer; it belongs to the diagnostic, not to the reply. */
    private fun looksTechnical(text: String): Boolean =
        text.startsWith("Compréhension déterministe") || text.startsWith("Délai de réflexion") ||
            Regex("^\\d+ modification").containsMatchIn(text)

    /**
     * Ce que répond le moteur seul — **en disant pourquoi il est seul**.
     *
     * « Un repli déterministe ne doit plus être présenté comme un Assistant conversationnel » :
     * la phrase rendue jusqu'ici était « Je n'ai pas réussi à en tirer quelque chose d'assez
     * sûr… Reformulez ». Elle renvoie la personne à sa formulation, alors que la cause est
     * ailleurs et qu'elle est connue : aucun modèle n'est installé, ou l'IA locale est
     * désactivée. Reformuler ne changera rien, et le lui laisser croire est le genre de
     * politesse qui fait perdre dix minutes.
     *
     * La cause est donc jointe à la phrase, avec ce qu'il faut faire. Quand le moteur a
     * réellement compris quelque chose — une douleur, une séance, un objectif — il répond ce
     * qu'il a compris et rien d'autre : il n'a alors pas échoué, et s'excuser serait faux.
     */
    fun withoutModel(interpretation: AssistantInterpretation, reason: AssistantFallbackReason): String {
        val understood = describe(interpretation)
        if (interpretation.proposal.intents.isNotEmpty()) return understood
        val cause = when (reason) {
            AssistantFallbackReason.MODEL_NOT_INSTALLED,
            AssistantFallbackReason.LOCAL_MODEL_DISABLED -> AssistantEngineDiagnosis.explanation(reason)
            else -> return understood
        }
        return "Je n'ai rien pu tirer de sûr de cette phrase, et ce n'est probablement pas la " +
            "faute de ta formulation : $cause"
    }

    /**
     * Describes in plain French what was understood, when no usable model prose is available.
     * This is what the deterministic path now answers instead of a bare counter.
     */
    fun describe(interpretation: AssistantInterpretation): String {
        val intents = interpretation.proposal.intents
        if (intents.isEmpty()) {
            return interpretation.questions.firstOrNull()
                ?: "Je n'ai pas réussi à en tirer quelque chose d'assez sûr pour te le proposer. " +
                "Reformule, ou passe par le formulaire : ton texte est conservé."
        }
        val sentences = intents.mapNotNull(::sentence)
        val head = when (sentences.size) {
            0 -> "J'ai compris ta demande."
            1 -> sentences.single()
            else -> "J'ai compris plusieurs choses : " + sentences.joinToString(" ; ")
        }
        return head + " " + closing(interpretation)
    }

    /** The exact trailing sentence [describe] appends while a proposal still awaits confirmation.
     *  Kept as a constant so [confirmed] can find and replace it — see its doc. */
    const val AWAITING_CONFIRMATION = "Rien n'est enregistré tant que tu n'as pas confirmé."

    private fun closing(interpretation: AssistantInterpretation): String {
        val issues = interpretation.proposal.issues
        return when {
            issues.isNotEmpty() -> "Il me manque encore quelque chose avant d'enregistrer : " +
                issues.joinToString(" ") + " Rien n'est enregistré pour l'instant."
            else -> AWAITING_CONFIRMATION
        }
    }

    /**
     * Rewrites a persisted [AssistantTurn.answer] once its proposal has actually been confirmed
     * and written to the journal.
     *
     * Until this fix, confirming left [AssistantTurn.answer] untouched — deliberately, so
     * reopening a conversation would not replace the assistant's sentence with a bare receipt
     * (defect D, 0.34). But when that sentence ends with [AWAITING_CONFIRMATION], leaving it
     * untouched produces exactly the contradiction reported after 0.34: the bubble still reads
     * "rien n'est enregistré" while the receipt underneath, updated separately, already says
     * "confirmées et enregistrées" — both shown at once, about the same turn. Swapping only the
     * trailing clause keeps the rest of the sentence (what was understood) intact.
     */
    fun confirmed(answer: String): String =
        if (answer.endsWith(AWAITING_CONFIRMATION))
            answer.removeSuffix(AWAITING_CONFIRMATION) + "C'est enregistré dans le journal local."
        else answer

    private fun sentence(intent: AssistantIntent): String? = when (intent) {
        is AssistantIntent.AdaptedSessionRequest -> {
            val zones = intent.constraints.joinToString(", ") { mention ->
                (BodyLocation.zones[mention.zone] ?: mention.zone) +
                    (mention.side.takeIf { it != "unknown" }?.let { " $it" } ?: "")
            }
            "Tu veux t'entraîner " + (if (intent.sameDay) "aujourd'hui" else "malgré tout") +
                (if (zones.isBlank()) "" else " en tenant compte de : $zones") +
                ". La séance proposée évite ces zones plutôt que de renoncer à s'entraîner."
        }
        is AssistantIntent.RunningGoal -> {
            val request = intent.request
            val km = java.math.BigDecimal.valueOf(request.distanceM / 1000)
                .stripTrailingZeros().toPlainString().replace('.', ',')
            val target = request.targetSeconds
            if (target != null)
                "Tu vises $km km en ${RunningGoals.durationLabel(target)}, soit une allure de " +
                    "${RunningGoals.paceLabel(request.secondsPerKm!!)}." +
                    if (intent.planRequested) " Je peux construire la feuille de route correspondante." else ""
            else "Tu vises $km km, sans chrono cible pour l'instant."
        }
        is AssistantIntent.PainReport ->
            // The intent carries the canonical zone key; a person is shown its label.
            "Tu signales une douleur : ${BodyLocation.zones[intent.zone] ?: intent.zone}" +
                (intent.side.takeIf { it != "unknown" }?.let { " $it" } ?: "") +
                (intent.intensity?.let { ", intensité $it/10" } ?: ", sans intensité précisée") + "."
        is AssistantIntent.CompletedActivity ->
            "Tu as fait une séance de ${sportLabel(intent.sport)}" +
                (intent.distanceM?.let { ", ${java.math.BigDecimal.valueOf(it / 1000).stripTrailingZeros().toPlainString().replace('.', ',')} km" } ?: "") + "."
        is AssistantIntent.PlannedActivity -> "Tu prévois une séance de ${sportLabel(intent.sport)}."
        is AssistantIntent.Measurement -> "Tu déclares ${ContextLabels.metric(intent.metric)} : ${number(intent.value)} ${intent.unit}."
        is AssistantIntent.FreeGoal -> "Tu veux un nouvel objectif : ${intent.name}."
        is AssistantIntent.GoalStatement -> "Tu veux un nouvel objectif : ${intent.text}."
        is AssistantIntent.ProgramCreate -> "Tu veux créer le programme « ${intent.title} »."
        is AssistantIntent.GoalUpdate -> "Tu veux modifier l'objectif « ${intent.query} »."
        is AssistantIntent.GoalIdUpdate, is AssistantIntent.ProgramIdUpdate -> null
    }

    private fun sportLabel(sport: String) = when (sport) {
        "run" -> "course"; "bike" -> "vélo"; "swim" -> "natation"; "walk" -> "marche"
        "strength" -> "renforcement"; "mobility" -> "mobilité"; else -> sport
    }

    /** The technical summary, shown under the reply rather than in place of it. */
    fun receipt(interpretation: AssistantInterpretation, evidenceCount: Int, analysisAvailable: Boolean): String {
        val parts = mutableListOf<String>()
        val proposed = interpretation.proposal.intents.size
        if (proposed > 0) parts += "$proposed modification(s) proposée(s), sans enregistrement automatique."
        if (interpretation.navigation.isNotEmpty()) parts += "${interpretation.navigation.size} destination(s) trouvée(s)."
        if (interpretation.retrieval.isNotEmpty()) parts += "$evidenceCount fait(s) retrouvé(s) ; pages supplémentaires consultables."
        if (interpretation.analyses.isNotEmpty()) parts +=
            if (analysisAvailable) "Analyse du moteur local disponible."
            else "Confirmez les déclarations avant de recalculer la séance."
        return parts.joinToString(" ")
    }
}
