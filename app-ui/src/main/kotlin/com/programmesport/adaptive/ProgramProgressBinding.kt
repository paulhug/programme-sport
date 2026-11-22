package com.programmesport.adaptive

import com.programmesport.programme.ProgramProgress
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object ProgramProgressBinding {
    fun read(readings: List<ProgramProgress.Reading>, zone: ZoneId, ambitionId: String? = null): List<AmbitionProgressReading> {
        val date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)
        fun day(point: ProgramProgress.Point): String {
            val sourceZone = point.sourceZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: zone
            return date.format(Instant.ofEpochMilli(point.at).atZone(sourceZone)) +
                if (sourceZone.id == zone.id) "" else " · ${com.programmesport.ActivityCivilTime.zoneWords(sourceZone)}"
        }
        fun identity(vararg parts: String) = parts.joinToString("") { "${it.length}:$it" }
        fun source(p: ProgramProgress.Point): ProgressSource? = when (p.sourceKind) {
            "activity" -> ProgressSource.RecordedActivity(p.sourceId)
            "set" -> p.sourceParentId?.let { ProgressSource.RecordedSet(p.sourceId, it) }
            "test" -> ProgressSource.RecordedTest(p.sourceId)
            "observation" -> ProgressSource.RecordedObservation(p.sourceId)
            else -> null
        }
        return readings.flatMap { reading ->
            fun unit(p: ProgramProgress.Point?): String = if (reading.goal.kind != com.programmesport.programme.ProgramSheet.Kind.LIFT) reading.unitFr
                else when (p?.loadKind) {
                    com.programmesport.LoadKind.PAIR -> "kg par main"
                    com.programmesport.LoadKind.BAR_TOTAL -> "kg au total"
                    com.programmesport.LoadKind.MACHINE -> "kg affichés"
                    com.programmesport.LoadKind.OBJECT -> "kg"
                    else -> "kg (convention inconnue)"
                }
            fun unitKey(p: ProgramProgress.Point?) = if (reading.goal.kind == com.programmesport.programme.ProgramSheet.Kind.LIFT)
                "${p?.loadKind}:${unit(p)}" else unit(p)
            val all = reading.points.filter { it.at >= 0 && it.value.isFinite() }
                .sortedWith(compareBy<ProgramProgress.Point> { it.at }.thenBy { it.sourceKind }.thenBy { it.sourceId })
            val groups = all.groupBy(::unitKey).ifEmpty { mapOf(unitKey(null) to emptyList()) }
            val latest = reading.points.lastOrNull { it.at >= 0 && it.value.isFinite() }
            groups.map { (convention, history) ->
            val points = history.takeLast(256)
            val pointUnit = unit(points.lastOrNull())
            val current = convention == unitKey(latest) &&
                !(reading.goal.kind == com.programmesport.programme.ProgramSheet.Kind.LIFT && latest != null && latest.loadKind == null)
            val seriesIdentity = identity(ambitionId.orEmpty(), reading.goal.kind.name, reading.goal.exercise.orEmpty(),
                reading.goal.labelFr, convention, reading.goal.unit, reading.lowerIsBetter.toString(),
                reading.goal.start.toString(), reading.goal.peak.toString(), reading.goal.targets.joinToString(","),
                reading.goal.windowSeconds.toString())
            val series = com.programmesport.AssistantGateway.digest(seriesIdentity.toByteArray(Charsets.UTF_8))
            fun value(v: Double) = if (reading.goal.kind == com.programmesport.programme.ProgramSheet.Kind.PACE)
                com.programmesport.pace(Math.round(v).toInt()) else "${com.programmesport.number(v)} $pointUnit".trim()
            AmbitionProgressReading(
                key = series,
                titleFr = reading.goal.labelFr + reading.goal.windowSeconds?.let {
                    " en ${com.programmesport.HumanDuration.seconds(it.toLong(),com.programmesport.HumanDuration.Precision.SECONDS)}"
                }.orEmpty() + if (groups.size > 1) " · $pointUnit" else "",
                points = points.map { p -> AmbitionProgressPoint(
                    id = identity(p.sourceKind.orEmpty(), p.sourceParentId.orEmpty(), p.sourceId), at = p.at, value = p.value,
                    readingFr = "${day(p)} · ${value(p.value)}" +
                        (if (p.estimated) " · estimé" else " · enregistré") + ". ${p.readingFr}. Source : ton journal.",
                    estimated = p.estimated, comparisonKey = p.comparisonKey, source = source(p)) },
                trendFr = if (current) reading.trendFr else "Historique sous une autre convention de charge.",
                forecastFr = if (current) reading.forecastFr else "Aucune projection sous cette convention.",
                explanationFr = (if (current) reading.explanationFr else listOf("Ces points conservent leur unité d'origine ; ils ne sont pas mélangés à la tendance du dernier repère.")) + if (history.size > points.size)
                    listOf("La courbe montre les 256 derniers repères ; les plus anciens restent dans ton historique.") else emptyList(),
                rangeFr = if (points.isEmpty()) "Aucun repère enregistré pour cette ambition."
                    else "${day(points.first())} → ${day(points.last())} · ${points.size} repères. Échelle : " +
                        "${value(points.minOf { it.value })} à ${value(points.maxOf { it.value })}.",
                lowerIsBetter = reading.lowerIsBetter,
                health = reading.goal.kind == com.programmesport.programme.ProgramSheet.Kind.BODY_WEIGHT,
                reviewRecommended = current && reading.reviewRecommended, reviewReasonFr = reading.reviewReasonFr.takeIf { current },
            )
            }
        }
    }
}
