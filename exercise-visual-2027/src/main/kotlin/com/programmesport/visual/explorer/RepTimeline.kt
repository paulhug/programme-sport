package com.programmesport.visual.explorer

import com.programmesport.visual.guide.Breathing
import com.programmesport.visual.guide.ExerciseGuide2027
import com.programmesport.visual.guide.GuidePhase
import com.programmesport.visual.guide.Stage

/**
 * Une répétition dans le temps : les étapes du guide (descente, contact, poussée, verrouillage…),
 * leurs durées tirées du tempo du guide, la phase du rig à chaque instant et la respiration. Sert
 * l'animation continue, le curseur de phase (scrub) et la frise de tempo.
 *
 * Les durées sont des **repères d'apprentissage** ; un tempo prescrit par la séance les remplace
 * ([withPrescription]). L'installation et la fin de série restent des étapes fixes, hors boucle.
 */
class RepTimeline private constructor(val segments: List<Segment>) {
    /** Étape de la boucle : `from` → `to` en phase du rig, sur `seconds`. Une étape tenue a from == to. */
    data class Segment(val phase: GuidePhase, val startS: Float, val seconds: Float, val from: Float, val to: Float, val breathing: Breathing?, val bottom: Boolean = false) {
        val endS get() = startS + seconds
        val moving get() = from != to
    }

    data class Sample(val segment: Segment, val index: Int, val rigPhase: Float, val progress: Float)

    val durationS: Float = segments.last().endS

    /** Échantillon à l'instant `s` (en secondes, bouclé sur la durée d'une répétition). */
    fun at(s: Float): Sample {
        val t = ((s % durationS) + durationS) % durationS
        val i = segments.indexOfLast { it.startS <= t }.coerceAtLeast(0)
        val seg = segments[i]
        val u = ((t - seg.startS) / seg.seconds).coerceIn(0f, 1f)
        // Descente régulière (le tempo est une vitesse constante), poussée qui démarre fort puis freine.
        val eased = when (seg.phase.stage) {
            Stage.ECCENTRIC -> u
            Stage.CONCENTRIC -> 1f - (1f - u) * (1f - u)
            else -> u
        }
        return Sample(seg, i, seg.from + (seg.to - seg.from) * eased, u)
    }

    /**
     * Instant où montrer ce qui arrive à ces étapes (une erreur, par exemple) : aux 6/10 d'une étape en
     * mouvement (ou à [fraction]), au milieu d'une tenue ; null si aucune étape de la boucle ne correspond.
     */
    fun momentOf(stages: Collection<Stage>, fraction: Float? = null): Float? = segments.firstOrNull { it.phase.stage in stages || Stage.ALL in stages }
        ?.let { if (it.moving) it.startS + it.seconds * (fraction ?: 0.6f).coerceIn(0f, 1f) else it.startS + it.seconds / 2 }

    /** Fraction 0–1 de la boucle (curseur) → secondes. */
    fun seconds(fraction: Float) = (fraction.coerceIn(0f, 1f) * durationS).coerceAtMost(durationS - 1e-3f)

    /** Début de chaque étape, en fraction de la boucle (repères du curseur, aimantation). */
    val ticks: List<Float> get() = segments.map { it.startS / durationS }

    /** Remplace les durées par un tempo prescrit (excentrique, pause basse, concentrique, pause haute), en secondes. */
    fun withPrescription(eccentricS: Float, bottomS: Float, concentricS: Float?, topS: Float): RepTimeline {
        var start = 0f
        return RepTimeline(segments.map { seg ->
            val s = when {
                seg.phase.stage == Stage.ECCENTRIC -> eccentricS
                seg.phase.stage == Stage.CONCENTRIC -> concentricS ?: EXPLOSIVE_S
                seg.bottom -> bottomS.coerceAtLeast(MIN_HOLD)
                else -> topS.coerceAtLeast(MIN_HOLD)
            }
            seg.copy(startS = start, seconds = s).also { start += s }
        })
    }

    /** Même boucle au tempo prescrit par la séance. */
    fun withPrescription(tempo: Tempo): RepTimeline = withPrescription(tempo.eccentricS, tempo.bottomS, tempo.concentricS, tempo.topS)

    /**
     * Tempo prescrit, notation de séance « retour contrôlé / pause après ce retour / effort
     * [/ pause après l'effort] » en secondes (SUGGESTIONS-0.15.0) ; effort `X` = rapide et maîtrisé
     * ([concentricS] null). Le retour contrôlé n'est pas toujours une descente (tirages).
     */
    data class Tempo(val eccentricS: Float, val bottomS: Float, val concentricS: Float?, val topS: Float, val textFr: String)

    companion object {
        /**
         * Lit la notation de séance ; null si elle n'est pas lisible sans deviner (champ manquant,
         * négatif, non fini, au-delà de 20 s, `X` ailleurs qu'à l'effort). Jamais de valeur inventée.
         */
        fun parseTempo(text: String?): Tempo? {
            // Une sémantique, plusieurs écritures (PEDAGOGY-2027, arbitrage WC-PEDAGOGY-C02) : « 3 / 1 / 1 »,
            // « 3 / 1 / 1 / 1 », « 3-1-1-1 » et la forme compacte « 3111 » (un chiffre par phase).
            val raw = text?.trim() ?: return null
            val fields = when {
                COMPACT.matches(raw) -> raw.map { it.toString() }
                '-' in raw && '/' !in raw -> raw.split('-').map { it.trim() }
                else -> raw.split('/').map { it.trim() }
            }
            if (fields.size !in 3..4) return null
            fun seconds(field: String): Float? = field.replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() && it in 0f..20f }
            val eccentric = seconds(fields[0])?.takeIf { it > 0f } ?: return null
            val bottom = seconds(fields[1]) ?: return null
            val concentric = if (fields[2].equals("X", ignoreCase = true)) null else (seconds(fields[2])?.takeIf { it > 0f } ?: return null)
            val top = if (fields.size == 4) (seconds(fields[3]) ?: return null) else 0f
            return Tempo(eccentric, bottom, concentric, top, fields.joinToString(" / "))
        }

        private val COMPACT = Regex("^\\d\\d(\\d|[xX])\\d$")

        /** Une tenue trop brève ne se verrait pas : 0,3 s minimum à l'écran. */
        const val MIN_HOLD = 0.3f
        /** « Aussi vite que possible avec contrôle » : ≈ 1 s pour l'œil. */
        const val EXPLOSIVE_S = 1f

        private val LOOP = setOf(Stage.START, Stage.ECCENTRIC, Stage.BOTTOM, Stage.CONCENTRIC, Stage.LOCKOUT, Stage.TOP_PAUSE)

        private fun mid(r: List<Float>?, default: Float) = r?.let { (it.first() + it.last()) / 2 } ?: default

        fun of(guide: ExerciseGuide2027): RepTimeline {
            val candidates = guide.phases.filter { it.stage in LOOP && it.rigAt != null && it.rigAt >= 0f }
            // Le départ se confond avec le verrouillage quand ils montrent la même posture : une seule tenue.
            val loop = candidates.filterNot { p -> p.stage == Stage.START && candidates.any { it !== p && it.stage in setOf(Stage.LOCKOUT, Stage.TOP_PAUSE, Stage.BOTTOM) && it.rigAt == p.rigAt } }
            // Un maintien n'a ni descente ni montée : chaque étape reste sur sa posture déclarée.
            // Le temps ci-dessous est celui du repère pédagogique, jamais une dose de séance.
            if (loop.isNotEmpty() && loop.all { it.stage in setOf(Stage.START, Stage.LOCKOUT, Stage.TOP_PAUSE) } &&
                loop.any { it.stage == Stage.TOP_PAUSE } && guide.tempo.eccentricS == null) {
                var start = 0f
                return RepTimeline(loop.map { phase ->
                    val seconds = mid(guide.tempo.topPauseS, 1f).coerceAtLeast(MIN_HOLD)
                    Segment(phase, start, seconds, phase.rigAt!!, phase.rigAt, phase.breathing).also { start += seconds }
                })
            }
            require(loop.any { it.stage == Stage.ECCENTRIC } && loop.any { it.stage == Stage.CONCENTRIC }) { "${guide.exerciseId} : descente et montée requises" }
            // Une étape en mouvement va de la phase tenue précédente à la suivante (boucle fermée).
            fun held(i: Int, step: Int): Float {
                var j = i
                repeat(loop.size) {
                    j = (j + step + loop.size) % loop.size
                    if (loop[j].stage !in setOf(Stage.ECCENTRIC, Stage.CONCENTRIC)) return loop[j].rigAt!!
                }
                return loop[i].rigAt!!
            }
            // Une tenue qui suit la descente est la pause « basse » (contact, sol, bras tendus sous la
            // barre fixe) ; celle qui suit la montée, la pause « haute ».
            fun afterEccentric(i: Int): Boolean {
                var j = i
                repeat(loop.size) {
                    j = (j - 1 + loop.size) % loop.size
                    if (loop[j].stage == Stage.ECCENTRIC) return true
                    if (loop[j].stage == Stage.CONCENTRIC) return false
                }
                return false
            }
            var start = 0f
            val segs = loop.mapIndexed { i, p ->
                val (from, to) = if (p.stage in setOf(Stage.ECCENTRIC, Stage.CONCENTRIC)) held(i, -1) to held(i, 1) else p.rigAt!! to p.rigAt
                val s = when {
                    p.stage == Stage.ECCENTRIC -> mid(guide.tempo.eccentricS, 2.5f)
                    p.stage == Stage.CONCENTRIC -> EXPLOSIVE_S
                    afterEccentric(i) -> mid(guide.tempo.bottomPauseS, 0.5f).coerceAtLeast(MIN_HOLD)
                    else -> mid(guide.tempo.topPauseS, 1f).coerceAtLeast(MIN_HOLD)
                }
                Segment(p, start, s, from, to, p.breathing, bottom = afterEccentric(i)).also { start += s }
            }
            return RepTimeline(segs)
        }
    }
}
