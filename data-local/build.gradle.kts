plugins { id("com.android.library"); kotlin("plugin.serialization"); id("com.google.devtools.ksp") }
android { namespace="com.programmesport.datalocal"; compileSdk=37; defaultConfig { minSdk=28; testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner" }; compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 } }
dependencies { api(project(":domain-model")); implementation("net.zetetic:sqlcipher-android:4.19.0@aar"); implementation(project(":engine-core")); api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2"); api("androidx.room:room-runtime:2.8.5"); ksp("androidx.room:room-compiler:2.8.5"); androidTestImplementation(project(":content")); androidTestImplementation("androidx.room:room-testing:2.8.5"); androidTestImplementation("androidx.test:runner:1.7.0"); androidTestImplementation("androidx.test.ext:junit:1.3.0"); testImplementation("junit:junit:4.13.2") }
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
// Variant API avoids AGP 9.4's legacy AndroidLibrarySourceSet cast; schemas remain one source.
androidComponents.onVariants { variant ->
    variant.deviceTests.values.forEach { test -> test.sources.assets?.addStaticSourceDirectory("schemas") }
}
