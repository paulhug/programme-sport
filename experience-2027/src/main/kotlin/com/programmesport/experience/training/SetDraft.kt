package com.programmesport.experience.training

import com.programmesport.Block
import com.programmesport.Equipment
import com.programmesport.HumanDuration
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.ResultValidation
import com.programmesport.SetResult
import com.programmesport.Step
import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * La série en cours de déclaration, manipulée directement (− / +, puces d'effort) au lieu d'un
 * formulaire vide. Elle part de la cible prescrite — ou de la charge réellement utilisée à la
 * série précédente de la même étape — et le bouton dit **exactement** ce qui sera enregistré.
 *
 * Ce n'est pas une estimation : rien n'est écrit avant l'appui explicite, et une valeur jamais
 * touchée par l'utilisateur reste une valeur qu'il confirme en validant (le libellé du bouton la
 * montre). L'effort (RIR/RPE), la technique et le repos réel restent inconnus tant qu'ils ne sont
 * pas déclarés : aucune valeur par défaut n'est enregistrée à leur place.
 */
data class SetDraft(
    val stepId: String,
    val exercise: String,
    val block: Block,
    val ordinal: Int,
    val sets: Int,
    val perSide: Boolean,
    val targetReps: Int?,
    val targetSeconds: Int?,
    val targetDistanceM: Double?,
    val targetLoad: Load,
    val reps: Int?,
    val seconds: Int?,
    val distanceM: Double?,
    val load: Load,
    /** La charge vient de la série précédente de cette étape, pas de la prescription. */
    val loadFromPrevious: Boolean = false,
    val rir: Int? = null,
    val rpe: Double? = null,
    val technique: Boolean? = null,
    val context: String = "normal",
    val realRest: Int? = null,
    /** Correction d'une série enregistrée : son identifiant et son instant sont conservés. */
    val originId: String? = null,
    val originAt: Long? = null,
) {
    val isCorrection: Boolean get() = originId != null
    /** RIR et RPE n'ont de sens qu'en dehors de l'échauffement et du retour au calme. */
    val effortApplies: Boolean get() = block !in setOf(Block.WARMUP, Block.COOLDOWN)
    /** Le RIR compte des répétitions : sans répétitions, seul le RPE se déclare. */
    val rirApplies: Boolean get() = effortApplies && reps != null
    val loadAdjustable: Boolean get() = load.kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND)
    val matchesTarget: Boolean get() = reps == targetReps && seconds == targetSeconds &&
        distanceM == targetDistanceM && load == targetLoad
    /** Explains preparation, never a claim that a timer measured the draft's dose. */
    val preparationFr: String get() = when {
        isCorrection -> "Valeurs de la série source. Les mesures absentes restent inconnues jusqu’à une saisie explicite."
        loadFromPrevious -> "Charge reprise de la série précédente de cette étape. Les quantités sont préparées depuis la cible ; confirme uniquement ce qui a été réellement fait."
        else -> "Quantités et charge préparées depuis la cible, puis modifiables. Valider déclare les valeurs affichées comme réellement effectuées ; les minuteurs ne valident aucune mesure."
    }

    /** Resolve only the unit convention; never infer a measured kilogram value. */
    fun resolveEquipment(inventory: List<Equipment>): SetDraft {
        if (load.kind != LoadKind.EQUIPMENT_UNKNOWN && !(targetLoad.kind == LoadKind.EQUIPMENT_UNKNOWN && loadFromPrevious)) return this
        val gear = inventory.firstOrNull { it.id == targetLoad.equipment && it.valid() }
            ?: return if (loadFromPrevious) copy(load = targetLoad, loadFromPrevious = false) else this
        if (gear.kind in setOf(LoadKind.EQUIPMENT_UNKNOWN, LoadKind.BODYWEIGHT) ||
            (gear.kind == LoadKind.BAND && !gear.confirmed))
            return if (loadFromPrevious) copy(load = targetLoad, loadFromPrevious = false) else this
        val physicalKind = if (gear.kind == LoadKind.BAR_TOTAL && (!gear.confirmed || gear.tare == null || gear.tare!! <= 0))
            LoadKind.ADDED_UNKNOWN_TARE else gear.kind
        val convention = Load(physicalKind, equipment = gear.id,
            tare = gear.tare.takeIf { physicalKind == LoadKind.BAR_TOTAL })
        val comparablePrevious = loadFromPrevious && load.copy(kg = null) == convention
        return if (comparablePrevious) this else copy(load = convention, loadFromPrevious = false)
    }

    fun withReps(n: Int) = copy(reps = n.coerceIn(1, 999))
    fun stepReps(delta: Int) = reps?.let { withReps(it + delta) } ?: this
    fun withSeconds(n: Int) = copy(seconds = n.coerceIn(1, 86_400))
    fun stepSeconds(delta: Int) = seconds?.let { withSeconds(it + delta) } ?: this
    fun withDistance(m: Double) = copy(distanceM = m.coerceIn(1.0, 1_000_000.0))
    fun withLoad(kg: Double) = if (!loadAdjustable) this else copy(load = load.copy(kg = kg), loadFromPrevious = false)
    /** An explicitly named physical band, never a kilogram equivalent or an inventory default. */
    fun withBand(raw: String): SetDraft = if (load.kind != LoadKind.BAND) this else copy(
        load = load.copy(band = raw.trim().takeIf { it.isNotEmpty() && it.length <= 160 && it.none(Char::isISOControl) }),
        loadFromPrevious = false,
    )
    fun stepLoad(up: Boolean, inventory: List<Equipment>) = LoadSteps.next(load, inventory, up)?.let(::withLoad) ?: this
    fun withRir(value: Int?) = copy(rir = value?.coerceIn(0, 10), rpe = if (value != null) null else rpe)
    fun withRpe(value: Double?) = copy(rpe = value?.coerceIn(0.0, 10.0), rir = if (value != null) null else rir)
    fun withTechnique(value: Boolean?) = copy(technique = value)
    fun withContext(value: String) = copy(context = value)
    fun withRealRest(value: Int?) = copy(realRest = value?.coerceAtLeast(0))

    /** « 8 rép. · 60 kg au total, barre comprise » : le contenu exact de l'enregistrement. */
    val summaryFr: String get() = buildString {
        append(listOfNotNull(
            reps?.let { "$it rép." },
            seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },
            distanceM?.let { "${recordedNumberFr(it)} m" },
        ).joinToString(" · "))
        if (perSide) append(" par côté")
        append(" · ").append(recordedLoadFr(load).replaceFirstChar { it.lowercase() })
        rir?.let { append(" · RIR ").append(it) }
        rpe?.let { append(" · RPE ").append(recordedNumberFr(it)) }
        realRest?.let { append(" · repos réel avant série ").append(HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS)) }
        technique?.let { append(if (it) " · technique maîtrisée déclarée" else " · technique dégradée déclarée") }
        if (context != "normal") append(" · ").append(when (context) {
            "light" -> "allégé volontairement"; "pain" -> "douleur déclarée"; "return" -> "reprise"
            "calibration" -> "prise de repères"; "illness" -> "maladie / récupération"; "fatigue" -> "fatigue déclarée"
            else -> "contexte déclaré : $context"
        })
    }

    /** Ce qui manque pour pouvoir valider, dit simplement ; `null` si tout est prêt. */
    val blockerFr: String? get() = when {
        // Corriger une mesure ne crée jamais une autre dimension simplement parce qu'elle était prescrite.
        !isCorrection && targetReps != null && (reps == null || reps <= 0) -> "Indique les répétitions faites."
        reps != null && reps <= 0 -> "Indique un nombre de répétitions positif, ou laisse vide si tu ne les as pas comptées."
        !isCorrection && targetSeconds != null && (seconds == null || seconds <= 0) -> "Indique la durée faite."
        seconds != null && seconds <= 0 -> "Indique une durée réellement connue positive."
        !isCorrection && targetDistanceM != null && distanceM == null -> "Indique la distance faite."
        distanceM != null && (!distanceM.isFinite() || distanceM <= 0) -> "Indique une distance réellement mesurée positive, ou retire cette mesure facultative."
        reps == null && seconds == null && distanceM == null -> "Conserve au moins une quantité réellement connue pour cette série."
        realRest != null && realRest < 0 -> "Indique le repos réellement effectué avant cette série en secondes, ou retire explicitement cette mesure si elle est inconnue."
        rpe != null && (!rpe.isFinite() || rpe !in 0.0..10.0) -> "Indique un RPE de 0 à 10, ou retire explicitement ce ressenti s’il est inconnu."
        rir != null && rir !in 0..10 -> "Indique un RIR entier de 0 à 10, ou retire explicitement ce ressenti s’il est inconnu."
        load.kind == LoadKind.BAND && load.band.isNullOrBlank() -> "Indique l’élastique réellement utilisé (nom ou couleur), sans équivalent en kg."
        loadAdjustable && load.kg == null -> "Indique la charge réellement utilisée."
        !load.valid() -> if (load.kind == LoadKind.BAR_TOTAL) "La charge totale ne peut pas être inférieure à la barre." else "Charge invalide."
        else -> null
    }

    fun build(id: String, at: Long): SetResult? {
        if (blockerFr != null) return null
        val r = SetResult(originId ?: id, stepId, exercise, block, ordinal, originAt ?: at, load, reps, seconds, distanceM,
            rir, rpe, realRest = realRest, techniqueOk = technique, context = context, perSide = perSide)
        return r.takeIf { ResultValidation.valid(it) }
    }

    /** Mêmes valeurs déclarées qu'un autre brouillon (pour savoir si une correction change quelque chose). */
    fun sameValues(o: SetDraft): Boolean = reps == o.reps && seconds == o.seconds && distanceM == o.distanceM && load == o.load &&
        rir == o.rir && rpe == o.rpe && technique == o.technique && context == o.context && realRest == o.realRest

    companion object {
        /** Brouillon de correction : part exactement de la série enregistrée. */
        fun correcting(step: Step, r: SetResult): SetDraft = SetDraft(step.id, r.exercise, r.block, r.ordinal, step.sets, r.perSide,
            step.reps, step.seconds, step.distanceM, step.load, r.reps, r.seconds, r.distanceM, r.load,
            rir = r.rir, rpe = r.rpe, technique = r.techniqueOk, context = r.context, realRest = r.realRest,
            originId = r.id, originAt = r.at)

        fun seed(step: Step, ordinal: Int, previous: SetResult?): SetDraft {
            val source = previous?.takeIf { ResultValidation.valid(it) && it.step == step.id && it.exercise == step.exercise &&
                it.block == step.block && it.perSide == step.perSide && it.ordinal == ordinal - 1 }
            val prevLoad = source?.load?.takeIf {
                it.valid() && it.kg != null && it.equipment == step.load.equipment &&
                    (it.copy(kg = step.load.kg) == step.load || step.load.kind == LoadKind.EQUIPMENT_UNKNOWN)
            }
            return SetDraft(step.id, step.exercise, step.block, ordinal, step.sets, step.perSide,
                step.reps, step.seconds, step.distanceM, step.load,
                step.reps, step.seconds, step.distanceM,
                prevLoad ?: step.load, loadFromPrevious = prevLoad != null)
        }
    }
}

/** Pas de charge : d'abord les valeurs réellement disponibles dans l'inventaire, sinon un pas usuel. */
object LoadSteps {
    fun increment(kind: LoadKind): Double = when (kind) {
        LoadKind.BAR_TOTAL -> 2.5
        LoadKind.MACHINE -> 5.0
        LoadKind.PAIR, LoadKind.OBJECT -> 1.0
        LoadKind.BODYWEIGHT_PLUS, LoadKind.ADDED_UNKNOWN_TARE -> 1.25
        LoadKind.BODYWEIGHT, LoadKind.BAND, LoadKind.EQUIPMENT_UNKNOWN -> 0.0
    }

    fun next(load: Load, inventory: List<Equipment>, up: Boolean): Double? {
        if (load.kind in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND, LoadKind.EQUIPMENT_UNKNOWN)) return null
        if (load.kg == null) return firstRealKilogram(load, inventory, up)
        val current = load.kg ?: return null
        val gear = inventory.firstOrNull { it.id == load.equipment }
        val values = gear?.values?.filter { it.isFinite() && it > 0.0 }?.sorted().orEmpty()
        if (values.isNotEmpty()) {
            return if (up) values.firstOrNull { it > current + 1e-9 } else values.lastOrNull { it < current - 1e-9 }
        }
        val step = increment(load.kind)
        val floor = maxOf(load.tare ?: 0.0, gear?.minKg ?: 0.0)
        val ceiling = gear?.maxKg ?: 1000.0
        val raw = if (up) current + step else current - step
        // Ramène sur la grille du pas (un 61 kg descend à 60, pas à 58,5).
        val snapped = (raw / step).let { if (up) kotlin.math.floor(it + 1e-9) else kotlin.math.ceil(it - 1e-9) } * step
        val target = if (abs(snapped - current) < 1e-9) raw else snapped
        val clamped = target.coerceIn(floor, ceiling)
        return clamped.takeIf { abs(it - current) > 1e-9 }?.let { (it * 100).roundToInt() / 100.0 }
    }

    /**
     * Première charge réellement saisissable. L'inconnu ne devient pas 0 kg.
     * Une barre sans tare connue ne reçoit pas un poids inventé.
     */
    private fun firstRealKilogram(load: Load, inventory: List<Equipment>, up: Boolean): Double? {
        if (!up) return null
        val tare = load.tare
        if (load.kind == LoadKind.BAR_TOTAL && (tare == null || tare <= 0.0)) return null
        val gear = inventory.firstOrNull { it.id == load.equipment }
        val positives = gear?.values?.filter { it.isFinite() && it > 0.0 }?.sorted().orEmpty()
        val floor = maxOf(tare ?: 0.0, gear?.minKg ?: 0.0)
        if (positives.isNotEmpty()) return positives.firstOrNull { it + 1e-9 >= floor }
        if (gear != null && gear.values.any { it.isFinite() }) return null
        val step = increment(load.kind)
        if (step <= 0.0) return null
        val start = maxOf(floor, step)
        val ceiling = gear?.maxKg ?: 1000.0
        return start.takeIf { it > 0.0 && it <= ceiling + 1e-9 }
    }
}

/** An actual decimal is displayed without rounding it into another declared value. */
fun recordedNumberFr(value: Double): String = if (value.isFinite())
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', ',') else "valeur invalide"
fun recordedLoadFr(load: Load): String = Prescriptions.loadFr(load).let { text ->
    load.kg?.let { text.replace("${com.programmesport.number(it)} kg", "${recordedNumberFr(it)} kg") } ?: text
}

/** Shared entry text: a band name is a declaration, not a kilogram value. */
val SetDraft.loadInputFr: String get() = if (load.kind == LoadKind.BAND) load.band.orEmpty()
    else load.kg?.let(::recordedNumberFr).orEmpty()
