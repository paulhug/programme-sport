package com.programmesport.visual.rig3d

import com.programmesport.visual.*

object Profile2DProbe {
    @JvmStatic
    fun main(args: Array<String>) {
        for (m in ExerciseMotions.ALL) for (k in 0..4) {
            val ph = k / 4f; val p = m.pose(ph)
            val kn = p.knee(Near.NEAR); val h = p.hip; val a = p.ankle(Near.NEAR)
            // Côté du genou par rapport à la ligne hanche–cheville, comparé à l'avant du tronc.
            val line = a - h; val off = kn - h
            val cross = line.x * off.y - line.y * off.x
            val front = p.trunkFront
            val side = (off - line * ((off.x * line.x + off.y * line.y) / (line.x * line.x + line.y * line.y)))
            val anterior = side.x * front.x + side.y * front.y
            println("%s ph=%.2f genou intérieur=%.1f° (flexion %.1f°) déport genou=%.1f u, %s".format(m.exerciseId, ph, p.jointAngle(Joint.KNEE), 180 - p.jointAngle(Joint.KNEE), side.length,
                if (anterior > 0) "vers l'avant du corps" else "vers l'arrière du corps (hyperextension)"))
        }
    }
}
