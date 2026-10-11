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
import com.programmesport.adaptive.*
import java.io.File
import javax.imageio.ImageIO

/** La 3D d'un guide dans la fiche : fermée, ouverte, vue de dessus avec une lecture, faute (gréement, aucune donnée personnelle). */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    var id by mutableStateOf("bench")
    runSkikoComposeUiTest(Size(430f * 2, 1500f * 2), Density(2f)) {
        mainClock.autoAdvance = false
        fun frames(n: Int = 30) = repeat(n) { mainClock.advanceTimeByFrame() }
        fun shot(name: String) {
            frames()
            ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png")); println("capture $name")
        }
        fun click(tag: String) { onNodeWithTag(tag).performScrollTo(); frames(5); onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick); frames(20) }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context()) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
                            key(id) { Movement3DEntry2027(id, reducedMotion = true, painter = DeskScenePainter) }
                        }
                    }
                }
            }
        }
        shot("m01-closed")
        click("m3d-toggle"); shot("m02-bench-three-quarter")
        click("m3d-reading-flare"); shot("m03-bench-flare-top")
        click("m3d-view-front"); click("m3d-reading-forearm"); shot("m04-bench-forearm-front")
        // La courbe d'une lecture se calcule hors du fil principal : on lui laisse le temps réel d'arriver.
        fun settle() = repeat(60) { Thread.sleep(10); frames(1) }
        click("m3d-fault-elbows_flared"); click("m3d-reading-flare"); settle()
        onNodeWithTag("m3d-course").performScrollTo(); frames(5); shot("m07-bench-flare-course")
        click("m3d-fault-elbows_flared")
        id = "back_squat"; frames(); click("m3d-toggle"); click("m3d-view-front"); click("m3d-fault-knees_in"); shot("m05-squat-knees-in")
        click("m3d-reading-tracking"); settle(); onNodeWithTag("m3d-course").performScrollTo(); frames(5); shot("m08-squat-tracking-course")
        id = "deadlift"; frames(); click("m3d-toggle"); shot("m06-deadlift")
    }
}
