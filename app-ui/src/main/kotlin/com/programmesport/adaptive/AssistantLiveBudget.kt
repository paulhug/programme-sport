package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.json.*

/** A time budget is an intention, never a fabricated finish or a rewrite of completed sets. */
internal object AssistantLiveBudget {
    const val CHOICE_PREFIX = "v11-live-budget-choice:"
    data class Choice(val sessionId: String, val sourceBinding: String, val minutes: Int, val basis: LiveBudgetBasis) {
        val prompt: String get() = when (basis) {
            LiveBudgetBasis.TOTAL -> "Raccourcis la séance en cours à $minutes minutes au total, depuis son début."
            LiveBudgetBasis.REMAINING -> "Raccourcis la séance en cours : il me reste $minutes minutes à partir de maintenant."
        }
    }
    fun binding(session: Session) = AssistantSessionScope.binding(session)

    fun resolve(text: String, world: AssistantWorld, selected: AssistantContextSelection?): AssistantIntentResolution? {
        val open = world.input.sessions.filter { it.finished == null }
        if (open.isEmpty()) return null
        val clean = AssistantSignals.flatten(text)
        if (AssistantHealthRequests.safetyQuestion(text) ||
            Regex("^(?:pourquoi|comment|explique|combien|quel|quelle|est ce)\\b|\\b(?:prochaine|suivante|demain|hier|semaine|programme|ambition|objectif)\\b").containsMatchIn(clean)) return null
        if (Regex("\\b(?:pas|jamais|ajoute|ajouter|prolonge|prolonger)\\b|\\ben plus\\b|\\bde plus\\b|\\b(?:ne|n)\\s+(?:me\\s+)?(?:raccourcis|ecourte|reduis|retire|enleve|veux|souhaite)\\b.*\\bplus\\b").containsMatchIn(clean)) return null
        if (Regex("\\b(?:raccourcis|raccourcir|ecourte|ecourter|reduis|reduire)\\s+(?:(?:le|la|les|mon|ma|mes|ce|cette)\\s+)?(?:repos|serie|charge|pause|transition|echauffement)\\b|\\b(?:min|minutes?)\\s+de\\s+(?:repos|pause)\\b").containsMatchIn(clean)) return null
        if(Regex("\\b(?:retire|enleve)\\b").containsMatchIn(clean) &&
            Regex("\\b(?:exercice|mouvement|etape)\\b").containsMatchIn(clean))return null
        val shortening = Regex("\\b(?:raccourcis|raccourcir|ecourte|ecourter|reduis|reduire|retire|enleve)\\b").containsMatchIn(clean)
        val remaining = Regex("\\b(?:il me reste|il me restent|me restent|je n ai plus que|j ai encore|minutes? restantes?|temps restant|a partir de maintenant|des maintenant|pour la suite|pour finir|pour terminer|avant de partir|je dois partir dans)\\b").containsMatchIn(clean)
        val total = Regex("\\b(?:au total|en tout|duree totale|temps total|depuis (?:son |le )?debut)\\b").containsMatchIn(clean)
        val sessionNamed = Regex("\\b(?:seance|entrainement)\\b").containsMatchIn(clean)
        val attached = selected?.kind == "session"
        if (!(shortening && (sessionNamed || attached) || (remaining || total) && (selected == null || attached))) return null
        if (open.size != 1) return AssistantIntentResolution(null, "Plusieurs séances ouvertes sont présentes. Ouvre la séance à adapter pour vérifier son état exact.")
        val source = open.single()
        if (selected != null && (!attached || selected.id != source.id)) return AssistantIntentResolution(null,
            "Le contexte choisi n’est pas la séance actuellement ouverte. Choisis cette séance avant de préparer une réduction de sa suite.")
        if (Regex("\\b(?:retire|enleve)\\b|\\b(?:raccourcis|raccourcir|ecourte|ecourter|reduis|reduire)\\b.*\\bde\\s+(?:\\d+|(?:zero|un|une|deux|trois|quatre|cinq|six|sept|huit|neuf|dix|onze|douze|treize|quatorze|quinze|seize|vingt|trente|quarante|cinquante|soixante|cent|septante|nonante)(?:[- ]\\p{L}+){0,3})\\s+min(?:utes?)?\\b").containsMatchIn(clean))
            return AssistantIntentResolution(null, "Retirer une durée et fixer un budget sont deux demandes différentes. Indique le temps total souhaité depuis le début, ou le temps qui te reste à partir de maintenant.")
        val minutes = DurationWords.minutes(text)
        val repeated = Regex("(?<!\\p{L})(?:min|minutes?)\\b").findAll(clean).count() > 1 ||
            Regex("(?<!\\p{L})(?:h|heures?)(?=\\s|\\d|[.,!?]|$)").findAll(clean).count() > 1 ||
            Regex("\\b(?:ou|entre|au lieu de|sur les|contre)\\b").containsMatchIn(clean)
        if (minutes == null || !LiveBudgetAdaptation.validMinutes(minutes) || repeated)
            return AssistantIntentResolution(null, "Indique un seul temps disponible explicite, en minutes ou en heures. Précise s’il s’agit de la durée totale de la séance ou du temps qu’il te reste.")
        if (remaining == total) return AssistantIntentResolution(null,
            "Ces $minutes minutes désignent-elles toute la séance depuis son début, ou le temps qu’il te reste à partir de maintenant ? La suite ne sera modifiée qu’après vérification.",
            listOf("Séance ouverte : ${source.plan.name}. Les séries validées et l’étape courante restent conservées."),
            followUps = listOf(choice(source, minutes, LiveBudgetBasis.TOTAL), choice(source, minutes, LiveBudgetBasis.REMAINING)))
        val basis = if (total) LiveBudgetBasis.TOTAL else LiveBudgetBasis.REMAINING
        return AssistantIntentResolution(AssistantExecutableIntent.LiveBudget(source.id, binding(source), minutes, basis),
            if (basis == LiveBudgetBasis.TOTAL) "Je peux vérifier une réduction de la suite pour viser $minutes minutes depuis le début de la séance. Le temps déjà écoulé sera relu ; le calcul peut refuser ce budget."
            else "Tu indiques avoir encore $minutes minutes. Le budget restant commencera seulement à ton clic sur « Démarrer ce budget et calculer » ; le temps de revue sera ensuite déduit. Vérifie la modification proposée avant de confirmer.",
            listOf("Budget déclaré : $minutes minutes ${if (total) "au total, depuis le début" else "restantes ; origine à confirmer explicitement au calcul"}.",
                "Le réalisé, l’étape courante, les préparations et les contraintes de sûreté ne sont pas remplacés par ce budget.",
                "Aucune fin de séance ni activité réalisée n’est créée par cette demande."), "Vérifier la suite écourtée")
    }

    fun matchesChoice(choice: Choice, session: Session?): Boolean = session != null && session.finished == null &&
        session.id == choice.sessionId && binding(session) == choice.sourceBinding

    private fun choice(session: Session, minutes: Int, basis: LiveBudgetBasis): AssistantAction {
        val payload = buildJsonObject {
            put("session", session.id); put("binding", binding(session)); put("minutes", minutes); put("basis", basis.name)
        }
        return AssistantAction(AssistantActions.ASK,
            if (basis == LiveBudgetBasis.TOTAL) "$minutes min au total" else "Encore $minutes min", CHOICE_PREFIX + payload)
    }

    fun decodeChoice(target: String?): Choice? {
        if (target == null || !target.startsWith(CHOICE_PREFIX) || target.length > 900) return null
        return runCatching {
            val json = Json.parseToJsonElement(target.removePrefix(CHOICE_PREFIX)).jsonObject
            require(json.keys == setOf("session", "binding", "minutes", "basis"))
            val session = json.getValue("session").jsonPrimitive.content
            val binding = json.getValue("binding").jsonPrimitive.content
            val minutes = json.getValue("minutes").jsonPrimitive.int
            val basis = LiveBudgetBasis.valueOf(json.getValue("basis").jsonPrimitive.content)
            require(session.length in 1..200 && Regex("[0-9a-f]{64}").matches(binding) && LiveBudgetAdaptation.validMinutes(minutes))
            Choice(session, binding, minutes, basis)
        }.getOrNull()
    }
}
