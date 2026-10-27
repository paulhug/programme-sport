package com.programmesport.experience.copilot

import com.programmesport.*
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import java.time.Instant

/** C1/C3 bridge: the lens and catalogue use the same composer and the current permitted journal. */
class CopilotReadings(private val anatomy: ExerciseAnatomyCatalog?) : AssistantObjectReader {
    override fun read(selection: AssistantContextSelection, world: AssistantWorld): ObjectReading? {
        val node = when (selection.kind) {
            "period" -> SelfNode.Period(Instant.ofEpochMilli(selection.from!!).atZone(world.zone).toLocalDate(),
                Instant.ofEpochMilli(selection.until!!).atZone(world.zone).toLocalDate().plusDays(1))
            else -> SelfNode.parse("${selection.kind}:${selection.id}") ?: return null
        }
        val w = SelfWorld(activities=world.activities, sessions=world.input.sessions, goals=world.goals, tests=world.tests,
            pains=emptyList(), observations=emptyList(), routes=world.routes, pack=world.pack, anatomy=anatomy,
            healthAllowed=false, now=world.now, zone=world.zone)
        val exists = when(node) {
            is SelfNode.Exercise -> world.pack.exercises.any { it.id == node.id }
            is SelfNode.Muscle -> anatomy?.taxonomy?.structures?.any { it.id.value == node.id && it.kind == com.programmesport.anatomy.StructureKind.MUSCLE } == true
            is SelfNode.Session -> w.sessions.any { it.id == node.id }
            is SelfNode.SetRecord -> w.sessions.any { it.id == node.sessionId && it.actual.any { s -> s.id == node.setId } }
            is SelfNode.Route -> w.routes.any { it.id == node.id }
            is SelfNode.Test -> w.tests.any { it.id == node.id }
            is SelfNode.Period -> node.from < node.until
            else -> false
        }
        if (!exists) return null
        val scene = AskComposer.scene(node,w)
        val intent = if(selection.reading != null) scene.intents.singleOrNull { it.id == selection.reading && it.kind != AskKind.ACTION }
            else scene.intents.firstOrNull { it.kind == AskKind.QUESTION }
        val card = intent?.card ?: return null
        val figures = when(card) {
            is LiveCard.Figures -> card.items.map { ObjectFigure(it.labelFr,it.valueFr) }
            is LiveCard.Comparison -> card.rows.map { ObjectFigure(it.labelFr,it.valueFr) }
            is LiveCard.Trend -> card.points.map { ObjectFigure(it.day.toString(),"${it.value} ${card.unitFr} · ${it.valueFr}",it.value,card.unitFr) }
            is LiveCard.Body -> card.rows.map {
                val unit=if(intent.id=="exercise-muscles") "pondération du rôle" else "séries pondérées"
                ObjectFigure(it.nameFr,"${it.weightedSets} $unit",it.weightedSets,unit)
            }
            is LiveCard.Profile -> listOf(ObjectFigure("Distance","${card.distanceM} m",card.distanceM,"m")) + listOfNotNull(card.ascentM?.let { ObjectFigure("Montée","$it m",it,"m") })
            is LiveCard.Unknown -> emptyList()
            is LiveCard.Prepared -> return null
        }
        val limits = when(card) {
            is LiveCard.Figures -> listOfNotNull(card.noteFr)
            is LiveCard.Comparison -> listOfNotNull(card.noteFr)
            is LiveCard.Trend -> listOfNotNull(card.noteFr)
            is LiveCard.Body -> listOf(card.noteFr)
            is LiveCard.Profile -> listOfNotNull(card.noteFr)
            is LiveCard.Unknown -> listOf(card.reasonFr) + card.missingFr
            is LiveCard.Prepared -> emptyList()
        }
        return ObjectReading("${scene.titleFr} · ${card.titleFr}",card.javaClass.simpleName,figures,
            scene.known.map { "${it.textFr} (${it.sourceFr})" }, listOfNotNull(card.sourceFr),
            (listOf(node.key) + card.refs.map { it.key }).distinct(), (scene.unknown + limits).distinct(), intent.copilotFr)
    }

    companion object {
        fun selection(node: SelfNode, reading: String? = null): AssistantContextSelection? = when(node) {
            is SelfNode.HealthMetric -> null // The source-specific Health journey owns this permission boundary.
            is SelfNode.Period -> null // Existing scene context retains the source zone and exact bounds.
            else -> AssistantContextSelection(node.key.substringBefore(':'),node.key.substringAfter(':'),reading=reading)
        }
    }
}
