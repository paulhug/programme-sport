plugins {
    id("com.android.application") version "9.4.0" apply false
    id("com.android.library") version "9.4.0" apply false
    kotlin("jvm") version "2.3.21" apply false
    kotlin("plugin.serialization") version "2.3.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21" apply false
    id("com.google.devtools.ksp") version "2.3.12" apply false
}
allprojects { dependencyLocking { lockAllConfigurations() } }
subprojects { tasks.withType<Test>().configureEach {
 listOf("https.proxyHost","https.proxyPort","http.proxyHost","http.proxyPort","http.nonProxyHosts","javax.net.ssl.trustStore").forEach { key->System.getProperty(key)?.let{systemProperty(key,it)} }
 systemProperty("robolectric.dependency.repo.url","https://repo.maven.apache.org/maven2")
} }
