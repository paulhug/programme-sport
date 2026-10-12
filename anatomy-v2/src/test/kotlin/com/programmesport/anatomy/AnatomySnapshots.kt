package com.programmesport.anatomy

import com.programmesport.ContentPack
import java.io.File

/**
 * Régénère les instantanés figés par les tests (identifiants publiés, écarts avec le catalogue)
 * et le rapport destiné à Work. À lancer délibérément, jamais par un test :
 *
 *     tools/v2/harness.sh run com.programmesport.anatomy.AnatomySnapshots <racine du dépôt>
 */
object AnatomySnapshots {
    @JvmStatic
    fun main(args: Array<String>) {
        val root = File(args.firstOrNull() ?: ".")
        val anatomy = AnatomyV2.load()
        val pack = ContentPack.load()
        val res = File(root, "anatomy-v2/src/test/resources").apply { mkdirs() }
        val ids = File(res, "anatomy-ids-v2.txt")
        val previous = if (ids.exists()) ids.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.toSet() else emptySet()
        val all = (previous + anatomy.taxonomy.structures.map { it.id.value }).sorted()
        ids.writeText("# Identifiants anatomiques publiés (taxonomie $ANATOMY_TAXONOMY_VERSION). Liste en ajout seul.\n" + all.joinToString("\n") + "\n")
        val discrepancies = CatalogueDiscrepancies.compute(anatomy, pack)
        File(res, "catalogue-discrepancies-v2.txt").writeText(
            "# exercice|zone legacy absente du catalogue|articulations V2 concernées\n" + discrepancies.joinToString("\n") { it.line() } + "\n",
        )
        val byZone = discrepancies.groupBy { it.missingZone }.toSortedMap()
        val report = buildString {
            appendLine("# Écarts anatomie V2 ↔ zones du catalogue de Work")
            appendLine()
            appendLine("> Généré par `AnatomySnapshots` (module `:anatomy-v2`) sur le catalogue `${pack.id}` ${pack.version}.")
            appendLine("> Le test `ExerciseAnatomyTest` échoue si cette liste change sans régénération.")
            appendLine()
            appendLine("## Pourquoi ce rapport")
            appendLine()
            appendLine("Les restrictions d'exercice de Work reposent sur `Exercise.zones` et `BodyLocation.affects`.")
            appendLine("Le mapping anatomique V2 décrit les articulations que chaque mouvement mobilise. Quand une")
            appendLine("articulation V2 tombe dans une zone legacy **absente** des zones du catalogue, une douleur déclarée")
            appendLine("dans cette zone ne restreint pas l'exercice aujourd'hui. Exemple : `push_press` mobilise le coude")
            appendLine("(verrouillage au-dessus de la tête) mais ses zones ne contiennent pas `coude`.")
            appendLine()
            appendLine("**Claude ne modifie ni le catalogue ni les restrictions** : la décision appartient à Work. Chaque")
            appendLine("ligne est un candidat à examiner, pas une correction automatique. Certaines sont discutables")
            appendLine("(une articulation peu chargée), d'autres méritent probablement d'être ajoutées.")
            appendLine()
            appendLine("- Écarts (articulation V2 hors zones du catalogue) : **${discrepancies.size}** sur ${pack.exercises.size} exercices")
            appendLine("- Sens prudent (zone du catalogue sans articulation V2, sans risque) : ${CatalogueDiscrepancies.overListedCount(anatomy, pack)} occurrences, non détaillées")
            appendLine()
            byZone.forEach { (zone, list) ->
                appendLine("## Zone `$zone` — ${list.size} exercice(s)")
                appendLine()
                appendLine("| Exercice | Nom | Articulations V2 | Zones actuelles du catalogue |")
                appendLine("| --- | --- | --- | --- |")
                list.forEach { d ->
                    val ex = pack.exercises.first { it.id == d.exerciseId }
                    appendLine("| `${d.exerciseId}` | ${ex.fr} | ${d.joints.joinToString(", ") { anatomy.taxonomy[it].labelFr }} | ${ex.zones.sorted().joinToString(", ")} |")
                }
                appendLine()
            }
        }
        File(root, "docs/contracts/ANATOMY-CATALOGUE-DISCREPANCIES.md").writeText(report)
        println("${all.size} identifiants, ${discrepancies.size} écarts")
    }
}
