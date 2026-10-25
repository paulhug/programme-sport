package com.programmesport.visual

import com.programmesport.anatomy.DrawOp
import com.programmesport.anatomy.Fill
import com.programmesport.anatomy.PathCommand
import com.programmesport.anatomy.VectorPath
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Matériel des vues de face, de dos, de flanc et de dessus ([FrontRig2027]) : haltères, kettlebell, médecine-ball,
 * poignées de câble, poulies et leurs colonnes, banc, assise, dossier, leviers de machine (pec deck, abducteurs,
 * adducteurs).
 *
 * Tout est posé en 3D à partir du corps, puis projeté par la même caméra que lui : un haltère suit la main et son
 * manche tourne avec l'avant-bras, un câble part de sa poulie fixe et arrive à la prise, un levier tourne autour d'un
 * axe fixe de la machine et son coussin reste sur le membre. Rien n'est décoratif : un objet tenu par une main à plat,
 * un câble qui traverse le tronc, un levier dont le rayon change d'une image à l'autre (le membre ne suit pas l'arc de
 * la machine) ou un dos qui traverse le dossier sont rapportés comme bloquants.
 *
 * Repère du monde (celui de [Body3]) : x vers la gauche du sujet de la première image vue de face, y vers le bas,
 * z vers l'avant du sujet de face.
 */
object FrontKit2027 {
    /** Supports qui portent le corps : « seat@bench », « seat@seat ». */
    val SURFACES = setOf("bench", "seat")
    val SUPPORT_KINDS = SURFACES + setOf("backrest", "pulley", "lever")
    val HELD_KINDS = setOf("dumbbell", "kettlebell", "medball", "cable_bar", "rope", "handle")
    val CABLE_HANDLES = setOf("cable_bar", "rope", "handle")
    val SEGMENTS = setOf("thigh", "shank", "upper_arm", "forearm")
    val PIVOTS = setOf("hip", "knee", "shoulder", "elbow")

    /** Dessus d'un banc plat (≈ 43 cm) et d'une assise de machine (≈ 46 cm), en unités. */
    const val BENCH_TOP = Equipment2027.BENCH_TOP
    const val SEAT_TOP = 240f
    const val BENCH_LENGTH = AuthoredWorld2027.BENCH_LENGTH
    const val BENCH_WIDTH = 146f
    const val PAD = 52f
    /** Rayon d'un coussin de levier (≈ 6 cm). */
    const val LEVER_PAD = 30f
    /** Un levier tourne sur un axe fixe : son rayon ne varie pas de plus de 15 % d'une image à l'autre. */
    const val LEVER_TOLERANCE = 0.15f
    /** Distance minimale (unités) entre un câble et l'axe du tronc : en deçà, il le traverse. */
    const val CABLE_CLEARANCE = 52f

    fun id(s: SupportSpec) = s.id ?: s.kind
    private fun support(spec: AuthoredSpec, id: String) = spec.supports.firstOrNull { id(it) == id }

    /** Hauteur du dessus d'un support porteur au-dessus du sol (unités). */
    fun top(spec: AuthoredSpec, id: String): Float = support(spec, id).let { s ->
        s?.height ?: if (s?.kind == "seat") SEAT_TOP else BENCH_TOP
    }

    fun declarationIssues(spec: AuthoredSpec): List<PoseIssue> = buildList {
        fun bad(msg: String) = add(PoseIssue(-1, "DECLARATION", msg, true))
        spec.held.forEach { h ->
            if (h.kind !in HELD_KINDS) bad("objet inconnu en vue ${spec.view} : ${h.kind}")
            if (h.at !in setOf("hands", "near_hand", "far_hand")) bad("objet ${h.kind} : position ${h.at} non prise en charge en vue ${spec.view} (hands, near_hand, far_hand)")
            if (h.grip !in setOf("pronated", "supinated", "neutral")) bad("objet ${h.kind} : prise inconnue ${h.grip}")
            if (h.onFloor.isNotEmpty() || h.atByFrame.isNotEmpty() || h.pendulum || h.pad || h.inFront.isNotEmpty())
                bad("objet ${h.kind} : onFloor, atByFrame, pendulum, pad et inFront sont réservés au profil")
            if (h.kind in CABLE_HANDLES && spec.supports.none { it.kind == "pulley" }) bad("poignée ${h.kind} sans poulie")
        }
        spec.supports.forEach { s ->
            if (s.kind !in SUPPORT_KINDS) bad("support inconnu en vue ${spec.view} : ${s.kind}")
            when (s.kind) {
                "pulley" -> {
                    if (s.height == null) bad("poulie ${id(s)} : hauteur (height) obligatoire")
                    if ((s.to ?: "hands") !in setOf("hands", "near_hand", "far_hand", "near_ankle", "far_ankle")) bad("poulie ${id(s)} : arrivée du câble inconnue ${s.to}")
                }
                "lever" -> {
                    val seg = s.at.orEmpty().substringAfter('_', "")
                    if (s.at == null || !(s.at.startsWith("near_") || s.at.startsWith("far_")) || seg !in SEGMENTS) bad("levier ${id(s)} : segment (at) attendu, ex. near_thigh, far_forearm")
                    val piv = s.pivot.orEmpty()
                    if (!(piv.startsWith("near_") || piv.startsWith("far_")) || piv.substringAfter('_') !in PIVOTS) bad("levier ${id(s)} : axe (pivot) attendu, ex. near_shoulder, far_hip")
                    if (s.side !in setOf("outside", "inside", "front", "back")) bad("levier ${id(s)} : côté du coussin (side) outside, inside, front ou back")
                }
            }
        }
        if (spec.supports.map { id(it) }.let { it.size != it.toSet().size }) bad("deux supports portent le même nom : nommer chacun (id)")
    }

    // ------------------------------------------------------------------------------------------
    // Géométrie 3D
    // ------------------------------------------------------------------------------------------

    private fun norm(v: V3): V3 = v.length.let { l -> if (l < 1e-4f) V3(0f, 0f, 1f) else v * (1f / l) }
    private fun flatten(v: V3) = V3(v.x, 0f, v.z)
    private fun cross(a: V3, b: V3) = V3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x)
    private fun dot(a: V3, b: V3) = a.x * b.x + a.y * b.y + a.z * b.z

    /** Une boîte : centre, trois axes unitaires, demi-longueurs. */
    data class Box3(val c: V3, val u: V3, val v: V3, val w: V3, val hu: Float, val hv: Float, val hw: Float) {
        val corners get() = listOf(-1f, 1f).flatMap { a -> listOf(-1f, 1f).flatMap { b -> listOf(-1f, 1f).map { d -> c + u * (a * hu) + v * (b * hv) + w * (d * hw) } } }
    }

    /** Boîte d'axe principal [u] : [hUp] le long de la direction la plus proche de la verticale, [hSide] en travers. */
    private fun box(c: V3, u: V3, hu: Float, hUp: Float, hSide: Float): Box3 {
        val uu = norm(u)
        val up = V3(0f, -1f, 0f)
        val vv = (up - uu * dot(up, uu)).let { if (it.length < 1e-3f) V3(0f, 0f, 1f) else norm(it) }
        return Box3(c, uu, vv, norm(cross(uu, vv)), hu, hUp, hSide)
    }

    /** Boîte verticale (montant, colonne) de [bottom] (y, le plus bas) à [top]. */
    private fun post(x: Float, z: Float, top: Float, bottom: Float, half: Float) =
        Box3(V3(x, (top + bottom) / 2, z), V3(0f, 1f, 0f), V3(1f, 0f, 0f), V3(0f, 0f, 1f), (bottom - top) / 2, half, half)

    /** Haltère : manche le long de [axis], deux têtes hexagonales. */
    private fun dumbbell(g: V3, axis: V3): List<List<V3>> {
        val a = norm(axis)
        val n1 = norm(if (abs(a.y) > 0.9f) cross(a, V3(1f, 0f, 0f)) else cross(a, V3(0f, 1f, 0f))); val n2 = cross(a, n1)
        fun prism(center: V3, half: Float, r: Float) = listOf(-1f, 1f).flatMap { s -> (0 until 6).map { k ->
            val t = deg(30f + 60f * k); center + a * (s * half) + n1 * (cos(t) * r) + n2 * (sin(t) * r) } }
        val heads = listOf(-1f, 1f).map { s -> prism(g + a * (s * (AuthoredWorld2027.DB_HALF + AuthoredWorld2027.DB_HEAD_W / 2)), AuthoredWorld2027.DB_HEAD_W / 2, AuthoredWorld2027.DB_HEAD_R) }
        return listOf(heads[0], prism(g, AuthoredWorld2027.DB_HALF, 6f), heads[1])
    }

    /** Axe du manche tenu : prise neutre vers l'avant de la main, pronation ou supination en travers, tourné par l'avant-bras. */
    fun handleAxis(b: Body3, s: Near, grip: String): V3 {
        val base = when (grip) { "neutral" -> 0f; "supinated" -> -90f; else -> 90f }
        val phi = deg(base + b.forearmTwist.getValue(s)); val sg = if (s == Near.NEAR) 1f else -1f
        return b.handX.getValue(s) * (sg * sin(phi)) + b.handZ.getValue(s) * cos(phi)
    }

    // ------------------------------------------------------------------------------------------
    // Supports fixes : posés une fois, d'après le corps de l'image qui les utilise
    // ------------------------------------------------------------------------------------------

    /** Un support fixe : ses boîtes (bâti, coussin) et son point utile (roue de poulie, axe de levier). */
    data class Fixed(val spec: SupportSpec, val boxes: List<Box3>, val point: V3?, val pads: List<Box3> = emptyList())

    private fun reference(spec: AuthoredSpec, bodies: List<Body3>, id: String): Pair<Body3, String?> {
        val i = spec.frames.indexOfFirst { f -> f.contacts.any { it.substringAfter('@', "") == id } }
        val part = spec.frames.getOrNull(i)?.contacts?.first { it.substringAfter('@', "") == id }?.substringBefore('@')
        return bodies[i.coerceAtLeast(0)] to part
    }

    private fun joint(b: Body3, name: String): V3 {
        val s = if (name.startsWith("far")) Near.FAR else Near.NEAR
        return when (name.substringAfter('_')) {
            "hip" -> b.hip.getValue(s); "knee" -> b.knee.getValue(s); "shoulder" -> b.shoulder.getValue(s); "elbow" -> b.elbow.getValue(s)
            "ankle" -> b.ankle.getValue(s); "hand" -> b.grip(s)
            else -> b.pelvis
        }
    }

    private fun segment(b: Body3, name: String): Pair<V3, V3> {
        val s = if (name.startsWith("far")) Near.FAR else Near.NEAR
        return when (name.substringAfter('_')) {
            "thigh" -> b.hip.getValue(s) to b.knee.getValue(s)
            "shank" -> b.knee.getValue(s) to b.ankle.getValue(s)
            "upper_arm" -> b.shoulder.getValue(s) to b.elbow.getValue(s)
            else -> b.elbow.getValue(s) to b.wrist.getValue(s)
        }
    }

    fun fixed(spec: AuthoredSpec, bodies: List<Body3>): List<Fixed> = spec.supports.mapNotNull { s ->
        if (bodies.isEmpty()) return@mapNotNull null
        val floor = AuthoredPose2027.FLOOR_Y
        val first = bodies.first()
        val fwd = norm(flatten(first.forward).let { if (it.length < 0.3f) flatten(first.up) else it })
        val left = norm(cross(V3(0f, -1f, 0f), fwd)).let { if (dot(it, first.left) < 0f) it * -1f else it }
        val shift = V3(s.offset, 0f, s.depth)
        when (s.kind) {
            "bench", "seat" -> {
                val (b, part) = reference(spec, bodies, id(s))
                val a = b.anchor(part ?: "seat") + shift
                val top = floor - top(spec, id(s))
                val lying = abs(b.up.y) < 0.5f
                if (s.kind == "seat") {
                    val padC = V3(a.x, top + PAD / 2, a.z)
                    Fixed(s, listOf(post(a.x, a.z, top + PAD, floor - 6f, 22f), Box3(V3(a.x, floor - 5f, a.z), V3(1f, 0f, 0f), V3(0f, 1f, 0f), V3(0f, 0f, 1f), 130f, 5f, 130f)),
                        padC, listOf(box(padC, fwd, 104f, PAD / 2, 104f)))
                } else {
                    var axis = if (lying) norm(flatten(b.up)) else fwd
                    if (s.across) axis = norm(cross(V3(0f, 1f, 0f), axis))
                    // Assis : le corps sur l'avant du banc ; couché : le banc sous le dos.
                    val center = if (lying) V3(a.x, top + PAD / 2, a.z) else V3(a.x, top + PAD / 2, a.z) - axis * (BENCH_LENGTH / 2 - 110f)
                    val ends = listOf(-1f, 1f).map { k -> center + axis * (k * (BENCH_LENGTH / 2 - 60f)) }
                    Fixed(s, ends.map { e -> post(e.x, e.z, top + PAD, floor - 4f, 20f) }, center,
                        listOf(box(center, axis, BENCH_LENGTH / 2, PAD / 2, BENCH_WIDTH / 2)))
                }
            }
            "backrest" -> {
                // Derrière le dos de la première image (ou contre la poitrine : side = "chest", pec deck inversé), incliné
                // de [angle] depuis l'horizontale (90 : droit).
                val b = first
                val seat = spec.supports.firstOrNull { it.kind in SURFACES }?.let { floor - top(spec, id(it)) } ?: b.pelvis.y
                val back = norm(flatten(b.forward)) * (if (s.side == "chest") 1f else -1f)
                val a = deg(s.angle ?: 85f)
                val dir = norm(V3(0f, -sin(a), 0f) + back * cos(a))
                // Face avant du dossier contre le dos (≈ 58 unités derrière l'axe du tronc, coussin de 40).
                val base = V3(b.pelvis.x, seat, b.pelvis.z) + back * 78f + shift
                val c = base + dir * 170f
                val side = norm(cross(V3(0f, 1f, 0f), back))
                // Axes explicites : longueur le long du dossier, largeur en travers, épaisseur vers le dos (w).
                Fixed(s, listOf(post(base.x, base.z, seat, floor - 4f, 18f)), c, listOf(Box3(c, dir, side, norm(cross(dir, side)).let { if (dot(it, back) > 0f) it * -1f else it }, 170f, 75f, 20f)))
            }
            "pulley" -> {
                val p = V3(first.pelvis.x, floor - (s.height ?: 1000f), first.pelvis.z) + shift
                val away = norm(flatten(p - first.pelvis).let { if (it.length < 1f) fwd * -1f else it })
                val col = p + away * 38f
                val side = norm(cross(V3(0f, 1f, 0f), away))
                val stack = col + side * 95f
                val colTop = minOf(p.y - 70f, floor - 1080f)
                Fixed(s, listOf(post(col.x, col.z, colTop, floor - 4f, 30f), post(stack.x, stack.z, floor - 470f, floor - 6f, 50f),
                    Box3(V3(col.x, floor - 5f, col.z), V3(1f, 0f, 0f), V3(0f, 1f, 0f), V3(0f, 0f, 1f), 150f, 5f, 110f)), p)
            }
            "lever" -> {
                val pivot = joint(first, s.pivot!!) + shift
                Fixed(s, emptyList(), pivot)
            }
            else -> null
        }
    }

    /**
     * Coussin d'un levier à l'image [b] : sur le segment déclaré, décalé du côté déclaré dans le plan horizontal,
     * perpendiculairement au membre (le côté tourne avec lui autour de l'axe vertical de la machine : rayon constant).
     * Un segment vertical (avant-bras d'un pec deck) prend la direction horizontale du segment parent.
     */
    private fun pad(s: SupportSpec, b: Body3): V3 {
        val (a, z) = segment(b, s.at!!)
        val p = a + (z - a) * s.t
        val sg = if (s.at.startsWith("near")) 1f else -1f
        val parent = when (s.at.substringAfter('_')) { "forearm" -> "${s.at.substringBefore('_')}_upper_arm"; "shank" -> "${s.at.substringBefore('_')}_thigh"; else -> s.at }
        val dirH = flatten(z - a).let { if (it.length > 0.35f * (z - a).length) it else segment(b, parent).let { (pa, pz) -> flatten(pz - pa) } }
        val perp = norm(cross(V3(0f, 1f, 0f), dirH))
        fun toward(ref: V3) = if (dot(perp, ref) >= 0f) perp else perp * -1f
        val lateral = (if (s.at.endsWith("arm")) b.chestLeft else b.left) * sg
        // Côté choisi par la direction voulue, l'autre axe départageant les cas perpendiculaires (bras ouvert à l'horizontale).
        val n = when (s.side) {
            "inside" -> toward(lateral * -1f + b.forward * 0.3f); "front" -> toward(b.forward + lateral * -0.3f)
            "back" -> toward(b.forward * -1f + lateral * 0.3f); else -> toward(lateral + b.forward * 0.3f)
        }
        return p + n * ((s.radius ?: LEVER_PAD) + 18f)
    }

    /** L'arrivée du câble d'une poulie à l'image [b]. */
    private fun cableEnd(s: SupportSpec, b: Body3): V3 = when (s.to ?: "hands") {
        "near_hand" -> b.grip(Near.NEAR); "far_hand" -> b.grip(Near.FAR)
        "near_ankle" -> b.ankle.getValue(Near.NEAR); "far_ankle" -> b.ankle.getValue(Near.FAR)
        else -> (b.grip(Near.NEAR) + b.grip(Near.FAR)) * 0.5f
    }

    // ------------------------------------------------------------------------------------------
    // Contrôles
    // ------------------------------------------------------------------------------------------

    private fun segmentDistance(p0: V3, p1: V3, q0: V3, q1: V3): Float {
        // Distance minimale entre deux segments (échantillonnée : suffisante à l'échelle du dessin).
        var best = Float.MAX_VALUE
        for (i in 0..24) for (k in 0..24) {
            val a = p0 + (p1 - p0) * (i / 24f); val c = q0 + (q1 - q0) * (k / 24f)
            best = minOf(best, (a - c).length)
        }
        return best
    }

    fun issues(spec: AuthoredSpec, bodies: List<Body3>): List<PoseIssue> = buildList {
        if (bodies.isEmpty() || (spec.held.isEmpty() && spec.supports.isEmpty())) return@buildList
        // Un objet se tient par un poing fermé.
        spec.held.filter { it.kind !in CABLE_HANDLES }.forEach { h ->
            spec.frames.forEachIndexed { i, f -> if (f.flatHands) add(PoseIssue(i, "GRIP", "${h.kind} tenu par une main à plat", true)) }
        }
        val fixed = fixed(spec, bodies)
        fixed.forEach { fx ->
            val s = fx.spec
            when (s.kind) {
                "pulley" -> bodies.forEachIndexed { i, b ->
                    val end = cableEnd(s, b)
                    // Le câble s'arrête à la prise : on ne mesure que sa partie libre (jusqu'à 85 % du trajet).
                    val free = fx.point!! + (end - fx.point) * 0.85f
                    val gap = segmentDistance(fx.point, free, b.pelvis + b.up * 40f, b.neckBase - b.up * 20f)
                    if (gap < CABLE_CLEARANCE) add(PoseIssue(i, "CABLE", "le câble de ${id(s)} traverse le tronc (${gap.toInt()} unités de l'axe)", true, CABLE_CLEARANCE - gap))
                }
                "lever" -> {
                    val radii = bodies.map { b -> val p = pad(s, b); sqrt((p.x - fx.point!!.x) * (p.x - fx.point.x) + (p.z - fx.point.z) * (p.z - fx.point.z)) }
                    val lo = radii.min(); val hi = radii.max()
                    if (lo < 40f) add(PoseIssue(-1, "MACHINE", "levier ${id(s)} : le coussin passe sur l'axe de la machine", true))
                    else if (hi / lo - 1f > LEVER_TOLERANCE) add(PoseIssue(radii.indexOf(hi), "MACHINE",
                        "levier ${id(s)} : rayon de ${lo.toInt()} à ${hi.toInt()} unités, le membre ne suit pas l'arc de la machine", true, hi / lo - 1f))
                }
                "backrest" -> bodies.forEachIndexed { i, b ->
                    val plane = fx.pads.first()
                    val chest = s.side == "chest"
                    val backPoint = b.pelvis + b.up * 150f + b.forward * (if (chest) 58f else -58f)
                    // Distance signée du dos (ou de la poitrine) à la face du coussin, vers le corps.
                    val toward = if (chest) b.forward * -1f else b.forward
                    val through = dot(backPoint - plane.c, plane.w).let { d -> if (dot(plane.w, toward) < 0f) -d else d }
                    if (through < plane.hw - 10f) add(PoseIssue(i, "PENETRATION", "le dos traverse le dossier de ${(plane.hw - through).toInt()} unités", true, plane.hw - through))
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------
    // Dessin
    // ------------------------------------------------------------------------------------------

    /** Une forme à dessiner : polygone projeté, profondeur (vers la caméra +), teinte. */
    private class Shape(val pts: List<Vec>, val depth: Float, val tone: Triple<com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb>, val alpha: Float = 1f, val line: Boolean = false, val width: Float = 0f)

    private fun hull(points: List<Vec>): List<Vec> {
        val p = points.distinct().sortedWith(compareBy({ it.x }, { it.y }))
        if (p.size < 3) return p
        fun cr(o: Vec, a: Vec, b: Vec) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
        val lower = mutableListOf<Vec>(); for (q in p) { while (lower.size >= 2 && cr(lower[lower.size - 2], lower.last(), q) <= 0f) lower.removeAt(lower.size - 1); lower += q }
        val upper = mutableListOf<Vec>(); for (q in p.reversed()) { while (upper.size >= 2 && cr(upper[upper.size - 2], upper.last(), q) <= 0f) upper.removeAt(upper.size - 1); upper += q }
        return lower.dropLast(1) + upper.dropLast(1)
    }

    private fun shapes(spec: AuthoredSpec, bodies: List<Body3>, i: Int, view: FigureView, c: Equipment2027.Colors): List<Shape> {
        if (spec.held.isEmpty() && spec.supports.isEmpty()) return emptyList()
        fun pr(v: V3) = FrontRig2027.see(v, view)
        fun poly(pts: List<V3>, tone: Triple<com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb>, alpha: Float = 1f): Shape {
            val q = pts.map { pr(it) }
            return Shape(hull(q.map { it.flat }), q.map { it.z }.average().toFloat(), tone, alpha)
        }
        fun line(a: V3, z: V3, width: Float, tone: Triple<com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb, com.programmesport.anatomy.Argb>, alpha: Float = 1f) =
            Shape(listOf(pr(a).flat, pr(z).flat), (pr(a).z + pr(z).z) / 2, tone, alpha, line = true, width = width)
        val frame = Triple(c.frame, c.frame, c.frame)
        val ink = Triple(c.ink, c.ink, c.ink)
        val out = mutableListOf<Shape>()
        val b = bodies[i]
        fixed(spec, bodies).forEach { fx ->
            fx.boxes.forEach { out += poly(it.corners, frame, 0.92f) }
            fx.pads.forEach { out += poly(it.corners, c.pad) }
            val s = fx.spec
            when (s.kind) {
                "pulley" -> {
                    val p = fx.point!!
                    out += poly(listOf(p + V3(-20f, -20f, 0f), p + V3(20f, -20f, 0f), p + V3(20f, 20f, 0f), p + V3(-20f, 20f, 0f), p + V3(0f, -20f, 20f), p + V3(0f, 20f, -20f)), c.chrome)
                    val end = cableEnd(s, b)
                    out += line(p, end, 2.2f, ink, 0.9f)
                    // La poignée au bout du câble.
                    spec.held.firstOrNull { it.kind in CABLE_HANDLES }?.let { h ->
                        when (h.kind) {
                            "cable_bar" -> if ((s.to ?: "hands") == "hands") out += line(b.grip(Near.NEAR), b.grip(Near.FAR), 12f, c.chrome)
                                else out += poly(listOf(end + V3(-12f, -12f, -12f), end + V3(12f, 12f, 12f), end + V3(12f, -12f, 0f), end + V3(-12f, 12f, 0f)), c.chrome)
                            "rope" -> Near.entries.forEach { sd -> out += line(end, b.grip(sd), 9f, c.pad) }
                            else -> out += poly(listOf(end + V3(-16f, -10f, -16f), end + V3(16f, -10f, 16f), end + V3(16f, 18f, -16f), end + V3(-16f, 18f, 16f)), c.chrome)
                        }
                    }
                }
                "lever" -> {
                    val axle = fx.point!!; val p = pad(s, b)
                    val hub = V3(axle.x, p.y, axle.z)
                    // Axe vertical fixe, bras horizontal jusqu'au coussin, coussin sur le membre.
                    // Machine des jambes (axe aux hanches, aux genoux) : l'axe descend au bâti ; des bras : il monte à la potence.
                    val toward = if (s.pivot!!.substringAfter('_') in setOf("hip", "knee")) AuthoredPose2027.FLOOR_Y - 4f else minOf(axle.y, p.y) - 260f
                    out += line(V3(axle.x, minOf(p.y, toward), axle.z), V3(axle.x, maxOf(p.y, toward), axle.z), 16f, frame, 0.9f)
                    out += line(hub, p, 14f, frame)
                    val (sa, sz) = segment(b, s.at!!)
                    out += poly(box(p, sz - sa, 42f, s.radius ?: LEVER_PAD, s.radius ?: LEVER_PAD).corners, c.pad)
                }
            }
        }
        // Objets tenus : dans la prise, tournés avec l'avant-bras.
        spec.held.filter { it.kind !in CABLE_HANDLES }.forEach { h ->
            val hands = when (h.at) { "near_hand" -> listOf(Near.NEAR); "far_hand" -> listOf(Near.FAR); else -> if (h.kind == "medball") emptyList() else Near.entries.toList() }
            hands.forEach { sd ->
                val g = b.grip(sd)
                when (h.kind) {
                    "dumbbell" -> dumbbell(g, handleAxis(b, sd, h.grip)).forEachIndexed { k, part -> out += poly(part, if (k == 1) c.chrome else c.plate) }
                    "kettlebell" -> {
                        val ball = g + V3(0f, AuthoredWorld2027.KB_REACH, 0f)
                        out += line(g, ball, 14f, c.plate)
                        out += poly((0 until 12).flatMap { k -> val t = deg(30f * k); listOf(ball + V3(cos(t), sin(t), 0f) * AuthoredWorld2027.KB_R, ball + V3(cos(t), 0f, sin(t)) * AuthoredWorld2027.KB_R) }, c.plate)
                    }
                }
            }
            if (h.kind == "medball") {
                val ball = (b.grip(Near.NEAR) + b.grip(Near.FAR)) * 0.5f
                out += poly((0 until 12).flatMap { k -> val t = deg(30f * k); listOf(ball + V3(cos(t), sin(t), 0f) * AuthoredWorld2027.BALL_R, ball + V3(cos(t), 0f, sin(t)) * AuthoredWorld2027.BALL_R) }, c.pad, 0.9f)
            }
        }
        return out
    }

    /**
     * Le matériel de l'image [i] vu de [view]. [front] = false : ce qui est derrière le plan du tronc (dessiné avant le
     * corps) ; true : ce qui est devant (après). [alpha] : fantôme.
     */
    fun draw(spec: AuthoredSpec, bodies: List<Body3>, i: Int, view: FigureView, c: Equipment2027.Colors, front: Boolean, alpha: Float, ops: MutableList<DrawOp>) {
        if (bodies.isEmpty()) return
        val torso = FrontRig2027.see(bodies[i].pelvis + bodies[i].up * 140f, view).z
        shapes(spec, bodies, i, view, c).filter { (it.depth >= torso - 20f) == front }.sortedBy { it.depth }.forEach { s ->
            if (s.line) {
                ops += DrawOp.StrokePath(VectorPath.of(listOf(PathCommand.MoveTo(s.pts[0].x, s.pts[0].y), PathCommand.LineTo(s.pts[1].x, s.pts[1].y))), s.tone.second, s.width, s.alpha * alpha)
            } else if (s.pts.size >= 3) {
                val path = Smooth.polygon(s.pts)
                val top = s.pts.minBy { it.y }; val bot = s.pts.maxBy { it.y }
                ops += DrawOp.FillPath(path, Fill.Linear(top.x, top.y, bot.x, bot.y, listOf(0f to s.tone.first, 0.5f to s.tone.second, 1f to s.tone.third), listOf(1f, 1f, 1f)), s.alpha * alpha)
                ops += DrawOp.StrokePath(path, c.rim, 1.2f, 0.85f * alpha)
            }
        }
    }

    /** Encombrement du matériel dans [view], toutes images comprises (cadre de la scène). */
    fun extent(spec: AuthoredSpec, bodies: List<Body3>, view: FigureView): List<Vec> =
        bodies.indices.flatMap { i -> shapes(spec, bodies, i, view, Equipment2027.colors(com.programmesport.anatomy.AnatomyTheme.LIGHT)).flatMap { it.pts } }

    /** Le matériel nommé pour TalkBack. */
    fun labelsFr(spec: AuthoredSpec): List<String> = (spec.held.map { it.kind } + spec.supports.map { it.kind }).distinct().mapNotNull { k ->
        mapOf("dumbbell" to "haltères", "kettlebell" to "kettlebell", "medball" to "médecine-ball", "cable_bar" to "barre de tirage", "rope" to "corde",
            "handle" to "poignée", "bench" to "banc", "seat" to "assise de machine", "backrest" to "dossier", "pulley" to "poulie", "lever" to "levier de machine")[k]
    }
}
