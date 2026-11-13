CI fixture recovery — PATCH ONLY, 2026-11-13.

Root owns and applies HealthConnectDensePaginationTest.kt. Checkout source NOT MODIFIED. Exact patch: health-legacy-fixture-root.patch; before/after + BASE/SOURCE SHA included. No app compilation/test, Gradle/Git/CI or Android execution.

CI run43402202075/job131809666306 proves PackageParser requires newer SDK34(current33), inside AndroidTestEnvironment.loadAppPackage_measured before body. Failure excerpt included. Actual app-ui/build.gradle.kts uses Robolectric4.17, minSdk34 and includeAndroidResources=true.

Correction: local runner subclass overrides protected getManifestFactory(Config), ONLY for EXACT sdk=[33] + manifest=Config.NONE + application=android.app.Application. A ManifestFactory returns six-argument ManifestIdentifier with no APK/manifest/resources/assets/libraries. Every other method delegates unchanged to super: class API34/TestSportApplication/resource APK retained. Only the existing legacy policy test opts in.

Actual API33 sandbox/source/SDK records/HealthConnectArchiveReader/codec/page budget remain real. New asserts require Build.VERSION.SDK_INT33 and plain Application. Original test body from Source construction is BYTE IDENTICAL (assertThrows HealthImportFailure, PAGE_NODES, exact requested pageSizes=[250]). Every test name/order preserved. No test ignored/removed, minSdk/manifest/policy/production/gate changed. This fixture makes no claim that the minSdk34 product installs on API33.

Verified upstream Robolectric4.17 APIs (source excerpts included):
https://github.com/robolectric/robolectric/blob/robolectric-4.17/robolectric/src/main/java/org/robolectric/RobolectricTestRunner.java
  protected ManifestFactory getManifestFactory(Config config); documented hook for alternate custom-runner configuration.
https://github.com/robolectric/robolectric/blob/robolectric-4.17/robolectric/src/main/java/org/robolectric/internal/DefaultManifestFactory.java
  ManifestIdentifier identify(Config config): Config.NONE explicitly ignored under Build System API, android_resource_apk retained. An annotation-only fix would fail. Upstream blob d6bfa1d84bc1b4ba1dbbd2267e0d67a358d47d0e.
https://github.com/robolectric/robolectric/blob/robolectric-4.17/robolectric/src/main/java/org/robolectric/internal/ManifestFactory.java
  Single abstract method ManifestIdentifier identify(Config config), Kotlin SAM supported. Blob153b0d1f2027bff0ed3e9e67fe543283c6f8c6ce.
https://github.com/robolectric/robolectric/blob/robolectric-4.17/robolectric/src/main/java/org/robolectric/internal/ManifestIdentifier.java
  public ManifestIdentifier(String packageName,Path manifestFile,Path resDir,Path assetDir,List<ManifestIdentifier> libraries,Path apkFile); nullable paths supported.
https://github.com/robolectric/robolectric/blob/robolectric-4.17/robolectric/src/main/java/org/robolectric/android/internal/AndroidTestEnvironment.java
  loadAppPackage_measured parses ShadowPackageParser only when appManifest.getApkFile()!=null; otherwise constructs synthetic package. Blob0c20ab2ef475b47c3d2018e20b4077c75e38cc53.
https://github.com/robolectric/robolectric/blob/robolectric-4.17/annotations/src/main/java/org/robolectric/annotation/Config.java
  sdk int[],manifest String,application Class<? extends Application> (Kotlin annotation property KClass). Blob07d9c0f942e0ab2e45bb00ae1c905362366962c3.

static-preservation.json is HOST TEXT COMPARISON only, not runtime qualification. Root must compile/run its six-class gated CI set unchanged. No SDK/app local execution performed.
