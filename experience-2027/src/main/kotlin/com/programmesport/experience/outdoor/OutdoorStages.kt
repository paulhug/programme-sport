package com.programmesport.experience.outdoor

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * « Étapes et pauses » : le roadbook G54 (branche Grok, `outdoor-follow/…/Roadbook.kt`) dit à l'utilisateur
 * (décision CV-OUTDOOR-13, convergence du 18 octobre 2026). Le mot « roadbook » n'apparaît pas.
 *
 * - Avant la sortie, dans « Avant de partir » : chaque étape, sa place sur le tracé, une heure seulement si toutes les
 *   durées qui y mènent sont justifiées (sinon « heure non estimée »), et les tronçons dits par [RouteFigures].
 * - Pendant la sortie : rien de plus que la ligne « Ensuite : étape … » du bandeau de guidage ; « Ajouter une pause ici »
 *   et « Ajouter un ravitaillement ici » sont dans les commandes de pause, avec un reçu et « Annuler » (D6).
 *
 * ## Adaptateur Codex (CW-GUIDANCE-001)
 *
 * Depuis `RoadbookSheet.Sheet` et le `Roadbook` déclaré : un [StagePointInput2027] par `PointRow` (`onTrace` =
 * `attach == ON_TRACE`, `declared` = le point vient des ajouts de la personne, `pauseSeconds` du `Roadbook.Point`), un
 * [StageLegInput2027] par `Leg` (`movingKind` = `FigureKind2027.valueOf(leg.moving.kind.name)`, `movingSeconds` =
 * `leg.moving.value`). Les gestes ([StagesIntent2027]) appellent `declare`, `remove` et `forgetRoadbook` du runtime Grok.
 */

/** Miroir de `Roadbook.Role`. */
enum class StageRole2027 { START, STAGE, PAUSE, SUPPLY, CHECKPOINT, FINISH }

/** Miroir de `RoadbookFollow.State`. */
enum class StageState2027 { AHEAD, REACHED, SKIPPED_UNCONFIRMED }

data class StagePointInput2027(
    val id: String,
    val role: StageRole2027,
    val name: String,
    /** `attach == ON_TRACE` : un point hors du tracé est refusé, jamais raccordé. */
    val onTrace: Boolean,
    val alongM: Double?,
    val arriveUtcMillis: Long?,
    /** `sunlightFr` du moteur ; montré seulement avec une heure justifiée. */
    val sunlightFr: String? = null,
    /** Ajouté par la personne (pause, ravitaillement) : il peut être retiré. Les étapes du parcours ne se retirent pas ici. */
    val declared: Boolean = false,
    val pauseSeconds: Long? = null,
)

data class StageLegInput2027(
    val fromId: String,
    val toId: String,
    val distanceM: Double?,
    val movingKind: FigureKind2027,
    val movingSeconds: Double?,
    val movingCause: FigureCause2027 = FigureCause2027.NONE,
)

data class StagesInput2027(val points: List<StagePointInput2027>, val legs: List<StageLegInput2027>, val zone: ZoneId)

/** Une étape à l'écran. [timeFr] : « ≈ 14:30 », « heure non estimée », ou null (départ sans heure). */
data class StageRow2027(
    val id: String,
    val titleFr: String,
    val placeFr: String?,
    val timeFr: String?,
    val timeEstimated: Boolean,
    val detailFr: String?,
    val state: StageState2027?,
    val stateFr: String?,
    val removable: Boolean,
    val next: Boolean,
)

/** Un tronçon entre deux étapes : « 12,4 km · ≈ 2 h 10 », et sa note s'il y a une incertitude. */
data class StageLegRow2027(val toId: String, val textFr: String, val noteFr: String?)

data class StagesScene2027(
    val titleFr: String,
    /** Dans l'ordre du tracé ; le tronçon qui mène à une étape la précède. */
    val rows: List<StageRow2027>,
    val legs: List<StageLegRow2027>,
    val refusedFr: List<String>,
    val emptyFr: String?,
    val privacyFr: String,
    /** Seulement s'il existe des étapes ajoutées. */
    val forgetFr: String?,
)

/** La question avant d'effacer les étapes ajoutées. */
data class StagesConfirm2027(val titleFr: String, val bodyFr: String, val confirmFr: String, val cancelFr: String)

/** Les gestes : Codex appelle le runtime (déclarer à la position courante, retirer, effacer). */
sealed interface StagesIntent2027 {
    data object AddPauseHere : StagesIntent2027
    data object AddSupplyHere : StagesIntent2027
    data class Remove(val id: String) : StagesIntent2027
    data object Forget : StagesIntent2027
}

/** Un bouton des commandes de pause, désactivé avec sa raison quand la position manque. */
data class StageAction2027(val intent: StagesIntent2027, val labelFr: String, val enabled: Boolean, val disabledFr: String?)

object OutdoorStages {
    const val TITLE_FR = "Étapes et pauses"
    const val NOT_ESTIMATED_FR = "heure non estimée"
    const val REACHED_FR = "Atteinte"
    const val SKIPPED_FR = "Passage non confirmé"
    const val EMPTY_FR = "Aucune étape. Pendant une pause de la sortie, vous pourrez ajouter une pause ou un ravitaillement là où vous êtes."
    const val PRIVACY_FR = "Les étapes ajoutées restent chiffrées sur ce téléphone et ne sont jamais envoyées."
    const val FORGET_FR = "Effacer les étapes de ce parcours"
    const val ADD_PAUSE_FR = "Ajouter une pause ici"
    const val ADD_SUPPLY_FR = "Ajouter un ravitaillement ici"
    const val NO_POSITION_FR = "Position actuelle inconnue : l'étape ne peut pas être placée."
    const val UNDO_FR = "Annuler"

    private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

    fun roleFr(r: StageRole2027): String = when (r) {
        StageRole2027.START -> "Départ"
        StageRole2027.STAGE -> "Étape"
        StageRole2027.PAUSE -> "Pause"
        StageRole2027.SUPPLY -> "Ravitaillement"
        StageRole2027.CHECKPOINT -> "Point de passage"
        StageRole2027.FINISH -> "Arrivée"
    }

    private fun title(p: StagePointInput2027): String {
        val name = p.name.trim().takeIf { it.isNotEmpty() && '\n' !in it }
        val role = roleFr(p.role)
        return when {
            name == null || name.equals(role, ignoreCase = true) -> role
            p.role == StageRole2027.STAGE -> name
            else -> "$role · $name"
        }
    }

    fun clockFr(utcMillis: Long, zone: ZoneId): String = CLOCK.format(Instant.ofEpochMilli(utcMillis).atZone(zone))

    /** La liste « Avant de partir », et pendant la sortie l'état de chaque étape ([states], [nextId] de `RoadbookFollow.View`). */
    fun scene(input: StagesInput2027, states: Map<String, StageState2027> = emptyMap(), nextId: String? = null): StagesScene2027 {
        val placed = input.points.filter { it.onTrace && it.alongM != null }.sortedBy { it.alongM }
        val legTo = input.legs.associateBy { it.toId }
        // Une heure n'est donnée que si toutes les durées qui y mènent, depuis le départ, sont justifiées.
        var justified = true
        val rows = placed.map { p ->
            val leg = legTo[p.id]
            if (leg != null) justified = justified && RouteFigures.timeIsJustified(listOf(leg.movingKind))
            val start = p.role == StageRole2027.START
            val time = when {
                start -> p.arriveUtcMillis?.let { "départ à ${clockFr(it, input.zone)}" }
                justified && p.arriveUtcMillis != null -> "≈ ${clockFr(p.arriveUtcMillis, input.zone)}"
                else -> NOT_ESTIMATED_FR
            }
            val estimated = !start && justified && p.arriveUtcMillis != null
            val pause = p.pauseSeconds?.takeIf { it > 0 && p.role in setOf(StageRole2027.PAUSE, StageRole2027.SUPPLY, StageRole2027.STAGE) }
                ?.let { "pause de ${RouteFigures.clockFr(it.toDouble())}" }
            val sun = p.sunlightFr?.trim()?.takeIf { it.isNotEmpty() && (estimated || start && p.arriveUtcMillis != null) }
            val state = states[p.id]
            StageRow2027(
                id = p.id, titleFr = title(p),
                placeFr = if (start) "au départ" else "à ${OutdoorScenes.km(p.alongM!!)}",
                timeFr = time, timeEstimated = estimated,
                detailFr = listOfNotNull(pause, sun).joinToString(" · ").takeIf { it.isNotEmpty() },
                state = state,
                stateFr = when (state) { StageState2027.REACHED -> REACHED_FR; StageState2027.SKIPPED_UNCONFIRMED -> SKIPPED_FR; else -> null },
                removable = p.declared, next = p.id == nextId,
            )
        }
        val legs = placed.mapNotNull { p -> legTo[p.id] }.map { l ->
            val d = RouteFigures.distanceFr(if (l.distanceM == null) FigureKind2027.NOT_CALCULABLE else FigureKind2027.JUSTIFIED_ESTIMATE, l.distanceM)
            val t = RouteFigures.durationFr(l.movingKind, l.movingSeconds, l.movingCause)
            StageLegRow2027(l.toId, "${d.valueFr} · ${if (t.kind == FigureKind2027.NOT_CALCULABLE) "durée ${t.valueFr}" else t.valueFr}", t.noteFr)
        }
        val refused = input.points.filter { !it.onTrace }.map { "« ${title(it)} » n'est pas sur le tracé : étape non retenue." }
        val declared = input.points.any { it.declared }
        return StagesScene2027(
            titleFr = TITLE_FR, rows = rows, legs = legs, refusedFr = refused,
            emptyFr = EMPTY_FR.takeIf { placed.all { it.role == StageRole2027.START || it.role == StageRole2027.FINISH } },
            privacyFr = PRIVACY_FR, forgetFr = FORGET_FR.takeIf { declared },
        )
    }

    /** Les deux ajouts des commandes de pause ; sans position, désactivés et dits. */
    fun pausedActions(positionKnown: Boolean): List<StageAction2027> = listOf(
        StageAction2027(StagesIntent2027.AddPauseHere, ADD_PAUSE_FR, positionKnown, NO_POSITION_FR.takeIf { !positionKnown }),
        StageAction2027(StagesIntent2027.AddSupplyHere, ADD_SUPPLY_FR, positionKnown, NO_POSITION_FR.takeIf { !positionKnown }),
    )

    /** Le reçu d'un ajout ou d'un retrait (D6) ; « Annuler » refait le geste inverse. */
    fun receiptFr(intent: StagesIntent2027): String? = when (intent) {
        StagesIntent2027.AddPauseHere -> "Pause ajoutée"
        StagesIntent2027.AddSupplyHere -> "Ravitaillement ajouté"
        is StagesIntent2027.Remove -> "Étape retirée"
        StagesIntent2027.Forget -> "Étapes effacées"
    }

    fun forgetConfirm(): StagesConfirm2027 = StagesConfirm2027(
        "$FORGET_FR ?",
        "Les pauses et ravitaillements ajoutés sur ce téléphone pour ce parcours sont effacés. Le parcours et vos sorties ne changent pas.",
        "Effacer", "Annuler",
    )
}
