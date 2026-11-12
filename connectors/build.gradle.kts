plugins { id("com.android.library"); kotlin("plugin.serialization") }
android { namespace="com.programmesport.connectors"; compileSdk=37; defaultConfig { minSdk=28; testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner" }; compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 } }
dependencies { api(project(":domain-model")); implementation(project(":engine-core")); api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2"); api("androidx.health.connect:connect-client:1.1.0"); testImplementation("junit:junit:4.13.2") }

// Health Connect's transitive Guava must not reintroduce the vulnerable 31.x releases.
dependencies {
 constraints {
  api("com.google.guava:guava:33.7.2-android") {
   because("Fix CVE-2020-8908 and CVE-2023-2976 (33.7.2 : correctif de sécurité de la 33.7.1, audit V1.1) ; retain the Android artifact")
  }
 }
}
