// Moteur cartographique Outdoor V2, partie pure (contrat docs/contracts/MAP-V2.md).
// Le rendu MapLibre reste un laboratoire hors build : tools/v2/maplibre-lab/.
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { api(project(":domain-model")); testImplementation(project(":engine-core")); testImplementation("junit:junit:4.13.2") }
