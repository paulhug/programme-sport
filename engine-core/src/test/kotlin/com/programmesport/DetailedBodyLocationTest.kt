package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class DetailedBodyLocationTest {
    private val pack = ContentPack.load()
    private val now = 100000L
    private val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
    private fun pain(zone: String) = Pain("p", zone, "gauche", 3, 1000, "Effort", setOf("zone"))
    private fun input(p: Pain) = Input(emptyList(), emptyList(), listOf(p), pack.equipment, Settings(easyPace = 420))
    private fun step(id: String) = Step("s",id,Block.MAIN,1,reps=5,rest=60,instruction="Test",purpose="Test")

    @Test fun DetailedLowerLimbRestrictionsReachTheEngineAndDoNotBlockAnUnrelatedPushup() {
        for (zone in listOf("cuisse", "adducteurs", "ischios", "fessiers", "mollet", "tibia")) {
            val errors = engine.stepSafetyErrors(step("run"), input(pain(zone)), true)
            assertTrue("$zone: $errors", errors.any { it.startsWith("Restriction active") })
            assertFalse(zone, engine.stepSafetyErrors(step("pushup"), input(pain(zone)), true).any { it.startsWith("Restriction active") })
        }
        assertTrue(BodyLocation.affects("adducteurs", pack.exercises.single { it.id == "hip_adduction" }.zones))
    }

    @Test fun AllTenRunningTestsDeferForActiveAdductorsEvenWhenTheUserDidNotChooseARule() {
        val tests = pack.tests.filter { it.guided?.mode?.isRun == true }
        assertEquals(10, tests.size)
        assertTrue(tests.map { it.id }.containsAll(listOf("run_21k", "run_42k",
            "run_half_marathon_21097p5", "run_marathon_42195")))
        for (protocol in tests) {
            val p = pain("adducteurs").copy(rules=emptySet())
            val errors = BenchmarkPlanning(pack,now).errors(protocol,input(p),emptyList())
            assertTrue(protocol.name, errors.any { it.contains("Douleur active") && it.contains("adducteurs") })
        }
    }

    @Test fun ResolutionExpiryAndRulesKeepTheirExistingMeaning() {
        val p = pain("cuisse")
        for (released in listOf(p.copy(status="resolved"),p.copy(until=now),p.copy(rules=emptySet()))) {
            assertFalse(engine.stepSafetyErrors(step("squat"),input(released),true).any { it.startsWith("Restriction active") })
        }
        assertTrue(engine.stepSafetyErrors(step("squat"),input(p.copy(status="recovering")),true).any { it.startsWith("Restriction active") })
        assertEquals(listOf("Effort interrompu : signal d’alerte actif."),engine.stepSafetyErrors(step("pushup"),input(p.copy(redFlag=true)),true))
    }

    @Test fun OldZoneIdsAndLabelsRoundTripWithoutReinterpretingTheirLocation() {
        val old=pain("hanche").copy(bodyView=null)
        val saved=Codec.json.encodeToString(Pain.serializer(),old)
        val restored=Codec.json.decodeFromString(Pain.serializer(),saved)
        assertEquals(old,restored)
        assertEquals("Hanche · Gauche",BodyLocation.label(restored))
        assertFalse(BodyLocation.affects("hanche",setOf("epaule")))
        assertTrue(BodyLocation.affects("legacy",setOf("legacy")))
        // An unmapped legacy label is preserved, but an explicit zone restriction
        // now defers exercise until the location has been clarified.
        assertTrue(BodyLocation.affects("legacy",setOf("hanche")))
    }

    @Test fun DetailedTargetsCoverEveryNewZoneWithStableSidesAndNonOverlappingTouchAreas() {
        val spots=BodyLocation.views.keys.flatMap(BodyLocation::spots)
        assertTrue(spots.map { it.zone }.toSet().containsAll(BodyLocation.detailedZones))
        assertEquals(spots.size,spots.map { it.id }.distinct().size)
        for (view in BodyLocation.views.keys) {
            val visible=BodyLocation.spots(view).filter { it.zone in BodyLocation.detailedZones }
            for (a in visible) {
                assertTrue(a.x in 0f..1f && a.y in 0f..1f)
                if (a.side!="central") assertEquals(a.side=="gauche", (a.x > .5f)==(view=="front"))
                for (b in visible.filter { it.id != a.id })
                    assertTrue("${a.id}/${b.id}", kotlin.math.abs(a.x-b.x)*260 >= 48 || kotlin.math.abs(a.y-b.y)*560 >=48)
            }
        }
    }
}
