package com.programmesport.experience.training

import com.programmesport.ActivityFacts
import com.programmesport.Session
import com.programmesport.SelfReview
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineRef
import java.time.ZoneId

/**
 * D-14 — source unique de la phrase « Et maintenant » (docs/BOUCLE-BILAN-ET-SUITE.md §3).
 *
 * Le bilan (`TrainingRecap2027`) et la carte « Faite » de Jour appellent CE point d'entrée : pour
 * une même séance et un même état des données, la phrase est donc rigoureusement la même. Il n'y a
 * pas de second rédacteur, pas de second calcul d'« upcoming », pas de seconde règle de causality.
 *
 * Le calcul lui-même reste dans [NextAfterSession] ; ce raccord ne fait que gathering des mêmes
 * entrées, hors du fil principal.
 */
object NextAfterSessionBinding {

    /**
     * La scène « Et maintenant » d'une séance donnée.
     *
     * @param world le monde recalculé (planning réel + plans) ; null = le planning se recalcule :
     *   la scène est [NextChange.PENDING] et aucune ancienne proposition n'est servie pour nouvelle.
     * @param session la séance dont on explique la suite.
     * @param exerciseNames le nom lisible d'un exercice (jamais inventé : l'identifiant si absent).
     * @param debrief le débrief P8 de cette séance ; null = aucun constat.
     * @param sport la suite SPORTIVE (#300) ; null = aucune proposition sportive calculée.
     */
    fun of(
        world: SelfWorld?,
        session: Session,
        exerciseNames: (String) -> String,
        zone: ZoneId,
        now: Long,
        debrief: SelfReview? = null,
        sport: NextSportSessionBinding.Scene? = null,
    ): NextAfterSessionScene {
        if (world == null) {
            return NextAfterSession.of(
                sessionId = session.id, firstSession = false, pending = true, next = null, nextPlan = null,
                name = exerciseNames, zone = zone, now = now, dates = { null }, debrief = debrief, sport = sport,
            )
        }
        val upcoming = world.future
            .filter { it.nature == Nature.PLANNED || it.nature == Nature.PROPOSED }
            .filter { it.at >= now }
            .minByOrNull { it.at }
            ?.let { e ->
                Upcoming(
                    e.titleFr, e.at,
                    when (val ref = e.ref) {
                        is TimelineRef.ProposalRef -> ref.planId
                        is TimelineRef.ActivityRef -> ref.id.takeIf { it in world.plans }
                        else -> null
                    },
                )
            }
        // Première séance : aucune autre activité observée avant celle-ci.
        val first = world.activities.none { it.id != session.id && ActivityFacts.isObserved(it) && it.at < session.started }
        val dates = world.activities.associate { it.id to it.at }
        return NextAfterSession.of(
            sessionId = session.id, firstSession = first, pending = false, next = upcoming,
            nextPlan = upcoming?.planId?.let(world.plans::get), name = exerciseNames, zone = zone,
            now = now, dates = { dates[it] }, debrief = debrief, sport = sport,
        )
    }
}
