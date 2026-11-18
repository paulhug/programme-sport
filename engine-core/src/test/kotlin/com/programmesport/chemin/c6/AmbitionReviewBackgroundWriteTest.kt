package com.programmesport.chemin.c6

import com.programmesport.Entry
import com.programmesport.programme.CompositeTargetRevision
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals

/**
 * Audit bêta, suspicion E : une phrase éditoriale marquée « vue » pendant la revue est une écriture
 * de présentation. Elle ne change ni la révision d'adoption ni l'empreinte de la revue, comme dans
 * RevisionChange. Un fait sportif (activité) les change toujours.
 */
class AmbitionReviewBackgroundWriteTest {
    private fun entry(kind: String, entity: String, id: String = "$kind-$entity") =
        Entry(id, entity, kind, 1_000L, 1_000L, "UTC", "{}")
    private val heads = listOf(entry("goal", "g1"), entry("settings", "preferences"))

    @Test fun editorialReceiptDoesNotInvalidateAReview() {
        val after = heads + entry("editorial_shown", "phrase-1")
        assertEquals(AmbitionAdoption.revision(heads), AmbitionAdoption.revision(after))
        assertEquals(CompositeTargetRevision.sourceFingerprint(heads), CompositeTargetRevision.sourceFingerprint(after))
    }

    @Test fun aSportingFactStillInvalidatesAReview() {
        val after = heads + entry("activity", "a1")
        assertNotEquals(AmbitionAdoption.revision(heads), AmbitionAdoption.revision(after))
        assertNotEquals(CompositeTargetRevision.sourceFingerprint(heads), CompositeTargetRevision.sourceFingerprint(after))
    }
}
