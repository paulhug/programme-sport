// Visuels d'exercice 2027 : personnage de profil articulé, matériel, phases (contrat docs/contracts/EXERCISE-VISUALS-2027.md).
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
// Historical candidate guides remain available to their existing qualification fixtures only.
// Runtime Guides.IDS and all admitted guide bytes are unchanged.
sourceSets.named("test") { resources.srcDir("../proposals/pedagogy-packaging-reserve-20261102") }
dependencies {
    api(project(":anatomy-v2")); api(project(":domain-model"))
    // Les tests lisent le catalogue réel (`/base-fr.json`) : dépendance déclarée, comme dans le banc local.
    testImplementation(project(":content"))
    testImplementation("junit:junit:4.13.2")
}
