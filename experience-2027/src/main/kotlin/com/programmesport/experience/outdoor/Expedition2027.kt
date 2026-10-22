package com.programmesport.experience.outdoor

import com.programmesport.RunningRoute
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * N5. Une expédition est une organisation de journées qui référencent des parcours,
 * des traces et des activités déjà identifiés. Elle ne copie pas leur géométrie et
 * ne publie aucune activité sportive.
 */
@Serializable
enum class ExpeditionKind { RANDONNEE, TREK, VELO }

@Serializable
enum class DayStatus { PLANNED, STARTED, DONE, INTERRUPTED, SKIPPED }

@Serializable
enum class StopKind { PAUSE, SUPPLY, LODGING, BIVOUAC, PRACTICAL, WATER }

@Serializable
enum class DayRole { STAGE, REST, TRANSFER }

@Serializable
enum class GearSlot { SLEEP, CLOTHING, FOOD, WATER, ELECTRONICS, TECHNICAL, OTHER }

@Serializable
data class GearItem(val id: String, val slot: GearSlot, val label: String, val packed: Boolean = false) {
    override fun toString() = "GearItem(id=$id, slot=$slot, packed=$packed)"
}

@Serializable
data class DeclaredStop(
    val id: String,
    val kind: StopKind,
    val name: String,
    val note: String = "",
    val lat: Double? = null,
    val lon: Double? = null,
    val positionSourceFr: String = "",
    val waterFr: String = "",
) {
    override fun toString() = "DeclaredStop(id=$id, kind=$kind, positioned=${lat != null})"
}

@Serializable
data class ExpeditionDay(
    val id: String,
    val title: String,
    val civilDate: String? = null,
    val routeId: String? = null,
    val traceId: String? = null,
    val activityId: String? = null,
    val status: DayStatus = DayStatus.PLANNED,
    val role: DayRole = DayRole.STAGE,
    val stops: List<DeclaredStop> = emptyList(),
    val notes: String = "",
) {
    override fun toString() = "ExpeditionDay(id=$id, status=$status, routeId=$routeId, traceId=$traceId, activityId=$activityId, stops=${stops.size})"
}

@Serializable
data class CachedOsmPlace(
    val name: String,
    val kind: StopKind,
    val lat: Double,
    val lon: Double,
    val sourceFr: String,
    val waterFr: String,
    val detailFr: String,
) {
    override fun toString() = "CachedOsmPlace(kind=$kind)"
}

@Serializable
data class OsmLookup(
    val bboxKey: String,
    val fetchedAt: Long,
    val licenceFr: String,
    val places: List<CachedOsmPlace> = emptyList(),
    val failureFr: String = "",
    val noticeFr: String = "",
) {
    override fun toString() = "OsmLookup(places=${places.size}, failure=${failureFr.isNotEmpty()})"
}

@Serializable
data class Expedition(
    val id: String,
    val name: String,
    val kind: ExpeditionKind,
    val days: List<ExpeditionDay>,
    val createdAt: Long,
    val updatedAt: Long,
    val gear: List<GearItem> = emptyList(),
    val osmLookups: List<OsmLookup> = emptyList(),
) {
    override fun toString() = "Expedition(id=$id, kind=$kind, days=${days.size}, lookups=${osmLookups.size})"
}

enum class OfflineHint { ABSENT, PRESENT, CURRENT, OUTDATED, FAILED }

/** Dernière marque d'une sortie déjà enregistrée. Aucune activité n'en est déduite ici. */
enum class OutingSignal { ABSENT, RECORDING, PAUSED, INTERRUPTED, TERMINAL }

data class RouteOffer(val routeId: String, val name: String, val distanceM: Double?, val ascentM: Double?)

sealed class ExpeditionResult {
    data class Ok(val expedition: Expedition) : ExpeditionResult()
    data class Rejected(val messageFr: String) : ExpeditionResult()
}

data class ExpeditionProposal(val result: ExpeditionResult, val statementFr: String)

data class DayFacts(
    val distanceFr: String,
    val ascentFr: String,
    val durationFr: String,
    val provenanceFr: String,
    val terrainFr: List<String>,
    val unknownFr: List<String>,
    val offlineFr: String,
    val sectionsFr: String,
)

data class RoadbookDay(
    val id: String,
    val titleFr: String,
    val lines: List<String>,
    /** État, rôle et date, dits en tête de la journée ; [lines] commence par eux. */
    val headFr: List<String> = emptyList(),
    /** Les lignes qui suivent la tête, telles quelles. */
    val bodyFr: List<String> = lines,
    val status: DayStatus = DayStatus.PLANNED,
    val role: DayRole = DayRole.STAGE,
)

data class RoadbookScene(val titleFr: String, val introFr: String, val days: List<RoadbookDay>)

object Expedition2027 {
    const val SCHEMA = 1
    /** Douze semaines. Une journée est un document court ; 21 n'était qu'un plafond de trois semaines. */
    const val MAX_DAYS = 84
    const val WEEK_DAYS = 7
    private const val MAX_STOPS = 80
    private const val MAX_GEAR = 200
    private const val MAX_NOTE = 4_000

    fun kindFr(kind: ExpeditionKind) = when (kind) {
        ExpeditionKind.RANDONNEE -> "Randonnée"
        ExpeditionKind.TREK -> "Trek"
        ExpeditionKind.VELO -> "Vélo"
    }

    fun statusFr(status: DayStatus) = when (status) {
        DayStatus.PLANNED -> "Prévue"
        DayStatus.STARTED -> "Commencée"
        DayStatus.DONE -> "Réalisée"
        DayStatus.INTERRUPTED -> "Interrompue"
        DayStatus.SKIPPED -> "Non effectuée"
    }

    fun stopFr(kind: StopKind) = when (kind) {
        StopKind.PAUSE -> "Pause"
        StopKind.SUPPLY -> "Ravitaillement"
        StopKind.LODGING -> "Hébergement"
        StopKind.BIVOUAC -> "Bivouac"
        StopKind.PRACTICAL -> "Info pratique"
        StopKind.WATER -> "Eau"
    }

    fun roleFr(role: DayRole) = when (role) {
        DayRole.STAGE -> "Étape"
        DayRole.REST -> "Repos"
        DayRole.TRANSFER -> "Transport"
    }

    fun slotFr(slot: GearSlot) = when (slot) {
        GearSlot.SLEEP -> "Couchage"
        GearSlot.CLOTHING -> "Vêtements"
        GearSlot.FOOD -> "Alimentation"
        GearSlot.WATER -> "Eau"
        GearSlot.ELECTRONICS -> "Électronique"
        GearSlot.TECHNICAL -> "Matériel"
        GearSlot.OTHER -> "Autre"
    }

    fun create(name: String, kind: ExpeditionKind, dayCount: Int, now: Long): ExpeditionResult {
        val clean = name.trim()
        if (clean.isEmpty() || clean.length > 80) return ExpeditionResult.Rejected("Donnez un nom de 1 à 80 caractères.")
        if (dayCount !in 1..MAX_DAYS) return ExpeditionResult.Rejected("Choisissez entre 1 et $MAX_DAYS journées.")
        if (now < 0) return ExpeditionResult.Rejected("Horodatage de création invalide.")
        val days = (1..dayCount).map { index ->
            ExpeditionDay(id = freshId(), title = "Journée $index")
        }
        return ExpeditionResult.Ok(Expedition(freshId(), clean, kind, days, now, now))
    }

    fun rename(exp: Expedition, name: String, now: Long): ExpeditionResult {
        val clean = name.trim()
        if (clean.isEmpty() || clean.length > 80) return ExpeditionResult.Rejected("Donnez un nom de 1 à 80 caractères.")
        return ExpeditionResult.Ok(exp.copy(name = clean, updatedAt = now))
    }

    fun addDay(exp: Expedition, now: Long): ExpeditionResult {
        if (exp.days.size >= MAX_DAYS) return ExpeditionResult.Rejected("Cette expédition a déjà $MAX_DAYS journées.")
        val day = ExpeditionDay(id = freshId(), title = "Journée ${exp.days.size + 1}")
        return ExpeditionResult.Ok(exp.copy(days = exp.days + day, updatedAt = now))
    }

    fun removeDay(exp: Expedition, dayId: String, now: Long): ExpeditionResult {
        if (exp.days.size <= 1) return ExpeditionResult.Rejected("Une expédition garde au moins une journée.")
        if (exp.days.none { it.id == dayId }) return ExpeditionResult.Rejected("Journée introuvable.")
        return ExpeditionResult.Ok(exp.copy(days = exp.days.filterNot { it.id == dayId }, updatedAt = now))
    }

    fun moveDay(exp: Expedition, dayId: String, delta: Int, now: Long): ExpeditionResult {
        if (delta != -1 && delta != 1) return ExpeditionResult.Rejected("Déplacement d'une seule place.")
        val index = exp.days.indexOfFirst { it.id == dayId }
        if (index < 0) return ExpeditionResult.Rejected("Journée introuvable.")
        val target = index + delta
        if (target !in exp.days.indices) return ExpeditionResult.Ok(exp)
        val next = exp.days.toMutableList()
        val day = next.removeAt(index)
        next.add(target, day)
        return ExpeditionResult.Ok(exp.copy(days = next, updatedAt = now))
    }

    fun retitleDay(exp: Expedition, dayId: String, title: String, now: Long): ExpeditionResult =
        edit(exp, dayId, now) { day ->
            val clean = title.trim()
            if (clean.isEmpty() || clean.length > 80) return ExpeditionResult.Rejected("Titre de journée : 1 à 80 caractères.")
            day.copy(title = clean)
        }

    fun setDate(exp: Expedition, dayId: String, civilDate: String?, now: Long): ExpeditionResult =
        edit(exp, dayId, now) { day ->
            if (civilDate.isNullOrBlank()) day.copy(civilDate = null)
            else {
                val text = civilDate.trim()
                try {
                    LocalDate.parse(text)
                } catch (_: DateTimeParseException) {
                    return ExpeditionResult.Rejected("Date civile attendue au format AAAA-MM-JJ, sans heure.")
                }
                day.copy(civilDate = text)
            }
        }

    fun setStatus(exp: Expedition, dayId: String, status: DayStatus, now: Long): ExpeditionResult =
        edit(exp, dayId, now) { it.copy(status = status) }

    fun setRole(exp: Expedition, dayId: String, role: DayRole, now: Long): ExpeditionResult =
        edit(exp, dayId, now) { it.copy(role = role) }

    /**
     * Aligne l'état d'une journée sur une sortie déjà enregistrée.
     * N'ouvre pas le GPS, ne crée pas d'activité, ne retire pas le lien.
     * Une journée marquée non effectuée le reste. Une sortie absente ne change rien.
     */
    fun observe(exp: Expedition, dayId: String, signal: OutingSignal, journalActivityPresent: Boolean, now: Long): ExpeditionResult {
        val day = exp.days.firstOrNull { it.id == dayId } ?: return ExpeditionResult.Rejected("Journée introuvable.")
        if (day.status == DayStatus.SKIPPED) return ExpeditionResult.Ok(exp)
        val next = when {
            journalActivityPresent || signal == OutingSignal.TERMINAL -> DayStatus.DONE
            signal == OutingSignal.INTERRUPTED -> DayStatus.INTERRUPTED
            signal == OutingSignal.RECORDING || signal == OutingSignal.PAUSED -> DayStatus.STARTED
            else -> return ExpeditionResult.Ok(exp)
        }
        if (next == day.status) return ExpeditionResult.Ok(exp)
        return setStatus(exp, dayId, next, now)
    }

    fun attachRoute(exp: Expedition, dayId: String, routeId: String?, now: Long): ExpeditionResult =
        edit(exp, dayId, now) { it.copy(routeId = routeId?.takeIf { id -> id.isNotBlank() }) }

    fun attachTrace(exp: Expedition, dayId: String, traceId: String?, now: Long): ExpeditionResult =
        edit(exp, dayId, now) { it.copy(traceId = traceId?.takeIf { id -> id.isNotBlank() }) }

    fun attachActivity(exp: Expedition, dayId: String, activityId: String?, traceIdIfPresent: String?, now: Long): ExpeditionResult =
        edit(exp, dayId, now) {
            it.copy(
                activityId = activityId?.takeIf { id -> id.isNotBlank() },
                traceId = traceIdIfPresent?.takeIf { id -> id.isNotBlank() } ?: it.traceId,
            )
        }

    fun setNotes(exp: Expedition, dayId: String, notes: String, now: Long): ExpeditionResult =
        edit(exp, dayId, now) {
            if (notes.length > MAX_NOTE) return ExpeditionResult.Rejected("Note trop longue (4 000 caractères au plus).")
            it.copy(notes = notes.trim())
        }

    /**
     * Un lieu n'a une position que si la personne fournit les deux coordonnées, ou une source déjà obtenue.
     * Le nom seul ne devient jamais une position. La potabilité n'est pas déduite.
     */
    fun addStop(
        exp: Expedition,
        dayId: String,
        kind: StopKind,
        name: String,
        note: String,
        now: Long,
        lat: Double? = null,
        lon: Double? = null,
        positionSourceFr: String = "",
        waterFr: String = "",
    ): ExpeditionResult = edit(exp, dayId, now) { day ->
        if (day.stops.size >= MAX_STOPS) return ExpeditionResult.Rejected("$MAX_STOPS arrêts déclarés au plus par journée.")
        val clean = name.trim()
        if (clean.isEmpty() || clean.length > 80) return ExpeditionResult.Rejected("Nommez la pause, le ravitaillement ou le lieu (1 à 80 caractères).")
        if (note.length > MAX_NOTE) return ExpeditionResult.Rejected("Note trop longue (4 000 caractères au plus).")
        val positioned = lat != null || lon != null
        if (positioned && (lat == null || lon == null || !com.programmesport.GeoPoint(lat, lon).valid())) {
            return ExpeditionResult.Rejected("Les deux coordonnées doivent être fournies ensemble, dans une plage valide. Le nom ne les remplace pas.")
        }
        val source = if (!positioned) "" else positionSourceFr.trim().ifBlank { "Position choisie par la personne. Aucun service n'a été interrogé." }
        if (source.length > 200) return ExpeditionResult.Rejected("Source de position trop longue.")
        val water = when {
            kind != StopKind.WATER -> ""
            waterFr.isBlank() -> "Potabilité inconnue."
            waterFr.length > 200 -> return ExpeditionResult.Rejected("Mention d'eau trop longue.")
            else -> waterFr.trim()
        }
        day.copy(stops = day.stops + DeclaredStop(freshId(), kind, clean, note.trim(), lat, lon, source, water))
    }

    fun osmKind(kind: String): StopKind = when (kind) {
        "WATER" -> StopKind.WATER
        "LODGING" -> StopKind.LODGING
        "SUPPLY" -> StopKind.SUPPLY
        else -> StopKind.PRACTICAL
    }

    /** Mémorise une recherche déjà faite. La même boîte ne redemande pas le réseau. */
    fun rememberOsm(exp: Expedition, lookup: OsmLookup, now: Long): ExpeditionResult {
        if (lookup.bboxKey.length !in 7..80) return ExpeditionResult.Rejected("Zone de recherche illisible. Rien n'est enregistré.")
        if (lookup.places.size > 40) return ExpeditionResult.Rejected("Trop de lieux dans cette réponse. Rien n'est enregistré.")
        if (lookup.licenceFr.length > 400 || lookup.failureFr.length > 400 || lookup.noticeFr.length > 400) {
            return ExpeditionResult.Rejected("Mention de source trop longue. Rien n'est enregistré.")
        }
        lookup.places.forEach { place ->
            if (place.name.length !in 1..80 || place.sourceFr.length > 200 || place.waterFr.length > 200 || place.detailFr.length > 4_000) {
                return ExpeditionResult.Rejected("Lieu OpenStreetMap illisible. Rien n'est enregistré.")
            }
            if (!com.programmesport.GeoPoint(place.lat, place.lon).valid()) {
                return ExpeditionResult.Rejected("Position OpenStreetMap hors plage. Rien n'est enregistré.")
            }
        }
        val next = listOf(lookup) + exp.osmLookups.filter { it.bboxKey != lookup.bboxKey }
        return ExpeditionResult.Ok(exp.copy(osmLookups = next.take(8), updatedAt = now))
    }

    /** Suggestions selon le type. Elles ne sont pas enregistrées tant que la personne ne les ajoute pas, et ne sont jamais suffisantes. */
    fun suggestions(kind: ExpeditionKind): List<Pair<GearSlot, String>> {
        val common = listOf(
            GearSlot.SLEEP to "Couchage à vérifier selon la nuit prévue",
            GearSlot.CLOTHING to "Vêtements de pluie",
            GearSlot.FOOD to "Alimentation de la journée",
            GearSlot.WATER to "Récipient d'eau, potabilité à confirmer sur place",
            GearSlot.ELECTRONICS to "Moyen de recharge",
            GearSlot.TECHNICAL to "Carte ou parcours déjà enregistré",
        )
        val extra = when (kind) {
            ExpeditionKind.VELO -> listOf(GearSlot.TECHNICAL to "Réparation vélo")
            ExpeditionKind.TREK -> listOf(GearSlot.TECHNICAL to "Sac pour plusieurs jours")
            ExpeditionKind.RANDONNEE -> emptyList()
        }
        return common + extra
    }

    fun addGear(exp: Expedition, slot: GearSlot, label: String, now: Long): ExpeditionResult {
        if (exp.gear.size >= MAX_GEAR) return ExpeditionResult.Rejected("$MAX_GEAR objets au plus dans la liste.")
        val clean = label.trim()
        if (clean.isEmpty() || clean.length > 80) return ExpeditionResult.Rejected("Nommez l'objet (1 à 80 caractères).")
        if (exp.gear.any { it.label.equals(clean, ignoreCase = true) }) return ExpeditionResult.Ok(exp)
        return ExpeditionResult.Ok(exp.copy(gear = exp.gear + GearItem(freshId(), slot, clean), updatedAt = now))
    }

    fun toggleGear(exp: Expedition, gearId: String, now: Long): ExpeditionResult {
        if (exp.gear.none { it.id == gearId }) return ExpeditionResult.Rejected("Objet introuvable.")
        return ExpeditionResult.Ok(exp.copy(gear = exp.gear.map { if (it.id == gearId) it.copy(packed = !it.packed) else it }, updatedAt = now))
    }

    fun removeGear(exp: Expedition, gearId: String, now: Long): ExpeditionResult {
        if (exp.gear.none { it.id == gearId }) return ExpeditionResult.Rejected("Objet introuvable.")
        return ExpeditionResult.Ok(exp.copy(gear = exp.gear.filterNot { it.id == gearId }, updatedAt = now))
    }

    fun removeStop(exp: Expedition, dayId: String, stopId: String, now: Long): ExpeditionResult =
        edit(exp, dayId, now) { day ->
            if (day.stops.none { it.id == stopId }) return ExpeditionResult.Rejected("Arrêt introuvable.")
            day.copy(stops = day.stops.filterNot { it.id == stopId })
        }

    /**
     * Range les parcours encore libres sur les journées sans parcours, dans l'ordre reçu.
     * N'ajoute ni arrêt, ni hébergement, ni activité, ni liaison entre journées.
     */
    fun propose(exp: Expedition, offers: List<RouteOffer>, now: Long): ExpeditionProposal {
        val used = exp.days.mapNotNull { it.routeId }.toMutableSet()
        val waiting = offers.filter { it.routeId.isNotBlank() && it.routeId !in used }
        var cursor = 0
        var filled = 0
        val days = exp.days.map { day ->
            if (day.routeId != null || day.role != DayRole.STAGE || cursor > waiting.lastIndex) day
            else {
                val offer = waiting[cursor++]
                used += offer.routeId
                filled++
                day.copy(routeId = offer.routeId)
            }
        }
        val known = offers.mapNotNull { it.distanceM?.takeIf { metres -> metres.isFinite() && metres > 0 } }
        val unknownDistances = offers.count { it.distanceM == null || !it.distanceM.isFinite() || it.distanceM <= 0 }
        val sum = known.sum()
        val statement = buildString {
            append("Organisation proposée à partir des parcours déjà obtenus, dans l'ordre où ils sont fournis. ")
            append("$filled journée")
            if (filled > 1) append("s")
            append(" sans parcours ")
            append(if (filled > 1) "reçoivent" else "reçoit")
            append(" un parcours. ")
            append("Les journées de repos ou de transport ne reçoivent pas de parcours. ")
            append("Aucun hébergement, accès, point d'eau, durée certaine ni liaison entre journées n'est ajouté. ")
            append("La liste d'équipement n'est pas remplie : des suggestions existent, elles ne suffisent pas. ")
            append("Aucune activité sportive n'est créée. ")
            if (known.isEmpty()) append("Aucune distance connue à sommer.")
            else {
                append("Somme des distances connues : ${km(sum)}. ")
                append("Cette somme n'est pas une longueur de trajet entre les journées.")
                if (unknownDistances > 0) append(" $unknownDistances parcours sans distance connue ")
                append(if (unknownDistances > 1) "restent en dehors de cette somme." else if (unknownDistances == 1) "reste en dehors de cette somme." else "")
            }
            val left = waiting.size - filled
            if (left > 0) append(" $left parcours restent non associés.")
            val empty = days.count { it.routeId == null && it.role == DayRole.STAGE }
            if (empty > 0) append(" $empty journée")
            if (empty > 1) append("s restent sans parcours.")
            else if (empty == 1) append(" reste sans parcours.")
        }
        return ExpeditionProposal(ExpeditionResult.Ok(exp.copy(days = days, updatedAt = now)), statement)
    }

    fun facts(route: RunningRoute?, offline: OfflineHint, coverageAreas: Int? = null): DayFacts {
        if (route == null) {
            return DayFacts(
                "Distance inconnue : le parcours n'est plus disponible et n'est pas recréé.",
                "Dénivelé inconnu.",
                "Durée non estimée.",
                "Provenance absente.",
                emptyList(),
                listOf("Parcours introuvable."),
                offlineFr(offline),
                sectionsFr(coverageAreas),
            )
        }
        val profile = OutdoorScenes.profile(route)
        val distance = if (route.distanceM.isFinite() && route.distanceM > 0) "Distance ${km(route.distanceM)}." else "Distance inconnue."
        val ascentM = route.ascentM
        val ascent = when {
            ascentM == null -> "Dénivelé inconnu."
            profile == null -> "Dénivelé positif ${ascentM.roundToInt()} m porté par la source, sans profil détaillé."
            profile.gaps.isNotEmpty() || profile.coverageFraction < 0.98 ->
                "Dénivelé positif au moins ${ascentM.roundToInt()} m, relief connu sur ${(profile.coverageFraction * 100).roundToInt()} % du profil reçu."
            else -> "Dénivelé positif ${ascentM.roundToInt()} m, relief connu sur l'ensemble du profil reçu."
        }
        val note = route.notes.firstOrNull { it.startsWith("Durée indicative") || it.startsWith("Repère d’allure") || it.startsWith("Repère de vitesse") }
        val seconds = route.durationEstimateSeconds?.takeIf { it > 0 }
        val duration = if (seconds == null) "Durée non estimée." else "Durée estimée ${hours(seconds)}. Ce n'est pas une durée certaine."
        val provenance = if (note != null) "Provenance : $note" else "Provenance absente : la durée n'est pas présentée comme sûre."
        val terrain = route.terrain.mapNotNull { item ->
            val bits = listOfNotNull(
                item.nature.takeIf { it.isNotBlank() },
                item.surface?.let { "surface $it" },
                item.access?.let { "accès indiqué : $it" },
                item.hikingGrade?.let { "cotation $it" },
                item.mtbGrade?.let { "VTT $it" },
                item.ford?.let { "gué $it" },
                item.barrier?.let { "obstacle $it" },
            )
            if (bits.isEmpty()) null else bits.joinToString(", ") + ", ${item.distanceM.roundToInt()} m reçus avec le parcours."
        }
        val unknown = buildList {
            profile?.gaps?.forEach { add(it.labelFr) }
            if (route.trailShare == null) add("Part de chemins inconnue.")
            if (route.terrain.isEmpty()) add("Caractéristiques de terrain non reçues.")
            if (profile == null) add("Profil de relief non reçu.")
        }
        return DayFacts(distance, ascent, duration, provenance, terrain, unknown, offlineFr(offline), sectionsFr(coverageAreas))
    }

    fun roadbook(
        exp: Expedition,
        routes: Map<String, RunningRoute>,
        coverageAreas: (String) -> Int? = { null },
        offline: (String) -> OfflineHint,
    ): RoadbookScene {
        val days = exp.days.mapIndexed { index, day ->
            val route = day.routeId?.let { routes[it] }
            val lines = buildList {
                add("État : ${statusFr(day.status)}.")
                add("Rôle : ${roleFr(day.role)}.")
                add(day.civilDate?.let { "Date civile choisie : $it. Sans heure." } ?: "Date non choisie.")
                when {
                    day.routeId == null -> {
                        add("Aucun parcours associé.")
                        add("Distance, dénivelé et durée : inconnus tant qu'un parcours n'est pas choisi.")
                    }
                    route == null -> {
                        add("Parcours ${day.routeId} introuvable. Il n'est pas recréé.")
                        add("Distance, dénivelé et durée : inconnus.")
                    }
                    else -> {
                        add("Parcours : ${route.name}.")
                        val facts = facts(route, offline(day.routeId), coverageAreas(day.routeId))
                        add(facts.distanceFr)
                        add(facts.ascentFr)
                        add(facts.durationFr)
                        add(facts.provenanceFr)
                        add(facts.sectionsFr)
                        if (facts.terrainFr.isEmpty()) add("Aucune caractéristique de terrain à recopier.")
                        else facts.terrainFr.forEach { add(it) }
                        facts.unknownFr.forEach { add(it) }
                        add(facts.offlineFr)
                    }
                }
                if (day.traceId != null) add("Trace enregistrée référencée : ${day.traceId}.")
                if (day.activityId != null) add("Activité du journal référencée : ${day.activityId}.")
                if (day.routeId == null) add(offlineFr(OfflineHint.ABSENT))
                if (day.stops.isEmpty()) add("Aucun arrêt déclaré.")
                else day.stops.forEach { stop ->
                    val place = if (stop.lat == null || stop.lon == null) "Sans position. Le nom n'en crée pas."
                    else "Position enregistrée (${stop.positionSourceFr}). Ce n'est pas un itinéraire calculé."
                    val water = if (stop.kind == StopKind.WATER) " ${stop.waterFr.ifBlank { "Potabilité inconnue." }}" else ""
                    add("${stopFr(stop.kind)} déclaré : ${stop.name}. $place$water" + if (stop.note.isBlank()) "" else " ${stop.note}")
                }
                if (day.notes.isNotBlank()) add("Notes : ${day.notes}")
            }
            RoadbookDay(day.id, "Journée ${index + 1} · ${day.title}", lines, lines.take(3), lines.drop(3), day.status, day.role)
        }
        return RoadbookScene(
            exp.name,
            "${kindFr(exp.kind)}. Carnet de route des journées préparées, consultable sans réseau à partir des seules données déjà enregistrées. Aucune liaison géographique n'est établie entre elles. Aucune activité sportive n'est créée parce qu'une journée est planifiée. Équipement déclaré : ${exp.gear.size}. Cette liste n'est pas présentée comme suffisante.",
            days,
        )
    }

    private fun sectionsFr(areas: Int?) = when (areas) {
        null -> "Portions de couverture : non lues. La journée les demande au contrôleur de carte hors ligne."
        0 -> "Aucune portion de couverture n'est enregistrée pour ce parcours."
        else -> "$areas portion(s) de couverture raccordée(s) au contrôleur de carte hors ligne."
    }

    private fun offlineFr(hint: OfflineHint) = when (hint) {
        OfflineHint.ABSENT -> "Pas de paquet de carte hors ligne connu pour ce parcours."
        OfflineHint.PRESENT -> "Un paquet hors ligne existe. Son adéquation au tracé actuel n'est pas revérifiée ici."
        OfflineHint.CURRENT -> "Paquet hors ligne vérifié pour le tracé courant de ce parcours."
        OfflineHint.OUTDATED -> "Paquet hors ligne périmé : il ne couvre plus le tracé courant."
        OfflineHint.FAILED -> "Préparation hors ligne interrompue ou paquet non authentifié. Rien n'est déclaré prêt."
    }

    private inline fun edit(exp: Expedition, dayId: String, now: Long, change: (ExpeditionDay) -> ExpeditionDay): ExpeditionResult {
        val index = exp.days.indexOfFirst { it.id == dayId }
        if (index < 0) return ExpeditionResult.Rejected("Journée introuvable.")
        val days = exp.days.toMutableList()
        days[index] = change(exp.days[index])
        return ExpeditionResult.Ok(exp.copy(days = days, updatedAt = now))
    }

    private fun km(metres: Double): String =
        if (metres < 1000) "${metres.roundToInt()} m" else "%.1f km".format(Locale.FRANCE, metres / 1000).replace('.', ',')

    private fun hours(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        return if (h > 0) "$h h $m min" else "$m min"
    }

    private fun freshId(): String = UUID.randomUUID().toString().replace("-", "").take(16)
}
