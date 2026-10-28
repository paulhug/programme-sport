package com.programmesport.visual

import com.programmesport.visual.rig3d.Angles3
import com.programmesport.visual.rig3d.DbStepUp3D
import com.programmesport.visual.rig3d.Farmer3D
import com.programmesport.visual.rig3d.Invariants3
import com.programmesport.visual.rig3d.Side
import org.junit.Test
import kotlin.math.abs

class BiblioDiag20261028 {
    @Test
    fun dump() {
        for (i in 0..20) {
            val ph = i / 20f
            val f = DbStepUp3D.frame(ph)
            val inv = Invariants3.check(f.pose, f.contacts, DbStepUp3D.mirrored)
            println("ph=$ph ok=${inv.ok} bone=${"%.3f".format(inv.boneErrorMm)} contact=${"%.3f".format(inv.contactErrorMm)} sym=${"%.3f".format(inv.symmetryErrorMm)} br=${inv.breaches.size} ankL=${"%.1f".format(Angles3.ankleDorsiflexion(f.pose, Side.LEFT))}")
        }
        for (i in 0..5) {
            val ph = i / 5f
            val f = Farmer3D.frame(ph)
            val inv = Invariants3.check(f.pose, f.contacts, Farmer3D.mirrored)
            println("farmer ph=$ph ok=${inv.ok} bone=${"%.3f".format(inv.boneErrorMm)} contact=${"%.3f".format(inv.contactErrorMm)} sym=${"%.3f".format(inv.symmetryErrorMm)}")
        }
    }
}
