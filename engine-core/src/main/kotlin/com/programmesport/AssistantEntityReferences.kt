package com.programmesport

/** Identity evidence only. A model-selected ID and a selected screen never override a named conflict. */
object AssistantEntityReferences {
    private fun flat(text:String)=AssistantSignals.flatten(text).replace(Regex("[^a-z0-9]+")," ").trim()
    private val quotes=Regex("«([^»]*)»|\"([^\"]*)\"")
    private fun token(text:String,value:String)=Regex("(?<![\\p{L}\\p{N}_-])${Regex.escape(value)}(?![\\p{L}\\p{N}_-])").containsMatchIn(text)
    private fun namePattern(name:String)=Regex("(?<![a-z0-9])${Regex.escape(flat(name))}(?![a-z0-9])")
    private val reserved=setOf("objectif","ambition","cible","mon objectif","cet objectif","programme","ce programme","mon programme","actuel","principal","premier","autre")

    fun goal(text:String,goals:List<Goal>,selectedId:String?=null,requestedId:String?=null):Goal? =
        select(text,goals,selectedId,requestedId,{it.id},{it.name},setOf("objectif","ambition","cible"),
            {it.metric=="free" || it.heldPath!=null})
    fun program(text:String,programs:List<GoalProgram>,selectedId:String?=null,requestedId:String?=null):GoalProgram? =
        select(text,programs,selectedId,requestedId,{it.id},{it.title},setOf("programme"),{false})
    private fun <T> select(text:String,goals:List<T>,selectedId:String?,requestedId:String?,
        id:(T)->String,name:(T)->String,nouns:Set<String>,nestedTarget:(T)->Boolean):T? {
        val attached=selectedId?.let {selected->goals.singleOrNull {id(it)==selected} ?: return null}
        val clean=flat(text)
        val evidenced=goals.filter {goal->
            val key=flat(name(goal))
            token(text,id(goal))||if("programme" in nouns) AssistantProgramReferences.mentions(text,name(goal))
                else key.length>=3 && (if(key in reserved)
                    quotes.findAll(text).any {flat(it.groupValues[1].ifEmpty {it.groupValues[2] })==key}
                    else namePattern(name(goal)).containsMatchIn(clean))
        }
        val named=evidenced.filter {value->
            token(text,id(value)) || namePattern(name(value)).findAll(clean).any {hit->
                evidenced.none {other->id(other)!=id(value) && flat(name(other)).length>flat(name(value)).length &&
                    namePattern(name(other)).findAll(clean).any {whole->whole.range.first<=hit.range.first && whole.range.last>=hit.range.last}}
            }
        }
        if(attached!=null && named.isEmpty() && "programme" in nouns && !AssistantProgramReferences.unqualified(text))return null
        if(attached!=null && named.isEmpty() && "programme" !in nouns && !nestedTarget(attached) &&
            nouns.none {Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(clean)}) {
            // Bare imperatives/pronouns may use their selected context. An unknown object name
            // after the verb is different evidence, not an implicit alias of that context.
            val bare=Regex("^(?:(?:peux tu|pourrais tu|tu peux|je veux|je voudrais|je souhaite) )?(?:mets|mettre|passe|passer|pause|suspends|suspendre|termine|terminer|prolonge|prolonger|modifie|modifier|change|changer|ajuste|ajuster|ouvre|ouvrir|affiche|afficher|montre|montrer)(?: (?:le|la|lui|en|pause|cours|a|au|vers|pour|de|demain|aujourd hui|kg|km|m|g|repetitions|reps|s|secondes|min|minutes|h|heures|[0-9]+))*$")
            if(!bare.matches(clean))return null
        }
        val candidate=(named+listOfNotNull(attached)).distinctBy(id).singleOrNull() ?: return null
        if(requestedId!=null && requestedId!=id(candidate))return null
        // Remove only proven identity evidence. An unrecognized suffix such as «Course longue»
        // cannot silently become the selected «Course», even though its first word matched.
        var identity=if(flat(name(candidate)).isBlank())clean else namePattern(name(candidate)).replace(clean," ")
        identity=namePattern(id(candidate)).replace(identity," ")
        if(quotes.findAll(text).any {hit->
            val value=hit.groupValues[1].ifEmpty {hit.groupValues[2] }
            flat(value)!=flat(name(candidate)) && value!=id(candidate)
        })return null
        val stop=Regex("\\b(?:a|au|vers|pour)\\s*(?:\\d|demain\\b|aujourd hui\\b)|\\ben (?:pause|cours)\\b|\\bde\\s+\\d")
        val referenceWords=Regex("\\b(?:a|au|de|du|des|d|mon|ma|mes|cet|cette|ce|le|la|les|l|un|une|objectif|ambition|cible|programme|meme|actuel|actuelle|courant|courante|selectionne|selectionnee|ci)\\b")
        // A known short title is not an alias for an unknown longer title, even without
        // the noun «objectif/programme» (for example «Mets Course longue en pause»).
        if(flat(name(candidate)).length>=3)for(hit in namePattern(name(candidate)).findAll(clean)) {
            val suffix=clean.substring(hit.range.last+1)
            val beforeValue=stop.find(suffix)?.let {suffix.take(it.range.first)} ?: suffix
            if(referenceWords.replace(beforeValue," ").isNotBlank())return null
        }
        // A selected, unnamed goal may be referred to by a complete deictic request.
        // This predicate is not part of its name; keep unknown/quoted names on the strict path.
        val deicticAside=attached!=null && named.isEmpty() && "programme" !in nouns &&
            Regex("^(?:(?:peux tu|pourrais tu|tu peux) )?(?:laisse|laisser|mets|mettre) (?:cet|cette|mon|ma) (?:objectif|ambition|cible) de cote(?: pendant (?:quelque temps|un moment))?$").matches(clean)
        val checkedNouns=if(nestedTarget(candidate))nouns-"cible" else nouns
        for(noun in Regex("\\b(?:${checkedNouns.joinToString("|")})\\b").findAll(identity)) {
            val tail=identity.substring(noun.range.last+1)
            val beforeValue=stop.find(tail)?.let {tail.take(it.range.first)} ?: tail
            if(referenceWords.replace(beforeValue," ").isNotBlank() && !deicticAside)return null
        }
        return candidate
    }
}
