package com.programmesport

/**
 * Lecture d'une demande en français courant : normalisation, intention, cible, temps, modalité.
 * Aucune liste de phrases figées. Aucune écriture. Un identifiant n'est repris que s'il est
 * déjà dans le contexte sélectionné ou s'il est l'unique objet du journal qui correspond.
 */
object ConversationUnderstanding {
    fun answer(text: String, world: AssistantWorld, previous: List<AssistantTurn>): AssistantTurnPlan? {
        val reading = read(text, previous)
        val flatText = AssistantSignals.flatten(text)
        if (reading.intent == UtteranceIntent.UNKNOWN && reading.modality == UtteranceModality.QUESTION &&
            reading.request == null && reading.missing == null && !asksEvidence(flatText)
        ) return null
        val proposal = AssistantProposal(text, emptyList(), emptyList())
        fun said(
            facts: List<String>,
            fallback: String,
            capability: CapabilityResult? = null,
            actions: List<AssistantAction> = emptyList(),
            topic: AssistantTopic = AssistantTopic.ANALYSIS,
        ) = AssistantTurnPlan(topic, proposal, facts, actions, fallback, capability = capability)
        when (reading.modality) {
            UtteranceModality.NEGATION -> return said(
                listOf("Modalité — négation. Aucune modification n'est préparée."),
                "Rien n'est modifié.",
            )
            UtteranceModality.HYPOTHETICAL -> return said(
                listOf(
                    "Modalité — hypothèse. Ce n'est pas une mutation. Cible ${reading.target ?: "non précisée"}, temps ${reading.time ?: "non précisé"}.",
                    "Limite — une hypothèse ne déplace, n'annule ni n'écrit rien.",
                    "Suivi — pour un déplacement réel, nommez l'activité prévue et le jour, puis validez à l'écran.",
                ),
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
        // « Montre les preuves de cette conclusion » : reprend les faits du tour précédent, sans nouvelle écriture.
        if (asksEvidence(AssistantSignals.flatten(text))) {
            val last = previous.lastOrNull()
            val basis = last?.engineFacts.orEmpty()
                .filterNot { it.startsWith("Consigne") || it.startsWith("Pertinence") || it.startsWith("Boutons") }
            if (last == null || basis.isEmpty()) {
                return said(
                    listOf(
                        "Manque — aucune conclusion précédente à sourcer dans cette conversation.",
                        "Limite — aucun identifiant n'est inventé ; aucune preuve n'est fabriquée.",
                    ),
                    "Je n'ai pas de conclusion précédente à sourcer. Posez d'abord la question d'analyse.",
                    topic = AssistantTopic.WHY,
                )
            }
            val facts = mutableListOf("Réponse — preuves du tour précédent, reprises telles quelles.")
            facts += basis.take(8).map { if (it.startsWith("Preuve —") || it.startsWith("Base de la réponse précédente —")) it else "Preuve — $it" }
            facts += "Limite — ces preuves viennent du moteur ou du journal déjà consulté ; rien n'est ajouté."
            facts += "Suivi — les actions déjà proposées restent disponibles ; aucune n'écrit sans confirmation."
            return said(facts, "Voici les preuves déjà utilisées : " + basis.take(3).joinToString(" ") { it.substringAfter("— ").take(80) },
                actions = last.actions.take(3), topic = AssistantTopic.WHY)
        }
        reading.missing?.let { return said(listOf("Manque — $it"), it) }
        val request = reading.request ?: return null
        val result = CapabilityCatalog.execute(request, CapabilityContext(world, CapabilityCaller.COPILOT, text, previous))
        val note = reading.note?.let { listOf(it) }.orEmpty()
        val sourced = sourced(AssistantSignals.flatten(text), reading.target, reading.time, result)
        val followUp = followUpActions(request, result)
        return result.plan(text).let {
            it.copy(
                facts = note + sourced + it.facts,
                fallback = reading.note ?: intelligibleFallback(sourced, it.fallback),
                actions = (followUp + it.actions).distinctBy { a -> a.kind to a.label to a.target },
            )
        }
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
        Regex("\\bne change rien\\b|\\blaisse (?:comme c est|tomber|en l etat)\\b|\\bfinalement ne\\b|\\bn annule pas\\b").containsMatchIn(flat) ||
            (Regex("\\bne\\b.*\\b(change|modifie|deplace|annule|prepare)\\b.*\\bpas\\b|\\bne\\b.*\\bpas\\b.*\\b(change|modifie|deplace|annule|prepare)\\b").containsMatchIn(flat) &&
                !Regex("\\bpourquoi\\b|\\bcomment\\b|\\best ce que\\b").containsMatchIn(flat)) -> UtteranceModality.NEGATION
        Regex("\\bet si\\b|\\bsi je (?:la |le )?(?:deplac|fais|met|pass)").containsMatchIn(flat) -> UtteranceModality.HYPOTHETICAL
        Regex("^(?:oui|ok|d accord|valide|je confirme|c est bon)\\.?$").containsMatchIn(flat) -> UtteranceModality.CONFIRMATION
        Regex("\\?|\\b(comment|pourquoi|quand|quelle|quel|est ce que|montre|retrouve)\\b").containsMatchIn(flat) -> UtteranceModality.QUESTION
        else -> UtteranceModality.ORDER
    }

    private fun anaphoric(flat: String) =
        Regex(
            "\\b(celle la|celle|la precedente|ses exercices|et si|et sur|pourquoi celle|compare avec|" +
                "cette conclusion|ces preuves|les preuves|sur quoi|cette seance|la deplacer|la faire)\\b",
        ).containsMatchIn(flat)

    private fun asksEvidence(flat: String) =
        Regex("\\b(preuves?|sur quoi (?:tu |vous )?(?:te |vous )?bases|bases? (?:tu|vous) (?:ca|cela|cette conclusion)|montre (?:moi )?(?:les |ces )?preuves)\\b")
            .containsMatchIn(flat) ||
            Regex("\\b(cette conclusion|justifie (?:ca|cela|cette conclusion))\\b").containsMatchIn(flat)

    private fun target(flat: String): String? = when {
        Regex("\\brecords?\\b").containsMatchIn(flat) -> "records"
        Regex("\\btests?\\b").containsMatchIn(flat) -> "test"
        Regex("\\bsquat\\b").containsMatchIn(flat) -> "squat"
        Regex("\\bdisponibilites?\\b").containsMatchIn(flat) -> "availability"
        Regex("\\bobjectifs?\\b").containsMatchIn(flat) -> "goals"
        Regex("\\bprogrammes?\\b").containsMatchIn(flat) -> "programs"
        Regex("\\bexercices?\\b").containsMatchIn(flat) -> "exercises"
        Regex("\\bjambes\\b").containsMatchIn(flat) -> "legs"
        Regex("\\b(performances?|perfs?|stagnation)\\b").containsMatchIn(flat) -> "performance"
        Regex("\\b(trajectoires?|hypotheses? de planning)\\b").containsMatchIn(flat) -> "trajectory"
        Regex("\\b(coach|planning)\\b").containsMatchIn(flat) -> "coach"
        Regex("\\b(course|courir|endurance|sorties?)\\b").containsMatchIn(flat) -> "run"
        Regex("\\bseances?\\b").containsMatchIn(flat) -> "session"
        Regex("\\bsemaine\\b").containsMatchIn(flat) -> "week"
        else -> null
    }

    private fun time(flat: String): String? = when {
        Regex("\\bsemaine prochaine\\b|\\bsemaine suivante\\b").containsMatchIn(flat) -> "next_week"
        Regex("\\bsemaine derniere\\b|\\bsemaine precedente\\b").containsMatchIn(flat) -> "last_week"
        Regex("\\bcette semaine\\b").containsMatchIn(flat) -> "this_week"
        Regex("\\btrois derniers mois\\b|\\b3 derniers mois\\b").containsMatchIn(flat) -> "three_months"
        Regex("\\bderniers jours\\b").containsMatchIn(flat) -> "recent_days"
        Regex("\\bdemain\\b").containsMatchIn(flat) -> "tomorrow"
        Regex("\\bjeudi\\b").containsMatchIn(flat) -> "thursday"
        Regex("\\bmercredi\\b").containsMatchIn(flat) -> "wednesday"
        Regex("\\bprecedente\\b|\\bdernier\\b|\\bderniere\\b").containsMatchIn(flat) -> "previous"
        else -> null
    }

    private fun intent(flat: String): UtteranceIntent = when {
        Regex("\\b(pause|annule|modifie|moins de temps|prefere|autre possibilite|moins charge)\\b").containsMatchIn(flat) -> UtteranceIntent.PREPARE
        Regex("\\b(retrouve|dernier test|records?)\\b").containsMatchIn(flat) -> UtteranceIntent.HISTORY
        Regex("\\b(prepare|moins de temps|prefere|autre possibilite|moins charge)\\b").containsMatchIn(flat) -> UtteranceIntent.PROGRAM
        Regex("\\b(ouvre|ouvrir|affiche|afficher|montre (?:moi )?(?:le |la )?(?:coach|planning))\\b").containsMatchIn(flat) -> UtteranceIntent.UNKNOWN
        Regex(
            "\\b(passee|passe|progresse|stagne|stagnation|pourquoi|travaille|compatibles|difference|revue|bilan|preuves|performances?|compare|comparer)\\b",
        ).containsMatchIn(flat) -> UtteranceIntent.ANALYSE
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
        if (asksEvidence(flat)) return Triple(null, null, null)
        // Navigation vers une source réelle du catalogue.
        // Le calcul d'allure reste au planificateur (PaceQuestions) : ne pas le détourner ici.
        if (Regex("\\b(ouvre|ouvrir|affiche|afficher|montre)\\b").containsMatchIn(flat) && target == "coach")
            return Triple(CapabilityRequest.Navigate("coach"), null, "Navigation vers le coach. Aucune écriture.")
        if (Regex("\\b(ouvre|ouvrir|affiche|afficher)\\b").containsMatchIn(flat) && Regex("\\bplanning\\b").containsMatchIn(flat))
            return Triple(CapabilityRequest.Navigate("planning"), null, "Navigation vers le planning. Aucune écriture.")
        if (target == "programs" && Regex("\\b(montre|liste|quels?|mes)\\b").containsMatchIn(flat))
            return Triple(CapabilityRequest.Programs, null, null)
        if (target == "goals" && Regex("\\b(montre|liste|quels?)\\b").containsMatchIn(flat) && !Regex("\\bcompatibles\\b").containsMatchIn(flat))
            return Triple(CapabilityRequest.Goals, null, null)
        if (Regex("\\bmoins de temps\\b").containsMatchIn(flat))
            return Triple(null, "Le nombre de minutes du ${time ?: "jour"} manque. Rien n'est écrit.", null)
        if (Regex("\\bprefere\\b").containsMatchIn(flat))
            return Triple(null, "Changer la priorité demande une modification explicite de l'objectif. Rien n'est écrit.", null)
        if (Regex("\\bautre possibilite\\b").containsMatchIn(flat) || target == "trajectory")
            return Triple(
                null,
                "La comparaison P6 attend deux trajectoires nommées, sur demande. Aucune n'est adoptée. Le simulateur n'écrit rien.",
                null,
            )
        if (Regex("\\bdisponibilites\\b").containsMatchIn(flat))
            return Triple(null, "La saisie des disponibilités s'ouvre à part. Rien n'est écrit ici.", null)
        if (Regex("\\bannule\\b").containsMatchIn(flat))
            return Triple(null, "L'annulation exige une seule activité prévue identifiée. Rien n'est annulé.", null)
        if (Regex("\\bpause\\b").containsMatchIn(flat) && Regex("\\bobjectif\\b").containsMatchIn(flat))
            return Triple(null, "Précisez l'objectif à mettre en pause. Aucun identifiant n'est deviné.", null)
        // Ouverture d'exercices seulement : ne pas masquer INTEGRATE.
        if (Regex("\\bexercices\\b").containsMatchIn(flat) &&
            Regex("\\b(montre|ouvrir?|affiche|ses)\\b").containsMatchIn(flat))
            return Triple(null, "Il manque l'identifiant de la séance. Rien n'est ouvert.", null)
        if (Regex("\\bcompare\\b").containsMatchIn(flat) && !JournalLookup.namesPeriod(flat)) {
            if (target == null)
                return Triple(null, "La cible de la comparaison n'est pas unique. Précisez l'objet. Aucun identifiant n'est deviné.", null)
            return Triple(CapabilityRequest.History(flat), null, "Comparaison en lecture. Aucune séance n'est modifiée.")
        }
        if (anaphoric && target == null)
            return Triple(null, "La cible n'est pas unique. Précisez l'objet. Aucun identifiant n'est deviné.", null)
        if (target == "records" || intent == UtteranceIntent.HISTORY || time == "three_months" || time == "recent_days")
            return Triple(CapabilityRequest.History(flat), null, null)
        val weekWork = (target == "week" || time == "this_week") &&
            Regex("\\b(travaille|fait|pratique|volume|charge)\\b").containsMatchIn(flat)
        val stagnation = target == "performance" ||
            Regex("\\b(stagne|stagnation|je ne progresse plus|n avance plus)\\b").containsMatchIn(flat)
        val whySession = (target == "run" || target == "session") &&
            Regex("\\bpourquoi\\b").containsMatchIn(flat) &&
            Regex("\\bseance\\b|\\bpourquoi celle\\b|\\bcette seance\\b").containsMatchIn(flat)
        val weekQuestion = target == "week" && Regex("\\b(passee|comment|revue|bilan|difference|prepare|travaille|charge)\\b").containsMatchIn(flat)
        val runQuestion = target == "run" && (
            Regex("\\bje progresse\\b|\\bprogresse en\\b").containsMatchIn(flat) || whySession
            )
        val sessionQuestion = target == "session" && whySession
        val goalsQuestion = target == "goals" && Regex("\\bcompatibles\\b").containsMatchIn(flat)
        val legsQuestion = target == "legs" && Regex("\\bpourquoi\\b").containsMatchIn(flat)
        val lightWeek = Regex("\\bprepare\\b").containsMatchIn(flat) && target == "week" &&
            Regex("\\bmoins charge|allegee|plus legere|legeres?\\b").containsMatchIn(flat)
        if (weekQuestion || runQuestion || sessionQuestion || goalsQuestion || legsQuestion || weekWork || stagnation || lightWeek)
            return Triple(
                CapabilityRequest.WeekReview,
                null,
                when {
                    lightWeek || (Regex("\\bprepare\\b").containsMatchIn(flat) && target == "week") ->
                        "La revue est lue. Une semaine moins chargée reste une proposition : l'adoption est la confirmation « Prépare ma semaine proposée ». Rien n'est écrit."
                    stagnation ->
                        "Lecture de la revue et de la mémoire analytique. Aucune cause inventée ; aucune écriture."
                    else -> null
                },
            )
        if (Regex("\\bprepare\\b").containsMatchIn(flat) && target == "week")
            return Triple(
                CapabilityRequest.WeekReview,
                null,
                "La revue est lue. L'adoption reste la confirmation « Prépare ma semaine proposée ». Rien n'est écrit.",
            )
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
    private fun sourced(flat: String, target: String?, time: String?, result: CapabilityResult): List<String> {
        when (val value = result.value) {
            is CapabilityValue.History -> {
                val out = mutableListOf<String>()
                out += "Réponse — lecture d'historique bornée."
                value.summaries.entries.take(3).forEach { (key, summary) ->
                    out += "Fait — $key : ${summary.lines().firstOrNull()?.take(160) ?: summary.take(160)}"
                }
                if (value.summaries.isEmpty()) out += "Limite — aucun résumé disponible pour cette requête."
                out += "Limite — comparaison ou record en lecture seule ; le programme n'est pas modifié."
                result.provenance?.let { out += "Preuve — ${it.engine} · ${it.entities.take(4).joinToString()}" }
                out += "Suivi — ouvrir une activité citée reste une navigation, pas une écriture."
                return out
            }
            is CapabilityValue.Calculation -> {
                return listOf(
                    "Réponse — ${value.answer.sentence}",
                    "Fait — calcul local PaceQuestions, sans estimation.",
                    "Limite — ce n'est pas une prescription d'entraînement.",
                    "Suivi — aucun enregistrement n'est proposé pour un simple calcul.",
                )
            }
            is CapabilityValue.Programs -> {
                return listOf(
                    "Réponse — ${value.rows.size} programme(s) lus dans l'instantané.",
                    "Limite — lecture seule ; aucun programme n'est modifié.",
                )
            }
            is CapabilityValue.Goals -> {
                return listOf(
                    "Réponse — ${value.rows.size} objectif(s) lus dans l'instantané.",
                    "Limite — lecture seule ; aucun objectif n'est modifié.",
                )
            }
            is CapabilityValue.Destination -> {
                return listOf(
                    "Réponse — destination ${value.navigation.kind} disponible.",
                    "Limite — ce n'est pas un reçu d'ouverture ni une écriture.",
                )
            }
            else -> Unit
        }
        val report = (result.value as? CapabilityValue.WeekReview)?.report ?: return emptyList()
        val out = mutableListOf<String>()
        val whySession = (target == "run" || target == "session") && Regex("\\bpourquoi\\b").containsMatchIn(flat) &&
            Regex("\\bseance\\b|\\bpourquoi celle\\b|\\bcette seance\\b").containsMatchIn(flat)
        val stagnation = target == "performance" ||
            Regex("\\b(stagne|stagnation|je ne progresse plus)\\b").containsMatchIn(flat)
        val weekWork = (target == "week" || time == "this_week") &&
            Regex("\\b(travaille|fait|pratique|volume)\\b").containsMatchIn(flat)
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
            stagnation -> {
                val stagnating = report.learned.filter {
                    it.kind == LearnedKind.REPEATED_TREND || it.kind == LearnedKind.INSUFFICIENT || it.kind == LearnedKind.HYPOTHESIS
                }
                val proved = report.learned.filter { it.kind == LearnedKind.PROVED_PROGRESSION }
                out += when {
                    stagnating.isNotEmpty() -> "Constat — " + stagnating.take(2).joinToString(" ") { it.proseFr }
                    proved.isNotEmpty() -> "Constat — pas de stagnation mesurée ici : " + proved.take(2).joinToString(" ") { it.proseFr }
                    else -> "Constat — la revue ne tranche pas une stagnation. Aucune cause n'est inventée."
                }
                out += "Raison — mémoire analytique P8 / revue hebdomadaire, sans diagnostic médical."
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
            weekWork -> {
                out += "Réponse — travail de la période ${report.facts.civilFrom} → ${report.facts.civilUntilExclusive} : " +
                    "${report.facts.recordedActivities} activité(s) enregistrée(s)."
                report.learned.filter { it.kind == LearnedKind.NEW_FACT || it.kind == LearnedKind.PRACTICE_CHANGE }
                    .take(2).forEach { out += "Fait — ${it.proseFr}" }
            }
            else -> out += "Réponse — revue du ${report.facts.civilFrom} au ${report.facts.civilUntilExclusive}, ${report.facts.recordedActivities} activité(s) enregistrée(s)."
        }
        report.facts.missing.take(2).forEach { out += "Limite — $it" }
        out += "Limite — une proposition n'est pas une séance réalisée et le programme n'est pas modifié."
        result.provenance?.let { out += "Preuve — ${it.engine} · instantané ${it.observedAt}" }
        out += "Suivi — les actions de ce tour sont déjà autorisées ; aucune n'écrit sans confirmation à l'écran."
        return out
    }

    private fun followUpActions(request: CapabilityRequest, result: CapabilityResult): List<AssistantAction> = when {
        request is CapabilityRequest.WeekReview && result.succeeded ->
            listOf(AssistantActions.ask("Voir les preuves de cette revue", "Montre les preuves de cette conclusion"))
        request is CapabilityRequest.History && result.succeeded ->
            listOf(AssistantActions.openCoach("Voir le coach"))
        else -> emptyList()
    }

    private fun intelligibleFallback(sourced: List<String>, engine: String): String {
        val direct = sourced.firstOrNull { it.startsWith("Réponse —") || it.startsWith("Constat —") }?.substringAfter("— ")?.trim()
        return direct?.takeIf { it.isNotBlank() } ?: engine
    }

    private fun effect(intent: UtteranceIntent, modality: UtteranceModality, request: CapabilityRequest?): UtteranceEffect = when {
        modality == UtteranceModality.NEGATION -> UtteranceEffect.INFORMATION
        modality == UtteranceModality.HYPOTHETICAL -> UtteranceEffect.PROPOSAL
        request is CapabilityRequest.History -> UtteranceEffect.INFORMATION
        request is CapabilityRequest.WeekReview -> UtteranceEffect.INFORMATION
        request is CapabilityRequest.Calculate -> UtteranceEffect.CALCULATION
        request is CapabilityRequest.Navigate -> UtteranceEffect.NAVIGATION
        request is CapabilityRequest.Programs || request is CapabilityRequest.Goals -> UtteranceEffect.INFORMATION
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
