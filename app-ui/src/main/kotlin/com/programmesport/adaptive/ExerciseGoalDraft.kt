package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.*
import java.util.UUID

/** Presentation draft only. Text stays in the caller's volatile registry, not in a journal or Bundle. */
internal class ExerciseGoalDraft(val old: Goal?, seed: ExerciseGoalSpec?, val pack: Pack, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()) {
    val civilTime = GoalFormCivilTime(zone)
    private val newId = UUID.randomUUID().toString()
    private val created = System.currentTimeMillis()
    val existing = old?.exerciseTarget ?: seed?.takeIf { old == null && pack.exercises.any { e -> e.id == it.exercise } }
    var query by mutableStateOf("")
    var exerciseId by mutableStateOf(existing?.exercise.orEmpty())
    var name by mutableStateOf(old?.name.orEmpty())
    var measure by mutableStateOf(existing?.measure?.name.orEmpty())
    var loadKind by mutableStateOf(existing?.load?.kind?.name.orEmpty())
    var gear by mutableStateOf(existing?.load?.equipment.orEmpty())
    var kg by mutableStateOf(existing?.load?.kg?.let(ObservationFormValues::editableValue).orEmpty())
    var band by mutableStateOf(existing?.load?.band.orEmpty())
    var reps by mutableStateOf(existing?.reps?.toString().orEmpty())
    var window by mutableStateOf(existing?.windowSeconds?.toString().orEmpty())
    var target by mutableStateOf(old?.target?.let(ObservationFormValues::editableValue).orEmpty())
    var withoutTarget by mutableStateOf(old != null && old.target == null || old == null && seed != null)
    var side by mutableStateOf(existing?.perSide?.toString().orEmpty())
    var priority by mutableStateOf(ProgrammingPriority.from(old?.priority ?: 1.0).weight.toString())
    var due by mutableStateOf(old?.deadline?.let(civilTime::deadline).orEmpty())
    var status by mutableStateOf(old?.status?.name ?: "ACTIVE")
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var discard by mutableStateOf(false)
    private val targets = mutableMapOf<String, String>()
    private val loads = mutableMapOf<String, Pair<String, String>>()
    private val equipmentByKind = mutableMapOf<String, String>()
    private val initial = signature()

    val exercise get() = pack.exercises.singleOrNull { it.id == exerciseId }
    val selectedMeasure get() = GoalMeasure.entries.firstOrNull { it.name == measure }
    val kind get() = LoadKind.entries.firstOrNull { it.name == loadKind }
    val changed get() = signature() != initial
    private fun signature() = listOf(exerciseId, name, measure, loadKind, gear, kg, band, reps, window,
        target, withoutTarget.toString(), side, priority, due, status)
    private fun targetKey() = "$exerciseId|$measure|$side|$loadKind|$gear"
    private fun loadKey() = "$exerciseId|$loadKind|$gear"
    private fun retain() { targets[targetKey()] = target; loads[loadKey()] = kg to band; equipmentByKind["$exerciseId|$loadKind"] = gear }
    private fun restoreTarget() { target = targets[targetKey()].orEmpty(); error = null }
    fun updateTarget(value: String) { target = value; targets[targetKey()] = value; error = null }

    fun selectExercise(id: String) {
        if (id == exerciseId) return
        retain(); exerciseId = id
        // No default pull-up, dose, load convention or equipment inferred from the catalogue.
        measure = ""; loadKind = ""; gear = ""; kg = ""; band = ""; reps = ""; window = ""; target = ""
        side = if (exercise?.unilateral == true) "" else "false"
        notice = "Choisis la quantité à suivre pour ce mouvement. Les anciennes valeurs n’ont pas été converties."
        error = null
    }
    fun selectMeasure(value: String) {
        if (measure == value) return
        retain(); measure = value; restoreTarget()
        notice = "La cible de chaque type reste séparée. Aucune répétition, durée ou distance n’est convertie."
    }
    fun selectKind(value: String) {
        if (loadKind == value) return
        retain(); loadKind = value; gear = equipmentByKind["$exerciseId|$value"].orEmpty()
        val kept = loads[loadKey()]; kg = kept?.first.orEmpty(); band = kept?.second.orEmpty()
        restoreTarget()
        notice = "La nouvelle façon de compter la charge garde ses propres valeurs. Aucun total n’a été divisé ou multiplié."
    }
    fun selectEquipment(id: String) {
        if (gear == id) return
        retain(); gear = id
        val kept = loads[loadKey()]; kg = kept?.first.orEmpty(); band = kept?.second.orEmpty()
        restoreTarget()
        notice = "Le matériel de référence a changé. Les charges des matériels restent séparées."
    }
    fun selectSide(value: String) {
        if (side == value) return
        retain(); side = value; restoreTarget()
        notice = "Une quantité par côté et une quantité pour le mouvement entier restent distinctes."
    }

    fun goal(inventory: List<Equipment>, now: Long = System.currentTimeMillis()): Goal {
        val movement = requireNotNull(exercise) { "Choisis un exercice du catalogue." }
        val quantity = requireNotNull(selectedMeasure) { "Choisis la quantité à suivre." }
        val convention = requireNotNull(kind) { "Choisis comment compter la charge." }
        val amount = if (withoutTarget) null else requireNotNull(decimal(target)) { "Renseigne la cible ou choisis le suivi sans cible chiffrée." }
        require(amount == null || amount > 0) { "La cible doit être positive." }
        val perSide = requireNotNull(side.toBooleanStrictOrNull()) { "Précise si la quantité est comptée par côté." }
        val known = (inventory + pack.equipment).distinctBy { it.id }.singleOrNull { it.id == gear }
        val retained = existing?.load?.takeIf { it.kind == convention && it.equipment.orEmpty() == gear }
        val requiresMaterial = convention in setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.MACHINE, LoadKind.EQUIPMENT_UNKNOWN)
        require(!requiresMaterial || known != null || retained != null) { "Choisis le matériel de référence." }
        require(known == null || convention == LoadKind.EQUIPMENT_UNKNOWN || known.kind == convention) { "Ce matériel utilise une autre façon de compter la charge." }
        val load = when (convention) {
            LoadKind.BODYWEIGHT -> retained ?: Load(convention)
            LoadKind.BAND -> {
                require(band.isNotBlank()) { "Précise l’élastique utilisé." }
                retained?.takeIf { it.band == band } ?: Load(convention, equipment = gear.takeIf(String::isNotBlank), band = band.trim())
            }
            LoadKind.EQUIPMENT_UNKNOWN -> retained ?: Load(convention, equipment = gear)
            else -> {
                val declaredKg = if (quantity == GoalMeasure.LOAD && !withoutTarget) {
                    // Legacy LOAD.kg is comparison metadata, never a measured baseline. Keep it
                    // verbatim on an existing convention; a new convention uses the explicit target.
                    retained?.kg?.takeIf { existing?.measure == GoalMeasure.LOAD } ?: amount
                } else decimal(kg)
                require(declaredKg != null) { "Renseigne la charge et son unité." }
                val tare = if (convention == LoadKind.ADDED_UNKNOWN_TARE) null else if (retained != null) retained.tare else known?.tare
                retained?.copy(kg = declaredKg, tare = tare) ?: Load(convention, declaredKg, gear.takeIf(String::isNotBlank), tare)
            }
        }
        val repetitions = if (quantity == GoalMeasure.LOAD) requireNotNull(reps.toIntOrNull()) { "Renseigne les répétitions de la série de référence." } else null
        val timed = if (quantity in setOf(GoalMeasure.REPS, GoalMeasure.DENSITY) && window.isNotBlank())
            requireNotNull(window.toIntOrNull()) { "La fenêtre doit être un nombre entier de secondes." } else null
        val spec = ExerciseGoalSpec(exerciseId, quantity, load, repetitions, timed, perSide)
        require(spec.valid()) { if (quantity == GoalMeasure.LOAD && convention in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND, LoadKind.ADDED_UNKNOWN_TARE, LoadKind.EQUIPMENT_UNKNOWN))
            "Pour suivre des kg, choisis un lest ou un matériel dont la charge totale est connue." else "Vérifie la charge, le matériel, les répétitions et la fenêtre chronométrée." }
        require(spec.acceptsTarget(amount)) { "La cible doit correspondre à l’unité choisie et respecter le poids de la barre ; les répétitions doivent être entières." }
        val sameQuantity = existing?.exercise == exerciseId && existing?.measure == quantity
        val quality = if (existing?.exercise == exerciseId && old != null) old.quality else movement.direct.sorted().firstOrNull() ?: movement.transfers.maxByOrNull { it.value }?.key
        val base = old ?: Goal(newId, movement.fr, quality, "exercise_${movement.id}_${quantity.name.lowercase()}",
            null, quantity.unit, 1.0, null, GoalStatus.ACTIVE, created, now)
        val deadline = if (old != null && due == old.deadline?.let(civilTime::deadline).orEmpty()) old.deadline else civilTime.parseDeadline(due)
        val savedPriority = if (old != null && priority == ProgrammingPriority.from(old.priority).weight.toString()) old.priority else priority.toDouble()
        val sameComparison = existing == spec
        return base.copy(name = name.trim().ifBlank { movement.fr }, quality = quality,
            metric = if (sameQuantity && old != null) old.metric else "exercise_${movement.id}_${quantity.name.lowercase()}",
            target = amount, unit = if (sameQuantity && old != null) old.unit else quantity.unit,
            priority = savedPriority, deadline = deadline,
            baseline = old?.baseline?.takeIf { sameComparison }, baselineAt = old?.baselineAt?.takeIf { sameComparison },
            inheritProgramPriority = old?.inheritProgramPriority == true && savedPriority == old.priority,
            inheritProgramDeadline = old?.inheritProgramDeadline == true && deadline == old.deadline,
            status = GoalStatus.valueOf(status), modified = now, exerciseTarget = spec,
            lowerIsBetter = if (sameQuantity && old != null) old.lowerIsBetter else false)
    }
}
