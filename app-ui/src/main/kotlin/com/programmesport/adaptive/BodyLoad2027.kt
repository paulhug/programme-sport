package com.programmesport.adaptive

import com.programmesport.Session
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.anatomy.Highlight
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.StructureId

/**
 * Le Corps vivant (refonte « voiture du futur », 26/10) : ce que les séries réellement enregistrées ont fait travailler,
 * muscle par muscle, sur une fenêtre glissante. Aucune donnée inventée : une série compte si elle est dans le journal,
 * pondérée par le rôle du muscle dans l'exercice (principal 1, secondaire ½, stabilisateur ¼). Un exercice sans fiche
 * anatomique ne colore rien et n'est pas compté. C'est une estimation de sollicitation, jamais une mesure de fatigue.
 */
internal object BodyLoad2027 {
    const val WINDOW_DAYS = 7
    /** Échelle d'affichage : 12 séries pondérées sur 7 jours allument un muscle à plein. Repère visuel, pas un objectif. */
    const val FULL_SCALE = 12.0

    data class MuscleLoad(val id: StructureId, val labelFr: String, val weightedSets: Double, val intensity: Float)

    data class Load(
        /** Séries enregistrées dans la fenêtre, exercices sans fiche anatomique compris. */
        val sets: Int,
        /** Séries dont l'exercice a une fiche anatomique (celles qui colorent le corps). */
        val mappedSets: Int,
        val sessions: Int,
        val muscles: List<MuscleLoad>,
    ) {
        val resting get() = muscles.isEmpty()
        fun highlights(): List<Highlight> = muscles.map { m ->
            // Le rôle sert ici de palier de chaleur (rendu), la légende de l'écran dit « plus ou moins sollicité ».
            val role = when {
                m.intensity >= .6f -> HighlightRole.PRIMARY
                m.intensity >= .3f -> HighlightRole.SECONDARY
                else -> HighlightRole.STABILIZER
            }
            Highlight(m.id, role = role, intensity = m.intensity.coerceIn(.15f, 1f))
        }
        val descriptionFr: String get() = if (resting) "Aucune série enregistrée ces $WINDOW_DAYS derniers jours : le corps est au repos."
            else "Ces $WINDOW_DAYS derniers jours : $sets série${if (sets > 1) "s" else ""}, ${muscles.size} muscle${if (muscles.size > 1) "s" else ""} sollicité${if (muscles.size > 1) "s" else ""}. " +
                "Les plus sollicités : ${muscles.take(3).joinToString(", ") { it.labelFr.lowercase() }}."
    }

    fun of(sessions: List<Session>, catalog: ExerciseAnatomyCatalog, now: Long, days: Int = WINDOW_DAYS): Load {
        val from = now - days * 86_400_000L
        val results = sessions.flatMap { s -> s.actual.filter { it.at in from..now }.map { s.id to it } }
        val score = HashMap<StructureId, Double>()
        var mapped = 0
        results.forEach { (_, r) ->
            val anatomy = catalog[r.exercise] ?: return@forEach
            mapped++
            anatomy.muscles.forEach { (id, role) ->
                score[id] = (score[id] ?: 0.0) + when (role) { MuscleRole.PRIMARY -> 1.0; MuscleRole.SECONDARY -> .5; MuscleRole.STABILIZER -> .25 }
            }
        }
        // Chaleur : moitié relative (le muscle le plus sollicité de la fenêtre brille), moitié absolue (12 séries pondérées
        // = plein) ; ainsi une semaine légère reste lisible sans qu'une seule série paraisse une semaine chargée.
        val top = score.values.maxOrNull() ?: 0.0
        val muscles = score.entries.sortedByDescending { it.value }.map { (id, v) ->
            val s = catalog.taxonomy.find(id)
            val heat = .55 * (v / top) + .45 * (v / FULL_SCALE).coerceAtMost(1.0)
            MuscleLoad(id, s?.commonFr ?: s?.labelFr ?: id.value, v, heat.coerceIn(.2, 1.0).toFloat())
        }
        return Load(results.size, mapped, results.map { it.first }.distinct().size, muscles)
    }
}
