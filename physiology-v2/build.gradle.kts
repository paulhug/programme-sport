// Moteur du jumeau physiologique V2 : charge, forme/fatigue/équilibre, récupération du jour,
// recommandation d'intensité, incertitude, atelier des futurs (Kotlin pur, sans dépendance
// de l'application ; mission programme-sport-v2/jumeau/PROMPT-GLM.md et PROMPT-GLM-2.md,
// méthodes dans programme-sport-v2/jumeau/METHODES.md).
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies {
    api(project(":domain-model"))
    // Lecture du journal existant par l'adaptateur (Journal.visible), autorisée par
    // PROMPT-GLM §4.2 : aucune écriture, aucune autre utilisation.
    api(project(":engine-core"))
    testImplementation("junit:junit:4.13.2")
}
