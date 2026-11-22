package com.programmesport

/** Evidence needed for a working dose, not a physiological capacity or a maximal test. */
object WorkReference {
    private val contexts = setOf("normal", "calibration", "return")

    fun issues(
        e: ExerciseExposure,
        target: Step? = e.target,
        // Une serie renseignee en RIR seul portait un effort inconnu ici, donc ne comptait
        // pour rien dans la reference — alors que « RIR 1 » dit exactement la meme chose que
        // « RPE 9 ». Depuis que l'interface cesse de demander les deux, l'ignorer reviendrait
        // a perdre l'information.
        effortReference: Double? = e.sets.mapNotNull { EffortScale.effort(it.rpe, it.rir) }.maxOrNull(),
    ): List<String> = codedIssues(e, target, effortReference).map { it.message }.distinct()

    fun codedIssues(
        e: ExerciseExposure,
        target: Step? = e.target,
        effortReference: Double? = e.sets.mapNotNull { EffortScale.effort(it.rpe, it.rir) }.maxOrNull(),
    ): List<WorkReferenceIssue> {
        val p = e.target ?: return listOf(issue(WorkReferenceIssueCode.PRESCRIPTION_ABSENT, "Prescription de référence absente ou ambiguë."))
        val t = target ?: return listOf(issue(WorkReferenceIssueCode.PRESCRIPTION_TARGET_ABSENT, "Prescription de référence absente."))
        val issues = mutableListOf<WorkReferenceIssue>()
        if (!e.completed)
            issues += issue(WorkReferenceIssueCode.SETS_INCOMPLETE, "Séance partielle : réalisé conservé sans valider une dose de référence complète.")
        if (e.activityContext !in contexts || e.sets.any { it.context !in contexts })
            issues +=
                issue(WorkReferenceIssueCode.CONTEXT, "Contexte allégé, douleur ou maladie : résultat conservé sans valider ce repère.")
        if (
            p.exercise != t.exercise ||
                p.block != t.block ||
                p.load != t.load ||
                p.sets != t.sets ||
                p.tempo != t.tempo ||
                p.rest != t.rest ||
                p.perSide != t.perSide ||
                e.key != ExerciseLoad(t.load, t.perSide) ||
                e.sets.any {
                    it.exercise != t.exercise ||
                        it.block != t.block ||
                        it.load != t.load ||
                        it.perSide != t.perSide
                }
        )
            issues += issue(WorkReferenceIssueCode.LOAD_OR_PRESCRIPTION, "Matériel, charge ou prescription différents de la cible comparée.")
        if (e.sets.size != t.sets || e.sets.map { it.ordinal }.sorted() != (1..t.sets).toList())
            issues += issue(WorkReferenceIssueCode.SETS_INCOMPLETE, "Toutes les séries de travail prévues ne sont pas renseignées.")
        if (e.sets.any { it.techniqueOk != true })
            issues += issue(WorkReferenceIssueCode.TECHNIQUE, "Technique maîtrisée à confirmer sur chaque série.")
        if (e.sets.any { it.realRest?.let { rest -> rest > t.rest } == true })
            issues += issue(WorkReferenceIssueCode.REST_LONGER, "Repos réel supérieur au repos prescrit : conditions différentes.")
        if (
            e.sets.any { r ->
                (t.reps != null && r.reps?.let { it >= t.reps!! } != true) ||
                    (t.seconds != null && r.seconds?.let { it >= t.seconds!! } != true) ||
                    (t.distanceM != null && r.distanceM?.let { it >= t.distanceM!! } != true)
            }
        )
            issues += issue(WorkReferenceIssueCode.DOSE_INCOMPLETE, "Dose de travail incomplète par rapport à la cible.")
        if (t.reps != null) {
            val margin = maxOf(3, t.rir ?: 3)
            if (e.sets.any { it.rir == null }) issues += issue(WorkReferenceIssueCode.RIR_MISSING, "RIR réel manquant sur au moins une série.")
            if (e.sets.any { it.rir?.let { rir -> rir < margin } == true })
                issues += issue(WorkReferenceIssueCode.MARGIN_SHORT, "Marge insuffisante : au moins $margin répétitions en réserve attendues.", margin)
        } else if (
            effortReference == null ||
                e.sets.any { EffortScale.effort(it.rpe, it.rir).let { effort -> effort == null || effort > effortReference } }
        )
            issues += issue(WorkReferenceIssueCode.EFFORT, "Effort réel inconnu ou supérieur à celui de la référence.")
        return issues.distinctBy { it.message }
    }

    private fun issue(code: WorkReferenceIssueCode, message: String, margin: Int? = null) =
        WorkReferenceIssue(code, message, margin)
}
