package com.programmesport.media.factory

import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.ExerciseAnatomy
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.Point
import com.programmesport.media.CameraView
import com.programmesport.media.MediaAccessibility
import com.programmesport.media.MediaAsset
import com.programmesport.media.MediaFormat
import com.programmesport.media.MediaKind
import com.programmesport.media.MediaLicense
import com.programmesport.media.MediaLocation
import com.programmesport.media.MediaOrigin
import com.programmesport.media.MediaProvenance
import com.programmesport.media.MediaRendition
import com.programmesport.media.MediaRole
import com.programmesport.media.PedagogicalReview
import com.programmesport.media.ThemeVariant
import com.programmesport.media.figure.FigureScene
import com.programmesport.media.figure.FigureSide
import com.programmesport.media.figure.FigureSvg
import com.programmesport.media.figure.Pose2D
import com.programmesport.media.figure.PosedFigure
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max

/**
 * Fabrique d'illustrations ORIGINALES à partir des séquences de Work (contrat
 * docs/contracts/MEDIA-FACTORY-V2.md). Pour chaque exercice : illustration principale (départ en
 * transparence, arrivée pleine, trajectoire, muscles), une image par étape, une vignette, en
 * thème clair et sombre, avec texte alternatif et entrées de manifeste.
 *
 * Ce que la fabrique ne fait PAS : retoucher les poses de Work, dessiner un matériel dont elle
 * ignore la position, ou se dire validée. Chaque média porte le niveau mesuré par [PoseQuality]
 * et la relecture pédagogique `NOT_REVIEWED` (ou `POSES_TO_REWORK`).
 */
class IllustrationFactory(private val anatomy: AnatomyV2) {
    data class Rendered(val path: String, val theme: ThemeVariant, val svg: String) {
        val bytes: ByteArray get() = svg.encodeToByteArray()
    }

    data class Bundle(
        val exerciseId: String,
        val quality: PoseQuality.Report,
        val files: List<Rendered>,
        val assets: List<MediaAsset>,
        /** Matériel cité par la séquence mais non dessiné (position inconnue). */
        val equipmentNotDrawn: Set<String>,
        /** Supports portant le corps et non dessinés : la figure peut sembler flotter. */
        val supportNotDrawn: Set<String>,
    )

    data class Input(val board: Storyboard, val nameFr: String, val sourceCommit: String, val createdOn: String)

    fun produce(input: Input): Bundle {
        val board = input.board
        val quality = PoseQuality.assess(board, board.exerciseId)
        require(quality.level != PoseQuality.Level.INSUFFICIENT) { "${board.exerciseId} : ${quality.issues.joinToString { it.messageFr }}" }
        val exercise = anatomy.exercises[board.exerciseId]
        val drawn = board.equipment.filter { Equipment.kind(it) != null }.toSet()
        val notDrawn = board.equipment - drawn - Equipment.IMPLICIT - Equipment.CUES
        val supportMissing = notDrawn.intersect(Equipment.SUPPORTS)
        val review = if (quality.level == PoseQuality.Level.INCONSISTENT) PedagogicalReview.POSES_TO_REWORK else PedagogicalReview.NOT_REVIEWED
        val files = mutableListOf<Rendered>()
        val assets = mutableListOf<MediaAsset>()
        val dir = "media/factory/${board.exerciseId}"
        val muscles = exercise?.let { e -> e.withRole(MuscleRole.PRIMARY).map { anatomy.taxonomy[it].labelFr } }.orEmpty()
        val view = when {
            board.viewFr.startsWith("Vue de face") -> CameraView.FRONT
            board.viewFr.startsWith("Vue de dos") -> CameraView.BACK
            board.viewFr.startsWith("Vue du dessus") -> CameraView.TOP
            board.viewFr.startsWith("Vue oblique") -> CameraView.THREE_QUARTER
            else -> CameraView.SIDE
        }
        val synth = "Illustration synthétique générée depuis les postures du croquis, non relue par un professionnel."
        val gear = (if (notDrawn.isNotEmpty()) " Matériel non représenté : ${notDrawn.map(Equipment::labelFr).distinct().sorted().joinToString(", ")}." else "") +
            (if (supportMissing.isNotEmpty()) " Le corps repose sur un appui non dessiné." else "")
        val musclesText = if (muscles.isNotEmpty()) " Muscles principaux mis en évidence : ${muscles.joinToString(", ")}." else ""

        fun asset(id: String, role: MediaRole, kind: MediaKind, paths: List<Rendered>, alt: String) = MediaAsset(
            id = id, exerciseIds = setOf(board.exerciseId), kind = kind, role = role, view = view,
            renditions = paths.map { r -> MediaRendition(MediaLocation.Bundled(r.path), MediaFormat.SVG, WIDTH[role], WIDTH[role], r.bytes.size.toLong(), sha256(r.bytes), r.theme) },
            anatomyOverlay = exercise?.withRole(MuscleRole.PRIMARY)?.map { it.value }?.toSet().orEmpty(),
            license = MediaLicense("LicenseRef-ProgrammeSport-Generated", author = "Programme Sport"),
            provenance = MediaProvenance(MediaOrigin.GENERATED, "media-factory-v2", input.createdOn, tool = "media-factory-v2 ${VERSION}, poses Work ${input.sourceCommit.take(7)}",
                notes = "${quality.level.labelFr}. ${quality.issues.joinToString(" ") { it.messageFr + "." }}".trim()),
            accessibility = MediaAccessibility(altFr = alt, captionFr = synth),
            review = review,
        )

        // Illustration principale : départ → arrivée.
        val start = board.frames[0]; val end = board.frames[1]
        val hero = THEMES.map { (theme, palette) -> Rendered("$dir/hero-${theme.name.lowercase()}.svg", theme, svg(board, start, end, exercise, palette, "${input.nameFr} — départ et arrivée", ghost = true, arrow = true)) }
        files += hero
        assets += asset("factory.${board.exerciseId}.hero", MediaRole.HERO, MediaKind.VECTOR_ILLUSTRATION, hero,
            "« ${input.nameFr} » (${board.viewFr.lowercase(Locale.FRENCH)}). Départ, en transparence : ${start.textFr} Arrivée : ${end.textFr}$musclesText$gear")
        // Une image par étape distincte (la dernière étape répète souvent le départ : on ne la duplique pas).
        val steps = board.frames.withIndex().distinctBy { it.value.pose }
        steps.forEach { (i, frame) ->
            val r = THEMES.map { (theme, palette) -> Rendered("$dir/step-${i + 1}-${theme.name.lowercase()}.svg", theme, svg(board, frame, frame, exercise, palette, "${input.nameFr} — étape ${i + 1}", ghost = false, arrow = false)) }
            files += r
            val role = when (i) { 0 -> MediaRole.START_POSTURE; 1 -> MediaRole.END_POSTURE; else -> MediaRole.MOVEMENT }
            assets += asset("factory.${board.exerciseId}.step-${i + 1}", role, MediaKind.VECTOR_ILLUSTRATION, r, "« ${input.nameFr} », étape ${i + 1} sur ${board.frames.size} : ${frame.textFr}$gear")
        }
        // Vignette : la posture d'arrivée seule, cadrée serré.
        val thumbs = THEMES.map { (theme, palette) -> Rendered("$dir/thumb-${theme.name.lowercase()}.svg", theme, thumbnail(board, end, exercise, palette, input.nameFr)) }
        files += thumbs
        assets += asset("factory.${board.exerciseId}.thumb", MediaRole.THUMBNAIL, MediaKind.VECTOR_ILLUSTRATION, thumbs, "Vignette de « ${input.nameFr} » : ${end.textFr}")
        return Bundle(board.exerciseId, quality, files, assets, notDrawn, supportMissing)
    }

    // ── SVG ───────────────────────────────────────────────────────────────────────────────────

    private fun svg(board: Storyboard, from: StoryFrame, to: StoryFrame, exercise: ExerciseAnatomy?, palette: FigureSvg.Palette, title: String, ghost: Boolean, arrow: Boolean): String {
        val u = PosedFigure.UNIT
        val a = PosedFigure.build(from.pose, board.figureView)
        val b = PosedFigure.build(to.pose, board.figureView)
        val sb = StringBuilder()
        sb.append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${f(u)} ${f(u)}" width="${WIDTH[MediaRole.HERO]}" height="${WIDTH[MediaRole.HERO]}" role="img" aria-label="${xml(title)}"><title>${xml(title)}</title>""")
        palette.background?.let { sb.append("""<rect width="${f(u)}" height="${f(u)}" fill="$it"/>""") }
        groundShadow(sb, b, palette)
        // Départ : une seule silhouette fusionnée, en transparence.
        if (ghost) sb.append("""<path d="${a.parts.joinToString("") { Svg.compact(it.path) }}" fill="${palette.ghost}" fill-opacity="0.13"/>""")
        val gear = (board.equipment + listOfNotNull(to.apparatus)).mapNotNull { Equipment.kind(it) }.toSet()
        Equipment.behind(sb, gear, to.pose, b.torsoLength, palette)
        figure(sb, b, exercise, palette)
        Equipment.inHands(sb, gear, to.pose, b.torsoLength, palette, board.figureView)
        if (arrow) trajectory(sb, exercise, from.pose, to.pose, b.torsoLength, palette)
        sb.append("</svg>")
        return sb.toString()
    }

    private fun thumbnail(board: Storyboard, frame: StoryFrame, exercise: ExerciseAnatomy?, palette: FigureSvg.Palette, name: String): String {
        val scene = PosedFigure.build(frame.pose, board.figureView)
        val bx = scene.bounds
        val size = max(bx.right - bx.left, bx.bottom - bx.top) * 1.16f
        val cx = (bx.left + bx.right) / 2; val cy = (bx.top + bx.bottom) / 2
        val sb = StringBuilder()
        sb.append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="${f(cx - size / 2)} ${f(cy - size / 2)} ${f(size)} ${f(size)}" width="${WIDTH[MediaRole.THUMBNAIL]}" height="${WIDTH[MediaRole.THUMBNAIL]}" role="img" aria-label="${xml(name)}"><title>${xml(name)}</title>""")
        palette.background?.let { sb.append("""<rect x="${f(cx - size / 2)}" y="${f(cy - size / 2)}" width="${f(size)}" height="${f(size)}" rx="${f(size * 0.12f)}" fill="$it"/>""") }
        val gear = board.equipment.mapNotNull { Equipment.kind(it) }.toSet()
        Equipment.behind(sb, gear, frame.pose, scene.torsoLength, palette)
        figure(sb, scene, exercise, palette)
        Equipment.inHands(sb, gear, frame.pose, scene.torsoLength, palette, board.figureView)
        sb.append("</svg>")
        return sb.toString()
    }

    private fun figure(sb: StringBuilder, scene: FigureScene, exercise: ExerciseAnatomy?, palette: FigureSvg.Palette) {
        val paints = PosedFigure.paint(scene, anatomy, exercise)
        scene.parts.forEachIndexed { i, part ->
            val base = if (part.side == FigureSide.FAR) palette.far else palette.near
            // Surbrillance pré-mélangée : un seul élément par partie (fond, muscle et contour).
            val fill = paints[i]?.let { p -> Svg.mix(base, palette.roles.getValue(p.role), 0.45f + 0.55f * p.intensity) } ?: base
            sb.append("""<path d="${Svg.compact(part.path)}" fill="$fill" stroke="${palette.outline}" stroke-opacity="0.55" stroke-width="2.2" stroke-linejoin="round"/>""")
        }
    }

    private fun groundShadow(sb: StringBuilder, scene: FigureScene, palette: FigureSvg.Palette) {
        val y = scene.bounds.bottom
        if (y > PosedFigure.UNIT * 0.97f) return
        val cx = (scene.bounds.left + scene.bounds.right) / 2
        val rx = (scene.bounds.right - scene.bounds.left) / 2 + scene.torsoLength * 0.2f
        sb.append("""<ellipse cx="${f(cx)}" cy="${f(y + 6)}" rx="${f(rx)}" ry="${f(scene.torsoLength * 0.05f)}" fill="${palette.floor}" opacity="0.85"/>""")
    }

    private fun trajectory(sb: StringBuilder, exercise: ExerciseAnatomy?, from: Pose2D, to: Pose2D, torso: Float, palette: FigureSvg.Palette) {
        val u = PosedFigure.UNIT
        val a = PosedFigure.trackedPoint(exercise?.pattern, from).let { Point(it.x * u, it.y * u) }
        val b = PosedFigure.trackedPoint(exercise?.pattern, to).let { Point(it.x * u, it.y * u) }
        val dx = b.x - a.x; val dy = b.y - a.y; val len = hypot(dx, dy)
        if (len < torso * 0.12f) return
        val bend = len * 0.18f * (if (a.x > u / 2) -1 else 1)
        val c = Point((a.x + b.x) / 2 - dy / len * bend, (a.y + b.y) / 2 + dx / len * bend)
        val tx = b.x - c.x; val ty = b.y - c.y; val tl = hypot(tx, ty).coerceAtLeast(1e-3f); val ux = tx / tl; val uy = ty / tl
        val h = 22f
        sb.append("""<path d="M${f(a.x)} ${f(a.y)} Q${f(c.x)} ${f(c.y)} ${f(b.x)} ${f(b.y)}" fill="none" stroke="${palette.arrow}" stroke-width="5" stroke-linecap="round" stroke-dasharray="1 12"/>""")
        sb.append("""<path d="M${f(b.x - ux * h - uy * h * 0.55f)} ${f(b.y - uy * h + ux * h * 0.55f)} L${f(b.x)} ${f(b.y)} L${f(b.x - ux * h + uy * h * 0.55f)} ${f(b.y - uy * h - ux * h * 0.55f)}" fill="none" stroke="${palette.arrow}" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/>""")
    }

    companion object {
        const val VERSION = "1.0.0"
        val THEMES = listOf(ThemeVariant.LIGHT to FigureSvg.LIGHT, ThemeVariant.DARK to FigureSvg.DARK)
        /** Taille d'affichage nominale (px) : principale et étapes pleine largeur mobile, vignette de liste. */
        val WIDTH = mapOf(MediaRole.HERO to 480, MediaRole.START_POSTURE to 480, MediaRole.END_POSTURE to 480, MediaRole.MOVEMENT to 480, MediaRole.THUMBNAIL to 96)

        fun f(v: Float) = String.format(Locale.ROOT, "%.1f", v).removeSuffix(".0")
        fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    }
}

/**
 * Matériel dessiné seulement quand sa position découle des postures : ce qui est TENU (barre,
 * haltère, kettlebell) ou ce à quoi l'on est SUSPENDU (barre fixe, anneaux). Le reste (banc, mur,
 * poulie, vélo…) n'est pas dessiné à une place inventée : il est cité dans le texte alternatif.
 */
object Equipment {
    enum class Kind { BARBELL, DUMBBELLS, SINGLE_DUMBBELL, GOBLET, KETTLEBELL, PULL_BAR, RINGS }

    /** Fond neutre (sol) : rien à dessiner ni à signaler. */
    val IMPLICIT = setOf("floor")

    /** Repères d'annotation des croquis de Work (flèches, rotations), pas du matériel. */
    val CUES = setOf("supination", "pronation", "scap", "abduction", "adduction", "ballflight", "ballground", "sitstand", "catcow", "targetwall")

    /** Supports qui PORTENT le corps : sans eux, la figure paraît flotter (signalé, jamais inventé). */
    val SUPPORTS = setOf("bench", "lyingbench", "inclined", "incline", "topbench", "rearbench", "rowbench", "hipbench", "chestbench", "wristbench",
        "seat", "frontseat", "seatedcalf", "roman", "ghd", "preacher", "legpress", "legcurl", "legext", "lyingcurl", "hack", "chestmachine",
        "shouldermachine", "pecdeck", "lat", "row", "rower", "skierg", "bike", "airbike", "step", "jumpbox", "dipbars", "parallettes", "headpad", "boxsquat")

    val LABELS_FR = mapOf(
        "bench" to "banc", "lyingbench" to "banc", "inclined" to "banc incliné", "incline" to "appui surélevé", "topbench" to "banc", "rearbench" to "banc arrière",
        "rowbench" to "banc d'appui", "hipbench" to "banc d'appui du dos", "chestbench" to "banc d'appui poitrine", "wristbench" to "banc", "seat" to "siège",
        "frontseat" to "siège", "seatedcalf" to "machine mollets assis", "roman" to "banc à lombaires", "ghd" to "banc GHD", "preacher" to "pupitre",
        "legpress" to "presse à cuisses", "legcurl" to "machine ischio-jambiers", "legext" to "machine quadriceps", "lyingcurl" to "machine ischio-jambiers allongé",
        "hack" to "hack squat", "chestmachine" to "machine pectoraux", "shouldermachine" to "machine épaules", "pecdeck" to "pec deck", "lat" to "poulie haute (tirage)",
        "row" to "poulie basse (tirage)", "rower" to "rameur", "skierg" to "SkiErg", "bike" to "vélo", "airbike" to "vélo à air", "step" to "marche",
        "jumpbox" to "box", "dipbars" to "barres parallèles", "parallettes" to "parallettes", "headpad" to "coussin de tête", "boxsquat" to "box",
        "rack" to "rack", "wall" to "mur", "backwall" to "mur", "handwall" to "mur", "rightwall" to "mur", "cablehigh" to "poulie haute", "cablelow" to "poulie basse",
        "cableleft" to "poulie latérale", "cablelowright" to "poulie basse", "anklecable" to "poulie à la cheville", "dualcable" to "double poulie",
        "facecable" to "poulie (face pull)", "pallof" to "poulie ou élastique", "ball" to "medecine-ball", "battlerope" to "cordes ondulatoires",
        "jumprope" to "corde à sauter", "doublejumprope" to "corde à sauter", "climbrope" to "corde", "sled" to "traîneau", "sledrope" to "traîneau et corde",
        "landmine" to "landmine", "smith" to "Smith machine", "trapbar" to "trap bar", "zercher" to "barre (prise Zercher)", "hipbar" to "barre sur les hanches",
        "lowbar" to "barre basse", "neutralbar" to "barre à prise neutre", "chestbar" to "barre fixe", "calf" to "marche pour mollets", "mat" to "tapis",
    )

    fun labelFr(token: String) = LABELS_FR[token] ?: token

    fun kind(token: String): Kind? = when (token) {
        "barbell", "ez", "groundbar", "musclebar" -> Kind.BARBELL
        "db", "farmer" -> Kind.DUMBBELLS
        "single_db" -> Kind.SINGLE_DUMBBELL
        "goblet" -> Kind.GOBLET
        "kettlebell", "kettlebell_single" -> Kind.KETTLEBELL
        "highbar", "pullbar" -> Kind.PULL_BAR
        "rings" -> Kind.RINGS
        else -> null
    }

    private fun f(v: Float) = IllustrationFactory.f(v)
    private fun pt(p: Point) = Point(p.x * PosedFigure.UNIT, p.y * PosedFigure.UNIT)

    /** Ce qui passe derrière la figure : la barre fixe au-dessus des mains. */
    fun behind(sb: StringBuilder, kinds: Set<Kind>, pose: Pose2D, torso: Float, palette: FigureSvg.Palette) {
        if (Kind.PULL_BAR in kinds) {
            val h = pt(pose.hand); val h2 = pt(pose.otherHand)
            val y = minOf(h.y, h2.y) - torso * 0.02f
            sb.append("""<line x1="${f(minOf(h.x, h2.x) - torso * 0.9f)}" y1="${f(y)}" x2="${f(maxOf(h.x, h2.x) + torso * 0.9f)}" y2="${f(y)}" stroke="${palette.ghost}" stroke-width="${f(torso * 0.05f)}" stroke-linecap="round"/>""")
        }
    }

    /** Ce qui est tenu, devant la figure. */
    fun inHands(sb: StringBuilder, kinds: Set<Kind>, pose: Pose2D, torso: Float, palette: FigureSvg.Palette, view: PosedFigure.View) {
        val h = pt(pose.hand); val h2 = pt(pose.otherHand)
        val metal = palette.ghost
        val plate = palette.far
        when {
            Kind.BARBELL in kinds -> {
                val c = Point((h.x + h2.x) / 2, (h.y + h2.y) / 2)
                if (view == PosedFigure.View.FRONT) {
                    val half = maxOf(hypot(h.x - h2.x, h.y - h2.y) / 2 + torso * 0.45f, torso * 0.9f)
                    sb.append("""<line x1="${f(c.x - half)}" y1="${f(c.y)}" x2="${f(c.x + half)}" y2="${f(c.y)}" stroke="$metal" stroke-width="${f(torso * 0.035f)}" stroke-linecap="round"/>""")
                    listOf(-1f, 1f).forEach { s -> sb.append("""<rect x="${f(c.x + s * half - torso * 0.06f)}" y="${f(c.y - torso * 0.3f)}" width="${f(torso * 0.12f)}" height="${f(torso * 0.6f)}" rx="${f(torso * 0.03f)}" fill="$plate" stroke="$metal" stroke-width="3"/>""") }
                } else {
                    // De profil : le disque de face, centré sur les mains.
                    sb.append("""<circle cx="${f(c.x)}" cy="${f(c.y)}" r="${f(torso * 0.3f)}" fill="$plate" fill-opacity="0.92" stroke="$metal" stroke-width="4"/>""")
                    sb.append("""<circle cx="${f(c.x)}" cy="${f(c.y)}" r="${f(torso * 0.05f)}" fill="$metal"/>""")
                }
            }
            Kind.DUMBBELLS in kinds -> { dumbbell(sb, h, torso, metal, plate); if (hypot(h.x - h2.x, h.y - h2.y) > torso * 0.05f) dumbbell(sb, h2, torso, metal, plate) }
            Kind.SINGLE_DUMBBELL in kinds -> dumbbell(sb, h, torso, metal, plate)
            Kind.GOBLET in kinds -> dumbbell(sb, Point((h.x + h2.x) / 2, (h.y + h2.y) / 2), torso, metal, plate, vertical = true)
            Kind.KETTLEBELL in kinds -> {
                val c = Point((h.x + h2.x) / 2, (h.y + h2.y) / 2 + torso * 0.14f)
                sb.append("""<circle cx="${f(c.x)}" cy="${f(c.y)}" r="${f(torso * 0.13f)}" fill="$plate" stroke="$metal" stroke-width="3"/>""")
                sb.append("""<path d="M${f(c.x - torso * 0.07f)} ${f(c.y - torso * 0.1f)} Q${f(c.x)} ${f(c.y - torso * 0.24f)} ${f(c.x + torso * 0.07f)} ${f(c.y - torso * 0.1f)}" fill="none" stroke="$metal" stroke-width="${f(torso * 0.03f)}"/>""")
            }
        }
        if (Kind.RINGS in kinds) listOf(h, h2).distinct().forEach { sb.append("""<circle cx="${f(it.x)}" cy="${f(it.y - torso * 0.06f)}" r="${f(torso * 0.09f)}" fill="none" stroke="$metal" stroke-width="${f(torso * 0.03f)}"/>""") }
    }

    private fun dumbbell(sb: StringBuilder, c: Point, torso: Float, metal: String, plate: String, vertical: Boolean = false) {
        val w = torso * 0.22f; val r = torso * 0.07f
        val (dx, dy) = if (vertical) 0f to w / 2 else w / 2 to 0f
        sb.append("""<line x1="${f(c.x - dx)}" y1="${f(c.y - dy)}" x2="${f(c.x + dx)}" y2="${f(c.y + dy)}" stroke="$metal" stroke-width="${f(torso * 0.03f)}"/>""")
        listOf(-1f, 1f).forEach { s -> sb.append("""<circle cx="${f(c.x + s * dx)}" cy="${f(c.y + s * dy)}" r="${f(r)}" fill="$plate" stroke="$metal" stroke-width="3"/>""") }
    }
}

/** Écriture SVG compacte : contours simplifiés au dixième d'unité près de l'œil, coordonnées entières relatives. */
object Svg {
    /** Tolérance de simplification (repère 0–1000) : 0,8 unité = 0,4 px à 480 px. */
    const val TOLERANCE = 0.8f

    fun compact(path: com.programmesport.anatomy.VectorPath, tolerance: Float = TOLERANCE): String = buildString {
        path.polygons.forEach { poly ->
            val pts = simplify(poly, tolerance)
            if (pts.size < 2) return@forEach
            var x = Math.round(pts[0].x); var y = Math.round(pts[0].y)
            append('M').append(x).append(' ').append(y)
            append('l')
            pts.drop(1).forEachIndexed { k, p ->
                val nx = Math.round(p.x); val ny = Math.round(p.y)
                val dx = nx - x; val dy = ny - y
                if (dx == 0 && dy == 0) return@forEachIndexed
                if (k > 0 && dx >= 0) append(' ')
                append(dx); if (dy >= 0) append(' '); append(dy)
                x = nx; y = ny
            }
            append('z')
        }
    }

    /** Douglas–Peucker sur un contour (fermé ou non). */
    fun simplify(points: List<Point>, tolerance: Float): List<Point> {
        if (points.size <= 3) return points
        val keep = BooleanArray(points.size); keep[0] = true; keep[points.lastIndex] = true
        val stack = ArrayDeque<Pair<Int, Int>>(); stack.add(0 to points.lastIndex)
        while (stack.isNotEmpty()) {
            val (a, b) = stack.removeLast()
            var worst = -1f; var at = -1
            for (i in a + 1 until b) { val d = distance(points[i], points[a], points[b]); if (d > worst) { worst = d; at = i } }
            if (at > 0 && worst > tolerance) { keep[at] = true; stack.add(a to at); stack.add(at to b) }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }

    private fun distance(p: Point, a: Point, b: Point): Float {
        val dx = b.x - a.x; val dy = b.y - a.y; val l2 = dx * dx + dy * dy
        if (l2 == 0f) return hypot(p.x - a.x, p.y - a.y)
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / l2).coerceIn(0f, 1f)
        return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
    }

    /** Couleur `over` posée sur `base` avec l'opacité `alpha` (couleurs #RRGGBB). */
    fun mix(base: String, over: String, alpha: Float): String {
        fun c(s: String, i: Int) = s.substring(1 + 2 * i, 3 + 2 * i).toInt(16)
        return "#" + (0..2).joinToString("") { i -> "%02x".format(Math.round(c(base, i) * (1 - alpha) + c(over, i) * alpha).coerceIn(0, 255)) }
    }
}

