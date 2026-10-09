// Confiance par segment : praticabilité explicable d'un itinéraire (contrat docs/contracts/ROUTE-SAFETY-V2.md).
// Aucune garantie de sécurité ; aucune requête réseau ; signalements stockés par Work.
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies {
    api(project(":domain-model")); implementation(project(":map-v2"))
    testImplementation(project(":engine-core")); testImplementation("junit:junit:4.13.2")
}
