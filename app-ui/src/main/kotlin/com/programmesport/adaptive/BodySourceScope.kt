package com.programmesport.adaptive

import com.programmesport.experience.copilot.SelfWorld

/** Immutable input identity, without walking or hashing private journal payloads on Main. */
internal class BodySourceOwner(private val source:Any?) {
    override fun equals(other:Any?)=other is BodySourceOwner && other.source===source
    override fun hashCode()=System.identityHashCode(source)
    override fun toString()="BodySourceOwner(REDACTED)"
}

/** A planning world may enrich current known facts, never replace them with an older journal.
 * Production worlds reference the same decoded Snapshot lists; no payload comparison/scan. */
internal fun currentBodyStoryWorld(known:SelfWorld,candidate:SelfWorld?):SelfWorld? {
    if(candidate==null)return null
    if(candidate===known)return candidate
    return candidate.takeIf {
        it.activities===known.activities && it.sessions===known.sessions && it.goals===known.goals &&
            it.tests===known.tests && it.pains===known.pains && it.observations===known.observations &&
            it.routes===known.routes && it.pack===known.pack && it.anatomy===known.anatomy &&
            it.healthAllowed==known.healthAllowed && it.zone==known.zone && it.now>=known.now && it.today==known.today
    }
}
