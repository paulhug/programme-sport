package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.programme.CanonicalProgramContext
import com.programmesport.programme.ProgramProgress
import com.programmesport.programme.ProgramSheet
import java.time.ZoneId

internal data class CompositeProgramAxis(val labelFr: String, val declaredFr: String, val targetFr: String,
    val measuredFr: String, val point: ProgramProgress.Point?, val goal: ProgramSheet.Goal)
internal data class CompositeProgramAxesRead(val context: CanonicalProgramContext.View, val axes: List<CompositeProgramAxis>) {
    override fun toString() = "CompositeProgramAxesRead(REDACTED)"
}

/** Read-only canonical programme interpretation, also usable with an explicitly displayed draft parent. */
internal object CompositeProgramAxesBinding {
    fun read(goal: Goal, programs: List<GoalProgram>, snapshot: Snapshot, pack: Pack, now: Long, zone: ZoneId): CompositeProgramAxesRead {
        require(AmbitionAdoption.isAmbition(goal)) { "Cette lecture concerne une ambition confirmée." }
        require(goal.programId == null || programs.any { it.id == goal.programId }) {
            "Le programme parent n’est plus disponible. Aucune ancienne valeur héritée ne sera rétablie."
        }
        val context = CanonicalProgramContext.resolve(goal, programs, now, zone, pack.exercises)
        val readings = ProgramProgress.read(context.sheet, snapshot.input(pack), snapshot.tests, now, snapshot.observations, zone)
        return CompositeProgramAxesRead(context, readings.map { reading ->
            val axis = reading.goal
            fun declaredValue(value: Double) = if (axis.kind == ProgramSheet.Kind.PACE) pace(Math.round(value).toInt())
                else "${number(value)} ${axis.unit.ifBlank { reading.unitFr }}".trim()
            fun recordedValue(value: Double) = if (axis.kind == ProgramSheet.Kind.PACE) pace(Math.round(value).toInt())
                else "${number(value)} ${reading.unitFr}".trim()
            val declared = listOfNotNull(
                axis.start?.let { "Départ déclaré : ${declaredValue(it)}" },
                axis.peak?.let { "Pointe déclarée : ${declaredValue(it)}" },
            ).joinToString(" · ").ifBlank { "Départ déclaré : non renseigné" }
            val targets = if (axis.targets.isEmpty()) "Cible exprimée : améliorer cette capacité, sans valeur chiffrée"
                else "Cible exprimée : " + axis.targets.joinToString(" puis ", transform = ::declaredValue)
            val point = reading.points.lastOrNull()
            val measured = if (point == null) {
                if (axis.kind == ProgramSheet.Kind.CARDIO) "Mesure : aucun repère chiffré rattaché à cet axe"
                else "Mesure : aucun repère disponible pour cet axe"
            } else {
                val pointZone = runCatching { ZoneId.of(point.sourceZoneId ?: zone.id) }.getOrDefault(zone)
                val admission = ProgramProgress.comparisonAdmission(point)
                val origin = when {
                    point.estimated -> "Repère estimé depuis les séries enregistrées"
                    admission != ProgramProgress.ComparisonAdmission.ADMITTED -> "Fait enregistré"
                    else -> "Repère enregistré"
                } + if (admission != ProgramProgress.ComparisonAdmission.ADMITTED) " · comparaison non confirmée" else ""
                "$origin : ${recordedValue(point.value)} · ${GoalDates.display(point.at, pointZone)} (${pointZone.id}). ${point.readingFr}"
            }
            CompositeProgramAxis(axis.labelFr, declared, targets, measured, point, axis)
        })
    }
}
