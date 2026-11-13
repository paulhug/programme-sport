package com.programmesport.adaptive

import com.programmesport.RunningRoute
import com.programmesport.nav.CourseCues
import com.programmesport.nav.LiveGuidance
import com.programmesport.outing.OutdoorFollow
import com.programmesport.outing.OutdoorGuidanceUse
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.Roadbook
import com.programmesport.outing.RoadbookFollow
import com.programmesport.outing.RoadbookSheet
import com.programmesport.privacy.ResumeSnapshotStore
import java.io.File
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ce que l'écran montre du guidage. Rien n'est calculé ici : tout vient d'[OutdoorFollow]. */
data class OutdoorGuidanceView(
    val active: Boolean = false,
    val routeName: String? = null,
    val announcing: Boolean = false,
    val resumed: Boolean = false,
    val update: LiveGuidance.Update? = null,
    val lastCue: CourseCues.Cue? = null,
    val quietFr: String? = null,
    val sheet: RoadbookSheet.Sheet? = null,
    val roadbook: RoadbookFollow.View? = null,
    val message: String? = null,
    val lastFixTimeMs: Long? = null,
    val cueAtMs: Long? = null,
    val pausedByUser: Boolean = false,
    val lengthM: Double? = null,
    val maneuvers: List<LiveGuidance.Maneuver> = emptyList(),
    /** In-memory presentation lifetime; never written to a route, activity or resume file. */
    val sessionGeneration: Long = 0L,
    val voiceEnabled:Boolean=true,
)

/** Sortie des annonces : synthèse vocale et retour haptique. L'implémentation Android est [AndroidGuidanceOutput]. */
interface GuidanceOutput {
    fun speak(cue: CourseCues.Cue)
    fun haptic(pattern: CourseCues.Haptic)
    fun hapticCue(cue:CourseCues.Cue) {cue.haptic?.let(::haptic)}
    fun voicePreference(enabled:Boolean) {}
    fun silence()
    /** Pause de l'enregistrement : interrompt une vibration en cours, sans couper les annonces. */
    fun pause() {}
    /** Independent programme lane; the Android owner gives navigation priority without a second speech engine. */
    fun speakProgram(cue: CourseCues.Cue) { speak(cue) }
    fun hapticProgram(pattern: CourseCues.Haptic) { haptic(pattern) }
    fun pauseProgram() {}
    fun pauseRoute() {}
}

/**
 * Guidage actif G52–G55 sur un tracé déjà reçu, pendant un enregistrement lancé volontairement.
 * Aucune position propre : [onFix] reçoit la position déjà remise au journal par [OutdoorRecordingRuntime.accept].
 * Aucun second journal : seul `resume.json` (distances, états, identifiants, sans coordonnées) est écrit,
 * effacé à l'arrivée ou à l'arrêt du guidage, et purgé après 7 jours par [ResumeSnapshotStore].
 */
class OutdoorGuidanceRuntime(
    resumeDir: File,
    private val now: () -> Instant = Instant::now,
    private val today: () -> LocalDate = { LocalDate.now() },
    /** Roadbook déclaré (avec coordonnées), chiffré et supprimable ; null : roadbook en mémoire seulement. */
    private val roadbooks: OutdoorRoadbookStore? = null,
) {
    private val store = ResumeSnapshotStore(resumeDir.also { it.mkdirs() }, now)
    private var follow: OutdoorFollow? = null
    private var route: RunningRoute? = null
    private var book: Roadbook? = null
    private var lastSavedMs = 0L
    private var sessionGeneration = 0L
    private var snapshotRetirementFailed = false
    internal val programPace = OutdoorProgramPaceController()
    private var programAnnouncements = true
    private var programRecordingId: String? = null
    private val programFixes=OutdoorProgramFixFrontier()
    private var programSourceOwner:Any?=null
    private var programSourcePlan:((String)->com.programmesport.Plan?)?=null
    private val programSources=linkedMapOf<Any,(String)->com.programmesport.Plan?>()
    private var voicePreferenceKnown=false
    @Volatile var output: GuidanceOutput? = null
        set(value) {synchronized(this) {
            if(field===value)return
            val previous=field;field=value
            var failed=false
            try {previous?.silence()} catch(_:Exception) {failed=true}
            try {if(voicePreferenceKnown)value?.voicePreference(voiceAllowed)} catch(_:Exception) {failed=true}
            if(failed)mutable.value=mutable.value.copy(message=ANNOUNCE_FAILED)
        }}
    @Volatile private var voiceAllowed = true
    @Volatile private var turnsAllowed = true
    @Volatile private var waypointsAllowed = true

    @Synchronized fun preferences(voice: Boolean, turns: Boolean, waypoints: Boolean) {
        val retireRoute=turnsAllowed && !turns || waypointsAllowed && !waypoints
        voicePreferenceKnown=true
        voiceAllowed = voice; turnsAllowed = turns; waypointsAllowed = waypoints
        mutable.value=mutable.value.copy(voiceEnabled=voice)
        // Voice admission is specific to Outdoor owners; haptics and explicitly enabled training stay independent.
        var failed=false
        try {output?.voicePreference(voice)} catch(_:Exception) {failed=true}
        if(retireRoute)try {output?.pauseRoute()} catch(_:Exception) {failed=true}
        if(failed)mutable.value=mutable.value.copy(message=ANNOUNCE_FAILED)
    }
    @Synchronized fun pauseGuidance() {
        if (follow == null && programPace.state.value.planId == null) return
        if(!mutable.value.pausedByUser && programPace.state.value.planId!=null)programPace.controlRevision()
        mutable.value = mutable.value.copy(pausedByUser = true)
        holdOutcome()?.let { mutable.value = mutable.value.copy(message = it) }
    }
    @Synchronized fun resumeGuidance() {
        if(mutable.value.pausedByUser && programPace.state.value.planId!=null)programPace.controlRevision()
        refreshProgramSource()
        programPace.hold();mutable.value=mutable.value.copy(pausedByUser=false)
    }

    private val mutable = MutableStateFlow(OutdoorGuidanceView())
    val state: StateFlow<OutdoorGuidanceView> = mutable.asStateFlow()

    /** Purge des instantanés expirés (7 jours). Les activités enregistrées ne sont jamais touchées. */
    @Synchronized fun purgeExpired() { store.load() }

    /**
     * Lance le guidage sur [route]. Reprend l'instantané s'il porte la même clé de tracé, sinon part de zéro.
     * Rend false si le tracé ne peut pas être suivi (pas de géométrie).
     */
    @Synchronized fun open(route: RunningRoute, kind: OutdoorKind, roadbook: Roadbook? = null, announce: Boolean = true): Boolean {
        if (route.points.size < 2) { fail("Ce tracé n’a pas de géométrie suivable."); return false }
        if (snapshotRetirementFailed) {
            closeOutcome()
            if (snapshotRetirementFailed) return false
        }
        val routeKey = com.programmesport.OfflineCoverage.geometryKey(route)
        if (roadbook != null && (roadbook.routeKey != routeKey || roadbook.kind != kind)) {
            fail("Le roadbook ne correspond pas à ce tracé ou à cette pratique."); return false
        }
        // Retained annotations belong to one geometry and practice, even when an edited
        // route keeps its id. An explicitly supplied incompatible book remains a refusal.
        val b = roadbook ?: book?.takeIf { this.route?.id == route.id && it.routeKey == routeKey && it.kind == kind }
            ?: roadbooks?.load(route.id, routeKey)?.takeIf { it.kind == kind }
            ?: OutdoorGuidanceUse.roadbook(route, kind)
        val sheet = OutdoorGuidanceUse.roadbookSheet(route, b, today())
        val saved = store.load()?.takeIf { it.routeKey == sheet.routeKey }
        val resumed = saved?.let { OutdoorGuidanceUse.follow(route, sheet, it, store.loadCues(), store.loadRoadbook()) }
        val f = resumed ?: OutdoorGuidanceUse.follow(route, sheet) ?: run { fail("Le roadbook ne correspond pas à ce tracé."); return false }
        if (resumed == null) { store.clear(); if (announce) f.startAnnouncements() }
        val audioHeld = try { output?.pauseRoute(); true } catch (_: Exception) { false }
        follow = f; this.route = route; book = b
        mutable.value = OutdoorGuidanceView(true, route.name, resumed?.cues?.snapshot()?.let { it.started && !it.stopped } ?: announce,
            resumed != null, null, null, null, sheet, null, message = if (audioHeld) null else ANNOUNCE_FAILED,
            lengthM = f.guidance.lengthM, maneuvers = f.guidance.maneuvers,
            // Opening/replacing a route does not consent to resume the linked programme.
            pausedByUser = mutable.value.pausedByUser && programPace.state.value.planId != null,
            sessionGeneration = ++sessionGeneration,voiceEnabled=voiceAllowed)
        save(force = true)
        return true
    }

    /** Consultation de préparation : aucun follow, annonce, instantané de reprise ou GPS n'est lancé. */
    @Synchronized fun previewStages(route:RunningRoute,kind:OutdoorKind):Pair<Roadbook,RoadbookSheet.Sheet> {
        val kept=book?.takeIf { this.route?.id==route.id && it.routeKey==com.programmesport.OfflineCoverage.geometryKey(route) && it.kind==kind }
            ?: roadbooks?.load(route.id,com.programmesport.OfflineCoverage.geometryKey(route))?.takeIf { it.kind==kind }
            ?: OutdoorGuidanceUse.roadbook(route,kind)
        return kept to OutdoorGuidanceUse.roadbookSheet(route,kept,today())
    }

    /** Même position que celle du journal. N'écrit aucun échantillon. */
    @Synchronized fun onFix(lat: Double, lon: Double, timeMs: Long, accuracyM: Double?,
        recordedDistanceM: Double? = null, sampleUse: com.programmesport.outing.SampleUse? = null,
        recordingId: String? = null) {
        if (programRecordingId != null && programRecordingId != recordingId) return
        val expected = programPace.state.value.recordingId
        if (expected != null && expected != recordingId) {
            programPace.onFix(timeMs, recordedDistanceM, sampleUse, recordingId)
            return
        }
        // Refused old receipts cannot pause a newer reliable interval or cancel its output.
        // This frontier is observed even while guidance is paused; it never credits a dose.
        if(!programFixes.admit(recordingId,timeMs))return
        // The canonical snapshot may change before its asynchronous observer is dispatched.
        // Read it at the measurement boundary as well, before any dose or cue is credited.
        refreshProgramSource()
        programRecordingId = recordingId
        if (mutable.value.pausedByUser) { programPace.hold(); return }
        programPace.onFix(timeMs, recordedDistanceM, sampleUse, recordingId)?.let(::sayProgramPace)
        if (sampleUse == null && programPace.state.value.recordingId != null) pauseProgramOutput()
        if(sampleUse!=null && sampleUse !in setOf(com.programmesport.outing.SampleUse.ACCEPTED,com.programmesport.outing.SampleUse.STILL)) {
            val problem=holdOutcome()
            mutable.value=mutable.value.copy(message=listOfNotNull(
                "Position écartée par l’enregistrement : le guidage attend une nouvelle mesure admissible.",problem).joinToString(" "))
            return
        }
        val f = follow ?: return
        val tick = f.onFix(lat, lon, timeMs, accuracyM)
        val cue = tick.hearing.cues.firstOrNull()
        mutable.value = mutable.value.copy(update = tick.update, lastCue = cue ?: mutable.value.lastCue,
            quietFr = tick.hearing.quietFr, roadbook = tick.roadbook, message = mutable.value.message?.takeIf { it in STICKY },
            lastFixTimeMs = timeMs, cueAtMs = if (cue != null) timeMs else mutable.value.cueAtMs)
        if (cue != null) say(cue)
        if (tick.update.state == LiveGuidance.State.FINISHED) { close(arrived = true); return }
        save(force = cue != null)
    }

    /** Pause de l'enregistrement : le curseur ne compte pas le temps arrêté. */
    /**
     * Pause de l'enregistrement : le curseur ne compte pas le temps arrêté. Ce n'est PAS l'arrêt des annonces :
     * elles restent lancées (aucune position n'arrive pendant la pause, donc rien n'est dit ni vibré) et reprennent
     * à la reprise de l'enregistrement. Une vibration en cours est seulement interrompue.
     */
    @Synchronized fun hold() { holdOutcome() }

    /** PAUSE is already journaled by the recording owner; these secondary effects cannot undo it. */
    @Synchronized internal fun holdOutcome(): String? {
        programPace.hold()
        follow?.holdGuidance()
        val audioPaused = try { output?.pause(); true } catch (_: Exception) { false }
        // Still attempt to checkpoint the held cursor if the output failed.
        val saved = try { save(force = true); true } catch (_: Exception) { false }
        val problem = when {
            !audioPaused && !saved -> "$AUDIO_PAUSE_UNCONFIRMED $PAUSE_SNAPSHOT_FAILED"
            !audioPaused -> AUDIO_PAUSE_UNCONFIRMED
            !saved -> PAUSE_SNAPSHOT_FAILED
            else -> null
        }
        if (problem != null) mutable.value = mutable.value.copy(message = problem)
        return problem
    }

    /** Coupe les annonces vocales et haptiques ; le guidage visuel continue. */
    @Synchronized fun stopAnnouncements() {
        programAnnouncements = false
        programPace.muteAnnouncements(true)
        val f = follow ?: run { output?.silence(); return }
        f.stopAnnouncements().cues.firstOrNull()?.let { mutable.value = mutable.value.copy(lastCue = it) }
        output?.silence()
        mutable.value = mutable.value.copy(announcing = false)
        save(force = true)
    }

    /** Déclare ou modifie un point du roadbook sur le tracé suivi. Les confirmations dont le point a bougé sont perdues. */
    @Synchronized fun declare(point: Roadbook.Point): Boolean {
        val f = follow ?: return false; val r = route ?: return false; val b = book ?: return false
        val next = runCatching { if (b.points.any { it.id == point.id }) b.replace(point) else b.declare(point) }
            .getOrElse { fail(it.message ?: "Point refusé."); return false }
        val sheet = OutdoorGuidanceUse.roadbookSheet(r, next, today())
        val view = f.replaceRoadbook(sheet)
        book = next; keep(r, next)
        mutable.value = mutable.value.copy(sheet = sheet, roadbook = view)
        save(force = true)
        return true
    }

    @Synchronized fun remove(pointId: String) {
        val f = follow ?: return; val r = route ?: return; val b = book ?: return
        val next = b.remove(pointId); val sheet = OutdoorGuidanceUse.roadbookSheet(r, next, today())
        mutable.value = mutable.value.copy(sheet = sheet, roadbook = f.replaceRoadbook(sheet)); book = next; keep(r, next)
        save(force = true)
    }

    /** Annulation locale conditionnelle : une modification plus récente ne peut pas être écrasée. */
    @Synchronized fun restoreDeclared(expected:Roadbook,desired:Roadbook):Boolean {
        val f=follow ?: return false;val r=route ?: return false
        if(book!=expected || expected.routeKey!=desired.routeKey || expected.kind!=desired.kind || expected.id!=desired.id) return false
        val sheet=OutdoorGuidanceUse.roadbookSheet(r,desired,today())
        book=desired;keep(r,desired)
        mutable.value=mutable.value.copy(sheet=sheet,roadbook=f.replaceRoadbook(sheet))
        save(force=true)
        return true
    }

    /** Fin du guidage (arrivée, arrêt, fin de sortie) : l'instantané de reprise est effacé. */
    @Synchronized fun close(arrived: Boolean = false) {
        closeOutcome(arrived)
    }

    /** A fresh recording must not inherit an older outing's checkpoint, even after process recreation. */
    @Synchronized internal fun prepareNewRecording() {
        programRecordingId = null
        programFixes.reset()
        closeOutcome()
        check(!snapshotRetirementFailed) { CLEANUP_FAILED }
        programPace.clear()
        programAnnouncements = true
    }

    internal val cleanupProblem: String? @Synchronized get() =
        CLEANUP_FAILED.takeIf { snapshotRetirementFailed }

    /** STOP may already be committed. Secondary failures remain visible without reopening the recording. */
    @Synchronized internal fun closeOutcome(arrived: Boolean = false): String? {
        if (!arrived) programPace.stop()
        if (mutable.value.pausedByUser) mutable.value = mutable.value.copy(pausedByUser = false)
        val f = follow
        if (!arrived) f?.stopAnnouncements()
        follow = null
        // An audio failure must not skip file retirement, or conversely. VM errors are not swallowed.
        // The final arrival cue remains legitimate while recording continues. Canonical recording STOP uses arrived=false.
        val audioStopped = if (arrived) true else try { output?.silence(); true } catch (_: Exception) { false }
        val cleared = try { store.clear(); true } catch (_: Exception) { false }
        snapshotRetirementFailed = !cleared
        val problem = when {
            !cleared && !audioStopped -> "$CLEANUP_FAILED $AUDIO_STOP_UNCONFIRMED"
            !cleared -> CLEANUP_FAILED
            !audioStopped -> AUDIO_STOP_UNCONFIRMED
            else -> null
        }
        if (f != null || problem != null || mutable.value.message?.let {
                it.contains(CLEANUP_FAILED) || it.contains(AUDIO_STOP_UNCONFIRMED)
            } == true) {
            mutable.value = mutable.value.copy(active = false, announcing = false,
                message = problem ?: if (arrived) "Arrivée : guidage terminé." else "Guidage arrêté.")
        }
        return problem
    }

    /** Explicit global erasure, including an unopened resume snapshot and the retained roadbook. */
    @Synchronized internal fun purgeForLocalReset() {
        programRecordingId = null
        programFixes.reset()
        programPace.clear()
        programAnnouncements = true
        follow=null;route=null;book=null;lastSavedMs=0L
        mutable.value=OutdoorGuidanceView()
        output?.silence()
        store.clear()
        snapshotRetirementFailed=false
        roadbooks?.let {
            it.deleteAll()
            check(it.count()==0) { "Outdoor roadbooks remain after erasure." }
        }
    }

    val roadbook: Roadbook? @Synchronized get() = book

    /**
     * Efface le roadbook conservé de ce parcours (étapes et pauses déclarées). Si le guidage est actif sur ce parcours,
     * il continue avec le roadbook de base (départ et arrivée du tracé). L'activité enregistrée n'est pas touchée.
     */
    @Synchronized fun forgetRoadbook(route: RunningRoute, kind: OutdoorKind): Boolean {
        val removed = roadbooks?.delete(route.id) ?: false
        val f = follow
        if (f != null && this.route?.id == route.id) {
            val base = OutdoorGuidanceUse.roadbook(route, kind); val sheet = OutdoorGuidanceUse.roadbookSheet(route, base, today())
            book = base; mutable.value = mutable.value.copy(sheet = sheet, roadbook = f.replaceRoadbook(sheet), message = "Roadbook effacé de cet appareil.")
            save(force = true)
        } else if (this.route?.id == route.id) book = null
        return removed
    }

    /** Parcours supprimé : efface son roadbook conservé. Un guidage actif garde son roadbook en mémoire jusqu'à l'arrêt. */
    @Synchronized fun forgetStored(routeId: String): Boolean = runCatching { roadbooks?.delete(routeId) ?: false }.getOrDefault(false)

    private fun keep(route: RunningRoute, b: Roadbook) {
        runCatching { roadbooks?.save(route.id, b) }.onFailure { mutable.value = mutable.value.copy(message = "Roadbook non conservé sur l’appareil ; il reste actif pour cette sortie.") }
    }

    private fun say(cue: CourseCues.Cue) {
        val out = output ?: return
        if (!mutable.value.announcing) return
        if (!turnsAllowed && cue.kind in setOf(CourseCues.Kind.APPROACH, CourseCues.Kind.NOW)) return
        if (!waypointsAllowed && cue.kind in setOf(CourseCues.Kind.WAYPOINT_AHEAD, CourseCues.Kind.WAYPOINT_REACHED)) return
        // Une sortie vocale ou haptique défaillante n'arrête ni le guidage ni l'enregistrement : le texte reste affiché.
        var failed = false
        try { if (voiceAllowed && CourseCues.Channel.SPEECH in cue.channels) out.speak(cue) } catch (_: Exception) { failed = true }
        try { if (CourseCues.Channel.HAPTIC in cue.channels) out.hapticCue(cue) } catch (_: Exception) { failed = true }
        if (failed) mutable.value = mutable.value.copy(message = ANNOUNCE_FAILED)
    }

    /** Explicit start from a programme already visible in Outdoor; no journal action is implied. */
    internal fun startProgramPace(plan:com.programmesport.Plan,recordingId:String?)=startProgramPace(plan,recordingId,null,null)
    @Synchronized internal fun startProgramPace(plan:com.programmesport.Plan,recordingId:String?,sourceSessionId:String?,expectedRevision:Long?) {
        if(expectedRevision!=null && programPace.state.value.revision!=expectedRevision)return
        if (recordingId == null || mutable.value.pausedByUser || programRecordingId?.let { it != recordingId } == true) return
        if (programPace.segments(plan).isEmpty()) return
        val latest=if(sourceSessionId==null)plan else programSourcePlan?.invoke(sourceSessionId)
        if(latest==null || programPace.prescription(latest)!=programPace.prescription(plan)) {
            mutable.value=mutable.value.copy(message="La prescription source a changé ou doit être relue. Vérifie-la avant de lancer les blocs.")
            return
        }
        pauseProgramOutput()
        programRecordingId = recordingId
        programFixes.bind(recordingId)
        val cue = programPace.start(latest,recordingId,sourceSessionId)
        programPace.muteAnnouncements(!programAnnouncements)
        cue?.let(::sayProgramPace)
    }
    internal fun stopProgramPace()=stopProgramPace(null)
    @Synchronized internal fun stopProgramPace(expectedRevision:Long?) {
        if(expectedRevision!=null && programPace.state.value.revision!=expectedRevision)return
        programPace.stop();pauseProgramOutput()
    }
    internal fun continueProgramPace(recordingId:String?)=continueProgramPace(recordingId,null,null)
    @Synchronized internal fun continueProgramPace(recordingId:String?,expectedRevision:Long?,expectedSegmentId:String?) {
        // An old control from another outing cannot even disturb the current source review.
        if (recordingId == null || programPace.state.value.recordingId != recordingId) return
        refreshProgramSource()
        if(expectedRevision!=null && programPace.state.value.revision!=expectedRevision ||
            expectedSegmentId!=null && programPace.state.value.current?.id!=expectedSegmentId)return
        if (mutable.value.pausedByUser) return
        programPace.continueAfterManual()?.let(::sayProgramPace)
    }
    internal fun muteProgramAnnouncements(muted:Boolean)=muteProgramAnnouncements(muted,null)
    @Synchronized internal fun muteProgramAnnouncements(muted:Boolean,expectedRevision:Long?) {
        if(expectedRevision!=null && programPace.state.value.revision!=expectedRevision)return
        if (programPace.state.value.planId == null || !muted && mutable.value.pausedByUser) return
        programAnnouncements = !muted
        programPace.muteAnnouncements(muted)
        if (muted) pauseProgramOutput()
    }
    private fun pauseProgramOutput() {
        try { output?.pauseProgram() } catch (_: Exception) { mutable.value = mutable.value.copy(message = ANNOUNCE_FAILED) }
    }

    @Synchronized internal fun installProgramSource(owner:Any,read:(String)->com.programmesport.Plan?) {
        programSources.remove(owner);programSources[owner]=read
        programSourceOwner=owner;programSourcePlan=read
    }
    @Synchronized internal fun removeProgramSource(owner:Any) {
        if(programSources.remove(owner)==null || programSourceOwner!==owner)return
        val previous=programSources.entries.lastOrNull()
        programSourceOwner=previous?.key;programSourcePlan=previous?.value
        programPace.state.value.sourceSessionId?.let {observeProgramRevision(null,it)}
    }
    /** RAM source proof, not a date/plan-ID inference. Failure withdraws targets before counting. */
    private fun refreshProgramSource() {
        val bound=programPace.state.value.sourceSessionId ?: return
        val latest=try {programSourcePlan?.invoke(bound)} catch (_:Exception) {null}
        if(programPace.observe(latest,bound))pauseProgramOutput()
    }
    @Synchronized internal fun observeProgramRevision(plan:com.programmesport.Plan?,sourceSessionId:String?) {
        val bound=programPace.state.value.sourceSessionId
        val current=if(bound!=null && sourceSessionId==bound)programSourcePlan?.invoke(bound) else plan
        if(programPace.observe(current,sourceSessionId))pauseProgramOutput()
    }
    @Synchronized internal fun applyProgramRevision(offer:OutdoorProgramRevision,expectedRevision:Long) {
        val current=programPace.state.value
        if(current.revision!=expectedRevision || current.pendingRevision!==offer || mutable.value.pausedByUser)return
        val source=current.sourceSessionId
        if(source!=null) {
            val latest=programSourcePlan?.invoke(source)
            if(latest!=offer.plan) {observeProgramRevision(latest,source);return}
        }
        programPace.acceptRevision(offer)?.let(::sayProgramPace)
    }
    @Synchronized internal fun setProgramGuidancePaused(expectedRevision:Long,paused:Boolean) {
        if(programPace.state.value.revision!=expectedRevision || programPace.state.value.planId==null)return
        if(paused)pauseGuidance() else resumeGuidance()
    }

    private fun sayProgramPace(text: String) {
        if (!programAnnouncements || mutable.value.pausedByUser) return
        pauseProgramOutput()
        val cue = CourseCues.Cue("program:${programPace.state.value.recordingId}:${programPace.state.value.planId}:${programPace.state.value.revision}:${programPace.state.value.index}",
            CourseCues.Kind.WAYPOINT_REACHED, CourseCues.Priority.NORMAL, text, null, null, null,
            setOf(CourseCues.Channel.VISUAL, CourseCues.Channel.SPEECH, CourseCues.Channel.HAPTIC), CourseCues.Haptic.CONFIRM)
        // Uses the existing output and its system/silence/haptic preferences, independently of route turns.
        var failed = false
        try { if (voiceAllowed) output?.speakProgram(cue) } catch (_: Exception) { failed = true }
        try { output?.hapticProgram(CourseCues.Haptic.CONFIRM) } catch (_: Exception) { failed = true }
        if (failed) mutable.value = mutable.value.copy(message = ANNOUNCE_FAILED)
    }

    /** Erreur inattendue du moteur de guidage : l'enregistrement continue ; le guidage le dit, sans rien inventer. */
    @Synchronized fun failed(error: Throwable) {
        programPace.hold("Consignes interrompues : le bloc attend de nouvelles mesures de l'enregistrement.")
        follow?.holdGuidance()
        // Retire queued cues too: an error must not leave old instructions audible.
        // Do not retry the checkpoint here: its failure may be the reason we were called.
        try { output?.pause() } catch (_: Exception) { /* Recording remains independent of output. */ }
        mutable.value = mutable.value.copy(message = GUIDANCE_FAILED)
    }

    private fun save(force: Boolean) {
        val f = follow ?: return
        val at = now().toEpochMilli()
        if (!force && at - lastSavedMs < 10_000) return
        val s = f.snapshot(); store.save(s.guidance, s.cues, s.roadbook); lastSavedMs = at
    }

    private fun fail(message: String) { mutable.value = mutable.value.copy(message = message) }

    companion object {
        const val ANNOUNCE_FAILED = "Annonce non rendue ; le texte reste affiché."
        const val GUIDANCE_FAILED = "Guidage en erreur ; l’enregistrement continue. Relance le guidage."
        const val CLEANUP_FAILED = "Guidage arrêté. Le nettoyage de la reprise n'a pas abouti."
        const val AUDIO_STOP_UNCONFIRMED = "Guidage arrêté. L'arrêt des annonces n'a pas pu être confirmé."
        const val AUDIO_PAUSE_UNCONFIRMED = "Sortie en pause. La pause des annonces n'a pas pu être confirmée."
        const val PAUSE_SNAPSHOT_FAILED = "Sortie en pause. La reprise du guidage n'a pas pu être conservée."
        /** Messages d'échec qui restent visibles jusqu'au prochain lancement ou arrêt du guidage. */
        private val STICKY = setOf(ANNOUNCE_FAILED, GUIDANCE_FAILED)
    }
}
