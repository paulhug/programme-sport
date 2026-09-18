// Build-only security overrides. Keep the application runtime graph separate.
// Rationale and upstream advisories: docs/OUTILLAGE-REPRISE-2026-09-18.md.
buildscript {
    configurations.classpath {
        resolutionStrategy.eachDependency {
            val fixed = when (requested.group + ":" + requested.name) {
                "org.apache.commons:commons-lang3" -> "3.20.0"
                "org.apache.httpcomponents:httpclient" -> "4.5.14"
                "org.bouncycastle:bcpkix-jdk18on", "org.bouncycastle:bcprov-jdk18on",
                "org.bouncycastle:bcutil-jdk18on" -> "1.85"
                "org.bitbucket.b_c:jose4j" -> "0.9.7"
                "org.jdom:jdom2" -> "2.0.6.1"
                else -> null
            }
            if (fixed != null) {
                useVersion(fixed)
                because("Remediation of the tooling advisories recorded in the 0.29 handoff")
            }
        }
    }
}
plugins {
    id("com.android.application") version "9.4.0" apply false
    id("com.android.library") version "9.4.0" apply false
    kotlin("jvm") version "2.4.20" apply false
    kotlin("plugin.serialization") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    id("com.google.devtools.ksp") version "2.3.12" apply false
}
allprojects { dependencyLocking { lockAllConfigurations() } }
subprojects {
    configurations.matching { it.name == "androidLintTool" }.configureEach {
        resolutionStrategy.eachDependency {
            val fixed = when (requested.group + ":" + requested.name) {
                "org.apache.commons:commons-lang3" -> "3.20.0"
                "org.apache.httpcomponents:httpclient" -> "4.5.14"
                "org.bouncycastle:bcpkix-jdk18on", "org.bouncycastle:bcprov-jdk18on",
                "org.bouncycastle:bcutil-jdk18on" -> "1.85"
                else -> null
            }
            if (fixed != null) {
                useVersion(fixed)
                because("Remediation of the Lint advisories recorded in the 0.29 handoff")
            }
        }
    }
}
subprojects { tasks.withType<Test>().configureEach {
 listOf("https.proxyHost","https.proxyPort","http.proxyHost","http.proxyPort","http.nonProxyHosts","javax.net.ssl.trustStore").forEach { key->System.getProperty(key)?.let{systemProperty(key,it)} }
 systemProperty("robolectric.dependency.repo.url","https://repo.maven.apache.org/maven2")
} }

tasks.register("toolingInventory") {
    description = "Record resolved build and Lint components for the tooling advisory audit"
    notCompatibleWithConfigurationCache("Audits the current resolved configurations across all modules")
    doLast {
        val rows = sortedSetOf<String>()
        allprojects.forEach { target ->
            val configurations = listOf(target.buildscript.configurations.getByName("classpath")) +
                target.configurations.filter { it.name == "androidLintTool" }
            configurations.forEach { configuration ->
                check(configuration.incoming.resolutionResult.allDependencies.none {
                    it is org.gradle.api.artifacts.result.UnresolvedDependencyResult
                }) { "Incomplete tooling graph: ${target.path} ${configuration.name}" }
                configuration.incoming.resolutionResult.allComponents.forEach { component ->
                    val id = component.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier
                    if (id != null) rows += listOf(target.path, configuration.name, id.group, id.module, id.version).joinToString("\t")
                }
            }
        }
        val output = layout.buildDirectory.file("reports/tooling-coordinates.tsv").get().asFile
        output.parentFile.mkdirs()
        output.writeText("project\tconfiguration\tgroup\tname\tversion\n" + rows.joinToString("\n") + "\n")
    }
}

tasks.register("prepareDependencyLocks") {
    description = "Explicit maintenance only: resolve every previously locked configuration"
    notCompatibleWithConfigurationCache("Explicit cross-project dependency maintenance")
    doFirst {
        check(gradle.startParameter.isWriteDependencyLocks) {
            "This maintenance task requires --write-locks; never include it in the final build gate"
        }
    }
    doLast {
        subprojects.forEach { target ->
            val lock = target.file("gradle.lockfile")
            if (lock.isFile) {
                val entries = lock.readLines().filter { !it.startsWith("#") && it.contains("=") }
                val names = entries
                    .flatMap { it.substringAfter("=").split(",") }.filter { it.isNotEmpty() }.toSortedSet()
                names.forEach { name ->
                    val configuration = target.configurations.findByName(name)
                    if (configuration == null) {
                        // KGP 2.4 no longer registers this old internal configuration.
                        // Keep its historical lock records; never substitute them into a current graph.
                        val retiredKotlinConfiguration = name == "kotlinInternalAbiValidation"
                        check(retiredKotlinConfiguration || entries.none { !it.startsWith("empty=") && name in it.substringAfter("=").split(",") }) {
                            "Missing configuration with locked dependencies: ${target.path}:$name"
                        }
                        logger.lifecycle("Historical configuration not registered: ${target.path}:$name (lock retained, retired KGP configuration=$retiredKotlinConfiguration)")
                    } else {
                        check(configuration.isCanBeResolved) { "Cannot resolve previously locked configuration ${target.path}:$name" }
                        check(configuration.incoming.resolutionResult.allDependencies.none {
                            it is org.gradle.api.artifacts.result.UnresolvedDependencyResult
                        }) { "Incomplete dependency graph: ${target.path}:$name" }
                    }
                }
            }
        }
    }
}
