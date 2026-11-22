// `java` designe l'extension Gradle du projet dans un script Kotlin DSL, et masque donc le
// paquet du meme nom : `java.time.Duration` ne resout pas. L'import leve l'ambiguite.
import java.time.Duration
import java.security.MessageDigest
import com.android.build.api.variant.BuildConfigField

plugins { id("com.android.application"); id("org.jetbrains.kotlin.plugin.compose"); kotlin("plugin.serialization") }
// Proprietary SDK is optional and never part of the versioned source tree. Never silently compile a stub as Samsung.
val samsungAar = providers.gradleProperty("samsungSdkAar")
    .orElse(providers.environmentVariable("SAMSUNG_SDK_AAR")).orNull?.let { file(it) }
// Explicit private Samsung recipes must fail instead of producing the withoutSamsung variant.
check(providers.gradleProperty("requireSamsungSdk").orNull != "true" || samsungAar != null) {
    "Samsung recipe requires samsungSdkAar or SAMSUNG_SDK_AAR (official 1.1.0 AAR)"
}
val recipeSource = providers.exec { commandLine("git","rev-parse","HEAD") }
    .standardOutput.asText.map { it.trim() }.get().also { check(it.matches(Regex("[0-9a-f]{40}"))) }
// D20 is absent unless explicitly selected. No ref/SHA/signing path input is accepted.
val d20OptIn = providers.gradleProperty("d20Qualification").orNull.also {
    check(it == null || it in setOf("true", "false")) { "D20_OPT_IN_MUST_BE_BOOLEAN" }
} == "true"
val d20TestType = providers.gradleProperty("d20TestBuildType").orElse("debug").get().also {
    check(it in setOf("debug", "d20") && (it != "d20" || d20OptIn)) { "D20_TEST_BUILD_TYPE_REFUSED" }
}
if (d20OptIn) {
    val changes = providers.exec { commandLine("git", "status", "--porcelain", "--untracked-files=normal") }
        .standardOutput.asText.get()
    check(changes.isBlank()) { "D20_REQUIRES_A_CLEAN_COMMITTED_SOURCE" }
}
val recipeRun = providers.environmentVariable("GITHUB_RUN_NUMBER").orElse("LOCAL").get()
    .also { check(it=="LOCAL" || it.matches(Regex("[0-9]{1,12}"))) }
samsungAar?.let {
    check(it.isFile && it.length() == 501608L) { "Official Samsung 1.1.0 AAR required" }
    val digest=MessageDigest.getInstance("SHA-256").digest(it.readBytes()).joinToString("") { b -> "%02x".format(b) }
    check(digest == "f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654") { "Samsung AAR checksum mismatch" }
}
tasks.withType<Test>().configureEach {
 // The signing receipt requires zero skipped tests. Run the two synthetic capture
 // exporters in the full suite as well; keep explicit review destinations overridable.
 // No illustration admission, pose data, assertion or signing rule changes here.
 environment("AUDIT_DIR", providers.environmentVariable("AUDIT_DIR")
     .orElse(layout.buildDirectory.dir("reports/illustration-audit").map { it.asFile.absolutePath }).get())
 environment("CAPTURES_DIR", providers.environmentVariable("CAPTURES_DIR")
     .orElse(layout.buildDirectory.dir("reports/outdoor-captures").map { it.asFile.absolutePath }).get())
 // Les causes des echecs termines restent lues dans les rapports JUnit XML
 // (tools/report_test_failures.py), pas dans un tail de log. Le timeout du run63 n'a
 // produit ni rapport complet ni nom du cas bloque : conserver aussi les seuls
 // identifiants de debut permet de localiser ce cas, sans dump de donnees sensibles.
 testLogging {
  // Coarse fixture/test identifiers only. A stalled runner must identify its last
  // started case without dumping model messages, health data, secrets or a heap.
  events("started", "failed", "skipped")
  exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
 }
 // Un blocage doit echouer, pas consommer les six heures du job par defaut. Le gate complet
 // tient en une quinzaine de minutes en local ; la cohorte V1.1 ciblee (plus de 2 200 tests) a
 // atteint 40 minutes sur runner GitHub le 16/11. Soixante-dix gardent de la marge sans laisser
 // un interblocage tourner jusqu'au soir (le blocage d'un test reste coupe a 5 minutes).
 timeout.set(Duration.ofMinutes(70))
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
        versionCode = 59
        versionName = "0.48.1-cw029"
        buildConfigField("boolean", "SAMSUNG_HEALTH_SDK", (samsungAar != null).toString())
        buildConfigField("boolean", "PRIVATE_RECIPE", "false")
        buildConfigField("boolean", "D20_ISOLATED_FIXTURE", "false")
        buildConfigField("String", "SOURCE_REVISION", "\"$recipeSource\"")
        buildConfigField("String", "RECIPE_RUN", "\"$recipeRun\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
 testBuildType = d20TestType
 signingConfigs {
  create("preview") {
   storeFile = providers.environmentVariable("SPORT_PREVIEW_KEYSTORE").orNull?.let { file(it) }
   storePassword = providers.environmentVariable("SPORT_PREVIEW_STORE_PASSWORD").orNull
   keyAlias = providers.environmentVariable("SPORT_PREVIEW_KEY_ALIAS").orNull
   keyPassword = providers.environmentVariable("SPORT_PREVIEW_KEY_PASSWORD").orNull
  }
 }
 buildTypes {
  debug {
   applicationIdSuffix=".debug"
   buildConfigField("boolean", "PRIVATE_RECIPE", "true")
  }
  if (d20OptIn) create("d20") {
   initWith(getByName("debug"))
   applicationIdSuffix=".d20"
   buildConfigField("boolean", "D20_ISOLATED_FIXTURE", "true")
   manifestPlaceholders["d20SourceRevision"] = recipeSource
   matchingFallbacks += listOf("debug")
  }
  create("preview") {
   initWith(getByName("debug"))
   buildConfigField("boolean", "PRIVATE_RECIPE", "true")
   isDebuggable=false
   isJniDebuggable=false
   applicationIdSuffix=".preview"
   // V1.1 lot 8 : signé par apksigner hors de Gradle ; une clé fournie localement reste utilisable.
   if (providers.environmentVariable("SPORT_PREVIEW_KEYSTORE").isPresent) signingConfig=signingConfigs.getByName("preview")
   matchingFallbacks += listOf("debug")
  }
  release { isMinifyEnabled=true; isShrinkResources=true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) } }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
 sourceSets.getByName("main").kotlin.directories += if (samsungAar != null) "src/samsung/kotlin" else "src/withoutSamsung/kotlin"
 // Metadata-only profiler shared by host counter-tests and the disposable native fixture.
 listOf("test", "androidTest").forEach { sourceSets.getByName(it).kotlin.directories += "../tools/native-durability/shared" }
 if (providers.gradleProperty("regionalNativeTest").orNull == "true") {
  // Qualification interne : absente du banc Codex tant que la propriété n'est pas posée.
  sourceSets.getByName("androidTest").kotlin.directories += "src/regionalNativeTest/kotlin"
  sourceSets.getByName("androidTest").assets.srcDir("../regional-archives")
 }
 if (samsungAar != null) {
  sourceSets.getByName("main").kotlin.directories += "../connectors/src/samsungHealth/kotlin"
  sourceSets.getByName("test").kotlin.directories += "src/samsungTest/kotlin"
  sourceSets.getByName("test").kotlin.directories += "../connectors/src/samsungHealthTest/kotlin"
  sourceSets.getByName("androidTest").kotlin.directories += "src/samsungAndroidTest/kotlin"
 }
 buildFeatures { compose=true; buildConfig=true }
 testOptions { unitTests.isIncludeAndroidResources=true; unitTests.all { it.jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED","--add-opens=java.base/java.util=ALL-UNNAMED","--add-opens=java.base/java.io=ALL-UNNAMED","--add-opens=java.base/java.net=ALL-UNNAMED","--add-opens=java.base/java.security=ALL-UNNAMED","--add-opens=java.base/java.text=ALL-UNNAMED","--add-opens=java.base/jdk.internal.access=ALL-UNNAMED","--add-opens=java.desktop/java.awt.font=ALL-UNNAMED","--add-opens=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED") } }
}
dependencies {
 implementation("com.squareup.okhttp3:okhttp:4.12.0")
 implementation("org.maplibre.gl:android-sdk:13.6.1")
 implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.0")
 implementation("com.google.mlkit:genai-prompt:1.0.0-beta5")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
 implementation("androidx.work:work-runtime-ktx:2.11.2")
 testImplementation("androidx.work:work-testing:2.11.2")
 implementation(project(":engine-core")); implementation(project(":content")); implementation(project(":data-local")); implementation(project(":connectors"))
 implementation(project(":experience-2027")); implementation(project(":exercise-visual-2027")); implementation(project(":outdoor-follow"))
 implementation(platform("androidx.compose:compose-bom:2026.09.00")); implementation("androidx.compose.material3:material3"); implementation("androidx.compose.ui:ui"); implementation("androidx.activity:activity-compose:1.13.0"); implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0"); implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
 testImplementation("junit:junit:4.13.2")
 testImplementation(project(":exercise-media-v2")) // Cross-module tempo semantics; no production media adoption.
 testImplementation("org.robolectric:robolectric:4.17"); testImplementation("androidx.test:core:1.7.0"); testImplementation("androidx.compose.ui:ui-test-junit4")
 androidTestImplementation(platform("androidx.compose:compose-bom:2026.09.00")); androidTestImplementation("androidx.compose.ui:ui-test-junit4"); debugImplementation("androidx.compose.ui:ui-test-manifest"); androidTestImplementation("androidx.test:runner:1.7.0"); androidTestImplementation("androidx.test.ext:junit:1.3.0")
}

// Runtime classes used by the already compiled Samsung Parcelable models. No code-generation plugin needed.
dependencies {
 implementation("org.jetbrains.kotlin:kotlin-parcelize-runtime:2.4.20")
 if (samsungAar != null) {
  implementation(files(samsungAar))
  implementation("com.google.code.gson:gson:2.13.2")
 }
}

// The test APK carries its own compiled stamp. App SOURCE_REVISION must be read
// from the installed target at runtime, never an app constant inlined into tests.
androidComponents.onVariants { variant ->
 variant.androidTest?.let { test ->
  requireNotNull(test.buildConfigFields) { "D20_TEST_BUILD_CONFIG_REQUIRED" }.put("D20_SOURCE_REVISION", BuildConfigField("String", "\"$recipeSource\"", null))
  requireNotNull(test.buildConfigFields) { "D20_TEST_BUILD_CONFIG_REQUIRED" }.put("D20_ISOLATED_FIXTURE", BuildConfigField("boolean", (variant.buildType == "d20").toString(), null))
  if (variant.buildType == "d20") test.applicationId.set("com.programmesport.adaptive.d20.test")
 }
}
if (d20OptIn) {
 configurations.getByName("d20Implementation").extendsFrom(configurations.getByName("debugImplementation"))
}
