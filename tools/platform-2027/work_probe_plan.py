#!/usr/bin/env python3
"""Print a bounded Work-only test selection; never run Gradle, CI or Claude overlays."""
import argparse
import json
import shlex

GROUPS = {
    "health": [
        "*HealthFineSessionPerformanceTest.twoPageLimit*",
        "*HealthFineSessionPerformanceTest.sessionCannotLeak*",
        "*HealthPlatformPerformanceTest.importsAndRevisionsAfterWarmPreparationRemainVisible",
        "*HealthPlatformPerformanceTest.occupiedSourceIntervalsCoverDstWithoutInventedReceiptDays",
        "*HealthPlatformPerformanceTest.sparseFineAggregatesKeepOriginalPrecisionSourcesAndCorrections",
        "*HealthPlatformPerformanceTest.denseSeriesNeverCountsItsScalarSummaryAsAnOriginalPoint",
    ],
    "reopen": [
        "*PlatformDurableRecoveryTest", "*HealthPortableRecoveryTest", "*ColdRepositoryRecoveryTest",
    ],
    "map": ["*MapNativeLifetimeTest", "*MapLibreTransportTest", "*NativeMapGestureHostTest"],
    "privacy": ["*PrivacyOwnerRecoveryTest"],
    "security": ["*RepositoryRestoreSafetyTest", "*EditorialPersistenceTest", "*EncryptedBackupIntegrationTest", "*AppLockControllerTest", "*PrivacyOwnerRecoveryTest"],
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("groups", nargs="+", choices=GROUPS)
    parser.add_argument("--measure-health", action="store_true", help="Explicitly add the fine-window/heads synthetic measurement; never the earlier dashboard benchmark")
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    if args.measure_health and "health" not in args.groups:
        parser.error("--measure-health requires the health group")
    filters = list(dict.fromkeys(test for group in args.groups for test in GROUPS[group]))
    if args.measure_health:
        filters.append("*HealthFineSessionPerformanceTest.repeatedFineWindowsKeepExactRecordsAndReducePageReadsWithoutAnIndexMigration")
    command = ["./gradlew", "--no-daemon", "--dependency-verification=strict", ":app-ui:testDebugUnitTest"]
    for test in filters:
        command.extend(["--tests", test])
    result = {
        "groups": list(dict.fromkeys(args.groups)), "measurementOptIn": args.measure_health,
        "argv": command, "executesAnything": False,
        "scope": "Work only; real Android compile + selected Robolectric tests; no Claude overlays, full gate, CI or APK",
        "limits": "Framework SQLite/Java AEAD and simulated lifecycle; not SQLCipher JNI, OS process death or Galaxy GPU",
    }
    print(json.dumps(result, indent=2) if args.json else shlex.join(command))


if __name__ == "__main__":
    main()
