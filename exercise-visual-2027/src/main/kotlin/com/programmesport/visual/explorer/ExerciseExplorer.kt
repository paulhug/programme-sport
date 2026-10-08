package com.programmesport.visual.explorer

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
            is ExplorerEvent.Tap -> {
                val target = visual.hit(scene(state), event.at)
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
                state.copy(selection = sel)
            }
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
                    t = e?.let { timeline.momentOf(it.stages) } ?: state.t)
            }
            ExplorerEvent.ClearSelection -> state.copy(selection = null)
            is ExplorerEvent.ReducedMotion -> state.copy(reducedMotion = event.on, playing = state.playing && !event.on)
        }
        return next to fx
    }

    /** Phase du rig affichée (ou installation). */
    fun rigPhase(state: ExplorerState): Float = if (state.setup) com.programmesport.visual.guide.GuideRig.SETUP else timeline.at(state.t).rigPhase

    /** Scène à dessiner pour l'état : couches, pastilles, posture fautive de l'erreur choisie. */
    fun scene(state: ExplorerState, theme: AnatomyTheme = AnatomyTheme.LIGHT): GuideScene {
        val fault: FaultKind? = (state.selection as? Selection.Error)?.let { guide.error(it.id)?.fault }
        val selected = (state.selection as? Selection.Marker)?.anchor
        return visual.render(guide, motion, theme, GuideView(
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

    /** Cadre de référence (zoom × 1), calculé une fois. */
    private val frame by lazy { visual.render(guide, motion, AnatomyTheme.LIGHT, GuideView(markers = false, alignment = false, trajectory = false, ghostStart = false)).scene.viewBox }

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
    }
}
