package com.programmesport.experience.training

import com.programmesport.ActionKind
import com.programmesport.BenchmarkMode
import com.programmesport.BenchmarkPlanning
import com.programmesport.Block
import com.programmesport.Exercise
import com.programmesport.ExerciseLoad
import com.programmesport.ExerciseProgress
import com.programmesport.HumanDuration
import com.programmesport.Input
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Pack
import com.programmesport.Session
import com.programmesport.WorkReference
import com.programmesport.SessionInterruptionKind
import com.programmesport.SetResult
import com.programmesport.Stage
import com.programmesport.Step
import com.programmesport.number
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Durée d'une séance telle qu'on peut la prouver. L'hôte la fournit : avec le temps mesuré du
 * runtime Work (horloge monotone, pauses séparées) quand il existe, sinon l'écart entre début et fin
 * sur l'horloge civile — qui **inclut** les pauses et le dit — ou rien.
 */
sealed interface DurationView {
    data class Measured(val activeMillis: Long, val pausedMillis: Long?) : DurationView
    data class Elapsed(val millis: Long) : DurationView
    data class Unknown(val reasonFr: String) : DurationView
}

fun DurationView.textFr(): String = when (this) {
    is DurationView.Measured -> HumanDuration.seconds(activeMillis / 1000) + " d'effort mesuré" +
        (pausedMillis?.takeIf { it >= 1000 }?.let { " · ${HumanDuration.seconds(it / 1000)} de pause" } ?: "")
    is DurationView.Elapsed -> HumanDuration.seconds(millis / 1000) + " du début à la fin, pauses comprises"
    is DurationView.Unknown -> "Durée inconnue : ${SessionClockWording.humanize(reasonFr)}"
}

enum class LineStatus { COMPLETE, PARTIAL, NOT_DONE, PENDING, RETIRED, LIVE, UPCOMING }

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
    /** Calculé (somme charge × répétitions des séries chargées connues) ; `null` sans série chargée. */
    val loadVolumeKg: Double?,
    val volumeNoteFr: String?,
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
    /** Prise de repères seulement (CV-TESTS-3) : ce qu'elle ouvre pour le test, ou pourquoi elle ne l'ouvre pas. */
    val marker: MarkerLine? = null,
    /** « Prévu : ≈ 48 min » : la durée de l'aperçu (`PlanDurations`) pour la séance commencée, à côté du temps réel. */
    val plannedFr: String = "",
)

data class TimelineEvent(val at: Instant, val timeFr: String, val textFr: String)

/**
 * Ce que le moteur dit du repère construit par une prise de repères (décision CV-TESTS-3, convergence du 18 octobre
 * 2026). Le verrou réel du test est `BenchmarkPlanning.reference` (engine-core `BenchmarkEngine.kt:7-19`) : exposition au
 * poids du corps de moins de 7 jours, contexte normal ou d'étalonnage, `WorkReference.issues` vide, répétitions notées.
 * La promesse fondée sur `FirstAssessment.StrictTestGate` (aucun écran ne l'appelle) n'est plus faite.
 *
 * Adaptateur : [MarkerVerdicts.of] appelle le moteur et remplit ces champs ; Work le branche au bilan
 * (`TrainingRecapHost` : `MarkerVerdicts.of(vm.pack, state.input(vm.pack), s)`), sans calcul de plus.
 */
data class MarkerVerdict2027(
    /** Le test que le repère prépare (`TestProtocol.id`), jamais affiché. */
    val protocolId: String,
    /** Instant du repère retenu (`ExerciseExposure.at`) ; `null` = non retenu. */
    val retainedAt: Long?,
    /** Raisons du moteur, telles quelles (`WorkReference.issues(e, effortReference = 6.0)`), quand il n'est pas retenu. */
    val engineIssues: List<String> = emptyList(),
    /** Conditions de `BenchmarkPlanning.reference` que `WorkReference` ne dit pas. */
    val causes: Set<MarkerCause> = emptySet(),
)

/** Ce qui écarte un repère hors de `WorkReference.issues` (même lecture que `BenchmarkPlanning.reference`). */
enum class MarkerCause { NO_BODYWEIGHT_SETS, LIGHT_CONTEXT, REPS_MISSING }

/** La ligne du bilan : [retained] faux = à refaire ; [protocolId] sert au bouton « Préparer le test » de l'hôte. */
data class MarkerLine(val protocolId: String, val retained: Boolean, val textFr: String, val actionFr: String)

object MarkerVerdicts {
    private const val DAY = 86_400_000L
    /** Durée de validité d'un repère pour le test (`BenchmarkPlanning.reference` : `7L * 86400000`). */
    const val VALID_DAYS = 7
    private val DAY_MONTH = DateTimeFormatter.ofPattern("MMMM", Locale.FRANCE)

    /**
     * Le verdict d'une prise de repères (`Plan.id` « first-markers-… », `FirstAssessment.build`) terminée, lu à sa fin
     * dans le journal [input] (activités comprises) : `null` pour toute autre séance ou une séance encore ouverte.
     */
    fun of(pack: Pack, input: Input, s: Session): MarkerVerdict2027? {
        if (!s.plan.id.startsWith("first-markers-")) return null
        val at = s.finished ?: return null
        val main = s.plan.steps.firstOrNull { it.block == Block.MAIN } ?: return null
        val protocol = pack.tests.firstOrNull { it.guided?.exercise == main.exercise && it.guided?.mode == BenchmarkMode.MAX_REPS }
            ?: return null
        // L'activité d'une séance guidée porte l'identifiant de la séance (`SessionReducer.activity`).
        val reference = BenchmarkPlanning(pack, at).reference(protocol, input)
        if (reference != null && reference.activity == s.id) return MarkerVerdict2027(protocol.id, reference.at)
        val own = ExerciseProgress.exposures(input.activities, main.exercise, at)
            .filter { it.key == ExerciseLoad(Load(LoadKind.BODYWEIGHT), false) && it.activity == s.id }.lastOrNull()
            ?: return MarkerVerdict2027(protocol.id, null, causes = setOf(MarkerCause.NO_BODYWEIGHT_SETS))
        val contexts = setOf("normal", "calibration")
        val causes = buildSet {
            if (own.activityContext !in contexts || own.sets.any { it.context !in contexts }) add(MarkerCause.LIGHT_CONTEXT)
            if (own.sets.any { it.reps == null }) add(MarkerCause.REPS_MISSING)
        }
        return MarkerVerdict2027(protocol.id, null, WorkReference.issues(own, effortReference = 6.0), causes)
    }

    /**
     * « Repère retenu : vous pouvez préparer le test de tractions jusqu'au 25 octobre. » ; passé ce jour : « Repère
     * retenu le 18 octobre, valable 7 jours : refaites une prise de repères pour préparer le test. » ; sinon « Repère non
     * retenu : repos plus long que prévu. Refaites la prise de repères pour préparer le test. » (deux raisons au plus).
     */
    fun line(v: MarkerVerdict2027, now: Long, zone: ZoneId): MarkerLine {
        val again = "Refaites la prise de repères pour préparer le test."
        val retainedAt = v.retainedAt
        if (retainedAt != null) {
            val until = Instant.ofEpochMilli(retainedAt + VALID_DAYS * DAY - 1).atZone(zone).toLocalDate()
            return if (now < retainedAt + VALID_DAYS * DAY)
                MarkerLine(v.protocolId, true, "Repère retenu : vous pouvez préparer ${testFr(v.protocolId)} jusqu'au ${dayFr(until)}.",
                    "Préparer ${testFr(v.protocolId)}")
            else MarkerLine(v.protocolId, false, "Repère retenu le ${dayFr(Instant.ofEpochMilli(retainedAt).atZone(zone).toLocalDate())}, " +
                "valable $VALID_DAYS jours : refaites une prise de repères pour préparer le test.", "Refaire la prise de repères")
        }
        val reasons = (v.causes.sortedBy { it.ordinal }.map(::causeFr) + v.engineIssues.map(::issueFr)).distinct()
        val known = reasons.filterNotNull()
        val unknown = v.engineIssues.filter { issueFr(it) == null }
        val text = when {
            known.isNotEmpty() -> "Repère non retenu : ${known.take(2).joinToString(" et ")}. $again"
            unknown.isNotEmpty() -> "Repère non retenu. Le moteur indique : « ${unknown.first().trim().trimEnd('.')} ». $again"
            else -> "Repère non retenu. $again"
        }
        return MarkerLine(v.protocolId, false, text, "Refaire la prise de repères")
    }

    /** Le test nommé dans une phrase ; un test inconnu de cette table garde une forme neutre. */
    fun testFr(protocolId: String): String = when (protocolId) {
        "pullup_max" -> "le test de tractions"
        "pushup_max" -> "le test de pompes"
        "pushup_120" -> "le test de pompes en 2 minutes"
        "dips_max" -> "le test de dips"
        "hang_max" -> "le test de suspension"
        "plank_120" -> "le test de gainage"
        else -> "le test"
    }

    private fun causeFr(c: MarkerCause): String = when (c) {
        MarkerCause.NO_BODYWEIGHT_SETS -> "aucune série au poids du corps notée"
        MarkerCause.LIGHT_CONTEXT -> "séance notée allégée, avec douleur ou maladie"
        MarkerCause.REPS_MISSING -> "répétitions non notées"
    }

    /** Les raisons connues de `WorkReference.issues` (engine-core `WorkReference.kt`), en mots courts ; `null` sinon. */
    fun issueFr(engine: String): String? {
        val t = engine.trim()
        return when {
            t.startsWith("Contexte allégé, douleur ou maladie") -> "séance notée allégée, avec douleur ou maladie"
            t.startsWith("Matériel, charge ou prescription différents") -> "séance différente de celle prévue"
            t.startsWith("Toutes les séries de travail prévues ne sont pas renseignées") -> "une série prévue n'a pas été faite"
            t.startsWith("Technique maîtrisée à confirmer") -> "technique non confirmée sur chaque série"
            t.startsWith("Repos réel supérieur au repos prescrit") -> "repos plus long que prévu"
            t.startsWith("Dose de travail incomplète") -> "moins de répétitions que prévu"
            t.startsWith("RIR réel manquant") -> "répétitions en réserve non notées"
            t.startsWith("Marge insuffisante") -> Regex("au moins (\\d+) répétitions").find(t)?.groupValues?.get(1)
                ?.let { "moins de $it répétitions gardées en réserve" } ?: "pas assez de répétitions gardées en réserve"
            t.startsWith("Effort réel inconnu ou supérieur") -> "effort non noté ou plus dur que prévu"
            t.startsWith("Prescription de référence absente") -> "séance sans prescription comparable"
            else -> null
        }
    }

    /** « 25 octobre », « 1er novembre ». */
    fun dayFr(d: java.time.LocalDate): String = (if (d.dayOfMonth == 1) "1er" else "${d.dayOfMonth}") + " " + DAY_MONTH.format(d)
}

object TrainingReports {
    private val DATE = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)

    /**
     * [marker] : verdict d'une prise de repères ([MarkerVerdicts.of]) ; sa ligne se lit à [now] (un repère retenu
     * expire après [MarkerVerdicts.VALID_DAYS] jours : relu depuis l'historique, le bilan le dit).
     */
    fun of(s: Session, exercises: Map<String, Exercise>, duration: DurationView, zone: ZoneId,
        marker: MarkerVerdict2027? = null, now: Long = s.finished ?: s.started, words: SessionWords = SessionWords()): SessionReport {
        val initial = (s.initialPlan ?: s.plan).steps.map { it.id }.toSet()
        val corrected = s.corrections.mapNotNull { c -> c.target.takeIf { c.kind == ActionKind.EDIT_RESULT.name } }.toSet()
        // Les mêmes noms que l'aperçu et la séance vivante (CV-SEANCE-8).
        fun name(step: Step) = words.stepFr(step, s.plan.steps, exercises[step.exercise])
        val closed = s.finished != null
        val lines = s.plan.steps.map { step ->
            val results = s.actual.filter { it.step == step.id }.sortedBy { it.ordinal }
            val status = when {
                step.id in s.retired -> LineStatus.RETIRED
                step.id in s.done -> LineStatus.COMPLETE
                step.id in s.skipped -> if (results.isEmpty()) LineStatus.NOT_DONE else LineStatus.PARTIAL
                step.id in s.pending -> if (closed) LineStatus.NOT_DONE else LineStatus.PENDING
                results.isNotEmpty() -> if (closed) LineStatus.PARTIAL else LineStatus.LIVE
                step.id == s.current && !closed -> LineStatus.LIVE
                else -> if (closed) LineStatus.NOT_DONE else LineStatus.UPCOMING
            }
            val statusFr = when (status) {
                LineStatus.COMPLETE -> "Fait · ${results.size} sur ${step.sets}"
                LineStatus.PARTIAL -> "Partiel · ${results.size} sur ${step.sets}"
                LineStatus.NOT_DONE -> "Non fait"
                LineStatus.PENDING -> "Remis à plus tard"
                LineStatus.RETIRED -> if (results.isEmpty()) "Retiré pendant la séance" else "Remplacé · ${results.size} série${if (results.size > 1) "s" else ""} conservée${if (results.size > 1) "s" else ""}"
                LineStatus.LIVE -> "En cours · ${results.size} sur ${step.sets}"
                LineStatus.UPCOMING -> "À venir"
            }
            // « Prévu » : la ligne entière de l'aperçu (`Prescription.lineFr`), mot pour mot.
            val p = words.prescription(step, exercises[step.exercise])
            ReportLine(step.id, step.exercise, name(step), step.block, LiveSessions.blockFr(step.block),
                p.lineFr,
                status, statusFr, results.map { SetCompare(it.id, it.ordinal, LiveSessions.setText(it, exercises[step.exercise]?.type), delta(step, it), it.id in corrected) },
                step.id !in initial,
                step.prepares?.let { id -> s.plan.steps.find { it.id == id }?.let(::name) })
        }
        val planned = s.plan.steps.filter { it.id !in s.retired }.sumOf { it.sets } + s.actual.count { it.step in s.retired }
        // Le volume ne compte que le travail : échauffement, échauffement spécifique et retour au calme en sont exclus.
        val preparations = s.plan.steps.filter { it.prepares != null }.map { it.id }.toSet()
        val loaded = s.actual.filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) && it.step !in preparations }
            .mapNotNull(::loadVolume)
        val excludedBodyweight = s.actual.any { it.load.kind == LoadKind.BODYWEIGHT_PLUS && it.reps != null }
        val totals = ReportTotals(s.actual.size, planned, loaded.takeIf { it.isNotEmpty() }?.sum(),
            if (loaded.isEmpty()) null else "Calculé : charge × répétitions des séries de travail chargées" +
                (if (excludedBodyweight) " (le poids du corps, inconnu ici, n'est pas compté)" else "") + ".")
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
        // Vocabulaire du journal (ActivityOutcome) : la séance arrêtée dit si ses séries comptent, et qu'elle-même ne compte pas.
        val outcome = if (!closed) "En cours" else when (TrainingHome.outcome(s)) {
            com.programmesport.experience.journal.ActivityOutcome.COMPLETED -> "Séance réalisée"
            com.programmesport.experience.journal.ActivityOutcome.PARTIAL -> s.actual.size.let { n ->
                "Séance partiellement réalisée : ${if (n > 1) "vos $n séries faites comptent" else "votre série faite compte"}, la séance ne compte pas comme réalisée" }
            else -> "Séance abandonnée : aucune série faite, rien n'est compté ni à rattraper"
        }
        return SessionReport(s.id, words.titleFr(s.plan),
            DATE.format(Instant.ofEpochMilli(s.started).atZone(zone)).replaceFirstChar { it.uppercase() },
            outcome, closed, complete, duration.textFr(), lines, totals, changes, corrections, interruptions,
            timeline(s, exercises, zone, words), marker?.takeIf { closed }?.let { MarkerVerdicts.line(it, now, zone) },
            "Prévu : ${PlanDurations.approxFr(s.initialPlan ?: s.plan)}")
    }

    /** Écart à la cible, seulement quand il existe et se dit en une unité claire. */
    fun delta(step: Step, r: SetResult): String? {
        val parts = buildList {
            if (step.reps != null && r.reps != null && r.reps != step.reps) add(signed(r.reps!! - step.reps!!) + " rép.")
            if (step.seconds != null && r.seconds != null && r.seconds != step.seconds) add(signed(r.seconds!! - step.seconds!!) + " s")
            if (step.distanceM != null && r.distanceM != null && r.distanceM != step.distanceM) add(signed(r.distanceM!! - step.distanceM!!) + " m")
            val planned = step.load.kg
            val done = r.load.kg
            if (planned != null && done != null && kotlin.math.abs(done - planned) > 1e-9) add(signed(done - planned) + " kg")
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")?.let { "$it par rapport à la cible" }
    }

    private fun signed(v: Int) = if (v > 0) "+$v" else "−${-v}"
    private fun signed(v: Double) = if (v > 0) "+${number(v)}" else "−${number(-v)}"

    /** Charge × répétitions pour une série chargée connue ; la paire compte ses deux charges. */
    fun loadVolume(r: SetResult): Double? {
        val reps = r.reps ?: return null
        val kg = r.load.kg ?: return null
        val sides = if (r.perSide) 2 else 1
        return when (r.load.kind) {
            LoadKind.BAR_TOTAL, LoadKind.OBJECT, LoadKind.MACHINE -> kg * reps * sides
            LoadKind.PAIR -> 2 * kg * reps * sides
            else -> null
        }
    }

    fun interruptionFr(kind: SessionInterruptionKind) = when (kind) {
        SessionInterruptionKind.TOILETS -> "toilettes"; SessionInterruptionKind.WATER -> "eau"
        SessionInterruptionKind.MACHINE_WAIT -> "attente d'une machine"; SessionInterruptionKind.DISCUSSION -> "discussion"
        SessionInterruptionKind.TRAVEL -> "déplacement"; SessionInterruptionKind.OTHER -> "autre interruption"
    }

    fun timeline(s: Session, exercises: Map<String, Exercise>, zone: ZoneId, words: SessionWords = SessionWords()): List<TimelineEvent> {
        fun stepName(id: String?) = id?.let { sid -> s.plan.steps.find { it.id == sid }?.let { words.stepFr(it, s.plan.steps, exercises[it.exercise]) } }
        val events = s.timelineActions.mapNotNull { a ->
            val name = stepName(a.step)
            val text = when (a.kind) {
                ActionKind.VALIDATE -> a.result?.let { "Série ${it.ordinal}${name?.let { n -> " de $n" } ?: ""} : ${LiveSessions.setText(it, exercises[it.exercise]?.type)}" }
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
