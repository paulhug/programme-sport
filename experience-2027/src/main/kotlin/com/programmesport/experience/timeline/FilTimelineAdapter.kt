package com.programmesport.experience.timeline

import com.programmesport.FilItemKind
import com.programmesport.SimulationTimeline
import java.time.LocalDate

/**
 * Seul raccord entre le simulateur et [TimelineProjection].
 *
 * Le contrat de Claude n'est pas modifié. [TimelineProjection] ne porte qu'un jour,
 * une famille, un libellé et une fourchette. Tout le reste reste dans [SimulationTimeline] :
 * propositions sans date, échéances, restrictions, indisponibilités, budgets, horizons inconnus.
 */
object FilTimelineAdapter {
    val missingForDisplayFr: List<String> = listOf(
        "TimelineProjection n'a pas de nature : une indisponibilité ou une échéance y ressemblerait à un volume d'entraînement. Elles ne sont pas converties.",
        "Une proposition conditionnelle de Coach.build n'a pas de jour. Lui en inventer un parce qu'elle est dans une liste de cinq est refusé.",
        "Une fourchette basse/haute n'est remplie que lorsque le moteur a une durée ponctuelle : low et high sont alors égaux. Aucune incertitude physiologique n'est fabriquée.",
        "Le brouillard au-delà de l'horizon du planning reste celui du Fil. Le simulateur ne demande pas de dessiner des séances au-delà de ce que SportPlanner a daté.",
        "Pour afficher les catégories manquantes, le Fil aurait besoin d'un évènement fantôme typé (engagement, estimation, restriction, indisponibilité, échéance) et d'un statut de certitude. Ce type n'est pas ajouté ici.",
    )

    fun projections(reading: SimulationTimeline): List<TimelineProjection> =
        reading.items.mapNotNull { item ->
            if (!item.ghostOnFil) return@mapNotNull null
            if (item.kind != FilItemKind.DATED_ENGAGEMENT && item.kind != FilItemKind.DATED_COMPLEMENTARY) return@mapNotNull null
            val day: LocalDate = item.day ?: return@mapNotNull null
            val low = item.low ?: return@mapNotNull null
            val high = item.high ?: return@mapNotNull null
            TimelineProjection(
                day = day,
                lane = item.sport?.let(Lane::of),
                labelFr = item.labelFr,
                low = low,
                high = high,
                methodFr = item.methodFr,
            )
        }
}
