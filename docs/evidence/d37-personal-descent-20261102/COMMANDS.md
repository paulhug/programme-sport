# Targeted commands

Both commands run through the same Java/toolchain environment and the complete command is protected by `flock /tmp/experience2027-gradle.lock`. Each command first checks `/workspace` free bytes >=1610612736, else exits75 before Gradle.

Core (14 methods):

```
:domain-model:test --tests com.programmesport.ManualProtocolConditionsTest --tests com.programmesport.D37ManualProtocolCompatibilityTest :content:test --tests com.programmesport.ContentEvidenceTest --tests com.programmesport.D37PersonalDescentContentTest :engine-core:test --tests com.programmesport.chemin.c5.D37PersonalDescentTest --continue
```

Application unit UI (12 methods):

```
:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.ManualBenchmarkControllerTest --tests com.programmesport.adaptive.D37ManualBenchmarkControllerTest --tests com.programmesport.adaptive.D37ManualBenchmarkJourneyTest --tests com.programmesport.adaptive.ManualBenchmark2027JourneyTest.manualInputRemainsVolatileUntilTheExactMeasurementIsReviewedAndConfirmed
```

Shared arguments: `--init-script /tmp/candidate-beta1-test-home.init.gradle --dependency-verification=strict --no-daemon --console=plain --max-workers=1 -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21 --init-script /tmp/glm-progress-test-memory.init.gradle -Dorg.gradle.jvmargs=-Xmx1536m`.
