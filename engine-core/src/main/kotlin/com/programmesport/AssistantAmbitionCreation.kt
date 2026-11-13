package com.programmesport

import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.programme.ProgramSheet
import java.time.Instant

/** One document can contain several typed goals. It is not a batch of journal commands. */
object AssistantAmbitionCreation {
    data class Request(val rawPhrase: String, val sheet: ProgramSheet.Sheet, val existing: List<Goal>,
        val allowed: Boolean, val refusal: String?) {
        override fun toString() = "AssistantAmbitionCreation.Request(REDACTED)"
    }
    fun read(text: String, world: AssistantWorld, selected: AssistantContextSelection? = null): Request? {
        if (text.isBlank() || text.length > 4000 || AssistantHealthRequests.safetyQuestion(text) ||
            AssistantRequestModes.kind(text) != AssistantRequestModes.Kind.INSTRUCTION) return null
        val flat = AssistantSignals.flatten(text)
        if (!Regex("\\b(?:programme|ambition)\\b").containsMatchIn(flat)) return null
        val explicitNew = Regex("\\b(?:un (?:nouveau )?programme|une (?:nouvelle )?ambition|nouveau programme|nouvelle ambition)\\b").containsMatchIn(flat)
        val request = Regex("\\b(?:cree|creer|construis|construire|prepare|preparer|veux|voudrais|souhaite|aimerais)\\b").containsMatchIn(flat)
        val possessive = Regex("\\b(?:mon (?:programme|ambition)|ma seule ambition)\\b").containsMatchIn(flat)
        if (!request && !Regex("^(?:mon programme|mon ambition|ma seule ambition)\\s*:").containsMatchIn(flat)) return null
        if (!explicitNew && Regex("\\b(?:modifie|modifier|ajuste|ajuster|corrige|corriger|remplace|remplacer)\\b").containsMatchIn(flat)) return null
        val sheet = ProgramSheet.parse(text, Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate(), world.pack.exercises)
        if (sheet.goals.size < 2) return null
        // Preserve real separators before flatten(), which deliberately removes semicolons.
        val independent = text.split(Regex("(?:;|\\n|\\bet puis\\b|\\bpuis\\b|\\bensuite\\b|\\bet\\b)", RegexOption.IGNORE_CASE)).drop(1)
            .any { clause -> Regex("^(?:deplace|deplacer|reporte|reporter|annule|annuler|sauvegarde|exporte|ouvre|ferme|demarre|arrete|prevois du repos|prends du repos)\\b")
                .containsMatchIn(AssistantSignals.flatten(clause).trim()) }
        if (independent) return Request(text, sheet, emptyList(), false,
            "Cette déclaration contient aussi une commande distincte. Prépare d’abord cette ambition seule, puis demande l’autre action ; aucune commande n’est exécutée ni oubliée.")
        val understanding = AmbitionUnderstanding.understand(text)
        if (!explicitNew && possessive && selected?.kind == "goal" && world.goals.none { it.id == selected.id })
            return Request(text, sheet, emptyList(), false,
                "L’ambition choisie n’est plus disponible. Choisis explicitement un autre contexte ; aucune autre ambition ne la remplace.")
        if (!explicitNew && possessive && selected?.kind == "program")
            return Request(text, sheet, emptyList(), false,
                "Le contexte choisi est un programme regroupant des objectifs. Relis cet ensemble ou demande explicitement une nouvelle ambition ; aucun de ses objectifs n’est choisi à sa place.")
        val candidates = if (!explicitNew && possessive) world.goals.filter(AmbitionAdoption::isAmbition) else emptyList()
        val attached = candidates.singleOrNull { selected?.kind == "goal" && selected.id == it.id }
        return Request(text, sheet, attached?.let(::listOf) ?: candidates, understanding.qualification.proceeds, understanding.qualification.reasonFr)
    }
    fun plan(request: Request): AssistantTurnPlan {
        val marker = if (request.sheet.goals.any { it.kind == ProgramSheet.Kind.BODY_WEIGHT } || request.existing.any(AssistantModelPrivacy::goalContainsHealth))
            "${AssistantModelPrivacy.BODY_GOAL_MARKER} déclaration composée relue localement. " else ""
        val facts = listOf(marker + "Un seul programme, ${request.sheet.goals.size} axes lus dans la phrase. La phrase complète reste la source ; une capacité inconnue n’est ni zéro ni un résultat.",
            request.sheet.summaryFr())
        val (actions, answer) = when {
            !request.allowed -> emptyList<AssistantAction>() to (request.refusal ?: "Cette ambition doit être précisée avant sa préparation.")
            request.existing.size == 1 -> listOf(AssistantActions.openGoal(request.existing.single())) to
                "Ton programme reste une seule ambition. Ouvre sa source actuelle pour la relire ; aucune nouvelle ambition ni séance n’est créée."
            request.existing.size > 1 -> request.existing.take(3).map { AssistantAction(AssistantActions.OPEN_GOAL,"Ouvrir ${it.name}",it.id) } to
                "Choisis le programme existant concerné. Ces axes ne deviennent pas plusieurs programmes et aucune copie n’est créée."
            else -> listOf(AssistantActions.openAmbition(request.rawPhrase)) to
                "Je peux transmettre cette phrase complète à Créer comme une seule ambition. Relis ses axes et ses conditions, puis confirme dans l’atelier ; aucune séance n’est créée par ce message."
        }
        return AssistantTurnPlan(AssistantTopic.PLAN_REQUEST, AssistantProposal(request.rawPhrase, emptyList(), emptyList()), facts, actions, answer)
    }
}
