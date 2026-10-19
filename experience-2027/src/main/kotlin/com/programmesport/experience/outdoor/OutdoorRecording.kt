package com.programmesport.experience.outdoor

import com.programmesport.HumanDuration
import com.programmesport.OutdoorLocationStatus
import com.programmesport.TravelMode
import com.programmesport.experience.journal.SportNames
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/*
 * L'enregistrement d'une sortie, dit à la personne (décisions CV-OUTDOOR-1, 2 et 3, convergence du 18 octobre 2026).
 *
 * - Une seule entrée : « Commencer » (parcours choisi) ou « Démarrer une sortie » (sans parcours), « Revenir à la
 *   sortie » pendant une sortie. Les deux ouvrent la feuille « Commencer la sortie » ([OutdoorStart]) : le type, le texte
 *   de consentement (CV-OUTDOOR-7), puis « Annuler » · « Suivre sans enregistrer » (avec un parcours) · « Enregistrer ».
 * - Sous le titre de la page sortie, une ligne d'état ([OutingRecordingLine], CV-OUTDOOR-2), avec les phrases de pause,
 *   d'interruption et de signal de CV-OUTDOOR-8 ; la barre fixe ([OutingRecording.commands]) et ses confirmations.
 * - Hors d'Outdoor, la barre de reprise et l'avis de la carte ([OutingBadge2027]) ; après un arrêt par le téléphone, un
 *   avis non permanent ([OutingStopNotice2027]) (CV-OUTDOOR-3).
 *
 * Lexique (CV-OUTDOOR-7) : « Enregistrer » mesure et garde la trace ; « Suivre le tracé » montre la position, rien n'est
 * gardé. Dans Outdoor, l'objet est une « sortie » et sa « trace GPS ». Une distance n'est dite « mesurée » que si
 * l'enregistrement l'a mesurée : une absence n'est jamais un zéro, un temps inconnu n'est jamais affiché.
 *
 * ## Adaptateur Work (CW-OUTDOOR-007)
 *
 * Depuis `OutdoorRecordingRuntime` et `OutdoorRecordedView` (`app-ui`, branche Work) :
 * - [OutdoorKind2027] = `OutdoorKind2027.valueOf(kind.name)` (`com.programmesport.outing.OutdoorKind`) ; à l'inverse,
 *   `OutdoorKind.valueOf(kind.name)` pour `OutdoorRecordingService.command(…)` et `runtime.start(…)` ;
 * - [OutdoorRecordingPhase2027] = `OutdoorRecordingPhase2027.valueOf(view.phase.name)` ;
 * - [OutingRecordingInput2027] : `measuredM` = `view.report?.distanceM`, seulement si `view.samples >= 2` et
 *   `view.report.movingMs > 0` (sinon null : la règle « données insuffisantes » du panneau) ; `elapsedMs` =
 *   `runtime.elapsedNow()` ; `lastMeasureUtcMillis` = `timeMs` du dernier échantillon `ACCEPTED` ou `STILL` de
 *   `store.loadRecording(id).samples` ; `location` = `runtime.position.value.status` ; `silenceS` =
 *   `fix.ageMillis(SystemClock.elapsedRealtimeNanos()) / 1000` du dernier fix reçu (null avant le premier) ;
 * - [StartIntent2027.Record] : le texte de consentement est dans la feuille, « Enregistrer » le vaut. L'hôte demande
 *   les autorisations Android, lance le service avec `title = routeName ?: FREE_TITLE_FR`, `plannedM` et `routeId` du
 *   parcours, puis ouvre la page sortie. [StartIntent2027.FollowOnly] lance le suivi du tracé, sans enregistrement.
 * - [OutingCommand2027] : `PAUSE` → `OutdoorRecordingService.PAUSE` ; `RESUME` → [OutingRecording.resumeConfirm], puis
 *   autorisations et `RESUME` ; `FINISH` → [OutingRecording.finishConfirm], puis `STOP`.
 */

/** Miroir de `com.programmesport.outing.OutdoorKind` (branche Work, `ActivityRecorder.kt`). */
enum class OutdoorKind2027 { RUN, WALK, HIKE, TRAIL, BIKE, MTB, LONG_DISTANCE }

/** Miroir de `OutdoorRecordingPhase` (branche Work, `OutdoorRecordingRuntime.kt`). */
enum class OutdoorRecordingPhase2027 { EMPTY, RECORDING, PAUSED, INTERRUPTED, FINISHED }

/** Ce que la feuille reçoit de l'hôte. */
data class OutdoorStartInput2027(
    /** Mode du parcours choisi (`RunningRoute.travel`) ; null : sortie sans parcours. */
    val routeTravel: TravelMode?,
    /** Nom du parcours, rappelé sous le titre (`RunningRoute.name`). */
    val routeName: String? = null,
    /** Le type touché dans la feuille ; null tant que rien n'est touché (la présélection s'applique). */
    val chosen: OutdoorKind2027? = null,
    /** Démarrage en cours (autorisations, service) : les boutons attendent la réponse. */
    val starting: Boolean = false,
)

data class StartKind2027(val kind: OutdoorKind2027, val labelFr: String, val selected: Boolean)

data class OutdoorStartScene2027(
    val titleFr: String,
    val routeFr: String?,
    val kindsTitleFr: String,
    val kinds: List<StartKind2027>,
    /** Le texte de consentement, lu avant « Enregistrer » (CV-OUTDOOR-7). */
    val consentFr: String,
    val cancelFr: String,
    /** « Suivre sans enregistrer », seulement avec un parcours. */
    val followFr: String?,
    val recordFr: String,
    val recordEnabled: Boolean,
    /** Pourquoi « Enregistrer » attend : aucun type choisi. */
    val recordWhyNotFr: String?,
    val busy: Boolean,
)

/** Les gestes de la feuille. [Record] porte le type affiché comme choisi, jamais un type par défaut caché. */
sealed interface StartIntent2027 {
    data class Record(val kind: OutdoorKind2027) : StartIntent2027
    data object FollowOnly : StartIntent2027
    data object Cancel : StartIntent2027
}

/** Le bouton d'entrée d'Outdoor : son mot, et s'il ouvre la feuille (sinon il ramène à la page sortie). */
data class StartEntry2027(val labelFr: String, val opensSheet: Boolean)

/** Une question avant d'agir : le bouton porte le verbe de l'action, jamais « Confirmer » (CV-OUTDOOR-7). */
data class OutingConfirm2027(val titleFr: String, val bodyFr: String, val confirmFr: String, val cancelFr: String)

object OutdoorStart {
    const val TITLE_FR = "Commencer la sortie"
    const val KINDS_FR = "Type de sortie"
    const val CONSENT_TITLE_FR = "Enregistrer cette sortie ?"
    const val CONSENT_FR = "Vos positions sont gardées dans la trace de cette sortie, chiffrée sur ce téléphone. " +
        "L'enregistrement continue écran éteint, avec une notification. Android peut l'arrêter : ce qui manque n'est " +
        "jamais inventé. Pause et fin à tout moment."
    const val CANCEL_FR = "Annuler"
    const val FOLLOW_FR = "Suivre sans enregistrer"
    const val RECORD_FR = "Enregistrer"
    const val CHOOSE_KIND_FR = "Choisissez le type de sortie."
    const val START_FR = "Commencer"
    const val START_FREE_FR = "Démarrer une sortie"
    const val BACK_TO_OUTING_FR = "Revenir à la sortie"
    const val DOWNLOAD_FR = "Télécharger"
    /** Titre d'une sortie sans parcours (« Sortie libre » remplace « Activité libre »). */
    const val FREE_TITLE_FR = "Sortie libre"
    const val LONG_DISTANCE_FR = "Vélo longue distance"

    /** Les types, dans l'ordre de la feuille. */
    val KINDS = listOf(OutdoorKind2027.WALK, OutdoorKind2027.HIKE, OutdoorKind2027.RUN, OutdoorKind2027.TRAIL,
        OutdoorKind2027.BIKE, OutdoorKind2027.MTB, OutdoorKind2027.LONG_DISTANCE)

    /** Le nom d'un type : celui du journal ([SportNames]), sauf le vélo longue distance, qui n'existe que dans Outdoor. */
    fun kindFr(k: OutdoorKind2027): String = when (k) {
        OutdoorKind2027.WALK -> SportNames.fr("walk")
        OutdoorKind2027.HIKE -> SportNames.fr("hike")
        OutdoorKind2027.RUN -> SportNames.fr("run")
        OutdoorKind2027.TRAIL -> SportNames.fr("trail")
        OutdoorKind2027.BIKE -> SportNames.fr("bike")
        OutdoorKind2027.MTB -> SportNames.fr("mtb")
        OutdoorKind2027.LONG_DISTANCE -> LONG_DISTANCE_FR
    }

    /** Présélection d'après le mode du parcours : Marche → Marche, Course → Course, Vélo → Vélo (CV-JOURNAL-2). */
    fun preselected(travel: TravelMode?): OutdoorKind2027? = when (travel) {
        TravelMode.WALK -> OutdoorKind2027.WALK
        TravelMode.RUN -> OutdoorKind2027.RUN
        TravelMode.BIKE -> OutdoorKind2027.BIKE
        null -> null
    }

    /**
     * L'entrée d'Outdoor. [outingOpen] : une sortie est ouverte, enregistrée (en cours, en pause, interrompue) ou suivie
     * sans enregistrement ; le bouton y ramène au lieu d'en commencer une seconde.
     */
    fun entry(hasRoute: Boolean, outingOpen: Boolean): StartEntry2027 = when {
        outingOpen -> StartEntry2027(BACK_TO_OUTING_FR, opensSheet = false)
        hasRoute -> StartEntry2027(START_FR, opensSheet = true)
        else -> StartEntry2027(START_FREE_FR, opensSheet = true)
    }

    fun scene(i: OutdoorStartInput2027): OutdoorStartScene2027 {
        val selected = i.chosen ?: preselected(i.routeTravel)
        val route = i.routeTravel != null
        return OutdoorStartScene2027(
            titleFr = TITLE_FR,
            routeFr = i.routeName?.trim()?.takeIf { route && it.isNotEmpty() && '\n' !in it },
            kindsTitleFr = KINDS_FR,
            kinds = KINDS.map { StartKind2027(it, kindFr(it), it == selected) },
            consentFr = CONSENT_FR,
            cancelFr = CANCEL_FR,
            followFr = FOLLOW_FR.takeIf { route },
            recordFr = RECORD_FR,
            recordEnabled = selected != null && !i.starting,
            recordWhyNotFr = CHOOSE_KIND_FR.takeIf { selected == null },
            busy = i.starting,
        )
    }

    /** Le geste « Enregistrer » : le type affiché comme choisi ; rien si aucun type ne l'est. */
    fun record(s: OutdoorStartScene2027): StartIntent2027.Record? =
        s.kinds.firstOrNull { it.selected }?.takeIf { s.recordEnabled }?.let { StartIntent2027.Record(it.kind) }

    /** Le consentement seul, quand on enregistre depuis la page d'une sortie suivie sans enregistrement. */
    fun consent(): OutingConfirm2027 = OutingConfirm2027(CONSENT_TITLE_FR, CONSENT_FR, RECORD_FR, CANCEL_FR)
}

/**
 * Miroir de `OutingNotification.Kind` (PR #126, CV-OUTDOOR-9) : la carte que `OutdoorRecordingRuntime.notice` publie pour la
 * notification ET pour la barre. Une seule source d'état pour la notification, la barre, la carte et la page : ce que l'une
 * dit, les autres le disent avec les mêmes mots.
 */
enum class OutingNoticeKind2027 { RECORDING, PAUSED, SIGNAL_LOST, LOW_ACCURACY, PERMISSION_REVOKED, SERVICE_INTERRUPTED }

/** Ce que la ligne d'état, la barre de reprise et l'avis reçoivent de l'hôte (adaptateur en tête de fichier). */
data class OutingRecordingInput2027(
    val phase: OutdoorRecordingPhase2027,
    /** Distance mesurée par l'enregistrement ; null : pas encore assez de positions précises (jamais 0 à la place). */
    val measuredM: Double? = null,
    /** Temps écoulé depuis le départ, pauses comprises ; null : inconnu, rien n'est affiché. */
    val elapsedMs: Long? = null,
    /** Heure de la dernière position gardée ; null : aucune. */
    val lastMeasureUtcMillis: Long? = null,
    /** La localisation pendant l'enregistrement. */
    val location: OutdoorLocationStatus = OutdoorLocationStatus.ACTIVE,
    /** Secondes depuis la dernière position reçue ; null : aucune reçue encore. */
    val silenceS: Long? = null,
    /**
     * L-CL-29 : `OutdoorRecordingRuntime.notice.value?.kind` (`OutingNotification.Kind.name` → [OutingNoticeKind2027]) ; null
     * tant que l'hôte ne la transmet pas (les règles de [silenceS] et [location] s'appliquent alors, avec le même seuil).
     */
    val notice: OutingNoticeKind2027? = null,
)

/** Le ton de la ligne : en cours, en pause, à reprendre ou à vérifier, terminée. Jamais le rouge d'une erreur. */
enum class RecordingTone2027 { LIVE, PAUSED, ATTENTION, DONE }

/** La ligne d'état sous le titre de la page sortie (CV-OUTDOOR-2). */
data class OutingRecordingLine(
    val phase: OutdoorRecordingPhase2027,
    /** « Enregistrement · 2,4 km mesurés · 18 min écoulées », « En pause · rien n'est mesuré »… */
    val textFr: String,
    /** Le signal ou la localisation, pendant l'enregistrement et seulement quand ils manquent. */
    val signalFr: String?,
    /** Ce qui est gardé et ce qui ne l'est pas : pause, interruption, signal perdu. */
    val detailFr: String?,
    /** « Réglages de localisation », quand la localisation est coupée. */
    val actionFr: String?,
    val tone: RecordingTone2027,
    val accessibilityFr: String,
)

enum class OutingCommand2027 { PAUSE, RESUME, FINISH }

/** Un bouton de la barre fixe de la page sortie ; [primary] : le bouton plein. */
data class OutingCommandButton2027(val command: OutingCommand2027, val labelFr: String, val primary: Boolean)

/** La sortie ouverte, vue hors d'Outdoor (barre de reprise) et sur la carte Outdoor (`OutdoorNotice2027`). */
data class OutingBadge2027(
    val phase: OutdoorRecordingPhase2027,
    /** « Sortie en cours · 2,4 km · 18 min », « Sortie en pause · touchez pour reprendre »… */
    val lineFr: String,
    /** L'avis de la carte : « Sortie en cours · 2,4 km ». */
    val noticeFr: String,
    val openFr: String,
    val accessibilityFr: String,
    /** L-CL-29 : la trace a un trou (signal perdu, précision insuffisante) : la barre prend le ton « à vérifier » de la page. */
    val attention: Boolean = false,
)

/** L'avis non permanent après un arrêt non propre de l'enregistrement. */
data class OutingStopNotice2027(val titleFr: String, val bodyFr: String)

object OutingRecording {
    const val RECORDING_FR = "Enregistrement"
    const val NOT_MEASURED_YET_FR = "distance pas encore mesurée"
    const val PAUSED_FR = "En pause · rien n'est mesuré"
    const val PAUSED_DETAIL_FR = "La position n'est plus lue. À la reprise, la trace repart d'où vous serez, sans ligne droite."
    const val INTERRUPTED_FR = "Enregistrement interrompu"
    const val INTERRUPTED_DETAIL_FR = "Le téléphone a arrêté l'enregistrement. Ce qui a été mesuré est gardé ; la période sans mesure restera un trou."
    const val NO_MEASURE_FR = "aucune mesure gardée"
    const val FINISHED_FR = "Sortie terminée"
    const val SEARCHING_FR = "Recherche du signal GPS…"
    const val SIGNAL_LOST_DETAIL_FR = "La trace aura un trou : rien n'est mesuré tant qu'il ne revient pas."
    /** Mêmes mots que la notification (`OutingNotification.TEXT_ACCURACY`). */
    const val LOW_ACCURACY_FR = "Précision insuffisante : ces positions ne sont pas ajoutées à la trace."
    const val PERMISSION_INTERRUPTED_FR = "Autorisation de localisation retirée"
    const val PERMISSION_DETAIL_FR = "Le suivi s'est arrêté. Ce qui a été mesuré est gardé ; réautorisez la localisation, puis reprenez ou terminez."
    const val BAR_LOST_FR = "signal GPS perdu"
    const val BAR_ACCURACY_FR = "précision GPS insuffisante"
    const val BAR_PERMISSION_FR = "autorisation retirée"
    const val LOCATION_OFF_FR = "Localisation désactivée sur le téléphone : réactivez-la pour continuer."
    const val LOCATION_SETTINGS_FR = "Réglages de localisation"
    /**
     * Au-delà, le signal est perdu (PLANNING-GUIDANCE §B.2, D3 §4). Strictement au-delà, comme le guidage
     * (`silenceMs > 60 000`) et la notification (`OutingNotification.LOST_AFTER_MS`) : 60 s pile ne suffisent pas.
     */
    const val LOST_AFTER_S = 60L

    const val PAUSE_FR = "Pause"
    const val RESUME_FR = "Reprendre"
    const val FINISH_FR = "Terminer"

    const val BAR_RECORDING_FR = "Sortie en cours"
    const val BAR_PAUSED_FR = "Sortie en pause"
    const val BAR_PAUSED_HINT_FR = "touchez pour reprendre"
    const val BAR_INTERRUPTED_FR = "Sortie interrompue"
    const val BAR_INTERRUPTED_HINT_FR = "reprendre ou terminer"
    const val OPEN_FR = "Ouvrir"
    const val OPEN_SPOKEN_FR = "Ouvre la page de la sortie."
    const val STOPPED_BY_PHONE_FR = "Enregistrement arrêté par le téléphone"
    const val STOPPED_HINT_FR = "Ouvrez pour reprendre ou terminer."

    private val CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)
    private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)

    /** La ligne d'état de la page sortie ; null : aucun enregistrement (la page dit alors qu'elle n'enregistre pas). */
    fun line(i: OutingRecordingInput2027, nowUtcMillis: Long, zone: ZoneId): OutingRecordingLine? {
        val signal = if (i.phase == OutdoorRecordingPhase2027.RECORDING) signal(i) else null
        val (text, detail, tone) = when (i.phase) {
            OutdoorRecordingPhase2027.EMPTY -> return null
            OutdoorRecordingPhase2027.RECORDING -> Triple(
                listOfNotNull(RECORDING_FR, i.measuredM?.let(::measuredFr) ?: NOT_MEASURED_YET_FR, i.elapsedMs?.let(::elapsedFr)).joinToString(" · "),
                signal?.detailFr, if (signal?.attention == true) RecordingTone2027.ATTENTION else RecordingTone2027.LIVE)
            OutdoorRecordingPhase2027.PAUSED -> Triple(PAUSED_FR, PAUSED_DETAIL_FR, RecordingTone2027.PAUSED)
            OutdoorRecordingPhase2027.INTERRUPTED -> if (i.notice == OutingNoticeKind2027.PERMISSION_REVOKED)
                Triple("$INTERRUPTED_FR · $PERMISSION_INTERRUPTED_FR · ${lastMeasureFr(i.lastMeasureUtcMillis, nowUtcMillis, zone)}",
                    PERMISSION_DETAIL_FR, RecordingTone2027.ATTENTION)
            else Triple("$INTERRUPTED_FR · ${lastMeasureFr(i.lastMeasureUtcMillis, nowUtcMillis, zone)}",
                INTERRUPTED_DETAIL_FR, RecordingTone2027.ATTENTION)
            OutdoorRecordingPhase2027.FINISHED -> Triple(listOfNotNull(FINISHED_FR, i.measuredM?.let(::measuredFr)).joinToString(" · "),
                null, RecordingTone2027.DONE)
        }
        val action = signal?.actionFr ?: LOCATION_SETTINGS_FR.takeIf { i.phase == OutdoorRecordingPhase2027.INTERRUPTED && i.notice == OutingNoticeKind2027.PERMISSION_REVOKED }
        return OutingRecordingLine(i.phase, text, signal?.lineFr, detail, action, tone,
            listOfNotNull(text, signal?.lineFr, detail).joinToString(" ") { sentence(it) })
    }

    private class Signal(val lineFr: String, val detailFr: String? = null, val attention: Boolean = true, val actionFr: String? = null)

    /** Le signal manquant pendant l'enregistrement ; null : la position arrive. La recherche du départ n'est pas une alerte. */
    private fun signal(i: OutingRecordingInput2027): Signal? {
        val silence = i.silenceS?.coerceAtLeast(0)
        return when {
            i.location == OutdoorLocationStatus.DISABLED -> Signal(LOCATION_OFF_FR, actionFr = LOCATION_SETTINGS_FR)
            // La carte de la notification d'abord : elle et la barre disent la même chose (PR #126).
            i.notice == OutingNoticeKind2027.SIGNAL_LOST || (i.notice == null && silence != null && silence > LOST_AFTER_S) ->
                Signal(silence?.let(OutdoorGuidanceSession::signalLostFr) ?: OutdoorGuidanceSession.SIGNAL_LOST_FR, SIGNAL_LOST_DETAIL_FR)
            i.notice == OutingNoticeKind2027.LOW_ACCURACY -> Signal(LOW_ACCURACY_FR)
            i.location == OutdoorLocationStatus.STALE -> Signal(OutdoorGuidanceSession.SIGNAL_LOST_FR, SIGNAL_LOST_DETAIL_FR)
            silence == null && (i.location == OutdoorLocationStatus.INACTIVE || i.location == OutdoorLocationStatus.WAITING) ->
                Signal(SEARCHING_FR, attention = false)
            else -> null
        }
    }

    /** La barre fixe : en cours, « Pause » puis « Terminer » ; en pause ou interrompue, « Reprendre » puis « Terminer ». */
    fun commands(phase: OutdoorRecordingPhase2027): List<OutingCommandButton2027> = when (phase) {
        OutdoorRecordingPhase2027.RECORDING -> listOf(OutingCommandButton2027(OutingCommand2027.PAUSE, PAUSE_FR, true),
            OutingCommandButton2027(OutingCommand2027.FINISH, FINISH_FR, false))
        OutdoorRecordingPhase2027.PAUSED, OutdoorRecordingPhase2027.INTERRUPTED -> listOf(
            OutingCommandButton2027(OutingCommand2027.RESUME, RESUME_FR, true), OutingCommandButton2027(OutingCommand2027.FINISH, FINISH_FR, false))
        else -> emptyList()
    }

    /** Reprendre : les positions seront de nouveau gardées ; la reprise passe toujours par ce consentement visible. */
    fun resumeConfirm(): OutingConfirm2027 = OutingConfirm2027("Reprendre l'enregistrement ?",
        "Les positions seront de nouveau gardées dans la trace de cette sortie.", RESUME_FR, OutdoorStart.CANCEL_FR)

    /** Terminer : « Continuer » garde la sortie ouverte. */
    fun finishConfirm(): OutingConfirm2027 = OutingConfirm2027("Terminer la sortie ?",
        "Ce qui a été mesuré est gardé. Une sortie terminée ne peut plus être reprise. Ensuite, vous pourrez l'ajouter à votre journal sportif.",
        FINISH_FR, "Continuer")

    /** La barre de reprise et l'avis de la carte ; null : aucune sortie à reprendre (rien, ou terminée). */
    fun badge(i: OutingRecordingInput2027, nowUtcMillis: Long, zone: ZoneId): OutingBadge2027? {
        val distance = i.measuredM?.let(OutdoorScenes::km)
        var attention = false
        val (line, notice) = when (i.phase) {
            OutdoorRecordingPhase2027.RECORDING -> {
                // Le signal manquant passe avant la durée : la barre ne dit jamais « en cours » seule quand la trace a un trou.
                val gap = when {
                    i.notice == OutingNoticeKind2027.SIGNAL_LOST || (i.notice == null && (i.silenceS ?: 0) > LOST_AFTER_S) -> BAR_LOST_FR
                    i.notice == OutingNoticeKind2027.LOW_ACCURACY -> BAR_ACCURACY_FR
                    else -> null
                }
                attention = gap != null
                listOfNotNull(BAR_RECORDING_FR, distance, gap ?: i.elapsedMs?.let(::minutesFr)).joinToString(" · ") to
                    listOfNotNull(BAR_RECORDING_FR, distance, gap).joinToString(" · ")
            }
            OutdoorRecordingPhase2027.PAUSED -> "$BAR_PAUSED_FR · $BAR_PAUSED_HINT_FR" to BAR_PAUSED_FR
            OutdoorRecordingPhase2027.INTERRUPTED -> listOfNotNull(BAR_INTERRUPTED_FR,
                BAR_PERMISSION_FR.takeIf { i.notice == OutingNoticeKind2027.PERMISSION_REVOKED },
                lastMeasureFr(i.lastMeasureUtcMillis, nowUtcMillis, zone), BAR_INTERRUPTED_HINT_FR).joinToString(" · ") to BAR_INTERRUPTED_FR
            OutdoorRecordingPhase2027.EMPTY, OutdoorRecordingPhase2027.FINISHED -> return null
        }
        return OutingBadge2027(i.phase, line, notice, OPEN_FR, "${sentence(line)} $OPEN_SPOKEN_FR", attention)
    }

    /** Après un arrêt par le système : « Enregistrement arrêté par le téléphone », puis la dernière mesure. */
    fun stoppedByPhone(lastMeasureUtcMillis: Long?, nowUtcMillis: Long, zone: ZoneId): OutingStopNotice2027 =
        OutingStopNotice2027(STOPPED_BY_PHONE_FR,
            "${lastMeasureFr(lastMeasureUtcMillis, nowUtcMillis, zone).replaceFirstChar { it.uppercaseChar() }}. $STOPPED_HINT_FR")

    /** « dernière mesure à 10:42 », « … hier à 10:42 », « … le 17 oct. à 10:42 » ; « aucune mesure gardée » sans mesure. */
    fun lastMeasureFr(utcMillis: Long?, nowUtcMillis: Long, zone: ZoneId): String {
        if (utcMillis == null) return NO_MEASURE_FR
        val at = Instant.ofEpochMilli(utcMillis).atZone(zone)
        val days = ChronoUnit.DAYS.between(at.toLocalDate(), Instant.ofEpochMilli(nowUtcMillis).atZone(zone).toLocalDate())
        return when (days) {
            0L -> "dernière mesure à ${CLOCK.format(at)}"
            1L -> "dernière mesure hier à ${CLOCK.format(at)}"
            else -> "dernière mesure le ${DAY.format(at)} à ${CLOCK.format(at)}"
        }
    }

    /** « 2,4 km mesurés », « 1,5 km mesuré » : l'accord suit le nombre affiché (singulier sous 2). */
    fun measuredFr(m: Double): String {
        val shown = if (m < 1000) m.roundToInt().toDouble() else (m / 100).roundToInt() / 10.0
        return "${OutdoorScenes.km(m)} mesuré${if (shown >= 2) "s" else ""}"
    }

    /** « 18 min écoulées », « 1 min écoulée », « 1 h 12 min écoulées » ; rien sous une minute. */
    fun elapsedFr(ms: Long): String? = minutesFr(ms)?.let { "$it écoulée${if (ms / 60_000 in setOf(1L, 60L, 1440L)) "" else "s"}" }

    /** Une durée à la minute (« 18 min », « 1 h 12 min ») ; null sous une minute ou si l'horloge recule. */
    fun minutesFr(ms: Long): String? = (ms / 60_000).takeIf { it >= 1 }?.let { HumanDuration.minutes(it) }

    /** Pour TalkBack : une phrase, les points médians devenus des pauses de lecture. */
    private fun sentence(s: String): String = s.replace(" · ", ", ").trimEnd('.', '…') + "."
}
