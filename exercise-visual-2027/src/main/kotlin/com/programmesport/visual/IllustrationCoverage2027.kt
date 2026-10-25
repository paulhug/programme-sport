package com.programmesport.visual

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Déclaration de catalogue, sans verdict, date de revue ou admission graphique. */
@Serializable
data class UnillustratedExercise(val reasonFr: String, val catalogueReference: String)

@Serializable
data class UnillustratedCatalogue(val historicalVersion: String, val entries: Map<String, UnillustratedExercise>)

enum class IllustrationCoverageOrigin { HISTORICAL_REVIEW, DECLARED_WITHOUT_IMAGE, UNDECLARED }

data class IllustrationCoverage(val origin: IllustrationCoverageOrigin, val show: IllustrationShow, val reasonFr: String)

/**
 * Le snapshot L-CL-24 reste immuable. Les ajouts du catalogue ont une déclaration séparée,
 * qui ne peut accorder aucune illustration et ne peut remplacer une entrée historique.
 * Un oubli reste sans image à l'exécution ET fait échouer l'audit du catalogue.
 */
object IllustrationCoverage2027 {
    val unillustrated: UnillustratedCatalogue by lazy {
        val text = requireNotNull(javaClass.getResourceAsStream("/unillustrated-exercises-2027.json")) {
            "Déclarations des exercices sans illustration absentes"
        }.bufferedReader().use { it.readText() }
        Json { ignoreUnknownKeys = false }.decodeFromString(UnillustratedCatalogue.serializer(), text).also {
            require(it.historicalVersion == IllustrationReview2027.register.version) { "Snapshot historique différent" }
            require(it.entries.keys.intersect(IllustrationReview2027.register.entries.keys).isEmpty()) {
                "Une déclaration de catalogue ne peut remplacer une revue historique"
            }
            require(it.entries.values.all { entry -> entry.reasonFr.isNotBlank() && entry.catalogueReference.isNotBlank() }) {
                "Toute absence d'illustration exige une justification et une référence catalogue"
            }
        }
    }

    fun resolve(exerciseId: String): IllustrationCoverage {
        IllustrationReview2027.entry(exerciseId)?.let {
            return IllustrationCoverage(IllustrationCoverageOrigin.HISTORICAL_REVIEW, it.show, it.reasonFr)
        }
        unillustrated.entries[exerciseId]?.let {
            return IllustrationCoverage(IllustrationCoverageOrigin.DECLARED_WITHOUT_IMAGE, IllustrationShow.NONE, it.reasonFr)
        }
        return IllustrationCoverage(IllustrationCoverageOrigin.UNDECLARED, IllustrationShow.NONE,
            "Aucune illustration admise ni déclaration pour cet exercice. Les consignes écrites restent disponibles.")
    }

    /** Audit strict : un nouvel exercice ne doit pas passer silencieusement en NONE. */
    fun issues(catalogueIds: Set<String>, historicalIds: Set<String> = IllustrationReview2027.register.entries.keys,
        declarations: Map<String, UnillustratedExercise> = unillustrated.entries): List<String> = buildList {
        (catalogueIds - historicalIds - declarations.keys - (IllustrationReview2027.effectiveEntries.filterValues { it.show == IllustrationShow.AUTHORED }.keys - IllustrationReview2027.register.entries.keys)).sorted().forEach { add("$it : couverture graphique non déclarée") }
        (declarations.keys intersect historicalIds).sorted().forEach { add("$it : déclaration superposée au snapshot historique") }
        (declarations.keys - catalogueIds).sorted().forEach { add("$it : déclaration absente du catalogue courant") }
        declarations.toSortedMap().forEach { (id, entry) ->
            if (entry.reasonFr.isBlank() || entry.catalogueReference.isBlank()) add("$id : justification ou référence manquante")
        }
    }
}
