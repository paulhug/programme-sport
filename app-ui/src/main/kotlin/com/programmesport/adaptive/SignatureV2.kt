package com.programmesport.adaptive

import com.programmesport.HumanDuration

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.ActivityState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val LocalSportHaptics = staticCompositionLocalOf { true }

/** Observe changes while a screen is open. Every animated primitive uses the same switch. */
@Composable internal fun rememberSportMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun enabled() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    var motion by remember(resolver) { mutableStateOf(enabled()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { motion = enabled() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return motion
}

internal enum class SignatureTone { AURORA, WARM, CALM }

/** The same journal figures keep their place while the weekly object unfolds. */
@Composable internal fun SignatureWeekMetrics(minutes: Long?, activeDays: Int, expanded: Boolean) {
    val motion = rememberSportMotion()
    SharedTransitionLayout {
        AnimatedContent(expanded, label = "weekly-rhythm-expansion", transitionSpec = {
            if (motion) fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            else EnterTransition.None togetherWith ExitTransition.None
        }) { detail ->
            Column(Modifier.fillMaxWidth().sharedBounds(
                rememberSharedContentState("weekly-rhythm"), animatedVisibilityScope = this,
                boundsTransform = { _, _ -> if (motion) spring(dampingRatio = .88f, stiffness = 200f) else snap() },
            ), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    minutes?.let { Metric(HumanDuration.minutes(it), "durée", modifier = Modifier.weight(1f)) }
                    Metric(activeDays.toString(), "jours actifs", modifier = Modifier.weight(1f))
                }
                if (detail) ProductActivityRing(activeDays, 7)
            }
        }
    }
}

/** Expressive summaries have light; analytic surfaces inherit the quieter theme. */
@Composable internal fun SignatureSurface(
    tone: SignatureTone = SignatureTone.AURORA,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < .2f
    val background = when (tone) {
        SignatureTone.WARM -> listOf(Color(0xFFFF9987), Color(0xFFFFC284), Color(0xFFD1BFFF))
        SignatureTone.AURORA -> if (dark) listOf(Color(0xFF26223F), Color(0xFF123C40), Color(0xFF222C43))
            else listOf(Color(0xFFEDE7FF), Color(0xFFE1F0FF), Color(0xFFDCF5EA))
        SignatureTone.CALM -> listOf(colors.primaryContainer, colors.surfaceContainerLow, colors.secondaryContainer)
    }
    val foreground = if (tone == SignatureTone.WARM) Color(0xFF2B2234) else colors.onSurface
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = Color.Transparent, contentColor = foreground) {
        Box(Modifier.background(Brush.linearGradient(background))) {
            Canvas(Modifier.matchParentSize()) {
                val center = Offset(size.width * .93f, size.height * .1f)
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = if (dark) .10f else .42f), Color.Transparent),
                    center = center, radius = size.width * .65f), radius = size.width * .65f, center = center)
            }
            val localColors = if (tone == SignatureTone.WARM) colors.copy(
                onSurface = foreground, onSurfaceVariant = Color(0xFF625064),
                primary = Color(0xFF30263E), onPrimary = Color.White,
                primaryContainer = Color(0xFFF5EBFA), onPrimaryContainer = foreground,
                secondary = Color(0xFF216052), outline = Color(0xFF74606D),
            ) else colors
            MaterialTheme(colorScheme = localColors) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
            }
        }
    }
}

@Composable internal fun SignatureNavigation(destinations: List<Triple<Int, String, ImageVector>>, selected: Int, select: (Int) -> Unit) {
    val columns = if (LocalDensity.current.fontScale > 1.15f) 3 else 5
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val motion = rememberSportMotion()
    Surface(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag("primary-navigation"), shape = RoundedCornerShape(32.dp), color = colors.surfaceContainerLow, shadowElevation = 8.dp) {
        Column(Modifier.padding(6.dp).selectableGroup()) {
            destinations.chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth()) {
                    group.forEach { (id, label, icon) ->
                        val active = selected == id
                        val emphasis by animateFloatAsState(if (active) 1f else 0f,
                            animationSpec = if (motion) tween(240) else snap(), label = "navigation-emphasis")
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(colors.primaryContainer.copy(alpha = emphasis))
                            .selectable(active, role = Role.Tab, onClick = {
                                if (!active && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                select(id)
                            }).testTag("nav-" + when (id) { 0 -> "today"; 5 -> "training"; 7 -> "assistant"; 6 -> "health"; else -> "progress" })
                            .padding(vertical = 10.dp, horizontal = 1.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(icon, null, Modifier.size(23.dp), if (active) colors.primary else colors.onSurfaceVariant)
                            // Bêta 0.46 (Galaxy) : « Entraînemen » coupé. Pas d'espacement de lettres ; si le mot ne tient
                            // toujours pas, il réduit (au plus de 20 %) — jamais coupé ni remplacé par des points.
                            FitText(label, MaterialTheme.typography.labelSmall.copy(fontSize = if (columns == 5) 10.sp else 11.sp, letterSpacing = 0.sp),
                                Modifier.testTag("nav-label-" + when (id) { 0 -> "today"; 5 -> "training"; 7 -> "assistant"; 6 -> "health"; else -> "progress" }),
                                color = if (active) colors.onSurface else colors.onSurfaceVariant, minScale = .8f)
                        }
                    }
                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Journal-backed rhythm, never a fabricated physiological score. */
@Composable internal fun TodaySignature(state: Snapshot, message: String?, navigate: (String) -> Unit,
    openHealthMetric: (String) -> Unit = { navigate("health") }) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val recent = remember(state.activities, today) { state.activities.filter {
        it.state == ActivityState.COMPLETED && Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() in today.minusDays(6)..today
    } }
    val activeDays = recent.map { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.distinct().size
    val motion = rememberSportMotion()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val reveal by animateFloatAsState(if (entered) 1f else 0f, if (motion) tween(650) else snap(), label = "day-reveal")
    SignatureSurface(modifier = Modifier.testTag("today-signature-v2")) {
        Text(today.format(DateTimeFormatter.ofPattern("EEEE · d MMMM", Locale.FRENCH)).uppercase(), style = SportType.overline)
        Text("Bonjour", style = MaterialTheme.typography.displayMedium)
        Text("Votre rythme. Votre prochaine étape.", style = MaterialTheme.typography.bodyLarge)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(224.dp).semantics { contentDescription = "$activeDays jours avec une activité enregistrée sur les 7 derniers jours. Ce n’est pas un objectif." }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val outer = 15.dp.toPx()
                    drawCircle(Brush.sweepGradient(listOf(Color(0xFFB8A2FF), Color(0xFF73DACC), Color(0xFFFFC19F), Color(0xFFB8A2FF))),
                        radius = (size.minDimension - outer) / 2, style = Stroke(outer))
                    val inner = 35.dp.toPx(); val diameter = Size(size.width - inner * 2, size.height - inner * 2)
                    drawArc(Color.White.copy(alpha = .16f), -90f, 360f, false, Offset(inner, inner), diameter, style = Stroke(11.dp.toPx()))
                    if (activeDays > 0) drawArc(Color(0xFFC3B2FF), -90f, 360f * activeDays / 7f * reveal, false,
                        Offset(inner, inner), diameter, style = Stroke(11.dp.toPx(), cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(activeDays.toString(), style = MaterialTheme.typography.displayLarge)
                    Text("jours actifs enregistrés", style = MaterialTheme.typography.labelMedium)
                    Text("sur 7 jours", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        TodayHealthSignals(openHealthMetric)
        Text(message ?: "Vos repères se préparent…", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({ navigate("health") }, Modifier.weight(1f)) { Text("Ma santé") }
            FilledTonalButton({ navigate("progress") }, Modifier.weight(1f)) { Text("Mon rythme") }
        }
    }
}
