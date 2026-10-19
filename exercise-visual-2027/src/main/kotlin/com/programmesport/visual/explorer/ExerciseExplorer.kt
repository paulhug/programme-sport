package com.programmesport.visual.explorer

import com.programmesport.anatomy.Bounds

import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.Point
import com.programmesport.anatomy.StructureId
import com.programmesport.visual.ExerciseMotion
import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.CommonError
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.FaultKind
import com.programmesport.visual.guide.GuidePart
import com.programmesport.visual.guide.GuideScene
import com.programmesport.visual.guide.GuideView
import com.programmesport.visual.guide.GuideVisual2027
import com.programmesport.visual.guide.Severity
import com.programmesport.visual.guide.TouchTarget

/** Couches activables de l'explorateur. */
enum class Layer(val labelFr: String) {
    MUSCLES("Muscles"), CUES("Repères"), JOINTS("Articulations"), ALIGNMENT("Alignements"), TRAJECTORY("Trajectoire"), GHOST("Départ en transparence");

    companion object {
        /** Par défaut : tout sauf les articulations (une couche de plus à lire, utile sur demande). */
        val DEFAULT = entries.toSet() - JOINTS
    }
}

/** Ce qui est choisi : une pastille de consignes, une articulation, un muscle, une erreur. */
sealed interface Selection {
    data class Marker(val anchor: Anchor) : Selection
    data class Joint(val code: String) : Selection
    data class Muscle(val structure: String) : Selection
    data class Error(val id: String) : Selection
}

/** Retours que l'interface traduit (haptique, annonce d'accessibilité). Jamais la seule source d'une information. */
sealed interface ExplorerEffect {
    data class Haptic(val kind: HapticKind) : ExplorerEffect
    /** Texte annoncé par TalkBack (changement de sélection, d'étape, limite). */
    data class Announce(val textFr: String) : ExplorerEffect
}

enum class HapticKind { SELECTION, PHASE_BOUNDARY, LIMIT }

data class ExplorerState(
    /** Position dans la répétition, en secondes. */
    val t: Float = 0f,
    val playing: Boolean = false,
    /** Le curseur est tenu par le doigt : les franchissements d'étape vibrent (pas pendant la lecture automatique). */
    val scrubbing: Boolean = false,
    val layers: Set<Layer> = Layer.DEFAULT,
    val roles: Set<MuscleRole> = MuscleRole.entries.toSet(),
    val part: GuidePart? = GuidePart.EXECUTION,
    val setup: Boolean = false,
    val selection: Selection? = null,
    val zoom: Float = 1f,
    /** Décalage du centre du cadre, en unités de scène. */
    val panX: Float = 0f,
    val panY: Float = 0f,
    val reducedMotion: Boolean = false,
)

sealed interface ExplorerEvent {
    data object Play : ExplorerEvent
    data object Pause : ExplorerEvent
    /** Avance de la lecture (frame) : ignorée en pause ou en mouvement réduit. */
    data class Tick(val dtS: Float) : ExplorerEvent
    data class ScrubStart(val fraction: Float) : ExplorerEvent
    data class Scrub(val fraction: Float) : ExplorerEvent
    data object ScrubEnd : ExplorerEvent
    data object NextStep : ExplorerEvent
    data object PreviousStep : ExplorerEvent
    data class ShowSetup(val on: Boolean) : ExplorerEvent
    /** Toucher en coordonnées de scène (l'interface inverse son zoom et son décalage). `Pan` : déplacement du doigt en unités de scène à × 1. */
    data class Tap(val at: Point) : ExplorerEvent
    data class DoubleTap(val at: Point) : ExplorerEvent
    data class Pinch(val factor: Float, val focus: Point) : ExplorerEvent
    data class Pan(val dx: Float, val dy: Float) : ExplorerEvent
    data class ToggleLayer(val layer: Layer) : ExplorerEvent
    data class ToggleRole(val role: MuscleRole) : ExplorerEvent
    data class SelectError(val id: String) : ExplorerEvent
    /**
     * Sélection explicite d'une cible (action d'accessibilité, liste, clavier) : mêmes règles et mêmes
     * retours que le toucher, sans coordonnées. `null` efface. Une cible absente de l'état (couche
     * masquée, rôle filtré, pastille sans consigne) est ignorée.
     */
    data class SelectTarget(val target: TouchTarget?) : ExplorerEvent
    data object ClearSelection : ExplorerEvent
    data class ReducedMotion(val on: Boolean) : ExplorerEvent
}

private fun Point.finite() = x.isFinite() && y.isFinite()

/** Validité géométrique d'un événement (reprend la frontière native proposée par Work, `fa68e0a`). */
fun ExplorerEvent.isFinite(): Boolean = when (this) {
    is ExplorerEvent.Tick -> dtS.isFinite() && dtS >= 0f
    is ExplorerEvent.ScrubStart -> fraction.isFinite()
    is ExplorerEvent.Scrub -> fraction.isFinite()
    is ExplorerEvent.Tap -> at.finite()
    is ExplorerEvent.DoubleTap -> at.finite()
    is ExplorerEvent.Pinch -> factor.isFinite() && factor > 0f && focus.finite()
    is ExplorerEvent.Pan -> dx.isFinite() && dy.isFinite()
    else -> true
}

/** Fiche affichée pour une sélection : titre, rôle, lignes de consigne, erreurs liées. */
data class InfoCard(val titleFr: String, val subtitleFr: String?, val lines: List<Pair<String, String>>, val errors: List<CommonError>, val severity: Severity? = null)

/**
 * Explorateur d'un exercice, sans dépendance d'interface : état, réduction des événements, scène à
 * dessiner, fiche d'information. Compose ne fait que relayer les gestes et dessiner la scène ; les
 * mêmes règles valent pour le prototype et pour les tests.
 *
 * Règles : la lecture automatique n'existe pas en mouvement réduit (curseur et étapes restent) ;
 * l'haptique accompagne un geste de l'utilisateur, jamais la lecture seule ; le zoom est borné
 * (× 1 à × 4) et le cadre ne quitte pas la figure ; une erreur choisie montre sa posture fautive.
 */
class ExerciseExplorer(
    val guide: ExerciseGuide2027,
    val motion: ExerciseMotion,
    private val taxonomy: AnatomyTaxonomy,
    private val anatomy: ExerciseAnatomyCatalog,
    timeline: RepTimeline? = null,
) {
    val timeline: RepTimeline = timeline ?: RepTimeline.of(guide)
    private val visual = GuideVisual2027(taxonomy, anatomy)

    fun reduce(state: ExplorerState, event: ExplorerEvent): Pair<ExplorerState, List<ExplorerEffect>> {
        // Un événement natif corrompu (NaN, infini, facteur nul) est ignoré avant d'atteindre la géométrie.
        if (!event.isFinite()) return state to emptyList()
        val fx = mutableListOf<ExplorerEffect>()
        val next = when (event) {
            ExplorerEvent.Play -> if (state.reducedMotion) {
                fx += ExplorerEffect.Announce("Animation désactivée (mouvement réduit) : utilisez le curseur ou les étapes.")
                state
            } else state.copy(playing = true, setup = false)
            ExplorerEvent.Pause -> state.copy(playing = false)
            is ExplorerEvent.Tick -> if (!state.playing || state.reducedMotion) state else state.copy(t = (state.t + event.dtS) % timeline.durationS)
            is ExplorerEvent.ScrubStart -> state.copy(playing = false, scrubbing = true, setup = false, t = timeline.seconds(event.fraction))
            is ExplorerEvent.Scrub -> {
                val t = timeline.seconds(event.fraction)
                val before = timeline.at(state.t).index; val after = timeline.at(t).index
                if (state.scrubbing && before != after) {
                    fx += ExplorerEffect.Haptic(HapticKind.PHASE_BOUNDARY)
                    fx += ExplorerEffect.Announce(timeline.segments[after].phase.labelFr)
                }
                state.copy(t = t)
            }
            ExplorerEvent.ScrubEnd -> state.copy(scrubbing = false)
            ExplorerEvent.NextStep, ExplorerEvent.PreviousStep -> {
                val i = timeline.at(state.t).index
                val j = (i + if (event == ExplorerEvent.NextStep) 1 else -1 + timeline.segments.size) % timeline.segments.size
                val seg = timeline.segments[j]
                fx += ExplorerEffect.Haptic(HapticKind.PHASE_BOUNDARY)
                fx += ExplorerEffect.Announce("${seg.phase.labelFr} : ${seg.phase.cueFr}")
                // Une étape en mouvement se montre à son terme (la posture qu'elle vise).
                state.copy(playing = false, setup = false, t = if (seg.moving) seg.endS - 0.001f else seg.startS + seg.seconds / 2)
            }
            is ExplorerEvent.ShowSetup -> state.copy(setup = event.on && motion.setupPose() != null, playing = false,
                part = if (event.on) GuidePart.SETUP else GuidePart.EXECUTION)
            is ExplorerEvent.Tap -> select(state, visual.hit(scene(state), event.at), fx)
            is ExplorerEvent.SelectTarget -> if (event.target == null || available(state, event.target)) select(state, event.target, fx) else state
            is ExplorerEvent.DoubleTap -> if (state.zoom > 1.01f) state.copy(zoom = 1f, panX = 0f, panY = 0f)
            else clampPan(state.copy(zoom = 2.5f, panX = event.at.x - center().x, panY = event.at.y - center().y))
            is ExplorerEvent.Pinch -> {
                val z = state.zoom * event.factor
                val clamped = z.coerceIn(MIN_ZOOM, MAX_ZOOM)
                // Butée atteinte par ce geste (une fois, pas à chaque image du pincement).
                if (clamped != z && clamped != state.zoom) fx += ExplorerEffect.Haptic(HapticKind.LIMIT)
                // Le point sous les doigts reste sous les doigts.
                val k = clamped / state.zoom
                val c = center()
                val fx0 = event.focus.x - (c.x + state.panX); val fy0 = event.focus.y - (c.y + state.panY)
                clampPan(state.copy(zoom = clamped, panX = state.panX + fx0 * (1 - 1 / k), panY = state.panY + fy0 * (1 - 1 / k)))
            }
            is ExplorerEvent.Pan -> clampPan(state.copy(panX = state.panX - event.dx / state.zoom, panY = state.panY - event.dy / state.zoom))
            is ExplorerEvent.ToggleLayer -> state.copy(layers = if (event.layer in state.layers) state.layers - event.layer else state.layers + event.layer)
            is ExplorerEvent.ToggleRole -> state.copy(roles = if (event.role in state.roles) state.roles - event.role else state.roles + event.role)
            is ExplorerEvent.SelectError -> {
                val e = guide.error(event.id)
                fx += ExplorerEffect.Haptic(HapticKind.SELECTION)
                e?.let { fx += ExplorerEffect.Announce("Erreur : ${it.titleFr}. ${it.fixFr}") }
                // Une erreur visible de profil se montre à l'étape où elle survient.
                state.copy(selection = e?.let { Selection.Error(it.id) }, playing = false, setup = false,
                    t = e?.let { timeline.momentOf(it.stages, it.moment) } ?: state.t)
            }
            ExplorerEvent.ClearSelection -> state.copy(selection = null)
            is ExplorerEvent.ReducedMotion -> state.copy(reducedMotion = event.on, playing = state.playing && !event.on)
        }
        return next to fx
    }

    /** Phase du rig affichée (ou installation). */
    fun rigPhase(state: ExplorerState): Float = if (state.setup) com.programmesport.visual.guide.GuideRig.SETUP else timeline.at(state.t).rigPhase

    /**
     * Scène à dessiner pour l'état : couches, pastilles, posture fautive de l'erreur choisie. Ses
     * zones de toucher ne portent que des cibles sélectionnables dans cet état (un muscle d'un rôle
     * filtré n'est ni peint ni touchable) : le toucher, `SelectTarget` et `accessibleTargets` disent
     * la même chose que l'image.
     */
    fun scene(state: ExplorerState, theme: AnatomyTheme = AnatomyTheme.LIGHT): GuideScene {
        val fault: FaultKind? = (state.selection as? Selection.Error)?.let { guide.error(it.id)?.fault }
        val selected = (state.selection as? Selection.Marker)?.anchor
        return render(state, theme, fault, selected).let { s -> s.copy(touch = s.touch.filter { available(state, it.target) }) }
    }

    private fun render(state: ExplorerState, theme: AnatomyTheme, fault: FaultKind?, selected: Anchor?): GuideScene =
        visual.render(guide, motion, theme, GuideView(
            at = rigPhase(state),
            ghostStart = Layer.GHOST in state.layers && !state.playing,
            markers = Layer.CUES in state.layers,
            alignment = Layer.ALIGNMENT in state.layers,
            muscles = Layer.MUSCLES in state.layers,
            joints = Layer.JOINTS in state.layers,
            roles = state.roles,
            // Pendant la lecture, rendu léger (sans fibres ni contours découpés) : mêmes formes et couleurs,
            // ≈ deux fois moins d'opérations par image ; l'image arrêtée retrouve tout le modelé.
            detail = !state.playing,
            trajectory = Layer.TRAJECTORY in state.layers,
            fault = fault, selected = selected, part = state.part,
        ))

    private fun select(state: ExplorerState, target: TouchTarget?, fx: MutableList<ExplorerEffect>): ExplorerState {
        val sel = when (target) {
            is TouchTarget.Marker -> Selection.Marker(target.anchor)
            is TouchTarget.Joint -> Selection.Joint(target.code)
            is TouchTarget.Muscle -> Selection.Muscle(target.structure).takeIf { muscleVisible(state, it.structure) }
            null -> null
        }
        if (sel != state.selection) {
            fx += ExplorerEffect.Haptic(HapticKind.SELECTION)
            fx += ExplorerEffect.Announce(sel?.let { info(it).titleFr } ?: "Sélection effacée")
        }
        return state.copy(selection = sel)
    }

    /** La cible existe-t-elle dans l'image de cet état ? Règle sans reconstruire la scène (appel possible au fil principal). */
    private fun available(state: ExplorerState, target: TouchTarget): Boolean = when (target) {
        is TouchTarget.Marker -> Layer.CUES in state.layers && guide.cuesAt(target.anchor).isNotEmpty()
        is TouchTarget.Joint -> Layer.JOINTS in state.layers && guide.joints.any { it.code == target.code }
        is TouchTarget.Muscle -> runCatching { taxonomy[StructureId(target.structure)] }.isSuccess && muscleVisible(state, target.structure)
    }

    /**
     * Cibles sélectionnables d'une scène déjà préparée, dans l'ordre de la scène, avec leur nom lu
     * par TalkBack : de quoi construire les actions d'accessibilité sans recalculer l'image.
     */
    fun accessibleTargets(scene: GuideScene): List<Pair<TouchTarget, String>> =
        scene.touch.map { it.target }.distinct().map { t ->
            t to info(when (t) {
                is TouchTarget.Marker -> Selection.Marker(t.anchor)
                is TouchTarget.Joint -> Selection.Joint(t.code)
                is TouchTarget.Muscle -> Selection.Muscle(t.structure)
            }).titleFr
        }

    private fun muscleVisible(state: ExplorerState, structure: String): Boolean {
        if (Layer.MUSCLES !in state.layers) return false
        val role = roleOf(structure) ?: return true
        return role in state.roles
    }

    /** Rôle d'une bande dessinée : directement, ou par le groupe qui la contient (quadriceps → vaste latéral). */
    private fun roleOf(structure: String): MuscleRole? {
        val ea = anatomy[guide.exerciseId] ?: return null
        ea.muscles.entries.firstOrNull { it.key.value == structure }?.let { return it.value }
        return ea.muscles.entries.firstOrNull { (id, _) -> descends(StructureId(structure), id) }?.value
    }

    private fun descends(s: StructureId, group: StructureId): Boolean = taxonomy.parts(group).any { it.id == s || descends(s, it.id) }

    /** Fiche de la sélection. */
    fun info(sel: Selection): InfoCard = when (sel) {
        is Selection.Marker -> {
            val cues = guide.cuesAt(sel.anchor)
            InfoCard(sel.anchor.labelFr.replaceFirstChar { it.uppercase() }, "${cues.size} consigne${if (cues.size > 1) "s" else ""}",
                cues.map { it.shortFr to "${it.detailFr} — ${it.whyFr}" }, guide.errors.filter { it.region == sel.anchor })
        }
        is Selection.Joint -> {
            val j = guide.joints.firstOrNull { it.code == sel.code }
            InfoCard(j?.labelFr ?: sel.code, "Articulation", listOfNotNull(j?.let { "Point d'attention" to it.attentionFr }),
                guide.errors.filter { e -> j != null && e.region == j.anchor })
        }
        is Selection.Muscle -> {
            val role = roleOf(sel.structure)
            val name = runCatching { taxonomy[StructureId(sel.structure)].let { it.commonFr ?: it.labelFr } }.getOrDefault(sel.structure)
            val roleText = guide.muscleRolesFr[sel.structure]
                ?: guide.muscleRolesFr.entries.firstOrNull { (id, _) -> descends(StructureId(sel.structure), StructureId(id)) }?.value
            InfoCard(name, role?.let { r -> when (r) { MuscleRole.PRIMARY -> "Muscle principal"; MuscleRole.SECONDARY -> "Muscle secondaire"; MuscleRole.STABILIZER -> "Stabilisateur" } } ?: "Peu sollicité dans ce mouvement",
                listOfNotNull(roleText?.let { "Rôle" to it }), emptyList())
        }
        is Selection.Error -> {
            val e = requireNotNull(guide.error(sel.id))
            InfoCard(e.titleFr, e.severity.labelFr, listOf("Ce qu'on voit" to e.seeFr, "Pourquoi" to e.riskFr, "Correction" to e.fixFr), emptyList(), e.severity)
        }
    }

    /** Description accessible de l'état (étape, respiration, sélection) : ce que TalkBack lit. */
    fun describe(state: ExplorerState): String {
        val s = timeline.at(state.t)
        val step = if (state.setup) "Installation" else "${s.segment.phase.labelFr}${s.segment.breathing?.let { " · ${it.labelFr.lowercase()}" } ?: ""}"
        return listOfNotNull("${guide.nameFr}. $step.", state.selection?.let { info(it).titleFr + " sélectionné." }).joinToString(" ")
    }

    /** Région de la scène visible pour l'état (zoom et décalage compris) : ce que l'écran met à l'échelle. */
    fun viewport(state: ExplorerState): Bounds {
        val c = center()
        val w = frame.width / state.zoom; val h = frame.height / state.zoom
        val cx = c.x + state.panX; val cy = c.y + state.panY
        return Bounds(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
    }

    /**
     * Cadre de référence (zoom × 1), commun à toute la répétition et à l'installation, pastilles
     * comprises : rien ne saute pendant la lecture ni au changement d'étape (même règle que le
     * prototype). Calculé une fois — coûteux (une quinzaine de rendus légers) : l'interface le
     * prépare hors fil principal ([prepareFrame]).
     */
    private val frame: Bounds by lazy {
        val light = { at: Float, part: GuidePart -> GuideView(at = at, part = part, ghostStart = false, alignment = false, trajectory = false, muscles = false, detail = false) }
        val boxes = (0 until FRAME_SAMPLES).map { visual.render(guide, motion, AnatomyTheme.LIGHT, light(this.timeline.at(it * this.timeline.durationS / FRAME_SAMPLES).rigPhase, GuidePart.EXECUTION)).scene.viewBox } +
            listOfNotNull(motion.setupPose()?.let { visual.render(guide, motion, AnatomyTheme.LIGHT, light(com.programmesport.visual.guide.GuideRig.SETUP, GuidePart.SETUP)).scene.viewBox })
        val first = boxes.first()
        val l = boxes.minOf { it.left }; val t = boxes.minOf { it.top }; val r = boxes.maxOf { it.right }; val b = boxes.maxOf { it.bottom }
        val w = r - l; val h = b - t; val ratio = first.width / first.height
        if (w / h < ratio) { val nw = h * ratio; Bounds(l - (nw - w) / 2, t, r + (nw - w) / 2, b) } else { val nh = w / ratio; Bounds(l, t - (nh - h) / 2, r, b + (nh - h) / 2) }
    }

    /** Force le calcul du cadre (à appeler hors fil principal avant le premier geste). */
    fun prepareFrame(): Bounds = frame

    private fun center(): Point = frame.let { Point((it.left + it.right) / 2, (it.top + it.bottom) / 2) }

    /** Le cadre zoomé reste sur la figure : décalage borné à la moitié de ce qui dépasse. */
    private fun clampPan(state: ExplorerState): ExplorerState {
        val vb = frame
        val mx = vb.width / 2 * (1 - 1 / state.zoom); val my = vb.height / 2 * (1 - 1 / state.zoom)
        return state.copy(panX = state.panX.coerceIn(-mx, mx), panY = state.panY.coerceIn(-my, my))
    }

    companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 4f
        private const val FRAME_SAMPLES = 12
    }
}
