package com.programmesport.experience.training

/** Live and historical entry share one bounded decimal grammar; text is never a convention conversion. */
object SetLoadEntry {
    fun apply(draft: SetDraft, text: String): SetDraft = SetCorrection.load(draft, text)
}
