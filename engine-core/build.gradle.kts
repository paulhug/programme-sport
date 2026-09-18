plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies { api(project(":domain-model")); testImplementation(project(":content")); testImplementation("junit:junit:4.13.2") }
