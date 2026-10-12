package com.programmesport.editorial.citation

import java.util.Locale

/**
 * Fiche lue par le tirage. Les champs sportifs d'une ligne de catalogue sont ignorés.
 *
 * Ce type n'est pas [com.programmesport.editorial.EditorialEntry] : le catalogue consolidé
 * et le corpus déjà embarqué n'ont pas le même schéma. Aucune donnée source n'est recopiée ici.
 */
data class Citation(
    val id: String,
    val text: String,
    val clusterId: String? = null,
    val author: String? = null,
    val work: String? = null,
    val medium: String? = null,
    val theme: String? = null,
    val franchise: String? = null,
    val grade: String? = null,
    val personalUseStatus: String? = null,
) {
    /** Pas de thème dans l'export : le médium sert de substitut, sans rotation imposée. */
    val themeKey: String? get() = theme ?: medium

    companion object {
        fun fromRecord(record: Map<*, *>): Citation = Citation(
            id = clean(record["id"]).orEmpty(),
            text = clean(record["text_witness"] ?: record["text"]).orEmpty(),
            clusterId = clean(record["cluster_id"]),
            author = clean(record["author"]),
            work = clean(record["work_title"] ?: record["work"]),
            medium = clean(record["medium"]),
            theme = clean(record["theme"]),
            franchise = clean(record["franchise"]),
            grade = clean(record["documentary_grade"] ?: record["grade"]),
            personalUseStatus = clean(record["personal_use_status"]),
        )
    }
}

internal fun clean(value: Any?): String? {
    if (value == null) return null
    val text = value.toString().trim()
    return text.ifEmpty { null }
}

/** Clef de diversité. Le JDK n'a pas le `casefold` Unicode de Python : repli `Locale.ROOT`. */
internal fun foldKey(value: String?): String? = clean(value)?.lowercase(Locale.ROOT)
