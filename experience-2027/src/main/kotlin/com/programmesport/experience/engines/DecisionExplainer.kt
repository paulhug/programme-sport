package com.programmesport.experience.engines

import com.programmesport.DoseReference
import com.programmesport.LoadKind
import com.programmesport.Plan
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Une ligne de décision lisible : la dose, ce qui a changé, pourquoi, sur quels faits, quand s'arrêter. */
data class DoseLine(
    val stepId: String,
    val exerciseFr: String,
    /** « 4 × 8 à 62,5 kg · 2 à 3 en réserve » */
    val doseFr: String,
    /** « +2,5 kg depuis le 4 octobre » ; « Première fois : pas de référence. » */
    val changeFr: String,
    val whyFr: String,
    /** « D'après 3 séries notées. » */
    val evidenceFr: String?,
    val stopFr: List<String>,
    val unknownCause: Boolean,
)

/** La décision d'une séance, telle que l'Experience la dit (Aujourd'hui, aperçu, Assistant). */
data class DecisionScene(
    val headlineFr: String,
    val lines: List<DoseLine>,
    val progressionFr: List<String>,
    val confidenceFr: String,
    val wouldChangeFr: List<String>,
    /** Ce que l'écran de fin de séance demandera, et seulement cela. */
    val afterSessionFr: List<String>,
    /** La décision précède les dernières données : à recalculer. */
    val staleFr: String?,
    /** Ce que le Coach n'a pas dit, dit tel quel. */
    val unknownFr: List<String>,
    /** Le moteur et sa version (`engine`, `engineVersion`) : diagnostic seulement, jamais à l'écran. */
    val diagnosticFr: String? = null,
)

/**
 * Écrit en français une [SessionDecision] (contrat candidat) : l'Experience compose les phrases, le moteur
 * fournit des causes et des nombres. À l'écran, l'acteur est « le Coach » (CV-COMMUN-3) ; le nom et la version du
 * moteur vont au diagnostic. Rien n'est inventé : une cause absente est « non fournie », une
 * référence absente est une première fois, une confiance absente n'est pas « élevée ».
 */
object DecisionExplainer {
    private val DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)
    private fun num(v: Double) = if (abs(v - v.roundToInt()) < 1e-9) "${v.roundToInt()}" else String.format(Locale.FRANCE, "%.1f", v)

    fun doseFr(d: Dose): String {
        val volume = when {
            d.reps != null -> "${d.sets} × ${d.reps}"
            d.seconds != null -> "${d.sets} × ${d.seconds} s"
            d.distanceM != null -> "${d.sets} × ${num(d.distanceM)} m"
            else -> "${d.sets} série${if (d.sets > 1) "s" else ""}"
        }
        val load = d.loadKg?.let { " à ${num(it)} kg" } ?: " au poids du corps"
        val side = if (d.perSide) " par côté" else ""
        val rir = when {
            d.rirLow != null && d.rirHigh != null && d.rirLow != d.rirHigh -> " · ${d.rirLow} à ${d.rirHigh} en réserve"
            d.rirLow != null -> " · ${d.rirLow} en réserve"
            else -> ""
        }
        return volume + load + side + rir
    }

    private fun changeFr(d: DoseDecision, zone: ZoneId): String {
        val b = d.baseline ?: return "Première fois : pas de référence."
        // Date inconnue : on renvoie à « la dernière référence », sans inventer de date.
        val since = d.baselineAt?.let { " depuis le ${DAY.format(Instant.ofEpochMilli(it).atZone(zone))}" } ?: " par rapport à la dernière référence"
        val parts = mutableListOf<String>()
        val bl = b.loadKg; val tl = d.target.loadKg
        if (bl != null && tl != null && abs(tl - bl) > 1e-6) parts += (if (tl > bl) "+" else "−") + "${num(abs(tl - bl))} kg"
        if (b.reps != null && d.target.reps != null && b.reps != d.target.reps) parts += "${b.reps} → ${d.target.reps} répétitions"
        if (b.sets != d.target.sets) parts += "${b.sets} → ${d.target.sets} séries"
        if (b.seconds != null && d.target.seconds != null && b.seconds != d.target.seconds) parts += "${b.seconds} → ${d.target.seconds} s"
        return if (parts.isEmpty()) (if (d.baselineAt == null) "Comme la dernière référence." else "Comme la référence$since.")
            else parts.joinToString(", ").replaceFirstChar { it.uppercase() } + since + "."
    }

    private fun whyFr(d: DoseDecision, name: (String) -> String): String = when (d.cause) {
        DecisionCause.PROGRESSION -> "Progression prévue : la référence a été réussie."
        DecisionCause.HOLD -> "Dose gardée : on consolide avant de monter."
        DecisionCause.REDUCTION -> "Dose baissée : la dernière fois a été plus dure que prévu."
        DecisionCause.RETURN_AFTER_GAP -> {
            // « Reprise après 18 jours sans cet exercice : étape 2 sur 3, 80 % de la dose d'avant. »
            val head = "Reprise" + (d.gapDays?.let { " après $it jours sans cet exercice" } ?: " après une interruption")
            val rest = listOfNotNull(if (d.step != null && d.steps != null) "étape ${d.step} sur ${d.steps}" else null, d.percent?.let { "$it % de la dose d'avant" })
            if (rest.isEmpty()) "$head." else "$head : ${rest.joinToString(", ")}."
        }
        DecisionCause.RESTORE -> "Reprise terminée : retour à la dose de référence."
        DecisionCause.DELOAD -> "Semaine allégée prévue."
        DecisionCause.READINESS_LOW -> "Allégée selon votre forme du jour (ce n'est pas un diagnostic)."
        DecisionCause.PAIN_PROTECTION -> "Zone douloureuse déclarée : elle est protégée."
        DecisionCause.EQUIPMENT -> "Adaptée au matériel disponible."
        DecisionCause.TIME_AVAILABLE -> "Adaptée au temps disponible."
        DecisionCause.GOAL_PRIORITY -> "Pour l'objectif prioritaire."
        DecisionCause.TEST_DUE -> "Un test est prévu."
        DecisionCause.CALIBRATION -> "Première exposition : dose d'étalonnage, à ajuster sur votre ressenti."
        DecisionCause.SUBSTITUTION -> "Remplace « ${d.replaces?.let(name) ?: "un exercice"} »."
        DecisionCause.UNKNOWN -> "Raison non fournie par le Coach."
    }

    private fun evidenceFr(e: List<EvidenceRef>): String? {
        if (e.isEmpty()) return null
        val by = e.groupingBy { it.kind }.eachCount()
        val parts = by.entries.sortedBy { it.key.ordinal }.map { (k, n) ->
            val s = n > 1
            when (k) {
                EvidenceKind.SET -> "$n série${if (s) "s" else ""} notée${if (s) "s" else ""}"
                EvidenceKind.ACTIVITY -> "$n séance${if (s) "s" else ""}"
                EvidenceKind.TEST -> "$n test${if (s) "s" else ""}"
                EvidenceKind.HEALTH_DAY -> "$n journée${if (s) "s" else ""} de données Santé"
                EvidenceKind.GOAL -> "$n objectif${if (s) "s" else ""}"
                EvidenceKind.PAIN_REPORT -> "$n douleur${if (s) "s" else ""} déclarée${if (s) "s" else ""}"
                EvidenceKind.NOTE -> "$n note${if (s) "s" else ""}"
                EvidenceKind.UNSPECIFIED -> "$n fait${if (s) "s" else ""} du journal"
            }
        }
        return "D'après " + parts.joinToString(", ") + "."
    }

    private fun stopFr(r: StopRule) = when (r.kind) {
        StopKind.PAIN -> "Arrêter si une douleur apparaît."
        StopKind.TECHNIQUE_LOSS -> "Arrêter la série si la technique se dégrade."
        StopKind.RIR_BELOW -> r.threshold?.let { "Arrêter s'il reste moins de $it répétition${if (it > 1) "s" else ""} en réserve." }
            ?: "Arrêter avant l'échec."
        StopKind.SPEED_LOSS -> "Arrêter si la vitesse chute nettement."
    }

    private fun phaseFr(p: BlockPhase) = when (p) {
        BlockPhase.CALIBRATION -> "étalonnage"; BlockPhase.ACCUMULATION -> "accumulation"; BlockPhase.INTENSIFICATION -> "intensification"
        BlockPhase.DELOAD -> "semaine allégée"; BlockPhase.TEST -> "test"; BlockPhase.RETURN -> "reprise"; BlockPhase.MAINTENANCE -> "entretien"
    }

    private fun causeShortFr(c: DecisionCause) = when (c) {
        DecisionCause.RETURN_AFTER_GAP -> "une interruption récente"; DecisionCause.CALIBRATION -> "des premières fois"
        DecisionCause.READINESS_LOW -> "une forme du jour basse"; DecisionCause.PAIN_PROTECTION -> "une douleur déclarée"
        DecisionCause.UNKNOWN -> "des raisons non fournies"; else -> c.name.lowercase().replace('_', ' ')
    }

    fun of(d: SessionDecision, name: (String) -> String, zone: ZoneId, currentDigest: String? = null): DecisionScene {
        val lines = d.doses.map { x ->
            DoseLine(x.stepId, name(x.exerciseId), doseFr(x.target), changeFr(x, zone), whyFr(x, name), evidenceFr(x.evidence),
                x.stopRules.map(::stopFr), x.cause == DecisionCause.UNKNOWN)
        }
        val byStep = d.doses.associateBy { it.stepId }
        val progression = d.progression.map { p ->
            listOfNotNull("${name(p.subject).replaceFirstChar { it.uppercase() }} : ${phaseFr(p.phase)}",
                if (p.week != null && p.weeks != null) "semaine ${p.week} sur ${p.weeks}" else null,
                p.plateauSince?.let { "stagne depuis le ${DAY.format(Instant.ofEpochMilli(it).atZone(zone))}" +
                    (p.plateauEvidence.size.takeIf { n -> n > 0 }?.let { n -> " ($n séance${if (n > 1) "s" else ""})" } ?: "") })
                .joinToString(", ") + "."
        }
        val confidence = when (d.confidence) {
            null -> "Confiance non fournie par le Coach."
            ConfidenceLevel.HIGH -> "Confiance élevée."
            ConfidenceLevel.MEDIUM -> "Confiance moyenne" + limited(d) + "."
            ConfidenceLevel.LOW -> "Confiance faible" + limited(d) + " : écoutez vos sensations d'abord."
        }
        val would = d.wouldChange.map { t ->
            val ex = t.stepId?.let { byStep[it] }?.let { " (${name(it.exerciseId)})" } ?: ""
            when (t.kind) {
                TriggerKind.RIR_BELOW -> "S'il reste moins de ${t.threshold ?: 1} répétition${if ((t.threshold ?: 1) > 1) "s" else ""} en réserve$ex : ${effectFr(t.effect)}."
                TriggerKind.PAIN_REPORTED -> "Une douleur signalée$ex : ${effectFr(t.effect)}."
                TriggerKind.SESSION_MISSED -> "Une séance manquée : ${effectFr(t.effect)}."
                TriggerKind.TECHNIQUE_LOST -> "Une technique qui se dégrade$ex : ${effectFr(t.effect)}."
                TriggerKind.TEST_RESULT -> "Le prochain test : ${effectFr(t.effect)}."
            }
        }
        val after = d.feedback.map { f ->
            val ex = f.stepId?.let { byStep[it] }?.let { " (${name(it.exerciseId)})" } ?: ""
            when (f.kind) {
                FeedbackKind.RIR_PER_SET -> "Les répétitions en réserve à chaque série$ex"
                FeedbackKind.SESSION_EFFORT -> "L'effort ressenti de la séance"
                FeedbackKind.PAIN -> "Une douleur éventuelle, et où$ex"
                FeedbackKind.TECHNIQUE -> "Si la technique a tenu$ex"
                FeedbackKind.TIME_ACTUALLY_AVAILABLE -> "Le temps réellement disponible"
            } + if (f.required) " — nécessaire pour la suite." else "."
        }
        val stale = if (currentDigest != null && d.inputsDigest != null && currentDigest != d.inputsDigest)
            "Décidée avant vos dernières données : elle sera recalculée." else null
        val unknown = listOfNotNull(
            "Le Coach ne dit pas sur quelles données il a décidé.".takeIf { d.inputsDigest == null },
            lines.count { it.unknownCause }.takeIf { it > 0 }?.let { n -> "$n exercice${if (n > 1) "s" else ""} sans raison fournie." },
            "Confiance non fournie.".takeIf { d.confidence == null },
        )
        val head = "Séance décidée par le Coach le ${DAY.format(Instant.ofEpochMilli(d.decidedAt).atZone(zone))}"
        return DecisionScene(head, lines, progression, confidence, would, after, stale, unknown, "${d.engine} ${d.engineVersion}".trim())
    }

    private fun limited(d: SessionDecision) =
        d.confidenceLimitedBy.takeIf { it.isNotEmpty() }?.let { c -> " : limitée par " + c.joinToString(" et ") { causeShortFr(it) } } ?: ""

    private fun effectFr(c: DecisionCause) = when (c) {
        DecisionCause.REDUCTION -> "la charge baissera"; DecisionCause.HOLD -> "la dose sera gardée"
        DecisionCause.RETURN_AFTER_GAP -> "une reprise progressive"; DecisionCause.PAIN_PROTECTION -> "la zone sera protégée"
        DecisionCause.SUBSTITUTION -> "l'exercice sera remplacé"; DecisionCause.PROGRESSION -> "la dose montera"
        DecisionCause.DELOAD -> "une semaine allégée"; DecisionCause.TEST_DUE -> "un test sera proposé"
        else -> "la décision sera revue"
    }
}

/**
 * Adaptateur **candidat** : ce que le moteur actuel (`PrescriptionAdjustment`, raisons en texte) permet déjà
 * de remplir. Ce qu'il ne dit pas reste inconnu — jamais une cause devinée.
 */
object LegacyDecisions {
    private fun dose(r: DoseReference, perSide: Boolean) = Dose(r.sets, r.reps, r.seconds, r.distanceM,
        r.load.kg?.takeIf { r.load.kind != LoadKind.BODYWEIGHT }, perSide, r.rest, r.rir, r.rir)

    fun of(plan: Plan, decidedAt: Long, baselineAt: (String) -> Long? = { null }): SessionDecision = SessionDecision(
        planId = plan.id, engine = plan.engine, engineVersion = plan.parameters, decidedAt = decidedAt,
        doses = plan.steps.map { s ->
            val target = Dose(s.sets, s.reps, s.seconds, s.distanceM, s.load.kg?.takeIf { s.load.kind != LoadKind.BODYWEIGHT }, s.perSide, s.rest, s.rir, s.rir)
            val a = s.adjustment
            val cause = when (a?.kind) {
                "increase" -> DecisionCause.PROGRESSION
                "decrease" -> DecisionCause.REDUCTION
                "return" -> DecisionCause.RETURN_AFTER_GAP
                "restore" -> DecisionCause.RESTORE
                null -> if (plan.calibration) DecisionCause.CALIBRATION else DecisionCause.UNKNOWN
                else -> DecisionCause.UNKNOWN
            }
            DoseDecision(s.id, s.exercise, a?.let { dose(it.baseline, s.perSide) }, a?.episode?.let(baselineAt), target, cause,
                percent = a?.percent, step = a?.phase?.takeIf { cause == DecisionCause.RETURN_AFTER_GAP },
                steps = 3.takeIf { cause == DecisionCause.RETURN_AFTER_GAP }, gapDays = a?.gapDays,
                evidence = a?.evidence.orEmpty().map { EvidenceRef(EvidenceKind.UNSPECIFIED, it) })
        })
}
