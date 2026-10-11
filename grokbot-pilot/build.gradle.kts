// Pilote d'intégration Grok Bot 3 : application debug ISOLÉE (applicationId distinct),
// jamais livrée aux utilisateurs, aucune signature release, aucun secret.
plugins { id("com.android.application") }
android {
    namespace = "com.programmesport.pilot"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.programmesport.grokbotpilot"
        minSdk = 34
        targetSdk = 37
        versionCode = 1
        versionName = "pilot-0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(project(":engine-core")); implementation(project(":content"))
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0"); androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:core:1.7.0")
    // Aligne sur la version déjà vérifiée dans gradle/verification-metadata.xml (fichier NON modifié).
    constraints { androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core") { version { strictly("1.10.2") } }; androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-android") { version { strictly("1.10.2") } }; androidTestImplementation("androidx.annotation:annotation") { version { strictly("1.9.1") } } }
}
