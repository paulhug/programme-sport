package com.programmesport

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout

enum class HealthAutoResult {
    DONE,
    RETRY,
    BUSY,
    DISABLED,
    BLOCKED,
    THROTTLED,
}

/**
 * Only encrypted staging is written here. Confirmed journal and prescriptions have no write path.
 */
class HealthAutoReader(
    private val gateway: HealthGateway,
    private val store: HealthAutoStore,
    private val pending: HealthSyncStore,
    private val snapshot: suspend () -> HealthJournalSnapshot,
    private val gate: Mutex,
) {
    private val mutableCompleted = MutableStateFlow(0L)
    val completed = mutableCompleted.asStateFlow()

    suspend fun run(
        generation: String,
        background: Boolean,
        now: Long,
        zone: String,
        force: Boolean = false,
    ): HealthAutoResult {
        if (!gate.tryLock()) return HealthAutoResult.BUSY
        try {
            val initial = store.load()
            val config = initial.config
            // A deliberate foreground read is independent from scheduling consent.
            val explicitForeground = force && !background
            if (
                (!config.enabled && !explicitForeground) ||
                    initial.generation != generation ||
                    (background && !config.background)
            )
                return HealthAutoResult.DISABLED
            config.validate()
            fun update(
                status: HealthAutoStatus,
                success: Boolean = false,
                count: Int = initial.pendingCount,
                recordAttempt: Boolean = true,
            ) {
                val current = store.load()
                if (current.generation == generation)
                    store.save(
                        generation,
                        current.copy(
                            status = status,
                            lastAttempt = if (recordAttempt) now else current.lastAttempt,
                            lastSuccess = if (success) now else current.lastSuccess,
                            pendingCount = count,
                        ),
                    )
            }
            fun ensureGeneration() {
                val current = store.load()
                if (current.generation != generation || (!current.config.enabled && !explicitForeground))
                    throw CancellationException("Consent changed")
            }
            suspend fun check(): HealthAccess {
                ensureGeneration()
                val access = gateway.access()
                // Access inspection can suspend while consent/configuration changes.
                // Revalidate its generation before this result may authorize a checkpoint write.
                ensureGeneration()
                if (access.availability != HealthAvailability.AVAILABLE)
                    throw HealthServiceUnavailable()
                if (
                    !access.granted.containsAll(config.categories) ||
                        (background && (!access.backgroundAvailable || !access.backgroundGranted))
                )
                    throw SecurityException()
                return access
            }
            try {
                return withTimeout(180_000) {
                    val access = check()
                    // Check permissions even when throttled or awaiting confirmation.
                    val sync = HealthSynchronizer(gateway, pending)
                    val checkpoint = sync.pending(access.granted)
                    val state = checkpoint.state
                    if (
                        state.visiblePendingCount > 0 &&
                            state.checkedAt != null &&
                            state.checkedAt == state.window?.until
                    ) {
                        update(
                            HealthAutoStatus.NEEDS_REVIEW,
                            count = state.visiblePendingCount,
                            recordAttempt = false,
                        )
                        return@withTimeout HealthAutoResult.DONE
                    }
                    val elapsed = initial.lastAttempt?.let { now - it }
                    // A denied permission or missing provider is not a completed read.
                    // Once check() succeeds again, lifecycle recovery must run immediately.
                    if (
                        !force &&
                            initial.status !in
                                setOf(
                                    HealthAutoStatus.READING,
                                    HealthAutoStatus.INTERRUPTED,
                                    HealthAutoStatus.RETRY,
                                    HealthAutoStatus.PERMISSION_REQUIRED,
                                    HealthAutoStatus.UNAVAILABLE,
                                ) &&
                            elapsed != null &&
                            elapsed in 0 until 15 * 60_000
                    )
                        return@withTimeout HealthAutoResult.THROTTLED
                    update(HealthAutoStatus.READING)
                    val guarded =
                        object : HealthGateway by gateway {
                            override suspend fun read(
                                categories: Set<HealthCategory>,
                                window: HealthWindow,
                            ): HealthReadResult {
                                check()
                                return gateway.read(categories, window)
                            }

                            override suspend fun changesToken(category: HealthCategory): String {
                                check()
                                return gateway.changesToken(category)
                            }

                            override suspend fun changes(
                                category: HealthCategory,
                                token: String,
                                window: HealthWindow,
                                knownSources: Set<String>,
                            ): HealthChangesPage {
                                check()
                                return gateway.changes(category, token, window, knownSources)
                            }
                        }
                    val checkedStore =
                        object : HealthSyncStore by pending {
                            override suspend fun save(
                                expectedRevision: String,
                                state: HealthSyncState,
                            ): HealthSyncCheckpoint {
                                check()
                                return pending.save(expectedRevision, state)
                            }
                        }
                    val (read, _) =
                        HealthSynchronizer(guarded, checkedStore)
                            .collect(
                                config.categories,
                                HealthWindow.recent(config.days, now, zone),
                                snapshot(),
                            )
                    check()
                    val count = read.state.visiblePendingCount
                    update(
                        if (count == 0) HealthAutoStatus.NO_CHANGES
                        else HealthAutoStatus.PREVIEW_READY,
                        success = true,
                        count = count,
                    )
                    HealthAutoResult.DONE
                }
            } catch (_: SecurityException) {
                update(HealthAutoStatus.PERMISSION_REQUIRED)
                // A revoked category's unconfirmed data is removed; confirmed history stays local.
                try {
                    ensureGeneration()
                    val access = gateway.access()
                    // Recovery must not clear another configuration’s pending preview.
                    ensureGeneration()
                    if (access.availability != HealthAvailability.AVAILABLE) {
                        update(HealthAutoStatus.UNAVAILABLE)
                        return HealthAutoResult.RETRY
                    }
                    HealthSynchronizer(gateway, pending).pending(access.granted)
                } catch (e: Exception) {
                    if (e is CancellationException && e !is TimeoutCancellationException) throw e
                    // A failed permission recheck or checkpoint cleanup is not a
                    // completed block. Preserve pending data and retry recovery.
                    return HealthAutoResult.RETRY
                }
                return HealthAutoResult.BLOCKED
            } catch (_: HealthServiceUnavailable) {
                update(HealthAutoStatus.UNAVAILABLE)
                return HealthAutoResult.RETRY
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) {
                    update(HealthAutoStatus.INTERRUPTED)
                    throw e
                }
                update(HealthAutoStatus.RETRY)
                return HealthAutoResult.RETRY
            }
        } finally {
            gate.unlock()
            mutableCompleted.update { it + 1 }
        }
    }

    private class HealthServiceUnavailable : Exception()
}
