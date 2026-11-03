package com.programmesport.adaptive

import com.programmesport.experience.outdoor.OfflineAltitudeStore
import com.programmesport.experience.outdoor.OutdoorUniverseStore
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import kotlinx.coroutines.CancellationException

/** Closed refusal codes: no private path or storage exception is part of the public message. */
internal enum class OutdoorLocalResetProblem { RECORDING_NOT_STOPPED, PURGE_INCOMPLETE }

internal class OutdoorLocalResetRefused(val problem: OutdoorLocalResetProblem, cause: Exception? = null) :
    IllegalStateException(problem.name, cause)

/** The application owns these stores independently from the SQLCipher journal and the map SDK cache. */
internal object OutdoorLocalDataReset {
    suspend fun purge(app: SportApplication, stopMapPreparation: suspend () -> Unit) = storageRefusal {
        app.outdoorRecordingForReset.purgeForLocalReset {
            stopMapPreparation()
            // In particular, guidance.purgeExpired must not run while resolving a lazy owner before admission.
            app.outdoorGuidance.purgeForLocalReset()
            app.outdoorUniverse.purgeLocalData()
            app.offlineAltitude.purgeLocalData()
        }
        // An unrecognized/pending file is preserved and reported, never silently counted as erased.
        if (hasStoredData(app)) throw OutdoorLocalResetRefused(OutdoorLocalResetProblem.PURGE_INCOMPLETE)
    }

    internal suspend fun purge(
        recording: OutdoorRecordingRuntime,
        guidance: OutdoorGuidanceRuntime,
        universe: OutdoorUniverseStore,
        altitude: OfflineAltitudeStore,
        stopMapPreparation: suspend () -> Unit,
    ) = storageRefusal {
        recording.purgeForLocalReset {
            // This callback is required: an in-flight relief response must finish/cancel before its grid is erased.
            stopMapPreparation()
            guidance.purgeForLocalReset()
            universe.purgeLocalData()
            altitude.purgeLocalData()
        }
    }

    private suspend fun storageRefusal(block:suspend ()->Unit) {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (refused: OutdoorLocalResetRefused) {
            throw refused
        } catch (failure: Exception) {
            throw OutdoorLocalResetRefused(OutdoorLocalResetProblem.PURGE_INCOMPLETE, failure)
        }
    }

    /** Native synthetic fixtures must acquire these stores before any reset. Never initializes a store or key. */
    fun hasStoredData(app: SportApplication): Boolean = STORES.any { name ->
        val path=java.io.File(app.noBackupFilesDir,name).toPath()
        val attributes=try { Files.readAttributes(path,BasicFileAttributes::class.java,LinkOption.NOFOLLOW_LINKS) }
            catch (_: NoSuchFileException) { return@any false }
        check(attributes.isDirectory && !attributes.isSymbolicLink) { "Outdoor store directory unavailable." }
        Files.newDirectoryStream(path).use { it.iterator().hasNext() }
    }

    private val STORES=listOf("outdoor-recordings","outdoor-guidance","outdoor-roadbooks","outdoor-universe","offline-altitude")
}
