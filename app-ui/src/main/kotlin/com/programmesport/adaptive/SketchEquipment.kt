package com.programmesport.adaptive

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

/** Apparatus in the same normalized coordinate system as the athlete, with moving handles. */
internal fun DrawScope.drawSketchEquipment(
    tokens: Set<String>,
    b: SketchPose,
    side: Float,
    origin: Offset,
    phase: Int,
    foreground: Boolean,
    night: Boolean = false,
) {
    val steel = if (night) Color(0xFFAABAB6) else Color(0xFF83938E)
    val dark = if (night) Color(0xFFABB2CE) else Color(0xFF4D5168)
    val pale = if (night) Color(0xFF53676B) else Color(0xFFD4E1D9)
    val cable = if (night) Color(0xFFF3BD99) else Color(0xFFB27C59)
    fun at(v: Offset) = origin + v * side
    fun line(a: Offset, z: Offset, color: Color = steel, w: Float = .012f) =
        drawLine(color, at(a), at(z), side * w, StrokeCap.Round)
    fun circle(c: Offset, r: Float, color: Color = steel, outline: Boolean = false) {
        if (outline) drawCircle(color, side * r, at(c), style = Stroke(side * .009f))
        else drawCircle(color, side * r, at(c))
    }
    fun rect(x: Float, y: Float, w: Float, h: Float, color: Color = steel) {
        drawRoundRect(Brush.linearGradient(listOf(color.copy(alpha = .75f), color), at(Offset(x,y)), at(Offset(x+w,y+h))),
            at(Offset(x, y)), Size(side * w, side * h), CornerRadius(side * .012f))
    }
    fun bench(a: Offset, z: Offset) {
        line(a, z, dark, .045f)
        line(a + Offset(.04f, 0f), Offset(a.x + .04f, .91f))
        line(z - Offset(.04f, 0f), Offset(z.x - .04f, .91f))
    }
    fun tower(x: Float) {
        line(Offset(x, .06f), Offset(x, .91f), steel, .026f)
        rect(x - .025f, .67f, .05f, .2f, pale)
        repeat(5) {
            line(
                Offset(x - .025f, .69f + it * .03f),
                Offset(x + .025f, .69f + it * .03f),
                steel,
                .004f,
            )
        }
    }
    fun pulley(c: Offset, to: Offset) {
        circle(c, .025f, pale)
        circle(c, .025f, steel, true)
        line(c, to, cable, .006f)
        circle(to, .013f, dark, true)
    }
    fun db(hand: Offset) {
        line(hand - Offset(.037f, 0f), hand + Offset(.037f, 0f), steel, .014f)
        for (x in listOf(-.04f,.04f)) {
            rect(hand.x+x-.014f,hand.y-.034f,.028f,.068f,dark)
            line(hand+Offset(x-.006f,-.025f),hand+Offset(x-.006f,.025f),pale,.004f)
        }
    }
    fun bar(center: Offset, ez: Boolean = false) {
        if (ez) {
            line(center + Offset(-.16f, 0f), center + Offset(-.05f, -.017f), dark)
            line(center + Offset(-.05f, -.017f), center + Offset(.05f, .017f), dark)
            line(center + Offset(.05f, .017f), center + Offset(.16f, 0f), dark)
        } else line(center + Offset(-.16f, 0f), center + Offset(.16f, 0f), dark)
        for (x in listOf(-.135f, .135f)) {
            line(center + Offset(x, -.055f), center + Offset(x, .055f), dark, .025f)
            line(
                center + Offset(x - .019f, -.037f),
                center + Offset(x - .019f, .037f),
                steel,
                .015f,
            )
        }
    }
    if (foreground) {
        if (tokens.any { it in setOf("barbell", "bench", "ez") })
            bar((b.hand + b.otherHand) / 2f, "ez" in tokens)
        if ("db" in tokens || "farmer" in tokens) {
            db(b.otherHand)
            db(b.hand)
        }
        if ("single_db" in tokens) db(b.hand)
        if ("goblet" in tokens || "kettlebell" in tokens || "kettlebell_single" in tokens) {
            val center = if ("goblet" in tokens) (b.hand + b.otherHand) / 2f else b.hand
            circle(center + Offset(0f, .018f), .025f, dark, true)
            circle(center + Offset(0f, .058f), .045f, dark)
        }
        if ("ball" in tokens) {
            circle((b.hand + b.otherHand) / 2f, .055f, Color(0xFFCF903B))
            circle((b.hand + b.otherHand) / 2f, .055f, dark, true)
        }
        if ("ballflight" in tokens) {
            circle(p(84, 18), .055f, Color(0xFFCF903B))
            line(p(72, 19), p(77, 18), cable, .006f)
        }
        if ("ballground" in tokens) circle(p(80, 85), .055f, Color(0xFFCF903B))
        if ("trapbar" in tokens) {
            val c = (b.hand + b.otherHand) / 2f
            val points =
                listOf(
                    c + Offset(-.18f, 0f),
                    c + Offset(-.10f, -.04f),
                    c + Offset(.10f, -.04f),
                    c + Offset(.18f, 0f),
                    c + Offset(.10f, .05f),
                    c + Offset(-.10f, .05f),
                    c + Offset(-.18f, 0f),
                )
            points.zipWithNext().forEach { line(it.first, it.second, dark) }
            for (x in listOf(-.20f, .20f)) line(
                c + Offset(x, -.05f),
                c + Offset(x, .05f),
                dark,
                .035f,
            )
        }
        if ("zercher" in tokens) bar((b.elbow + b.otherElbow) / 2f)
        if ("hipbar" in tokens) bar(b.hip + Offset(0f, -.012f))
        if ("landmine" in tokens) {
            line(p(92, 91), b.hand, dark, .017f)
            val v = (b.hand - p(92, 91))
            val n = Offset(-v.y, v.x) / v.getDistance()
            line(b.hand + n * .05f, b.hand - n * .05f, dark, .035f)
            circle(p(92, 91), .02f)
        }
        if ("rings" in tokens) {
            circle(b.hand, .035f, dark, true)
            circle(b.otherHand, .035f, dark, true)
        }
        if ("neutralbar" in tokens) {
            line(b.hand + Offset(-.035f, 0f), b.hand + Offset(.035f, 0f), dark, .016f)
            line(b.otherHand + Offset(-.035f, 0f), b.otherHand + Offset(.035f, 0f), dark, .016f)
        }
        if ("supination" in tokens) {
            circle(b.hand + Offset(.014f, .003f), .009f, Color(0xFFF3CFAD))
            circle(b.otherHand + Offset(-.014f, .003f), .009f, Color(0xFFF3CFAD))
        }
        if ("pronation" in tokens) {
            line(b.hand + Offset(-.018f, -.018f), b.hand + Offset(.018f, -.018f), dark, .009f)
        }
        if (tokens.any { it in setOf("legext", "legcurl", "lyingcurl") }) {
            val pad = b.foot + (b.knee - b.foot) * .17f
            line(pad - Offset(.04f, .005f), pad + Offset(.04f, .005f), dark, .047f)
            line(b.knee, pad, steel, .009f)
            circle(b.knee, .03f, steel, true)
            if ("legcurl" in tokens)
                line(b.knee + Offset(-.09f, -.025f), b.knee + Offset(.03f, -.025f), dark, .035f)
        }
        if ("seatedcalf" in tokens) {
            line(b.knee + Offset(-.09f, -.025f), b.knee + Offset(.03f, -.025f), dark, .04f)
            line(b.foot, p(71, 91), dark, .018f)
        }
        if ("abduction" in tokens || "adduction" in tokens) {
            val d = if ("abduction" in tokens) -.035f else .035f
            line(b.knee + Offset(d, -.035f), b.knee + Offset(d, .035f), dark, .024f)
            line(b.otherKnee + Offset(-d, -.035f), b.otherKnee + Offset(-d, .035f), dark, .024f)
        }
        return
    }
    if ("lyingbench" in tokens) bench(p(17, 70), p(59, 70))
    if ("topbench" in tokens) rect(.37f, .12f, .26f, .63f, pale)
    if ("inclined" in tokens) {
        bench(p(17, 39), p(50, 72))
        line(p(50, 72), p(59, 72), dark, .04f)
    }
    if ("chestbench" in tokens) bench(p(28, 59), p(65, 43))
    if ("rowbench" in tokens) bench(p(64, 71), p(87, 71))
    if ("hipbench" in tokens) bench(p(13, 59), p(34, 59))
    if ("rearbench" in tokens) bench(p(5, 66), p(29, 66))
    if ("sitstand" in tokens) bench(p(23, 68), p(52, 68))
    if ("boxsquat" in tokens) bench(p(19, 72), p(45, 72))
    if ("seat" in tokens) {
        bench(p(32, 68), p(61, 68))
        line(p(31, 68), p(30, 33), dark, .03f)
    }
    if ("frontseat" in tokens) {
        rect(.33f, .25f, .34f, .43f, pale)
        bench(p(30, 68), p(70, 68))
    }
    if ("preacher" in tokens) {
        line(p(44, 47), p(68, 70), dark, .04f)
        line(p(54, 58), p(54, 91))
    }
    if ("wristbench" in tokens) bench(p(49, 69), p(74, 69))
    if ("legpress" in tokens) {
        bench(p(14, 57), p(39, 85))
        line(p(40, 88), p(94, 19), pale, .028f)
        line(b.foot + Offset(-.085f, -.065f), b.foot + Offset(.12f, .065f), dark, .035f)
    }
    if ("hack" in tokens) {
        line(p(20, 90), p(51, 8), pale, .04f)
        line(b.shoulder + Offset(-.04f, 0f), b.hip + Offset(-.04f, 0f), dark, .07f)
        line(p(27, 92), p(85, 86), dark, .02f)
    }
    if ("rack" in tokens || "smith" in tokens) {
        for (x in listOf(19, 82)) {
            tower(x / 100f)
            repeat(7) { circle(p(x, 21 + it * 9), .004f, Color.White) }
        }
        line(p(19, 7), p(82, 7), steel, .02f)
    }
    if ("lat" in tokens) {
        tower(.88f)
        line(p(41, 4), p(88, 4))
        pulley(p(42, 6), (b.hand + b.otherHand) / 2f)
        bar((b.hand + b.otherHand) / 2f)
        line(p(48, 64), p(65, 64), dark, .028f)
    }
    if ("cablehigh" in tokens || "skierg" in tokens) {
        tower(.92f)
        pulley(p(92, 8), b.hand)
        if ("skierg" in tokens) pulley(p(86, 8), b.otherHand)
    }
    if ("cablelow" in tokens) {
        tower(.08f)
        pulley(p(8, 84), b.hand)
    }
    if ("cablelowright" in tokens) {
        tower(.92f)
        pulley(p(92, 84), b.hand)
    }
    if ("cableleft" in tokens) {
        tower(.06f)
        pulley(p(6, 9), b.hand)
    }
    if ("anklecable" in tokens) {
        tower(.91f)
        pulley(p(91, 84), b.otherFoot)
        line(p(82, 42), p(92, 42))
        circle(b.otherFoot, .02f, dark, true)
    }
    if ("facecable" in tokens) {
        circle(p(50, 4), .027f, steel, true)
        line(p(50, 4), b.hand, cable, .006f)
        line(p(50, 4), b.otherHand, cable, .006f)
    }
    if ("dualcable" in tokens) {
        tower(.025f)
        tower(.975f)
        pulley(p(3, 32), b.hand)
        pulley(p(97, 32), b.otherHand)
    }
    if ("chestmachine" in tokens) {
        tower(.14f)
        line(p(17, 32), b.hand, pale, .02f)
        line(p(17, 37), b.otherHand, pale, .02f)
        line(b.hand + Offset(0f, -.025f), b.hand + Offset(0f, .025f), dark, .025f)
    }
    if ("pecdeck" in tokens || "shouldermachine" in tokens) {
        for ((anchor, hand) in listOf(p(16, 17) to b.hand, p(84, 17) to b.otherHand)) {
            line(anchor, hand, steel, .02f)
            circle(anchor, .025f, pale)
            line(hand - Offset(0f, .025f), hand + Offset(0f, .025f), dark, .025f)
        }
    }
    if ("seatedcalf" in tokens) {
        rect(.60f, .90f, .16f, .02f, dark)
        line(p(57, 67), b.knee, pale, .016f)
    }
    if ("legext" in tokens || "legcurl" in tokens || "lyingcurl" in tokens) tower(.10f)
    if ("highbar" in tokens) line(p(18, 7), p(65, 7), dark, .023f)
    if ("lowbar" in tokens) {
        line(p(37, 32), p(85, 32), dark, .023f)
        line(p(84, 32), p(84, 91))
    }
    if ("musclebar" in tokens) {
        line(p(16, 33), p(84, 33), dark, .023f)
        line(p(17, 33), p(17, 4))
        line(p(83, 33), p(83, 4))
    }
    if ("neutralbar" in tokens) {
        line(p(18, 5), p(82, 5), dark, .02f)
        line(p(22, 5), p(22, 10))
        line(p(78, 5), p(78, 10))
    }
    if ("rings" in tokens) {
        line(Offset(b.hand.x, .025f), b.hand, pale, .012f)
        line(Offset(b.otherHand.x, .025f), b.otherHand, pale, .012f)
    }
    if ("dipbars" in tokens) {
        bench(p(18, 59), p(37, 59))
        bench(p(63, 59), p(82, 59))
    }
    if ("parallettes" in tokens) {
        bench(p(23, 72), p(37, 72))
        bench(p(51, 72), p(64, 72))
    }
    if ("handwall" in tokens) {
        line(p(14, 3), p(14, 91), pale, .025f)
    }
    if ("rightwall" in tokens) line(p(61, 3), p(61, 91), pale, .025f)
    if ("headpad" in tokens) rect(.42f, .89f, .13f, .025f, pale)
    if ("climbrope" in tokens) {
        line(p(51, 2), p(51, 94), Color(0xFFB09266), .018f)
        repeat(12) { line(p(49, 7 + it * 7), p(53, 9 + it * 7), dark, .004f) }
    }
    if ("bike" in tokens || "airbike" in tokens) {
        val crank = p(54, 78)
        circle(p(75, 79), .12f, pale)
        circle(p(75, 79), .12f, steel, true)
        line(p(20, 92), p(83, 92), dark, .025f)
        line(p(31, 59), crank, steel, .025f)
        line(crank, p(70, 43), steel, .025f)
        line(p(24, 59), p(39, 59), dark, .03f)
        line(p(70, 43), p(79, 42), dark, .023f)
        line(crank, b.foot, dark)
        line(crank, b.otherFoot, steel)
        circle(crank, .035f, steel, true)
        for (f in listOf(b.foot, b.otherFoot)) line(
            f - Offset(.025f, 0f),
            f + Offset(.035f, 0f),
            dark,
            .02f,
        )
        if ("airbike" in tokens) {
            line(p(75, 79), b.hand)
            line(p(72, 79), b.otherHand)
        }
    }
    if ("rower" in tokens) {
        line(p(3, 73), p(71, 80), steel, .025f)
        line(b.hip + Offset(-.025f, .025f), b.hip + Offset(.05f, .025f), dark, .035f)
        circle(p(87, 72), .1f, pale)
        line(p(64, 78), p(71, 84), dark, .03f)
        line(p(86, 64), b.hand, cable, .006f)
        line(b.hand + Offset(0f, -.025f), b.hand + Offset(0f, .025f), dark, .02f)
    }
    if ("sled" in tokens) {
        line(p(77, 91), p(96, 91), dark, .035f)
        line(p(90, 91), p(90, 46), steel, .025f)
        rect(.81f, .85f, .12f, .035f, dark)
    }
    if ("sledrope" in tokens) {
        rect(.86f, .80f, .10f, .075f, steel)
        line(p(83, 89), p(98, 89), dark, .025f)
        line(p(89, 82), b.hand, cable)
        line(b.hand, b.otherHand, cable)
        line(b.otherHand, p(72, 91), cable, .008f)
    }
    if ("battlerope" in tokens) {
        for ((i, h) in listOf(b.hand, b.otherHand).withIndex()) {
            val path = Path()
            val start = at(h)
            path.moveTo(start.x, start.y)
            for (n in 1..30) {
                val t = n / 30f
                val pt =
                    at(
                        Offset(
                            h.x + (if (i == 0) -.08f else .08f) * t,
                            h.y + (.94f - h.y) * t + .018f * sin(t * PI.toFloat() * 8 + phase),
                        )
                    )
                path.lineTo(pt.x, pt.y)
            }
            drawPath(path, cable, style = Stroke(side * .014f))
        }
    }
    if ("jumprope" in tokens || "doublejumprope" in tokens) {
        val path = Path()
        val a = at(b.hand)
        path.moveTo(a.x, a.y)
        val c1 = at(p(4, 98))
        val c2 = at(p(96, 98))
        val z = at(b.otherHand)
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, z.x, z.y)
        drawPath(path, cable, style = Stroke(side * .006f))
        if ("doublejumprope" in tokens)
            drawArc(
                cable,
                210f,
                300f,
                false,
                at(p(78, 68)),
                Size(side * .16f, side * .16f),
                style = Stroke(side * .006f),
            )
    }
    if ("jumpbox" in tokens) {
        rect(.56f, .70f, .31f, .21f, pale)
        line(p(56, 70), p(87, 70), dark, .025f)
        line(p(56, 70), p(56, 91))
        line(p(87, 70), p(87, 91))
    }
    if ("groundbar" in tokens) {
        line(p(73, 89), p(94, 89), dark, .02f)
        circle(p(82, 85), .055f, dark, true)
    }
    if ("targetwall" in tokens) {
        line(p(94, 3), p(94, 91), pale, .025f)
        line(p(89, 17), p(96, 17), cable, .02f)
    }
    if ("ghd" in tokens) {
        bench(p(44, 50), p(61, 50))
        line(p(59, 54), p(94, 54), steel, .025f)
        line(p(91, 40), p(91, 61), dark, .04f)
        line(p(89, 50), p(84, 91))
    }
    if ("roman" in tokens) {
        line(p(47, 47), p(84, 89), steel, .026f)
        line(p(45, 46), p(55, 52), dark, .07f)
        line(p(72, 87), p(93, 87), dark, .026f)
    }
    if ("mat" in tokens) rect(.04f, .025f, .92f, .91f, if (night) Color(0xFF314A46) else Color(0xFFD6E7DE))
}
