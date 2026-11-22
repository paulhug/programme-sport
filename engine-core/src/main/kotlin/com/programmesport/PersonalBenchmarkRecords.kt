package com.programmesport

/** Personal observations have no universal better/worse direction or cross-route record.
 * This is an exclusion from generic rankings, never protocol admission or capacity evidence. */
internal object PersonalBenchmarkRecords {
    fun excludes(protocolId: String): Boolean = protocolId == "descent_segment_personal_v1" ||
        protocolId == "loaded_walk_personal_v1"
}
