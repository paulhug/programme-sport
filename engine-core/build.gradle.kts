plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { api(project(":domain-model")); testImplementation(project(":content")); testImplementation("junit:junit:4.13.2") }

tasks.register<JavaExec>("regionalArchive") {
    classpath = sourceSets.named("main").get().runtimeClasspath
    mainClass.set("com.programmesport.regional.RegionalArchiveCliKt")
    if (project.hasProperty("regionalInput")) {
        val tokens = (project.findProperty("regionalExpect") ?: "").toString()
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }
        args(
            listOf(
                project.property("regionalInput").toString(),
                project.property("regionalOutput").toString(),
                (project.findProperty("regionalMinZoom") ?: "12").toString(),
                (project.findProperty("regionalMaxZoom") ?: "17").toString(),
            ) + tokens,
        )
    }
}

// Replay recorded synthetic model outputs through application guards in every gate.
sourceSets.named("test") { resources.srcDir(rootProject.file("docs/evidence/assistant-benchmark")) }

// Corpus C1 (Le Chemin) — rejeu structurel sans modèle.
sourceSets.named("test") { resources.srcDir(rootProject.file("tools/assistant-bench/corpus")) }

