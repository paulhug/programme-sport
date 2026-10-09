package com.programmesport

/** CW-ASSISTANT-006: consent at the model-data boundary, not a presentation policy.
 * Observation provenance is not a typed health/non-health discriminator in the legacy
 * journal. Denial therefore withholds all observation measurements from automatic
 * model context; it never edits the journal or converts an absent value to zero.
 * User-authored text and previously shared conversation history are separate inputs.
 */
object AssistantModelPrivacy {
    fun sources(sources: AthleteSources): AthleteSources =
        if (sources.settings.assistantHealthAccess) sources else sources.copy(observations = emptyList())

    fun world(world: AssistantWorld): AssistantWorld =
        if (world.settings.assistantHealthAccess) world else world.copy(observations = emptyList())
}
