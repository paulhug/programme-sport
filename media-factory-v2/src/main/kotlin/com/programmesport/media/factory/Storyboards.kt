package com.programmesport.media.factory

import com.programmesport.anatomy.Point
import com.programmesport.media.figure.Pose2D
import com.programmesport.media.figure.PosedFigure
import kotlin.math.hypot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Une étape d'une séquence de Work : posture, consigne, matériel propre à l'étape. */
data class StoryFrame(val pose: Pose2D, val textFr: String, val apparatus: String?)

/**
 * Séquence d'un exercice telle que Work la dessine (`ExerciseSketch.sequence`), lue sans
 * modification depuis l'extraction `tools/v2/media/extract_poses.sh`.
 */
data class Storyboard(
    val exerciseId: String,
    val viewFr: String,
    val backdrop: String,
    val cueFr: String,
    val explicitFrames: Boolean,
    val frames: List<StoryFrame>,
) {
    val figureView: PosedFigure.View get() = if (viewFr.startsWith("Vue de face")) PosedFigure.View.FRONT else PosedFigure.View.PROFILE
    val profile: Boolean get() = viewFr.startsWith("Vue de profil")
    /** Matériel déclaré : `barbell|rack` → {barbell, rack}, plus le matériel propre à chaque étape. */
    val equipment: Set<String> get() = (backdrop.split('|') + frames.mapNotNull { it.apparatus }.flatMap { it.split('|') }).filter { it.isNotBlank() }.toSet()
}

/** Lecture de l'extraction JSON (`source` = commit Work, `exercises` = séquences). */
object WorkStoryboards {
    data class Set(val sourceCommit: String, val boards: Map<String, Storyboard>)

    fun parse(text: String): Set {
        val root = Json.parseToJsonElement(text).jsonObject
        val boards = root.getValue("exercises").jsonObject.mapValues { (id, e) ->
            val o = e.jsonObject
            Storyboard(
                exerciseId = id,
                viewFr = o.getValue("view").jsonPrimitive.content,
                backdrop = o.getValue("backdrop").jsonPrimitive.content,
                cueFr = o.getValue("cue").jsonPrimitive.content,
                explicitFrames = o.getValue("explicitFrames").jsonPrimitive.boolean,
                frames = o.getValue("frames").jsonArray.map { f ->
                    val fo = f.jsonObject
                    StoryFrame(pose(fo.getValue("pose").jsonObject), fo.getValue("text").jsonPrimitive.content,
                        fo["apparatus"]?.takeIf { it != JsonNull }?.jsonPrimitive?.content)
                },
            )
        }
        return Set(root.getValue("source").jsonPrimitive.content, boards)
    }

    private fun pose(o: JsonObject): Pose2D {
        fun pt(k: String) = o.getValue(k).jsonArray.let { Point(it[0].jsonPrimitive.float, it[1].jsonPrimitive.float) }
        return Pose2D(pt("head"), pt("shoulder"), pt("hip"), pt("elbow"), pt("hand"), pt("knee"), pt("foot"),
            pt("otherElbow"), pt("otherHand"), pt("otherKnee"), pt("otherFoot"))
    }
}

/**
 * Contrôle des poses AVANT de produire une illustration. Les seuils ont été calibrés sur les 201
 * séquences réelles de Work (`3d66b68`) : ils séparent la perspective (un membre tourné vers
 * l'observateur paraît plus court) de l'incohérence (un segment qui change de longueur en vue de
 * profil, où le mouvement reste dans le plan du dessin).
 */
object PoseQuality {
    enum class Level(val labelFr: String) {
        CONSISTENT("Proportions constantes"),
        VARIABLE("Proportions variables entre étapes"),
        INCONSISTENT("Poses à reprendre"),
        INSUFFICIENT("Données insuffisantes"),
    }

    data class Issue(val code: String, val messageFr: String, val frame: Int? = null)
    data class Report(val exerciseId: String, val level: Level, val issues: List<Issue>, val worstRatio: Double?, val movementMax: Double)

    /** Segments mesurés : chaque paire = (côté proche, côté éloigné) ; la perspective ne peut que raccourcir. */
    private val BONES = linkedMapOf<String, List<(Pose2D) -> Pair<Point, Point>>>(
        "tronc" to listOf({ p -> p.shoulder to p.hip }),
        "cou" to listOf({ p -> p.head to p.shoulder }),
        "bras" to listOf({ p -> p.shoulder to p.elbow }, { p -> p.shoulder to p.otherElbow }),
        "avant-bras" to listOf({ p -> p.elbow to p.hand }, { p -> p.otherElbow to p.otherHand }),
        "cuisse" to listOf({ p -> p.hip to p.knee }, { p -> p.hip to p.otherKnee }),
        "jambe" to listOf({ p -> p.knee to p.foot }, { p -> p.otherKnee to p.otherFoot }),
    )

    /** Rapport longueur maximale / longueur minimale toléré en vue de profil. */
    const val VARIABLE_RATIO = 1.5
    const val INCONSISTENT_RATIO = 2.0
    /** Écart gauche/droite toléré dans une même posture de profil (p90 des croquis de Work ≈ 1,6). */
    const val SIDE_VARIABLE = 1.8
    /** Proportion d'un segment au tronc, hors de laquelle la figure est aberrante (p1–p99 de Work élargis). */
    val PROPORTION = mapOf("cou" to 0.25..0.8, "bras" to 0.25..1.8, "avant-bras" to 0.2..1.6, "cuisse" to 0.35..1.9, "jambe" to 0.3..1.9)
    /** Déplacement maximal d'une articulation (repère 0–1) en dessous duquel le mouvement est invisible. */
    const val VISIBLE_MOVE = 0.03

    private fun len(a: Point, b: Point) = hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())

    fun assess(board: Storyboard?, exerciseId: String): Report {
        if (board == null || board.frames.size < 2)
            return Report(exerciseId, Level.INSUFFICIENT, listOf(Issue("NO_POSES", "Aucune séquence d'au moins deux postures")), null, 0.0)
        val issues = mutableListOf<Issue>()
        board.frames.forEachIndexed { i, f ->
            if (f.pose.all().any { it.x !in -0.05f..1.05f || it.y !in -0.05f..1.05f }) issues += Issue("OUT_OF_FRAME", "Posture hors du cadre", i)
            if (len(f.pose.shoulder, f.pose.hip) < 0.05) issues += Issue("NO_TORSO", "Tronc trop court pour dessiner un volume", i)
        }
        // Longueur de référence de chaque segment : le plus long observé (la perspective raccourcit, n'allonge pas).
        val perFrame = BONES.mapValues { (_, sides) -> board.frames.map { f -> sides.maxOf { s -> s(f.pose).let { (a, b) -> len(a, b) } } } }
        val canon = perFrame.mapValues { it.value.max() }
        val torso = canon.getValue("tronc").coerceAtLeast(1e-6)
        PROPORTION.forEach { (bone, range) ->
            val r = canon.getValue(bone) / torso
            if (r !in range) issues += Issue("PROPORTION", "$bone : ${"%.2f".format(r)} × le tronc, hors de ${range.start}–${range.endInclusive}")
        }
        var worst: Double? = null
        if (board.profile) {
            perFrame.forEach { (bone, lengths) ->
                val ratio = lengths.max() / lengths.min().coerceAtLeast(1e-6)
                if (worst == null || ratio > worst!!) worst = ratio
                if (ratio > VARIABLE_RATIO) {
                    val short = lengths.indexOf(lengths.min())
                    issues += Issue(if (ratio > INCONSISTENT_RATIO) "LENGTH_INCONSISTENT" else "LENGTH_VARIABLE",
                        "$bone : longueur × ${"%.2f".format(ratio)} entre étapes en vue de profil (étape ${short + 1} la plus courte)", short)
                }
            }
        }
        if (board.profile) {
            // Dans une même posture de profil, les deux membres se meuvent dans le plan du dessin :
            // un côté deux fois plus court que l'autre est une incohérence du croquis (bird_dog).
            board.frames.forEachIndexed { i, f ->
                BONES.filterValues { it.size == 2 }.forEach { (bone, sides) ->
                    val (l1, l2) = sides.map { s -> s(f.pose).let { (a, b) -> len(a, b) } }
                    if (minOf(l1, l2) > 1e-6) {
                        val r = maxOf(l1, l2) / minOf(l1, l2)
                        if (r > SIDE_VARIABLE) issues += Issue(if (r > INCONSISTENT_RATIO) "SIDE_INCONSISTENT" else "LENGTH_VARIABLE",
                            "$bone : un côté ${"%.2f".format(r)} fois plus long que l'autre à l'étape ${i + 1}, en vue de profil", i)
                    }
                }
            }
        }
        val a = board.frames[0].pose.all(); val b = board.frames[1].pose.all()
        val move = a.indices.maxOf { len(a[it], b[it]) }
        if (move < VISIBLE_MOVE) issues += Issue("STATIC", "Départ et arrivée quasi identiques : maintien, ou mouvement non représenté")
        val level = when {
            issues.any { it.code in setOf("OUT_OF_FRAME", "NO_TORSO") } -> Level.INSUFFICIENT
            issues.any { it.code in setOf("LENGTH_INCONSISTENT", "SIDE_INCONSISTENT", "PROPORTION") } -> Level.INCONSISTENT
            issues.any { it.code == "LENGTH_VARIABLE" } -> Level.VARIABLE
            else -> Level.CONSISTENT
        }
        return Report(exerciseId, level, issues, worst, move)
    }
}
