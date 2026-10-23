#!/usr/bin/env python3
"""Rendu MapLibre d'une archive PMTiles sur l'émulateur officiel, KVM seulement.

N'uploade pas l'APK. Les captures ne contiennent pas de position personnelle :
le parcours superposé est synthétique, dans la boîte de l'archive.
"""
from __future__ import annotations

import json
import os
import re
import shutil
import signal
import subprocess
import sys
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


def owned_partition(home: Path, avd: str) -> dict:
    """Même userdata que le banc Codex : taille en octets et chemin explicite.
    Un suffixe « 2048M » a été ignoré au run 39873094616, qui a alors demandé 7372 Mio.
    """
    sys.path.insert(0, str(ROOT / "tools" / "native-durability"))
    from accelerated import configure_owned_data_partition
    return configure_owned_data_partition(home, avd)


def publish_log() -> None:
    log = OUT / "emulator.log"
    if log.is_file():
        (OUT / "emulator-log.txt").write_text(log.read_text(errors="replace")[-20000:])


def redact(text: str) -> str:
    """Le journal ne doit pas conserver d'URL de tuile : elles contiennent des coordonnées."""
    text = re.sub(r"https?://\S+", "[url]", text)
    text = re.sub(r"pmtiles://\S+", "pmtiles://[archive]", text)
    text = re.sub(r"\bfile://\S+", "file://[path]", text)
    text = re.sub(r"/data/user/\d+/\S+", "[app-path]", text)
    text = re.sub(r"/sdcard/\S+", "[sdcard]", text)
    return text


def capture_device_logs(serial: str) -> str:
    """Journal encore présent après la mort du processus. Pas un nouveau boot."""
    chunks: list[str] = []
    for label, extra in (
        ("crash", ["-b", "crash", "-t", "800"]),
        ("main", ["-b", "main", "-t", "2500"]),
        ("system", ["-b", "system", "-t", "800"]),
    ):
        completed = run([ADB, "-s", serial, "logcat", "-d", "-v", "threadtime", *extra], check=False, timeout=40)
        chunks.append(f"===== {label} exit={completed.returncode} =====")
        chunks.append(completed.stdout or "")
        chunks.append(completed.stderr or "")
    # Select this bounded fixture tag before reading: a noisy system can push the
    # useful import/render stages outside the last 2,500 unfiltered main lines.
    stages = run([ADB, "-s", serial, "logcat", "-d", "-b", "main", "-v", "threadtime",
                  "REGIONAL_MAP:I", "*:S"], check=False, timeout=40)
    chunks.append(f"===== regional stages exit={stages.returncode} =====")
    chunks.append(stages.stdout or "")
    chunks.append(stages.stderr or "")
    kept: list[str] = []
    markers = (
        "===== ", "FATAL", "Fatal signal", "AndroidRuntime", "Abort message",
        "terminating due", "SIGSEGV", "SIGABRT", "tombstone", "libc++",
        "REGIONAL_MAP", "MapLibre", "mbgl", "PMTiles", "lowmemorykiller",
        "am_crash", "am_proc_died", "has died", "Force finishing", " F DEBUG",
    )
    for line in "\n".join(chunks).splitlines():
        if any(token in line for token in markers):
            kept.append(line)
    text = redact("\n".join(kept))
    if len(text) > 180_000:
        text = text[-180_000:]
    (OUT / "logcat.txt").write_text(text + "\n")
    return text


def fatal_excerpt(text: str) -> str:
    lines = text.splitlines()
    start = next((i for i, line in enumerate(lines) if any(
        token in line for token in ("FATAL EXCEPTION", "Fatal signal", "Abort message", "terminating due", "SIGSEGV", "SIGABRT")
    )), None)
    if start is None:
        return "aucune ligne fatale dans le journal filtré"
    return "\n".join(lines[start:start + 35])[-1200:]


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    report = {"level": "Android emulator instrumentation", "complete": False, "airplaneModeClaimed": False,
              "source_sha": run(["git","rev-parse","HEAD"]).stdout.strip()}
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
        "ANDROID_USER_HOME": str(home),
        "ANDROID_EMULATOR_HOME": str(home / "emulator"),
        "ANDROID_AVD_HOME": str(home / "avd"),
        "TMPDIR": str(home / "tmp"),
    })
    (home / "tmp").mkdir(parents=True, exist_ok=True)
    (home / "avd").mkdir(parents=True, exist_ok=True)
    avd = "regional-map"
    serial = None
    process = None
    emulator_log = None
    try:
        created = run([AVDMANAGER, "create", "avd", "--name", avd, "--path", str(home / "avd" / (avd + ".avd")),
             "--package", "system-images;android-34;google_apis;x86_64", "--device", "pixel_2"],
            env=env, input_text="no\n", timeout=120, check=False)
        if created.returncode != 0:
            report["avd"] = "avdmanager a refusé"
            report["blocker"] = (created.stdout + "\n" + created.stderr)[-2000:]
            (OUT / "native.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
            raise SystemExit(1)
        report["avd"] = "avdmanager"
        report["partition"] = owned_partition(home, avd)
        free = shutil.disk_usage(home).free
        report["freeBytes"] = free
        if free < 3 * 1024**3:
            report["blocker"] = (
                f"Disque insuffisant : {free} octets libres pour une userdata de 2 Gio. "
                "Le run 39873094616 demandait 7372 Mio parce que la taille n'était pas en octets. "
                "La RAM hôte n'était pas en cause (6960 Mio disponibles)."
            )
            (OUT / "native.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
            raise SystemExit(2)
        available = host_available_mb()
        report["hostAvailableMb"] = available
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
        print("boot terminé", flush=True)
        run([ADB, "-s", serial, "install", "-r", str(app)], timeout=600)
        run([ADB, "-s", serial, "install", "-r", str(test)], timeout=300)
        print("apk installés", flush=True)
        run([ADB, "-s", serial, "logcat", "-c"], check=False, timeout=30)
        print("instrumentation démarrée", flush=True)
        instrument = run([
            ADB, "-s", serial, "shell", "am", "instrument", "-w", "-r",
            "-e", "class", "com.programmesport.adaptive.RegionalMapNativeTest",
            RUNNER,
        ], timeout=720, check=False)
        print(f"instrumentation exit {instrument.returncode}", flush=True)
        (OUT / "instrumentation.txt").write_text(instrument.stdout + "\n" + instrument.stderr)
        report["instrumentExit"] = instrument.returncode
        report["instrumentOk"] = "OK (" in instrument.stdout and "FAILURES" not in instrument.stdout
        try:
            report["crashExcerpt"] = fatal_excerpt(capture_device_logs(serial))
        except Exception as error:
            (OUT / "logcat.txt").write_text("capture impossible: " + type(error).__name__ + "\n")
            report["crashExcerpt"] = "capture logcat impossible"
        remote = f"/sdcard/Android/data/{PACKAGE}/files"
        run([ADB, "-s", serial, "pull", remote, str(OUT / "device-files")], check=False, timeout=120)
        shots = list((OUT / "device-files").rglob("*.png")) if (OUT / "device-files").exists() else []
        report["screenshots"] = [p.name for p in shots]
        expected_shots = {"queyras.png", "courmayeur-vallees.png", "aoraki-hooker.png"}
        report["complete"] = bool(report["instrumentOk"] and expected_shots.issubset(report["screenshots"]))
        report["limits"] = [
            "Émulateur API 34, GPU logiciel, pas un Galaxy.",
            "Zéro appel du transport pendant le premier zoom et rendu régional nommé ; après changement de fond, les demandes raster refusées restent comptées et le transport reste désactivé. Ce n'est pas le mode avion du système.",
            "Réception ciblée des trois archives réelles 12–17 et de leurs noms locaux au zoom 17.",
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
            emulator_log.flush()
        publish_log()
        if emulator_log is not None:
            emulator_log.close()
        if process is not None and process.poll() is None:
            try:
                os.killpg(process.pid, signal.SIGTERM)
            except ProcessLookupError:
                process.terminate()
            try:
                process.wait(timeout=20)
            except subprocess.TimeoutExpired:
                try:
                    os.killpg(process.pid, signal.SIGKILL)
                except ProcessLookupError:
                    process.kill()
        temporary.cleanup()


if __name__ == "__main__":
    main()
