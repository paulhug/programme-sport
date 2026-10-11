pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "ProgrammeSport"
include(":domain-model", ":engine-core", ":content", ":data-local", ":connectors", ":app-ui")
// Sous-systèmes V2 construits en parallèle par Claude (docs/CLAUDE-PARALLEL-V2.md) : modules
// Kotlin purs, sans dépendance de l'application, retirables en supprimant cette ligne.
include(":anatomy-v2", ":exercise-media-v2", ":map-v2", ":navigation-v2", ":route-export-v2", ":media-factory-v2", ":exercise-visual-2027", ":route-safety-v2", ":editorial-2027", ":experience-2027")
// Pilote Grok Bot 3 (branche grokbot/android-integration-pilot-2027 uniquement) : application debug isolée, retirable.
include(":grokbot-pilot")
