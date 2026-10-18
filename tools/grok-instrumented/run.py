#!/usr/bin/env python3
"""Banc instrumenté Outdoor (Grok) : exécution réelle sur émulateur jetable explicitement choisi.

Aucun APK utilisateur, aucune signature Preview, aucune Release : seulement les APK debug et de test
construits localement (clé debug Android par défaut). Le script refuse un appareil physique.

Exemple :
  python3 tools/grok-instrumented/run.py --serial emulator-5580 --output build/reports/grok-instrumented
  python3 tools/grok-instrumented/run.py --serial emulator-5580 --phases journal,denied --output ...

Statuts `am instrument -r` : 1 début, 0 OK, -1 erreur, -2 échec, -3 ignoré, -4 hypothèse non satisfaite.
Un cas ignoré ou non terminé n'est jamais compté comme réussi.
"""
import argparse, json, os, re, subprocess, sys, time, hashlib, datetime

APP = "com.programmesport.adaptive.debug"
TEST = APP + ".test"
RUNNER = TEST + "/androidx.test.runner.AndroidJUnitRunner"
PKG = "com.programmesport.adaptive."
PHASES = ["journal", "denied", "service", "death-kill", "death-revoke", "guidance", "guidance-service"]
STATUS = {"0": "PASSED", "-1": "ERROR", "-2": "FAILED", "-3": "IGNORED", "-4": "ASSUMPTION_FAILED"}


class Bench:
    def __init__(self, a):
        self.a, self.out = a, a.output
        os.makedirs(self.out, exist_ok=True)
        self.results = []

    def adb(self, *args, timeout=600, check=True):
        cmd = [self.a.adb, "-s", self.a.serial, *args]
        p = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
        if check and p.returncode != 0:
            raise RuntimeError(f"adb {' '.join(args[:3])} : code {p.returncode} {p.stderr.strip()[:300]}")
        return p.stdout

    def sh(self, command, **kw):
        return self.adb("shell", command, **kw).strip()

    def wait_boot(self, timeout):
        end = time.time() + timeout
        while time.time() < end:
            p = subprocess.run([self.a.adb, "-s", self.a.serial, "shell", "getprop", "sys.boot_completed"],
                               capture_output=True, text=True, timeout=60)
            if p.stdout.strip() == "1":
                return
            time.sleep(10)
        raise RuntimeError("boot_completed absent")

    def environment(self):
        props = {k: self.sh(f"getprop {k}") for k in [
            "ro.build.version.sdk", "ro.build.version.release", "ro.build.fingerprint", "ro.product.cpu.abi",
            "ro.kernel.qemu", "ro.hardware", "ro.boot.qemu", "ro.product.model"]}
        if props["ro.kernel.qemu"] != "1" and props["ro.boot.qemu"] != "1" and props["ro.hardware"] not in ("ranchu", "goldfish"):
            raise SystemExit("Appareil non émulé : ce banc modifie permissions, mock location et désinstalle la fixture debug.")
        props["wm_size"] = self.sh("wm size"); props["wm_density"] = self.sh("wm density")
        props["mem_total"] = self.sh("grep MemTotal /proc/meminfo")
        props["data_fs"] = self.sh("mount | grep ' /data ' | head -1")
        props["selinux"] = self.sh("getenforce")
        props["animations"] = {k: self.sh(f"settings get global {k}") for k in
                               ["window_animation_scale", "transition_animation_scale", "animator_duration_scale"]}
        return props

    def install(self):
        for apk in (self.a.app_apk, self.a.test_apk):
            if not os.path.isfile(apk):
                raise SystemExit(f"APK absent : {apk} (construire assembleDebug/assembleDebugAndroidTest)")
        self.adb("uninstall", TEST, check=False); self.adb("uninstall", APP, check=False)
        self.adb("install", "-t", self.a.app_apk, timeout=900)
        self.adb("install", "-t", self.a.test_apk, timeout=900)
        return {os.path.basename(p): hashlib.sha256(open(p, "rb").read()).hexdigest() for p in (self.a.app_apk, self.a.test_apk)}

    def instrument(self, label, cls, extra=(), timeout=3600, background=False):
        """Lance `am instrument` détaché SUR l'appareil (sortie dans /data/local/tmp).

        Sous TCG, une connexion adb peut tomber pendant un long cas (redémarrage d'adbd, hôte
        chargé) ; l'instrumentation continue alors sans rapport. La sortie sur l'appareil reste
        la source et les identités start/finish de TestRunner (logcat) sont conservées à côté.
        """
        remote = f"/data/local/tmp/grok-{label}.txt"
        args = " ".join(["-e", "class", PKG + cls, *extra])
        self.sh(f"rm -f {remote}; logcat -c", check=False)
        self.sh(f"setsid nohup sh -c 'am instrument -w -r {args} {RUNNER} > {remote} 2>&1' >/dev/null 2>&1 < /dev/null &")
        handle = {"label": label, "remote": remote, "started": time.time()}
        return handle if background else self.collect(handle, timeout)

    def finished(self, handle):
        text = self.sh(f"cat {handle['remote']}", check=False)
        return ("INSTRUMENTATION_CODE:" in text or "INSTRUMENTATION_FAILED" in text), text

    def collect(self, handle, timeout):
        label, end = handle["label"], handle["started"] + timeout
        done, text = self.finished(handle)
        while not done and time.time() < end:
            time.sleep(15)
            try:
                done, text = self.finished(handle)
            except Exception:
                done = False  # adb momentanément indisponible : réessayer jusqu'au délai
        open(os.path.join(self.out, f"{label}.instrument.txt"), "w").write(text)
        runner = self.sh("logcat -d -s TestRunner:I", check=False)
        open(os.path.join(self.out, f"{label}.testrunner.txt"), "w").write(
            "\n".join(l for l in runner.splitlines() if re.search(r"(run started|started:|finished:|failed:|ignored:|assumption failed:|run finished)", l)))
        cases, cur = [], {}
        for line in text.splitlines():
            m = re.match(r"INSTRUMENTATION_STATUS: (class|test)=(.*)", line)
            if m:
                cur[m.group(1)] = m.group(2)
            m = re.match(r"INSTRUMENTATION_STATUS_CODE: (-?\d+)", line)
            if m and cur.get("test"):
                if m.group(1) != "1":
                    cases.append({"class": cur.get("class"), "test": cur["test"], "status": STATUS.get(m.group(1), m.group(1))})
                cur = {}
        crashed = "Process crashed" in text
        complete = done and "INSTRUMENTATION_CODE: -1" in text and not crashed
        r = {"phase": label, "cases": cases, "instrumentation_complete": complete, "process_crashed": crashed,
             "timed_out": not done, "wall_seconds": round(time.time() - handle["started"], 1)}
        self.results.append(r)
        self.save()
        print(json.dumps(r, ensure_ascii=False))
        return r

    def run_as(self, command):
        return self.sh(f"run-as {APP} {command}", check=False)

    def grant(self):
        for perm in ["ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "POST_NOTIFICATIONS"]:
            self.sh(f"pm grant {APP} android.permission.{perm}")
        self.sh(f"appops set {APP} android:mock_location allow")
        self.sh("cmd location set-location-enabled true", check=False)

    def death(self, label, how):
        self.grant()
        h = self.instrument(label + "-writer", "OutdoorProcessDeathDeviceTest#writer", ["-e", "grokPhase", "writer"], background=True)
        end, marker = time.time() + 1800, ""
        while time.time() < end and not self.finished(h)[0]:
            time.sleep(5)
            text = self.run_as("cat files/grok-process-death.marker")
            if re.match(r"^\d+ \S+ \d+$", text):
                marker = text
                break
        pid = marker.split()[0] if marker and marker.split()[0].isdigit() else None
        event = {"phase": label, "writer_pid": pid, "how": how}
        if pid:
            if how == "kill":
                self.run_as(f"kill -9 {pid}")
            else:
                self.sh(f"pm revoke {APP} android.permission.ACCESS_FINE_LOCATION")
                self.sh(f"pm revoke {APP} android.permission.ACCESS_COARSE_LOCATION")
            time.sleep(10)
            event["writer_pid_alive_after"] = bool(self.sh(f"ps -A -o PID | grep -w {pid} || true", check=False))
            time.sleep(20)  # laisse au système le temps d'un éventuel redémarrage (attendu : aucun)
            dump = self.sh(f"dumpsys activity services {APP}", check=False)
            event["service_after"] = any("ServiceRecord{" in l and APP in l and "OutdoorRecordingService" in l for l in dump.splitlines())
        time.sleep(15)
        writer_text = self.finished(h)[1]
        open(os.path.join(self.out, f"{label}-writer.instrument.txt"), "w").write(writer_text)
        event["writer_crash_reported"] = "Process crashed" in writer_text
        self.results.append({"phase": label + "-host", "event": event}); self.save()
        print(json.dumps(event, ensure_ascii=False))
        if pid:
            self.instrument(label + "-reader", "OutdoorProcessDeathDeviceTest#reader", ["-e", "grokPhase", "reader"])

    def save(self):
        with open(os.path.join(self.out, "results.json.tmp"), "w") as f:
            json.dump({"generated": datetime.datetime.now().astimezone().isoformat(), "serial": self.a.serial,
                       "environment": getattr(self, "env", None), "apks": getattr(self, "apks", None),
                       "git_head": getattr(self, "head", None), "results": self.results}, f, ensure_ascii=False, indent=1)
        os.replace(os.path.join(self.out, "results.json.tmp"), os.path.join(self.out, "results.json"))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--serial", required=True)
    ap.add_argument("--adb", default=os.path.join(os.environ.get("ANDROID_HOME", "/home/box/android-sdk"), "platform-tools/adb"))
    ap.add_argument("--output", required=True)
    ap.add_argument("--phases", default=",".join(PHASES))
    ap.add_argument("--app-apk", default="app-ui/build/outputs/apk/debug/app-ui-debug.apk")
    ap.add_argument("--test-apk", default="app-ui/build/outputs/apk/androidTest/debug/app-ui-debug-androidTest.apk")
    ap.add_argument("--boot-timeout", type=int, default=3600)
    ap.add_argument("--no-install", action="store_true")
    a = ap.parse_args()
    b = Bench(a)
    b.head = subprocess.run(["git", "rev-parse", "HEAD"], capture_output=True, text=True).stdout.strip()
    b.wait_boot(a.boot_timeout)
    b.env = b.environment()
    for k in ["window_animation_scale", "transition_animation_scale", "animator_duration_scale"]:
        b.sh(f"settings put global {k} 0")
    # Banc TCG : la pile Bluetooth AOSP boucle au demarrage et sature l'invite ; elle est coupee et
    # consignee. Cela ne valide ni Bluetooth ni une politique Samsung ; le produit ne touche a rien.
    b.env["bluetooth_disabled_by_bench"] = "Success" in b.sh("cmd bluetooth_manager disable", check=False)
    b.sh("svc power stayon true", check=False); b.sh("input keyevent KEYCODE_WAKEUP", check=False); b.sh("wm dismiss-keyguard", check=False)
    b.apks = None if a.no_install else b.install()
    b.save()
    for phase in a.phases.split(","):
        if phase == "journal":
            b.instrument("journal", "OutdoorJournalDeviceTest")
        elif phase == "denied":
            b.instrument("denied", "OutdoorLocationDeniedDeviceTest")
        elif phase == "service":
            b.grant(); b.instrument("service", "OutdoorLocationServiceDeviceTest")
        elif phase == "death-kill":
            b.death("death-kill", "kill")
        elif phase == "death-revoke":
            b.death("death-revoke", "revoke")
        elif phase == "guidance":
            b.instrument("guidance", "OutdoorGuidanceDeviceTest")
        elif phase == "guidance-service":
            b.grant(); b.instrument("guidance-service", "OutdoorGuidanceServiceDeviceTest")
        else:
            raise SystemExit(f"phase inconnue {phase}")
    bad = [c for r in b.results for c in r.get("cases", []) if c["status"] != "PASSED"]
    incomplete = [r["phase"] for r in b.results if "cases" in r and not r["instrumentation_complete"]]
    print(f"cas non réussis : {len(bad)} ; instrumentations incomplètes : {incomplete}")
    sys.exit(1 if bad or incomplete else 0)


if __name__ == "__main__":
    main()
