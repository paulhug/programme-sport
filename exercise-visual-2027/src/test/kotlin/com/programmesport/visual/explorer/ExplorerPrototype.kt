package com.programmesport.visual.explorer

import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.MuscleRole
import com.programmesport.visual.ExerciseMotions
import com.programmesport.visual.LabelStyle
import com.programmesport.visual.SceneLabel
import com.programmesport.visual.guide.DetailInsets
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuidePart
import com.programmesport.visual.guide.GuideRig
import com.programmesport.visual.guide.GuideView
import com.programmesport.visual.guide.GuideVisual2027
import com.programmesport.visual.guide.Guides
import com.programmesport.visual.guide.TouchTarget
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.Locale

/**
 * Prototype vivant de l'explorateur : une page HTML autonome dont toutes les images, repères, zones
 * de toucher et textes sortent des moteurs Kotlin (mêmes règles que `ExerciseExplorer`). Sert à
 * éprouver les gestes avant Compose ; ce n'est pas le produit.
 *
 *   tools/v2/harness.sh run com.programmesport.visual.explorer.ExplorerPrototype <sortie.html>
 */
object ExplorerPrototype {
    private const val FRAMES = 20
    private val DECIMALS = Regex("(-?\\d+\\.\\d)\\d+")
    private val a = AnatomyV2.default
    private val gv = GuideVisual2027(a.taxonomy, a.exercises)

    private fun n(v: Float) = String.format(Locale.ROOT, "%.1f", v)

    private fun svg(ops: List<DrawOp>, vb: Bounds, labels: List<SceneLabel>, prefix: String, k: Float, theme: AnatomyTheme): String {
        val ink = if (theme == AnatomyTheme.LIGHT) "#2A221D" else "#E8ECF2"
        val sub = if (theme == AnatomyTheme.LIGHT) "#6B5E55" else "#9AA3B5"
        val halo = if (theme == AnatomyTheme.LIGHT) "#F4F1ED" else "#0E1116"
        val text = labels.joinToString("") { l ->
            val badge = l.style == LabelStyle.BADGE
            val size = (if (badge) 15f else if (l.emphasis) 20f else 13f) * k
            val fill = when (l.style) { LabelStyle.BADGE -> "#FFFFFF"; LabelStyle.FAULT -> GuideVisual2027.FAULT_RED.hex; LabelStyle.OK -> "#15928E"; else -> if (l.emphasis) ink else sub }
            """<text x="${n(l.at.x)}" y="${n(l.at.y)}" font-size="${n(size)}" font-weight="${if (l.emphasis) 700 else 500}" fill="$fill"${if (badge) "" else " stroke=\"$halo\" stroke-width=\"${n(3f * k)}\" stroke-linejoin=\"round\" paint-order=\"stroke\""}${if (l.anchorEnd) " text-anchor=\"end\"" else if (l.centered) " text-anchor=\"middle\"" else ""}>${AnatomySvg2027.escape(l.text)}</text>"""
        }
        // Une décimale suffit à l'écran (1 unité ≈ 2 mm) : un tiers de poids en moins.
        return AnatomySvg2027.ops(listOf(ops), listOf(0f to 0f), vb, null, 100, 100, "", text, prefix)
            .replace(""" width="100" height="100"""", "").replace("<title></title>", "")
            .replace(DECIMALS) { it.groupValues[1] }
    }

    private fun union(bs: List<Bounds>, ratio: Float): Bounds {
        val l = bs.minOf { it.left }; val t = bs.minOf { it.top }; val r = bs.maxOf { it.right }; val b = bs.maxOf { it.bottom }
        val w = r - l; val h = b - t
        return if (w / h < ratio) { val nw = h * ratio; Bounds(l - (nw - w) / 2, t, r + (nw - w) / 2, b) } else { val nh = w / ratio; Bounds(l, t - (nh - h) / 2, r, b + (nh - h) / 2) }
    }

    /** Une scène découpée en fond (figure, matériel) et calque (pastilles, alignements), plus ses zones de toucher. */
    private fun frame(g: ExerciseGuide2027, view: GuideView, vb: Bounds, prefix: String, theme: AnatomyTheme): JsonObject {
        val motion = ExerciseMotions.of(g.exerciseId)!!
        val bare = gv.render(g, motion, theme, view.copy(markers = false, alignment = false, fault = null))
        val full = gv.render(g, motion, theme, view)
        val k = vb.width / 1000f
        val baseLabels = bare.scene.labels
        val overlayOps = full.scene.ops.drop(bare.scene.ops.size)
        val overlayLabels = full.scene.labels.drop(baseLabels.size)
        return buildJsonObject {
            put("base", svg(bare.scene.ops, vb, baseLabels, "${prefix}b", k, theme))
            put("overlay", svg(overlayOps, vb, overlayLabels, "${prefix}o", k, theme))
            put("markers", buildJsonArray { full.markers.forEach { m -> add(buildJsonObject { put("n", m.number); put("anchor", m.anchor.name); put("x", m.badge.x); put("y", m.badge.y) }) } })
            put("muscles", buildJsonArray {
                full.touch.filter { it.target is TouchTarget.Muscle }.forEach { z ->
                    add(buildJsonObject {
                        put("id", (z.target as TouchTarget.Muscle).structure)
                        put("pts", z.polygon.filterIndexed { i, _ -> i % 2 == 0 }.joinToString(" ") { "${n(it.x)},${n(it.y)}" })
                    })
                }
            })
        }
    }

    fun data(g: ExerciseGuide2027, theme: AnatomyTheme): JsonObject {
        val motion = ExerciseMotions.of(g.exerciseId)!!
        val explorer = ExerciseExplorer(g, motion, a.taxonomy, a.exercises)
        val tl = explorer.timeline
        val times = (0 until FRAMES).map { it * tl.durationS / FRAMES }
        val execView = { at: Float -> GuideView(at = at, part = GuidePart.EXECUTION, ghostStart = false, trajectory = false, detail = false) }
        val setupView = GuideView(at = if (motion.setupPose() != null) GuideRig.SETUP else 0f, part = GuidePart.SETUP, ghostStart = false, trajectory = false, detail = false)
        val faultErrors = g.errors.filter { it.fault != null }
        val faultAt = { e: com.programmesport.visual.guide.CommonError -> tl.momentOf(e.stages, e.moment)?.let { tl.at(it).rigPhase } ?: 1f }
        // Un cadre commun à toutes les images : rien ne saute pendant la lecture ni au changement de vue.
        val boxes = times.map { gv.render(g, motion, theme, execView(tl.at(it).rigPhase)).scene.viewBox } +
            gv.render(g, motion, theme, setupView).scene.viewBox
        val first = gv.render(g, motion, theme, execView(0f)).scene.viewBox
        val vb = union(boxes, first.width / first.height)
        val ea = a.exercises[g.exerciseId]!!
        return buildJsonObject {
            put("id", g.exerciseId); put("name", g.nameFr); put("summary", g.summaryFr); put("level", g.levelFr)
            put("provenance", g.provenance.noteFr)
            put("setupCue", g.phases.firstOrNull { it.stage == com.programmesport.visual.guide.Stage.SETUP }?.cueFr ?: "")
            put("setupLabel", if (g.setupRigAt < 0f && motion.setupPose() != null) "Installation · barre dans les crochets" else "Installation · posture de départ")
            put("viewBox", "${n(vb.left)} ${n(vb.top)} ${n(vb.width)} ${n(vb.height)}")
            put("duration", tl.durationS)
            put("segments", buildJsonArray {
                tl.segments.forEach { s -> add(buildJsonObject {
                    put("label", s.phase.labelFr); put("cue", s.phase.cueFr); put("stage", s.phase.stage.name)
                    put("start", s.startS); put("seconds", s.seconds); put("breathing", s.breathing?.labelFr ?: ""); put("hint", s.phase.durationHintFr ?: "")
                }) }
            })
            put("tempoNote", g.tempo.noteFr)
            put("frames", buildJsonArray { times.forEachIndexed { i, t -> add(frame(g, execView(tl.at(t).rigPhase), vb, "f$i", theme).let { JsonObject(it + ("t" to JsonPrimitive(t))) }) } })
            put("setup", frame(g, setupView, vb, "su", theme))
            put("groups", buildJsonArray {
                gv.groups(g).forEach { gr -> add(buildJsonObject {
                    put("n", gr.number); put("part", gr.part.name); put("anchor", gr.anchor.name)
                    put("title", gr.anchor.labelFr.replaceFirstChar { it.uppercase() })
                    put("cues", buildJsonArray { gr.cues.forEach { c -> add(buildJsonObject { put("short", c.shortFr); put("detail", c.detailFr); put("why", c.whyFr); put("topic", c.topic.labelFr) }) } })
                    put("errors", buildJsonArray { g.errors.filter { it.region == gr.anchor }.forEach { add(JsonPrimitive(it.id)) } })
                }) }
            })
            put("errors", buildJsonArray {
                g.errors.forEach { e -> add(buildJsonObject {
                    put("id", e.id); put("title", e.titleFr); put("severity", e.severity.name); put("severityFr", e.severity.labelFr)
                    put("see", e.seeFr); put("risk", e.riskFr); put("fix", e.fixFr)
                    if (e in faultErrors) put("fault", frame(g, GuideView(at = faultAt(e), ghostStart = false, markers = false, alignment = false, trajectory = false, muscles = false, fault = e.fault, detail = false), vb, "x${e.id.hashCode().toUInt()}", theme)["base"]!!)
                    e.inset?.takeIf { it in DetailInsets.DRAWN }?.let { put("inset", it.name) }
                }) }
            })
            put("insets", buildJsonArray {
                ((g.setup + g.cues).mapNotNull { it.inset } + g.errors.mapNotNull { it.inset }).distinct().filter { it in DetailInsets.DRAWN }.forEach { kind ->
                    val (ok, bad) = DetailInsets.pair(kind, theme)
                    add(buildJsonObject {
                        put("kind", kind.name); put("title", kind.titleFr)
                        listOf("ok" to ok, "bad" to bad).forEach { (key, p) ->
                            put(key, buildJsonObject { put("caption", p.captionFr); put("desc", p.descriptionFr); put("svg", svg(p.ops, p.viewBox, p.labels, "i${kind.ordinal}$key", 0.85f, theme)) })
                        }
                    })
                }
            })
            put("muscles", buildJsonObject {
                ea.muscles.forEach { (id, role) ->
                    val st = a.taxonomy[id]
                    put(id.value, buildJsonObject {
                        put("name", st.commonFr ?: st.labelFr)
                        put("role", when (role) { MuscleRole.PRIMARY -> "Muscle principal"; MuscleRole.SECONDARY -> "Muscle secondaire"; MuscleRole.STABILIZER -> "Stabilisateur" })
                        put("text", g.muscleRolesFr[id.value] ?: "")
                        put("parts", buildJsonArray { fun walk(s: com.programmesport.anatomy.StructureId) { a.taxonomy.parts(s).forEach { p -> add(JsonPrimitive(p.id.value)); walk(p.id) } }; walk(id) })
                    })
                }
            })
            put("joints", buildJsonArray { g.joints.forEach { j -> add(buildJsonObject { put("label", j.labelFr); put("text", j.attentionFr) }) } })
            put("sensations", buildJsonObject {
                put("expected", JsonArray(g.sensations.expectedFr.map(::JsonPrimitive))); put("mustNotHurt", JsonArray(g.sensations.mustNotHurtFr.map(::JsonPrimitive)))
            })
            put("safety", buildJsonObject {
                put("setup", JsonArray(g.safety.setupFr.map(::JsonPrimitive))); put("alone", JsonArray(g.safety.aloneFr.map(::JsonPrimitive))); put("failure", JsonArray(g.safety.failureFr.map(::JsonPrimitive)))
            })
            put("variants", buildJsonArray { g.variants.forEach { v -> add(buildJsonObject { put("kind", v.kind.labelFr); put("name", v.nameFr); put("why", v.whyFr); put("inCatalog", v.catalogId != null) }) } })
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { "tools/v2/.out/explorer.html" })
        val template = File(args.getOrElse(1) { "tools/v2/visual2027/explorer-template.html" }).readText()
        val t0 = System.nanoTime()
        out.parentFile?.mkdirs()
        // Un fichier par exercice et par thème, chargé à la demande : la page n'attend que ce qu'elle montre.
        var bytes = 0L
        Guides.ALL.forEach { g -> AnatomyTheme.entries.forEach { theme ->
            val f = File(out.parentFile, "explorer-${g.exerciseId}-${theme.name.lowercase()}.json")
            f.writeText(data(g, theme).toString()); bytes += f.length()
        } }
        val index = JsonArray(Guides.ALL.map { g -> buildJsonObject { put("id", g.exerciseId); put("name", g.nameFr) } }).toString()
        out.writeText(template.replace("/*INDEX*/[]", index))
        val sizes = listOf("${Guides.ALL.size * 2} fichiers de données, ${bytes / 1024} Ko au total")
        println("prototype : ${Guides.ALL.size} exercice(s), page ${out.length() / 1024} Ko, ${sizes.joinToString(", ")}, ${(System.nanoTime() - t0) / 1_000_000} ms → $out")
    }
}
