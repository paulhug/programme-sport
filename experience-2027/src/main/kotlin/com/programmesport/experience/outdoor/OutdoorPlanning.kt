package com.programmesport.experience.outdoor

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Scènes des écrans Outdoor encore ouverts par le kit Claude (R10, R11, R12).
 * Aucune recherche, aucun tracé et aucune carte ne sont calculés ici : l'hôte apporte des faits déjà reçus.
 * Une distance, une taille ou un lieu absents sont dits, jamais remplacés par zéro.
 */

enum class PlanningPhase { READY, READING, FAILED }

data class PlaceHit(val id: String, val name: String, val area: String?, val kind: String?)

data class PlaceLine(val id: String, val titleFr: String, val subtitleFr: String, val chosen: Boolean)

data class PlaceSearchScene(
    val phase: PlanningPhase,
    val headlineFr: String,
    val detailFr: String,
    val lines: List<PlaceLine>,
    val retryable: Boolean,
)

data class RouteStageInput(val id: String, val name: String, val kind: StageKind, val repeats: Int, val distanceM: Double?)

enum class StageKind { LINK, LOOP, OUT_AND_BACK }

data class StageLine(val id: String, val titleFr: String, val subtitleFr: String, val canMoveUp: Boolean, val canMoveDown: Boolean)

data class LongRouteScene(
    val headlineFr: String,
    val detailFr: String,
    val totalFr: String?,
    val lines: List<StageLine>,
)

enum class ZoneState { READY, PARTIAL, ABSENT, STALE, FAILED }

data class ZoneInput(val id: String, val name: String, val state: ZoneState, val bytes: Long?)

data class ZoneLine(val id: String, val titleFr: String, val subtitleFr: String)

data class OfflineZonesScene(
    val phase: PlanningPhase,
    val headlineFr: String,
    val detailFr: String,
    val lines: List<ZoneLine>,
    val retryable: Boolean,
)

object OutdoorPlanning {
    fun places(query: String, phase: PlanningPhase, hits: List<PlaceHit>, chosenId: String?): PlaceSearchScene {
        val asked = query.trim()
        val lines = hits.map { hit ->
            val same = hits.count { it.name.equals(hit.name, ignoreCase = true) } > 1
            val where = hit.area?.trim()?.takeIf { it.isNotEmpty() } ?: "Situation non reçue"
            val kind = hit.kind?.trim()?.takeIf { it.isNotEmpty() } ?: "Type de lieu non reçu"
            val homonym = if (same) "Même nom ailleurs" else null
            val chosen = if (hit.id == chosenId) "Choisi" else null
            PlaceLine(
                hit.id,
                hit.name.trim().ifEmpty { "Nom non reçu" },
                listOfNotNull(kind, where, homonym, chosen).joinToString(" · "),
                hit.id == chosenId,
            )
        }
        val headline = when {
            phase == PlanningPhase.READING -> "Recherche en cours"
            phase == PlanningPhase.FAILED -> "Recherche non aboutie"
            asked.isEmpty() -> "Quel lieu ?"
            lines.isEmpty() -> "Aucun lieu correspondant"
            lines.size == 1 -> lines.single().titleFr
            lines.any { "Même nom ailleurs" in it.subtitleFr } -> "Plusieurs lieux portent ce nom"
            else -> "Plusieurs lieux correspondent"
        }
        val detail = when {
            phase == PlanningPhase.READING -> if (asked.isEmpty()) "Recherche des lieux." else "Recherche de « $asked »."
            phase == PlanningPhase.FAILED -> "La recherche n’a pas abouti. Les lieux déjà affichés, s’il y en a, restent. Rien n’est choisi à votre place."
            asked.isEmpty() -> "Écrivez un nom. S’il existe à plusieurs endroits, vous choisirez."
            lines.isEmpty() -> "Rien n’est proposé pour « $asked ». Essayez un autre nom."
            lines.size > 1 && lines.any { "Même nom ailleurs" in it.subtitleFr } -> "Choisissez l’endroit. Le premier de la liste n’est pas retenu tout seul."
            lines.size > 1 -> "Choisissez le lieu. Aucun n’est retenu sans votre geste."
            else -> "Un seul lieu reçu pour cette recherche."
        }
        return PlaceSearchScene(phase, headline, detail, lines, phase == PlanningPhase.FAILED)
    }

    fun route(stages: List<RouteStageInput>): LongRouteScene {
        if (stages.isEmpty()) return LongRouteScene(
            "Itinéraire à composer",
            "Ajoutez une liaison, une boucle ou un aller-retour. Aucune distance n’est inventée.",
            null,
            emptyList(),
        )
        val known = stages.map { countable(it) }
        val total = if (known.all { it != null }) OutdoorScenes.km(known.sumOf { it!! }) else null
        val lines = stages.mapIndexed { index, stage ->
            val bits = mutableListOf(kindFr(stage.kind))
            if (stage.repeats < 1) bits += "répétition non reçue"
            else if (stage.repeats > 1) bits += "${stage.repeats} fois"
            bits += known[index]?.let { OutdoorScenes.km(it) } ?: "distance inconnue"
            StageLine(
                stage.id,
                stage.name.trim().ifEmpty { "Partie sans nom" },
                bits.joinToString(" · "),
                index > 0,
                index < stages.lastIndex,
            )
        }
        val count = if (stages.size == 1) "1 partie" else "${stages.size} parties"
        val detail = if (total == null) "Distance totale inconnue : une partie n’est pas mesurée, ou sa répétition n’est pas reçue. Les autres distances ne sont pas additionnées à sa place."
        else "Distance totale reçue, sans second calcul. $count."
        return LongRouteScene("Itinéraire en $count", detail, total, lines)
    }

    fun zones(phase: PlanningPhase, zones: List<ZoneInput>): OfflineZonesScene {
        val lines = zones.map { zone ->
            val size = sizeFr(zone.bytes)
            ZoneLine(zone.id, zone.name.trim().ifEmpty { "Zone sans nom" }, listOfNotNull(stateFr(zone.state), size).joinToString(" · "))
        }
        val ready = zones.count { it.state == ZoneState.READY }
        val headline = when (phase) {
            PlanningPhase.READING -> "Préparation des zones"
            PlanningPhase.FAILED -> "Préparation non aboutie"
            else -> if (zones.isEmpty()) "Aucune zone hors ligne" else if (ready == zones.size) "Zones disponibles sans réseau" else "Zones hors ligne"
        }
        val detail = when (phase) {
            PlanningPhase.READING -> "Lecture des fonds déjà sur l’appareil. Rien n’est téléchargé par cet écran."
            PlanningPhase.FAILED -> "La préparation n’a pas abouti. Les zones déjà présentes restent."
            else -> if (zones.isEmpty()) "Aucun fond n’est préparé. Sans réseau, la carte de ces endroits peut manquer."
            else "Un fond périmé ou partiel ne couvre pas tout le tracé. L’absence n’est pas un fichier de taille nulle."
        }
        return OfflineZonesScene(phase, headline, detail, lines, phase == PlanningPhase.FAILED)
    }

    private fun countable(stage: RouteStageInput): Double? {
        val d = stage.distanceM
        if (stage.repeats < 1 || d == null || d.isNaN() || d.isInfinite() || d < 0.0) return null
        return d
    }

    private fun kindFr(kind: StageKind) = when (kind) {
        StageKind.LINK -> "Liaison"
        StageKind.LOOP -> "Boucle"
        StageKind.OUT_AND_BACK -> "Aller-retour"
    }

    private fun stateFr(state: ZoneState) = when (state) {
        ZoneState.READY -> "Disponible sans réseau"
        ZoneState.PARTIAL -> "Une partie seulement est disponible"
        ZoneState.ABSENT -> "Pas de fond pour cette zone"
        ZoneState.STALE -> "Ce fond ne couvre plus le tracé actuel"
        ZoneState.FAILED -> "Préparation interrompue : l’ancien fond, s’il existe, est conservé"
    }

    private fun sizeFr(bytes: Long?): String? {
        if (bytes == null || bytes <= 0L) return null
        return when {
            bytes >= 1_000_000 -> {
                val text = String.format(Locale.FRANCE, "%.1f", bytes / 1_000_000.0)
                text.removeSuffix(",0") + "\u00A0Mo"
            }
            bytes >= 1_000 -> "${(bytes / 1000.0).roundToInt()}\u00A0Ko"
            else -> "$bytes\u00A0o"
        }
    }
}
