package com.programmesport

/** Preview-only deferral: personal Health findings are displayed by the canonical reader, never before it. */
internal class AssistantHealthPreviewGuard(question:String,initialContext:Boolean=false) {
    private val quoted=Regex("«[^»]*»|\"[^\"]*\"")
    private fun flat(text:String)=AssistantReplyGuard.normalise(quoted.replace(text," ")).replace(Regex("\\s+")," ").trim()
    // These identify claims, not available families, permissions, units to convert or health thresholds.
    private val medical=Regex("\\b(?:sante|sommeil|dormi|poids|pese|masse|gras|cardiaque|pouls|bpm|vfc|vo2|distance|energie|calories?|kcal|hydratation|temperature|saturation|pression|tension|respiratoire|osseuse|maigre|denivele|etages|cadence|puissance|vitesse|nutrition)\\b")
    private val steps=Regex("\\b(?:mes|tes|vos|nombre de|compteur de|combien de) pas\\b|\\b(?:fait|effectue|total|compteur)\\b[^.!?;]{0,40}\\bpas\\b|\\b(?:zero|aucun|\\d+)\\s+pas\\b|\\b(?:marche|couru|parcouru)\\b")
    private val personal=Regex("\\b(?:tu|tes|ton|ta|vous|vos|votre)\\b")
    private val quantity=Regex("\\d|\\b(?:zero|aucun|aucune|rien|nul|nulle)\\b")
    private val finding=Regex("\\b(?:as|avez)\\b(?!\\s+besoin)|\\b(?:est|sont|es|etes|affiche|affichent|indique|indiquent|montre|montrent|reste|restent|mesure|mesurent|cours|marches|parcours|brules|dors|pese|pèses|actuel|actuelle|actuels|actuelles|aujourd'hui|maintenant)\\b")
    private val view=Regex("^(?:(?:tu peux|vous pouvez|je peux|nous pouvons)\\s+)?(?:consulter|ouvrir|choisir|verifier|examiner|lire|afficher|consulte|ouvre|choisis|verifie|examine)\\b")
    private var healthContext=initialContext||flat(question).let {medical.containsMatchIn(it)||steps.containsMatchIn(it)||Regex("\\bmes mesures\\b").containsMatchIn(it)}

    private fun deferred(clause:String):Boolean {
        val text=flat(clause)
        val metric=medical.containsMatchIn(text)||steps.containsMatchIn(text)
        val numeric=quantity.containsMatchIn(text)
        val subject=personal.containsMatchIn(text)
        if(metric&&subject)healthContext=true
        if(view.containsMatchIn(text)&&!numeric)return false
        // Proposed doses and goals are not retrospective measurements. Their normal engine guards still apply.
        val proposal=Regex("\\b(?:cible|objectif|propose|proposee|prevu|prevue|a verifier)\\b").containsMatchIn(text)
        val actual=Regex("\\b(?:tu as|vous avez|ta mesure est|tes mesures sont|ta valeur est|valeur actuelle)\\b").containsMatchIn(text)
        if(proposal&&!actual)return false
        if(metric&&subject&&(numeric||finding.containsMatchIn(text)))return true
        if(!healthContext)return false
        if(subject&&finding.containsMatchIn(text))return true
        if(metric&&numeric&&finding.containsMatchIn(text))return true
        if(numeric&&finding.containsMatchIn(text)&&Regex("\\b(?:valeur|resultat|total|mesures?|observations?)\\b").containsMatchIn(text))return true
        if(numeric&&(Regex("^[^.!?;]{1,80}:").containsMatchIn(text)||Regex("^(?:\\d|zero\\b|aucun\\b|aucune\\b)").containsMatchIn(text)))return true
        return false
    }
    /** Keep independent explanations while deferring only unverified personal findings. */
    fun clauses(sentence:String):List<String> {
        val parts=AssistantActionClaims.structuralClauses(sentence)
        val rejected=parts.map(::deferred)
        return if(rejected.none {it})listOf(sentence) else parts.filterIndexed {index,_->!rejected[index]}
    }
}
