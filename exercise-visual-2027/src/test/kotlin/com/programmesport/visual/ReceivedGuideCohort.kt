package com.programmesport.visual

import com.programmesport.visual.guide.Guides
import com.programmesport.visual.rig3d.Motions3D
import org.junit.Assert.*

/** Exact reception cohort; a registry addition cannot authorize itself. */
internal val receivedLcl46 = setOf("leg_press", "lat_pulldown", "farmer", "db_step_up", "burpee", "box_jump", "front_plank", "goblet_squat", "hip_thrust", "reverse_lunge")
internal fun receivedMotion(id: String) = ExerciseMotions.of(id) ?: ExerciseMotions.ofCandidate(id)
internal fun receivedMotion3D(id: String) = Motions3D.of(id) ?: Motions3D.ofCandidate(id)
internal fun assertReceivedGuideStatus(id: String) {
    if (id in receivedLcl46) {
        assertTrue(id, id in Guides.IDS)
        assertNotNull(id, Guides.of(id))
        assertNotNull(id, ExerciseMotions.of(id))
        assertNotNull(id, Motions3D.of(id))
        assertNotNull(id, GuideThumbnails.CHOICES[id])
        assertNull(id, ExerciseMotions.ofCandidate(id))
        assertNull(id, Motions3D.ofCandidate(id))
        assertFalse(id, GuideThumbnails.CANDIDATE_CHOICES.containsKey(id))
    } else {
        assertTrue(id, id in ExerciseMotions.CANDIDATE_IDS)
        assertNotNull(id, ExerciseMotions.ofCandidate(id))
        assertNotNull(id, Motions3D.ofCandidate(id))
        assertNotNull(id, GuideThumbnails.CANDIDATE_CHOICES[id])
        assertFalse(id, id in Guides.IDS)
        assertNull(id, Guides.of(id))
        assertNull(id, ExerciseMotions.of(id))
        assertNull(id, Motions3D.of(id))
        assertFalse(id, GuideThumbnails.CHOICES.containsKey(id))
    }
}
