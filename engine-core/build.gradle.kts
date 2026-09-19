plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { api(project(":domain-model")); testImplementation(project(":content")); testImplementation("junit:junit:4.13.2") }

// Replay recorded synthetic model outputs through application guards in every gate.
sourceSets.named("test") { resources.srcDir(rootProject.file("docs/evidence/assistant-benchmark")) }
