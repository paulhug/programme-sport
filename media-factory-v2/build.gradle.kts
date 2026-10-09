// Fabrique d'illustrations originales depuis les postures de Work (contrat docs/contracts/MEDIA-FACTORY-V2.md).
// Aucun asset tiers ; chaque média porte son niveau de qualité mesuré et sa relecture pédagogique.
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies {
    api(project(":exercise-media-v2")); api(project(":anatomy-v2")); api(project(":domain-model"))
    testImplementation(project(":content")); testImplementation("junit:junit:4.13.2")
}
