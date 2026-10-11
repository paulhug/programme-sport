@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.adaptive.*
import com.programmesport.experience.assistant.*
import java.io.File
import javax.imageio.ImageIO

/** Disponibilité de l'Assistant : bannières de trois phases et la feuille « Où en est le modèle » (faits de DÉMONSTRATION). */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val base = ReadinessFacts(enabled = true, modelTitle = "Gemma 4 E2B (2 Go)", filePresent = true)
    runSkikoComposeUiTest(DeskWindow.canvas(1300f), DeskWindow.density) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context()) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface {
                        Column(Modifier.fillMaxSize().padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ReadinessBanner(AssistantReadiness.scene(ReadinessFacts(enabled = true, modelTitle = null, filePresent = false)), {}) {}
                            ReadinessBanner(AssistantReadiness.scene(base.copy(preparing = true)), {}) {}
                            ReadinessBanner(AssistantReadiness.scene(base.copy(failure = "DEVICE_TOO_HOT")), {}) {}
                            ReadinessDetails(AssistantReadiness.scene(base.copy(installationVerified = true, engineAvailable = true, failure = "SYSTEM_MEMORY_LOW"))) {}
                            TurnOrigin(AssistantReadiness.turnOriginFr("DETERMINISTIC", "MODEL_NOT_INSTALLED")!!)
                        }
                    }
                }
            }
        }
        repeat(40) { mainClock.advanceTimeByFrame() }
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}assistant-readiness.png"))
        println("capture assistant-readiness")
    }
}
