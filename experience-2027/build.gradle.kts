// Experience 2027 : logique des écrans vivants (Aujourd'hui d'abord) en Kotlin pur — scène, gestes,
// effets, mouvement. L'écran Compose ne fait que dessiner la scène et transmettre les gestes
// (contrat docs/contracts/TODAY-2027.md).
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies {
    api(project(":domain-model")); api(project(":anatomy-v2")); api(project(":editorial-2027"))
    // Entraînement 2027 : la scène de séance interroge le vrai réducteur (actions possibles, étape suivante).
    api(project(":engine-core"))
    // Outdoor 2027 : la confiance par segment devient visible (ruban, passages, préparation) ; RouteIndex pour situer un passage.
    api(project(":route-safety-v2")); implementation(project(":map-v2"))
    // Le prototype (sources de test) lit le catalogue réel `/base-fr.json` : dépendance déclarée, comme dans le banc local.
    testImplementation(project(":content"))
    testImplementation(project(":exercise-visual-2027"))
    testImplementation("junit:junit:4.13.2")
}
