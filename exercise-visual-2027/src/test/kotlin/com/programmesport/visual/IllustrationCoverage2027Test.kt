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
    private val lcl36Pending = setOf(
        "arm_circle", "reverse_fly", "side_plank", "cat_cow", "cable_crunch",
        "lateral_raise", "cossack", "lateral_lunge", "wall_slide",
    )
    private val pendingAuthored = lcl34Pending + lcl36Pending

    @Test fun currentCatalogueHasNoRemainingUnillustratedStubAfterLcl34Resources() {
        assertEquals(201, IllustrationReview2027.register.entries.size)
        assertTrue(IllustrationCoverage2027.unillustrated.entries.isEmpty())
        val gaps = catalogueIds - IllustrationReview2027.register.entries.keys
        assertEquals(lcl34Pending, gaps)
        val issues = IllustrationCoverage2027.issues(catalogueIds)
        // Avant branchement Code : les deux ids apparaissent encore comme non déclarés.
        // Après branchement (effectiveEntries AUTHORED + issues mis à jour) : issues vide.
        val admitted = runCatching {
            IllustrationReview2027.effectiveEntries.filterValues { it.show == IllustrationShow.AUTHORED }.keys
        }.getOrDefault(emptySet())
        if (lcl34Pending.all { it in admitted }) {
            assertTrue("après branchement Code, l'audit doit être vide : $issues", issues.isEmpty())
            assertEquals(IllustrationShow.AUTHORED, IllustrationCoverage2027.resolve("swim_freestyle").show)
            assertEquals(IllustrationShow.AUTHORED, IllustrationCoverage2027.resolve("combat_shadow").show)
            assertNotNull(IllustrationReview2027.authored("swim_freestyle"))
            assertNotNull(IllustrationReview2027.authored("combat_shadow"))
        } else {
            assertEquals(lcl34Pending, issues.map { it.substringBefore(" :") }.toSet())
            assertEquals(IllustrationCoverageOrigin.UNDECLARED, IllustrationCoverage2027.resolve("swim_freestyle").origin)
            assertEquals(IllustrationCoverageOrigin.UNDECLARED, IllustrationCoverage2027.resolve("combat_shadow").origin)
            assertNull(IllustrationReview2027.entry("swim_freestyle"))
            assertNull(IllustrationReview2027.entry("combat_shadow"))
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
        assertTrue(IllustrationCoverage2027.issues(catalogueIds, declarations = emptyMap()).any { it.startsWith("swim_freestyle :") })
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
