package com.programmesport.experience.programs

import com.programmesport.BenchmarkMode
import com.programmesport.HumanDuration
import com.programmesport.TestProtocol
import com.programmesport.TestResult

/*
 * « Composer une batterie » : un nom, des épreuves dans l'ordre, le repos avant chacune, une cible facultative. Pur.
 * Les règles sont celles du stockage (`SportJournalValidation.battery`) et du moteur (`AssessmentBatteryEngine` : deux
 * efforts maximaux demandent au moins 4 h de repos) : le formulaire les dit avant d'écrire, il ne les remplace pas.
 */

/** Une épreuve choisie : [restMinutes] avant elle (ignoré pour la première), [targetText] tel que tapé. */
data class TrialDraft(val protocolId: String, val restMinutes: Int = 0, val targetText: String = "")

data class BatteryDraft(val name: String = "", val trials: List<TrialDraft> = emptyList())

/** Un groupe de tests à choisir. */
data class TrialPick(val titleFr: String, val protocols: List<TestProtocol>)

/** Ce qui manque ou ne va pas, champ par champ ; [ok] seulement sans aucune erreur. */
data class BatteryCheck(val nameErrorFr: String?, val trialsErrorFr: String?, val restErrorsFr: Map<Int, String>, val targetErrorsFr: Map<Int, String>) {
    val ok: Boolean get() = nameErrorFr == null && trialsErrorFr == null && restErrorsFr.isEmpty() && targetErrorsFr.isEmpty()
}

object BatteryForm {
    const val TITLE_FR = "Composer une batterie"
    const val SUBMIT_FR = "Créer la batterie"
    const val NAME_FR = "Nom"
    const val TRIALS_FR = "Épreuves, dans l'ordre"
    const val PICK_FR = "Ajouter une épreuve"
    const val FIRST_REST_FR = "Première épreuve : elle commence par sa préparation."
    const val TARGET_FR = "Cible personnelle (facultatif)"
    /** Choix de repos avant une épreuve, en minutes : « Le lendemain » = 24 h. */
    val REST_CHOICES = listOf(0, 5, 10, 15, 30, 240, 1440)
    private const val MAX_REST = 240

    fun restChoiceFr(m: Int): String = when (m) {
        0 -> "Aucun"
        1440 -> "Le lendemain"
        else -> HumanDuration.minutes(m.toLong())
    }

    /** Tests guidés du pack, en deux groupes, dans l'ordre de Programmes. */
    fun picks(protocols: List<TestProtocol>): List<TrialPick> {
        val guided = protocols.filter { it.guided != null }
        val run = guided.filter { it.guided!!.mode in setOf(BenchmarkMode.SHUTTLE, BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME) }
        return listOf(TrialPick("Course et terrain", run), TrialPick("Force et gainage", guided - run.toSet())).filter { it.protocols.isNotEmpty() }
    }

    /** L'unité de la cible, dite à côté du champ. Luc Léger : le total de navettes, la valeur que le test enregistre. */
    fun targetUnitFr(p: TestProtocol): String = when (p.guided?.mode) {
        BenchmarkMode.RUN_TIME -> "temps, comme 25:00"
        BenchmarkMode.HOLD -> "secondes"
        BenchmarkMode.RUN_DISTANCE -> "mètres"
        BenchmarkMode.SHUTTLE -> "navettes au total"
        BenchmarkMode.MAX_REPS, BenchmarkMode.FIXED_REPS -> "répétitions"
        null -> p.unit
    }

    /** « 25:00 » ou « 1:45:00 » pour un temps ; un nombre positif sinon (virgule acceptée). Vide = pas de cible. */
    fun parseTarget(p: TestProtocol, text: String): Double? {
        val t = text.trim()
        if (t.isEmpty()) return null
        if (p.guided?.mode == BenchmarkMode.RUN_TIME) {
            val parts = t.split(':')
            if (parts.size !in 2..3 || parts.any { it.isEmpty() || it.any { c -> !c.isDigit() } }) return null
            val n = parts.map { it.toLong() }
            if (n.drop(1).any { it >= 60 }) return null
            val s = n.fold(0L) { acc, v -> acc * 60 + v }
            return s.takeIf { it > 0 }?.toDouble()
        }
        val v = t.replace(',', '.').toDoubleOrNull() ?: return null
        val whole = p.guided?.mode in setOf(BenchmarkMode.MAX_REPS, BenchmarkMode.FIXED_REPS, BenchmarkMode.SHUTTLE)
        return v.takeIf { it.isFinite() && it > 0 && (!whole || it % 1.0 == 0.0) }
    }

    fun check(draft: BatteryDraft, protocols: List<TestProtocol>): BatteryCheck {
        val byId = protocols.associateBy { it.id }
        val name = when {
            draft.name.isBlank() -> "Donnez un nom à la batterie."
            draft.name.trim().length > 200 -> "200 caractères au plus."
            else -> null
        }
        val trials = when {
            draft.trials.isEmpty() -> "Choisissez au moins une épreuve."
            draft.trials.any { byId[it.protocolId]?.guided == null } -> "Une épreuve n'est pas un test guidé du catalogue."
            else -> null
        }
        // Même règle que le moteur : une épreuve maximale après une épreuve maximale demande au moins 4 h de repos déclaré.
        val rest = draft.trials.withIndex().filter { (i, t) ->
            i > 0 && byId[t.protocolId]?.let(Batteries::isMaximal) == true && t.restMinutes < MAX_REST &&
                draft.trials.take(i).any { byId[it.protocolId]?.let(Batteries::isMaximal) == true }
        }.associate { (i, _) -> i to "Après un effort maximal, prévoyez au moins 4 h de repos : choisissez « 4 h » ou « Le lendemain »." }
        val targets = draft.trials.withIndex().filter { (_, t) -> t.targetText.isNotBlank() && byId[t.protocolId]?.let { parseTarget(it, t.targetText) } == null }
            .associate { (i, t) -> i to if (byId[t.protocolId]?.guided?.mode == BenchmarkMode.RUN_TIME) "Indiquez un temps comme 25:00, ou laissez vide."
                else "Indiquez un nombre positif, ou laissez vide." }
        return BatteryCheck(name, trials, rest, targets)
    }

    /** La batterie à écrire ; appeler seulement si [check] est [BatteryCheck.ok]. */
    fun build(draft: BatteryDraft, protocols: List<TestProtocol>, id: String, itemId: (Int) -> String, now: Long): Battery2027 {
        val byId = protocols.associateBy { it.id }
        val items = draft.trials.mapIndexed { i, t ->
            val target = byId[t.protocolId]?.let { parseTarget(it, t.targetText) }?.let { BatteryTarget2027(t.protocolId, it) }
            BatteryItem2027(itemId(i), t.protocolId, i + 1, if (i == 0) 0 else t.restMinutes, target)
        }
        return Battery2027(id, draft.name.trim(), items, Battery2027.Status.PLANNED, now)
    }

    fun toggle(draft: BatteryDraft, protocolId: String): BatteryDraft =
        if (draft.trials.any { it.protocolId == protocolId }) draft.copy(trials = draft.trials.filterNot { it.protocolId == protocolId })
        else draft.copy(trials = draft.trials + TrialDraft(protocolId, restMinutes = if (draft.trials.isEmpty()) 0 else 10))

    fun move(draft: BatteryDraft, index: Int, by: Int): BatteryDraft {
        val to = index + by
        if (index !in draft.trials.indices || to !in draft.trials.indices) return draft
        val list = draft.trials.toMutableList()
        val moved = list.removeAt(index)
        list.add(to, moved)
        return draft.copy(trials = list)
    }

    fun edit(draft: BatteryDraft, index: Int, change: (TrialDraft) -> TrialDraft): BatteryDraft =
        draft.copy(trials = draft.trials.mapIndexed { i, t -> if (i == index) change(t) else t })
}

/**
 * Réducteur EN MÉMOIRE du prototype : applique une intention à la batterie affichée, comme le journal le ferait, pour
 * que la page montre l'effet. Il ne recalcule PAS les blocages du moteur (le prototype garde ceux du départ, et l'écran le
 * dit). En produit, Codex écrit dans le journal puis rappelle `AssessmentBatteryEngine.build` ; ce réducteur ne sert pas.
 * [BatteryIntent.Undo] se résout chez l'hôte, qui garde l'état d'avant.
 */
object BatteryPrototype {
    /** Une batterie tout juste composée : aucune épreuve faite, aucun blocage connu (le moteur n'est pas appelé). */
    fun created(b: Battery2027, base: BatteryInput2027): BatteryInput2027 {
        val protocols = base.protocols.associateBy { it.id }
        val stages = b.items.sortedBy { it.order }.mapNotNull { i ->
            protocols[i.protocolId]?.let { BatteryStage2027(i.id, it, "", emptyList(), emptyList(), i.restMinutesBefore) }
        }
        val reviews = b.items.sortedBy { it.order }.map { BatteryReview2027(it.id, it.protocolId, null, missing = true, targetDelta = null) }
        return base.copy(report = BatteryReport2027(b, stages, reviews), resumedAt = null)
    }

    /** [result] : le résultat de démonstration noté à la place du test guidé, pour [BatteryIntent.Prepare]. */
    fun reduce(input: BatteryInput2027, intent: BatteryIntent, result: TestResult? = null): BatteryInput2027 {
        val b = input.report.battery
        fun status(s: Battery2027.Status) = input.copy(report = input.report.copy(battery = b.copy(status = s)))
        return when (intent) {
            is BatteryIntent.Interrupt -> status(Battery2027.Status.PARTIAL)
            is BatteryIntent.Resume -> status(Battery2027.Status.IN_PROGRESS).copy(resumedAt = input.now)
            is BatteryIntent.Stop -> status(Battery2027.Status.ABANDONED)
            is BatteryIntent.RemoveTrial -> {
                val items = b.items.filterNot { it.id == intent.itemId }.sortedBy { it.order }.mapIndexed { i, it -> it.copy(order = i + 1) }
                input.copy(report = input.report.copy(battery = b.copy(items = items), reviews = input.report.reviews.filterNot { it.itemId == intent.itemId }))
            }
            is BatteryIntent.Prepare -> {
                val r = result ?: return input
                val item = b.items.first { it.id == intent.itemId }
                val p = input.protocols.first { it.id == item.protocolId }
                val target = item.target ?: b.personalTargets[item.protocolId]
                // Même orientation que l'écran : un temps de course se vise par en dessous.
                val lower = target?.lowerIsBetter ?: (p.guided?.mode == BenchmarkMode.RUN_TIME)
                val delta = target?.let { if (lower) it.value - r.value else r.value - it.value }
                val reviews = input.report.reviews.map {
                    if (it.itemId != item.id) it else it.copy(result = r, missing = false, targetDelta = delta, attemptedAt = r.at, resultDeleted = false)
                }
                val allDone = b.items.all { i -> reviews.any { it.itemId == i.id && !it.missing } }
                // `recordBatteryResult` passe la batterie en cours ; Codex la déclare faite après la dernière épreuve.
                val next = if (allDone) Battery2027.Status.COMPLETED else Battery2027.Status.IN_PROGRESS
                input.copy(report = input.report.copy(battery = b.copy(status = next), reviews = reviews), now = maxOf(input.now, r.at),
                    resumedAt = if (b.status == Battery2027.Status.PARTIAL) r.at else input.resumedAt)
            }
            else -> input
        }
    }

    /** Ce qu'un reçu dit après l'effet ; `null` = pas de reçu (navigation). [undoable] faux = rien à annuler. */
    fun receipt(before: BatteryInput2027, after: BatteryInput2027, intent: BatteryIntent): Pair<String, Boolean>? = when (intent) {
        is BatteryIntent.Create -> "Batterie créée" to true
        is BatteryIntent.Interrupt -> "Batterie interrompue" to true
        is BatteryIntent.Resume -> "Batterie reprise" to true
        is BatteryIntent.Stop -> "Batterie arrêtée" to false
        is BatteryIntent.RemoveTrial -> "Épreuve retirée de la batterie" to false
        is BatteryIntent.Prepare -> {
            val item = after.report.battery.items.first { it.id == intent.itemId }
            val p = after.protocols.first { it.id == item.protocolId }
            val r = after.report.reviews.first { it.itemId == item.id }.result
            if (r == null || before.report.reviews.firstOrNull { it.itemId == item.id }?.result == r) null
            else {
                val pos = after.report.battery.items.sortedBy { it.order }.indexOfFirst { it.id == item.id } + 1
                (if (after.report.battery.status == Battery2027.Status.COMPLETED) "Batterie faite. " else "") +
                    "Épreuve $pos notée : ${ProgramsHub.value(p, r.value)}" to false
            }
        }
        else -> null
    }
}
