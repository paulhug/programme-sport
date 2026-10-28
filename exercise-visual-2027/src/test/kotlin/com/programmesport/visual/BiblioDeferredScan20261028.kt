package com.programmesport.visual

import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.rig3d.Motions3D
import org.junit.Test

/** Scan invariants différés — diagnostic, pas seuil. SYNTHESIS_UNREVIEWED. */
class BiblioDeferredScan20261028 {
    private val ids = listOf(
        "dead_hang", "sled_push", "sled_pull",
        "strict_press", "goblet_squat", "hip_thrust",
        "reverse_lunge", "front_plank", "dips",
        "bear_crawl", "hanging_knee", "burpee", "bulgarian_split", "box_jump",
    )

    @Test
    fun scan() {
        for (id in ids) {
            val m = Motions3D.ofCandidate(id) ?: Motions3D.of(id)
            if (m == null) { println("$id ABSENT"); continue }
            var bad = 0; var first: String? = null
            for (i in 0..20) {
                val ph = i / 20f
                val f = m.frame(ph)
                val inv = Invariants3.check(f.pose, f.contacts, m.mirrored)
                if (!inv.ok) {
                    bad++
                    if (first == null) first = "ph=$ph bone=${inv.boneErrorMm} contact=${inv.contactErrorMm} sym=${inv.symmetryErrorMm} br=${inv.breaches}"
                }
            }
            println("$id bad=$bad/21 first=$first")
        }
    }
}
