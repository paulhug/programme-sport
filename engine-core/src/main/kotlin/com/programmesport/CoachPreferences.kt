package com.programmesport

/** Optional choices filter/rank already safe prescriptions; they never manufacture a dose. */
object CoachPreferences {
    fun valid(s: Settings): Boolean {
        val choices = listOfNotNull(s.coachPreferredPlan, s.coachPreferredQuality)
        val goalIds = s.coachGoalIds
        return (s.coachMaxMinutes == null || s.coachMaxMinutes in 5..360) &&
            (goalIds == null || (goalIds.size <= 100 && goalIds.all { it.isNotBlank() && it.length <= 200 })) &&
            choices.size <= 1 && choices.all { it.isNotBlank() && it.length <= 200 } &&
            ((choices.isEmpty() && s.coachPreferenceAt == null) ||
                (choices.size == 1 && s.coachPreferenceAt != null && s.coachPreferenceAt in 0..253402300799999L))
    }

    fun active(input: Input, now: Long): Boolean = input.settings.coachPreferenceAt?.let { at ->
        now - at in 0 until 86400000L && input.activities.none { it.at > at && it.at <= now }
    } == true

    fun cleared(s: Settings) = s.copy(coachPreferredPlan = null, coachPreferredQuality = null, coachPreferenceAt = null)
}
