package com.programmesport.visual

import com.programmesport.visual.rig3d.*
import org.junit.Test
import java.io.File

class Lcl43Diag {
    @Test fun dumpInvariants() {
        if (System.getenv("LCL43_DIAG") != "1") return
        val out = File("/tmp/lcl43-diag.txt")
        val sb = StringBuilder()
        fun log(s: String) { sb.appendLine(s); println(s) }
        log("BENCH_TOP=${Equipment2027.BENCH_TOP} benchTopY=${BulgarianSplit.benchTop} boxTop=${DbStepUp.boxTop}")
        for (m3 in listOf(BulgarianSplit3D, DbStepUp3D, Farmer3D, ReverseLunge3D)) {
            for (ph in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
                val f = m3.frame(ph)
                val r = Invariants3.check(f.pose, f.contacts, m3.mirrored)
                log("PELVIS_Y ${m3.exerciseId} ph=$ph y=${f.pose.pelvis.y}")
                log("--- ${m3.exerciseId} ph=$ph bone=${r.boneErrorMm} contact=${r.contactErrorMm} sym=${r.symmetryErrorMm} ok=${r.ok} breaches=${r.breaches}")
                for (s in Side.entries) {
                    val l = f.pose.leg(s)
                    log("  $s knee=${Angles3.knee(f.pose,s)} hip=${Angles3.hipFlexion(f.pose,s)} ankle=${Angles3.ankleDorsiflexion(f.pose,s)} heelY=${l.heel.y} ballY=${l.ball.y} ankleY=${l.ankle.y}")
                }
                f.contacts.filter { it.errorMm > 0.5f }.forEach { c ->
                    log("  BAD ${c.labelFr} err=${c.errorMm} bodyY=${c.body.y} tgtY=${c.target.y}")
                }
            }
        }
        // Guide audits
        for (id in listOf("dead_hang","farmer","bulgarian_split","db_step_up")) {
            val text = javaClass.getResourceAsStream("/guides/$id.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
            val g = com.programmesport.visual.guide.ExerciseGuide2027.parse(text)
            val m = ExerciseMotions.ofCandidate(id)!!
            val audit = com.programmesport.visual.guide.GuideRig.audit(g, m)
            log("GUIDE $id audit=${audit.size}")
            audit.forEach { (cue, v) -> log("  ${cue.id} ok=${v?.ok} v=${v?.value}") }
        }
        
        // Farmer walk semantics
        run {
            val m = Farmer3D
            for (ph in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
                val f = m.frame(ph)
                val r = f.pose.leg(Side.RIGHT); val l = f.pose.leg(Side.LEFT)
                log("FARMER_WALK ph=$ph pelvisX=${f.pose.pelvis.x} R.ankleX=${r.ankle.x} L.ankleX=${l.ankle.x} gap=${r.ankle.x-l.ankle.x} contacts=${f.contacts.map{it.labelFr}}")
            }
        }

        out.writeText(sb.toString())
    }
}
