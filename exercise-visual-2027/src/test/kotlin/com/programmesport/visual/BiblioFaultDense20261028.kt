package com.programmesport.visual

import com.programmesport.visual.rig3d.Faults3
import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.rig3d.Motions3D
import org.junit.Assert.assertTrue
import org.junit.Test

/** Densité fautes + nominal — biblio 2026-10-28 (seuils inchangés). */
class BiblioFaultDense20261028 {
    private val ids = listOf("bear_crawl", "hanging_knee", "burpee", "bulgarian_split", "box_jump")

    @Test
    fun nominalAndDrawableFaultsKeepInvariantsDensely() {
        ids.forEach { id ->
            // Admis ou candidats : le burpee et le box jump sont admis, le bear crawl et la
            // suspension au genou sont candidats. La résolution ne change aucun seuil.
            val m = requireNotNull(Motions3D.ofAny(id)) { id }
            for (i in 0..100) {
                val ph = i / 100f
                val f = m.frame(ph)
                val r = Invariants3.check(f.pose, f.contacts, m.mirrored)
                assertTrue("$id nominal @$ph bone=${r.boneErrorMm} contact=${r.contactErrorMm} sym=${r.symmetryErrorMm} ${r.breaches}", r.ok)
            }
            Faults3.of(m).forEach { fault ->
                for (i in 0..20) {
                    val ph = i / 20f
                    val f = m.frame(ph, fault)
                    val r = Invariants3.check(f.pose, f.contacts, m.mirrored)
                    assertTrue(
                        "$id fault ${fault.guideErrorId}/${fault.titleFr} @$ph bone=${r.boneErrorMm} contact=${r.contactErrorMm} sym=${r.symmetryErrorMm} ${r.breaches}",
                        r.ok,
                    )
                }
            }
        }
    }
}
