// `java` designe l'extension Gradle du projet dans un script Kotlin DSL, et masque donc le
// paquet du meme nom : `java.time.Duration` ne resout pas. L'import leve l'ambiguite.
import java.time.Duration

plugins { id("com.android.application"); id("org.jetbrains.kotlin.plugin.compose"); kotlin("plugin.serialization") }
tasks.withType<Test>().configureEach {
 // "started" en plus du format complet : un test qui NE REND PAS LA MAIN ne produit aucune
 // ligne, donc un job bloque ne dit pas lequel. Le journal du gate est deja capture et sa fin
 // reproduite verbatim par la derniere etape du workflow : le dernier test demarre y suffit a
 // nommer le coupable. ~830 lignes pour 415 tests x 2 configurations, en echange d'un
 // diagnostic qui coutait jusqu'ici un runner entier pour rien.
 //
 // RECTIFICATIF, pour que la raison d'etre de ce reglage reste exacte : le run 126 qui l'a
 // motive N'ETAIT PAS bloque. Son etape de test tournait depuis 15 min 30 quand elle a ete
 // annulee, contre ~14 min pour le run precedent — une minute et demie d'ecart, pas dix. La
 // comparaison avait ete faite entre la duree d'une ETAPE et celle d'un JOB complet. Le
 // reglage reste utile pour la raison ci-dessus, mais il n'a corrige aucun blocage reel : ce
 // fichier ne doit pas laisser croire qu'il en existait un.
 testLogging {
  exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
  events("started", "failed")
 }
 // Un blocage doit echouer, pas consommer les six heures du job par defaut. Le gate complet
 // tient en une quinzaine de minutes ; quarante laissent de la marge a un runner lent sans
 // laisser un interblocage tourner jusqu'au soir.
 timeout.set(Duration.ofMinutes(40))
 providers.environmentVariable("SPORT_TEST_JAVA_HOME").orNull?.let { executable = "$it/bin/java" }
 // 366 Robolectric tests x 2 SDK configs (34, 36) in NATIVE graphics mode in a single fork;
 // Gradle's small default heap risks enough GC pressure under CI load to stall the Compose
 // test clock/idling checks (observed as compose.waitUntil timing out on ordinary navigation
 // that normally settles in milliseconds), not just slow individual assertions.
 maxHeapSize = "3g"
 // Raising the heap alone did not resolve a reproducible ComposeTimeoutException pattern
 // (ordinary navigation never completing, confirmed by a semantics-tree dump, on a shifting
 // subset of tests each run). Robolectric's NATIVE graphics mode loads native Skia bindings
 // once per JVM; forcing a fresh fork periodically bounds how much native/graphics state can
 // accumulate across ~730 test executions (366 tests x 2 SDK configs) sharing one process.
 forkEvery = 40L
}
android {
 namespace="com.programmesport.adaptive"; compileSdk=37
    defaultConfig {
        applicationId = "com.programmesport.adaptive"
        minSdk = 34
        targetSdk = 37
        versionCode = 48
        versionName = "0.38.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
 signingConfigs {
  create("preview") {
   storeFile = providers.environmentVariable("SPORT_PREVIEW_KEYSTORE").orNull?.let { file(it) }
   storePassword = providers.environmentVariable("SPORT_PREVIEW_STORE_PASSWORD").orNull
   keyAlias = providers.environmentVariable("SPORT_PREVIEW_KEY_ALIAS").orNull
   keyPassword = providers.environmentVariable("SPORT_PREVIEW_KEY_PASSWORD").orNull
  }
 }
 buildTypes {
  debug { applicationIdSuffix=".debug" }
  create("preview") {
   initWith(getByName("debug"))
   isDebuggable=false
   isJniDebuggable=false
   applicationIdSuffix=".preview"
   signingConfig=signingConfigs.getByName("preview")
   matchingFallbacks += listOf("debug")
  }
  release { isMinifyEnabled=true; isShrinkResources=true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) } }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
 buildFeatures { compose=true; buildConfig=true }
 testOptions { unitTests.isIncludeAndroidResources=true; unitTests.all { it.jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED","--add-opens=java.base/java.util=ALL-UNNAMED","--add-opens=java.base/java.io=ALL-UNNAMED","--add-opens=java.base/java.net=ALL-UNNAMED","--add-opens=java.base/java.security=ALL-UNNAMED","--add-opens=java.base/java.text=ALL-UNNAMED","--add-opens=java.base/jdk.internal.access=ALL-UNNAMED","--add-opens=java.desktop/java.awt.font=ALL-UNNAMED","--add-opens=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED") } }
}
dependencies {
 implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.0")
 implementation("androidx.work:work-runtime-ktx:2.11.2")
 testImplementation("androidx.work:work-testing:2.11.2")
 implementation(project(":engine-core")); implementation(project(":content")); implementation(project(":data-local")); implementation(project(":connectors"))
 implementation(platform("androidx.compose:compose-bom:2026.09.00")); implementation("androidx.compose.material3:material3"); implementation("androidx.compose.ui:ui"); implementation("androidx.activity:activity-compose:1.13.0"); implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0"); implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
 testImplementation("junit:junit:4.13.2")
 testImplementation("org.robolectric:robolectric:4.17"); testImplementation("androidx.test:core:1.7.0"); testImplementation("androidx.compose.ui:ui-test-junit4")
 androidTestImplementation(platform("androidx.compose:compose-bom:2026.09.00")); androidTestImplementation("androidx.compose.ui:ui-test-junit4"); debugImplementation("androidx.compose.ui:ui-test-manifest"); androidTestImplementation("androidx.test:runner:1.7.0"); androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
