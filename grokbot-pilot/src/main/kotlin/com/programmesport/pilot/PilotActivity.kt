package com.programmesport.pilot

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.TextView
import com.programmesport.*
import com.programmesport.pilot.vendor.StructuredAvailability
import java.io.File
import java.time.ZoneId

class PilotActivity : Activity() {
    var counter = 0; private set
    lateinit var status: String; private set
    var report: StructuredAvailability.AvailabilityReport? = null; private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        counter = savedInstanceState?.getInt(KEY_COUNTER) ?: 0
        val store = AvailabilityStore(File(filesDir, "availability.txt"))
        val availability = when (val r = store.load()) {
            is AvailabilityStore.Result.Loaded -> r.availability
            else -> StructuredAvailability.WeeklyAvailability()
        }
        val pack = ContentPack.load()
        val now = System.currentTimeMillis()
        val goal = Goal("g", "Course 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        val input = Input(emptyList(), listOf(goal), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390))
        val trajectory = Coach.build(pack, input, emptyList(), now)
        report = AvailabilityAdapter.filterForToday(trajectory, availability, now, ZoneId.systemDefault())
        val location = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        status = "sessions=${trajectory.sessions.size} filtered=${report!!.filtered.size} unknowns=${report!!.unknowns.size} location=${if (location) "granted" else "denied"} counter=$counter"
        setContentView(TextView(this).apply { text = status; contentDescription = "pilot-status" })
    }

    fun increment() { counter++ }

    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); outState.putInt(KEY_COUNTER, counter) }

    companion object { const val KEY_COUNTER = "counter" }
}
