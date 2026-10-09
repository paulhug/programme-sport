package com.programmesport.anatomy

import kotlin.math.max

/**
 * Rendu de l'atlas 2027 en une liste d'opérations de dessin NEUTRES (aucune dépendance Android) :
 * Compose les rejoue avec `drawPath` + `Brush.radialGradient` + `clipPath` ; le SVG des aperçus
 * et des tests les écrit telles quelles ([AnatomySvg2027]). Contrat : ANATOMY-VISUAL-2027.md.
 *
 * Les couleurs sont une PROPOSITION (palette 2027) : Work peut remplacer [AnatomyPalette2027] par
 * les jetons de son design system sans toucher au reste.
 */
enum class AnatomyTheme { LIGHT, DARK }

/** Niveau de détail : FULL pour l'écran, LIGHT pour une vignette (sans fibres ni ombres internes). */
enum class AnatomyDetail { FULL, LIGHT }

/** Couleur ARGB 32 bits. */
@JvmInline
value class Argb(val value: Long) {
    val alpha get() = ((value shr 24) and 0xFF).toInt()
    val red get() = ((value shr 16) and 0xFF).toInt()
    val green get() = ((value shr 8) and 0xFF).toInt()
    val blue get() = (value and 0xFF).toInt()
    val hex get() = "#%02X%02X%02X".format(red, green, blue)

    fun mix(other: Argb, t: Float): Argb {
        fun c(a: Int, b: Int) = (a + (b - a) * t).toInt().coerceIn(0, 255).toLong()
        return Argb((0xFFL shl 24) or (c(red, other.red) shl 16) or (c(green, other.green) shl 8) or c(blue, other.blue))
    }

    companion object {
        fun rgb(hex: Long) = Argb(0xFF000000L or hex)
    }
}

/** Trois tons : lumière, base, ombre (dégradé radial éclairé par le haut). */
data class Tone(val light: Argb, val base: Argb, val shadow: Argb) {
    fun mix(other: Tone, t: Float) = Tone(light.mix(other.light, t), base.mix(other.base, t), shadow.mix(other.shadow, t))
}

sealed interface Fill {
    data class Solid(val color: Argb) : Fill
    /** Centre et rayon en unités de l'atlas ; arrêts (position 0–1, couleur). */
    data class Radial(val cx: Float, val cy: Float, val radius: Float, val stops: List<Pair<Float, Argb>>) : Fill
    data class Linear(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val stops: List<Pair<Float, Argb>>, val stopAlphas: List<Float>) : Fill
}

sealed interface DrawOp {
    data class FillPath(val path: VectorPath, val fill: Fill, val alpha: Float = 1f, val clip: VectorPath? = null) : DrawOp
    data class StrokePath(
        val path: VectorPath, val color: Argb, val width: Float, val alpha: Float,
        val clip: VectorPath? = null, val dash: List<Float>? = null,
    ) : DrawOp
    /** Halo flou autour d'une forme (BlurMaskFilter / RenderEffect ; repli : trait large translucide). */
    data class Glow(val path: VectorPath, val color: Argb, val radius: Float, val alpha: Float) : DrawOp
    /** Ombre portée au sol (ellipse floue). */
    data class GroundShadow(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val color: Argb, val alpha: Float) : DrawOp
}

data class LegendItem(val role: HighlightRole, val labelFr: String, val color: Argb)

data class AnatomyScene(
    val view: BodyView,
    val mode: AnatomyLayerMode,
    val theme: AnatomyTheme,
    val viewBox: Bounds,
    val background: Argb,
    val ops: List<DrawOp>,
    val legend: List<LegendItem>,
    /** Phrase pour le lecteur d'écran : vue, mode, puis chaque structure concernée avec son rôle et son côté. */
    val contentDescriptionFr: String,
)

data class AnatomyPalette2027(
    val background: Argb,
    val deep: Argb,
    val edge: Argb,
    val edgeAlpha: Float,
    val fiber: Argb,
    val fiberAlpha: Float,
    val shadow: Argb,
    val muscle: Tone,
    val skin: Tone,
    val tendon: Tone,
    val bone: Tone,
    val joint: Tone,
    val roles: Map<HighlightRole, Tone>,
) {
    companion object {
        private fun t(a: Long, b: Long, c: Long) = Tone(Argb.rgb(a), Argb.rgb(b), Argb.rgb(c))

        private val ROLES_LIGHT = mapOf(
            HighlightRole.SELECTED to t(0x9C8CFF, 0x6A52F5, 0x4429C9),
            HighlightRole.SYMPTOM_ACTIVE to t(0xFF7FA8, 0xE63B72, 0xA91C4D),
            HighlightRole.PRIMARY to t(0xFF8A6B, 0xF2533A, 0xC2311F),
            HighlightRole.SECONDARY to t(0xFFC27A, 0xF49A3A, 0xC9711C),
            HighlightRole.STABILIZER to t(0xFFE3A3, 0xF2C66B, 0xC99A3D),
            HighlightRole.JOINT to t(0x8FEAE6, 0x2EC4C0, 0x15928E),
            HighlightRole.SYMPTOM_HISTORY to t(0xF3C6D4, 0xD995AB, 0xA86A80),
            HighlightRole.LOAD to t(0xFFB38A, 0xF07B45, 0xB9521F),
        )

        val LIGHT = AnatomyPalette2027(
            background = Argb.rgb(0xF4F1ED), deep = Argb.rgb(0xA3958A), edge = Argb.rgb(0x7D6E63), edgeAlpha = 0.32f,
            fiber = Argb.rgb(0x6F6259), fiberAlpha = 0.16f, shadow = Argb.rgb(0x3B2F28),
            muscle = t(0xEDE6DF, 0xD9CEC4, 0xB9AA9D), skin = t(0xE8E1DA, 0xD6CCC2, 0xBFB2A6),
            tendon = t(0xECE6DF, 0xDCD3C9, 0xC3B6A9), bone = t(0xF0EAE3, 0xDFD6CB, 0xC6B9AC),
            joint = t(0xFFFFFF, 0xEDE7E0, 0xCFC4B8), roles = ROLES_LIGHT,
        )

        val DARK = AnatomyPalette2027(
            background = Argb.rgb(0x0E1116), deep = Argb.rgb(0x1A1F29), edge = Argb.rgb(0x0A0D12), edgeAlpha = 0.55f,
            fiber = Argb.rgb(0x0B0E14), fiberAlpha = 0.28f, shadow = Argb.rgb(0x000000),
            muscle = t(0x56607A, 0x3E4659, 0x2A3040), skin = t(0x4A5268, 0x383F51, 0x272C39),
            tendon = t(0x68718A, 0x525A70, 0x3D4457), bone = t(0x6C7590, 0x545D74, 0x3E4558),
            joint = t(0x9AA3B8, 0x6E778C, 0x4C5468),
            roles = ROLES_LIGHT + mapOf(
                HighlightRole.SELECTED to t(0xB0A3FF, 0x7B66FF, 0x4B33C7),
                HighlightRole.PRIMARY to t(0xFF9478, 0xFF5A3F, 0xB5321F),
                HighlightRole.SECONDARY to t(0xFFC98A, 0xFF9E45, 0xB8671C),
                HighlightRole.STABILIZER to t(0xFFE7AE, 0xF7CF78, 0xA88438),
            ),
        )

        fun of(theme: AnatomyTheme) = if (theme == AnatomyTheme.LIGHT) LIGHT else DARK
    }
}

class AnatomyRenderer2027(
    private val taxonomy: AnatomyTaxonomy,
    val atlas: AnatomyAtlas2027,
    private val palettes: (AnatomyTheme) -> AnatomyPalette2027 = AnatomyPalette2027::of,
) {
    private val highlighter = AnatomyHighlighter(taxonomy, atlas.geometry())

    fun render(
        view: BodyView,
        mode: AnatomyLayerMode,
        theme: AnatomyTheme,
        highlights: List<Highlight> = emptyList(),
        detail: AnatomyDetail = AnatomyDetail.FULL,
    ): AnatomyScene {
        val p = palettes(theme)
        val av = atlas[view]
        val paints = highlighter.paint(view, highlights).associateBy { it.shapeId }
        val ops = mutableListOf<DrawOp>()
        val full = detail == AnatomyDetail.FULL
        val any = paints.isNotEmpty()

        ops += DrawOp.GroundShadow(200f, 976f, 78f, 9f, p.shadow, 0.18f)
        val body = mode == AnatomyLayerMode.BODY
        ops += DrawOp.FillPath(av.silhouette, Fill.Solid(if (mode == AnatomyLayerMode.MUSCLES) p.deep else p.skin.base))

        val decor = av.decor.sortedBy { it.z }.toMutableList()
        val overlays = mutableListOf<Pair<AtlasShape, ShapePaint>>()
        for (s in av.shapes) {
            while (decor.isNotEmpty() && decor.first().z < s.z) drawDecor(ops, decor.removeAt(0), p, mode)
            val paint = paints[s.id]
            when (s.nature) {
                ArtNature.ZONE, ArtNature.DEEP -> { if (paint != null) overlays += s to paint; continue }
                ArtNature.JOINT -> continue
                else -> Unit
            }
            val tone = baseTone(s.nature, mode, p)
            val role = paint?.let { p.roles.getValue(it.role).let { r -> tone.mix(r, 0.35f + 0.65f * it.intensity) } }
            val shown = role ?: tone
            if (paint != null && full && paint.role <= HighlightRole.SECONDARY) {
                ops += DrawOp.Glow(s.art, p.roles.getValue(paint.role).base, 6f, 0.45f * paint.intensity)
            }
            val alpha = when {
                mode == AnatomyLayerMode.JOINTS -> 0.85f
                any && paint == null && s.nature == ArtNature.MUSCLE -> 0.78f
                else -> 1f
            }
            // Mode Corps : peau continue (contour complet, sans sillon), le relief musculaire reste suggéré par le modelé.
            ops += DrawOp.FillPath(if (body || mode == AnatomyLayerMode.JOINTS) s.hit else s.art, radial(s, shown, view), alpha)
            if (full && mode == AnatomyLayerMode.MUSCLES && (s.nature == ArtNature.MUSCLE || s.nature == ArtNature.SKIN)) {
                ops += DrawOp.StrokePath(s.art, p.edge, 3.2f, p.edgeAlpha, clip = s.art)
            }
            if (full && mode == AnatomyLayerMode.MUSCLES && s.fibers != null) {
                val color = if (paint != null && theme == AnatomyTheme.LIGHT) p.roles.getValue(paint.role).shadow.mix(Argb.rgb(0x5A1408), 0.4f) else p.fiber
                ops += DrawOp.StrokePath(s.fibers, color, 0.55f, p.fiberAlpha * if (paint != null) 1.3f else 1f)
            }
        }
        decor.forEach { drawDecor(ops, it, p, mode) }

        // Structures profondes et zones concernées : par-dessus, en transparence, contour net.
        overlays.forEach { (s, paint) ->
            val color = p.roles.getValue(paint.role).base
            if (full) ops += DrawOp.Glow(s.art, color, 5f, 0.35f * paint.intensity)
            ops += DrawOp.FillPath(s.art, Fill.Solid(color), 0.24f + 0.2f * paint.intensity)
            ops += DrawOp.StrokePath(s.art, color, 1.4f, 0.95f, dash = if (s.nature == ArtNature.DEEP) listOf(4f, 3f) else null)
        }
        // Articulations : toutes en mode Articulations, sinon seulement celles qui sont concernées.
        av.shapes.filter { it.nature == ArtNature.JOINT }.forEach { s ->
            val paint = paints[s.id]
            if (mode != AnatomyLayerMode.JOINTS && paint == null) return@forEach
            val tone = paint?.let { p.roles.getValue(it.role) } ?: p.joint
            if (paint != null && full) ops += DrawOp.Glow(s.art, tone.base, 7f, 0.6f)
            // Anneau translucide + point central : on lit la position sans masquer le corps.
            ops += DrawOp.FillPath(s.art, radial(s, tone, view), if (paint != null) 0.85f else 0.42f)
            ops += DrawOp.StrokePath(s.art, if (paint != null) tone.light else p.joint.light, 1.3f, if (paint != null) 1f else 0.8f)
            val c = s.box.center
            ops += DrawOp.FillPath(circle(c.x, c.y, minOf(2.2f, minOf(s.box.width, s.box.height) / 4)), Fill.Solid(if (paint != null) tone.shadow else p.edge), 0.9f)
        }
        // Détails (plis, séparations des doigts et des orteils, ongles) : un seul tracé ; absents des
        // vignettes, où ils seraient illisibles.
        if (full && av.details.isNotEmpty()) ops += DrawOp.StrokePath(VectorPath.of(av.details.flatMap { it.commands }), p.edge, 0.8f, 0.45f)
        if (full) {
            ops += DrawOp.FillPath(
                av.silhouette,
                Fill.Linear(0f, 0f, 400f, 0f, listOf(0f to Argb.rgb(0xFFFFFF), 0.5f to Argb.rgb(0xFFFFFF), 1f to Argb.rgb(0x000000)), listOf(0.10f, 0f, 0.10f)),
            )
        }
        val roles = paints.values.map { it.role }.toSortedSet()
        return AnatomyScene(
            view, mode, theme, av.viewBox, p.background, ops,
            roles.map { LegendItem(it, it.labelFr, p.roles.getValue(it).base) },
            describe(view, mode, highlights),
        )
    }

    private fun circle(cx: Float, cy: Float, r: Float): VectorPath {
        val k = 0.5523f * r
        return VectorPath.of(listOf(
            PathCommand.MoveTo(cx + r, cy),
            PathCommand.CubicTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r),
            PathCommand.CubicTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy),
            PathCommand.CubicTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r),
            PathCommand.CubicTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy),
            PathCommand.Close,
        ))
    }

    private fun drawDecor(ops: MutableList<DrawOp>, d: AtlasDecor, p: AnatomyPalette2027, mode: AnatomyLayerMode) {
        if (mode == AnatomyLayerMode.JOINTS) return
        val tone = if (d.nature == ArtNature.TENDON) p.tendon else p.bone
        ops += DrawOp.FillPath(d.art, Fill.Solid(tone.base), 0.9f)
    }

    private fun baseTone(nature: ArtNature, mode: AnatomyLayerMode, p: AnatomyPalette2027): Tone = when {
        mode != AnatomyLayerMode.MUSCLES -> if (nature == ArtNature.BONE) p.bone else p.skin
        nature == ArtNature.MUSCLE -> p.muscle
        nature == ArtNature.TENDON -> p.tendon
        nature == ArtNature.BONE -> p.bone
        else -> p.skin
    }

    /** Dégradé éclairé par le haut ; la lumière glisse vers l'axe du corps (même modelé des deux côtés). */
    private fun radial(s: AtlasShape, tone: Tone, view: BodyView): Fill.Radial {
        val b = s.box
        val mid = b.center.x
        val shift = when {
            b.right <= 201f -> -0.12f
            b.left >= 199f -> 0.12f
            else -> 0f
        }
        val r = max(b.width, b.height) * 0.85f
        return Fill.Radial(mid + shift * b.width, b.top + 0.27f * b.height, r, listOf(0f to tone.light, 0.55f to tone.base, 1f to tone.shadow))
    }

    private fun describe(view: BodyView, mode: AnatomyLayerMode, highlights: List<Highlight>): String {
        val head = "Corps humain, vue ${view.labelFr.lowercase()}, affichage ${mode.labelFr.lowercase()}"
        if (highlights.isEmpty()) return "$head."
        val byRole = highlights.sortedBy { it.role }.groupBy { it.role }
        return head + ". " + byRole.entries.joinToString(" ") { (role, hs) ->
            role.labelFr + " : " + hs.joinToString(", ") { h ->
                val label = taxonomy[h.structure].let { it.commonFr ?: it.labelFr }
                when {
                    h.sides.size == 1 -> "$label, côté ${h.sides.first().labelFr}"
                    else -> label
                }
            } + "."
        }
    }
}
