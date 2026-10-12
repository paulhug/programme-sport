package com.programmesport.editorial.citation

/**
 * Admission d'une fiche du catalogue consolidé.
 *
 * Les règles d'affichage sont celles de l'audit du 12 octobre 2026 sur
 * `395d849958ed8fce0f00975088afda19a9215563`. Le cycle 5 qualifie le delta
 * documentaire `5df238e3dae1212c1a82f6513faa7bad6c990864` (MA-09, points 1 à 3).
 * Les conditions d'usage du cycle 1 restent : deux fiches
 * `SOURCE_OR_RIGHTS_BLOCKED` hors catalogue personnel, grades D et E
 * visibles mais non authentifiées, rien ne quitte l'appareil.
 * MA-09-4 (libellé générique des contestations) reste ouvert.
 *
 * Le corpus des 8 443 fiches reste dans le dépôt éditorial. Cette classe ne le
 * recopie pas et ne remplace pas [com.programmesport.editorial.DailySelector].
 * Les phrases déjà présentes dans `screen.jsonl` sont un autre corpus : elles
 * ne sont pas réécrites pour coller à d'autres fiches.
 *
 * Une fiche bloquée (`SOURCE_OR_RIGHTS_BLOCKED`) ou sans témoin ne entre pas
 * dans le catalogue personnel. Une fiche D, E ou contestée ouverte n'est pas
 * présentée comme vérifiée. `RIGHTS_UNCERTAIN` reste identifiable. Le badge
 * « vérifiée » reprend le décompte de l'audit : grade A, fragment lu
 * (`opened_text_match`), auteur ou personnage.
 */
data class ConsolidatedRecord(
    val id: String,
    val textWitness: String,
    val documentaryGrade: String?,
    val personalUseStatus: String?,
    val verification: String?,
    val author: String?,
    val character: String?,
    val consolidationStatus: String?,
) {
    companion object {
        fun fromExport(record: Map<*, *>): ConsolidatedRecord = ConsolidatedRecord(
            id = clean(record["id"]).orEmpty(),
            textWitness = clean(record["text_witness"]).orEmpty(),
            documentaryGrade = clean(record["documentary_grade"]),
            personalUseStatus = clean(record["personal_use_status"]),
            verification = clean(record["verification"]),
            author = clean(record["author"]),
            character = clean(record["character"]),
            consolidationStatus = clean(record["consolidation_status"]),
        )
    }
}

data class CatalogueAdmission(
    val inPersonalCatalogue: Boolean,
    val presentedAsVerified: Boolean,
    val rightsUncertain: Boolean,
    val blocked: Boolean,
    val unauthenticated: Boolean,
)

fun admit(record: ConsolidatedRecord, openContestation: Boolean): CatalogueAdmission {
    val blocked = record.personalUseStatus == "SOURCE_OR_RIGHTS_BLOCKED"
    val rightsUncertain = record.personalUseStatus == "RIGHTS_UNCERTAIN"
    val unauthenticated = record.documentaryGrade in setOf("D", "E") || openContestation
    val readable = record.id.isNotBlank() && record.textWitness.isNotBlank()
    val inCatalogue = readable && !blocked
    val verified = inCatalogue &&
        !rightsUncertain &&
        !unauthenticated &&
        record.documentaryGrade == "A" &&
        record.verification == "opened_text_match" &&
        (record.author != null || record.character != null)
    return CatalogueAdmission(
        inPersonalCatalogue = inCatalogue,
        presentedAsVerified = verified,
        rightsUncertain = rightsUncertain && inCatalogue,
        blocked = blocked,
        unauthenticated = unauthenticated && inCatalogue,
    )
}
