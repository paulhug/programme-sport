package com.programmesport.adaptive

import com.programmesport.ActivityCivilTime
import com.programmesport.ActivityFacts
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
import androidx.compose.ui.graphics.graphicsLayer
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
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val motion = rememberSportMotion()
    val largeText = LocalDensity.current.fontScale >= 1.5f
    // At large text sizes keep every destination visible, without shrinking or splitting names.
    BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp)) {
        val columns = if(largeText || maxWidth < 300.dp) 2 else destinations.size
        Surface(Modifier.fillMaxWidth().heightIn(min=64.dp).testTag("primary-navigation"),
            shape = RoundedCornerShape(28.dp), color = colors.surfaceContainerLow, shadowElevation = 8.dp) {
            Column(Modifier.fillMaxWidth().padding(4.dp).selectableGroup()) {
                destinations.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        row.forEach { (id, label, icon) ->
                            val active = selected == id
                            val tag = when (id) { 0 -> "today"; 5 -> "training"; 7 -> "assistant"; 6 -> "health"; 3 -> "map"; else -> "progress" }
                            val emphasis by animateFloatAsState(if (active) 1f else 0f,
                                animationSpec = if (motion) tween(240) else snap(), label = "navigation-emphasis")
                            // Chaque destination porte la lumière de son univers : la pastille active prend sa teinte, l'icône son accent.
                            val world = universe(when (id) { 5 -> Universe.TRAINING; 7 -> Universe.ASSISTANT; 6 -> Universe.HEALTH; 3 -> Universe.OUTDOOR; else -> Universe.TODAY })
                            val lift by animateFloatAsState(if (active) 1.12f else 1f,
                                animationSpec = if (motion) spring(dampingRatio = .55f, stiffness = 500f) else snap(), label = "navigation-lift")
                            Column(Modifier.weight(1f).fillMaxHeight().heightIn(min=56.dp).clip(RoundedCornerShape(24.dp))
                                .background(world.tint.copy(alpha = emphasis))
                                .selectable(active, role = Role.Tab, onClick = {
                                    if (!active && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    select(id)
                                }).semantics { contentDescription = label }.testTag("nav-$tag")
                                .padding(horizontal = 2.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
                                Icon(icon, null, Modifier.size(23.dp).graphicsLayer { scaleX = lift; scaleY = lift }, if (active) world.accent else colors.onSurfaceVariant)
                                Text(label, style=MaterialTheme.typography.labelSmall.copy(fontSize=10.sp,lineHeight=14.sp,letterSpacing=0.sp),
                                    modifier=Modifier.fillMaxWidth().testTag("nav-label-$tag"),
                                    textAlign=androidx.compose.ui.text.style.TextAlign.Center,
                                    color=if(active)world.onTint else colors.onSurfaceVariant)
                            }
                        }
                    }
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
    val recent = remember(state.activities, today, zone) { state.activities.filter {
        ActivityFacts.isObserved(it) && ActivityCivilTime.day(it, zone) in today.minusDays(6)..today
    } }
    val activeDays = recent.map { ActivityCivilTime.day(it, zone) }.distinct().size
    val motion = rememberSportMotion()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val reveal by animateFloatAsState(if (entered) 1f else 0f, if (motion) tween(650) else snap(), label = "day-reveal")
    SignatureSurface(modifier = Modifier.testTag("today-signature-v2")) {
        Text(today.format(DateTimeFormatter.ofPattern("EEEE · d MMMM", Locale.FRENCH)).replaceFirstChar { it.titlecase(Locale.FRENCH) }, style = SportType.overline)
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
