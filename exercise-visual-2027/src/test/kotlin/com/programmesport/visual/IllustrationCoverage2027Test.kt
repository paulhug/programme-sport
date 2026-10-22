package com.programmesport.visual

import com.programmesport.ContentPack
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class IllustrationCoverage2027Test {
    private val catalogueIds get() = ContentPack.load().exercises.map { it.id }.toSet()

    @Test fun currentCatalogueHasExplicitUnillustratedAdditionsToTheFrozenSnapshot() {
        assertEquals(201, IllustrationReview2027.register.entries.size)
        assertEquals(catalogueIds - IllustrationReview2027.register.entries.keys, IllustrationCoverage2027.unillustrated.entries.keys)
        assertTrue("swim_freestyle" in IllustrationCoverage2027.unillustrated.entries)
        assertTrue(IllustrationCoverage2027.issues(catalogueIds).isEmpty())
        val coverage = IllustrationCoverage2027.resolve("swim_freestyle")
        assertEquals(IllustrationCoverageOrigin.DECLARED_WITHOUT_IMAGE, coverage.origin)
        assertEquals(IllustrationShow.NONE, coverage.show)
        assertTrue(coverage.reasonFr.contains("Aucune illustration admise"))
        assertNull(IllustrationReview2027.entry("swim_freestyle"))
        assertNull(IllustrationReview2027.authored("swim_freestyle"))
        assertEquals(IllustrationCoverageOrigin.DECLARED_WITHOUT_IMAGE, IllustrationCoverage2027.resolve("combat_shadow").origin)
        assertEquals(IllustrationShow.NONE, IllustrationCoverage2027.resolve("combat_shadow").show)
        assertNull(IllustrationReview2027.entry("combat_shadow"))
    }

    @Test fun aNewUndeclaredExerciseStillFailsAuditAndCanNeverAcquireAnImage() {
        val issues = IllustrationCoverage2027.issues(catalogueIds + "new_unreviewed_exercise")
        assertTrue(issues.any { it.contains("new_unreviewed_exercise") })
        val missing = IllustrationCoverage2027.resolve("new_unreviewed_exercise")
        assertEquals(IllustrationCoverageOrigin.UNDECLARED, missing.origin)
        assertEquals(IllustrationShow.NONE, missing.show)
    }

    @Test fun missingHistoricalEntryOrMissingDeclarationNeverSilentlyPasses() {
        val historical = IllustrationReview2027.register.entries.keys
        assertTrue(IllustrationCoverage2027.issues(catalogueIds, historical - "run").any { it.startsWith("run :") })
        assertTrue(IllustrationCoverage2027.issues(catalogueIds, declarations = emptyMap()).any { it.startsWith("swim_freestyle :") })
    }

    @Test fun anAdditionCannotOverrideHistoryOrLackAReasonOrOutliveItsCatalogueEntry() {
        val declaration = UnillustratedExercise("Sans illustration admise", "référence synthétique")
        assertTrue(IllustrationCoverage2027.issues(catalogueIds,
            declarations = IllustrationCoverage2027.unillustrated.entries + ("run" to declaration)).any { it.contains("superposée") })
        assertTrue(IllustrationCoverage2027.issues(catalogueIds,
            declarations = mapOf("swim_freestyle" to declaration.copy(reasonFr = " "))).any { it.contains("justification") })
        assertTrue(IllustrationCoverage2027.issues(catalogueIds - "swim_freestyle").any { it.contains("absente du catalogue") })
    }

    @Test fun aCatalogueDeclarationCannotPretendToBeAnAdmission() {
        try {
            Json.decodeFromString(UnillustratedExercise.serializer(),
                """{"reasonFr":"Fixture","catalogueReference":"Fixture","show":"AUTHORED","reviewed":"2026-10-18"}""")
            fail("Une déclaration sans image ne doit accepter aucun verdict ni date de revue")
        } catch (_: SerializationException) { /* Schéma strict, distinct de la revue historique. */ }
    }
}
