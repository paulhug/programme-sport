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
        PathSeal.ACCOMPANIED -> "Je peux t'accompagner : une partie demande un encadrement (${reason ?: "la pratique"}). Je prépare le reste." +
            (firstTest?.let { " Il manque une mesure : commence par $it." } ?: "")
        PathSeal.OUT_OF_SCOPE -> "Je n'ai pas encore de séances pour cette partie : je te dis pourquoi et ce qui manque, sans inventer de plan."
        PathSeal.REFUSED -> reason?.let { "Je ne compose pas ce chemin : ${it.trimEnd('.')}." } ?: "Je ne compose pas ce chemin."
    }

    fun summary(project: PathProject, label: (String) -> String): String = summary(project, label) { null }

    fun summary(project: PathProject, label: (String) -> String,
        protocolName: (String) -> String?): String = buildString {
        val closed = CheminOutputContract.read(project)
        val component = closed.capacities.filter { it.seal == PathSeal.ACCOMPANIED }
            .map { label(it.id) }.distinct().joinToString(", ").ifBlank { "la pratique" }
        // A measurement is named only from the method's typed protocol designation and pack label.
        val firstTest = project.measurementProtocolIds.sorted().firstNotNullOfOrNull(protocolName)
        // Frame wording belongs to Claude. No free engine prose is passed into its optional fields.
        appendLine("Phrase cadre : " + frame(closed.seal, firstTest, component.takeIf { closed.seal == PathSeal.ACCOMPANIED }))
        appendLine("Verdict du chemin commun : ${sealFr(closed.seal)}.")
        closed.capacities.forEach { c ->
            appendLine("- ${label(c.id)} (${importanceFr(c.importance)}) : ${sealFr(c.seal)}.")
        }
        if (firstTest != null) appendLine("Mesure à faire d'abord : $firstTest.")
        if (closed.sessionCount == 0) appendLine("Aucune séance proposée pour l'instant.")
        else {
            val minutes = closed.estimatedMinutes
            appendLine("${closed.sessionCount} séance(s) proposée(s)" + (if (minutes.isNotEmpty()) ", environ ${minutes.min()} à ${minutes.max()} min chacune" else "") +
                ". Ce sont des propositions sans horaire, pas des rendez-vous.")
        }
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

    /** D43: no ambition title, free cause, date or prescription crosses the model boundary. */
    fun revisionLine(kind: com.programmesport.chemin.c7.PathRevisionKind,
        causes: Set<com.programmesport.chemin.c7.RevisionChangeKind>, capacityLabels: List<String>): String {
        val cause = causes.mapNotNull(::causeFr).distinct().joinToString(", ").ifBlank { null }
        val capacities = capacityLabels.distinct().joinToString(", ")
        return revisionFrame(kind, cause) +
            (if (kind != com.programmesport.chemin.c7.PathRevisionKind.RECOMPOSE && cause != null) " Cause : $cause." else "") +
            (if (capacities.isNotBlank()) " Capacités : $capacities." else "")
    }

    private fun causeFr(kind: com.programmesport.chemin.c7.RevisionChangeKind): String? = when (kind) {
        com.programmesport.chemin.c7.RevisionChangeKind.TEST_RESULT_APPEARED,
        com.programmesport.chemin.c7.RevisionChangeKind.TEST_RESULT_UNCOMPARABLE,
        com.programmesport.chemin.c7.RevisionChangeKind.OBSERVATION_APPEARED -> "nouvelle mesure"
        com.programmesport.chemin.c7.RevisionChangeKind.AVAILABILITY_CHANGED,
        com.programmesport.chemin.c7.RevisionChangeKind.ENGAGEMENT_CHANGED -> "disponibilité"
        com.programmesport.chemin.c7.RevisionChangeKind.PAIN_ACTIVE,
        com.programmesport.chemin.c7.RevisionChangeKind.PAIN_RESOLVED -> "douleur"
        com.programmesport.chemin.c7.RevisionChangeKind.RESULT_CORRECTED -> "correction"
        com.programmesport.chemin.c7.RevisionChangeKind.RESULT_WITHDRAWN,
        com.programmesport.chemin.c7.RevisionChangeKind.SOURCE_BECAME_UNKNOWN -> "retrait"
        com.programmesport.chemin.c7.RevisionChangeKind.AMBITION_CHANGED -> "ambition"
        else -> null
    }

    fun sealFr(seal: PathSeal) = when (seal) {
        PathSeal.BUILT -> "composé"
        PathSeal.ADAPTED -> "composé avec ajustements"
        PathSeal.ACCOMPANIED -> "avec un encadrement"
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

