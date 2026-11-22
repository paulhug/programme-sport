package com.programmesport.experience.training

import com.programmesport.Session
import com.programmesport.Timer

/** A visible running countdown is an observation, never a validation or a durable timer fact. */
class SessionTimerObservation(private val source: Session?, private val timer: Timer?) {
    private var sawRunning = false
    fun leaveForeground() { sawRunning = false }

    fun observe(current: Session?, currentTimer: Timer?, remainingMillis: Long?, foreground: Boolean) {
        if (!foreground || current != source || currentTimer != timer || remainingMillis == null || remainingMillis < 0) leaveForeground()
        else if (timer != null && timer.frozen == null && remainingMillis > 0) sawRunning = true
    }

    fun takeEnd(current: Session?, currentTimer: Timer?, remainingMillis: Long?, foreground: Boolean): Boolean {
        val admitted = foreground && current == source && currentTimer == timer && timer != null &&
            timer.frozen == null && remainingMillis == 0L && sawRunning
        sawRunning = false
        return admitted
    }
}
