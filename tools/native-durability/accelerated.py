#!/usr/bin/env python3
"""KVM-only disposable emulator; no TCG, user build, signing key or APK publication."""
import argparse
import json
import os
from pathlib import Path
import re
import signal
import shutil
import subprocess
import sys
import tempfile
import time

ROOT = Path(__file__).resolve().parents[2]
LIBRARY = "com.programmesport.NativeDatabaseDurabilityTest"
PLATFORM_METHODS = (
    "isolatedInferenceServiceReportsMissingWeightsAndRebindsAfterRealProcessDeath",
    "embeddedLiteRtJniIsCallableWithoutAWeightOrAnInferenceClaim",
    "nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation",
    "nativeQueriedMarkerRejectsAnotherFixButAllowsSdkTileQuantization",
    "nativeMapRendersLatestInjectedAndroidFixAfterInterruptedCameraAndLifecycle",
    "nativeCipherHealthSummaryPagesDenseYearsAndDrillsToOriginal",
    "nativeCipherMillionFinePointsRevisitAndReopenExactly",
    "realActivityRecreationKeepsCommittedDataAndViewModelDraftOutOfTheBundle",
    "productionOfflineFactoryReopensReadyPackagesAndNeverPromotesAPartialDownload",
    "realForegroundServiceRejectsOldNotificationAndStopsAfterDurableFinish",
)

FUNCTIONAL_METHODS = (
    "sessionNavigationNotificationActivityRecreationAndActualFinish",
    "globalSearchKeyboardCanonicalExerciseReturnAndActivityRecreation",
)

DISPOSABLE_PARTITION_MB = 2048
MINIMUM_FREE_BYTES = 8 * 1024**3

# K already qualified library + reader, million fine points, Binder missing weights
# and production offline storage. These are the six incomplete platform boundaries.
PENDING_K = (
    ("service", "realForegroundServiceRejectsOldNotificationAndStopsAfterDurableFinish", 180),
    ("jni", "embeddedLiteRtJniIsCallableWithoutAWeightOrAnInferenceClaim", 90),
    ("raster", "nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation", 180),
    ("map-lifecycle", "nativeMapRendersLatestInjectedAndroidFixAfterInterruptedCameraAndLifecycle", 180),
    ("activity", "realActivityRecreationKeepsCommittedDataAndViewModelDraftOutOfTheBundle", 180),
    ("health-dense", "nativeCipherHealthSummaryPagesDenseYearsAndDrillsToOriginal", 300),
)


def suite_plan(campaign):
    if campaign == "candidate-beta1-sport":
        base = [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes"]
        return [("beta1-session", base + ["com.programmesport.adaptive.NativeFunctionalConvergenceTest#sessionNavigationNotificationActivityRecreationAndActualFinish"], 600, False),
                ("beta1-week", base + ["com.programmesport.adaptive.NativeFunctionalConvergenceTest#weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity"], 720, False)]
    if campaign == "experience-batch":
        base = [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes"]
        return [("batch-origin-return", base + ["com.programmesport.adaptive.NativeFunctionalConvergenceTest#originReturnAfterLongConversationSurvivesShortLandscapeFontAndRealIme"], 600, False),
                ("batch-health-only", base + ["com.programmesport.adaptive.NativeFunctionalConvergenceTest#healthOnlyTimelineKeepsItsOriginFreshAndDropsItWhenConsentIsRevoked"], 360, False)]
    if campaign == "cross-integration":
        return suite_plan("outdoor-reliability") + [
            ("native-chapters-share", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes",
             "com.programmesport.adaptive.NativeFunctionalConvergenceTest#widgetHostAndChapterImageUseRealAndroidAndReturnWithoutSharingPrivateData"], 300, False),
        ]
    if campaign == "outdoor-reliability":
        base = [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes"]
        return [
            ("outdoor-raster-policy", base + ["com.programmesport.adaptive.NativeOutdoorReliabilityTest#noStoreRasterActuallyChangesPixelsAfterConsentAndLifecycleRetry"], 360, False),
            ("outdoor-free-camera", base + ["com.programmesport.adaptive.NativeOutdoorReliabilityTest#aFreeNativeCameraKeepsItsTargetWhileTheActualRenderedMarkerUpdates"], 360, False),
            ("outdoor-raster-lifecycle", base + ["com.programmesport.adaptive.NativePlatformDurabilityTest#nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation"], 360, False),
            ("outdoor-injected-position", base + ["com.programmesport.adaptive.NativePlatformDurabilityTest#nativeMapRendersLatestInjectedAndroidFixAfterInterruptedCameraAndLifecycle"], 360, False),
        ]
    if campaign == "p6-functional":
        return [("native-p6-functional", [sys.executable,"tools/native-durability/ui_platform.py","--disposable-install","--classes",
            "com.programmesport.adaptive.NativeFunctionalConvergenceTest#timelineP6ComparesThreeHypothesesAndInvalidatesWithoutWriting"],900,False)]
    if campaign == "p5-continuity":
        return [("native-p5-continuity", [sys.executable,"tools/native-durability/ui_platform.py","--disposable-install","--classes",
            "com.programmesport.adaptive.NativeFunctionalConvergenceTest#timelineP5ReadsCivilHistoryAndDeclaredFutureWithoutWritingTheJournal"],900,False)]
    if campaign in ("health-performance", "health-performance-baseline"):
        base=[sys.executable,"tools/native-durability/ui_platform.py","--disposable-install","--classes"]
        health=[
            ("native-dense-health",base+["com.programmesport.adaptive.NativePlatformDurabilityTest#nativeCipherMillionFinePointsRevisitAndReopenExactly","--retain-health-fixture"],1200,True),
            ("native-health-process",base+["com.programmesport.adaptive.NativePlatformDurabilityTest#nativeCipherFineHistoryReopensInAFreshProcessExactly"],300,False),
        ]
        if campaign=="health-performance-baseline":return health
        # The first two cases now condition both sides identically: a fresh
        # million-point archive and a distinct process, before any UI journey.
        return health+suite_plan("experience-week-review")+[
            ("native-journal-correction",base+["com.programmesport.adaptive.NativeFunctionalConvergenceTest#journalCorrectionAfterSixMonthsRecreatesWithoutAFalseCompletedActivity"],300,False),
        ]+[
            ("native-health-return",base+["com.programmesport.adaptive.NativeFunctionalConvergenceTest#healthSourceReturnSurvivesARealConversationAndItsEvidenceDialog"],360,False),
        ]
    if campaign in ("functional-convergence", "functional-health-followup"):
        base = [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes"]
        # This harness retains the owned database/Keystore between invocations. The
        # million-point fixture requires an empty health archive and cleans its own data.
        health = [
            ("native-dense-health", base + ["com.programmesport.adaptive.NativePlatformDurabilityTest#nativeCipherMillionFinePointsRevisitAndReopenExactly"], 1200, True),
            ("native-health-return", base + ["com.programmesport.adaptive.NativeFunctionalConvergenceTest#healthSourceReturnSurvivesARealConversationAndItsEvidenceDialog"], 360, False),
        ]
        if campaign == "functional-health-followup":
            return health
        return suite_plan("experience-week-review") + [
            ("native-journal-correction", base + ["com.programmesport.adaptive.NativeFunctionalConvergenceTest#journalCorrectionAfterSixMonthsRecreatesWithoutAFalseCompletedActivity"], 300, False),
        ] + health
    if campaign == "experience-week-review":
        base = [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes"]
        return [
            ("native-week-p4", base + ["com.programmesport.adaptive.NativeFunctionalConvergenceTest#copilotImeRotationRecreationAndDecisionKeepControlsAndJournalCanonical"], 720, False),
            ("native-week-context", base + ["com.programmesport.adaptive.NativeFunctionalConvergenceTest#copilotContextRecreationAndBothBackStepsRestoreReviewedSection"], 360, False),
        ]
    if campaign == "experience-navigation-repair":
        # Capture and native map received on 9c22eb23; only notification remains.
        base = [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes"]
        return [(name, base + ["com.programmesport.adaptive.NativeOutsideAppTest#" + method], 180, False) for name,method in (
            ("native-notification", "sessionNotificationShowsCommittedProgressAndLeavesAtTheEnd"),
        )]
    if campaign == "experience-final":
        return [("experience-captures", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes",
            "com.programmesport.adaptive.NativeFunctionalConvergenceTest#assembledExperienceCriticalCorrectionsForClaude"], 900, False)]
    if campaign == "experience-captures":
        # New integrated surfaces and transaction path; each invocation has its own
        # instrumentation lifecycle and bounded receipt. Outdoor is last because
        # its process-death fixture deliberately clears its disposable data.
        base = [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes"]
        rows = [(name, base + ["com.programmesport.adaptive." + case], budget, False) for name, case, budget in (
            ("native-week-p4", "NativeFunctionalConvergenceTest#weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity", 360),
            ("native-session", "NativeFunctionalConvergenceTest#sessionNavigationNotificationActivityRecreationAndActualFinish", 360),
            ("experience-captures", "NativeFunctionalConvergenceTest#assembledExperienceCapturesForClaude", 600),
            ("native-records-body", "NativeFunctionalConvergenceTest#recordsOpenTheirCanonicalSourceAndBodyPeriodSurvivesShareAndThreadReturn", 300),
            ("native-outside", "NativeOutsideAppTest", 300),
            ("native-widget-share", "NativeFunctionalConvergenceTest#widgetHostAndChapterImageUseRealAndroidAndReturnWithoutSharingPrivateData", 300),
            ("native-restore", "NativePlatformDurabilityTest#aquaticLearningAndOutdoorDocumentsRestoreOnAndroidWithoutDuplicatingFacts", 300),
            ("native-map", "NativePlatformDurabilityTest#nativeMapMovesBetweenPlannerAndOutingWithoutRecreationOrCameraLoss", 240),
        )]
        return rows + [("candidate-outdoor", [sys.executable, "tools/native-durability/outdoor_receipt.py"], 1200, False)]
    if campaign == "outdoor-fidelity":
        # Receive ownership, recenter and injected position/lifecycle, once each.
        return suite_plan("position-order")[:1]
    if campaign == "reliability-consolidated":
        converged = suite_plan("multisport-convergence")
        # Outdoor's terminal process-death receipt clears its disposable application data.
        # Run the other app suites while the fixture marker still exists; keep the guard intact.
        return converged[:-1] + suite_plan("health-history-baseline") + converged[-1:]
    if campaign == "assistant-repair":
        return [("assistant-repair", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes",
            "com.programmesport.adaptive.NativePlatformDurabilityTest#isolatedInferenceServiceReportsMissingWeightsAndRebindsAfterRealProcessDeath"], 300, False)] + suite_plan("health-initial-read")
    if campaign == "health-initial-read":
        return suite_plan("health-history-baseline")[:1]
    if campaign == "assistant-integration":
        return [("assistant-integration", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes",
            "com.programmesport.adaptive.NativeFunctionalConvergenceTest#sessionNavigationNotificationActivityRecreationAndActualFinish," +
            "com.programmesport.adaptive.NativePlatformDurabilityTest#isolatedInferenceServiceReportsMissingWeightsAndRebindsAfterRealProcessDeath"], 600, False)]
    if campaign == "health-history-baseline":
        return [("health-history", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install",
            "--classes", "com.programmesport.adaptive.NativePlatformDurabilityTest#nativeCipherMillionFinePointsRevisitAndReopenExactly"], 1200, True),
            ("files-resume", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes",
                "com.programmesport.adaptive.NativeFunctionalConvergenceTest#contentResolverTcxPreviewSurvivesActivityRecreationAndFailedReplacementWithoutImplicitImport," +
                "com.programmesport.adaptive.NativePlatformDurabilityTest#aquaticLearningAndOutdoorDocumentsRestoreOnAndroidWithoutDuplicatingFacts"], 300, False)]
    if campaign == "multisport-convergence":
        platform = "com.programmesport.adaptive.NativePlatformDurabilityTest#"
        functional = "com.programmesport.adaptive.NativeFunctionalConvergenceTest#"
        return [
            ("converged-storage", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes",
                platform + "aquaticLearningAndOutdoorDocumentsRestoreOnAndroidWithoutDuplicatingFacts" + "," +
                platform + "all201ExerciseSheetsLoadFromTheInstalledApplicationResources" + "," +
                platform + "isolatedInferenceServiceReportsMissingWeightsAndRebindsAfterRealProcessDeath" + "," +
                platform + "embeddedLiteRtJniIsCallableWithoutAWeightOrAnInferenceClaim" + "," +
                platform + "realForegroundServiceRejectsOldNotificationAndStopsAfterDurableFinish"], 600, False),
            ("converged-journeys", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--classes",
                functional + "programCatalogDisclosureCreatesOnlyTheChosenGoalAndOpensItsExactProtocol" + "," +
                functional + "studioModelCorrectionRecreationAndPerformedWorkRemainCanonical" + "," +
                functional + "aquaticPreparationManualPoolReportAndRecreationKeepHumanEvidenceSeparate" + "," +
                functional + "sessionNavigationNotificationActivityRecreationAndActualFinish"], 900, False),
            ("converged-migrations", [sys.executable, "tools/native-durability/run.py", "--classes",
                "com.programmesport.NativeMigrationDurabilityTest,com.programmesport.NativeSportJournalTest"], 600, False),
            ("converged-outdoor", [sys.executable, "tools/native-durability/outdoor_receipt.py"], 1200, False),
        ]
    if campaign == "pedagogy-resources":
        return [("pedagogy-resources", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install",
            "--classes", "com.programmesport.adaptive.NativePlatformDurabilityTest#all201ExerciseSheetsLoadFromTheInstalledApplicationResources"], 180, False)]
    if campaign == "journal-order":
        base=[sys.executable,"tools/native-durability/run.py","--classes"]
        case="com.programmesport.NativeJournalRecoveryTest#sessionJournalRestoresResultsTimersPauseReplaysAndUncertainBootWithoutAutoValidation"
        preceding="com.programmesport.NativeDatabaseDurabilityTest,com.programmesport.NativeJournalRecoveryTest"
        return [("journal-alone",base+[case],360,False),
                ("journal-after-database",base+[preceding],600,False)]
    if campaign == "position-order":
        base=[sys.executable,"tools/native-durability/ui_platform.py","--disposable-install","--classes"]
        raster="com.programmesport.adaptive.NativePlatformDurabilityTest#nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation"
        position="com.programmesport.adaptive.NativePlatformDurabilityTest#nativeMapRendersLatestInjectedAndroidFixAfterInterruptedCameraAndLifecycle"
        dense="com.programmesport.adaptive.NativePlatformDurabilityTest#nativeCipherHealthSummaryPagesDenseYearsAndDrillsToOriginal"
        pair=raster+","+position
        return [("position-after-raster",base+[pair],360,False),
                ("position-alone",base+[position],180,False),
                ("position-after-health",base+[dense+","+position],360,False)]
    if campaign == "functional":
        return suite_plan("beta")[2:3]
    if campaign == "platform":
        return suite_plan("full")[1:]
    if campaign == "beta":
        # Même banc de production : étendre la sélection, pas remplacer ses preuves.
        # Le budget comprend PBKDF2 sans en changer la dose ni les algorithmes.
        library = tuple("com.programmesport." + name for name in (
            "NativeDatabaseDurabilityTest", "NativeJournalRecoveryTest", "NativeHealthDurabilityTest",
            "NativeMigrationDurabilityTest", "NativeProcessDeathTest", "NativeSportJournalTest"))
        return [("beta-library", [sys.executable, "tools/native-durability/run.py", "--classes", ",".join(library),
                 "--force-stop"], 900, False)] + suite_plan("full")[1:] + [
            ("functional", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install",
                 "--classes", ",".join("com.programmesport.adaptive.NativeFunctionalConvergenceTest#"+name for name in FUNCTIONAL_METHODS)], 600, False),
            ("outdoor",[sys.executable,"tools/native-durability/outdoor_receipt.py"],1200,False)]
    if campaign in {"pending-K", "pending-Q"}:
        pending = PENDING_K if campaign == "pending-K" else tuple(row for row in PENDING_K if row[0] in {"raster", "map-lifecycle"})
        return [(name, [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install",
                    "--classes", "com.programmesport.adaptive.NativePlatformDurabilityTest#" + method]
                    + (["--force-stop"] if name == "activity" else []), timeout, False)
                for name, method, timeout in pending]
    return [
        ("library", [sys.executable, "tools/native-durability/run.py", "--classes", LIBRARY, "--force-stop"], 600, False),
        ("platform", [sys.executable, "tools/native-durability/ui_platform.py", "--disposable-install", "--force-stop",
            "--classes", ",".join("com.programmesport.adaptive.NativePlatformDurabilityTest#" + x for x in PLATFORM_METHODS)], 600, True),
    ]


def run_suites(suites, adb, serial, output, report):
    failures = []
    report["suites"] = []
    for name, invocation, timeout, require_fine in suites:
        row = dict(suite=name, timeoutSeconds=timeout, status="NOT_COMPLETED")
        report["suites"].append(row)
        try:
            subprocess.run(invocation + ["--adb", str(adb), "--serial", serial,
                "--timeout", str(timeout), "--output", str(output / name)], cwd=ROOT,
                check=True, timeout=timeout + 180)
            if require_fine and not (output / name / "fine-history.json").is_file():
                raise ValueError("Validated million-point cost receipt missing")
            row["status"] = "VALIDÉ INSTRUMENTATION"
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired, ValueError) as error:
            row.update(status="FAILED_OR_INCOMPLETE", category=type(error).__name__)
            failures.append(dict(suite=name, category=type(error).__name__))
        # Keep the completion of each case even if a later case exhausts the job.
        report["failures"] = failures
        (output / "accelerated.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
    return failures


def command(args, *, env=None, timeout=60, input=None):
    result = subprocess.run(args, cwd=ROOT, env=env, input=input, capture_output=True,
                            text=True, timeout=timeout)
    if result.returncode:
        raise RuntimeError("Native harness command refused: " + Path(args[0]).name)
    return result.stdout


def launch_diagnostics(log, returncode):
    """Categories only: never export paths, gRPC tokens, URLs or raw host logs."""
    result=dict(exitCode=returncode, signals=[name for name, pattern in (
        ("AVD_NOT_FOUND", r"unknown avd|cannot find avd|avd.*not found"),
        ("AVD_CONFIG_MISSING", r"could not.*(avd|config)\.ini|missing.*config\.ini|avd.*ini.*not found"),
        ("AVD_ALREADY_RUNNING", r"running multiple emulators.*same avd|another emulator.*running|avd.*already.*running"),
        ("PORT_IN_USE", r"address already in use|port.*(in use|already used)|could not.*bind"),
        ("IMAGE_NOT_FOUND", r"cannot find.*system|broken avd system path|system image.*missing"),
        ("DISK_SPACE_LOW", r"not enough.*(disk|space)|insufficient.*(disk|space)|no space left on device"),
        ("AVD_WRITE_FAILED", r"(cannot|could not|failed to).*create.*(userdata|data partition)|permission denied.*(avd|userdata)"),
        ("GPU_MODE_UNSUPPORTED", r"invalid.*gpu|unknown.*gpu|unsupported.*gpu|invalid gpu mode"),
        ("GRAPHICS_INITIALIZATION_FAILED", r"failed to initialize.*(gl|vulkan)|cannot initialize.*(gl|vulkan)"),
        ("QT_PLUGIN_FAILED", r"could not.*qt platform plugin|no qt platform plugin|qt.*xcb"),
        ("KVM_FAILED", r"could not.*kvm|permission denied.*kvm|kvm.*not supported"),
        ("HOST_MEMORY_LOW", r"not enough.*(ram|memory)|insufficient.*(ram|memory)"),
        ("HOST_LIBRARY_MISSING", r"error while loading shared libraries|cannot open shared object file"),
        ("PANIC_OR_FATAL", r"\bpanic\b|\bfatal\b|segmentation fault"),
    ) if re.search(pattern, log, re.IGNORECASE)])
    numbers=re.findall(r'(?i)\b(available|need(?:ed)?|required)\s*:?\s*([0-9]{1,12}(?:\.[0-9]{1,6})?)\s*(GiB|MiB|KiB|GB|MB|KB|bytes)\b',log)
    if numbers:
        result['diskCapacity']={('available' if key.lower()=='available' else 'required'):dict(amount=float(value),unit=unit)
            for key,value,unit in numbers}
    return result


def isolated_avd_environment(directory):
    """Keep all SDK user/emulator state inside this owned fixture, never the runner's AVD registry."""
    directory = Path(directory)
    locations = {"ANDROID_USER_HOME": directory / "user",
                 "ANDROID_EMULATOR_HOME": directory / "emulator",
                 "ANDROID_AVD_HOME": directory / "avd", "TMPDIR": directory / "tmp"}
    for path in locations.values():
        path.mkdir(parents=True, exist_ok=True)
    return dict(os.environ, **{key: str(value) for key, value in locations.items()})



def owned_avd_command(manager, avd_name, directory):
    """Do not rely on avdmanager's version-dependent default data directory."""
    target = Path(directory) / "avd" / (avd_name + ".avd")
    return [str(manager), "create", "avd", "--name", avd_name,
            "--path", str(target),
            "--package", "system-images;android-34;google_apis;x86_64",
            "--device", "pixel_2"]



def partition_bytes(value):
    match = re.fullmatch(r"([0-9]{1,13})([KMG]?B?)", value.strip(), re.IGNORECASE)
    if not match:
        return None
    unit = match.group(2).upper().removesuffix("B")
    return int(match.group(1)) * {"": 1, "K": 1024, "M": 1024**2, "G": 1024**3}[unit]


def configure_owned_data_partition(directory, avd_name):
    """Configure actual userdata, not the CLI's separate system partition."""
    root = Path(directory)
    avd = root / "avd" / (avd_name + ".avd")
    config = avd / "config.ini"
    for candidate in (root, root / "avd", avd, config):
        if candidate.is_symlink():
            raise ValueError("Refusing symlink in owned AVD configuration")
    if not config.is_file() or not config.resolve().is_relative_to(root.resolve()):
        raise ValueError("Owned AVD config missing")
    lines = config.read_text().splitlines()
    properties = dict(line.split("=", 1) for line in lines if "=" in line and not line.lstrip().startswith("#"))
    previous = partition_bytes(properties.get("disk.dataPartition.size", ""))
    size = DISPOSABLE_PARTITION_MB * 1024**2
    replacements = {"disk.dataPartition.size": str(size),
                    "disk.dataPartition.path": str(avd / "userdata-qemu.img")}
    kept = [line for line in lines if line.split("=", 1)[0].strip() not in replacements]
    config.write_text("\n".join(kept + [key + "=" + value for key, value in replacements.items()]) + "\n")
    checked = dict(line.split("=", 1) for line in config.read_text().splitlines() if "=" in line)
    if partition_bytes(checked.get("disk.dataPartition.size", "")) != size:
        raise ValueError("Userdata configuration not applied")
    return dict(previousDataPartitionBytes=previous, configuredDataPartitionBytes=size,
                explicitOwnedDataPath=True)


def owned_storage(directory):
    """Only aggregate sizes of this fixture; no file names or host paths in reports."""
    allocated = logical = files = 0
    for root, dirs, names in os.walk(directory, followlinks=False):
        for name in names:
            item = Path(root) / name
            if item.is_symlink():
                continue
            info = item.stat()
            allocated += info.st_blocks * 512
            logical += info.st_size
            files += 1
    return dict(allocatedBytes=allocated, logicalBytes=logical, files=files)


def stop_owned_emulator(process):
    """Stop the launcher's whole session before its AVD files are removed, including orphaned qemu."""
    if process is None:
        return
    try:
        os.killpg(process.pid, signal.SIGTERM)
    except ProcessLookupError:
        pass
    try:
        process.wait(timeout=20)
    except subprocess.TimeoutExpired:
        pass
    finally:
        # A launcher may have exited while a child is still using its disk images.
        try:
            os.killpg(process.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass
        process.wait(timeout=10)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--preflight-only", action="store_true",
                        help="Prove emulator boot before building; runs no instrumentation")
    parser.add_argument("--campaign", choices=("candidate-beta1-sport", "experience-batch", "cross-integration", "outdoor-reliability", "p6-functional", "p5-continuity", "health-performance", "health-performance-baseline", "functional-health-followup", "functional-convergence", "experience-week-review", "experience-final", "experience-captures", "experience-navigation-repair", "full", "pending-K", "pending-Q", "beta", "platform", "position-order", "functional", "journal-order", "pedagogy-resources", "multisport-convergence", "health-history-baseline", "reliability-consolidated", "assistant-integration", "health-initial-read", "assistant-repair", "outdoor-fidelity"), default="full")
    parser.add_argument("--diagnostic-only",action="store_true",help="Surcouche de test : aucun verdict de qualification du HEAD")
    args = parser.parse_args()
    args.output = args.output.resolve()
    args.output.mkdir(parents=True, exist_ok=True)
    report = dict(source_sha=command(["git", "rev-parse", "HEAD"]).strip(),
                  acceleration="KVM required, no software CPU fallback", api=34,
                  samsungOfficialSdk=False, realGemmaWeights=False, Galaxy_physique="NON TESTÉ",
                  gpu="software emulator, no Galaxy GPU claim", gpuMode="software",
                  preflightOnly=args.preflight_only, campaign=args.campaign, diagnosticOnly=args.diagnostic_only, status="NOT_COMPLETED")
    sdk = Path(os.environ["ANDROID_HOME"])
    emulator = sdk / "emulator/emulator"
    adb = sdk / "platform-tools/adb"
    manager = sdk / "cmdline-tools/latest/bin/avdmanager"
    process = None
    temporary = None
    try:
        report["phase"] = "KVM_CHECK"
        if not os.access("/dev/kvm", os.R_OK | os.W_OK):
            raise RuntimeError("KVM unavailable; refusing TCG")
        command([str(emulator), "-accel-check"])
        version = (sdk / "emulator/source.properties").read_text()
        match = re.search(r"^Pkg.Revision\s*=\s*([0-9.]+)\s*$", version, re.MULTILINE)
        report["emulatorVersion"] = match.group(1) if match else "UNKNOWN"
        # The directory owner deliberately outlives the emulator process. A with-block
        # here would remove live images on preflight return, before the outer finally.
        temporary = tempfile.TemporaryDirectory(prefix="work-native-avd-")
        environment = isolated_avd_environment(temporary.name)
        avd_name = "work-native-" + Path(temporary.name).name.removeprefix("work-native-avd-")
        report["phase"] = "DISK_CHECK"
        report["storage"] = dict(freeBeforeAvdBytes=shutil.disk_usage(temporary.name).free,
                                 requiredFreeBytes=MINIMUM_FREE_BYTES,
                                 disposablePartitionMb=DISPOSABLE_PARTITION_MB)
        if report["storage"]["freeBeforeAvdBytes"] < MINIMUM_FREE_BYTES:
            raise RuntimeError("Insufficient disk for disposable emulator; refusing launch")
        report["phase"] = "AVD_CREATE"
        command(owned_avd_command(manager, avd_name, temporary.name),
                env=environment, timeout=90, input="no\n")
        report["storage"].update(configure_owned_data_partition(temporary.name, avd_name))
        initial = sdk / "system-images/android-34/google_apis/x86_64/userdata.img"
        report["storage"]["initialUserdataImageBytes"] = initial.stat().st_size if initial.is_file() else None
        # 'software' selects a supported renderer (indirect modes were deprecated
        # in emulator 36.4.9). Software graphics still require KVM for the CPU.
        report["phase"] = "EMULATOR_BOOT"
        boot_started = time.monotonic()
        # This volatile log is never uploaded; only whitelisted categories survive.
        with tempfile.TemporaryFile(mode="w+b") as launch_log:
            try:
                process = subprocess.Popen([str(emulator), "-avd", avd_name, "-port", "5554",
                    "-accel", "on", "-gpu", "software", "-no-window", "-no-audio",
                    "-no-snapshot", "-no-boot-anim", "-camera-back", "none", "-camera-front", "none",
                    "-cores", "2", "-memory", "3072"], env=environment,
                    stdout=launch_log, stderr=subprocess.STDOUT, start_new_session=True)
                serial = "emulator-5554"
                command([str(adb), "start-server"])
                deadline = time.monotonic() + 240
                while time.monotonic() < deadline:
                    if process.poll() is not None:
                        raise RuntimeError("Accelerated emulator exited before boot")
                    probe = subprocess.run([str(adb), "-s", serial, "shell", "getprop", "sys.boot_completed"],
                                           capture_output=True, text=True, timeout=15)
                    if probe.returncode == 0 and probe.stdout.strip() == "1":
                        break
                    time.sleep(2)
                else:
                    raise RuntimeError("Accelerated boot timed out; no TCG retry")
                report["bootSeconds"] = round(time.monotonic() - boot_started, 3)
            finally:
                launch_log.seek(0, os.SEEK_END)
                launch_log.seek(max(0, launch_log.tell() - 1_048_576))
                report["launchDiagnostics"] = launch_diagnostics(
                    launch_log.read().decode("utf-8", errors="replace"),
                    process.poll() if process else None)
        command([str(adb), "-s", serial, "shell", "input", "keyevent", "82"])
        if args.preflight_only:
            report["status"] = "ENVIRONMENT_READY, NO INSTRUMENTATION"
            report["phase"] = "BOOT_COMPLETED"
            return
        report["phase"] = "INSTRUMENTATION"
        # Preserve normal animation scales: these scenes must settle naturally.
        # The existing harness verifies completed results and exact selection per call.
        failures = run_suites(suite_plan(args.campaign), adb, serial, args.output, report)
        report["failures"] = failures
        if failures:
            raise RuntimeError("Native suite incomplete or failed")
        report["status"] = "DIAGNOSTIC TERMINÉ, PAS QUALIFICATION DU HEAD" if args.diagnostic_only else "VALIDÉ INSTRUMENTATION, PAS GALAXY"
    except Exception as error:
        report["failureCategory"] = type(error).__name__
        raise
    finally:
        try:
            stop_owned_emulator(process)
        finally:
            if temporary is not None:
                # Record the owned footprint after the process stops, before removal.
                report.setdefault("storage", {})["ownedBeforeCleanup"] = owned_storage(temporary.name)
                temporary.cleanup()
                report["storage"]["ownedDirectoryRemoved"] = not Path(temporary.name).exists()
                report["storage"]["freeAfterCleanupBytes"] = shutil.disk_usage(args.output).free
            (args.output/"accelerated.json").write_text(json.dumps(report, ensure_ascii=False, indent=2)+"\n")
            print(json.dumps(report, ensure_ascii=False))


if __name__ == "__main__":
    main()
