#!/usr/bin/env python3
"""KVM-only disposable emulator; no TCG, user build, signing key or APK publication."""
import argparse
import json
import os
from pathlib import Path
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
    "nativeMapRendersLatestInjectedAndroidFixAfterInterruptedCameraAndLifecycle",
    "nativeCipherHealthSummaryPagesDenseYearsAndDrillsToOriginal",
    "nativeCipherMillionFinePointsRevisitAndReopenExactly",
    "realActivityRecreationKeepsCommittedDataAndViewModelDraftOutOfTheBundle",
    "productionOfflineFactoryReopensReadyPackagesAndNeverPromotesAPartialDownload",
    "realForegroundServiceRejectsOldNotificationAndStopsAfterDurableFinish",
)


def command(args, *, env=None, timeout=60, input=None):
    result = subprocess.run(args, cwd=ROOT, env=env, input=input, capture_output=True,
                            text=True, timeout=timeout)
    if result.returncode:
        raise RuntimeError("Native harness command refused: " + Path(args[0]).name)
    return result.stdout


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    args.output = args.output.resolve()
    args.output.mkdir(parents=True, exist_ok=True)
    report = dict(source_sha=command(["git", "rev-parse", "HEAD"]).strip(),
                  acceleration="KVM required, no software CPU fallback", api=34,
                  samsungOfficialSdk=False, realGemmaWeights=False, Galaxy_physique="NON TESTÉ",
                  gpu="software emulator, no Galaxy GPU claim", status="NOT_COMPLETED")
    sdk = Path(os.environ["ANDROID_HOME"])
    emulator = sdk / "emulator/emulator"
    adb = sdk / "platform-tools/adb"
    manager = sdk / "cmdline-tools/latest/bin/avdmanager"
    process = None
    try:
        if not os.access("/dev/kvm", os.R_OK | os.W_OK):
            raise RuntimeError("KVM unavailable; refusing TCG")
        command([str(emulator), "-accel-check"])
        with tempfile.TemporaryDirectory(prefix="work-native-avd-") as temporary:
            environment = dict(os.environ, ANDROID_AVD_HOME=temporary)
            command([str(manager), "create", "avd", "--name", "work-native-fixture",
                     "--package", "system-images;android-34;google_apis;x86_64",
                     "--device", "pixel_2"], env=environment, timeout=90, input="no\n")
            # Host GPU is intentionally absent; CPU emulation still requires KVM.
            process = subprocess.Popen([str(emulator), "-avd", "work-native-fixture", "-port", "5554",
                "-accel", "on", "-gpu", "swiftshader_indirect", "-no-window", "-no-audio",
                "-no-snapshot", "-no-boot-anim", "-camera-back", "none", "-camera-front", "none",
                "-cores", "2", "-memory", "3072"], env=environment,
                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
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
            command([str(adb), "-s", serial, "shell", "input", "keyevent", "82"])
            # Preserve normal animation scales: these scenes must settle naturally.
            suites = [
                ("library", [sys.executable, "tools/native-durability/run.py", "--classes", LIBRARY, "--force-stop"]),
                ("platform", [sys.executable, "tools/native-durability/platform.py", "--disposable-install", "--force-stop",
                              "--classes", ",".join("com.programmesport.adaptive.NativePlatformDurabilityTest#"+x for x in PLATFORM_METHODS)]),
            ]
            failures = []
            for name, invocation in suites:
                try:
                    # The existing harness verifies completed results and exact case selection.
                    subprocess.run(invocation + ["--adb", str(adb), "--serial", serial,
                        "--timeout", "600", "--output", str(args.output/name)], cwd=ROOT,
                        check=True, timeout=950)
                    if name == "platform" and not (args.output/name/"fine-history.json").is_file():
                        raise ValueError("Validated million-point cost receipt missing")
                except (subprocess.CalledProcessError, subprocess.TimeoutExpired, ValueError) as error:
                    failures.append(dict(suite=name,category=type(error).__name__))
            report["failures"] = failures
            if failures:
                raise RuntimeError("Native suite incomplete or failed")
            report["status"] = "VALIDÉ INSTRUMENTATION, PAS GALAXY"
    except Exception as error:
        report["failureCategory"] = type(error).__name__
        raise
    finally:
        if process is not None:
            process.terminate()
            try:
                process.wait(timeout=20)
            except subprocess.TimeoutExpired:
                process.kill(); process.wait(timeout=10)
        (args.output/"accelerated.json").write_text(json.dumps(report, ensure_ascii=False, indent=2)+"\n")
        print(json.dumps(report, ensure_ascii=False))


if __name__ == "__main__":
    main()
