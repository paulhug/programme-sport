package com.programmesport.adaptive

import com.programmesport.Codec
import com.programmesport.Entry
import com.programmesport.Settings

/** Compare the immutable canonical settings head used by this request. A closed and
 * reopened consent still has another head, even if a StateFlow collector missed the
 * intermediate value. No second consent state or storage is introduced. */
internal fun healthAssistantReadAllowed(expectedRevision:String?, current:List<Entry>):Boolean {
    val settings=current.singleOrNull {it.kind=="settings" && it.entity=="preferences" && !it.deleted} ?: return false
    return settings.id==expectedRevision && Codec.json.decodeFromString<Settings>(settings.payload).assistantHealthAccess
}
