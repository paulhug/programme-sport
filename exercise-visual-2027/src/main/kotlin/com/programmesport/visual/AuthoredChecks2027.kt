package com.programmesport.visual

import kotlin.math.abs

/*
 * Contrôles de l'atelier (L-CL-24), relancés sur toute posture rédigée à chaque construction : ils rapportent ce qui
 * est physiquement faux ou contraire à une consigne déclarée. Aucun n'admet une image : la revue visuelle décide.
 *
 * - Objets tenus : la barre est dans les deux mains, sur le dos ou l'avant des épaules dans les mains ; elle ne
 *   traverse ni le tronc, ni la tête, ni les cuisses, ni les jambes ; disques, haltères et boules ne passent pas
 *   sous le sol ; posés au sol, ils le touchent.
 * - Supports : rien n'entre dans un banc, une caisse ou un dossier ; la tête et le tronc ne traversent pas une barre.
 * - Équilibre (images immobiles) : le centre de masse, charge comprise, tombe dans l'appui ; suspendu, sous la prise.
 * - Consignes déclarées (`checks`).
 */
object AuthoredChecks2027 {
    private const val PEN = AuthoredPose2027.PENETRATION_TOLERANCE

    fun issues(spec: AuthoredSpec, frames: List<FrameSpec>, poses: List<Pose>, world: AuthoredWorld): List<PoseIssue> = buildList {
        poses.forEachIndexed { i, p -> addAll(frameIssues(spec, i, frames[i], p, world.held.getOrElse(i) { emptyList() }, world.supports)) }
        spec.checks.forEach { ch -> (ch.frames ?: emptyList()).filter { it !in poses.indices }.forEach { add(PoseIssue(-1, "CHECK", "« ${ch.cueFr} » : image $it absente", true)) } }
    }

    /** Les contrôles d'une image (servent aussi de coût aux angles libres). */
    fun frameIssues(spec: AuthoredSpec, i: Int, f: FrameSpec, p: Pose, held: List<HeldPlacement>, supports: List<SupportPlacement>): List<PoseIssue> = buildList {
        addAll(heldIssues(spec, i, p, held))
        addAll(supportIssues(i, p, supports))
        if (!f.dynamic) balance(f, i, p, held, supports)?.let { add(it) }
        spec.checks.filter { ch -> ch.frames == null || i in ch.frames }.forEach { ch -> declared(ch, i, f, p, held, supports)?.let { add(it) } }
    }

    private fun heldIssues(spec: AuthoredSpec, i: Int, p: Pose, held: List<HeldPlacement>): List<PoseIssue> = buildList {
        spec.held.forEach { h ->
            val mine = held.filter { it.kind == h.kind }
            val bar = h.kind == "barbell" || h.kind == "ez_bar"
            // Les deux mains sur la même barre ; une barre posée sur le corps, tenue.
            if (bar && h.at == "hands") {
                val d = (AuthoredWorld2027.grip(p, Near.FAR) - AuthoredWorld2027.grip(p, Near.NEAR)).length
                if (d > AuthoredWorld2027.GRIP_TOLERANCE) add(PoseIssue(i, "HELD_GRIP", "${h.kind} : les deux mains ne tiennent pas la même barre (${d.toInt()} unités)", true, d - AuthoredWorld2027.GRIP_TOLERANCE))
            }
            if (bar && h.at in setOf("back", "front_rack", "hips") && h.handsOn) mine.firstOrNull()?.let { m ->
                val d = (AuthoredWorld2027.grip(p, Near.NEAR) - m.center).length
                if (d > AuthoredWorld2027.GRIP_TOLERANCE * 1.5f) add(PoseIssue(i, "HELD_GRIP", "${h.kind} (${h.at}) : la main est à ${d.toInt()} unités de la barre", true, d - AuthoredWorld2027.GRIP_TOLERANCE * 1.5f))
            }
            mine.forEach { m ->
                val bottom = m.center.y + m.radius
                if (i in h.onFloor) {
                    val gap = AuthoredPose2027.FLOOR_Y - bottom
                    if (gap > AuthoredPose2027.CONTACT_TOLERANCE) add(PoseIssue(i, "CONTACT_GAP", "${h.kind} : ne repose pas au sol (${gap.toInt()} unités)", true, gap - AuthoredPose2027.CONTACT_TOLERANCE))
                }
                if (bottom > AuthoredPose2027.FLOOR_Y + PEN) add(PoseIssue(i, "HELD_PENETRATION", "${h.kind} : passe ${(bottom - AuthoredPose2027.FLOOR_Y).toInt()} unités sous le sol", true, bottom - AuthoredPose2027.FLOOR_Y - PEN))
            }
            // Barre et médecine-ball passent au milieu du corps : ils ne traversent aucune de ses parties.
            if (bar || h.kind == "medball") mine.filter { !it.far }.forEach { m ->
                val r = if (m.pad) AuthoredWorld2027.PAD_R else if (bar) Equipment2027.BAR_R else m.radius
                AuthoredWorld2027.midlineParts(p).forEach { (name, outline) ->
                    val depth = r - AuthoredWorld2027.signedDistance(m.center, outline)
                    if (depth > PEN + 2f) add(PoseIssue(i, "HELD_COLLISION", "${h.kind} : traverse $name de ${depth.toInt()} unités", true, depth - PEN - 2f))
                }
            }
        }
    }

    private fun supportIssues(i: Int, p: Pose, supports: List<SupportPlacement>): List<PoseIssue> = buildList {
        // De profil, les bras passent à côté du support (latéraux) ; les jambes aussi, à cheval sur un banc en long (plus
        // étroit que les hanches). Le tronc et la tête, au milieu du corps, ne le traversent jamais ; les jambes non plus
        // devant une caisse ou un banc en travers.
        val core = AuthoredWorld2027.midlineParts(p).filterKeys { it in setOf("tronc", "tête", "cou") }.values.flatten()
        val legs = AuthoredWorld2027.midlineParts(p).filterKeys { it.startsWith("cuisse") || it.startsWith("jambe") }.values.flatten() +
            AuthoredPose2027.outline(p, "near_foot") + AuthoredPose2027.outline(p, "far_foot")
        supports.forEach { sp ->
            val body = if (sp.kind == "box" || sp.across) core + legs else core
            when (sp.kind) {
                "bench", "box", "incline_bench" -> {
                    // Le coussin d'un banc (≈ 11 cm) arrête les jambes à cheval ; le tronc et la tête ne passent pas non plus dessous.
                    val pad = sp.top + 56f
                    val inside = body.filter { q -> q.x > sp.x0 + PEN && q.x < sp.x1 - PEN && q.y > sp.top + PEN &&
                        q.y < (if (sp.kind == "box" || q in core) AuthoredPose2027.FLOOR_Y else pad) }
                    if (inside.isNotEmpty()) add(PoseIssue(i, "PENETRATION", "le corps entre de ${(inside.maxOf { it.y } - sp.top).toInt()} unités dans ${sp.kind}", true, inside.maxOf { it.y } - sp.top))
                    if (sp.kind == "incline_bench") {
                        val n = sp.backrestDir.rot(deg(90f)); val len = AuthoredWorld2027.INCLINE_BACK
                        val behind = body.filter { q ->
                            val d = q - sp.backrestFoot; val along = d.x * sp.backrestDir.x + d.y * sp.backrestDir.y
                            along in 0f..len && (d.x * n.x + d.y * n.y) < -PEN && (d.x * n.x + d.y * n.y) > -60f
                        }
                        if (behind.isNotEmpty()) add(PoseIssue(i, "PENETRATION", "le dos traverse le dossier", true, 20f))
                    }
                }
                // Barre fixe et barre basse passent au milieu du corps ; barres parallèles et anneaux sont de côté (de profil, les
                // mains à leur hauteur se superposent au tronc sans le traverser).
                "pullbar", "low_bar" -> sp.point?.let { b ->
                    AuthoredWorld2027.midlineParts(p).filterKeys { it in setOf("tronc", "tête", "cou") }.forEach { (name, outline) ->
                        val depth = 10f - AuthoredWorld2027.signedDistance(b, outline)
                        if (depth > PEN) add(PoseIssue(i, "BAR_COLLISION", "${sp.kind} : $name traverse la barre de ${depth.toInt()} unités", true, depth - PEN))
                    }
                }
                else -> {}
            }
        }
    }

    /** L'aplomb d'une image immobile : centre de masse dans l'appui (ou sous la prise si l'on est suspendu). */
    private fun balance(f: FrameSpec, i: Int, p: Pose, held: List<HeldPlacement>, supports: List<SupportPlacement>): PoseIssue? {
        val contacts = f.contacts.map { AuthoredWorld2027.parse(it) }.filter { !it.held }
        // Porté par une machine (coussin, rouleau) : la machine tient le corps, l'aplomb n'y dit rien.
        if (contacts.any { c -> supports.none { it.kind == c.target } && c.target !in setOf("floor", "wall") }) return null
        // Adossé à un mur ou à un dossier, l'appui n'est pas qu'au sol : l'équilibre au sens de l'aplomb n'y dit rien.
        if (contacts.isEmpty() || contacts.any { it.target == "wall" || (it.target == "incline_bench" && it.part in setOf("back", "upper_back")) }) return null
        // Allongé sur le tronc seul, on ne tombe pas ; et le tronc rigide du gréement ne s'enroule pas (le haut du dos se
        // décolle d'un bloc) : l'équilibre n'y dirait rien de juste.
        if (contacts.all { it.part in setOf("back", "seat", "chest", "head") }) return null
        val com = AuthoredWorld2027.centerOfMass(p, held)
        val bars = contacts.filter { it.target in AuthoredWorld2027.BARS }
        if (bars.isNotEmpty()) {
            val g = AuthoredWorld2027.grip(p, Near.NEAR)
            if (bars.size != contacts.size) {
                // Appui à deux (mains à la barre, talons au sol) : les deux portent seulement si le centre de masse tombe entre
                // la prise et l'appui au sol ; au-delà, l'un des deux tirerait vers le bas.
                val floor = contacts.filter { it.target !in AuthoredWorld2027.BARS }.flatMap { AuthoredWorld2027.points(p, it.part) }
                val lo = minOf(g.x, floor.minOf { it.x }) - AuthoredWorld2027.BALANCE_TOLERANCE
                val hi = maxOf(g.x, floor.maxOf { it.x }) + AuthoredWorld2027.BALANCE_TOLERANCE
                if (com.x >= lo && com.x <= hi) return null
                val out = if (com.x < lo) lo - com.x else com.x - hi
                return PoseIssue(i, "BALANCE", "appui à deux : le centre de masse tombe ${out.toInt()} unités hors de l'intervalle entre la prise et l'appui au sol", true, out)
            }
            val d = com.x - g.x
            return if (abs(d) > AuthoredWorld2027.HANG_TOLERANCE)
                PoseIssue(i, "BALANCE", "suspendu, le centre de masse est à ${d.toInt()} unités de l'aplomb de la prise", true, abs(d) - AuthoredWorld2027.HANG_TOLERANCE) else null
        }
        val pts = contacts.flatMap { c -> AuthoredWorld2027.points(p, c.part).let { all ->
            // Ce qui porte : la partie basse de l'appui (semelle, paume, genou), pas tout son contour. Le dos, le siège et
            // la poitrine, arrondis et mous, s'étalent sur ≈ 6 cm de profondeur (bas du dos et sacrum au tapis).
            val low = all.maxOf { it.y }; val spread = if (c.part in setOf("back", "seat", "chest")) 30f else 12f
            all.filter { it.y > low - spread }
        } }
        val lo = pts.minOf { it.x } - AuthoredWorld2027.BALANCE_TOLERANCE; val hi = pts.maxOf { it.x } + AuthoredWorld2027.BALANCE_TOLERANCE
        if (com.x >= lo && com.x <= hi) return null
        val side = if ((com.x < lo) == (p.headPivot.x < p.hip.x)) "côté tête" else "côté pieds"
        val tol = AuthoredWorld2027.BALANCE_TOLERANCE
        val out = if (com.x < lo) lo - com.x else com.x - hi
        return PoseIssue(i, "BALANCE", "le centre de masse tombe ${(out + tol).toInt()} unités hors de l'appui ($side ; appui de ${(lo + tol).toInt()} à ${(hi - tol).toInt()}, centre de masse à ${com.x.toInt()})", true, out)
    }

    /** Valeur mesurée de chaque contrôle déclaré, image par image (passé ou non) : pour le rapport et la relecture. */
    fun measures(fig: AuthoredFigure): List<Triple<CheckSpec, Int, Float?>> = fig.spec.checks.flatMap { ch ->
        (ch.frames ?: fig.poses.indices.toList()).filter { it in fig.poses.indices }.map { i ->
            val held = fig.world.held.getOrElse(i) { emptyList() }
            fun pt(n: String?) = n?.let { AuthoredWorld2027.point(it, fig.poses[i], held, fig.world.supports) }
            val p = fig.poses[i]
            val v = when (ch.kind) {
                "angle" -> AuthoredWorld2027.specAngle(ch.subject, fig.solved.getOrElse(i) { fig.spec.frames[i] })
                "vertical" -> AuthoredWorld2027.segmentAngle(ch.subject, p)?.let { AuthoredWorld2027.fromVertical(it) }
                "over" -> pt(ch.subject)?.let { a -> pt(ch.reference)?.let { b -> if (ch.signed) (a.x - b.x) * p.facing else abs(a.x - b.x) } }
                "above" -> pt(ch.subject)?.let { a -> pt(ch.reference)?.let { b -> b.y - a.y } }
                "gap" -> pt(ch.subject)?.let { a -> pt(ch.reference)?.let { b -> (a - b).length } }
                "contact" -> AuthoredWorld2027.contact(ch.subject, ch.reference, p, held)
                else -> null
            }
            Triple(ch, i, v)
        }
    }

    private fun declared(ch: CheckSpec, i: Int, f: FrameSpec, p: Pose, held: List<HeldPlacement>, supports: List<SupportPlacement>): PoseIssue? {
        fun pt(n: String?) = n?.let { AuthoredWorld2027.point(it, p, held, supports) }
        fun range(v: Float) = (ch.min == null || v >= ch.min) && (ch.max == null || v <= ch.max)
        val (value, ok) = when (ch.kind) {
            "angle" -> AuthoredWorld2027.specAngle(ch.subject, f)?.let { it to range(it) }
            "vertical" -> AuthoredWorld2027.segmentAngle(ch.subject, p)?.let { AuthoredWorld2027.fromVertical(it) }?.let { it to range(it) }
            "over" -> pt(ch.subject)?.let { a -> pt(ch.reference)?.let { b -> (if (ch.signed) (a.x - b.x) * p.facing else abs(a.x - b.x)).let { it to range(it) } } }
            "above" -> pt(ch.subject)?.let { a -> pt(ch.reference)?.let { b -> (b.y - a.y).let { it to range(it) } } }
            "gap" -> pt(ch.subject)?.let { a -> pt(ch.reference)?.let { b -> (a - b).length.let { it to range(it) } } }
            "contact" -> AuthoredWorld2027.contact(ch.subject, ch.reference, p, held)?.let { it to range(it) }
            else -> null
        } ?: return PoseIssue(i, "CHECK", "« ${ch.cueFr} » : ${ch.kind} ${ch.subject} ${ch.reference ?: ""} non mesurable", true)
        val excess = maxOf((ch.min?.let { it - value } ?: 0f), (ch.max?.let { value - it } ?: 0f), 0f)
        return if (ok) null else PoseIssue(i, "CHECK", "« ${ch.cueFr} » : ${ch.kind} ${ch.subject}${ch.reference?.let { " / $it" } ?: ""} = ${"%.1f".format(value)} hors de [${ch.min ?: "−∞"} ; ${ch.max ?: "+∞"}]", true, excess)
    }
}
