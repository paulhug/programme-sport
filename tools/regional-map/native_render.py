#!/usr/bin/env python3
"""Rendu MapLibre d'une archive PMTiles sur l'émulateur officiel, KVM seulement.

N'uploade pas l'APK. Les captures ne contiennent pas de position personnelle :
le parcours superposé est synthétique, dans la boîte de l'archive.
"""
from __future__ import annotations

import json
import os
import subprocess
import tempfile
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "build" / "reports" / "regional-map"
SDK = Path(os.environ["ANDROID_HOME"])
ADB = SDK / "platform-tools" / "adb"
EMULATOR = SDK / "emulator" / "emulator"
AVDMANAGER = SDK / "cmdline-tools" / "latest" / "bin" / "avdmanager"
PACKAGE = "com.programmesport.adaptive.debug"
RUNNER = PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner"


def run(args, env=None, timeout=180, check=True, input_text=None):
    completed = subprocess.run(
        [str(a) for a in args], input=input_text, text=True, capture_output=True,
        timeout=timeout, env=env, check=False,
    )
    if check and completed.returncode != 0:
        raise RuntimeError(f"{args[0]} exit {completed.returncode}\n{completed.stdout[-2000:]}\n{completed.stderr[-2000:]}")
    return completed


def host_available_mb() -> int:
    try:
        for line in Path("/proc/meminfo").read_text().splitlines():
            if line.startswith("MemAvailable:"):
                return int(line.split()[1]) // 1024
    except OSError:
        return 0
    return 0


def write_avd(home: Path, avd: str) -> None:
    """avdmanager 12 refuse parfois une image dont le package.xml est en SDK XML 4."""
    folder = home / "avd" / (avd + ".avd")
    folder.mkdir(parents=True, exist_ok=True)
    (home / "avd" / (avd + ".ini")).write_text(
        "avd.ini.encoding=UTF-8\n"
        f"path={folder}\n"
        f"path.rel={avd}.avd\n"
        "target=android-34\n"
    )
    (folder / "config.ini").write_text(
        "AvdId=regional-map\n"
        "PlayStore.enabled=false\n"
        "abi.type=x86_64\n"
        "avd.ini.encoding=UTF-8\n"
        "disk.dataPartition.size=2048M\n"
        "fastboot.forceColdBoot=yes\n"
        "hw.audioInput=no\n"
        "hw.camera.back=none\n"
        "hw.camera.front=none\n"
        "hw.cpu.arch=x86_64\n"
        "hw.cpu.ncore=1\n"
        "hw.device.manufacturer=Google\n"
        "hw.device.name=pixel_2\n"
        "hw.gpu.enabled=yes\n"
        "hw.gpu.mode=software\n"
        "hw.keyboard=yes\n"
        "hw.lcd.density=420\n"
        "hw.lcd.height=1920\n"
        "hw.lcd.width=1080\n"
        "hw.mainKeys=no\n"
        "hw.ramSize=2048\n"
        "hw.sdCard=no\n"
        "image.sysdir.1=system-images/android-34/google_apis/x86_64/\n"
        "showDeviceFrame=no\n"
        "tag.display=Google APIs\n"
        "tag.id=google_apis\n"
        "vm.heapSize=256\n"
    )


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    report = {"level": "Android emulator instrumentation", "complete": False, "airplaneModeClaimed": False}
    if not os.access("/dev/kvm", os.R_OK | os.W_OK):
        report["blocker"] = "KVM présent mais illisible pour ce processus"
        (OUT / "native.json").write_text(json.dumps(report, indent=2) + "\n")
        raise SystemExit(2)
    guest_memory = os.environ.get("REGIONAL_EMULATOR_MEMORY", "3072")
    if not guest_memory.isdigit() or not 1024 <= int(guest_memory) <= 4096:
        raise SystemExit("REGIONAL_EMULATOR_MEMORY hors 1024–4096")
    guest_cores = os.environ.get("REGIONAL_EMULATOR_CORES", "2")
    if guest_cores not in {"1", "2", "3", "4"}:
        raise SystemExit("REGIONAL_EMULATOR_CORES hors 1–4")
    report["emulatorMemoryMb"] = int(guest_memory)
    report["emulatorCores"] = int(guest_cores)
    report["hostAvailableMb"] = host_available_mb()
    apks = list((ROOT / "app-ui/build/outputs/apk").rglob("*.apk"))
    app = next(p for p in apks if p.name.endswith(".apk") and "androidTest" not in p.name and "debug" in str(p))
    test = next(p for p in apks if "androidTest" in str(p))
    temporary = tempfile.TemporaryDirectory(prefix="regional-map-avd-")
    env = os.environ.copy()
    home = Path(temporary.name)
    env.update({
        "ANDROID_SDK_HOME": str(home),
        "ANDROID_USER_HOME": str(home),
        "ANDROID_EMULATOR_HOME": str(home / "emulator"),
        "ANDROID_AVD_HOME": str(home / "avd"),
        "TMPDIR": str(home / "tmp"),
    })
    (home / "tmp").mkdir(parents=True, exist_ok=True)
    (home / "avd").mkdir(parents=True, exist_ok=True)
    avd = "regional-map"
    process = None
    emulator_log = None
    try:
        created = run([AVDMANAGER, "create", "avd", "--name", avd, "--path", str(home / "avd" / (avd + ".avd")),
             "--package", "system-images;android-34;google_apis;x86_64", "--device", "pixel_2"],
            env=env, input_text="no\n", timeout=120, check=False)
        if created.returncode != 0:
            write_avd(home, avd)
            report["avd"] = "config.ini, avdmanager a refusé"
        else:
            report["avd"] = "avdmanager"
        available = host_available_mb()
        report["hostAvailableMb"] = available
        # L'émulateur 37 relève la RAM invitée (2560 Mio observés malgré -memory 2048).
        # Le rendu logiciel a tué le processus sur un hôte de 4 Gio sans swap.
        if available and available < int(guest_memory) + 1400:
            report["blocker"] = (
                f"Mémoire hôte insuffisante : {available} Mio disponibles, "
                f"invitation {guest_memory} Mio plus le GPU logiciel. "
                "Aucun pixel MapLibre. Pas un mode avion."
            )
            (OUT / "native.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
            raise SystemExit(2)
        emulator_log = open(OUT / "emulator.log", "w")
        process = subprocess.Popen(
            [str(EMULATOR), "-avd", avd, "-port", "5556", "-accel", "on", "-gpu", "software",
             "-no-window", "-no-audio", "-no-snapshot", "-no-boot-anim", "-no-metrics",
             "-camera-back", "none", "-camera-front", "none",
             "-cores", guest_cores, "-memory", guest_memory],
            env=env, stdout=emulator_log, stderr=subprocess.STDOUT, start_new_session=True,
        )
        serial = "emulator-5556"
        run([ADB, "start-server"], check=False)
        deadline = time.monotonic() + 240
        while time.monotonic() < deadline:
            if process.poll() is not None:
                raise RuntimeError("Émulateur arrêté avant le boot")
            probe = run([ADB, "-s", serial, "shell", "getprop", "sys.boot_completed"], check=False, timeout=20)
            if probe.returncode == 0 and probe.stdout.strip() == "1":
                break
            time.sleep(2)
        else:
            raise RuntimeError("Boot émulateur dépassé")
        run([ADB, "-s", serial, "install", "-r", str(app)], timeout=600)
        run([ADB, "-s", serial, "install", "-r", str(test)], timeout=300)
        instrument = run([
            ADB, "-s", serial, "shell", "am", "instrument", "-w", "-r",
            "-e", "class", "com.programmesport.adaptive.RegionalMapNativeTest",
            RUNNER,
        ], timeout=720, check=False)
        (OUT / "instrumentation.txt").write_text(instrument.stdout + "\n" + instrument.stderr)
        report["instrumentExit"] = instrument.returncode
        report["instrumentOk"] = "OK (" in instrument.stdout and "FAILURES" not in instrument.stdout
        remote = f"/sdcard/Android/data/{PACKAGE}/files"
        run([ADB, "-s", serial, "pull", remote, str(OUT / "device-files")], check=False, timeout=120)
        shots = list((OUT / "device-files").rglob("*.png")) if (OUT / "device-files").exists() else []
        report["screenshots"] = [p.name for p in shots]
        report["complete"] = bool(report["instrumentOk"] and len(shots) >= 2)
        report["limits"] = [
            "Émulateur API 34, GPU logiciel, pas un Galaxy.",
            "Le transport HTTP est compté à zéro ; ce n'est pas le mode avion du système.",
            "Zooms préparés 12 à 14.",
        ]
        (OUT / "native.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
        if not report["complete"]:
            raise SystemExit(1)
    except Exception as error:
        if emulator_log is not None:
            emulator_log.flush()
        tail = ""
        log = OUT / "emulator.log"
        if log.is_file():
            tail = log.read_text(errors="replace")[-1200:]
        report["blocker"] = (str(error) + "\n" + tail)[-2000:]
        (OUT / "native.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
        raise
    finally:
        if emulator_log is not None:
            emulator_log.close()
        if process is not None and process.poll() is None:
            process.terminate()
            try:
                process.wait(timeout=20)
            except subprocess.TimeoutExpired:
                process.kill()
        temporary.cleanup()


if __name__ == "__main__":
    main()
