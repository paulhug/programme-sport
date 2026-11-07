// Moteur du jumeau physiologique V2 : charge, forme/fatigue/équilibre, récupération du jour,
// recommandation d'intensité, incertitude (Kotlin pur, sans dépendance de l'application ;
// mission programme-sport-v2/jumeau/PROMPT-GLM.md, méthodes dans programme-sport-v2/jumeau/METHODES.md).
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies {
    api(project(":domain-model"))
    testImplementation("junit:junit:4.13.2")
}
