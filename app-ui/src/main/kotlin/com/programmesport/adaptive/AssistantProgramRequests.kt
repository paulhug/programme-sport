package com.programmesport.adaptive

import com.programmesport.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

/** Names and exact values identify a proposal only. The programme writer and P4 own all effects. */
internal object AssistantProgramRequests {
    private fun flat(text: String) = AssistantSignals.flatten(text).replace(Regex("[^a-z0-9]+"), " ").trim()
    private fun word(text: String, words: String) = Regex("\\b(?:$words)\\b").containsMatchIn(text)
    private val quoted = Regex("«([^»]*)»|\"([^\"]*)\"")
    private fun refusal(reason: String) = AssistantIntentResolution(null, reason)
    fun candidate(text: String, selected: AssistantContextSelection?): Boolean {
        if (selected?.kind == "goal") return false
        val clean = flat(quoted.replace(text, " "))
        if (word(clean, "cree|creer|prepare|preparer|veux|voudrais|souhaite") && word(clean, "nouveau programme|nouvelle ambition|un programme|une ambition")) return false
        if (selected?.kind != "program" && !word(clean, "programme")) return false
        return word(clean, "renomme|renommer|rebaptise|rebaptiser|reprends|reprendre|reactive|reactiver|relance|relancer|suspends|suspendre") ||
            word(clean, "mets|mettre|passe|passer|fixe|fixer|change|changer|modifie|modifier|prolonge|prolonger|retire|supprime|efface|enleve|decale|reporte|reporter") &&
                word(clean, "pause|description|echeance|date limite|priorite")
    }
    fun identityText(original: String): String {
        val clean = flat(quoted.replace(original, " "))
        val clear = word(clean, "retire|supprime|efface|enleve")
        val payload = if (!clear && (word(clean, "renomme|renommer|rebaptise|rebaptiser") || word(clean, "description")))
            quoted.findAll(original).lastOrNull() else null
        return payload?.let { original.removeRange(it.range) } ?: original
    }
    fun program(text: String, world: AssistantWorld, selected: AssistantContextSelection?, requestedId: String? = null,
        reference: AssistantProgramReferences.Reference? = null): GoalProgram? {
        if (selected?.kind == "program" && world.programs.none { it.id == selected.id }) return null
        if (reference != null) return world.programs.singleOrNull { it.id == reference.id }?.takeIf {
            selected?.kind == "program" && selected.id == reference.id &&
                (requestedId == null || requestedId == reference.id) && AssistantProgramReferences.accepts(reference, text, world.programs)
        }
        val named = world.programs.filter { value ->
            AssistantProgramReferences.mentions(text, value.title) || text.split(Regex("\\s+")).contains(value.id)
        }
        val attached = selected?.takeIf { it.kind == "program" }?.id
        if (attached != null && named.isEmpty() && !AssistantProgramReferences.unqualified(text)) return null
        return (named + world.programs.filter { it.id == attached }).distinctBy { it.id }.singleOrNull()
            ?.takeIf { requestedId == null || it.id == requestedId }
    }
    fun propose(expected: GoalProgram, after: GoalProgram, world: AssistantWorld): AssistantIntentResolution = try {
        val review = AssistantProgramChanges.review(expected, after, world.goals, world.settings.assistantHealthAccess, world.now, world.zone)
        AssistantIntentResolution(AssistantExecutableIntent.ProgramChange(expected, after),
            "Je peux préparer ce changement du programme. Relis ses effets avant de confirmer ; aucun objectif ni séance n’est encore modifié.",
            review.factsFr, when (review.capability) {
                "pause_program" -> "Vérifier la pause du programme"
                "resume_program" -> "Vérifier la reprise du programme"
                else -> "Vérifier les métadonnées du programme"
            })
    } catch (rejected: IllegalArgumentException) {
        val reason = rejected.message ?: "Relis le programme et les valeurs demandées avant de préparer un changement."
        refusal(reason).let { result ->
            if (!reason.contains(AssistantModelPrivacy.BODY_GOAL_MARKER)) result
            else result.copy(facts = listOf(reason), followUps = listOf(AssistantAction(AssistantActions.OPEN_PROGRAM, "Ouvrir la fiche du programme", expected.id)))
        }
    }
    fun resolve(original: String, world: AssistantWorld, selected: AssistantContextSelection?,
        reference: AssistantProgramReferences.Reference? = null): AssistantIntentResolution? {
        if (selected?.kind == "goal") return null // An adopted ambition remains a Goal; it is never its parent by alias.
        val rawCommand = flat(quoted.replace(original, " "))
        if (word(rawCommand, "cree|creer|prepare|preparer|veux|voudrais|souhaite") && word(rawCommand, "nouveau programme|nouvelle ambition|un programme|une ambition")) return null
        val preliminary = program(identityText(original), world, selected, reference = reference)
        val knownNames = listOfNotNull(preliminary?.title, reference?.beforeName, reference?.afterName).distinct()
        val clean = knownNames.fold(rawCommand) { command, name ->
            command.replace(Regex("(?<![a-z0-9])${Regex.escape(flat(name))}(?![a-z0-9])"), " ")
        }.replace(Regex("\\s+"), " ").trim()
        val chosen = selected?.takeIf { it.kind == "program" }?.id?.let { id -> world.programs.singleOrNull { it.id == id } }
        if (selected?.kind != "program" && !word(rawCommand, "programme")) return null
        if (word(clean, "explique|expliquer|pourquoi|comment") || Regex("^(?:est ce|quel|quelle|quels|quelles)\\b").containsMatchIn(clean)) return null
        val pause = word(clean, "pause") && word(clean, "mets|mettre|passe|passer") || word(clean, "suspends|suspendre")
        val resume = word(clean, "reprends|reprendre|reactive|reactiver|relance|relancer")
        val title = word(clean, "renomme|renommer|rebaptise|rebaptiser")
        val description = word(clean, "description") && word(clean, "mets|mettre|fixe|fixer|change|changer|modifie|modifier|retire|supprime|efface|enleve")
        val deadline = word(clean, "echeance|date limite") && word(clean, "mets|mettre|fixe|fixer|change|changer|modifie|modifier|prolonge|prolonger|retire|supprime|efface|enleve|decale|reporter|reporte")
        val priority = word(clean, "priorite") && word(clean, "mets|mettre|fixe|fixer|change|changer|modifie|modifier|retire|supprime|efface|enleve")
        if (listOf(pause, resume, title, description, deadline, priority).none { it }) return null
        if (chosen != null && !world.settings.assistantHealthAccess && AssistantProgramChanges.privateProgram(chosen, world.goals))
            return refusal("${AssistantModelPrivacy.BODY_GOAL_MARKER} l’accès Santé est désactivé ; gère ce programme depuis sa fiche ou choisis ton accord dans les réglages.")
                .copy(facts = listOf("${AssistantModelPrivacy.BODY_GOAL_MARKER} programme conservé sur le téléphone, sans préparation ni appel de modèle."),
                    followUps = listOf(AssistantAction(AssistantActions.OPEN_PROGRAM, "Ouvrir la fiche du programme", chosen.id)))
        if (word(clean, "pas|jamais") || Regex("\\bne\\b.*\\bplus\\b").containsMatchIn(clean))
            return refusal("Cette demande contient une négation. Précise le changement souhaité ; rien n’est préparé.")
        if (listOf(pause, resume, title, description, deadline, priority).count { it } != 1)
            return refusal("Précise un seul changement du programme par proposition, ou demande des actions séparées avec « puis ».")
        val quotes = quoted.findAll(original).toList()
        val clear = word(clean, "retire|supprime|efface|enleve")
        val payload = if ((title || description) && !clear) quotes.lastOrNull() else null
        val identityText = payload?.let { original.removeRange(it.range) } ?: original
        val expected = program(identityText, world, selected, reference = reference) ?: return refusal(
            "Choisis le programme exact avec « + Contexte » ou donne son nom complet. Aucun premier objectif ni autre programme n’est choisi.")
        if (!world.settings.assistantHealthAccess && AssistantProgramChanges.privateProgram(expected, world.goals))
            return propose(expected, expected, world)
        val commandScope = clean.replace(Regex("(?<![a-z0-9])${Regex.escape(flat(expected.title))}(?![a-z0-9])"), " ")
        val delayedStatus = Regex("\\b(?:jusqu|pendant|durant|demain|aujourd hui|a partir|ce soir|ce matin|semaine|mois|midi|minuit|si|quand|lorsque|apres|avant|pour \\d+)\\b").containsMatchIn(commandScope) ||
            Regex("\\b(?:\\d{4} \\d{1,2} \\d{1,2}|\\d{1,2} \\d{1,2} \\d{4}|\\d{1,2}\\s*h(?:eures?)?)\\b").containsMatchIn(commandScope)
        if ((pause || resume) && delayedStatus)
            return refusal("Le statut du programme change à ta confirmation, sans minuterie ni reprise automatique. Précise une pause ou reprise immédiate ; la condition de temps n’est pas ignorée.")
        val after = when {
            pause -> expected.copy(status = GoalProgramStatus.PAUSED)
            resume -> expected.copy(status = GoalProgramStatus.ACTIVE)
            title || description -> {
                if (description && clear) {
                    if (quotes.any { it.groupValues[1].ifEmpty { it.groupValues[2] } != expected.title })
                        return refusal("Choisis entre retirer la description et la remplacer par un texte précis. Aucune valeur citée n’est réinjectée à la place d’un retrait.")
                    expected.copy(description = null)
                } else {
                    if (payload == null || quotes.size > 2 || original.substring(payload.range.last + 1).trim(' ', '.', '!', '?').isNotEmpty())
                        return refusal("Écris le nouveau ${if (title) "nom" else "texte de description"} exactement entre « guillemets ». Rien n’est tronqué ni déduit.")
                    val value = payload.groupValues[1].ifEmpty { payload.groupValues[2] }
                    if (title && (value.isBlank() || value.length > 120) || description && value.length > 2000)
                        return refusal("Le nom doit contenir de 1 à 120 caractères et la description au plus 2 000. Précise une valeur complète ; rien n’est tronqué.")
                    if (title) expected.copy(title = value) else expected.copy(description = value.takeIf { it.isNotEmpty() })
                }
            }
            deadline -> {
                if (Regex("\\b\\d{1,2}\\s*h(?:eures?)?(?:\\s*\\d{1,2})?\\b|\\b\\d{1,2}:\\d{2}\\b", RegexOption.IGNORE_CASE).containsMatchIn(original))
                    return refusal("L’échéance du programme est choisie comme date civile. Précise la date seule ; l’heure citée n’est pas ignorée ni transformée en horaire de séance.")
                if (clear) {
                    if (Regex("\\d{1,4}[-/]\\d{1,2}").containsMatchIn(original))
                        return refusal("Choisis entre retirer l’échéance et fixer une date précise ; aucune valeur n’est choisie à ta place.")
                    expected.copy(defaultDeadline = null)
                } else {
                    val dates = Regex("\\b\\d{4}-\\d{2}-\\d{2}\\b|\\b\\d{1,2}/\\d{1,2}/\\d{4}\\b").findAll(original).toList()
                    val match = dates.singleOrNull() ?: return refusal("Indique une seule date complète pour l’échéance du programme. Aucune date n’est déduite.")
                    val token = match.value
                    val tail = flat(original.substring(match.range.last + 1))
                    val sourceName = flat(expected.title)
                    if (tail.isNotBlank() && tail !in setOf("pour $sourceName", "pour le programme $sourceName", "pour programme $sourceName"))
                        return refusal("Cette échéance contient une condition supplémentaire. Précise la date civile seule ; aucun horaire, évènement ou effet supplémentaire n’est déduit.")
                    val day = runCatching { if ('/' in token) LocalDate.parse(token, DateTimeFormatter.ofPattern("d/M/uuuu", Locale.FRENCH).withResolverStyle(ResolverStyle.STRICT)) else LocalDate.parse(token) }.getOrNull()
                        ?: return refusal("Cette date n’existe pas ; vérifie l’échéance demandée.")
                    expected.copy(defaultDeadline = day.atStartOfDay(world.zone).toInstant().toEpochMilli())
                }
            }
            priority -> {
                if (clear) {
                    if (Regex("(?:\\ba\\b|à|=)\\s*[-+]?\\d", RegexOption.IGNORE_CASE).containsMatchIn(original))
                        return refusal("Choisis entre retirer la priorité et fixer une valeur précise. Rien n’est déduit de cette demande contradictoire.")
                    expected.copy(defaultPriority = null)
                } else {
                    val number = Regex("(?:\\ba\\b|à|=)\\s*(\\d+(?:[.,]\\d+)?)\\s*[.!? ]*$", RegexOption.IGNORE_CASE).find(original)
                        ?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
                        ?: return refusal("Indique la priorité par défaut explicite entre 0,5 et 1,5, ou demande de la retirer. Je ne déduis pas de valeur d’un adjectif.")
                    expected.copy(defaultPriority = number)
                }
            }
            else -> return null
        }
        return propose(expected, after, world)
    }
}
