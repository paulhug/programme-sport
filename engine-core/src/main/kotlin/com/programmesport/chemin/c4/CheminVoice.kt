package com.programmesport.chemin.c4

/**
 * D-36 (Claude) : ce que l'Assistant reçoit et dit d'un PathProject.
 * Sortie fermée : sceau, exigences, tests à faire, séances (méthode + durée estimée).
 * Jamais : date de rendez-vous (startAt), charge, allure, pourcentage, identifiant interne.
 */
object CheminVoice {
    const val NOT_CONFIRMED = "Confirme d'abord ce que j'ai compris de ton ambition, dans l'Atelier Ambitions. Je ne compose pas un chemin sur une compréhension non confirmée."
    const val NO_AMBITION = "Aucune ambition adoptée pour l'instant. Écris-la dans l'Atelier Ambitions : je pourrai ensuite composer son chemin."

    /** Phrase cadre hors ligne par sceau ; le modèle peut la reformuler sans ajouter de fait. */
    fun frame(seal: PathSeal, firstTest: String? = null, reason: String? = null): String = when (seal) {
        PathSeal.BUILT -> "J'ai composé un chemin commun pour tes ambitions. Ouvre-le pour le relire avant de l'adopter."
        PathSeal.ADAPTED -> "J'ai composé un chemin, avec des ajustements pour que tes ambitions tiennent ensemble. Les changements sont marqués."
        PathSeal.ACCOMPANIED -> firstTest?.let { "Je peux t'accompagner, mais il me manque des mesures : commence par $it." }
            ?: "Je peux t'accompagner, mais il me manque des mesures."
        PathSeal.OUT_OF_SCOPE -> "Ça dépasse ce que l'app sait encadrer sans risque. Je te dis pourquoi, sans inventer de plan."
        PathSeal.REFUSED -> reason?.let { "Je ne compose pas ce chemin : ${it.trimEnd('.')}." } ?: "Je ne compose pas ce chemin."
    }

    fun summary(project: PathProject, label: (String) -> String): String = buildString {
        val firstTest = project.coverage.flatMap { it.reasonsFr }.firstOrNull { it.contains("test", true) || it.contains("mesur", true) }
        appendLine("Phrase cadre : " + frame(project.seal, null, project.reasonsFr.firstOrNull()))
        appendLine("Verdict du chemin commun : ${sealFr(project.seal)}.")
        project.coverage.forEach { c ->
            appendLine("- ${label(c.requirement.selection.capacityId)} (${importanceFr(c.requirement.importance)}) : ${sealFr(c.seal)}.")
        }
        if (firstTest != null) appendLine("Mesure à faire d'abord : ${clean(firstTest)}")
        val sessions = project.sessions
        if (sessions.isEmpty()) appendLine("Aucune séance proposée pour l'instant.")
        else {
            val minutes = sessions.mapNotNull { it.envelope?.estimatedMinutes }
            appendLine("${sessions.size} séance(s) proposée(s)" + (if (minutes.isNotEmpty()) ", environ ${minutes.min()} à ${minutes.max()} min chacune" else "") +
                ". Ce sont des propositions sans horaire, pas des rendez-vous.")
        }
        project.unknownsFr.take(3).forEach { appendLine("Inconnu : ${clean(it)}") }
        append("Règles : ne cite ni date d'atteinte, ni pourcentage, ni niveau ; une capacité à mesurer reste inconnue. ")
        append("Le chemin s'ouvre et s'adopte dans l'Atelier Ambitions ; tu n'écris rien.")
    }

    /** Version lisible du résumé, pour l'affichage direct sans modèle : sans les consignes au modèle. */
    fun forPerson(summary: String): String = summary.lines()
        .filterNot { it.startsWith("Règles :") || it.startsWith("Verdict du chemin commun") }
        .joinToString("\n") { it.removePrefix("Phrase cadre : ") }.trim()

    /** C7 (D-36) : phrase cadre de « pourquoi mon chemin a changé », par décision du moteur de révision. */
    fun revisionFrame(kind: com.programmesport.chemin.c7.PathRevisionKind, cause: String? = null): String = when (kind) {
        com.programmesport.chemin.c7.PathRevisionKind.STABLE -> "Ton chemin n'a pas besoin de changer : rien de nouveau ne le justifie."
        com.programmesport.chemin.c7.PathRevisionKind.REVIEW -> "De nouvelles mesures comptent : je te propose de relire ton chemin. Rien ne bouge sans ta validation."
        com.programmesport.chemin.c7.PathRevisionKind.RECOMPOSE -> (cause?.let { "Quelque chose a changé ($it) : " } ?: "Quelque chose a changé : ") +
            "voici ce qui changerait. Rien ne bouge sans ta validation."
        com.programmesport.chemin.c7.PathRevisionKind.SAFETY_HOLD -> "Par sécurité, les séances concernées sont suspendues tant que la douleur est là."
        com.programmesport.chemin.c7.PathRevisionKind.UNAVAILABLE -> "Je ne peux pas réviser ce chemin pour l'instant."
    }

    fun revisionLine(ambition: String, kind: com.programmesport.chemin.c7.PathRevisionKind, reasonsFr: List<String>): String {
        val reasons = reasonsFr.map { clean(it.replace("no_heavy", "pas d'effort intense")) }.filter { it.isNotBlank() }.take(2)
        return "« $ambition » : " + revisionFrame(kind, reasons.firstOrNull()?.takeIf { kind == com.programmesport.chemin.c7.PathRevisionKind.RECOMPOSE }?.trimEnd('.')) +
            (if (reasons.isNotEmpty() && kind != com.programmesport.chemin.c7.PathRevisionKind.RECOMPOSE) " " + reasons.joinToString(" ") else "")
    }

    fun sealFr(seal: PathSeal) = when (seal) {
        PathSeal.BUILT -> "composé"
        PathSeal.ADAPTED -> "composé avec ajustements"
        PathSeal.ACCOMPANIED -> "accompagné, mesures manquantes"
        PathSeal.OUT_OF_SCOPE -> "hors de ce que l'app sait encadrer"
        PathSeal.REFUSED -> "refusé"
    }

    private fun importanceFr(i: RequirementImportance) = when (i) {
        RequirementImportance.DETERMINING -> "déterminant"
        RequirementImportance.IMPORTANT -> "important"
        RequirementImportance.USEFUL -> "utile"
    }

    private val internalCode = Regex("\\b[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)+\\b|\\b[a-z]+\\.[a-z_]+(?:\\[[^]]*])?")
    private val percent = Regex("\\d+(?:[.,]\\d+)?\\s*%")
    /** Retire codes internes et pourcentages des textes moteur avant de les donner au modèle. */
    internal fun clean(text: String) = text.replace(internalCode, "").replace(percent, "").replace(Regex("\\s{2,}"), " ").trim()
}
