// Visuels d'exercice 2027 : personnage de profil articulé, matériel, phases (contrat docs/contracts/EXERCISE-VISUALS-2027.md).
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies {
    api(project(":anatomy-v2")); api(project(":domain-model"))
    // Les tests lisent le catalogue réel (`/base-fr.json`) : dépendance déclarée, comme dans le banc local.
    testImplementation(project(":content"))
    testImplementation("junit:junit:4.13.2")
}
