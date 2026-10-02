package com.programmesport

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs

/**
 * Ce qu'un dépôt de modèles dit réellement contenir — et lequel de ses fichiers installer.
 *
 * ## Pourquoi cette classe existe
 *
 * Une entrée de catalogue déclare un nom de fichier. Ce nom est une **constante écrite ici**,
 * et l'environnement de développement de ce projet ne peut joindre aucun hébergeur de modèles :
 * personne ne peut y vérifier qu'un fichier de ce nom existe. Un nom faux ne se voit pas à la
 * relecture, ne fait échouer aucun test, traverse le gate, traverse le build signé — et sur
 * l'appareil il rend un 404. L'écran affiche alors « modèle non installé » pour toujours, et
 * rien dans l'application ne dit que le nom était le problème.
 *
 * C'est une famille de défauts qu'aucune relecture ne ferme, parce qu'elle ne porte pas sur le
 * code : elle porte sur un fait extérieur que le code prétend connaître.
 *
 * La réponse est de cesser de prétendre. Le nom déclaré devient une **préférence**, pas une
 * certitude : l'application demande à l'appareil — le seul endroit d'où le dépôt soit
 * joignable — la liste réelle des fichiers, et choisit dedans. Le nom déclaré reste le premier
 * candidat ; s'il n'existe plus, ou n'a jamais existé, le choix retombe sur ce que le dépôt
 * propose vraiment.
 *
 * ## Ce que cette classe ne fait pas
 *
 * Elle ne parle à personne. Le réseau vit dans `app-ui` ; ici il n'y a qu'un texte et une
 * décision, donc une fonction pure, testable dans le banc local en quelques millisecondes —
 * au lieu d'un comportement qui ne se constate qu'après un build signé et une installation.
 *
 * Elle ne remplace pas non plus la vérification d'empreinte. Un fichier choisi ici reste
 * soumis au même contrôle qu'avant : empreinte épinglée refusée si elle diffère, empreinte
 * constatée montrée pour confirmation. Choisir un fichier n'est pas lui faire confiance.
 */
/**
 * Un fichier tel que le dépôt le décrit.
 *
 * [sha256] est l'empreinte **publiée par le dépôt lui-même**. Mesuré le 2 octobre 2026 : l'API
 * de Hugging Face rend, pour chaque fichier suivi par Git LFS, un bloc
 * `lfs: {sha256, size, pointerSize}`. L'application n'a donc plus à demander à la personne de
 * comparer 64 caractères hexadécimaux à ceux d'une page web sur un téléphone — ce qui n'était
 * pas une vérification mais une signature en blanc.
 *
 * Ce que cette empreinte prouve, et ce qu'elle ne prouve pas : elle vient du même hôte que le
 * fichier, donc elle garantit que le fichier reçu est **celui que le dépôt annonce** — contre une
 * coupure, une troncature, un fichier de remplacement, une erreur de nom. Elle ne prouve pas que
 * le dépôt soit digne de confiance. C'est strictement mieux qu'une comparaison à l'œil, et il ne
 * faut pas le présenter comme plus que cela.
 */
data class RemoteModelFile(
    val path: String,
    val sizeBytes: Long,
    val sha256: String? = null,
) {
    val extension: String get() = path.substringAfterLast('.', "")
}

object RemoteModelListing {

    private val lenient = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Les fichiers décrits par un listing de dépôt.
     *
     * Deux formes sont acceptées, parce que les deux existent et qu'aucune n'est vérifiable
     * d'ici : un tableau d'objets portant `path` (et parfois `size`), et un objet portant
     * `siblings`, dont chaque élément porte `rfilename`. Tout le reste est ignoré sans erreur :
     * un listing qu'on ne comprend pas doit rendre « je ne sais pas », jamais faire échouer une
     * installation qui aurait marché avec le nom déclaré.
     */
    fun parse(text: String): List<RemoteModelFile> = runCatching {
        val root = lenient.parseToJsonElement(text)
        val rows: List<JsonObject> = when (root) {
            is JsonArray -> root.mapNotNull { it as? JsonObject }
            is JsonObject -> (root["siblings"]?.let { runCatching { it.jsonArray }.getOrNull() })
                ?.mapNotNull { it as? JsonObject }
                ?: emptyList()
            else -> emptyList()
        }
        rows.mapNotNull { row ->
            if (row["type"]?.let { str(it) } == "directory") return@mapNotNull null
            val name = row["path"]?.let { str(it) }
                ?: row["rfilename"]?.let { str(it) }
                ?: return@mapNotNull null
            if (name.isBlank() || name.length > 400) return@mapNotNull null
            val lfs = row["lfs"] as? JsonObject
            val size = row["size"]?.let { num(it) }
                ?: lfs?.get("size")?.let { num(it) }
                ?: 0L
            // Les deux noms existent selon le point d'entree interroge — `sha256` sur la fiche du
            // modele, `oid` sur l'arbre — et l'oid peut porter le prefixe `sha256:`. Accepter les
            // deux coute trois lignes ; en choisir un au hasard couterait une empreinte perdue et
            // une confirmation inutile demandee a l'utilisateur.
            val digest = sequenceOf(
                lfs?.get("sha256"), lfs?.get("oid"), row["sha256"], row["oid"],
            ).filterNotNull().mapNotNull { str(it) }
                .map { it.removePrefix("sha256:").trim().lowercase() }
                .firstOrNull { it.length == 64 && it.all { c -> c in "0123456789abcdef" } }
            RemoteModelFile(name, size.coerceAtLeast(0L), digest)
        }.distinctBy { it.path }
    }.getOrDefault(emptyList())

    private fun str(element: kotlinx.serialization.json.JsonElement): String? =
        runCatching { element.jsonPrimitive.content }.getOrNull()

    private fun num(element: kotlinx.serialization.json.JsonElement): Long? =
        runCatching { element.jsonPrimitive.content.toLong() }.getOrNull()

    /**
     * Le fichier à installer, dans l'ordre de préférence qui traduit ce qu'on sait :
     *
     * 1. **Le nom déclaré**, s'il est là. C'est le cas normal, et rien ne change.
     * 2. **Le même nom à la casse près** — un dépôt renomme, une majuscule bouge.
     * 3. **La même extension, la taille la plus proche de celle annoncée.** La taille annoncée
     *    encode la quantification voulue : dans un dépôt qui publie six variantes du même
     *    modèle, c'est elle qui distingue « la plus petite qui suffit » de « la plus grosse ».
     *    Prendre la plus grosse par défaut irait exactement contre l'objectif du produit.
     *
     * `null` quand le dépôt ne propose aucun fichier de la bonne extension : il n'y a alors
     * rien à deviner, et l'appelant doit le dire plutôt qu'inventer une URL.
     */
    fun choose(files: List<RemoteModelFile>, declaredName: String, approximateBytes: Long): RemoteModelFile? {
        if (files.isEmpty()) return null
        files.firstOrNull { it.path == declaredName }?.let { return it }
        files.firstOrNull { it.path.equals(declaredName, ignoreCase = true) }?.let { return it }
        val extension = declaredName.substringAfterLast('.', "")
        if (extension.isBlank()) return null
        val sameKind = files.filter { it.extension.equals(extension, ignoreCase = true) }
        if (sameKind.isEmpty()) return null
        if (sameKind.size == 1) return sameKind.single()
        // Une taille nulle veut dire « le listing ne l'a pas dite » : ne pas la traiter comme
        // un fichier de zéro octet, qui serait toujours le plus éloigné ou le plus proche selon
        // la cible et ferait dépendre le choix d'un détail du format de réponse.
        val measured = sameKind.filter { it.sizeBytes > 0 }
        if (measured.isEmpty() || approximateBytes <= 0) return sameKind.minByOrNull { it.path }
        return measured.minByOrNull { abs(it.sizeBytes - approximateBytes) }
    }
}
