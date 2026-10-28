package com.programmesport

/**
 * Lecture d'une demande en français courant : normalisation, intention, cible, temps, modalité.
 * Aucune liste de phrases figées. Aucune écriture. Un identifiant n'est repris que s'il est
 * déjà dans le contexte sélectionné ou s'il est l'unique objet du journal qui correspond.
 */
object ConversationUnderstanding {
    fun answer(text: String, world: AssistantWorld, previous: List<AssistantTurn>): AssistantTurnPlan? {
        val reading = read(text, previous)
        if (reading.intent == UtteranceIntent.UNKNOWN && reading.modality == UtteranceModality.QUESTION) return null
        val proposal = AssistantProposal(text, emptyList(), emptyList())
        fun said(facts: List<String>, fallback: String, capability: CapabilityResult? = null, actions: List<AssistantAction> = emptyList()) =
            AssistantTurnPlan(AssistantTopic.ANALYSIS, proposal, facts, actions, fallback, capability = capability)
        when (reading.modality) {
            UtteranceModality.NEGATION -> return said(
                listOf("Modalité — négation. Aucune modification n'est préparée."),
                "Rien n'est modifié.",
            )
            UtteranceModality.HYPOTHETICAL -> return said(
                listOf("Modalité — hypothèse. Ce n'est pas une mutation. Cible ${reading.target ?: "non précisée"}, temps ${reading.time ?: "non précisé"}."),
                "C'est une hypothèse : rien n'est déplacé ni annulé.",
            )
            else -> Unit
        }
        if (reading.modality == UtteranceModality.CONFIRMATION) return said(
            listOf("Modalité — confirmation conversationnelle. Elle n'est pas une validation d'écriture."),
            "Une confirmation dans la conversation n'écrit rien.",
        )
        val stale = staleContext(world, previous)
        if (stale != null && reading.effect == UtteranceEffect.PREPARE) return said(listOf("Révision — $stale"), stale)
        reading.missing?.let { return said(listOf("Manque — $it"), it) }
        val request = reading.request ?: return null
        val result = CapabilityCatalog.execute(request, CapabilityContext(world, CapabilityCaller.COPILOT, text, previous))
        val note = reading.note?.let { listOf(it) }.orEmpty()
        val sourced = sourced(AssistantSignals.flatten(text), reading.target, result)
        return result.plan(text).let { it.copy(facts = note + sourced + it.facts, fallback = reading.note ?: it.fallback) }
    }

    fun read(text: String, previous: List<AssistantTurn> = emptyList()): UtteranceReading {
        val flat = AssistantSignals.flatten(text)
        val last = if (anaphoric(flat)) previous.lastOrNull()?.let { read(it.userText) } else null
        val prior = if (anaphoric(flat)) previous.dropLast(1).lastOrNull()?.let { read(it.userText) } else null
        val several = last?.target != null && prior?.target != null && last.target != prior.target
        val modality = modality(flat)
        val target = target(flat) ?: if (several) null else last?.target
        val time = time(flat) ?: last?.time
        val intent = intent(flat)
        val (request, missing, note) = route(flat, intent, target, time, modality, anaphoric(flat))
        return UtteranceReading(modality, intent, target, time, effect(intent, modality, request), request, missing, note)
    }

    private fun modality(flat: String): UtteranceModality = when {
        Regex("\\bne change rien\\b|\\bfinalement ne\\b|\\bn annule pas\\b|\\bne .*\\bpas\\b").containsMatchIn(flat) &&
            !Regex("\\bpourquoi\\b|\\bcomment\\b").containsMatchIn(flat) -> UtteranceModality.NEGATION
        Regex("\\bet si\\b").containsMatchIn(flat) -> UtteranceModality.HYPOTHETICAL
        Regex("^(?:oui|ok|d accord|valide|je confirme|c est bon)\\.?$").containsMatchIn(flat) -> UtteranceModality.CONFIRMATION
        Regex("\\?|\\b(comment|pourquoi|quand|quelle|quel|est ce que|montre|retrouve)\\b").containsMatchIn(flat) -> UtteranceModality.QUESTION
        else -> UtteranceModality.ORDER
    }

    private fun anaphoric(flat: String) =
        Regex("\\b(celle la|celle|la precedente|ses exercices|et si|et sur|pourquoi celle|compare avec)\\b").containsMatchIn(flat)

    private fun target(flat: String): String? = when {
        Regex("\\brecords?\\b").containsMatchIn(flat) -> "records"
        Regex("\\btests?\\b").containsMatchIn(flat) -> "test"
        Regex("\\bsquat\\b").containsMatchIn(flat) -> "squat"
        Regex("\\bdisponibilites?\\b").containsMatchIn(flat) -> "availability"
        Regex("\\bobjectifs?\\b").containsMatchIn(flat) -> "goals"
        Regex("\\bexercices?\\b").containsMatchIn(flat) -> "exercises"
        Regex("\\bjambes\\b").containsMatchIn(flat) -> "legs"
        Regex("\\b(course|courir|endurance|sorties?)\\b").containsMatchIn(flat) -> "run"
        Regex("\\bseances?\\b").containsMatchIn(flat) -> "session"
        Regex("\\bsemaine\\b").containsMatchIn(flat) -> "week"
        else -> null
    }

    private fun time(flat: String): String? = when {
        Regex("\\bsemaine prochaine\\b|\\bsemaine suivante\\b").containsMatchIn(flat) -> "next_week"
        Regex("\\bsemaine derniere\\b|\\bsemaine precedente\\b").containsMatchIn(flat) -> "last_week"
        Regex("\\btrois derniers mois\\b|\\b3 derniers mois\\b").containsMatchIn(flat) -> "three_months"
        Regex("\\bderniers jours\\b").containsMatchIn(flat) -> "recent_days"
        Regex("\\bdemain\\b").containsMatchIn(flat) -> "tomorrow"
        Regex("\\bjeudi\\b").containsMatchIn(flat) -> "thursday"
        Regex("\\bmercredi\\b").containsMatchIn(flat) -> "wednesday"
        Regex("\\bprecedente\\b|\\bdernier\\b|\\bderniere\\b").containsMatchIn(flat) -> "previous"
        else -> null
    }

    private fun intent(flat: String): UtteranceIntent = when {
        Regex("\\b(pause|annule|modifie|moins de temps|prefere|autre possibilite)\\b").containsMatchIn(flat) -> UtteranceIntent.PREPARE
        Regex("\\b(retrouve|dernier test)\\b").containsMatchIn(flat) -> UtteranceIntent.HISTORY
        Regex("\\b(prepare|moins de temps|prefere|autre possibilite)\\b").containsMatchIn(flat) -> UtteranceIntent.PROGRAM
        Regex("\\b(passee|passe|progresse|pourquoi|travaille|compatibles|difference|revue|bilan)\\b").containsMatchIn(flat) -> UtteranceIntent.ANALYSE
        else -> UtteranceIntent.UNKNOWN
    }

    private fun route(
        flat: String,
        intent: UtteranceIntent,
        target: String?,
        time: String?,
        modality: UtteranceModality,
        anaphoric: Boolean,
    ): Triple<CapabilityRequest?, String?, String?> {
        if (modality == UtteranceModality.NEGATION || modality == UtteranceModality.HYPOTHETICAL || modality == UtteranceModality.CONFIRMATION)
            return Triple(null, null, null)
        if (Regex("\\bmoins de temps\\b").containsMatchIn(flat))
            return Triple(null, "Le nombre de minutes du ${time ?: "jour"} manque. Rien n'est écrit.", null)
        if (Regex("\\bprefere\\b").containsMatchIn(flat))
            return Triple(null, "Changer la priorité demande une modification explicite de l'objectif. Rien n'est écrit.", null)
        if (Regex("\\bautre possibilite\\b").containsMatchIn(flat))
            return Triple(null, "Une autre trajectoire se compare au planning, sur demande, sans adoption.", null)
        if (Regex("\\bdisponibilites\\b").containsMatchIn(flat))
            return Triple(null, "La saisie des disponibilités s'ouvre à part. Rien n'est écrit ici.", null)
        if (Regex("\\bannule\\b").containsMatchIn(flat))
            return Triple(null, "L'annulation exige une seule activité prévue identifiée. Rien n'est annulé.", null)
        if (Regex("\\bpause\\b").containsMatchIn(flat) && Regex("\\bobjectif\\b").containsMatchIn(flat))
            return Triple(null, "Précisez l'objectif à mettre en pause. Aucun identifiant n'est deviné.", null)
        if (Regex("\\bexercices\\b").containsMatchIn(flat))
            return Triple(null, "Il manque l'identifiant de la séance. Rien n'est ouvert.", null)
        if (Regex("\\bcompare\\b").containsMatchIn(flat) && !JournalLookup.namesPeriod(flat)) {
            if (target == null)
                return Triple(null, "La cible de la comparaison n'est pas unique. Précisez l'objet. Aucun identifiant n'est deviné.", null)
            return Triple(CapabilityRequest.History(flat), null, "Comparaison en lecture. Aucune séance n'est modifiée.")
        }
        if (anaphoric && target == null)
            return Triple(null, "La cible n'est pas unique. Précisez l'objet. Aucun identifiant n'est deviné.", null)
        if (intent == UtteranceIntent.HISTORY || time == "three_months" || time == "recent_days")
            return Triple(CapabilityRequest.History(flat), null, null)
        val weekQuestion = target == "week" && Regex("\\b(passee|comment|revue|bilan|difference|prepare)\\b").containsMatchIn(flat)
        val runQuestion = target == "run" && (
            Regex("\\bje progresse\\b|\\bprogresse en\\b").containsMatchIn(flat) ||
                (Regex("\\bpourquoi\\b").containsMatchIn(flat) && Regex("\\bseance\\b|\\bpourquoi celle\\b").containsMatchIn(flat))
            )
        val goalsQuestion = target == "goals" && Regex("\\bcompatibles\\b").containsMatchIn(flat)
        val legsQuestion = target == "legs" && Regex("\\bpourquoi\\b").containsMatchIn(flat)
        if (weekQuestion || runQuestion || goalsQuestion || legsQuestion)
            return Triple(CapabilityRequest.WeekReview, null, if (Regex("\\bprepare\\b").containsMatchIn(flat))
                "La revue est lue. L'adoption reste la confirmation « Prépare ma semaine proposée ». Rien n'est écrit." else null)
        if (Regex("\\bprepare\\b").containsMatchIn(flat) && target == "week")
            return Triple(CapabilityRequest.WeekReview, null, "La revue est lue. L'adoption reste la confirmation « Prépare ma semaine proposée ». Rien n'est écrit.")
        return Triple(null, null, null)
    }

    /** Un objet choisi qui n'est plus dans le journal courant n'autorise aucune préparation. */
    private fun staleContext(world: AssistantWorld, previous: List<AssistantTurn>): String? {
        val selection = previous.lastOrNull()?.selectedContext ?: return null
        val id = selection.id ?: return null
        val present = when (selection.kind) {
            "goal" -> world.goals.any { it.id == id }
            "activity" -> world.activities.any { it.id == id }
            else -> true
        }
        return if (present) null else "Le contexte choisi est périmé : l'objet n'est plus dans le journal. Rien n'est écrit."
    }

    /** Faits, raison, limites et suivi, repris du résultat moteur. Aucun chiffre ajouté. */
    private fun sourced(flat: String, target: String?, result: CapabilityResult): List<String> {
        val report = (result.value as? CapabilityValue.WeekReview)?.report ?: return emptyList()
        val out = mutableListOf<String>()
        val whySession = target == "run" && Regex("\\bpourquoi\\b").containsMatchIn(flat) &&
            Regex("\\bseance\\b|\\bpourquoi celle\\b").containsMatchIn(flat)
        when {
            target == "run" && Regex("\\bje progresse\\b|\\bprogresse en\\b").containsMatchIn(flat) -> {
                val proved = report.learned.filter { it.kind == LearnedKind.PROVED_PROGRESSION }
                val limited = report.learned.filter { it.kind == LearnedKind.INSUFFICIENT }
                out += when {
                    proved.isNotEmpty() -> "Constat — progression mesurée : " + proved.take(2).joinToString(" ") { it.proseFr }
                    limited.isNotEmpty() -> "Constat — constat limité : " + limited.take(2).joinToString(" ") { it.proseFr }
                    else -> "Constat — non comparable ou non établi sur cette revue. Aucune progression n'est inventée."
                }
            }
            whySession -> {
                val why = report.proposal.sessions.take(2).joinToString(" ") { "${it.name} : ${it.whyFr}" }
                out += "Réponse — " + if (why.isBlank()) "aucune séance n'est proposée dans cette revue." else why
                val goals = report.proposal.goals.take(3).joinToString(", ") { it.code }
                if (goals.isNotBlank()) out += "Raison — objectifs pris en compte : $goals."
                val rules = report.facts.restrictions.take(3).joinToString(", ") { "${it.zone} ${it.rules.joinToString("/")}".trim() }
                out += if (rules.isBlank()) "Raison — aucune contrainte déclarée n'entre dans cette revue."
                else "Raison — contraintes déclarées prises en compte : $rules."
            }
            else -> out += "Réponse — revue du ${report.facts.civilFrom} au ${report.facts.civilUntilExclusive}, ${report.facts.recordedActivities} activité(s) enregistrée(s)."
        }
        report.facts.missing.take(2).forEach { out += "Limite — $it" }
        out += "Limite — une proposition n'est pas une séance réalisée et le programme n'est pas modifié."
        out += "Suivi — les actions de ce tour sont déjà autorisées ; aucune n'écrit sans confirmation à l'écran."
        return out
    }

    private fun effect(intent: UtteranceIntent, modality: UtteranceModality, request: CapabilityRequest?): UtteranceEffect = when {
        modality == UtteranceModality.NEGATION -> UtteranceEffect.INFORMATION
        modality == UtteranceModality.HYPOTHETICAL -> UtteranceEffect.PROPOSAL
        request is CapabilityRequest.History -> UtteranceEffect.INFORMATION
        request is CapabilityRequest.WeekReview -> UtteranceEffect.INFORMATION
        request is CapabilityRequest.Calculate -> UtteranceEffect.CALCULATION
        request is CapabilityRequest.Navigate -> UtteranceEffect.NAVIGATION
        intent == UtteranceIntent.PREPARE -> UtteranceEffect.PREPARE
        else -> UtteranceEffect.INFORMATION
    }
}

enum class UtteranceModality { QUESTION, ORDER, HYPOTHETICAL, NEGATION, CONFIRMATION }
enum class UtteranceIntent { ANALYSE, PROGRAM, HISTORY, PREPARE, UNKNOWN }
enum class UtteranceEffect { INFORMATION, CALCULATION, NAVIGATION, PROPOSAL, PREPARE, CONFIRM }

data class UtteranceReading(
    val modality: UtteranceModality,
    val intent: UtteranceIntent,
    val target: String?,
    val time: String?,
    val effect: UtteranceEffect,
    val request: CapabilityRequest?,
    val missing: String?,
    val note: String?,
)
