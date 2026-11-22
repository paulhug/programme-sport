package com.programmesport

/** The model can describe a review; durable completion is published by the executor's receipt. */
internal object AssistantActionClaims {
    private const val completed="(?:enregistre|sauvegarde|ajoute|inscrit|supprime|efface|consigne|exporte|importe|restaure|execute|prolonge|ajuste|repris|relance|reactive|ecourte|deplace|reporte|annule|applique|valide|adopte|corrige|renomme|remplace|retire|modifie|change|cree|planifie|programme|raccourci|reduit|termine|effectue|realise|mis a jour|mise a jour|mis en pause|mise en pause|note)(?:e|s|es)?"
    private const val adverbs="(?:(?:bien|deja|aussi|donc|desormais|maintenant|effectivement|correctement)\\s+)*"
    private val direct=Regex("\\b(?:j'ai|nous avons|on a)\\s+$adverbs$completed\\b|\\bje viens (?:de\\s+|d')(?:l'|le |la )?(?:enregistrer|sauvegarder|ajouter|supprimer|effacer|deplacer|annuler|appliquer|valider|adopter|renommer|remplacer|modifier|creer|terminer)\\b")
    private val passive=Regex("\\b(?:a\\s+(?:bien\\s+)?ete|ont\\s+(?:bien\\s+)?ete|est|sont)\\s+$adverbs(?:$completed|fait(?:e|s|es)?)\\b")
    private val did=Regex("\\b(?:j'ai|nous avons|on a)\\s+${adverbs}fait\\s+(?:(?:la|le|les|une?|ta|ton|tes|cette|ce|ces|deux|premiere|premier|seconde|deuxieme)\\s+)*(?:sauvegarde|modification|mise a jour|deplacement|changement|annulation|suppression|export|action|demande|necessaire|ce que tu as demande)\\b")
    private val pauseOrRest=Regex("\\b(?:j'ai|je (?:l'|t')ai|nous avons|on a)\\s+$adverbs(?:mis|place)\\b[^.!?;]{0,80}\\b(?:en pause|au repos)\\b")
    private val done=Regex("\\b(?:c'est|cela est|ceci est)\\s+$adverbs(?:fait|termine|regle|note)(?:e|s|es)?\\b")
    private val status=Regex("^(?:(?:(?:ta|ton|tes|la|le|les)\\s+)?(?:seance|activite|programme|objectif|operation|sauvegarde|export|modification)\\s+)?(?:fait|reussi|regle|$completed)(?:e|s|es)?[.! ]*$")
    private val backup=Regex("\\b(?:sauvegarde|fichier(?: de sauvegarde)?|export)\\s+(?:a\\s+(?:bien\\s+)?reussi|est\\s+$adverbs(?:pret|prete|disponible|termine|terminee))\\b")
    private val quotes=Regex("«[^»]*»|\"[^\"]*\"")
    private fun flat(value:String)=AssistantReplyGuard.normalise(quotes.replace(value," ")).replace(Regex("\\s+")," ").trim()
    private fun denied(prefix:String)=Regex("\\b(?:ne|rien|aucun|aucune|aucuns|aucunes)\\b|\\bn'").containsMatchIn(prefix)
    private fun conditional(prefix:String)=Regex("^(?:si tu|quand tu|apres confirmation|une fois (?:confirme|valide)|lorsque tu)\\b").containsMatchIn(prefix.trim())
    fun claims(text:String):Boolean {
        val value=flat(text)
        if(pauseOrRest.findAll(value).any {!denied(value.take(it.range.first))})return true
        if(did.findAll(value).any {!denied(value.take(it.range.first))})return true
        if(direct.findAll(value).any {
            val after=value.substring(it.range.last+1)
            val prose=it.value.contains("ajoute")&&Regex("^\\s+(?:une?|des|quelques?)\\s+(?:explications?|exemples?|paragraphes?|commentaires?|precisions?)\\b[^.!?;]{0,40}(?:ci-dessous|dans ce message|dans cette reponse)").containsMatchIn(after)
            !prose&&!denied(value.take(it.range.first))
        })return true
        if(passive.findAll(value).any {
            val before=value.take(it.range.first)
            val readOnly=Regex("^(?:(?:le|la|les|ce|cette|ces)\\s+)?(?:calcul|lecture|analyse|simulation|comparaison|explication|estimation)(?:\\s+(?:local|locale|demande|demandee|des donnees|des sources|du journal|du moteur|de la periode))*\\s*$").matches(before.trim())&&
                Regex("\\b(?:effectue|realise|termine|fait)(?:e|s|es)?\\b").containsMatchIn(it.value)
            !readOnly&&!denied(before)&&!conditional(before)
        })return true
        if(done.findAll(value).any {!denied(value.take(it.range.first))&&!conditional(value.take(it.range.first))})return true
        if(status.matches(value))return true
        return !conditional(value)&&backup.containsMatchIn(value)&&!Regex("\\b(?:formulaire|ecran|page|rubrique)\\b").containsMatchIn(value)
    }
    private val boundary=Regex(";\\s*|(?:,\\s*(?:(?:mais|et|puis|ensuite)\\s+)?|\\s+(?:mais|et|puis|ensuite)\\s+)(?=(?:j['’]|l['’]|ce\\b|cet\\b|cette\\b|ces\\b|seance\\b|séance\\b|activite\\b|activité\\b|programme\\b|objectif\\b|operation\\b|opération\\b|sauvegarde\\b|export\\b|fichier\\b|je\\b|tu\\b|vous\\b|nous\\b|le\\b|la\\b|les\\b|ta\\b|ton\\b|tes\\b|rien\\b|aucun|il\\b|elle\\b|c['’]est\\b|voici\\b))",RegexOption.IGNORE_CASE)
    /** Split only a sentence containing a completion claim; unrelated prose keeps its original form. */
    fun clauses(sentence:String):List<String> {
        val candidate=flat(sentence)
        if(conditional(candidate)&&!direct.containsMatchIn(candidate)&&!did.containsMatchIn(candidate)&&!pauseOrRest.containsMatchIn(candidate)&&!Regex("\\bmais\\b").containsMatchIn(candidate))return listOf(sentence)
        val nonempty=structuralClauses(sentence)
        return if(nonempty.any(::claims))nonempty else listOf(sentence)
    }
    /** Syntax only; callers apply their own proof checks to each independent clause. */
    fun structuralClauses(sentence:String):List<String> {
        val quoted=quotes.findAll(sentence).map {it.range}.toList()
        val separators=boundary.findAll(sentence).filter {split->quoted.none {split.range.first in it}}.toList()
        if(separators.isEmpty())return listOf(sentence)
        val parts=mutableListOf<String>();var from=0
        separators.forEach {split->parts+=sentence.substring(from,split.range.first).trim();from=split.range.last+1}
        parts+=sentence.substring(from).trim()
        return parts.filter {it.isNotEmpty()}
    }

}
