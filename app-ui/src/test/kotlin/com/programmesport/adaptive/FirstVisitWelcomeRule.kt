package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.rules.ExternalResource

/**
 * The test application starts with the first-visit welcome already passed (most journeys test something else).
 * A journey about that welcome declares this rule with a lower order than its Compose rule, so the welcome is
 * shown again before the Activity starts, exactly as on a fresh install.
 */
class FirstVisitWelcomeRule : ExternalResource() {
    override fun before() {
        val preferences = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences(PreferencesFirstUseMemory.PREFERENCES, Context.MODE_PRIVATE)
        val closed = preferences.getStringSet("closed", emptySet()).orEmpty() -
            com.programmesport.experience.discovery.FirstUse.TODAY_CALIBRATION.id
        preferences.edit().putStringSet("closed", closed).commit()
    }
}
