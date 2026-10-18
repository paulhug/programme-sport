package com.programmesport.experience.outdoor

import com.programmesport.HumanDuration
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/*
 * Guidage Outdoor actif (décisions `docs/contracts/PLANNING-GUIDANCE-EXPERIENCE-20261018.md` §B, qui font foi).
 *
 * Le moteur décide, l'Experience montre. G53 (`programme-sport-lab` f2ab1733 : `LiveGuidance.Update`,
 * `CourseCues.hear`, `docs/grok/G53-WORK.md`) donne la position sur le tracé, la prochaine manœuvre, l'arrivée et sa
 * source, les alertes et la phrase à dire ; ce fichier n'en recalcule rien. Il garde en mémoire la dernière annonce
 * (le moteur ne la redit pas), choisit l'état à l'écran (tableau B.2, mots exacts), dit ce qui se joue (voix,
 * vibration D3, son) selon les préférences B.3 et traduit les gestes en intentions que Codex exécute.
 *
 * ## Adaptateur Codex (CW-GUIDANCE-001)
 *
 * Les types d'entrée ont les champs et les noms d'énumération de G53 : l'adaptateur recopie, `valueOf(name)` suffit.
 * À chaque fix accepté, après `val u = guidance.feed(fix)` et `val h = cues.hear(u, fix.accuracyM)` :
 *
 * ```
 * GuidanceInput2027(
 *     fixTimeMs = fix.timeMs, lengthM = guidance.lengthM,
 *     state = GuidanceState2027.valueOf(u.state.name),
 *     alongM = u.alongM, remainingM = u.remainingM, offsetM = u.offsetM,
 *     next = u.next?.let { ManeuverInput2027(it.atM, ManeuverKind2027.valueOf(it.kind.name), it.label) },
 *     toNextM = u.toNextM,
 *     following = u.next?.let { n -> guidance.maneuvers.firstOrNull { it.atM > n.atM } }
 *         ?.let { ManeuverInput2027(it.atM, ManeuverKind2027.valueOf(it.kind.name), it.label) },
 *     eta = u.eta?.let { EtaInput2027(it.seconds, EtaSource2027.valueOf(it.source.name)) }, etaWhyNotFr = u.etaWhyNotFr,
 *     alerts = u.alerts.map { GuidanceAlert2027.valueOf(it.name) },
 *     returnToStart = u.returnToStart?.let { ReturnToStartInput2027(it.backAlongRouteM, it.forwardLoopM, it.straightLineM, it.recommendFr) },
 *     bearingToRouteDeg = null, // absent de `Update` : seulement si la plateforme le mesure, jamais deviné
 *     cue = h.cues.firstOrNull()?.let { c -> CueInput2027(c.key, CueKind2027.valueOf(c.kind.name),
 *         CuePriority2027.valueOf(c.priority.name), c.textFr, c.distanceM, c.atM, c.maneuver?.let { ManeuverKind2027.valueOf(it.name) },
 *         c.channels.map { CueChannel2027.valueOf(it.name) }.toSet(), c.haptic?.let { CueHaptic2027.valueOf(it.name) }) },
 *     quietFr = h.quietFr,
 * )
 * ```
 *
 * Puis `session = session.feed(input)`, `session.playback(input)` à jouer (TTS, vibreur, son), et
 * `session.scene(nowMs, recording)` à dessiner — de nouveau à `scene.nextChangeAtMs` (le retour sur le tracé s'efface
 * au bout de 4 s, le signal se dit perdu après 60 s sans fix), sur la même horloge que `fixTimeMs`. Les gestes
 * ([GuidanceIntent2027]) passent par `session.on(intent, nowMs)` pour l'écran, et par Codex pour l'effet :
 * `Pause` → `LiveGuidance.hold()` ; `StopGuidance` → `CourseCues.stop()` (sa phrase se joue par [GuidanceSession2027.playback]) ;
 * `ToggleVoice` / `SetPreferences` → persister [AnnouncementPrefs2027] et couper la synthèse en cours. `Resume` : le
 * moteur repart de lui-même au premier déplacement (`RESUMED`) ; l'écran, lui, reprend tout de suite.
 *
 * ## Raccord au runtime Grok (PR #102, décision CV-OUTDOOR-14)
 *
 * `OutdoorGuidanceRuntime` (G52–G55) est la capacité : même position que l'enregistrement, voix, vibreur, reprise
 * chiffrée. Son `OutdoorGuidancePanel` reste un banc de test, jamais monté dans le produit : l'écran est celui-ci. Depuis
 * `OutdoorGuidanceView` : `update` et `quietFr` donnent [GuidanceInput2027] comme ci-dessus ; `lastCue` n'entre dans
 * `cue` que si sa clé est nouvelle depuis le fix précédent (le runtime garde la dernière annonce, la session aussi) ;
 * `resumed` → [GuidanceSession2027.resumedAfterInterruption] une fois, à l'ouverture ; l'état de la synthèse vocale →
 * [GuidanceSession2027.withVoice] ; `stopAnnouncements` répond à [GuidanceIntent2027.ToggleVoice] ; `close` à
 * [GuidanceIntent2027.StopGuidance]. Les étapes du roadbook : [OutdoorStages].
 */

/** Miroir de `LiveGuidance.State`. */
enum class GuidanceState2027 { WAITING_START, ON_ROUTE, OFF_ROUTE, PAUSED, FINISHED }

/** Miroir de `LiveGuidance.ManeuverKind` : virages déduits de l'angle mesuré, étapes, tronçon non relié, arrivée. */
enum class ManeuverKind2027 {
    SLIGHT_LEFT, LEFT, SHARP_LEFT, SLIGHT_RIGHT, RIGHT, SHARP_RIGHT, U_TURN, WAYPOINT, LEG_GAP, FINISH;

    val isTurn: Boolean get() = this != WAYPOINT && this != LEG_GAP && this != FINISH
    val isSlight: Boolean get() = this == SLIGHT_LEFT || this == SLIGHT_RIGHT
}

/** Miroir de `LiveGuidance.Maneuver` (sans `angleDeg`, que l'écran ne lit pas : le genre suffit). */
data class ManeuverInput2027(val atM: Double, val kind: ManeuverKind2027, val label: String? = null)

/** Miroir de `LiveGuidance.EtaSource` : allure mesurée (G52) ou allure prévue, jamais confondues. */
enum class EtaSource2027 { MEASURED, PLANNED_SPEED }

/** Miroir de `LiveGuidance.Eta`. */
data class EtaInput2027(val seconds: Long, val source: EtaSource2027) {
    init { require(seconds >= 0) { "une arrivée dans le passé" } }
}

/** Miroir de `LiveGuidance.ReturnToStart` : par le tracé (et la boucle) ; la ligne droite n'est pas un chemin. */
data class ReturnToStartInput2027(val backAlongRouteM: Double, val forwardLoopM: Double?, val straightLineM: Double, val recommendFr: String)

/** Miroir de `LiveGuidance.Alert`. */
enum class GuidanceAlert2027 {
    OFF_ROUTE, BACK_ON_ROUTE, PAUSED, RESUMED, WAYPOINT_REACHED, FINISHED,
    FIX_IGNORED_LOW_ACCURACY, FIX_IGNORED_TIME, FIX_IGNORED_INVALID, JUMP_REJECTED, REJOINED,
}

/** Miroirs de `CourseCues.Kind`, `Priority`, `Channel`, `Haptic`. */
enum class CueKind2027 {
    STARTED, APPROACH, NOW, WAYPOINT_AHEAD, WAYPOINT_REACHED, OFF_ROUTE, BACK_ON_ROUTE, LEG_GAP, PAUSED, RESUMED, FINISHED,
    UNCERTAIN, STOPPED,
}
enum class CuePriority2027 { CRITICAL, HIGH, NORMAL }
enum class CueChannel2027 { VISUAL, SPEECH, HAPTIC }
/** Motif G53 (pas une vibration Android) ; la vibration jouée suit D3 ([CuePlayback2027.vibration]). */
enum class CueHaptic2027 { TICK, CONFIRM, WARN, ARRIVE }

/** Miroir de `CourseCues.Cue` : [textFr] est la phrase à montrer et à lire, telle quelle. */
data class CueInput2027(
    val key: String,
    val kind: CueKind2027,
    val priority: CuePriority2027,
    val textFr: String,
    val distanceM: Int?,
    /** Position sur le tracé de la manœuvre annoncée (ou de l'événement) ; relie l'annonce à `next`. */
    val atM: Double?,
    /** Null quand l'incertitude ne doit pas devenir une flèche. */
    val maneuver: ManeuverKind2027?,
    val channels: Set<CueChannel2027>,
    val haptic: CueHaptic2027?,
) {
    init { require(textFr.isNotBlank()) { "annonce vide" } }
}

/**
 * Un fix entendu : `LiveGuidance.Update` + `CourseCues.Hearing` (voir l'adaptateur en tête de fichier). Aucun champ
 * n'est déduit ici : la direction du tracé ([bearingToRouteDeg]) n'existe que si la plateforme la mesure.
 */
data class GuidanceInput2027(
    /** `Fix.timeMs`, sur la même horloge que le `nowMs` de [GuidanceSession2027.scene]. */
    val fixTimeMs: Long,
    /** `LiveGuidance.lengthM` : longueur totale du tracé. */
    val lengthM: Double,
    val state: GuidanceState2027,
    val alongM: Double?,
    val remainingM: Double?,
    /** Écart au tracé (m), quand le moteur le mesure (au-delà de 500 m, il ne le donne plus). */
    val offsetM: Double?,
    val next: ManeuverInput2027?,
    val toNextM: Double?,
    /** La manœuvre d'après `next` (`LiveGuidance.maneuvers`), dite seulement à moins de 300 m. */
    val following: ManeuverInput2027? = null,
    val eta: EtaInput2027?,
    val etaWhyNotFr: String?,
    val alerts: List<GuidanceAlert2027> = emptyList(),
    val returnToStart: ReturnToStartInput2027? = null,
    /** Direction du tracé à vol d'oiseau depuis la position, en degrés (0 = nord, sens horaire) ; null = non mesurée. */
    val bearingToRouteDeg: Double? = null,
    /** La seule annonce de ce fix (`Hearing.cues`, zéro ou une)… */
    val cue: CueInput2027? = null,
    /** …ou pourquoi rien n'est dit (`Hearing.quietFr`). Les deux absents : annonces pas encore raccordées. */
    val quietFr: String? = null,
) {
    init {
        require(lengthM >= 0) { "longueur négative" }
        require((eta == null) != (etaWhyNotFr == null)) { "l'arrivée a sa source, ou la raison de son absence — exactement l'un des deux" }
        require(cue == null || quietFr == null) { "une annonce et une raison de silence à la fois" }
        require(toNextM == null || next != null) { "une distance sans manœuvre" }
    }

    /** Précision insuffisante (règle G53 : 20 m près de la manœuvre, 35 m à l'approche, 30 m d'écart au fil). */
    val imprecise: Boolean get() = cue?.kind == CueKind2027.UNCERTAIN
}

/** La synthèse vocale de l'appareil, telle que la plateforme la déclare : jamais supposée prête. */
enum class VoiceAvailability2027 { READY, PREPARING, UNAVAILABLE }

/** Préférences d'annonces (B.3). Les défauts sont ceux de la décision ; Codex les persiste. */
data class AnnouncementPrefs2027(
    val voice: Boolean = true,
    val vibration: Boolean = true,
    /** Son de l'alerte hors tracé : désactivé par défaut (le mode silencieux et « Ne pas déranger » restent respectés). */
    val offRouteSound: Boolean = false,
    val turns: Boolean = true,
    val waypoints: Boolean = true,
)

/** Une ligne de la feuille « Annonces ». */
data class AnnouncementRow2027(val id: AnnouncementOption2027, val labelFr: String, val detailFr: String, val on: Boolean)
enum class AnnouncementOption2027 { VOICE, VIBRATION, OFF_ROUTE_SOUND, TURNS, WAYPOINTS }

/** Les gestes du guidage : des intentions, que Codex traduit en appels au moteur, à la voix et à la persistance. */
sealed interface GuidanceIntent2027 {
    data object Pause : GuidanceIntent2027
    data object Resume : GuidanceIntent2027
    /** Le guidage seul s'arrête ; la sortie et son enregistrement continuent (« Terminer la sortie » reste distinct). */
    data object StopGuidance : GuidanceIntent2027
    data object ToggleVoice : GuidanceIntent2027
    data class SetPreferences(val prefs: AnnouncementPrefs2027) : GuidanceIntent2027
}

/** Ce qui se joue pour une annonce. [speakFr] : la phrase G53, ou null (voix coupée, sujet non annoncé). */
data class CuePlayback2027(
    val speakFr: String?,
    /** La vibration de la politique D3 pour cet événement ([OutdoorGuidance.rule]), ou aucune. */
    val vibration: GuidanceVibration,
    /** Le motif G53, pour l'effet choisi par Codex ; null quand rien ne vibre. */
    val motif: CueHaptic2027?,
    val sound: Boolean,
) {
    val silent: Boolean get() = speakFr == null && vibration == GuidanceVibration.NONE && !sound
}

/** Les états du tableau B.2 (plus l'annonce brève d'un événement, et l'arrêt). */
enum class GuidancePhase2027 {
    WAITING, MANEUVER, STRAIGHT, IMPRECISE, OFF_ROUTE, BACK_ON_ROUTE, NOTICE, LEG_GAP, PAUSED, SIGNAL_LOST, ARRIVED, STOPPED,
}

/** Le pictogramme d'une manœuvre. Jamais pour une position imprécise, un hors-tracé, une pause. */
enum class ManeuverPictogram2027 { STRAIGHT, SLIGHT_LEFT, LEFT, SHARP_LEFT, SLIGHT_RIGHT, RIGHT, SHARP_RIGHT, U_TURN, WAYPOINT, FINISH, LEG_GAP }

/** Teinte du bandeau : le guidage, la prudence (hors tracé, jamais le rouge d'erreur), le calme (attente, pause), l'arrivée. */
enum class GuidanceTone2027 { GUIDE, CAUTION, QUIET, DONE }

enum class GuidancePauseAction2027 { PAUSE, RESUME }

/** Bandeau haut (B.1) : deux lignes au plus, sous le pictogramme la distance qui reste jusqu'à la manœuvre. */
data class GuidanceTop2027(
    val phase: GuidancePhase2027,
    val pictogram: ManeuverPictogram2027?,
    val distanceFr: String?,
    val lineFr: String,
    val secondFr: String?,
    val tone: GuidanceTone2027,
)

/** Bande basse (B.1) : progression, reste, arrivée sourcée ou expliquée ; hors tracé, le retour au départ. */
data class GuidanceBottom2027(
    /** 0 à 1 le long du tracé ; 0 = vide (pas encore sur le tracé). */
    val progress: Double,
    val remainingFr: String?,
    /** « ≈ 38 min d'après votre allure » ou « Arrivée non estimée : … » ; null seulement une fois arrivé. */
    val arrivalFr: String?,
    val arrivalEstimated: Boolean,
    val returnToStartFr: String?,
    /** Pause ou signal perdu : les valeurs restent celles du dernier fix, montrées figées. */
    val frozen: Boolean,
)

data class GuidanceScene2027(
    val top: GuidanceTop2027,
    /** Null une fois le guidage arrêté. */
    val bottom: GuidanceBottom2027?,
    val voiceOn: Boolean,
    /** False : la voix ne peut pas être activée sur cet appareil (le bouton le dit, sans basculer). */
    val voiceAvailable: Boolean,
    /** « Voix indisponible… » ou « Préparation de la voix… » ; null quand la voix est prête. */
    val voiceNoteFr: String?,
    val pauseAction: GuidancePauseAction2027?,
    val canStop: Boolean,
    /** La question avant d'arrêter, seulement si l'enregistrement tourne ; sinon l'arrêt est immédiat. */
    val stopConfirmFr: String?,
    /** La feuille « Annonces » s'ouvre avant le départ ou en pause (la voix se coupe à tout moment, au bandeau). */
    val announcementsAvailable: Boolean,
    /** La ligne D3 du même instant, pour le panneau de sortie existant et la notification d'écran verrouillé. */
    val line: GuidanceLine?,
    /** Quand la scène changera d'elle-même (annonce brève qui s'efface, signal perdu) : redessiner à cet instant. */
    val nextChangeAtMs: Long?,
)

object OutdoorGuidanceSession {
    const val WAITING_FR = "Rejoignez le tracé pour lancer le guidage."
    const val STRAIGHT_FR = "Suivez le tracé."
    const val IMPRECISE_FR = "Position imprécise : la manœuvre sera annoncée quand elle sera fiable."
    const val OFF_ROUTE_FR = "Vous vous éloignez du parcours"
    const val BACK_ON_ROUTE_FR = "Vous avez retrouvé votre itinéraire."
    const val LEG_GAP_FR = "Le tronçon suivant n'est pas relié. Aucun chemin n'est inventé."
    const val PAUSED_FR = "Guidage en pause"
    const val RESUME_FR = "Reprendre"
    const val PAUSE_FR = "Pause"
    const val STOP_FR = "Arrêter le guidage"
    const val SIGNAL_LOST_FR = "Signal GPS perdu"
    const val ARRIVED_FR = "Vous êtes arrivé."
    const val STOPPED_FR = "Guidage arrêté."
    const val STOP_CONFIRM_FR = "Le guidage s'arrête, l'enregistrement continue."
    const val DONE_FR = "Parcours terminé"
    const val RESUMED_FR = "Guidage repris là où vous en étiez."
    const val RESUMED_NOTE_FR = "Les annonces déjà faites ne sont pas répétées."
    const val VOICE_UNAVAILABLE_FR = "Voix indisponible sur ce téléphone : les annonces s'affichent seulement."
    const val VOICE_PREPARING_FR = "Préparation de la voix…"
    const val NO_ETA_POSITION_FR = "Arrivée non estimée : position sur le tracé inconnue"
    const val NO_ETA_PACE_FR = "Arrivée non estimée : aucune allure mesurée encore"
    /** Phrase G53 de l'alerte hors tracé, redite aux rappels D3 (2 puis 5 min). */
    const val OFF_ROUTE_SPOKEN_FR = "Vous vous éloignez du parcours."

    /** Une annonce brève (retour sur le tracé, lancement, reprise, étape atteinte) reste 4 s, puis la manœuvre. */
    const val NOTICE_MS = 4_000L
    /** « Ensuite » : seulement si la manœuvre d'après est connue à moins de 300 m. */
    const val FOLLOWING_WITHIN_M = 300.0
    /**
     * Fenêtres d'annonce de G53 (`CourseCues.Options`) : au-delà, rien n'est à annoncer et l'écran dit « Suivez le
     * tracé. ». Recopiées pour lire la même chose que la voix, pas une nouvelle règle.
     */
    const val APPROACH_M = 150.0
    const val WAYPOINT_APPROACH_M = 300.0

    private val MANEUVER_CUES = setOf(CueKind2027.APPROACH, CueKind2027.NOW, CueKind2027.WAYPOINT_AHEAD, CueKind2027.LEG_GAP, CueKind2027.UNCERTAIN)
    private val NOTICE_CUES = setOf(CueKind2027.STARTED, CueKind2027.BACK_ON_ROUTE, CueKind2027.RESUMED, CueKind2027.WAYPOINT_REACHED)

    internal fun isManeuverCue(c: CueInput2027) = c.kind in MANEUVER_CUES
    internal fun isNoticeCue(c: CueInput2027) = c.kind in NOTICE_CUES

    /** Distance d'une manœuvre ou d'un écart : à 10 m près sous le kilomètre (« 120 m »), puis « 1,2 km ». */
    fun distanceFr(m: Double): String = if (m < 995) "${((m / 10).roundToInt() * 10).coerceAtLeast(10)} m" else OutdoorScenes.km(maxOf(m, 1_000.0))

    /** Huit directions, à vol d'oiseau. */
    fun compassFr(deg: Double): String {
        val i = ((((deg % 360) + 360) % 360 + 22.5) / 45).toInt() % 8
        return listOf("au nord", "au nord-est", "à l'est", "au sud-est", "au sud", "au sud-ouest", "à l'ouest", "au nord-ouest")[i]
    }

    /** Nom court d'une manœuvre (D3 : géométrie et étape, jamais une rue). */
    fun maneuverFr(m: ManeuverInput2027): String = when (m.kind) {
        ManeuverKind2027.SLIGHT_LEFT -> "Légèrement à gauche"
        ManeuverKind2027.LEFT -> "À gauche"
        ManeuverKind2027.SHARP_LEFT -> "Franchement à gauche"
        ManeuverKind2027.SLIGHT_RIGHT -> "Légèrement à droite"
        ManeuverKind2027.RIGHT -> "À droite"
        ManeuverKind2027.SHARP_RIGHT -> "Franchement à droite"
        ManeuverKind2027.U_TURN -> "Demi-tour"
        ManeuverKind2027.WAYPOINT -> label(m)?.let { "Étape $it" } ?: "Étape"
        ManeuverKind2027.LEG_GAP -> "Tronçon non relié"
        ManeuverKind2027.FINISH -> "Arrivée"
    }

    /** Ce que dit un pictogramme à TalkBack. */
    fun pictogramFr(p: ManeuverPictogram2027): String = when (p) {
        ManeuverPictogram2027.STRAIGHT -> "Tout droit"
        ManeuverPictogram2027.SLIGHT_LEFT -> "Légèrement à gauche"
        ManeuverPictogram2027.LEFT -> "À gauche"
        ManeuverPictogram2027.SHARP_LEFT -> "Franchement à gauche"
        ManeuverPictogram2027.SLIGHT_RIGHT -> "Légèrement à droite"
        ManeuverPictogram2027.RIGHT -> "À droite"
        ManeuverPictogram2027.SHARP_RIGHT -> "Franchement à droite"
        ManeuverPictogram2027.U_TURN -> "Demi-tour"
        ManeuverPictogram2027.WAYPOINT -> "Étape"
        ManeuverPictogram2027.FINISH -> "Arrivée"
        ManeuverPictogram2027.LEG_GAP -> "Tronçon non relié"
    }

    fun pictogram(k: ManeuverKind2027): ManeuverPictogram2027 = ManeuverPictogram2027.valueOf(k.name)

    private fun label(m: ManeuverInput2027) = m.label?.trim()?.takeIf { it.isNotEmpty() && '\n' !in it }

    /** L'arrivée avec sa source, ou pourquoi elle manque (B.1). */
    fun arrivalFr(eta: EtaInput2027?, remainingM: Double?): String = when {
        eta != null -> "≈ ${HumanDuration.minutes((eta.seconds / 60.0).roundToLong().coerceAtLeast(1))} " +
            if (eta.source == EtaSource2027.MEASURED) "d'après votre allure" else "d'après l'allure prévue"
        remainingM == null -> NO_ETA_POSITION_FR
        else -> NO_ETA_PACE_FR
    }

    /** Le retour au départ du moteur, par le tracé ; la boucle quand continuer est plus court. Jamais la ligne droite. */
    fun returnToStartFr(r: ReturnToStartInput2027): String {
        val loop = r.forwardLoopM?.takeIf { it < r.backAlongRouteM }
        return if (loop != null) "Revenir au départ : ${OutdoorScenes.km(loop)} par le tracé, en continuant la boucle"
        else "Revenir au départ : ${OutdoorScenes.km(r.backAlongRouteM)} par le tracé"
    }

    /** « dernière position il y a 1 min » : la durée exacte du silence, à la minute. */
    fun signalLostFr(silenceS: Long): String = "$SIGNAL_LOST_FR · dernière position il y a ${HumanDuration.minutes((silenceS / 60).coerceAtLeast(1))}"

    /**
     * La ligne D3 du même fix ([GuidanceLine]) : manœuvre franche et sa distance, reste, arrivée sourcée, hors tracé.
     * Les virages légers ne s'y annoncent pas (ils restent dits par la voix G53 quand le moteur les annonce).
     */
    fun line(i: GuidanceInput2027): GuidanceLine {
        val next = i.next?.takeIf { i.state == GuidanceState2027.ON_ROUTE && !it.kind.isSlight }
        val off = if (i.state == GuidanceState2027.OFF_ROUTE) OffRouteLine(
            i.offsetM?.let { "à ${distanceFr(it)} du tracé" } ?: "loin du tracé",
            i.bearingToRouteDeg?.let(::compassFr),
            i.returnToStart?.let(::returnToStartFr),
        ) else null
        val arrival = if (i.state == GuidanceState2027.FINISHED) ARRIVED_FR else arrivalFr(i.eta, i.remainingM)
        return GuidanceLine(
            nextFr = next?.let(::maneuverFr),
            toNextFr = next?.let { i.toNextM?.let(::distanceFr) },
            remainingFr = i.remainingM?.let(OutdoorScenes::km),
            etaFr = arrival.takeIf { i.eta != null },
            etaWhyNotFr = arrival.takeIf { i.eta == null },
            offRoute = off,
        )
    }

    /** Les cinq réglages de la feuille « Annonces », dans l'ordre B.3. */
    fun rows(p: AnnouncementPrefs2027): List<AnnouncementRow2027> = listOf(
        AnnouncementRow2027(AnnouncementOption2027.VOICE, "Voix", "Lire les annonces à voix haute.", p.voice),
        AnnouncementRow2027(AnnouncementOption2027.VIBRATION, "Vibrations", "Vibrer à chaque annonce.", p.vibration),
        AnnouncementRow2027(AnnouncementOption2027.OFF_ROUTE_SOUND, "Son de l'alerte hors tracé", "Un son quand vous quittez le parcours. Le mode silencieux reste respecté.", p.offRouteSound),
        AnnouncementRow2027(AnnouncementOption2027.TURNS, "Annoncer les virages", "Dire chaque virage avant d'y arriver.", p.turns),
        AnnouncementRow2027(AnnouncementOption2027.WAYPOINTS, "Annoncer les étapes", "Dire l'étape qui approche, puis l'étape atteinte.", p.waypoints),
    )

    fun toggle(p: AnnouncementPrefs2027, o: AnnouncementOption2027): AnnouncementPrefs2027 = when (o) {
        AnnouncementOption2027.VOICE -> p.copy(voice = !p.voice)
        AnnouncementOption2027.VIBRATION -> p.copy(vibration = !p.vibration)
        AnnouncementOption2027.OFF_ROUTE_SOUND -> p.copy(offRouteSound = !p.offRouteSound)
        AnnouncementOption2027.TURNS -> p.copy(turns = !p.turns)
        AnnouncementOption2027.WAYPOINTS -> p.copy(waypoints = !p.waypoints)
    }

    private enum class Topic { TURNS, WAYPOINTS, ALWAYS }

    private fun topic(c: CueInput2027, next: ManeuverKind2027?): Topic = when (c.kind) {
        CueKind2027.APPROACH, CueKind2027.NOW, CueKind2027.UNCERTAIN -> when (val k = c.maneuver ?: next) {
            null, ManeuverKind2027.FINISH, ManeuverKind2027.LEG_GAP -> Topic.ALWAYS
            ManeuverKind2027.WAYPOINT -> Topic.WAYPOINTS
            else -> if (k.isTurn) Topic.TURNS else Topic.ALWAYS
        }
        CueKind2027.WAYPOINT_AHEAD, CueKind2027.WAYPOINT_REACHED -> Topic.WAYPOINTS
        else -> Topic.ALWAYS
    }

    private fun event(k: CueKind2027): GuidanceEvent = when (k) {
        CueKind2027.OFF_ROUTE -> GuidanceEvent.OFF_ROUTE
        CueKind2027.BACK_ON_ROUTE -> GuidanceEvent.BACK_ON_ROUTE
        CueKind2027.FINISHED -> GuidanceEvent.ARRIVAL
        else -> GuidanceEvent.MANEUVER
    }

    /**
     * Les canaux G53 passés aux préférences : la voix lit [CueInput2027.textFr] si elle est active et que le canal
     * `SPEECH` est demandé ; la vibration suit la politique D3 de l'événement quand G53 demande `HAPTIC` ; le son, seulement
     * pour l'alerte hors tracé et s'il est choisi. Virages ou étapes non annoncés : rien ne se joue, l'écran les montre.
     * [next] : la manœuvre en cours, pour classer une incertitude (G53 ne la rattache à aucune flèche).
     */
    fun playback(c: CueInput2027, p: AnnouncementPrefs2027, next: ManeuverKind2027? = null): CuePlayback2027 {
        val muted = when (topic(c, next)) { Topic.TURNS -> !p.turns; Topic.WAYPOINTS -> !p.waypoints; Topic.ALWAYS -> false }
        if (muted) return CuePlayback2027(null, GuidanceVibration.NONE, null, false)
        val vibrate = p.vibration && CueChannel2027.HAPTIC in c.channels && c.haptic != null
        return CuePlayback2027(
            speakFr = c.textFr.takeIf { p.voice && CueChannel2027.SPEECH in c.channels },
            vibration = if (vibrate) OutdoorGuidance.rule(event(c.kind)).vibration else GuidanceVibration.NONE,
            motif = c.haptic.takeIf { vibrate },
            sound = p.offRouteSound && c.kind == CueKind2027.OFF_ROUTE && OutdoorGuidance.rule(GuidanceEvent.OFF_ROUTE).sound,
        )
    }

    /** Un rappel D3 hors tracé (2 min, puis 5 min après l'alerte) : la même phrase, la même vibration, le son s'il est choisi. */
    fun offRouteReminder(p: AnnouncementPrefs2027): CuePlayback2027 {
        val rule = OutdoorGuidance.rule(GuidanceEvent.OFF_ROUTE)
        return CuePlayback2027(OFF_ROUTE_SPOKEN_FR.takeIf { p.voice && rule.voice },
            if (p.vibration) rule.vibration else GuidanceVibration.NONE, CueHaptic2027.WARN.takeIf { p.vibration }, p.offRouteSound && rule.sound)
    }

    /** La confirmation d'arrêt, seulement si l'enregistrement tourne. */
    fun stopConfirmationFr(recording: Boolean): String? = STOP_CONFIRM_FR.takeIf { recording }
}

/**
 * La session de guidage vue par l'écran : le dernier fix entendu, les dernières annonces (le moteur ne les redit pas),
 * la pause demandée, l'arrêt, les préférences. Immuable : chaque fix, chaque geste en rend une nouvelle.
 */
data class GuidanceSession2027(
    val prefs: AnnouncementPrefs2027 = AnnouncementPrefs2027(),
    val last: GuidanceInput2027? = null,
    /** Dernière annonce de manœuvre (approche, maintenant, étape à venir, tronçon, incertitude) et son instant. */
    val maneuverCue: CueInput2027? = null,
    val maneuverAtMs: Long? = null,
    /** Dernière annonce brève (lancement, retour sur le tracé, reprise, étape atteinte) et son instant. */
    val noticeCue: CueInput2027? = null,
    val noticeAtMs: Long? = null,
    val offRouteSinceMs: Long? = null,
    /** Pause demandée (true) ou reprise demandée (false) que le moteur n'a pas encore suivie ; null = l'état du moteur. */
    val userPause: Boolean? = null,
    val stoppedAtMs: Long? = null,
    val voice: VoiceAvailability2027 = VoiceAvailability2027.READY,
    /** Guidage rouvert sur un instantané (après une interruption du téléphone) : dit 4 s, une fois. */
    val resumedAtMs: Long? = null,
) {
    val stopped: Boolean get() = stoppedAtMs != null

    fun withVoice(v: VoiceAvailability2027): GuidanceSession2027 = copy(voice = v)

    fun resumedAfterInterruption(nowMs: Long): GuidanceSession2027 = if (stopped) this else copy(resumedAtMs = nowMs)

    fun feed(i: GuidanceInput2027): GuidanceSession2027 {
        if (stopped) return this
        val c = i.cue
        val resumed = GuidanceAlert2027.RESUMED in i.alerts || c?.kind == CueKind2027.RESUMED
        return copy(
            last = i,
            maneuverCue = if (c != null && OutdoorGuidanceSession.isManeuverCue(c)) c else maneuverCue,
            maneuverAtMs = if (c != null && OutdoorGuidanceSession.isManeuverCue(c)) i.fixTimeMs else maneuverAtMs,
            noticeCue = if (c != null && OutdoorGuidanceSession.isNoticeCue(c)) c else noticeCue,
            noticeAtMs = if (c != null && OutdoorGuidanceSession.isNoticeCue(c)) i.fixTimeMs else noticeAtMs,
            offRouteSinceMs = if (i.state == GuidanceState2027.OFF_ROUTE) offRouteSinceMs ?: i.fixTimeMs else null,
            userPause = when (userPause) {
                true -> if (resumed) null else true
                false -> if (i.state == GuidanceState2027.PAUSED) false else null
                null -> null
            },
        )
    }

    /** L'effet d'un geste sur l'écran ; Codex en fait l'effet réel (moteur, voix, persistance). */
    fun on(intent: GuidanceIntent2027, nowMs: Long): GuidanceSession2027 = when (intent) {
        GuidanceIntent2027.Pause -> if (stopped) this else copy(userPause = true)
        GuidanceIntent2027.Resume -> copy(userPause = if (last?.state == GuidanceState2027.PAUSED) false else null)
        GuidanceIntent2027.StopGuidance -> if (stopped) this else copy(stoppedAtMs = nowMs, userPause = null)
        GuidanceIntent2027.ToggleVoice -> copy(prefs = prefs.copy(voice = !prefs.voice))
        is GuidanceIntent2027.SetPreferences -> copy(prefs = intent.prefs)
    }

    /** Ce qui se joue pour l'annonce de ce fix, ou null s'il n'y en a pas. */
    fun playback(i: GuidanceInput2027): CuePlayback2027? = i.cue?.let { c ->
        OutdoorGuidanceSession.playback(c, prefs, i.next?.kind).let { if (voice == VoiceAvailability2027.UNAVAILABLE) it.copy(speakFr = null) else it }
    }

    private fun voiceNote() = when (voice) {
        VoiceAvailability2027.READY -> null
        VoiceAvailability2027.PREPARING -> OutdoorGuidanceSession.VOICE_PREPARING_FR.takeIf { prefs.voice }
        VoiceAvailability2027.UNAVAILABLE -> OutdoorGuidanceSession.VOICE_UNAVAILABLE_FR
    }

    /** Alertes hors tracé dues (D3 : tout de suite, à 2 puis 5 min) ; la première est l'annonce G53 elle-même. */
    fun offRouteAlertsDue(nowMs: Long): Int = offRouteSinceMs?.let { OutdoorGuidance.alertsDue(GuidanceEvent.OFF_ROUTE, (nowMs - it) / 1000) } ?: 0

    private fun paused(i: GuidanceInput2027?) = userPause == true || (i?.state == GuidanceState2027.PAUSED && userPause != false)

    fun scene(nowMs: Long, recording: Boolean): GuidanceScene2027? {
        val s = OutdoorGuidanceSession
        val i = last
        stoppedAtMs?.let { at ->
            if (nowMs - at >= s.NOTICE_MS) return null
            return GuidanceScene2027(GuidanceTop2027(GuidancePhase2027.STOPPED, null, null, s.STOPPED_FR, null, GuidanceTone2027.QUIET),
                null, prefs.voice && voice != VoiceAvailability2027.UNAVAILABLE, voice != VoiceAvailability2027.UNAVAILABLE, voiceNote(), null, canStop = false, stopConfirmFr = null, announcementsAvailable = false, line = null, nextChangeAtMs = at + s.NOTICE_MS)
        }
        val finished = i != null && (i.state == GuidanceState2027.FINISHED || GuidanceAlert2027.FINISHED in i.alerts)
        val paused = !finished && paused(i)
        val silenceMs = i?.let { nowMs - it.fixTimeMs }
        val lost = !finished && !paused && silenceMs != null && silenceMs > OutdoorGuidance.SIGNAL_LOST_AFTER_S * 1000L
        val notice = noticeCue?.takeIf { noticeAtMs != null && nowMs - noticeAtMs < s.NOTICE_MS && (maneuverAtMs == null || noticeAtMs >= maneuverAtMs) }
        val resumedNotice = resumedAtMs?.takeIf { nowMs - it < s.NOTICE_MS && (noticeAtMs == null || noticeAtMs < it) && (maneuverAtMs == null || maneuverAtMs < it) }
        val top = when {
            finished -> GuidanceTop2027(GuidancePhase2027.ARRIVED, ManeuverPictogram2027.FINISH, null, s.ARRIVED_FR, null, GuidanceTone2027.DONE)
            paused -> GuidanceTop2027(GuidancePhase2027.PAUSED, null, null, s.PAUSED_FR, null, GuidanceTone2027.QUIET)
            lost -> GuidanceTop2027(GuidancePhase2027.SIGNAL_LOST, null, null, s.signalLostFr(silenceMs!! / 1000), null, GuidanceTone2027.QUIET)
            resumedNotice != null && i?.state != GuidanceState2027.OFF_ROUTE ->
                GuidanceTop2027(GuidancePhase2027.NOTICE, null, null, s.RESUMED_FR, s.RESUMED_NOTE_FR, GuidanceTone2027.GUIDE)
            i == null || i.state == GuidanceState2027.WAITING_START ->
                GuidanceTop2027(GuidancePhase2027.WAITING, null, null, s.WAITING_FR, null, GuidanceTone2027.QUIET)
            i.state == GuidanceState2027.OFF_ROUTE -> GuidanceTop2027(GuidancePhase2027.OFF_ROUTE, null, null,
                s.OFF_ROUTE_FR + (i.offsetM?.let { " · à ${s.distanceFr(it)} du tracé" } ?: ""),
                i.bearingToRouteDeg?.let { "Tracé : ${s.compassFr(it)}, à vol d'oiseau" }, GuidanceTone2027.CAUTION)
            notice != null -> GuidanceTop2027(
                if (notice.kind == CueKind2027.BACK_ON_ROUTE) GuidancePhase2027.BACK_ON_ROUTE else GuidancePhase2027.NOTICE,
                if (notice.kind == CueKind2027.WAYPOINT_REACHED) ManeuverPictogram2027.WAYPOINT else ManeuverPictogram2027.STRAIGHT,
                null, notice.textFr, null, GuidanceTone2027.GUIDE)
            else -> onRoute(i)
        }
        val bottom = when {
            finished -> GuidanceBottom2027(1.0, s.DONE_FR, null, false, null, frozen = false)
            else -> GuidanceBottom2027(
                progress = i?.alongM?.let { a -> if (i.lengthM > 0) (a / i.lengthM).coerceIn(0.0, 1.0) else 0.0 } ?: 0.0,
                remainingFr = i?.remainingM?.let { "Reste ${OutdoorScenes.km(it)}" },
                arrivalFr = s.arrivalFr(i?.eta, i?.remainingM),
                arrivalEstimated = i?.eta != null,
                returnToStartFr = i?.returnToStart?.takeIf { top.phase == GuidancePhase2027.OFF_ROUTE }?.let(s::returnToStartFr),
                frozen = paused || lost,
            )
        }
        val engineState = i?.state
        val pauseAction = when {
            finished -> null
            paused -> GuidancePauseAction2027.RESUME
            engineState == null || engineState == GuidanceState2027.WAITING_START -> null
            else -> GuidancePauseAction2027.PAUSE
        }
        val changes = listOfNotNull(
            notice?.let { noticeAtMs!! + s.NOTICE_MS },
            resumedNotice?.let { it + s.NOTICE_MS },
            i?.takeIf { !finished && !paused }?.let { f ->
                val limit = OutdoorGuidance.SIGNAL_LOST_AFTER_S * 1000L
                if (!lost) f.fixTimeMs + limit + 1 else f.fixTimeMs + ((silenceMs!! / 60_000) + 1) * 60_000
            },
        )
        return GuidanceScene2027(
            top = top,
            bottom = bottom,
            voiceOn = prefs.voice && voice != VoiceAvailability2027.UNAVAILABLE,
            voiceAvailable = voice != VoiceAvailability2027.UNAVAILABLE,
            voiceNoteFr = voiceNote(),
            pauseAction = pauseAction,
            canStop = !finished,
            stopConfirmFr = s.stopConfirmationFr(recording),
            announcementsAvailable = top.phase == GuidancePhase2027.WAITING || top.phase == GuidancePhase2027.PAUSED,
            line = i?.let(s::line),
            nextChangeAtMs = changes.minOrNull(),
        )
    }

    /** Sur le tracé : l'annonce G53 de la manœuvre en cours, telle quelle ; sinon la manœuvre si elle est proche ; sinon suivre. */
    private fun onRoute(i: GuidanceInput2027): GuidanceTop2027 {
        val s = OutdoorGuidanceSession
        val next = i.next
        val cue = maneuverCue?.takeIf { c -> next != null && c.atM != null && abs(c.atM - next.atM) < .5 }
        val distance = i.toNextM?.let(s::distanceFr)
        val following = i.following?.takeIf { f -> i.alongM != null && f.atM - i.alongM <= s.FOLLOWING_WITHIN_M }
            ?.let { "Ensuite : " + s.maneuverFr(it).replaceFirstChar(Char::lowercaseChar) }
        val window = next?.let { if (it.kind == ManeuverKind2027.WAYPOINT) s.WAYPOINT_APPROACH_M else s.APPROACH_M }
        val near = next != null && i.toNextM != null && i.toNextM <= window!!
        return when {
            cue?.kind == CueKind2027.UNCERTAIN ->
                GuidanceTop2027(GuidancePhase2027.IMPRECISE, null, null, s.IMPRECISE_FR, null, GuidanceTone2027.QUIET)
            cue?.kind == CueKind2027.LEG_GAP || (cue == null && near && next!!.kind == ManeuverKind2027.LEG_GAP) ->
                GuidanceTop2027(GuidancePhase2027.LEG_GAP, ManeuverPictogram2027.LEG_GAP, distance, s.LEG_GAP_FR, following, GuidanceTone2027.GUIDE)
            cue != null -> GuidanceTop2027(GuidancePhase2027.MANEUVER, s.pictogram(cue.maneuver ?: next!!.kind), distance, cue.textFr, following,
                GuidanceTone2027.GUIDE)
            near && !next!!.kind.isSlight -> GuidanceTop2027(GuidancePhase2027.MANEUVER, s.pictogram(next.kind), distance,
                "${s.maneuverFr(next)} dans $distance", following, GuidanceTone2027.GUIDE)
            else -> GuidanceTop2027(GuidancePhase2027.STRAIGHT, ManeuverPictogram2027.STRAIGHT, null, s.STRAIGHT_FR, null, GuidanceTone2027.GUIDE)
        }
    }
}
