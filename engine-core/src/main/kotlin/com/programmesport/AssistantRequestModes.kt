package com.programmesport

/** Modality of each user clause; quoted names/values are data, never commands or conditions. */
object AssistantRequestModes {
    enum class Kind { INSTRUCTION, QUESTION, NEGATED, CONDITIONAL, CORRECTION }
    data class Clause(val text: String, val kind: Kind)
    private const val verbs = "annule|annuler|remplace|remplacer|decale|decaler|prolonge|prolonger|pause|affiche|afficher|montre|montrer|allege|alleger|relance|relancer|rebaptise|rebaptiser|fixe|fixer|enleve|enlever|efface|effacer|mets|mettez|mettre|passe|passer|place|placer|suspends|suspendre|suspendez|stoppe|stopper|arrete|arreter|prepare|preparer|cree|creer|modifie|modifier|change|changer|ajuste|ajuster|deplace|deplacer|reporte|reporter|renomme|renommer|reprends|reprendre|reactive|reactiver|retire|retirer|supprime|supprimer|enregistre|enregistrer|raccourcis|raccourcir|reduis|reduire|ecourte|ecourter|adopte|adopter|planifie|planifier|ouvre|ouvrir|exporte|exporter|sauvegarde|sauvegarder|autorise|autoriser|active|activer|termine|terminer|prevois|prevoir|prends|prendre"
    private const val imperative = "annule|remplace|decale|prolonge|pause|affiche|montre|allege|relance|rebaptise|fixe|enleve|efface|mets|mettez|passe|place|suspends|suspendez|stoppe|arrete|prepare|cree|modifie|change|ajuste|deplace|reporte|renomme|reprends|reactive|retire|supprime|enregistre|raccourcis|reduis|ecourte|adopte|planifie|ouvre|exporte|sauvegarde|autorise|active|termine|prevois|prends"
    private val quotes = Regex("«[^»]*»|\"[^\"]*\"")
    // Match French spelling in the ORIGINAL string: ranges still address the untouched source,
    // including quoted names and decomposed keyboard accents. Flattening would destroy these offsets.
    private fun sourceSpelling(words: String) = words.map { char ->
        val letter = when (char) {
            'a' -> "[aàâä]"; 'e' -> "[eéèêë]"; 'i' -> "[iîï]"; 'o' -> "[oôö]"; 'u' -> "[uùûü]"
            else -> char.toString()
        }
        if (char in 'a'..'z') letter + "\\p{M}*" else letter
    }.joinToString("")
    private val split = Regex("\\s*(?:;|\\n|\\bpuis\\b|\\bensuite\\b|\\bet puis\\b|(?:\\bet\\b|,\\s*(?:mais\\s+)?)\\s+(?=(?:(?:non|plutot|finalement|independamment|separement)\\s*,?\\s*)?(?:ne\\s+|n['’])?(?:${sourceSpelling(imperative)})\\b))\\s*", RegexOption.IGNORE_CASE)
    fun commandText(text: String): String = AssistantSignals.flatten(quotes.replace(text, " "))
    fun startsExplicitInstruction(text: String) = Regex("^(?:(?:non|plutot|finalement|mais|independamment|separement)\\s*,?\\s*)*(?:$imperative|je veux|je voudrais|je souhaite|j aimerais|peux tu|pourrais tu|tu peux|est ce que tu peux)\\b").containsMatchIn(commandText(text))
    fun kind(text: String): Kind {
        val clean = commandText(text).trim().replace(Regex("\\bsi possible\\b"), " ").replace(Regex("\\s+"), " ").trim()
        if (Regex("\\b(?:seulement si|uniquement si|a condition que|a moins que|au cas ou|si|lorsque|quand)\\b").containsMatchIn(clean)) return Kind.CONDITIONAL
        if (Regex("^(?:explique|expliquer|comment|pourquoi|quand|ou |quel|quelle|quels|quelles|faut il|dois je|devrais je|puis je)\\b|\\bexplique(?: moi)? comment\\b").containsMatchIn(clean)) return Kind.QUESTION
        if (Regex("\\b(?:veux|voudrais|souhaite|prefere)\\s+(?:pas|jamais)\\b|\\b(?:ne|n)\\s+(?:veux|voudrais|souhaite|prefere)\\s+plus\\b").containsMatchIn(clean)) return Kind.NEGATED
        val refusal = Regex("\\b(?:ne|n)\\s+(?:(?:me|nous|le|la|les)\\s+)?(?:$verbs)\\b[^;.!?]{0,160}\\b(?:pas|plus|jamais)\\b|\\b(?:ne|n)\\s+(?:veux|voudrais|souhaite|prefere|compte|vais|dois|peux)\\b[^;.!?]{0,60}\\b(?:pas|plus|jamais)\\b[^;.!?]{0,160}\\b(?:$verbs)\\b|\\b(?:$verbs)\\s+(?:(?:moi|nous|le|la|les)\\s+)?(?:pas|jamais)\\b|^(?:pas de|pas d|aucun|aucune|sans (?:$verbs))\\b")
        if (refusal.containsMatchIn(clean)) return Kind.NEGATED
        if (Regex("^(?:non|plutot|finalement|seulement|garde|corrige|mais)\\b").containsMatchIn(clean) && !startsExplicitInstruction(text)) return Kind.CORRECTION
        return Kind.INSTRUCTION
    }
    fun clauses(text: String): List<Clause> {
        val spans = quotes.findAll(text).map { it.range }.toList()
        val separators = split.findAll(text).filter { hit -> spans.none { hit.range.first in it } }.toList()
        val fragments = mutableListOf<Pair<String, String>>()
        var start = 0; var preceding = ""
        separators.forEach { hit -> fragments += text.substring(start, hit.range.first).trim() to preceding; preceding = hit.value; start = hit.range.last + 1 }
        fragments += text.substring(start).trim() to preceding
        // A leading complement before a comma (« À partir de cette séance, prépare… ») frames the next action;
        // a prepositional opening without its own verb is never a separate action.
        if (fragments.size >= 2) {
            val (fragment, before) = fragments[0]
            val (next, separator) = fragments[1]
            val clean = commandText(fragment).trim()
            if (separator.trimStart().startsWith(",") && !startsExplicitInstruction(fragment) &&
                Regex("^(?:a partir d|apres|avant|pour|depuis|dans|sur la base d|selon|vu|compte tenu d)").containsMatchIn(clean) &&
                !Regex("\\b(?:$verbs|$imperative)\\b").containsMatchIn(clean)) {
                fragments[0] = "$fragment${separator.trimEnd()} $next".trim() to before
                fragments.removeAt(1)
            }
        }
        var conditional = false; var leadingCondition = false; var question = false
        return fragments.filter { it.first.isNotEmpty() }.map { (clause, separator) ->
            val clean = commandText(clause).trim()
            val independent = Regex("^(?:independamment|separement|dans tous les cas|quoi qu il arrive)\\b").containsMatchIn(clean)
            if (independent || ';' in separator && !leadingCondition) conditional = false
            if (independent) leadingCondition = false
            val own = kind(clause)
            val mode = when {
                conditional && !independent -> Kind.CONDITIONAL
                question && !startsExplicitInstruction(clause) -> Kind.QUESTION
                else -> own
            }
            if (mode == Kind.CONDITIONAL) {
                conditional = true
                if (Regex("^(?:si|quand|lorsque)\\b").containsMatchIn(clean)) leadingCondition = true
            }
            question = mode == Kind.QUESTION
            Clause(clause, mode)
        }
    }
    fun instructions(text: String): String? = clauses(text).filter { it.kind == Kind.INSTRUCTION }.map { it.text }.takeIf { it.isNotEmpty() }?.joinToString(" ; ")
    fun readOnly(plan: AssistantTurnPlan): AssistantTurnPlan = plan.copy(
        proposal = plan.proposal.copy(intents = emptyList()), capability = plan.capability?.takeIf {result->
            CapabilityCatalog.contracts.any {it.id==result.capability && it.effect in setOf(CapabilityEffect.READ,CapabilityEffect.CALCULATE)}
        }, accepted = null, navigation = null,
        actions = plan.actions.filter { it.kind == AssistantActions.ASK || it.kind == AssistantActions.CONFIGURE ||
            it.kind.startsWith("open_") && it.kind != AssistantActions.OPEN_AMBITION })
}
