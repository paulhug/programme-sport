package com.programmesport

import com.programmesport.outing.OutingNotification
import com.programmesport.outing.SampleUse
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

/** Textes de notification. Horloge synthétique, pas une heure de passage réelle. */
class OutingNotificationTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val departure = ZonedDateTime.of(2026, 10, 18, 7, 42, 0, 0, paris).toInstant().toEpochMilli()

    private fun facts(
        samples: Int = 0,
        movingMs: Long = 0,
        distanceM: Double = 0.0,
        zone: ZoneId? = null,
        silent: Long? = null,
        last: SampleUse? = null,
        paused: Boolean = false,
        stop: OutingNotification.Stop = OutingNotification.Stop.NONE,
    ) = OutingNotification.Facts(
        outingId = "11111111-2222-3333-4444-555555555555",
        retainedSamples = samples,
        movingMs = movingMs,
        distanceM = distanceM,
        plannedM = 15_000.0,
        placeTitle = "Col de Guillestre",
        departureEpochMs = departure,
        departureZone = zone,
        silentForMs = silent,
        lastUse = last,
        paused = paused,
        stop = stop,
    )

    private fun visible(card: OutingNotification.Card) = listOfNotNull(card.title, card.text).joinToString("\n")

    private fun assertPrivate(card: OutingNotification.Card) {
        val shown = visible(card)
        assertFalse(shown.contains("Guillestre"))
        assertFalse(shown.contains("15"))
        assertFalse(shown.contains("11111111"))
        assertFalse(shown.contains("UTC"))
        assertFalse(shown.contains("Europe"))
        assertFalse(card.actions.map(OutingNotification::actionLabel).contains("Terminer"))
        assertFalse(card.actions.map(OutingNotification::actionLabel).contains("Reprendre"))
    }

    @Test fun measuredDistanceAndKnownDepartureAreShownWithoutThePlannedRoute() {
        val card = OutingNotification.card(facts(samples = 2, movingMs = 600_000, distanceM = 2_400.0, zone = paris))
        assertEquals(OutingNotification.TITLE_RECORDING, card.title)
        assertEquals("2,4 km mesurés · départ 07:42", card.text)
        assertEquals(listOf(OutingNotification.Action.PAUSE, OutingNotification.Action.OPEN), card.actions)
        assertPrivate(card)
        assertFalse(visible(card).contains("05:42"))
    }

    @Test fun unknownDistanceAndUnknownZoneStayBlank() {
        val none = OutingNotification.card(facts())
        assertNull(none.text)
        assertEquals(OutingNotification.TITLE_RECORDING, none.title)
        val one = OutingNotification.card(facts(samples = 1, movingMs = 0, distanceM = 4.0, zone = paris))
        assertEquals("départ 07:42", one.text)
        assertFalse(visible(one).contains("mesurés"))
        val noZone = OutingNotification.card(facts(samples = 4, movingMs = 120_000, distanceM = 850.0, zone = null))
        assertEquals("850 m mesurés", noZone.text)
        assertFalse(visible(noZone).contains("départ"))
        assertPrivate(noZone)
    }

    @Test fun pauseOffersOnlyOpenAndCannotResumeOrFinish() {
        val card = OutingNotification.card(facts(samples = 4, movingMs = 120_000, distanceM = 2_400.0, zone = paris, paused = true, silent = 120_000))
        assertEquals(OutingNotification.TITLE_PAUSED, card.title)
        assertEquals(OutingNotification.TEXT_PAUSED, card.text)
        assertEquals(listOf(OutingNotification.Action.OPEN), card.actions)
        assertPrivate(card)
        assertEquals(card.outingId, OutingNotification.openRequest(OutingNotification.OPEN_ACTION, card.outingId))
        assertNull(OutingNotification.openRequest("android.intent.action.MAIN", card.outingId))
        assertNull(OutingNotification.openRequest(OutingNotification.OPEN_ACTION, null))
    }

    @Test fun signalLossWaitsPastSixtySecondsAndDoesNotRepeatTheVibration() {
        val at30 = OutingNotification.card(facts(samples = 4, movingMs = 120_000, distanceM = 2_400.0, zone = paris, silent = 30_000))
        assertEquals(OutingNotification.Kind.RECORDING, at30.kind)
        assertFalse(visible(at30).contains("trou"))
        val at60 = OutingNotification.card(facts(samples = 4, movingMs = 120_000, distanceM = 2_400.0, silent = 60_000))
        assertEquals(OutingNotification.Kind.RECORDING, at60.kind)
        val lost = OutingNotification.card(facts(samples = 4, movingMs = 120_000, distanceM = 2_400.0, silent = 60_001))
        assertEquals(OutingNotification.Kind.SIGNAL_LOST, lost.kind)
        assertEquals(OutingNotification.TEXT_LOST, lost.text)
        assertPrivate(lost)
        assertFalse(OutingNotification.shouldVibrate(wasLost = false, nowLost = false, vibrationAllowed = true))
        assertTrue(OutingNotification.shouldVibrate(wasLost = false, nowLost = true, vibrationAllowed = true))
        assertFalse(OutingNotification.shouldVibrate(wasLost = true, nowLost = true, vibrationAllowed = true))
        assertFalse(OutingNotification.shouldVibrate(wasLost = false, nowLost = true, vibrationAllowed = false))
        val back = OutingNotification.card(facts(samples = 5, movingMs = 130_000, distanceM = 2_450.0, zone = paris, silent = 0, last = SampleUse.ACCEPTED))
        assertEquals(OutingNotification.Kind.RECORDING, back.kind)
        assertFalse(OutingNotification.shouldVibrate(wasLost = true, nowLost = false, vibrationAllowed = true))
        assertTrue(OutingNotification.shouldPublish(0, 1_000, lost, back))
    }

    @Test fun accuracyPermissionAndServiceStopAreNotASignalLoss() {
        val coarse = OutingNotification.card(facts(samples = 4, movingMs = 10_000, distanceM = 40.0, silent = 1_000, last = SampleUse.LOW_ACCURACY))
        assertEquals(OutingNotification.Kind.LOW_ACCURACY, coarse.kind)
        assertEquals(OutingNotification.TEXT_ACCURACY, coarse.text)
        assertFalse(OutingNotification.shouldVibrate(false, false, true))
        val denied = OutingNotification.card(facts(stop = OutingNotification.Stop.PERMISSION, silent = 90_000))
        val dead = OutingNotification.card(facts(stop = OutingNotification.Stop.SERVICE, silent = 90_000))
        assertEquals(OutingNotification.TEXT_PERMISSION, denied.title)
        assertEquals(OutingNotification.TEXT_SERVICE, dead.title)
        assertNotEquals(denied.title, OutingNotification.TEXT_LOST)
        assertNotEquals(dead.title, OutingNotification.TEXT_LOST)
        assertNotEquals(coarse.text, OutingNotification.TEXT_LOST)
        assertFalse(OutingNotification.TEXT_NOTIFICATIONS_OFF.contains("trou"))
        assertPrivate(coarse); assertPrivate(denied); assertPrivate(dead)
    }

    @Test fun ordinaryDistanceWaitsThirtySecondsAndAStateChangeDoesNot() {
        val first = OutingNotification.card(facts(samples = 2, movingMs = 20_000, distanceM = 2_400.0))
        val later = OutingNotification.card(facts(samples = 8, movingMs = 40_000, distanceM = 2_500.0))
        assertFalse(OutingNotification.shouldPublish(0, 10_000, first, later))
        assertTrue(OutingNotification.shouldPublish(0, 30_000, first, later))
        val blank = OutingNotification.card(facts(zone = paris))
        assertTrue(OutingNotification.shouldPublish(0, 1_000, blank, first))
        val lost = OutingNotification.card(facts(samples = 8, movingMs = 40_000, distanceM = 2_500.0, silent = 61_000))
        assertTrue(OutingNotification.shouldPublish(29_000, 30_000, later, lost))
        val paused = OutingNotification.card(facts(paused = true))
        assertTrue(OutingNotification.shouldPublish(30_000, 30_100, lost, paused))
        assertFalse(OutingNotification.shouldPublish(30_100, 40_000, paused, paused))
    }

    @Test fun buildingTheCardDoesNotGrowWithALongTrace() {
        val facts = facts(samples = 20_000, movingMs = 3_600_000, distanceM = 12_400.0, zone = paris)
        val start = System.nanoTime()
        var last = OutingNotification.card(facts)
        repeat(20_000) { last = OutingNotification.card(facts) }
        val ms = (System.nanoTime() - start) / 1_000_000.0
        println("NOTIFICATION_COST cards=20000 ms=$ms")
        assertEquals("12,4 km mesurés · départ 07:42", last.text)
        assertTrue(ms < 2_000.0)
    }
}
