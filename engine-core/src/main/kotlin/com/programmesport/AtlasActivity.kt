package com.programmesport

import com.programmesport.outing.OutdoorKind
import kotlin.math.abs

/**
 * Effort selon l'activité, à partir d'un profil de terrain déjà calculé.
 *
 * [AtlasSegmentEffort] reste la règle de marche. Ce lecteur ne la recopie pas
 * sur la course ni sur le vélo. Le terrain mesuré, le coût relatif et la durée
 * sont trois chiffres distincts. Aucune puissance, aucune pause, aucune descente
 * technique n'est inventée.
 */
object AtlasActivity {
    data class PaceEvidence(
        val recordingId: String,
        val observedOn: String?,
        val distanceM: Double,
        val movingSeconds: Int,
        val ascentM: Double?,
        val kind: OutdoorKind,
    )

    data class Lens(
        val travel: TravelMode,
        val outdoor: OutdoorKind? = null,
        /** Allure saisie, min/km. Distincte d'une sortie observée. */
        val enteredPaceSecondsPerKm: Int? = null,
        /** Vitesse saisie, km/h. Le vélo seulement. */
        val enteredSpeedKmh: Double? = null,
        val evidence: List<PaceEvidence> = emptyList(),
    )

    data class Figure(
        val value: Double?,
        val kind: OutingFigures.Kind,
        val source: GeoSource,
        val formulaFr: String,
    )

    data class Report(
        val travel: TravelMode,
        val terrainDistanceM: Double,
        val terrainAscentM: Double?,
        val terrainDescentM: Double?,
        val terrainKind: OutingFigures.Kind,
        /** Secondes. Null si la durée n'est pas justifiable pour cette activité. */
        val duration: Figure,
        /**
         * Mètres équivalents de planification (distance + montée).
         * Ce n'est ni une durée de course, ni une puissance, ni un RPE.
         */
        val relativeCostM: Figure,
        val paceSecondsPerKm: Double?,
        val paceRecordingIds: List<String>,
        val observedOn: List<String>,
        val causes: List<GeoCause>,
        val notes: List<String>,
        val history: History,
    )

    data class ReferenceUse(
        val recordingId: String,
        val observedOn: String?,
        val accepted: Boolean,
        val distanceRatio: Double?,
        val ascentDeltaM: Double?,
        val similarityFr: String,
        val limitFr: String,
    )

    data class History(
        val examined: Int,
        val accepted: Int,
        val dates: List<String>,
        val uses: List<ReferenceUse>,
        /** Faux tant que moins de deux sorties comparables ont été retenues. */
        val stableCapacity: Boolean,
        val limits: List<String>,
    )

    fun read(profile: AtlasSegmentEffort.Profile, lens: Lens): Report {
        val terrainKind = when {
            profile.distanceM <= 0.0 -> OutingFigures.Kind.NOT_CALCULABLE
            profile.ascentM != null && profile.kind == OutingFigures.Kind.JUSTIFIED_ESTIMATE ->
                OutingFigures.Kind.JUSTIFIED_ESTIMATE
            profile.ascentM != null -> OutingFigures.Kind.UNCERTAIN
            else -> OutingFigures.Kind.NOT_CALCULABLE
        }
        val causes = mutableListOf<GeoCause>()
        val notes = mutableListOf<String>()
        if (profile.ascentM == null) causes += GeoCause.ELEVATION_UNKNOWN
        notes += "Descente, terrain technique, météo, charge et pauses ne sont pas dans ces chiffres."
        val pace = resolvePace(profile, lens, causes, notes)
        val duration = durationOf(profile, lens, pace, causes, notes)
        val relative = relativeOf(profile, lens, causes)
        return Report(
            travel = lens.travel,
            terrainDistanceM = profile.distanceM,
            terrainAscentM = profile.ascentM,
            terrainDescentM = profile.descentM,
            terrainKind = terrainKind,
            duration = duration,
            relativeCostM = relative,
            paceSecondsPerKm = pace.secondsPerKm,
            paceRecordingIds = pace.ids,
            observedOn = pace.dates,
            causes = causes.distinct(),
            notes = notes.distinct(),
            history = pace.history,
        )
    }

    private data class Pace(
        val secondsPerKm: Double?,
        val ids: List<String>,
        val dates: List<String>,
        val fromEvidence: Boolean,
        val history: History,
    )

    private fun resolvePace(
        profile: AtlasSegmentEffort.Profile,
        lens: Lens,
        causes: MutableList<GeoCause>,
        notes: MutableList<String>,
    ): Pace {
        val judged = lens.evidence.map { evidence -> judge(evidence, profile, lens.travel) }
        val usable = judged.filter { it.pace != null }
        val dates = usable.map { it.use.observedOn?.takeIf { date -> date.isNotBlank() } ?: "date absente" }
        if (usable.any { it.use.observedOn.isNullOrBlank() }) {
            notes += "Au moins une sortie comparable n'a pas de date : fraîcheur inconnue."
        }
        val paces = usable.map { it.pace!! }
        val median = if (paces.isEmpty()) null else median(paces)
        val entered = enteredPace(lens)
        val history = historyOf(judged, median)
        if (median != null && entered != null && abs(median - entered) / entered > 0.15) {
            notes += "L'allure saisie et les sorties comparables ne concordent pas. Aucune des deux n'est choisie."
            causes += GeoCause.PACE_OR_SPEED_ABSENT
            return Pace(null, usable.map { it.use.recordingId }, dates, true, history)
        }
        if (median != null) {
            val weight = if (usable.size == 1) "une seule sortie comparable" else "${usable.size} sorties comparables, médiane"
            notes += "Allure lue sur $weight. Ce n'est pas un modèle physiologique."
            if (!history.stableCapacity) notes += "Une seule sortie ne prouve pas une capacité stable."
            return Pace(median, usable.map { it.use.recordingId }, dates, true, history)
        }
        if (entered != null) {
            notes += "Allure ou vitesse saisie, sans sortie comparable retenue."
            return Pace(entered, emptyList(), emptyList(), false, history)
        }
        return Pace(null, emptyList(), dates, false, history)
    }

    private data class Judgement(val pace: Double?, val use: ReferenceUse)

    /** Secondes par kilomètre, ou null si l'observation n'est pas comparable. */
    private fun judge(evidence: PaceEvidence, profile: AtlasSegmentEffort.Profile, travel: TravelMode): Judgement {
        fun reject(ratio: Double?, ascentDelta: Double?, similarity: String, limit: String) = Judgement(
            null,
            ReferenceUse(evidence.recordingId, evidence.observedOn, false, ratio, ascentDelta, similarity, limit),
        )
        if (family(evidence.kind) != travel) {
            return reject(null, null, "Activité d'une autre famille.", "Elle n'entre pas dans l'allure de ce mode.")
        }
        if (!evidence.distanceM.isFinite() || evidence.distanceM < 100.0 || evidence.movingSeconds !in 30..86_400) {
            return reject(null, null, "Sortie trop courte, trop longue, ou distance illisible.", "Elle n'est pas une référence d'allure.")
        }
        val route = profile.distanceM
        if (route < 100.0) {
            return reject(null, null, "Itinéraire trop court pour une comparaison.", "Aucune allure n'est déduite.")
        }
        val ratio = evidence.distanceM / route
        val ascentDelta = if (profile.ascentM != null && evidence.ascentM != null) evidence.ascentM - profile.ascentM else null
        if (ratio !in 0.80..1.20) {
            return reject(ratio, ascentDelta, "Distance hors de ±20 %.", "Une autre distance ne donne pas la durée de cet itinéraire.")
        }
        val pace = evidence.movingSeconds / (evidence.distanceM / 1000.0)
        if (!paceAllowed(travel, pace)) {
            return reject(ratio, ascentDelta, "Allure hors plage pour ce mode.", "La valeur n'est pas retenue.")
        }
        if (travel != TravelMode.BIKE) {
            val routeAscent = profile.ascentM
            val pastAscent = evidence.ascentM
            if (routeAscent == null || pastAscent == null) {
                return reject(ratio, ascentDelta, "Dénivelé manquant d'un côté.", "Une course plate et une course dont le relief est inconnu ne sont pas comparées.")
            }
            val slack = maxOf(40.0, routeAscent * 0.25)
            if (abs(routeAscent - pastAscent) > slack) {
                return reject(
                    ratio,
                    pastAscent - routeAscent,
                    "Dénivelé écarté de plus de ${slack.toInt()} m.",
                    "Même distance, relief différent : pas une estimation de durée.",
                )
            }
        }
        val similarity = "Distance à ${((ratio - 1.0) * 100).toInt()} %, dénivelé comparé, même famille."
        return Judgement(
            pace,
            ReferenceUse(
                evidence.recordingId,
                evidence.observedOn,
                true,
                ratio,
                ascentDelta,
                similarity,
                "Sortie comparable. Ce n'est pas une capacité stable à elle seule.",
            ),
        )
    }

    private fun historyOf(judged: List<Judgement>, median: Double?): History {
        val uses = judged.map { it.use }
        val accepted = uses.count { it.accepted }
        val dates = uses.map { it.observedOn?.takeIf { date -> date.isNotBlank() } ?: "date absente" }
        val limits = mutableListOf(
            "Pas une VO2max.",
            "Aucune puissance cycliste n'est estimée.",
            "Pas une prédiction précise de performance.",
        )
        if (accepted < 2) limits += "Moins de deux sorties comparables : aucune capacité stable n'est établie."
        if (accepted >= 2 && median != null) {
            val paces = judged.mapNotNull { it.pace }
            val spread = (paces.max() - paces.min()) / median
            if (spread > 0.10) {
                limits += "Les allures retenues divergent de plus de 10 %. La médiane n'est pas une prédiction."
            }
        }
        return History(
            examined = uses.size,
            accepted = accepted,
            dates = dates,
            uses = uses,
            stableCapacity = accepted >= 2,
            limits = limits,
        )
    }

    private fun enteredPace(lens: Lens): Double? = when (lens.travel) {
        TravelMode.BIKE -> {
            val speed = lens.enteredSpeedKmh
            if (speed != null && speed.isFinite() && speed in 3.0..60.0) 3600.0 / speed else null
        }
        else -> {
            val pace = lens.enteredPaceSecondsPerKm
            if (pace != null && paceAllowed(lens.travel, pace.toDouble())) pace.toDouble() else null
        }
    }

    private fun paceAllowed(travel: TravelMode, secondsPerKm: Double) = when (travel) {
        TravelMode.BIKE -> secondsPerKm in (3600.0 / 60.0)..(3600.0 / 3.0)
        TravelMode.RUN -> secondsPerKm in 150.0..900.0
        TravelMode.WALK -> secondsPerKm in 480.0..1800.0
    }

    private fun durationOf(
        profile: AtlasSegmentEffort.Profile,
        lens: Lens,
        pace: Pace,
        causes: MutableList<GeoCause>,
        notes: MutableList<String>,
    ): Figure {
        val distance = profile.distanceM
        val ascent = profile.ascentM
        if (distance < 100.0) {
            causes += GeoCause.GEOMETRY_INSUFFICIENT
            return absent("Distance trop courte pour une durée.")
        }
        return when (lens.travel) {
            TravelMode.WALK -> walkDuration(profile, notes)
            TravelMode.RUN -> runDuration(distance, ascent, pace, lens.outdoor, causes, notes)
            TravelMode.BIKE -> bikeDuration(profile, pace, lens.outdoor, causes, notes)
        }
    }

    private fun walkDuration(profile: AtlasSegmentEffort.Profile, notes: MutableList<String>): Figure {
        val seconds = profile.effortSeconds
        if (seconds == null) return absent("Durée de marche non calculée : le relief du profil n'est pas complet.")
        notes += "Même nombre que l'estimation de marche du profil. Toujours indicatif."
        return Figure(seconds, OutingFigures.Kind.JUSTIFIED_ESTIMATE, GeoSource.WALK_RULE, AtlasSegmentEffort.FORMULA_FR)
    }

    private fun runDuration(
        distance: Double,
        ascent: Double?,
        pace: Pace,
        outdoor: OutdoorKind?,
        causes: MutableList<GeoCause>,
        notes: MutableList<String>,
    ): Figure {
        val secondsPerKm = pace.secondsPerKm
        if (secondsPerKm == null) {
            causes += GeoCause.PACE_OR_SPEED_ABSENT
            return absent("Durée de course non calculée : aucune allure saisie ni sortie comparable.")
        }
        val hilly = outdoor == OutdoorKind.TRAIL || outdoor == OutdoorKind.HIKE
        if (hilly && ascent == null) {
            causes += GeoCause.ELEVATION_UNKNOWN
            return absent("Durée de trail non calculée : le dénivelé manque, l'allure de plat ne suffit pas.")
        }
        if (ascent == null && !pace.fromEvidence) {
            causes += GeoCause.RELIEF_EXCLUDED
            notes += "Allure saisie sans relief complet : durée de plat seulement, pas une durée de montagne."
            return Figure(
                distance / 1000.0 * secondsPerKm,
                OutingFigures.Kind.UNCERTAIN,
                GeoSource.ENTERED_PACE,
                "Distance × allure saisie. Relief exclu.",
            )
        }
        val flat = distance / 1000.0 * secondsPerKm
        val climb = ascent?.times(OutingFigures.CLIMB_SECONDS_PER_METRE)
        if (climb != null && ascent > 0.0 && climb >= flat * OutingFigures.CLIMB_SHARE_OF_FLAT && !pace.fromEvidence) {
            causes += GeoCause.SLOPE_TOO_STEEP
            return absent("Durée de course non calculée : l'allure de plat ne couvre pas cette montée. Aucune allure de montagne n'est inventée.")
        }
        if (hilly && ascent != null && ascent > 0.0 && !pace.fromEvidence) {
            causes += GeoCause.SLOPE_TOO_STEEP
            return absent("Durée de trail non calculée sans une sortie passée de dénivelé comparable.")
        }
        val source = if (pace.fromEvidence) GeoSource.RECEIVED_PROFILE else GeoSource.ENTERED_PACE
        val formula = if (pace.fromEvidence) {
            "Distance × médiane des allures de sorties comparables (distance ±20 %, dénivelé proche). Pas une prédiction de course."
        } else {
            "Distance × allure saisie. La montée n'est pas convertie en temps de course."
        }
        if (!pace.fromEvidence) causes += GeoCause.RELIEF_EXCLUDED
        return Figure(flat, OutingFigures.Kind.UNCERTAIN, source, formula)
    }

    private fun bikeDuration(
        profile: AtlasSegmentEffort.Profile,
        pace: Pace,
        outdoor: OutdoorKind?,
        causes: MutableList<GeoCause>,
        notes: MutableList<String>,
    ): Figure {
        val distance = profile.distanceM
        val profileAscent = profile.ascentM
        notes += "Aucune puissance n'est déduite d'une montée, d'une distance ou d'une vitesse passée."
        if (outdoor == OutdoorKind.MTB) notes += "Le VTT technique n'est pas modélisé."
        val secondsPerKm = pace.secondsPerKm
        val ascent = profileAscent
        if (ascent == null) {
            causes += GeoCause.ELEVATION_UNKNOWN
            return absent("Durée vélo non calculée : sans relief, une vitesse ne dit pas si le parcours est plat.")
        }
        if (ascent >= 30.0 || ascent / distance >= 0.02) {
            causes += GeoCause.RELIEF_EXCLUDED
            return absent("Durée vélo non calculée : la montée et une vitesse passée ne suffisent pas. Aucune puissance n'est estimée.")
        }
        if (secondsPerKm == null) {
            causes += GeoCause.PACE_OR_SPEED_ABSENT
            return absent("Durée vélo non calculée : vitesse absente.")
        }
        causes += GeoCause.RELIEF_EXCLUDED
        causes += GeoCause.ARRIVAL_NOT_RELIABLE
        return Figure(
            distance / 1000.0 * secondsPerKm,
            OutingFigures.Kind.UNCERTAIN,
            if (pace.fromEvidence) GeoSource.RECEIVED_PROFILE else GeoSource.ENTERED_SPEED,
            "Distance × vitesse, relief connu et faible. Vent, circulation et arrêts exclus. Pas une puissance.",
        )
    }

    private fun relativeOf(profile: AtlasSegmentEffort.Profile, lens: Lens, causes: MutableList<GeoCause>): Figure {
        if (lens.travel == TravelMode.BIKE) {
            return absent("Pas de coût relatif vélo : une pente sans puissance ne devient pas un effort.")
        }
        val ascent = profile.ascentM
        if (ascent == null || profile.distanceM <= 0.0) {
            return absent("Coût relatif non calculé : relief incomplet.")
        }
        val meters = profile.distanceM + ascent * OutingFigures.CLIMB_SECONDS_PER_METRE / 0.9
        val formula = if (lens.travel == TravelMode.WALK) {
            "Mètres équivalents de la règle de marche. Même hypothèse que la durée, pas une mesure."
        } else {
            "Mètres équivalents de planification (distance + montée). Ce n'est pas une durée de course."
        }
        return Figure(meters, OutingFigures.Kind.JUSTIFIED_ESTIMATE, GeoSource.WALK_RULE, formula)
    }

    private fun absent(formula: String) = Figure(null, OutingFigures.Kind.NOT_CALCULABLE, GeoSource.NONE, formula)

    private fun family(kind: OutdoorKind) = when (kind) {
        OutdoorKind.RUN, OutdoorKind.TRAIL, OutdoorKind.LONG_DISTANCE -> TravelMode.RUN
        OutdoorKind.WALK, OutdoorKind.HIKE -> TravelMode.WALK
        OutdoorKind.BIKE, OutdoorKind.MTB -> TravelMode.BIKE
    }

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }
}
