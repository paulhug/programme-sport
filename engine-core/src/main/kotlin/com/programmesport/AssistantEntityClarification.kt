package com.programmesport

/** Volatile clarification of one source, never a permit or an instruction supplied by the model. */
object AssistantEntityClarification {
    enum class Kind(val context:String) { GOAL("goal"), PROGRAM("program") }
    data class Option(val kind:Kind,val id:String,val name:String)
    /** RAM only: retain the user's whole request while replacing one explicitly chosen source. */
    class Continuation(val original:String,val text:String,val heads:Map<String,String>) {
        fun resume(request:Request,id:String,currentHeads:Map<String,String>):Continuation? =
            if(request.original!=text || heads!=currentHeads)null
            else Continuation(original,request.resumed(id),heads)
        override fun toString()="AssistantEntityClarification.Continuation(REDACTED)"
    }
    class Request internal constructor(val original:String,val clause:String,val kind:Kind,
        private val prefix:String,private val suffix:String,val scalarTarget:Boolean=false) {
        fun resumed(id:String):String {
            require(id.isNotBlank() && id.none {it.isWhitespace() || it in "«»\";\n"})
            val command=prefix+id+suffix
            val start=original.indexOf(clause)
            require(start>=0)
            return original.replaceRange(start,start+clause.length,command)
        }
        override fun toString()="AssistantEntityClarification.Request(REDACTED)"
    }
    private fun flat(text:String)=AssistantSignals.flatten(text)
    private val quoted=Regex("^«(.*)»$|^\"(.*)\"$",RegexOption.DOT_MATCHES_ALL)
    /** The caller proves that this clause was refused for identity and that no other clause is lost. */
    fun request(original:String,clause:String,kind:Kind):Request? {
        if(!original.contains(clause) || original.indexOf(clause)!=original.lastIndexOf(clause) ||
            AssistantRequestModes.kind(clause)!=AssistantRequestModes.Kind.INSTRUCTION)return null
        val clean=AssistantRequestModes.commandText(clause)
        fun word(words:String)=Regex("\\b(?:$words)\\b").containsMatchIn(clean)
        val program=kind==Kind.PROGRAM
        val objectName=if(program)"le programme " else "l’objectif "
        val pause=word("suspends|suspendre") || word("mets|mettre|passe|passer|pause") && word("pause")
        val resume=program && word("reprends|reprendre|reactive|reactiver|relance|relancer")
        val extraTime=word("demain|aujourd hui|jusqu|pendant|apres|avant|heures?|minutes?|secondes?") || Regex("\\d").containsMatchIn(clean)
        if(pause && !extraTime)
            return Request(original,clause,kind,"Mets $objectName"," en pause")
        if(resume && !extraTime)return Request(original,clause,kind,"Reprends $objectName","")
        if(!program && word("termine|terminer") && !extraTime)return Request(original,clause,kind,"Termine $objectName","")
        if(!program && word("prolonge|prolonger|reporte|reporter|decale|decaler")) {
            val dates=Regex("\\b(?:\\d{4}-\\d{2}-\\d{2}|\\d{1,2}/\\d{1,2}/\\d{4})\\b").findAll(clause).toList()
            val dated=dates.singleOrNull() ?: return null
            val date=dated.value
            if(Regex("\\d").containsMatchIn(clause.removeRange(dated.range)) || word("demain|pendant|apres|avant|heures?|minutes?|secondes?"))return null
            return Request(original,clause,kind,"Prolonge $objectName"," au $date")
        }
        if(!program && word("modifie|modifier|change|changer|ajuste|ajuster|mets|mettre|passe|passer") && word("cible|objectif|ambition")) {
            val value=Regex("${AssistantTargetLiteral.PREFIX}(\\d+(?:[.,]\\d+)?\\s*[^.!?;]*)$",RegexOption.IGNORE_CASE)
                .find(clause)?.groupValues?.get(1)?.trim() ?: return null
            // A new axis/window/baseline cannot be silently reduced to a scalar source choice.
            if(Regex("\\b(?:en|pendant|avant|apres|depart|actuellement|pointe|echeance|par main|barre)\\b").containsMatchIn(clean))return null
            return Request(original,clause,kind,"Modifie la cible de "," à $value",true)
        }
        return null
    }
    /** Exact names (including quoted command-like names) are data. An old 'oui' is never a choice. */
    fun choose(reply:String,options:List<Option>,selected:AssistantContextSelection?=null):Option? {
        val quotedName=quoted.matchEntire(reply.trim())
        val literal=quotedName?.let {it.groupValues[1].ifEmpty {it.groupValues[2] }} ?: reply.trim()
        val exact=options.filter {flat(it.name)==flat(literal) || it.id==literal}
        if(quotedName!=null)return exact.singleOrNull() // quoted data cannot become an ordinal/command
        // A conversational response is not source evidence. An object literally named
        // « oui », « stop » or « merci » remains selectable by quoting its exact name.
        if(AssistantSignals.confirms(literal) || AssistantSignals.declines(literal) || AssistantSignals.thanks(literal))return null
        val clean=flat(literal)
        val ordinal=when(clean) {
            "le premier","la premiere","premier","premiere"->1
            "le deuxieme","la deuxieme","le second","la seconde","deuxieme"->2
            "le troisieme","la troisieme","troisieme"->3
            "le quatrieme","la quatrieme","quatrieme"->4
            else->clean.toIntOrNull()
        }
        // Displayed choices never select a different object merely named «2»/«le deuxième».
        if(ordinal!=null)return options.getOrNull(ordinal-1)
        if(exact.isNotEmpty())return exact.singleOrNull()
        if(clean in setOf("celui ci","celle ci","cet objectif","cette ambition","ce programme","le selectionne","la selectionnee"))
            return options.singleOrNull {it.kind.context==selected?.kind && it.id==selected.id}
        return null
    }
}
