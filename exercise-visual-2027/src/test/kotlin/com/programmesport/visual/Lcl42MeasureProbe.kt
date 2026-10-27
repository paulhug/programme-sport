package com.programmesport.visual

import com.programmesport.visual.guide.Anchor
import com.programmesport.visual.guide.CheckKind
import com.programmesport.visual.guide.GuideRig
import com.programmesport.visual.guide.RigCheck
import kotlin.math.abs
import kotlin.math.atan2

/** Sonde : imprime les mesures utiles pour caler les checks L-CL-42. */
object Lcl42MeasureProbe {
    @JvmStatic fun main(args: Array<String>) {
        fun dump(m: ExerciseMotion) {
            println("=== ${m.exerciseId} ===")
            for (at in listOf(0f, 0.5f, 1f)) {
                val p = m.pose(at)
                val trunk = Math.toDegrees(atan2(abs(p.shoulder.x - p.hip.x).toDouble(), abs(p.shoulder.y - p.hip.y).toDouble()))
                val elbow = p.jointAngle(Joint.ELBOW, Near.NEAR)
                val knee = p.jointAngle(Joint.KNEE, Near.NEAR)
                val kneeFar = p.jointAngle(Joint.KNEE, Near.FAR)
                println("  at=$at trunk≈${"%.1f".format(trunk)}° elbow=$elbow kneeN=$knee kneeF=$kneeFar hip=${p.hip} ankleN=${p.ankle(Near.NEAR)} ankleF=${p.ankle(Near.FAR)} wrist=${p.wrist(Near.NEAR)}")
                fun meas(kind: CheckKind, a: Anchor, b: Anchor?, c: Anchor? = null) {
                    val check = RigCheck(kind, at, a, b, c, -1e9f, 1e9f)
                    val v = GuideRig.measure(m, check)
                    println("    $kind $a ${b ?: ""} ${c ?: ""} = ${v?.value}")
                }
                meas(CheckKind.SEGMENT_FROM_VERTICAL, Anchor.PELVIS, Anchor.SHOULDER)
                meas(CheckKind.HEIGHT_ABOVE, Anchor.KNEE, Anchor.FLOOR)
                meas(CheckKind.HEIGHT_ABOVE, Anchor.HEEL, Anchor.FLOOR)
                meas(CheckKind.COLLINEAR, Anchor.SHOULDER, Anchor.ELBOW, Anchor.WRIST)
                meas(CheckKind.COLLINEAR, Anchor.SHOULDER, Anchor.PELVIS, Anchor.ANKLE)
                if (m.landmark(Anchor.BAR, p, at) != null) {
                    meas(CheckKind.HEIGHT_ABOVE, Anchor.SHOULDER, Anchor.BAR)
                    meas(CheckKind.COLLINEAR, Anchor.SHOULDER, Anchor.ELBOW, Anchor.WRIST)
                }
                if (m.landmark(Anchor.BENCH, p, at) != null) {
                    meas(CheckKind.HEIGHT_ABOVE, Anchor.ANKLE, Anchor.BENCH)
                    meas(CheckKind.HORIZONTAL_OFFSET, Anchor.FOOT, Anchor.BENCH)
                    meas(CheckKind.HEIGHT_ABOVE, Anchor.KNEE, Anchor.BENCH)
                }
            }
            fun faultDelta(kind: com.programmesport.visual.guide.FaultKind, at: Float) {
                val wrong = m.faultPose(kind, at) ?: return
                val right = m.pose(at)
                val moved = listOf(
                    wrong.hip - right.hip, wrong.headPivot - right.headPivot,
                    wrong.wrist(Near.NEAR) - right.wrist(Near.NEAR),
                    wrong.ankle(Near.NEAR) - right.ankle(Near.NEAR),
                    wrong.shoulder - right.shoulder,
                ).maxOf { it.length }
                println("  faultPose $kind @$at maxDelta=$moved")
            }
            for (k in com.programmesport.visual.guide.FaultKind.entries) {
                faultDelta(k, 0f); faultDelta(k, 1f)
            }
        }
        
        fun check(m: ExerciseMotion, label: String, kind: CheckKind, at: Float, a: Anchor, b: Anchor?, c: Anchor? = null, min: Float, max: Float) {
            val v = GuideRig.measure(m, RigCheck(kind, at, a, b, c, min, max))
            println("AUDIT $label ${v?.value} ok=${v?.ok} (want $min..$max)")
        }
        check(DeadHang, "dh-arm", CheckKind.COLLINEAR, 0f, Anchor.SHOULDER, Anchor.ELBOW, Anchor.WRIST, 0f, 25f)
        check(DeadHang, "dh-arm2", CheckKind.COLLINEAR, 0.5f, Anchor.SHOULDER, Anchor.ELBOW, Anchor.WRIST, 0f, 25f)
        check(DeadHang, "dh-trunk", CheckKind.SEGMENT_FROM_VERTICAL, 0f, Anchor.PELVIS, Anchor.SHOULDER, null, 0f, 8f)
        check(DeadHang, "dh-feet", CheckKind.HEIGHT_ABOVE, 0f, Anchor.HEEL, Anchor.FLOOR, null, 80f, 500f)
        check(DeadHang, "dh-align", CheckKind.COLLINEAR, 0f, Anchor.SHOULDER, Anchor.PELVIS, Anchor.ANKLE, 0f, 120f)
        check(Farmer, "fa-trunk0", CheckKind.SEGMENT_FROM_VERTICAL, 0f, Anchor.PELVIS, Anchor.SHOULDER, null, 0f, 8f)
        check(Farmer, "fa-trunk5", CheckKind.SEGMENT_FROM_VERTICAL, 0.5f, Anchor.PELVIS, Anchor.SHOULDER, null, 0f, 8f)
        check(Farmer, "fa-arm", CheckKind.COLLINEAR, 0f, Anchor.SHOULDER, Anchor.ELBOW, Anchor.WRIST, 0f, 25f)
        check(Farmer, "fa-heel", CheckKind.HEIGHT_ABOVE, 1f, Anchor.HEEL, Anchor.FLOOR, null, -5f, 15f)
        check(BulgarianSplit, "bg-foot", CheckKind.HORIZONTAL_OFFSET, 0f, Anchor.FOOT, Anchor.BENCH, null, 700f, 1400f)
        check(BulgarianSplit, "bg-trunk", CheckKind.SEGMENT_FROM_VERTICAL, 1f, Anchor.PELVIS, Anchor.SHOULDER, null, 8f, 28f)
        check(BulgarianSplit, "bg-heel", CheckKind.HEIGHT_ABOVE, 1f, Anchor.HEEL, Anchor.FLOOR, null, -5f, 15f)
        check(DbStepUp, "st-ankle", CheckKind.HEIGHT_ABOVE, 0f, Anchor.ANKLE, Anchor.BENCH, null, 80f, 160f)
        check(DbStepUp, "st-trunk0", CheckKind.SEGMENT_FROM_VERTICAL, 0f, Anchor.PELVIS, Anchor.SHOULDER, null, 0f, 12f)
        check(DbStepUp, "st-lock", CheckKind.COLLINEAR, 1f, Anchor.PELVIS, Anchor.KNEE, Anchor.ANKLE, 0f, 40f)
        check(DbStepUp, "st-trunk1", CheckKind.SEGMENT_FROM_VERTICAL, 1f, Anchor.PELVIS, Anchor.SHOULDER, null, 0f, 12f)
        dump(DeadHang); dump(Farmer); dump(BulgarianSplit); dump(DbStepUp)

        // 3D invariants sample
        for (m3 in listOf(
            com.programmesport.visual.rig3d.DeadHang3D,
            com.programmesport.visual.rig3d.Farmer3D,
            com.programmesport.visual.rig3d.BulgarianSplit3D,
            com.programmesport.visual.rig3d.DbStepUp3D,
        )) {
            for (ph in listOf(0f, 0.5f, 1f)) {
                val f = m3.frame(ph)
                val r = com.programmesport.visual.rig3d.Invariants3.check(f.pose, f.contacts, m3.mirrored)
                println("INV3 ${m3.exerciseId} $ph bone=${r.boneErrorMm} contact=${r.contactErrorMm} sym=${r.symmetryErrorMm} breaches=${r.breaches}")
            }
        }

        for (id in listOf("dead_hang", "farmer", "bulgarian_split", "db_step_up")) {
            val text = javaClass.getResourceAsStream("/guides/$id.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
            val g = com.programmesport.visual.guide.ExerciseGuide2027.parse(text)
            val m = ExerciseMotions.ofCandidate(id) ?: when (id) {
                "dead_hang" -> DeadHang; "farmer" -> Farmer
                "bulgarian_split" -> BulgarianSplit; else -> DbStepUp
            }
            val audit = GuideRig.audit(g, m)
            println("GUIDE $id audit=${audit.size}")
            audit.forEach { (cue, v) -> println("  ${cue.id} ok=${v?.ok} v=${v?.value}") }
        }
    }
}
