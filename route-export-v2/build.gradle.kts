// Export d'itinéraires vers des formats ouverts et transmission locale (contrat docs/contracts/ROUTE-EXPORT-V2.md).
// Aucune intégration propriétaire (Garmin, Samsung…) sans décision du propriétaire.
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies {
    api(project(":domain-model")); implementation(project(":map-v2"))
    testImplementation(project(":engine-core")); testImplementation("junit:junit:4.13.2")
}
