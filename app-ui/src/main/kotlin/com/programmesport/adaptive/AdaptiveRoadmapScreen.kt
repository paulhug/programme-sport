package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.animation.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.saveable.rememberSaveable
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
        SectionHeader("Progression par chapitres & jalons")
        Text("Les jalons relient vos repères à la prochaine étape.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        roadmap.chapters.forEachIndexed { index, chapter ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = if (index == roadmap.currentChapterIndex) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(chapter.order.toString(), Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium)
                }
                Box(Modifier.weight(1f)) { ChapterCard(chapter, isCurrent = index == roadmap.currentChapterIndex) }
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
                                Text("${HumanDuration.minutes(session.estimatedMinutes.toLong())}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(session.sport.capitalizeFirst(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(session.stability, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            }
                            if (session.reasons.isNotEmpty()) Text(session.reasons.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (onOpenSession != null) TextButton({ onOpenSession(session.planId) }) { Text("Voir cette séance") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrajectoryCard(roadmap: AdaptiveRoadmap, onAdvanceMilestone: (() -> Unit)?) {
    SignatureSurface(SignatureTone.AURORA) {
        Overline("VOTRE TRAJECTOIRE")
        Text(roadmap.trajectoryAppreciation.label, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        roadmap.deadline?.let { Text("Échéance : ${GoalDates.display(it)}", style = MaterialTheme.typography.titleMedium) }
        Text(roadmap.trajectoryExplanation, style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Point de départ", style = MaterialTheme.typography.labelMedium)
                Text(roadmap.startingPoint.value?.let { "${number(it)} ${roadmap.startingPoint.unit}" } ?: "Non mesuré",
                    style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cible visée", style = MaterialTheme.typography.labelMedium)
                Text(roadmap.target.description, style = MaterialTheme.typography.titleLarge)
            }
        }
        if (roadmap.canAdvanceMilestone && onAdvanceMilestone != null) {
            WideButton("Valider / Avancer le jalon en avance", onClick = onAdvanceMilestone)
        }
    }
}

@Composable
private fun ChapterCard(chapter: RoadmapChapter, isCurrent: Boolean) {
    var expanded by rememberSaveable(chapter.id) { mutableStateOf(false) }
    val motion = rememberSportMotion()
    val cardBackground = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
    else MaterialTheme.colorScheme.surfaceContainerLow

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBackground,
        tonalElevation = if (isCurrent) 2.dp else 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${chapter.order}. ${chapter.title}",
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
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

            if (chapter.entryPrerequisites.isNotEmpty() || chapter.exitCriteria.isNotEmpty()) {
                TextButton({ expanded = !expanded }) { Text(if (expanded) "Replier les critères" else "Comprendre cette étape") }
                AnimatedVisibility(expanded,
                    enter = if (motion) fadeIn() + expandVertically() else EnterTransition.None,
                    exit = if (motion) fadeOut() + shrinkVertically() else ExitTransition.None) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (chapter.entryPrerequisites.isNotEmpty()) {
                            Text("Avant cette étape", style = MaterialTheme.typography.labelLarge)
                            chapter.entryPrerequisites.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        }
                        if (chapter.exitCriteria.isNotEmpty()) {
                            Text("Pour avancer", style = MaterialTheme.typography.labelLarge)
                            chapter.exitCriteria.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
