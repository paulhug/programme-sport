package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable
fun AdaptiveRoadmapScreen(
    roadmap: AdaptiveRoadmap,
    onBack: () -> Unit,
    onAdvanceMilestone: (() -> Unit)? = null,
    onOpenSession: ((String) -> Unit)? = null,
) {
    Page(
        title = "Feuille de Route Adaptative",
        subtitle = roadmap.title
    ) {
        Secondary("Retour", onBack)

        // Trajectory Appreciation Card
        TrajectoryCard(roadmap, onAdvanceMilestone)

        // Identified Risks & Direct Blockers
        if (roadmap.risksAndBlockers.isNotEmpty()) {
            Panel("Risques et facteurs de blocage") {
                roadmap.risksAndBlockers.forEach { risk ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = risk,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Physical Qualities Impact
        if (roadmap.qualitiesStatus.isNotEmpty()) {
            Panel("État des qualités physiques sollicitées") {
                roadmap.qualitiesStatus.forEach { q ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(q.qualityName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        QualityStatusBadge(q.status)
                    }
                }
            }
        }

        // Missing Data & Recommendations
        if (roadmap.missingOrUnreliableData.isNotEmpty()) {
            Panel("Repères à consolider") {
                roadmap.missingOrUnreliableData.forEach { issue ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(issue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Chapters & Milestones
        Panel("Progression par chapitres & jalons") {
            roadmap.chapters.forEachIndexed { index, chapter ->
                ChapterCard(chapter, isCurrent = index == roadmap.currentChapterIndex)
                if (index < roadmap.chapters.size - 1) {
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        // Upcoming 4-5 Probable Sessions
        if (roadmap.upcomingProbableSessions.isNotEmpty()) {
            Panel("Prochaines séances probables") {
                Empty("Aperçu prévisionnel ajusté en continu par le moteur selon votre récupération réelle.")
                roadmap.upcomingProbableSessions.forEach { session ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(session.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text("${session.estimatedMinutes} min", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(session.sport.capitalizeFirst(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(session.stability, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            }
                            if (session.reasons.isNotEmpty()) {
                                Text(
                                    session.reasons.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrajectoryCard(roadmap: AdaptiveRoadmap, onAdvanceMilestone: (() -> Unit)?) {
    val (containerColor, contentColor) = when (roadmap.trajectoryAppreciation) {
        TrajectoryAppreciation.EN_AVANCE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        TrajectoryAppreciation.CONFORME -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        TrajectoryAppreciation.MARGE_FAIBLE -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        TrajectoryAppreciation.INSUFFISANTE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        TrajectoryAppreciation.DONNEES_INSUFFISANTES -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = roadmap.trajectoryAppreciation.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                roadmap.deadline?.let {
                    Text(
                        text = "Échéance : ${GoalDates.display(it)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor
                    )
                }
            }
            Text(
                text = roadmap.trajectoryExplanation,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor
            )

            // Starting point vs Target summary
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Point de départ", style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = 0.8f))
                    val startTxt = roadmap.startingPoint.value?.let { "${number(it)} ${roadmap.startingPoint.unit}" } ?: "Non mesuré"
                    Text(startTxt, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = contentColor)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Cible visée", style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = 0.8f))
                    Text(roadmap.target.description, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = contentColor)
                }
            }

            if (roadmap.canAdvanceMilestone && onAdvanceMilestone != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAdvanceMilestone,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Valider / Avancer le jalon en avance")
                }
            }
        }
    }
}

@Composable
private fun ChapterCard(chapter: RoadmapChapter, isCurrent: Boolean) {
    val borderColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val cardBackground = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
    else MaterialTheme.colorScheme.surface

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cardBackground,
        tonalElevation = if (isCurrent) 2.dp else 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${chapter.order}. ${chapter.title}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                ChapterStatusBadge(chapter.status)
            }

            Text(
                text = chapter.objective,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (chapter.sessionFamilies.isNotEmpty()) {
                Text(
                    text = "Familles : ${chapter.sessionFamilies.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }

            if (chapter.milestones.isNotEmpty()) {
                chapter.milestones.forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (m.achieved) "✓" else "○", fontWeight = FontWeight.Bold, color = if (m.achieved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        Text(m.criteria, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Durée : ${chapter.estimatedDurationRange}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                Text("Confiance : ${chapter.confidence.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun ChapterStatusBadge(status: ChapterStatus) {
    val (label, bg, fg) = when (status) {
        ChapterStatus.COMPLETED -> Triple("Validée", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        ChapterStatus.CURRENT -> Triple("En cours", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        ChapterStatus.UPCOMING -> Triple("À venir", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(label, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

@Composable
private fun QualityStatusBadge(status: QualityStatus) {
    val (label, bg, fg) = when (status) {
        QualityStatus.PROGRESSING -> Triple("En progression", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        QualityStatus.STAGNATING -> Triple("Stable", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        QualityStatus.LIMITING -> Triple("Limitant", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
    }
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(label, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

private fun String.capitalizeFirst() = replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString() }
