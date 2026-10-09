// Bibliothèque éditoriale 2027 : citations, titres de semaine, historique, favoris, recherche (Kotlin pur,
// sans dépendance de l'application ; contrat docs/contracts/EDITORIAL-2027.md).
plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0"); testImplementation("junit:junit:4.13.2") }
