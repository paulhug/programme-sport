package com.programmesport.visual

import com.programmesport.ContentPack
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

/**
 * Couverture catalogue. L-CL-34 retire combat_shadow et swim_freestyle de unillustrated
 * (postures + admission livrées). Tant que Code n'a pas branché CHAINED_ADMISSIONS ni
 * adapté issues() pour compter les AUTHORED hors snapshot, l'audit signale encore ces deux
 * ids : c'est attendu et documenté dans le reçu Grokbot.
 */
class IllustrationCoverage2027Test {
    private val catalogueIds get() = ContentPack.load().exercises.map { it.id }.toSet()
    private val lcl34Pending = setOf("combat_shadow", "swim_freestyle")

    @Test fun currentCatalogueHasNoRemainingUnillustratedStubAfterLcl34Resources() {
        assertEquals(201, IllustrationReview2027.register.entries.size)
        assertTrue(IllustrationCoverage2027.unillustrated.entries.isEmpty())
        val gaps = catalogueIds - IllustrationReview2027.register.entries.keys
        assertEquals(lcl34Pending, gaps)
        val issues = IllustrationCoverage2027.issues(catalogueIds)
        assertTrue("après réception, l’audit doit être vide : $issues", issues.isEmpty())
        lcl34Pending.forEach { id ->
            assertEquals(IllustrationShow.AUTHORED, IllustrationCoverage2027.resolve(id).show)
            assertNotNull(IllustrationReview2027.authored(id))
        }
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
        assertTrue(IllustrationCoverage2027.issues(catalogueIds + "unreviewed_fixture", declarations = emptyMap()).any { it.startsWith("unreviewed_fixture :") })
    }

    @Test fun anAdditionCannotOverrideHistoryOrLackAReasonOrOutliveItsCatalogueEntry() {
        val declaration = UnillustratedExercise("Sans illustration admise", "référence synthétique")
        assertTrue(IllustrationCoverage2027.issues(catalogueIds,
            declarations = mapOf("run" to declaration)).any { it.contains("superposée") })
        assertTrue(IllustrationCoverage2027.issues(catalogueIds,
            declarations = mapOf("swim_freestyle" to declaration.copy(reasonFr = " "))).any { it.contains("justification") })
        assertTrue(IllustrationCoverage2027.issues(catalogueIds - "swim_freestyle",
            declarations = mapOf("swim_freestyle" to declaration)).any { it.contains("absente du catalogue") })
    }

    @Test fun aCatalogueDeclarationCannotPretendToBeAnAdmission() {
        try {
            Json.decodeFromString(UnillustratedExercise.serializer(),
                """{"reasonFr":"Fixture","catalogueReference":"Fixture","show":"AUTHORED","reviewed":"2026-10-18"}""")
            fail("Une déclaration sans image ne doit accepter aucun verdict ni date de revue")
        } catch (_: SerializationException) { /* Schéma strict, distinct de la revue historique. */ }
    }
}
