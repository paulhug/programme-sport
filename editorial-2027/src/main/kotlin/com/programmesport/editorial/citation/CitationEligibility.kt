package com.programmesport.editorial.citation

/**
 * Qui peut être tiré.
 *
 * Éligible : statut `PRIVATE_USE_REVIEWED` ou `PUBLIC_DOMAIN_CONFIRMED`,
 * niveau documentaire A ou B, texte et identifiant non vides.
 *
 * Exclu : `SOURCE_OR_RIGHTS_BLOCKED`, `RIGHTS_UNCERTAIN`, niveaux D et E, texte vide.
 * `PUBLIC_DISTRIBUTION_REVIEW_REQUIRED` décrit la distribution publique, pas l'usage
 * personnel : le moteur ne s'en sert pas.
 */
internal val ELIGIBLE_STATUSES = setOf("PRIVATE_USE_REVIEWED", "PUBLIC_DOMAIN_CONFIRMED")
internal val ELIGIBLE_GRADES = setOf("A", "B")

fun isEligible(citation: Citation): Boolean {
    if (citation.id.isEmpty() || citation.text.isEmpty()) return false
    if (citation.grade !in ELIGIBLE_GRADES) return false
    return citation.personalUseStatus in ELIGIBLE_STATUSES
}
