package com.programmesport.adaptive

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Separate diagnostic bench: never modifies or replaces a native acceptance collector.
 * Decoded synthetic journal and warm public resource, no MainActivity/repository/reset.
 * V2 measures the actual facts host, including its Default atlas handoff. It is NOT
 * directly comparable to the old V1 direct-warm-SelfWorld path (711/924 ms reports).
 * Semantics are observed upper bounds; hardware callbacks are actual commit timestamps.
 * Details depend on both geometry and the minimal frame: NOT a geometry compile timer.
 */
@RunWith(AndroidJUnit4::class)
class NativeDigitalBodyC14PhasesDeviceTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun identicalWarmOpenKnownReadingsAndRegionHistory() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        check(args.getString("class") == SELECTOR && args.getString("nativeBodyC14Phases") == CONTRACT &&
            args.getString(NativeDigitalBodyC14DeviceTest.OPT_IN) == NativeDigitalBodyC14DeviceTest.VALUE)
        requireNativeD20Fixture() // Existing app/test/source/marker/signature admission, before any preparation.
        val receipt = BodyC14PhaseReceipt(args.getString("nativeSourceSha").orEmpty(), SystemClock::elapsedRealtimeNanos)
        val world = nativeDigitalBodyC14World()
        check(world.activities.size == 74 && world.sessions.size == 74 && world.activities.sumOf { it.sets.size } == 220)
        // Decode the same immutable synthetic fixture BEFORE the action anchor, just
        // as production receives already decoded Snapshot facts. No private store.
        val snapshot=Snapshot(buildList {
            add(Entry("SYNTHETIC-settings","preferences","settings",world.now,world.now,"UTC",
                Codec.json.encodeToString(Settings(timeZoneId=world.zone.id,assistantHealthAccess=world.healthAllowed))))
            world.activities.forEach {add(Entry("SYNTHETIC-activity-${it.id}",it.id,"activity",it.at,it.at,"UTC",Codec.json.encodeToString(it)))}
            world.sessions.forEach {add(Entry("SYNTHETIC-session-${it.id}",it.id,"session",it.started,it.started,"UTC",Codec.json.encodeToString(it)))}
        },true)
        val readAtlas={requireNotNull(world.anatomy)}
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        val autoAdvance = compose.mainClock.autoAdvance
        fun exists(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        var regionTicket:BodyC14PhaseReceipt.Ticket?=null
        lateinit var openTicket:BodyC14PhaseReceipt.Ticket
        fun witness(image: BodyFirstImage) {
            check(image.frame.hardwareCommitted && image.frame.silhouette && !image.detailsComposed)
            val isRegion = image.region != null // Identity is discarded immediately, never retained in ledger/output.
            val ticket=if(isRegion)checkNotNull(regionTicket) else openTicket
            receipt.observe(ticket,if (isRegion) BodyC14PhaseReceipt.Phase.REGION_MINIMAL_HARDWARE_COMMIT
                else BodyC14PhaseReceipt.Phase.OPEN_MINIMAL_HARDWARE_COMMIT, image.frame.committedElapsedNs)
            receipt.draw(ticket, image.frame.drawStartedNs, image.frame.drawFinishedNs)
        }
        try {
            compose.mainClock.autoAdvance = false
            openTicket=receipt.beginOpen()
            scenario.onActivity { activity -> activity.setContent { MaterialTheme {
                var region by remember { mutableStateOf<String?>(null) }
                val facts=rememberBodyFactsRead(snapshot,requireNotNull(world.pack),now={world.now},readAnatomy=readAtlas)
                CompositionLocalProvider(LocalBodyAnatomyPending provides facts.anatomyPending) {
                    DigitalBody2027(facts.world, region, { region = it }, {}, onFirstImage = ::witness, openPlan = {})
                }
            } } }
            compose.waitUntil(30_000) {
                compose.mainClock.advanceTimeByFrame()
                // Never wait for body-details before observing already known journal readings.
                if (exists("body-known-facts") || exists("body-summary") || exists("body-empty"))
                    receipt.observe(openTicket,BodyC14PhaseReceipt.Phase.OPEN_KNOWN_FACTS_SEMANTICS)
                if (exists("body-details")) receipt.observe(openTicket,BodyC14PhaseReceipt.Phase.OPEN_INTERACTIVE_DETAILS_SEMANTICS)
                val phases = receipt.snapshot()
                BodyC14PhaseReceipt.Phase.OPEN_KNOWN_FACTS_SEMANTICS in phases &&
                    BodyC14PhaseReceipt.Phase.OPEN_INTERACTIVE_DETAILS_SEMANTICS in phases &&
                    BodyC14PhaseReceipt.Phase.OPEN_MINIMAL_HARDWARE_COMMIT in phases
            }
            // No layer replay, no planning completion, same canonical visible row and actual touch handler.
            compose.mainClock.autoAdvance = true
            val tags = requireNotNull(world.anatomy).taxonomy.broadRegions.map { "body-region-${it.id.value}" }.toSet()
            val row = SemanticsMatcher("canonical region button") { node ->
                node.config.getOrElseNullable(SemanticsProperties.TestTag) { null } in tags &&
                    node.config.getOrElseNullable(SemanticsProperties.Role) { null } == Role.Button
            } and hasClickAction()
            compose.onNodeWithTag("digital-body").performScrollToNode(row)
            val target = compose.onAllNodes(row, useUnmergedTree = true).onFirst()
            target.performScrollTo()
            compose.waitForIdle() // Scroll preparation explicitly outside measured region gesture.
            compose.mainClock.autoAdvance = false
            regionTicket=receipt.beginRegion()
            target.performTouchInput { click() }
            compose.waitUntil(30_000) {
                compose.mainClock.advanceTimeByFrame()
                if (exists("region-exposure")) receipt.observe(checkNotNull(regionTicket),BodyC14PhaseReceipt.Phase.REGION_HISTORY_SEMANTICS)
                receipt.complete()
            }
            check(!exists("digital-body-error") && exists("region-sheet"))
        } finally {
            compose.mainClock.autoAdvance = autoAdvance
            scenario.close()
        }
        check(receipt.complete())
        // Emit only successful complete measurements. No exception text, region, dates, device or health facts.
        val rows = JSONArray()
        receipt.snapshot().forEach { (phase, duration) -> rows.put(JSONObject()
            .put("phase", phase.name).put("durationNs", duration).put("sourceSha", receipt.source)) }
        instrumentation.sendStatus(0, Bundle().apply { putString("bodyC14Phases", rows.toString()) })
    }
    companion object {
        const val CONTRACT = "known-facts-atlas-region-phases-v2"
        const val SELECTOR = "com.programmesport.adaptive.NativeDigitalBodyC14PhasesDeviceTest#identicalWarmOpenKnownReadingsAndRegionHistory"
    }
}
