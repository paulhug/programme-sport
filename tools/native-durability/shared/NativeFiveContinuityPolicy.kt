package com.programmesport.adaptive

/**
 * Closed selection for one interrupted writer and its independent reader.
 * This is read-only policy. The caller must also complete requireNativeD20Fixture()
 * inside NativeFixtureAdmission before accessing a repository, creating a directory,
 * changing preferences or scheduling any cleanup.
 */
internal object NativeFiveContinuityPolicy {
    const val SUITE = "com.programmesport.adaptive.NativeFiveProcessContinuityDeviceTest"
    const val WRITE = "writeNativeFiveStateBeforeActualProcessDeath"
    const val READ = "readNativeFiveStateAfterActualProcessDeath"
    const val OPT_IN = "nativeD20FiveContinuityFixture"
    const val RUN_ARGUMENT = "nativeFiveContinuityRun"

    enum class Phase { WRITE, READ }

    data class ProcessIdentity(val pid: Int, val startElapsedMs: Long)

    /** Only the already committed, bounded checkpoint may supply these values. */
    data class Checkpoint(
        val source: String,
        val run: String,
        val suite: String,
        val writerMethod: String,
        val readerMethod: String,
        val phase: String,
        val synthetic: Boolean,
        val committed: Boolean,
        val writer: ProcessIdentity,
        val checkpointElapsedMs: Long,
    )

    fun admit(suite: String, method: String, phase: String?, optIn: Boolean, run: String): Phase? {
        if (!optIn || suite != SUITE || !validRun(run)) return null
        return when {
            method == WRITE && phase == "write" -> Phase.WRITE
            method == READ && phase == "read" -> Phase.READ
            else -> null
        }
    }

    /** A failed writer must not silently replace its initial snapshot on a repeated run. */
    fun acceptsRunState(
        phase: Phase,
        runRootExists: Boolean,
        checkpointExists: Boolean,
        receiptExists: Boolean,
    ): Boolean = when (phase) {
        Phase.WRITE -> !runRootExists && !checkpointExists && !receiptExists
        Phase.READ -> runRootExists && checkpointExists && !receiptExists
    }

    /** Activity recreation, a reused checkpoint, another method or another source is never death proof. */
    fun admitsReader(checkpoint: Checkpoint, run: String, source: String, reader: ProcessIdentity): Boolean {
        if (!validRun(run) || !Regex("[0-9a-f]{40}").matches(source) || source == "0".repeat(40)) return false
        if (checkpoint.run != run || checkpoint.source != source || checkpoint.suite != SUITE ||
            checkpoint.writerMethod != WRITE || checkpoint.readerMethod != READ || checkpoint.phase != "write" ||
            !checkpoint.synthetic || !checkpoint.committed) return false
        val writer = checkpoint.writer
        return writer.pid > 0 && reader.pid > 0 && reader.pid != writer.pid &&
            writer.startElapsedMs > 0 && checkpoint.checkpointElapsedMs >= writer.startElapsedMs &&
            reader.startElapsedMs > writer.startElapsedMs && reader.startElapsedMs >= checkpoint.checkpointElapsedMs
    }

    private fun validRun(run: String): Boolean = Regex("[a-zA-Z0-9_-]{8,64}").matches(run)
}
