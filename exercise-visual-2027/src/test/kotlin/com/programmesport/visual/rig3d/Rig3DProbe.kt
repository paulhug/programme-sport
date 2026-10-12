package com.programmesport.visual.rig3d

import com.programmesport.visual.Near
import com.programmesport.visual.UNIT_MM

/** Sonde de développement : chiffres du gréement 3D, phase par phase (aucune assertion). */
object Rig3DProbe {
    @JvmStatic
    fun main(args: Array<String>) {
        for (m in Motions3D.ALL) {
            println("== ${m.exerciseId} ==")
            m.settings.forEach { println("  ${it.labelFr} : ${it.valueFr}") }
            for (k in 0..4) {
                val ph = k / 4f
                val f = m.frame(ph)
                val p = f.pose
                val r = Invariants3.check(p, f.contacts)
                val p2 = m.motion.pose(ph)
                fun d(a: Vec3, b: com.programmesport.visual.Vec) = (a.xy() - b).length * UNIT_MM
                val s = Side.RIGHT
                println("  ph=%.2f os=%.2fmm contact=%.2fmm sym=%.2fmm breaches=%s shift=%.1fmm".format(ph, r.boneErrorMm, r.contactErrorMm, r.symmetryErrorMm,
                    r.breaches.map { "${it.joint}:${it.range.labelFr}=${"%.0f".format(it.value)}" }, m.shiftMm(ph)))
                println("     knee=%.0f elbow=%.0f hipF=%.0f hipAb=%.0f ankle=%.0f shBehind=%.0f elev=%.0f flare=%s track=%s".format(
                    Angles3.knee(p, s), Angles3.elbow(p, s), Angles3.hipFlexion(p, s), Angles3.hipAbduction(p, s), Angles3.ankleDorsiflexion(p, s),
                    Angles3.shoulderBehind(p, s), Angles3.shoulderElevation(p, s), Angles3.elbowFlare(p, s)?.let { "%.0f".format(it) }, Angles3.kneeTracking(p, s)?.let { "%.1f".format(it) }))
                println("     profil Δ : genou %.1f mm, cheville %.1f, coude %.1f (2D scale %.2f), poignet %.1f, épaule %.1f, hanche %.1f".format(
                    d(p.leg(s).knee, p2.knee(Near.NEAR)), d(p.leg(s).ankle, p2.ankle(Near.NEAR)), d(p.arm(s).elbow, p2.elbow(Near.NEAR)), p2.upperArmScale.getValue(Near.NEAR),
                    d(p.arm(s).wrist, p2.wrist(Near.NEAR)), d(p.arm(s).shoulder, p2.shoulder), d(p.leg(s).hip, p2.hip)))
                val fa = p.arm(s); val view = Vec3.Z
                println("     avant-bras / verticale : profil %.0f°, face %.0f°".format(Angles3.fromVertical(fa.elbow, fa.wrist, Vec3.Z), Angles3.fromVertical(fa.elbow, fa.wrist, Vec3.X)))
            }
            m.faults.forEach { fl ->
                val f = m.frame(1f, fl); val r = Invariants3.check(f.pose, f.contacts)
                println("  faute ${fl.name} : ok=${r.ok} breaches=${r.breaches.map { it.joint + "=" + "%.0f".format(it.value) }} flare=${Angles3.elbowFlare(f.pose, Side.RIGHT)} track=${Angles3.kneeTracking(f.pose, Side.RIGHT)} contact=${r.contactErrorMm}")
            }
        }
    }
}
