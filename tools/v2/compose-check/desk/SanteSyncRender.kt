@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.HealthAutoStatus
import com.programmesport.adaptive.*
import com.programmesport.experience.health.*
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import javax.imageio.ImageIO

/** Synchronisation lisible et brief Santé sur des faits SYNTHÉTIQUES (démonstration), horloge fixée. */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val zone = ZoneId.of("Europe/Paris")
    fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    val now = at("2026-10-11T10:00:00")
    val cats = listOf(SyncCategory("Séances sportives", true, true), SyncCategory("Pas quotidiens", true, true), SyncCategory("Sommeil quotidien", true, true),
        SyncCategory("Fréquence cardiaque au repos", true, true), SyncCategory("Poids", false, false), SyncCategory("VFC / HRV RMSSD", false, false))
    fun facts(status: HealthAutoStatus, pending: Int = 0, enabled: Boolean = true) = SyncFacts(SyncAvailability.AVAILABLE, cats, enabled, status, true, true, false,
        at("2026-10-10T23:04:00"), at("2026-10-10T23:04:00"), pending, false, false, at("2026-10-11T15:00:00"), null, now, zone)
    var scene by mutableStateOf(HealthSync.scene(facts(HealthAutoStatus.NEEDS_REVIEW, 12)))
    var brief by mutableStateOf<HealthBriefScene?>(null)
    runSkikoComposeUiTest(DeskWindow.canvas(1500f), DeskWindow.density) {
        mainClock.autoAdvance = false
        fun frames(n: Int = 30) = repeat(n) { mainClock.advanceTimeByFrame() }
        fun shot(name: String) { frames(); ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png")); println("capture $name") }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context()) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
                            val b = brief
                            if (b != null) HealthBrief2027(b) {} else HealthSyncOverview2027(scene, {}, {})
                        }
                    }
                }
            }
        }
        shot("s01-awaiting")
        onNodeWithTag("health-sync-stop-disconnect").performScrollTo(); frames(5)
        onNodeWithTag("health-sync-stop-disconnect").performSemanticsAction(SemanticsActions.OnClick); frames(20)
        onNodeWithTag("health-sync-consequences").performScrollTo(); shot("s02-disconnect")
        scene = HealthSync.scene(facts(HealthAutoStatus.READY, enabled = false)); frames(); onNodeWithTag("health-sync").performScrollTo(); shot("s03-paused")
        val hz = HealthDemo.zone
        listOf(9, 21).forEach { h ->
            val t = HealthDemo.now.withHour(h)
            val home = HealthHomeComposer(hz).compose(HealthHomeInputs(t, HealthDemo.today.minusDays(34), HealthDemo.everything(), HealthDemo.nights(35), HealthDemo.activities()))
            brief = HealthBrief.scene(home, listOf(TrainingFact("Force du haut du corps", t.minusHours(2).toInstant(), "46 min")), t, hz)
            frames(); shot("s0${if (h == 9) 4 else 5}-brief-$h")
        }
    }
}
