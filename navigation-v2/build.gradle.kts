// Moteur de navigation Outdoor V2 (contrat docs/contracts/NAVIGATION-V2.md) : calculs seulement.
// Le GPS, les permissions, MapLibre et le cycle de vie Android restent chez Work.
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { api(project(":map-v2")); api(project(":domain-model")); testImplementation(project(":engine-core")); testImplementation("junit:junit:4.13.2") }
