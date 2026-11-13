package com.programmesport

/** Language scope selects a source, never an edit or a result. No selected recap is silently retargeted. */
object AssistantSessionScope {
    data class LiveSource(val session:Session?=null,val unavailable:String?=null)
    fun next(text:String):Boolean=Regex("\\b(?:prochaine|suivante|future)\\s+seance\\b|\\bseance\\s+(?:prochaine|suivante|future|a venir|de demain)\\b|\\b(?:pour|a|des)\\s+(?:demain|apres demain)\\b")
        .containsMatchIn(AssistantSignals.flatten(text))
    fun explicitLive(text:String):Boolean=Regex("\\b(?:seance|entrainement)\\s+(?:en cours|actuel|actuelle|ouvert|ouverte)\\b|\\b(?:exercice|mouvement)\\s+(?:actuel|courant|en cours)\\b")
        .containsMatchIn(AssistantSignals.flatten(text))
    fun binding(session:Session)=AssistantGateway.digest(Codec.json.encodeToString(Session.serializer(),session).toByteArray())
    fun live(text:String,world:AssistantWorld,selected:AssistantContextSelection?):LiveSource {
        if(next(text))return LiveSource(unavailable="Cette demande concerne une prochaine séance. La séance en cours n’est pas une cible de remplacement pour cette demande ; choisis la proposition future à relire.")
        val open=world.input.sessions.filter {it.finished==null}
        val source=open.singleOrNull() ?: return LiveSource(unavailable=if(open.isEmpty())
            "Aucune séance n’est actuellement ouverte. Choisis la séance ou la proposition à relire."
            else "Plusieurs séances ouvertes sont présentes. Choisis une source unique avant de préparer une modification.")
        if(selected?.kind=="session" && selected.id!=source.id)return LiveSource(unavailable=
            "La séance choisie n’est pas celle en cours. Son bilan reste conservé ; sélectionne explicitement la séance ouverte pour en modifier la suite.")
        if(selected!=null && selected.kind!="session" && !explicitLive(text))return LiveSource(unavailable=
            "Le contexte choisi n’identifie pas la séance en cours. Choisis cette séance ou précise explicitement que la modification concerne la séance en cours.")
        return LiveSource(source)
    }
}
