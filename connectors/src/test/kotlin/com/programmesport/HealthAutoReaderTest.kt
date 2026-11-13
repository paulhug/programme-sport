package com.programmesport

import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Test

class HealthAutoReaderTest {
    @Test
    fun parkedUnselectedCategoryCannotBlockTheNextVisibleReviewForever() = runBlocking {
        val g = Gateway()
        g.access = g.access.copy(granted = setOf(category, HealthCategory.SLEEP))
        val a = AutoStore(config())
        val p = Pending()
        val sleep =
            HealthImport.observation(
                HealthCategory.SLEEP,
                "aggregate/SLEEP/UTC/2026-09-15",
                "sleep",
                7.0,
                "h",
                now - 86_400_000,
                "UTC",
                "watch",
                now - 1000,
            )
        p.value =
            HealthSyncCheckpoint(
                "0",
                HealthSyncState(
                    records = listOf(sleep),
                    selected = setOf(category),
                    window = HealthWindow.recent(7, now - 1000, "UTC"),
                    checkedAt = now - 1000,
                ),
            )
        assertEquals(HealthAutoResult.DONE, reader(g, a, p).run("enabled-1", false, now, "UTC"))
        assertEquals(1, g.reads)
        assertEquals(1, a.value.pendingCount)
        assertTrue(sleep in p.value.state.records)
        assertEquals(
            listOf(record),
            p.value.state.records.filter { it.category in p.value.state.selected },
        )
    }

    @Test fun returningToPendingReviewDoesNotInventANewProviderAttempt() = runBlocking {
        val g = Gateway(); val a = AutoStore(config()); val p = Pending()
        val reader = reader(g, a, p)
        assertEquals(HealthAutoResult.DONE, reader.run("enabled-1", false, now, "UTC"))
        val completed = a.value
        assertEquals(1, g.reads)
        assertEquals(HealthAutoResult.DONE, reader.run("enabled-1", false, now + 3 * 86_400_000, "UTC", force = true))
        assertEquals(1, g.reads)
        assertEquals(completed.lastAttempt, a.value.lastAttempt)
        assertEquals(completed.lastSuccess, a.value.lastSuccess)
        assertEquals(HealthAutoStatus.NEEDS_REVIEW, a.value.status)
        assertEquals(completed.pendingCount, a.value.pendingCount)
    }

    @Test
    fun consentChangedDuringTheFinalAccessInspectionCannotCommitTheOldPage() = runBlocking {
        val gateway = Gateway()
        val settings = AutoStore(config())
        val pending = Pending()
        val gate = Mutex()
        val accessEntered = CompletableDeferred<Unit>()
        val releaseAccess = CompletableDeferred<Unit>()
        gateway.onAccess = {
            if (gateway.reads > 0 && !accessEntered.isCompleted) {
                accessEntered.complete(Unit)
                releaseAccess.await()
            }
        }
        var cancelled = false
        val job = launch {
            try { reader(gateway, settings, pending, gate).run("enabled-1", true, now, "UTC") }
            catch (_: CancellationException) { cancelled = true }
        }
        try {
            withTimeout(5_000) { accessEntered.await() }
            val beforeRevocation = pending.value
            settings.value = HealthAutoState(generation = "disabled-2")
            releaseAccess.complete(Unit)
            withTimeout(5_000) { job.join() }
            assertTrue("The retired read must propagate cancellation", cancelled)
            assertEquals("No page or cursor may commit after consent changed during access inspection", beforeRevocation, pending.value)
            assertFalse(settings.value.config.enabled)
            assertEquals("disabled-2", settings.value.generation)
            assertNull(settings.value.lastSuccess)
            assertFalse("The checkpoint gate must be released", gate.isLocked)
            assertEquals(1, gateway.reads)
        } finally { releaseAccess.complete(Unit); job.cancelAndJoin() }
    }

    @Test
    fun consentChangedDuringPermissionRecoveryCannotDeleteTheNewGenerationsPreview() = runBlocking {
        val g = Gateway()
        val a = AutoStore(config())
        val p = Pending()
        val gate = Mutex()
        val r = reader(g, a, p, gate)
        assertEquals(HealthAutoResult.DONE, r.run("enabled-1", false, now, "UTC"))
        val preview = p.value
        val recoveryEntered = CompletableDeferred<Unit>()
        val releaseRecovery = CompletableDeferred<Unit>()
        g.access = HealthAccess(HealthAvailability.AVAILABLE)
        var calls = 0
        g.onAccess = {
            if (++calls == 2) {
                recoveryEntered.complete(Unit)
                releaseRecovery.await()
            }
        }
        var cancelled = false
        val job = launch {
            try { r.run("enabled-1", false, now + 1000, "UTC") }
            catch (_: CancellationException) { cancelled = true }
        }
        try {
            withTimeout(5_000) { recoveryEntered.await() }
            // Configuration can change while an automatic worker inspects Android permissions.
            a.value = config().copy(generation = "enabled-2")
            releaseRecovery.complete(Unit)
            withTimeout(5_000) { job.join() }
            assertEquals("The new generation keeps its unconfirmed preview", preview, p.value)
            assertTrue("The retired permission recovery must propagate cancellation", cancelled)
            assertEquals("enabled-2", a.value.generation)
            assertFalse(gate.isLocked)
            assertEquals(1, g.reads)
        } finally { releaseRecovery.complete(Unit); job.cancelAndJoin() }
    }

    private val now = Instant.parse("2026-09-16T12:00:00Z").toEpochMilli()
    private val category = HealthCategory.WEIGHT
    private val record =
        HealthImport.observation(
            category,
            "record/auto-weight",
            "weight",
            80.0,
            "kg",
            now - 1000,
            "UTC",
            "scale",
            now,
        )

    private class AutoStore(var value: HealthAutoState) : HealthAutoStore {
        override fun load() = value

        override fun save(expectedGeneration: String, state: HealthAutoState): Boolean {
            if (value.generation != expectedGeneration) return false
            value = state
            return true
        }
    }

    private class Pending : HealthSyncStore {
        var value = HealthSyncCheckpoint("0", HealthSyncState())
        var writes = 0
        var onLoad: suspend () -> Unit = {}
        var onSave: suspend () -> Unit = {}

        override suspend fun load(): HealthSyncCheckpoint {
            onLoad()
            return value
        }

        override suspend fun save(
            expectedRevision: String,
            state: HealthSyncState,
        ): HealthSyncCheckpoint {
            onSave()
            require(value.revision == expectedRevision)
            value = HealthSyncCheckpoint((++writes).toString(), state)
            return value
        }

        override suspend fun clear() {
            value = HealthSyncCheckpoint((++writes).toString(), HealthSyncState())
        }
    }

    private inner class Gateway : HealthGateway {
        var access = HealthAccess(HealthAvailability.AVAILABLE, setOf(category), true, true)
        var reads = 0
        var onRead: suspend () -> Unit = {}
        var onAccess: suspend () -> Unit = {}

        override suspend fun access(): HealthAccess {
            onAccess()
            return access
        }

        override suspend fun read(
            categories: Set<HealthCategory>,
            window: HealthWindow,
        ): HealthReadResult {
            reads++
            onRead()
            return HealthReadResult(listOf(record))
        }

        override suspend fun changesToken(category: HealthCategory) = "initial-token"

        override suspend fun changes(
            category: HealthCategory,
            token: String,
            window: HealthWindow,
            knownSources: Set<String>,
        ) = HealthChangesPage(emptyList(), "next-token", false)

        override suspend fun disconnect() {
            access = HealthAccess(HealthAvailability.AVAILABLE)
        }
    }

    private fun config() =
        HealthAutoState(
            generation = "enabled-1",
            config = HealthAutoConfig(true, true, setOf(category)),
        )

    private fun reader(g: Gateway, a: AutoStore, p: Pending, gate: Mutex = Mutex()) =
        HealthAutoReader(g, a, p, { HealthJournalSnapshot(emptyList()) }, gate)

    @Test
    fun offOrStaleWorkNeverReads() = runBlocking {
        val g = Gateway()
        val a = AutoStore(HealthAutoState())
        val p = Pending()
        val r = reader(g, a, p)
        assertEquals(HealthAutoResult.DISABLED, r.run("initial", true, now, "UTC"))
        a.value = config()
        assertEquals(HealthAutoResult.DISABLED, r.run("old", true, now, "UTC"))
        assertEquals(0, g.reads)
        assertEquals(0, p.writes)
    }

    @Test
    fun explicitForegroundReadWorksWithAutomaticOffWithoutEnablingScheduledReads() = runBlocking {
        val g = Gateway()
        val disabled = config().copy(
            config = HealthAutoConfig(false, false, setOf(category)),
            status = HealthAutoStatus.DISABLED,
        )
        val a = AutoStore(disabled)
        val p = Pending()
        val r = reader(g, a, p)

        // SyncHub READ_NOW -> controller.readNow() uses this exact foreground/force call.
        assertEquals(HealthAutoResult.DONE, r.run(disabled.generation, false, now, "UTC", force = true))
        assertEquals(1, g.reads)
        assertEquals(listOf(record), p.value.state.records)
        assertEquals(disabled.config, a.value.config)
        assertEquals(disabled.generation, a.value.generation)
        assertFalse(a.value.config.enabled)
        assertFalse(a.value.config.background)
        assertEquals(now, a.value.lastSuccess)
        val staged = p.value

        assertEquals(HealthAutoResult.DISABLED, r.run(disabled.generation, true, now, "UTC", force = true))
        assertEquals(HealthAutoResult.DISABLED, r.run(disabled.generation, false, now, "UTC"))
        assertEquals(HealthAutoResult.DISABLED, r.run("retired-generation", false, now, "UTC", force = true))
        assertEquals(1, g.reads)
        assertEquals(staged, p.value)
    }

    @Test
    fun backgroundNeedsBothSeparateConsentsAndEveryChosenCategory() = runBlocking {
        for (access in
            listOf(
                HealthAccess(HealthAvailability.AVAILABLE, setOf(category)),
                HealthAccess(HealthAvailability.AVAILABLE, setOf(category), true, false),
                HealthAccess(HealthAvailability.AVAILABLE, emptySet(), true, true),
            )) {
            val g = Gateway().also { it.access = access }
            val a = AutoStore(config())
            val p = Pending()
            assertEquals(
                HealthAutoResult.BLOCKED,
                reader(g, a, p).run("enabled-1", true, now, "UTC"),
            )
            assertEquals(0, g.reads)
            assertEquals(HealthAutoStatus.PERMISSION_REQUIRED, a.value.status)
        }
        val g = Gateway()
        val a = AutoStore(config().copy(config = HealthAutoConfig(true, false, setOf(category))))
        assertEquals(
            HealthAutoResult.DISABLED,
            reader(g, a, Pending()).run("enabled-1", true, now, "UTC"),
        )
        assertEquals(0, g.reads)
    }

    @Test
    fun foregroundFallbackStagesOnceAndKeepsAnExistingReviewUntouched() = runBlocking {
        val g =
            Gateway().also {
                it.access = HealthAccess(HealthAvailability.AVAILABLE, setOf(category))
            }
        val a = AutoStore(config())
        val p = Pending()
        val r = reader(g, a, p)
        assertEquals(HealthAutoResult.DONE, r.run("enabled-1", false, now, "UTC"))
        assertEquals(listOf(record), p.value.state.records)
        assertEquals(now, a.value.lastSuccess)
        val checkpoint = p.value
        assertEquals(
            HealthAutoResult.DONE,
            r.run("enabled-1", false, now + 86_400_000, "UTC", true),
        )
        assertEquals(checkpoint, p.value)
        assertEquals(1, g.reads)
        assertEquals(HealthAutoStatus.NEEDS_REVIEW, a.value.status)
    }

    @Test
    fun permissionRemovedDuringReadCannotCommitTheResponse() = runBlocking {
        val g = Gateway()
        val a = AutoStore(config())
        val p = Pending()
        g.onRead = { g.access = HealthAccess(HealthAvailability.AVAILABLE) }
        assertEquals(HealthAutoResult.BLOCKED, reader(g, a, p).run("enabled-1", true, now, "UTC"))
        assertTrue(p.value.state.records.isEmpty())
        assertNull(a.value.lastSuccess)
    }

    @Test
    fun consentChangeDuringReadCannotRestoreOldSettingsOrSaveResponse() = runBlocking {
        val g = Gateway()
        val a = AutoStore(config())
        val p = Pending()
        g.onRead = { a.value = HealthAutoState(generation = "disabled-2") }
        try {
            reader(g, a, p).run("enabled-1", true, now, "UTC")
            fail("Expected cancellation")
        } catch (_: CancellationException) {}
        assertFalse(a.value.config.enabled)
        assertEquals("disabled-2", a.value.generation)
        assertTrue(p.value.state.records.isEmpty())
    }

    @Test
    fun failureResumesWithoutDroppingPendingOrMovingCursorAlone() = runBlocking {
        val g = Gateway()
        val a = AutoStore(config())
        val p = Pending()
        val r = reader(g, a, p)
        g.onRead = { throw java.io.IOException("synthetic") }
        assertEquals(HealthAutoResult.RETRY, r.run("enabled-1", true, now, "UTC"))
        assertTrue(p.value.state.cursors.isEmpty())
        assertNull(a.value.lastSuccess)
        g.onRead = {}
        assertEquals(HealthAutoResult.DONE, r.run("enabled-1", true, now + 60_000, "UTC"))
        assertEquals(1, p.value.state.records.size)
    }

    @Test
    fun busyManualImportCannotBeOverlappedByAutomaticRead() = runBlocking {
        val gate = Mutex(locked = true)
        val g = Gateway()
        val a = AutoStore(config())
        val p = Pending()
        assertEquals(
            HealthAutoResult.BUSY,
            reader(g, a, p, gate).run("enabled-1", true, now, "UTC"),
        )
        assertEquals(0, g.reads)
        assertEquals(0, p.writes)
        gate.unlock()
    }

    @Test
    fun restoredPermissionResumesWithoutWaitingForTheSuccessThrottle() = runBlocking {
        restoredAccessResumes(HealthAccess(HealthAvailability.AVAILABLE), HealthAutoResult.BLOCKED)
    }

    @Test
    fun restoredProviderResumesWithoutWaitingForTheSuccessThrottle() = runBlocking {
        restoredAccessResumes(HealthAccess(HealthAvailability.UNAVAILABLE), HealthAutoResult.RETRY)
    }

    private suspend fun restoredAccessResumes(blockedAccess: HealthAccess, expected: HealthAutoResult) {
        val g = Gateway().also { it.access = blockedAccess }
        val a = AutoStore(config())
        val p = Pending()
        val r = reader(g, a, p)
        assertEquals(expected, r.run("enabled-1", false, now, "UTC"))
        assertEquals(0, g.reads)
        assertNull(a.value.lastSuccess)
        assertTrue(p.value.state.records.isEmpty())

        g.access = HealthAccess(HealthAvailability.AVAILABLE, setOf(category), true, true)
        // The lifecycle return uses force=false. A rejected attempt must not hide
        // recovery for fifteen minutes after the actual permission/provider returns.
        assertEquals(HealthAutoResult.DONE, r.run("enabled-1", false, now + 1000, "UTC"))
        assertEquals(1, g.reads)
        assertEquals(listOf(record), p.value.state.records)
        assertEquals(now + 1000, a.value.lastSuccess)
    }

    @Test
    fun providerDisappearingDuringPermissionRecoveryRemainsRetryable() = runBlocking {
        val g = Gateway()
        val a = AutoStore(config())
        val p = Pending()
        val r = reader(g, a, p)
        // First preserve a real unconfirmed page, then revoke permission.
        assertEquals(HealthAutoResult.DONE, r.run("enabled-1", false, now, "UTC"))
        val checkpoint = p.value
        g.access = HealthAccess(HealthAvailability.AVAILABLE)
        var calls = 0
        g.onAccess = {
            if (++calls == 2) g.access = HealthAccess(HealthAvailability.UNAVAILABLE)
        }
        assertEquals(HealthAutoResult.RETRY, r.run("enabled-1", false, now + 1000, "UTC"))
        assertEquals(HealthAutoStatus.UNAVAILABLE, a.value.status)
        assertEquals(checkpoint, p.value)
        assertEquals(1, g.reads)
        // Once the provider returns, known revoked categories are really removed.
        g.onAccess = {}
        g.access = HealthAccess(HealthAvailability.AVAILABLE)
        assertEquals(HealthAutoResult.BLOCKED, r.run("enabled-1", false, now + 2000, "UTC"))
        assertTrue(p.value.state.records.isEmpty())
        assertEquals(1, g.reads)
        g.access = HealthAccess(HealthAvailability.AVAILABLE, setOf(category), true, true)
        assertEquals(HealthAutoResult.DONE, r.run("enabled-1", false, now + 3000, "UTC"))
        assertEquals(listOf(record), p.value.state.records)
        assertEquals(2, g.reads)
    }

    @Test
    fun failedPermissionRecheckKeepsCheckpointAndReleasesTheReaderForRecovery() = runBlocking {
        val g = Gateway()
        val a = AutoStore(config())
        val p = Pending()
        val r = reader(g, a, p)
        assertEquals(HealthAutoResult.DONE, r.run("enabled-1", false, now, "UTC"))
        val checkpoint = p.value
        val success = a.value.lastSuccess
        g.access = HealthAccess(HealthAvailability.AVAILABLE)
        var calls = 0
        g.onAccess = { if (++calls == 2) throw java.io.IOException("provider unavailable") }
        assertEquals(HealthAutoResult.RETRY, r.run("enabled-1", false, now + 1000, "UTC"))
        assertEquals(HealthAutoStatus.PERMISSION_REQUIRED, a.value.status)
        assertEquals(checkpoint, p.value)
        assertEquals(success, a.value.lastSuccess)
        assertEquals(1, g.reads)
        g.onAccess = {}
        assertEquals(HealthAutoResult.BLOCKED, r.run("enabled-1", false, now + 2000, "UTC"))
        assertTrue(p.value.state.records.isEmpty())
        assertEquals(3L, r.completed.value)
    }

    @Test
    fun cancellationDuringPermissionRecheckStillPropagatesAndReleasesTheGate() = runBlocking {
        val g = Gateway().also { it.access = HealthAccess(HealthAvailability.AVAILABLE) }
        val a = AutoStore(config())
        val p = Pending()
        val gate = Mutex()
        val r = reader(g, a, p, gate)
        var calls = 0
        g.onAccess = { if (++calls == 2) throw CancellationException("cancelled recovery") }
        try {
            r.run("enabled-1", false, now, "UTC")
            fail("Cancellation must propagate")
        } catch (_: CancellationException) {}
        assertFalse(gate.isLocked)
        assertEquals(0, p.writes)
        assertEquals(0, g.reads)
        assertEquals(1L, r.completed.value)
    }

    @Test
    fun failedRevokedCategoryCheckpointCleanupRemainsRetryableWithoutLosingItsPage() = runBlocking {
        for (failureAt in listOf("load", "save")) {
            val g = Gateway()
            val a = AutoStore(config())
            val p = Pending()
            val r = reader(g, a, p)
            assertEquals(HealthAutoResult.DONE, r.run("enabled-1", false, now, "UTC"))
            val checkpoint = p.value
            val success = a.value.lastSuccess
            g.access = HealthAccess(HealthAvailability.AVAILABLE)
            if (failureAt == "load") p.onLoad = { throw java.io.IOException("checkpoint load") }
            else p.onSave = { throw java.io.IOException("checkpoint save") }
            assertEquals(failureAt, HealthAutoResult.RETRY, r.run("enabled-1", false, now + 1000, "UTC"))
            assertEquals(checkpoint, p.value)
            assertEquals(success, a.value.lastSuccess)
            assertEquals(HealthAutoStatus.PERMISSION_REQUIRED, a.value.status)
            assertEquals(1, g.reads)
            p.onLoad = {}; p.onSave = {}
            assertEquals(HealthAutoResult.BLOCKED, r.run("enabled-1", false, now + 2000, "UTC"))
            assertTrue(p.value.state.records.isEmpty())
            assertEquals(1, g.reads)
        }
    }

    @Test
    fun cancellationDuringRevokedCategoryCheckpointSavePropagatesWithoutMutatingThePage() = runBlocking {
        val g = Gateway()
        val a = AutoStore(config())
        val p = Pending()
        val gate = Mutex()
        val r = reader(g, a, p, gate)
        assertEquals(HealthAutoResult.DONE, r.run("enabled-1", false, now, "UTC"))
        val checkpoint = p.value
        g.access = HealthAccess(HealthAvailability.AVAILABLE)
        p.onSave = { throw CancellationException("cancelled checkpoint save") }
        try {
            r.run("enabled-1", false, now + 1000, "UTC")
            fail("Checkpoint cancellation must propagate")
        } catch (_: CancellationException) {}
        assertEquals(checkpoint, p.value)
        assertFalse(gate.isLocked)
        assertEquals(2L, r.completed.value)
        assertEquals(1, g.reads)
        p.onSave = {}
        assertEquals(HealthAutoResult.BLOCKED, r.run("enabled-1", false, now + 2000, "UTC"))
        assertTrue(p.value.state.records.isEmpty())
    }

    @Test
    fun providerOwnedTimeoutDuringPermissionRecheckUsesTheSameRetryAsInitialAccess() = runBlocking {
        for (timeoutAt in listOf(1, 2)) {
            val g = Gateway().also { it.access = HealthAccess(HealthAvailability.AVAILABLE) }
            val a = AutoStore(config())
            val p = Pending()
            val gate = Mutex()
            val r = reader(g, a, p, gate)
            var calls = 0
            g.onAccess = {
                if (++calls == timeoutAt) withTimeout(1) { awaitCancellation() }
            }
            assertEquals(HealthAutoResult.RETRY, r.run("enabled-1", false, now, "UTC"))
            assertFalse(gate.isLocked)
            assertEquals(0, g.reads)
            assertEquals(0, p.writes)
            assertNull(a.value.lastSuccess)
            // The next lifecycle attempt still reaches permission recovery immediately.
            g.onAccess = {}
            assertEquals(HealthAutoResult.BLOCKED, r.run("enabled-1", false, now + 1000, "UTC"))
        }
    }

    @Test
    fun rapidLifecycleTriggersAreThrottledButExplicitRetryWorks() = runBlocking {
        val g = Gateway()
        val a =
            AutoStore(config().copy(status = HealthAutoStatus.NO_CHANGES, lastAttempt = now - 1000))
        val p = Pending()
        val r = reader(g, a, p)
        assertEquals(HealthAutoResult.THROTTLED, r.run("enabled-1", true, now, "UTC"))
        assertEquals(0, g.reads)
        assertEquals(HealthAutoResult.DONE, r.run("enabled-1", false, now, "UTC", true))
    }
    @Test fun aRetiredInitialPendingCleanupCannotDeleteAnotherSelectionsUnconfirmedCategory()=runBlocking {
        val g=Gateway();val a=AutoStore(config());val p=Pending()
        val sleep=HealthImport.observation(HealthCategory.SLEEP,"aggregate/SLEEP/UTC/2026-09-15",
            "sleep",7.0,"h",now-86400000,"UTC","watch",now-1000)
        p.value=HealthSyncCheckpoint("synthetic-preview",HealthSyncState(records=listOf(sleep),selected=setOf(HealthCategory.SLEEP)))
        val before=p.value
        p.onLoad={a.value=config().copy(generation="new-selection",config=config().config.copy(categories=setOf(HealthCategory.SLEEP)))}
        val failure=runCatching {reader(g,a,p).run("enabled-1",false,now,"UTC")}.exceptionOrNull()
        assertTrue(failure.toString(),failure is CancellationException)
        assertEquals(before,p.value);assertEquals(0,p.writes);assertEquals(0,g.reads)
        assertEquals("new-selection",a.value.generation)
    }

    @Test fun aRetiredPermissionRecoveryCannotCleanPendingAfterItsStoreLoadSuspends()=runBlocking {
        val g=Gateway();val a=AutoStore(config());val p=Pending()
        p.value=HealthSyncCheckpoint("synthetic-preview",HealthSyncState(records=listOf(record),selected=setOf(category)))
        val before=p.value
        g.access=HealthAccess(HealthAvailability.AVAILABLE,emptySet(),true,true)
        p.onLoad={a.value=HealthAutoState(generation="disabled-after-load")}
        val failure=runCatching {reader(g,a,p).run("enabled-1",true,now,"UTC")}.exceptionOrNull()
        assertTrue(failure.toString(),failure is CancellationException)
        assertEquals(before,p.value);assertEquals(0,p.writes);assertEquals(0,g.reads)
        assertEquals("disabled-after-load",a.value.generation)
    }

    @Test fun midnightZoneChangeAndClockRollbackDuringTheProviderReadNeverPublishTheOldWindow()=runBlocking {
        val scenarios=listOf((now+86400000) to "UTC",now to "America/New_York",(now-1000) to "UTC")
        for(after in scenarios) {
            val g=Gateway();val a=AutoStore(config());val p=Pending()
            var clock=now to "UTC"
            g.onRead={clock=after}
            val r=HealthAutoReader(g,a,p,{HealthJournalSnapshot(emptyList())},Mutex(),civilClock={clock})
            val error=runCatching {r.run("enabled-1",true,now,"UTC")}.exceptionOrNull()
            assertTrue(error.toString(),error is HealthAutoCalendarChanged)
            assertTrue(p.value.state.records.isEmpty());assertTrue(p.value.state.cursors.isEmpty())
            assertNull(a.value.lastSuccess);assertEquals(1,g.reads)
        }
    }

    @Test fun dstRepeatedHourKeepsItsActualCivilDayAndMayCompleteWithoutDuplicatingAWindow()=runBlocking {
        val before=Instant.parse("2026-11-01T05:30:00Z").toEpochMilli()
        var clock=before
        val a=AutoStore(config());val p=Pending()
        var reads=0
        val gateway=object:HealthGateway {
            override suspend fun access()=HealthAccess(HealthAvailability.AVAILABLE,setOf(category),true,true)
            override suspend fun changesToken(category:HealthCategory)="SYNTHETIC-reserved"
            override suspend fun read(categories:Set<HealthCategory>,window:HealthWindow):HealthReadResult {
                reads++
                assertEquals(before,window.until)
                assertEquals("America/New_York",window.zone)
                clock=Instant.parse("2026-11-01T06:30:00Z").toEpochMilli()
                return HealthReadResult(emptyList())
            }
            override suspend fun changes(category:HealthCategory,token:String,window:HealthWindow,knownSources:Set<String>)=
                HealthChangesPage(emptyList(),"SYNTHETIC-next",false)
            override suspend fun disconnect()=Unit
        }
        val r=HealthAutoReader(gateway,a,p,{HealthJournalSnapshot(emptyList())},Mutex(),civilClock={clock to "America/New_York"})
        assertEquals(HealthAutoResult.DONE,r.run("enabled-1",true,before,"America/New_York"))
        assertEquals(1,reads);assertEquals(before,a.value.lastSuccess)
        assertEquals(before,p.value.state.window?.until)
    }

}
