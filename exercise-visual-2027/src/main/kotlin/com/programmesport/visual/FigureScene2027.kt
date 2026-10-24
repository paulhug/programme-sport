package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.Point
import kotlin.math.abs
import kotlin.math.sin

/**
 * Une scène de profil sans guide : image [focus] pleine, la position de départ en fantôme (comme les guides), sol,
 * tapis ou mur au contact réel, muscles colorés depuis le catalogue d'anatomie (rôle principal seul en vignette).
 * Aucun texte, aucune amplitude, aucun repère : la figure dit la posture, la fiche dit le reste.
 */
object FigureScene2027 {
    const val FLOOR_Y = SketchRig2027.FLOOR_Y

    /** Le matériel nommé dans la description lue par TalkBack. */
    val GEAR_FR = mapOf(
        "barbell" to "barre", "ez_bar" to "barre EZ", "dumbbell" to "haltères", "kettlebell" to "kettlebell", "medball" to "médecine-ball",
        "bench" to "banc", "incline_bench" to "banc incliné", "box" to "caisse", "pullbar" to "barre fixe", "rings" to "anneaux",
        "dip_bars" to "barres parallèles", "low_bar" to "barre basse",
        "cable_bar" to "barre de tirage", "rope" to "corde", "ankle_strap" to "sangle de cheville", "pad" to "coussin",
        "roller" to "rouleau", "pulley" to "poulie", "rail" to "machine guidée",
    )

    /** La prise montrée en loupe, dite par TalkBack. */
    val GRIP_FR = mapOf("pronated" to "prise en pronation, dos de la main et jointures", "supinated" to "prise en supination, le pouce referme la prise")

    fun scene(visual: ExerciseVisual2027, painter: FigurePainter, exerciseId: String, nameFr: String, poses: List<Pose>,
              setting: SketchSetting, theme: AnatomyTheme, focus: Int, thumbnail: Boolean, wallX: Float?, descriptionTail: String,
              world: AuthoredWorld = AuthoredWorld.EMPTY, machineSpec: AuthoredSpec? = null, ghost: Int = 0,
              wallLeft: Boolean = false, wallTarget: Float? = null): ExerciseScene {
        val palette = AnatomyPalette2027.of(theme)
        val colors = Equipment2027.colors(theme)
        val roles = if (thumbnail) setOf(MuscleRole.PRIMARY) else MuscleRole.entries.toSet()
        val shown = roles.map { visual.roleOf(it) }.toSet()
        val emphasis = runCatching { visual.emphasis(exerciseId) }.getOrDefault(emptyMap()).filterValues { it.role in shown }
        val resolved = painter.resolve(emphasis)
        val bounds = poses.map { BodyBounds.of(it) }
        var l = bounds.minOf { it.left } - 40f; var t = bounds.minOf { it.top } - 40f
        var r = bounds.maxOf { it.right } + 40f; val b = FLOOR_Y + 60f
        // Le contour dessiné dépasse parfois les articulations (bassin en haut d'une pompe piquée) : le cadre le contient.
        val drawn = poses.mapNotNull { p ->
            mutableListOf<DrawOp>().also { painter.paint(p, emptyMap(), FigureStyle(fibers = false), it) }
                .mapNotNull { (it as? DrawOp.FillPath)?.path?.bounds }.takeIf { it.isNotEmpty() }
        }.flatten()
        if (drawn.isNotEmpty()) {
            t = minOf(t, drawn.minOf { it.top } - 24f)
            l = minOf(l, drawn.minOf { it.left } - 24f); r = maxOf(r, drawn.maxOf { it.right } + 24f)
        }
        wallX?.let { if (wallLeft) l = minOf(l, it - 60f) else r = maxOf(r, it + 60f) }
        // Cadre du corps seul, commun à toutes les étapes (placement de la loupe).
        val base = Triple(l, t, r)
        // Le matériel (atelier L-CL-24) entre dans le cadre : objets tenus de l'image montrée et du fantôme, supports.
        val shownHeld = listOfNotNull(world.held.getOrNull(focus.coerceIn(poses.indices)), world.held.getOrNull(ghost).takeIf { !thumbnail && focus != ghost }).flatten()
        val gear = shownHeld.flatMap { EquipmentKit2027.extent(it) } + world.supports.flatMap { EquipmentKit2027.extent(it) } +
            (if (world.machine.isEmpty()) emptyList() else MachineKit2027.extent(world.machine, machineSpec!!)) +
            listOfNotNull(world.props.getOrNull(focus.coerceIn(poses.indices)), world.props.getOrNull(ghost).takeIf { !thumbnail && focus != ghost }).flatten().flatMap { Props2027.extent(it) }
        if (gear.isNotEmpty()) {
            l = minOf(l, gear.minOf { it.x } - 24f); r = maxOf(r, gear.maxOf { it.x } + 24f); t = minOf(t, gear.minOf { it.y } - 24f)
        }
        // Barre fixe et anneaux pendent d'une traverse au haut du cadre.
        if (world.supports.any { it.kind == "rings" }) t = minOf(t, world.supports.filter { it.kind == "rings" }.mapNotNull { it.point?.y }.min() - 120f)
        val focusPose = poses[focus.coerceIn(poses.indices)]
        // Loupe de prise, placée image par image dans le vide le plus proche de la main (corps, fantôme, matériel de cette
        // image évités), indépendamment de l'étape montrée ; le cadre contient la loupe de chaque image : d'une étape à
        // l'autre il ne change pas (sinon la barre semblait descendre quand on feuillette, relecture des tractions).
        val loupes = if (thumbnail || world.grip == null) emptyList() else poses.indices.map { i ->
            val ghost = poses.first().takeIf { i != 0 }
            val boxes = (listOfNotNull(world.held.getOrNull(i), world.held.getOrNull(0).takeIf { i != 0 }).flatten().flatMap { EquipmentKit2027.extent(it) } +
                world.supports.flatMap { EquipmentKit2027.extent(it) }).chunked(2).map { (a, z) -> listOf(Point(a.x, a.y), Point(z.x, a.y), Point(z.x, z.y), Point(a.x, z.y)) }
            val obstacles = listOfNotNull(poses[i], ghost).flatMap { p ->
                mutableListOf<DrawOp>().also { painter.paint(p, emptyMap(), FigureStyle(fibers = false), it) }.mapNotNull { (it as? DrawOp.FillPath)?.path?.polygons }.flatten()
            } + boxes
            GripInset2027.place(poses[i], obstacles, base.first, base.second, base.third, FLOOR_Y)
        }
        loupes.forEach { c -> l = minOf(l, c.x - GripInset2027.R - 16f); r = maxOf(r, c.x + GripInset2027.R + 16f); t = minOf(t, c.y - GripInset2027.R - 16f) }
        val loupe = loupes.getOrNull(focus.coerceIn(poses.indices))
        // Loupe d'appui, vue de dessus : une seule place pour toutes les images (les pieds ne bougent pas), à l'écart du corps
        // et du matériel de chaque image et des loupes de prise ; vignette comprise (l'appui y distingue l'exercice).
        val stance = world.stance?.let {
            val obstacles = poses.indices.flatMap { i ->
                mutableListOf<DrawOp>().also { painter.paint(poses[i], emptyMap(), FigureStyle(fibers = false), it) }.mapNotNull { (it as? DrawOp.FillPath)?.path?.polygons }.flatten() +
                    (world.held.getOrNull(i).orEmpty().flatMap { EquipmentKit2027.extent(it) } + world.supports.flatMap { EquipmentKit2027.extent(it) })
                        .chunked(2).map { (a, z) -> listOf(Point(a.x, a.y), Point(z.x, a.y), Point(z.x, z.y), Point(a.x, z.y)) }
            } + loupes.flatMap { c -> Smooth.circle(c, GripInset2027.R + 12f).polygons }
            StanceInset2027.place(poses.first(), obstacles, base.first, base.second, base.third, FLOOR_Y)
        }
        stance?.let { c -> l = minOf(l, c.x - StanceInset2027.R - 16f); r = maxOf(r, c.x + StanceInset2027.R + 16f); t = minOf(t, c.y - StanceInset2027.R - 16f) }
        val ops = mutableListOf<DrawOp>()
        BodyBounds.of(focusPose).let { fb -> ops += DrawOp.GroundShadow((fb.left + fb.right) / 2, FLOOR_Y + 2f, (fb.width / 2).coerceAtMost(330f), 10f, palette.shadow, 0.22f) }
        Equipment2027.floor(FLOOR_Y, l + 20f, r - 20f, colors, ops)
        // Tapis : au sol seulement (un corps suspendu à l'horizontale, relevé de genoux, n'en a pas).
        val hanging = world.supports.any { it.kind in AuthoredWorld2027.HANGING }
        if (setting == SketchSetting.MAT || (!hanging && poses.any { abs(sin(it.trunk)) < 0.5f })) Equipment2027.mat(FLOOR_Y, l + 40f, (wallX ?: r) - 40f, colors, ops)
        wallX?.let { Equipment2027.wall(it, t, FLOOR_Y, colors, ops, left = wallLeft, target = wallTarget) }
        // Haut du cadre final (après le recadrage 4:3 ou carré) : les sangles des anneaux y montent.
        val frameTop = (r - l).let { w -> (b - t).let { h -> if (thumbnail) b - maxOf(w, h) else if (w / h < 4f / 3f) t else b - w * 3f / 4f } }
        fun ringOf(i: Int) = world.rings.getOrNull(i)
        world.supports.forEach { EquipmentKit2027.support(it, front = false, frameTop = frameTop, c = colors, ops = ops, ring = ringOf(focus.coerceIn(poses.indices))) }
        val focusIndex = focus.coerceIn(poses.indices)
        machineSpec?.let { MachineKit2027.draw(world.machine, it, focusIndex, front = false, c = colors, ops = ops) }
        // Accessoires dessinés (lot D) : ceux de l'image montrée ; ceux du fantôme seulement s'ils ont bougé.
        val focusProps = world.props.getOrNull(focusIndex).orEmpty()
        val ghostProps = if (thumbnail || focus == ghost) emptyList() else world.props.getOrNull(ghost).orEmpty().filter { g -> focusProps.none { it.id == g.id && it.pts == g.pts } }
        Props2027.draw(ghostProps, front = false, c = colors, alpha = 0.3f, ops = ops)
        Props2027.draw(focusProps, front = false, c = colors, alpha = 1f, ops = ops)
        fun heldOf(i: Int) = world.held.getOrElse(i) { emptyList() }
        // Un seul fantôme, la position de départ (comme les guides) : plusieurs superposés brouillaient le geste.
        // Fantôme : la position de départ, ou l'image que la spec désigne pour cette étape ([AuthoredSpec.ghosts]).
        if (!thumbnail && focus != ghost) {
            val ghostAlpha = 0.34f
            heldOf(ghost).forEach { EquipmentKit2027.held(it, front = false, c = colors, alpha = ghostAlpha * 0.8f, ops = ops) }
            if (world.ghost == "flat") {
                // Aplat opaque de la teinte qu'aurait le fantôme translucide sur le fond : ses calques ne s'additionnent plus.
                val flat = palette.skin.base.mix(palette.background, 1f - ghostAlpha)
                mutableListOf<DrawOp>().also { painter.paint(poses[ghost], emptyMap(), FigureStyle(ghost = true, fibers = false), it) }
                    .forEach { op -> if (op is DrawOp.FillPath) ops += DrawOp.FillPath(op.path, Fill.Solid(flat), 1f, op.clip) }
                heldOf(ghost).forEach { EquipmentKit2027.held(it, front = true, c = colors, alpha = ghostAlpha * 0.8f, ops = ops) }
            } else painter.paint(poses[ghost], emptyMap(), FigureStyle(alpha = ghostAlpha, ghost = true, fibers = false), ops) {
                heldOf(ghost).forEach { EquipmentKit2027.held(it, front = true, c = colors, alpha = ghostAlpha * 0.8f, ops = ops) }
            }
            heldOf(ghost).forEach { EquipmentKit2027.over(it, colors, ghostAlpha * 0.8f, ops) }
        }
        heldOf(focusIndex).forEach { EquipmentKit2027.held(it, front = false, c = colors, alpha = 1f, ops = ops) }
        painter.paint(focusPose, resolved, FigureStyle(fibers = !thumbnail, innerEdges = !thumbnail), ops) {
            heldOf(focusIndex).forEach { EquipmentKit2027.held(it, front = true, c = colors, alpha = 1f, ops = ops, head = focusPose.headPivot + Vec.dir(focusPose.head) * 50f) }
        }
        heldOf(focusIndex).forEach { EquipmentKit2027.over(it, colors, 1f, ops) }
        world.supports.forEach { EquipmentKit2027.support(it, front = true, frameTop = frameTop, c = colors, ops = ops, ring = ringOf(focusIndex)) }
        machineSpec?.let { MachineKit2027.draw(world.machine, it, focusIndex, front = true, c = colors, ops = ops) }
        Props2027.draw(ghostProps, front = true, c = colors, alpha = 0.3f, ops = ops)
        Props2027.draw(focusProps, front = true, c = colors, alpha = 1f, ops = ops)
        loupe?.let { GripInset2027.draw(focusPose, it, world.grip!!, palette, colors, ops) }
        stance?.let { StanceInset2027.draw(focusPose, it, world.stance!!, StanceInset2027.barForward(poses.first(), heldOf(0)), palette, colors, ops) }
        // Cadre 4:3 (fiche) ou carré (vignette), centré.
        val w = r - l; val h = b - t
        val vb = if (thumbnail) {
            val side = maxOf(w, h); Bounds((l + r) / 2 - side / 2, b - side, (l + r) / 2 + side / 2, b)
        } else if (w / h < 4f / 3f) { val nw = h * 4f / 3f; l -= (nw - w) / 2; r += (nw - w) / 2; Bounds(l, t, r, b) }
        else { val nh = w * 3f / 4f; Bounds(l, b - nh, r, b) }
        val primary = runCatching { visual.primaryNamesFr(exerciseId) }.getOrDefault(emptyList())
        val gearFr = (world.held.flatten().map { it.kind }.distinct().map { GEAR_FR.getValue(it) } + world.supports.map { GEAR_FR.getValue(it.kind) } +
            (machineSpec?.held.orEmpty().map { it.kind }.filter { it in AuthoredWorld2027.CABLE_HANDLES } + world.machine.map { it.kind }).map { GEAR_FR.getValue(it) } + world.propLabels).distinct()
        val description = "$nameFr, vue de profil." + (if (gearFr.isNotEmpty()) " Matériel : ${gearFr.joinToString(", ")}." else "") + (GRIP_FR[world.grip]?.let { " Loupe sur la main : $it." } ?: "") + (world.stance?.let { " ${StanceInset2027.describeFr(it)}" } ?: "") + (if (primary.isNotEmpty()) " Muscles principaux : ${primary.joinToString(", ")}." else "") + descriptionTail
        return ExerciseScene(exerciseId, vb, palette.background, ops, emptyList(), emptyList(), emptyList(), description)
    }
}
