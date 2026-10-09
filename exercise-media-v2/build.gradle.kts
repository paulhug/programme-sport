// Médias et fiches d'instruction d'exercice V2 (contrat docs/contracts/EXERCISE-MEDIA-V2.md).
// Kotlin/JVM pur : métadonnées, validation, résolution ; aucun décodeur ni lecteur embarqué.
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { api(project(":anatomy-v2")); api(project(":domain-model")); testImplementation(project(":content")); testImplementation("junit:junit:4.13.2") }
