// Suivi Outdoor 2027 (G52 à G55), partie pure : guidage mesuré, annonces, roadbook, reprise sans coordonnées.
// Copie fidèle du laboratoire paulhug/programme-sport-lab grok/g55-chaine-outdoor @ 75a1eb37 (voir docs/grok/outdoor-android/).
// Aucun Android, aucune coroutine : l'adaptateur Android est dans :app-ui.
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { api(project(":engine-core")); api(project(":map-v2")); testImplementation(project(":content")); testImplementation("junit:junit:4.13.2") }
