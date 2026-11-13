package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.Block
import com.programmesport.Exercise
import com.programmesport.HumanDuration
import com.programmesport.LoadKind
import com.programmesport.Session
import com.programmesport.SessionInterruptionKind
import com.programmesport.SetResult
import com.programmesport.Stage
import com.programmesport.Step
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.math.BigDecimal

/**
 * Durée d'une séance telle qu'on peut la prouver. L'hôte la fournit : avec le temps mesuré du
 * runtime Work (horloge monotone, pauses séparées) quand il existe, sinon l'écart entre début et fin
 * sur l'horloge civile — qui **inclut** les pauses et le dit — ou rien.
 */
sealed interface DurationView {
    /** Guided session time outside explicit user pauses, including rests and transitions. */
    data class Measured(val activeMillis: Long, val pausedMillis: Long?) : DurationView
    data class Elapsed(val millis: Long) : DurationView
    data class Unknown(val reasonFr: String) : DurationView
}

fun DurationView.textFr(): String = when (this) {
    is DurationView.Measured -> HumanDuration.seconds(activeMillis / 1000) + " de séance hors pause, repos inclus" +
        (pausedMillis?.takeIf { it >= 1000 }?.let { " · ${HumanDuration.seconds(it / 1000)} de pause" } ?: "")
    is DurationView.Elapsed -> HumanDuration.seconds(millis / 1000) + " du début à la fin, pauses comprises"
    is DurationView.Unknown -> "Durée inconnue : ${SessionClockWording.humanize(reasonFr)}"
}

enum class LineStatus { COMPLETE, PARTIAL, NOT_DONE, PENDING, RETIRED, LIVE, UPCOMING,
    /** Ignorée par l'utilisateur : décidée, pas subie. */
    SKIPPED,
    /** Reportée (matériel occupé) puis la séance s'est terminée sans elle. */
    DEFERRED,
    /** Jamais atteinte : la séance s'est arrêtée avant cette étape. */
    INTERRUPTED }

data class SetCompare(val resultId: String, val ordinal: Int, val actualFr: String, val deltaFr: String?, val corrected: Boolean)

data class ReportLine(
    val stepId: String,
    val exerciseId: String,
    val nameFr: String,
    val block: Block,
    val blockFr: String,
    val plannedFr: String,
    val status: LineStatus,
    val statusFr: String,
    val sets: List<SetCompare>,
    val addedLive: Boolean,
    /** Échauffement spécifique : l'exercice qu'il préparait. */
    val preparesFr: String? = null,
)

data class ReportTotals(
    val setsDone: Int,
    val setsPlanned: Int,
    /** Charge × répétitions connues ; `null` sans travail chargé ou si ses conventions diffèrent. */
    val loadVolumeKg: Double?,
    val volumeNoteFr: String?,
    /** Canonical work records; null only for older presentation callers without this breakdown. */
    val workSetsDone: Int? = null,
    val preparationSetsDone: Int? = null,
)

data class SessionReport(
    val sessionId: String,
    val titleFr: String,
    val dateFr: String,
    val outcomeFr: String,
    val closed: Boolean,
    val complete: Boolean,
    val durationFr: String,
    val lines: List<ReportLine>,
    val totals: ReportTotals,
    val changesFr: List<String>,
    val correctionsFr: List<String>,
    val interruptionsFr: List<String>,
    val timeline: List<TimelineEvent>,
)

data class TimelineEvent(val at: Instant, val timeFr: String, val textFr: String)

object TrainingReports {
    private val DATE = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    fun retainedSets(s: Session): Int = s.plan.steps.filter { it.id !in s.retired }.sumOf { it.sets } + s.actual.count { it.step in s.retired }
    const val REFERENCE_CONVENTION_UNKNOWN_FR = "La convention de charge ou le compte par côté de la référence ne permet pas un écart chiffré fiable."
    /** Legacy DoseReference has no side-count metadata: it cannot prove a per-side comparison. */
    fun comparableReference(step: Step): Boolean {
        val before = step.adjustment?.baseline ?: return false
        return !step.perSide && before.load.kind == step.load.kind && before.load.equipment == step.load.equipment &&
            before.load.tare == step.load.tare && before.load.band == step.load.band
    }

    fun of(s: Session, exercises: Map<String, Exercise>, duration: DurationView, zone: ZoneId): SessionReport {
        val initial = (s.initialPlan ?: s.plan).steps.map { it.id }.toSet()
        val corrected = s.corrections.mapNotNull { c -> c.target.takeIf { c.kind == ActionKind.EDIT_RESULT.name } }.toSet()
        fun name(step: Step) = OnDemandWords.savedStepTitleFr(step, exercises[step.exercise]?.fr)
        val closed = s.finished != null
        // Une séance arrêtée avant sa fin n'a pas atteint les étapes suivantes : elles sont
        // interrompues, pas écartées par l'utilisateur.
        val stopped = closed && s.stage != Stage.COMPLETE
        val lines = s.plan.steps.map { step ->
            val results = s.actual.filter { it.step == step.id }.sortedBy { it.ordinal }
            val status = when {
                step.id in s.retired -> LineStatus.RETIRED
                step.id in s.done -> LineStatus.COMPLETE
                step.id in s.skipped -> if (results.isEmpty()) LineStatus.SKIPPED else LineStatus.PARTIAL
                // A deferred step can already contain work. Closing must keep that work partial,
                // while an open deferral still says it is waiting rather than currently active.
                step.id in s.pending -> when {
                    !closed -> LineStatus.PENDING
                    results.isNotEmpty() -> LineStatus.PARTIAL
                    else -> LineStatus.DEFERRED
                }
                results.isNotEmpty() -> if (closed) LineStatus.PARTIAL else LineStatus.LIVE
                step.id == s.current && !closed -> LineStatus.LIVE
                else -> when {
                    !closed -> LineStatus.UPCOMING
                    stopped -> LineStatus.INTERRUPTED
                    else -> LineStatus.NOT_DONE
                }
            }
            val statusFr = when (status) {
                LineStatus.COMPLETE -> "Fait · ${results.size} sur ${step.sets}"
                LineStatus.PARTIAL -> "Partiel · ${results.size} sur ${step.sets}"
                LineStatus.NOT_DONE -> "Non fait"
                LineStatus.SKIPPED -> "Sauté · aucune série faite"
                LineStatus.DEFERRED -> "Remis à plus tard · non fait"
                LineStatus.INTERRUPTED -> "Interrompu · la séance s'est arrêtée avant cette étape"
                LineStatus.PENDING -> "Remis à plus tard"
                LineStatus.RETIRED -> if (results.isEmpty()) "Retiré pendant la séance" else "Remplacé · ${results.size} série${if (results.size > 1) "s" else ""} conservée${if (results.size > 1) "s" else ""}"
                LineStatus.LIVE -> "En cours · ${results.size} sur ${step.sets}"
                LineStatus.UPCOMING -> "À venir"
            }
            val p = Prescriptions.of(step, exercises[step.exercise])
            ReportLine(step.id, step.exercise, name(step), step.block, LiveSessions.blockFr(step.block),
                p.lineFr,
                status, statusFr, results.map { SetCompare(it.id, it.ordinal, LiveSessions.setText(it), delta(step, it), it.id in corrected) },
                step.id !in initial,
                step.prepares?.let { id -> s.plan.steps.find { it.id == id }?.let(::name) })
        }
        val planned = retainedSets(s)
        // Le volume ne compte que le travail : échauffement, échauffement spécifique et retour au calme en sont exclus.
        val preparations = s.plan.steps.filter { it.prepares != null }.map { it.id }.toSet()
        val workRecords = s.actual.filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) && it.step !in preparations }
        val preparationRecords = s.actual.filter { it.block in setOf(Block.WARMUP, Block.COOLDOWN) || it.step in preparations }
        val loadedRecords = workRecords.filter { loadVolume(it) != null }
        val loaded = loadedRecords.mapNotNull(::loadVolume)
        val conventions = loadedRecords.map { it.load.copy(kg = null) to it.perSide }.distinct()
        val comparable = conventions.size <= 1
        val excludedBodyweight = s.actual.any { it.load.kind == LoadKind.BODYWEIGHT_PLUS && it.reps != null }
        val totals = ReportTotals(s.actual.size, planned, loaded.takeIf { it.isNotEmpty() && comparable }?.sum(),
            if (!comparable) "Pas de volume global : matériel ou conventions différents. Les séries sources restent séparées dans le détail."
            else if (loaded.isEmpty()) null else "Calculé : charge × répétitions des seules séries de travail dont la charge est connue, dans la même convention" +
                (if (excludedBodyweight) " (le poids du corps, inconnu ici, n'est pas compté)" else "") + ".",
            workRecords.size, preparationRecords.size)
        val initialPlan = s.initialPlan
        val changes = buildList {
            s.plan.steps.filter { it.id !in initial }.forEach { add("Ajouté pendant la séance : ${name(it)}") }
            s.plan.steps.filter { it.id in s.retired && it.id in initial }.forEach { add("Retiré ou remplacé : ${name(it)}") }
            if (initialPlan != null) {
                val before = initialPlan.steps.map { it.id }.filter { id -> s.plan.steps.any { it.id == id } }
                val after = s.plan.steps.map { it.id }.filter { it in before }
                if (before != after) add("Ordre des étapes modifié")
            }
        }
        val corrections = s.corrections.filter { it.kind == ActionKind.EDIT_RESULT.name || it.kind == ActionKind.UNDO_LAST.name ||
            it.kind == ActionKind.RESET_STEP.name || it.kind == ActionKind.RESET_SESSION.name }.map { c ->
            val at = TIME.format(Instant.ofEpochMilli(c.at).atZone(zone))
            when (c.kind) {
                ActionKind.EDIT_RESULT.name -> "$at · série corrigée"
                ActionKind.UNDO_LAST.name -> "$at · dernière série annulée"
                ActionKind.RESET_STEP.name -> "$at · étape remise à zéro"
                else -> "$at · séance recommencée"
            }
        }
        val interruptions = s.interruptions.map { "${TIME.format(Instant.ofEpochMilli(it.at).atZone(zone))} · ${interruptionFr(it.kind)}" }
        val complete = s.stage == Stage.COMPLETE
        val outcome = when {
            !closed -> "En cours"
            s.actual.isEmpty() -> if (complete) "Séance terminée sans série validée : aucun réalisé n’est déduit de la clôture."
                else "Séance arrêtée avant la première série."
            workRecords.isEmpty() && preparationRecords.size == s.actual.size ->
                "Séance ${if (complete) "terminée" else "arrêtée"} : ${s.actual.size} série${if (s.actual.size > 1) "s" else ""} de préparation ou de retour au calme validée${if (s.actual.size > 1) "s" else ""} ; aucune série de travail validée."
            complete && s.actual.size < planned -> "Séance terminée : ${s.actual.size} série${if (s.actual.size > 1) "s" else ""} validée${if (s.actual.size > 1) "s" else ""} sur $planned prévues. Les séries absentes ne sont pas déclarées réalisées."
            complete -> "Séance réalisée"
            else -> s.actual.size.let { n ->
                "Séance partiellement réalisée : ${if (n > 1) "tes $n séries faites comptent" else "ta série faite compte"}, la séance ne compte pas comme réalisée" }
        }
        return SessionReport(s.id, s.plan.name,
            DATE.format(Instant.ofEpochMilli(s.started).atZone(zone)).replaceFirstChar { it.uppercase() },
            outcome, closed, complete, duration.textFr(), lines, totals, changes, corrections, interruptions,
            timeline(s, exercises, zone))
    }

    /** Écart à la cible, seulement quand il existe et se dit en une unité claire. */
    fun delta(step: Step, r: SetResult): String? {
        if (!com.programmesport.ResultValidation.valid(r)) return "Saisie non exploitable pour un écart chiffré ; consulte la série source."
        if (step.perSide != r.perSide)
            return "Dose et charge non comparables : le réalisé et le prévu n’utilisent pas la même convention par côté."
        val loadComparable = step.load.kind == r.load.kind && step.load.equipment == r.load.equipment &&
            step.load.tare == r.load.tare && step.load.band == r.load.band
        val parts = buildList {
            if (step.reps != null && r.reps != null && r.reps != step.reps) add(signed(r.reps!! - step.reps!!) + " rép.")
            if (step.seconds != null && r.seconds != null && r.seconds != step.seconds) add(signed(r.seconds!! - step.seconds!!) + " s")
            if (step.distanceM != null && r.distanceM != null && r.distanceM != step.distanceM) add(signedDifference(r.distanceM!!, step.distanceM!!) + " m")
            val planned = step.load.kg
            val done = r.load.kg
            if (loadComparable && planned != null && done != null && done != planned)
                add(signedDifference(done, planned) + " kg")
        }
        val numeric = parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")?.let { "$it par rapport à la cible" }
        val loadNote = if (!loadComparable && (step.load.kg != null || r.load.kg != null))
            "Charge non comparable : matériel ou convention de poids différents." else null
        return listOfNotNull(numeric, loadNote).takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun signed(v: Int) = if (v > 0) "+$v" else "−${-v}"
    private fun signedDifference(actual: Double, target: Double): String {
        val delta = BigDecimal.valueOf(actual).subtract(BigDecimal.valueOf(target))
        return (if (delta.signum() > 0) "+" else "−") + delta.abs().stripTrailingZeros().toPlainString().replace('.', ',')
    }

    /** Charge × répétitions pour une série chargée connue ; la paire compte ses deux charges. */
    fun loadVolume(r: SetResult): Double? {
        if (!com.programmesport.ResultValidation.valid(r)) return null
        val reps = r.reps ?: return null
        val kg = r.load.kg ?: return null
        val sides = if (r.perSide) 2 else 1
        return when (r.load.kind) {
            LoadKind.BAR_TOTAL, LoadKind.OBJECT, LoadKind.MACHINE -> kg * reps * sides
            LoadKind.PAIR -> 2 * kg * reps * sides
            else -> null
        }?.takeIf { it.isFinite() && it >= 0.0 }
    }

    fun interruptionFr(kind: SessionInterruptionKind) = when (kind) {
        SessionInterruptionKind.TOILETS -> "toilettes"; SessionInterruptionKind.WATER -> "eau"
        SessionInterruptionKind.MACHINE_WAIT -> "attente d'une machine"; SessionInterruptionKind.DISCUSSION -> "discussion"
        SessionInterruptionKind.TRAVEL -> "déplacement"; SessionInterruptionKind.OTHER -> "autre interruption"
    }

    fun timeline(s: Session, exercises: Map<String, Exercise>, zone: ZoneId): List<TimelineEvent> {
        fun stepName(id: String?) = id?.let { sid -> s.plan.steps.find { it.id == sid }?.let { OnDemandWords.savedStepTitleFr(it, exercises[it.exercise]?.fr) } }
        val events = s.timelineActions.mapNotNull { a ->
            val name = stepName(a.step)
            val text = when (a.kind) {
                ActionKind.VALIDATE -> a.result?.let { "Série ${it.ordinal}${name?.let { n -> " de $n" } ?: ""} : ${LiveSessions.setText(it)}" }
                ActionKind.READY -> null
                ActionKind.EXTEND -> "Repos prolongé de 30 s"
                ActionKind.PAUSE -> "Pause"
                ActionKind.RESUME -> "Reprise"
                ActionKind.OCCUPIED -> "${name ?: "Étape"} remis à plus tard (matériel occupé)"
                ActionKind.RETURN -> "Retour à ${name ?: "une étape remise"}"
                ActionKind.SKIP -> "${name ?: "Étape"} non effectué"
                ActionKind.ABORT -> "Séance arrêtée"
                ActionKind.FINISH -> "Séance terminée"
                ActionKind.START_TIMER, ActionKind.PAUSE_TIMER, ActionKind.RESET_TIMER -> null
                ActionKind.UNDO_LAST -> "Dernière série annulée"
                ActionKind.RESET_STEP -> "${name ?: "Étape"} remis à zéro"
                ActionKind.RESET_SESSION -> "Séance recommencée"
                ActionKind.EDIT_RESULT -> "Série corrigée${name?.let { " ($it)" } ?: ""}"
                ActionKind.EDIT_PLAN -> "Séance adaptée"
                ActionKind.UNDO_PLAN_EDIT -> "Adaptation annulée"
            } ?: return@mapNotNull null
            TimelineEvent(Instant.ofEpochMilli(a.at), TIME.format(Instant.ofEpochMilli(a.at).atZone(zone)), text)
        } + s.interruptions.map {
            TimelineEvent(Instant.ofEpochMilli(it.at), TIME.format(Instant.ofEpochMilli(it.at).atZone(zone)),
                "Interruption notée : ${interruptionFr(it.kind)}")
        }
        val start = TimelineEvent(Instant.ofEpochMilli(s.started), TIME.format(Instant.ofEpochMilli(s.started).atZone(zone)), "Début de la séance")
        return (listOf(start) + events).sortedBy { it.at }
    }
}
