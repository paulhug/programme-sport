package com.programmesport.visual.rig3d

import com.programmesport.visual.Vec
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Espace du gréement 3D (contrat EXERCISE-VISUALS-2027 §12, P0). Même repère que la figure de profil,
 * prolongé d'un axe : x vers l'avant de l'écran de profil (à droite), y vers le **bas**, z vers l'œil
 * qui regarde le profil. Unités de l'atlas (1 unité ≈ 1,92 mm). La vue de profil est donc exactement
 * la projection (x, y) : le profil n'est plus un dessin à part, c'est une vue de la 3D.
 */
data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = Vec3(x * k, y * k, z * k)
    operator fun div(k: Float) = Vec3(x / k, y / k, z / k)
    operator fun unaryMinus() = Vec3(-x, -y, -z)
    infix fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length get() = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 = length.let { if (it < 1e-6f) this else this / it }
    fun distanceTo(o: Vec3) = (this - o).length
    /** Trace dans le plan de profil. */
    fun xy() = Vec(x, y)

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val X = Vec3(1f, 0f, 0f)
        /** Vers le bas (gravité). */
        val DOWN = Vec3(0f, 1f, 0f)
        val UP = Vec3(0f, -1f, 0f)
        /** Vers l'œil du profil : côté droit de la personne (une personne tournée vers la droite de l'écran montre son côté droit). */
        val Z = Vec3(0f, 0f, 1f)
        fun of(v: Vec, z: Float = 0f) = Vec3(v.x, v.y, z)
        fun lerp(a: Vec3, b: Vec3, t: Float) = a + (b - a) * t
    }
}

/** Angle entre deux directions, en degrés (0–180). */
fun angleDeg(a: Vec3, b: Vec3): Float {
    val la = a.length; val lb = b.length
    if (la < 1e-6f || lb < 1e-6f) return 0f
    return Math.toDegrees(acos(((a dot b) / (la * lb)).coerceIn(-1f, 1f)).toDouble()).toFloat()
}

/** Composante de [v] dans le plan de normale [n] (unitaire). */
fun inPlane(v: Vec3, n: Vec3): Vec3 = v - n * (v dot n)

/**
 * Cercle de l'espace : lieu des positions possibles d'un coude (ou d'un genou) quand l'épaule et le
 * poignet sont fixés. Toute position choisie sur ce cercle respecte **exactement** les deux longueurs
 * d'os ; seul reste à décider où, sur le cercle, l'articulation se place (la « rotation » du membre).
 */
data class Circle3(val center: Vec3, val normal: Vec3, val radius: Float) {
    private val u: Vec3 = run {
        val seed = if (abs(normal.y) < 0.9f) Vec3.DOWN else Vec3.X
        inPlane(seed, normal).normalized()
    }
    private val v: Vec3 = normal cross u

    fun at(theta: Float) = center + (u * cos(theta) + v * sin(theta)) * radius

    /** Point du cercle le plus avancé dans la direction [pole] (coude « vers » un repère). */
    fun toward(pole: Vec3): Vec3 {
        val d = inPlane(pole, normal)
        return if (d.length < 1e-5f) at(0f) else center + d.normalized() * radius
    }

    /**
     * Point du cercle qui minimise [cost] (règle nommée : « coude à 45° du buste », par exemple) :
     * balayage d'un degré puis affinage au centième de degré. Toujours sur le cercle, donc toujours
     * aux longueurs d'os exactes.
     */
    fun argmin(cost: (Vec3) -> Float): Vec3 {
        val step = (2 * Math.PI / 360).toFloat()
        var best = (0 until 360).minBy { cost(at(it * step)) } * step
        var h = step
        repeat(10) {
            best = listOf(best - h, best, best + h).minBy { cost(at(it)) }
            h *= 0.5f
        }
        return at(best)
    }

    /**
     * Points du cercle situés sur le plan `m · p = h` (au plus deux) ; vide si le plan ne coupe pas le
     * cercle. Résolution exacte : A cos θ + B sin θ = C.
     */
    fun onPlane(m: Vec3, h: Float): List<Vec3> {
        val a = radius * (m dot u); val b = radius * (m dot v); val c = h - (m dot center)
        val r = sqrt(a * a + b * b)
        if (r < 1e-6f || abs(c) > r) return emptyList()
        val base = atan2(b, a); val spread = acos((c / r).coerceIn(-1f, 1f))
        return listOf(at(base + spread), at(base - spread))
    }
}

/**
 * Cinématique inverse à deux os, en 3D. Rend le cercle des articulations intermédiaires possibles et
 * la position effectivement atteinte par l'extrémité : si la cible est hors de portée, le membre
 * s'aligne au plus près **sans s'allonger** et l'écart est rendu ([Reach.missMm]) — un contact
 * manqué se voit dans les invariants, il n'est jamais maquillé.
 */
object IK3 {
    data class Reach(val circle: Circle3, val end: Vec3, val missMm: Float)

    fun twoBone(root: Vec3, target: Vec3, l1: Float, l2: Float): Reach {
        val d = target - root
        val full = d.length
        val dist = full.coerceIn(abs(l1 - l2) + 1e-3f, l1 + l2 - 1e-3f)
        val axis = if (full < 1e-6f) Vec3.DOWN else d / full
        val along = (l1 * l1 - l2 * l2 + dist * dist) / (2 * dist)
        val radius = sqrt((l1 * l1 - along * along).coerceAtLeast(0f))
        val end = root + axis * dist
        return Reach(Circle3(root + axis * along, axis, radius), end, (full - dist) * com.programmesport.visual.UNIT_MM)
    }
}
