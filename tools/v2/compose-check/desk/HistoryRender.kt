@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.programmesport.adaptive.*
import com.programmesport.experience.health.*
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.imageio.ImageIO

/** Historique long sur des cases SYNTHÉTIQUES (démonstration), au format de la synthèse de Work. */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val zone = ZoneId.of("Europe/Paris"); val today = LocalDate.of(2026, 10, 11)
    fun b(src: String, from: LocalDate, through: LocalDate, count: Long, mean: Int, lo: Int, hi: Int) =
        HistoryBucket(SeriesKey("resting_heart_rate", "bpm", src), if (src == "samsung") "Samsung Health" else "Health Connect", from, through, count,
            BigDecimal(mean.toLong() * count), BigDecimal(lo), BigDecimal(hi), BigDecimal(mean), Instant.parse("${through}T07:00:00Z"))
    val years = listOf(2019, 2020, 2021, 2022, 2024, 2025, 2026).map { y -> b("samsung", LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31), 320L, 63 - (y - 2019), 49 + (2026 - y) / 2, 74 - (y - 2019)) } +
        b("hc", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), 25, 52, 47, 58)
    val months = (1..12).filter { it != 7 }.map { m -> val d = LocalDate.of(2024, m, 1); b("samsung", d, d.plusMonths(1).minusDays(1), 26L, 58 + (m % 4), 50 + m % 3, 66 + m % 5) }
    var scene by mutableStateOf(HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", LocalDate.of(2019, 1, 1), today, HistoryResolution.YEAR, HistoryRead.Ready(years), null, today, zone)))
    var focus by mutableStateOf<Int?>(4)
    runSkikoComposeUiTest(DeskWindow.canvas(1100f), DeskWindow.density) {
        mainClock.autoAdvance = false
        fun shot(name: String) {
            repeat(30) { mainClock.advanceTimeByFrame() }
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png")); println("capture $name")
        }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context()) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface { HealthHistory2027(scene, focus, { focus = it }, {}, {}, {}, {}, {}, {}, {}) }
                }
            }
        }
        shot("h01-years")
        val all = Crumb("Tout l'historique", LocalDate.of(2019, 1, 1), today, HistoryResolution.YEAR)
        scene = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), HistoryResolution.MONTH,
            HistoryRead.Ready(months), null, today, zone), all); focus = 6
        shot("h02-months")
        scene = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", LocalDate.of(2019, 1, 1), today, HistoryResolution.YEAR, HistoryRead.Reading(184_250), null, today, zone)); focus = null
        shot("h03-reading")
    }
}
