// Moteur anatomique V2 (chantier parallèle Claude, contrat docs/contracts/ANATOMY-V2.md).
// Kotlin/JVM pur : aucune dépendance Android, aucune bibliothèque externe nouvelle.
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { api(project(":domain-model")); testImplementation(project(":content")); testImplementation("junit:junit:4.13.2") }
