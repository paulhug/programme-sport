#!/usr/bin/env python3
"""Lance NativeSportJournalTest (bibliothèque data-local) sur un émulateur et écrit results.json.
Refuse un arbre sale : git_head = SHA réellement construit."""
import hashlib, json, re, subprocess, sys, time, datetime
repo, serial, out = sys.argv[1], sys.argv[2], sys.argv[3]
apk = f"{repo}/data-local/build/outputs/apk/androidTest/debug/data-local-debug-androidTest.apk"
PKG = "com.programmesport.datalocal.test"; CLS = "com.programmesport.NativeSportJournalTest"
def sh(*a, **k): return subprocess.run(a, capture_output=True, text=True, **k).stdout
assert sh("git", "-C", repo, "status", "--porcelain") == "", "arbre sale : refus"
head = sh("git", "-C", repo, "rev-parse", "HEAD").strip()
adb = ["adb", "-s", serial]
env = {k: sh(*adb, "shell", "getprop", k).strip() for k in ["ro.build.version.sdk", "ro.build.fingerprint", "ro.kernel.qemu", "persist.sys.timezone"]}
env["selinux"] = sh(*adb, "shell", "getenforce").strip()
sh(*adb, "uninstall", PKG)
inst = sh(*adb, "install", "-t", apk)
sh(*adb, "logcat", "-c")
t0 = time.time()
raw = sh(*adb, "shell", "am", "instrument", "-w", "-r", "-e", "class", CLS, f"{PKG}/androidx.test.runner.AndroidJUnitRunner", timeout=1800)
runner = sh(*adb, "logcat", "-d", "-s", "TestRunner:I")
cases, cur = [], None
for line in raw.splitlines():
    m = re.match(r"INSTRUMENTATION_STATUS: test=(.*)", line)
    if m: cur = m.group(1)
    m = re.match(r"INSTRUMENTATION_STATUS_CODE: (-?\d+)", line)
    if m and cur:
        c = int(m.group(1))
        if c == 1: cases.append({"test": cur, "status": "RUNNING"})
        elif cases and cases[-1]["test"] == cur:
            cases[-1]["status"] = {0: "PASSED", -2: "FAILED", -1: "ERROR", -3: "IGNORED", -4: "ASSUMPTION_FAILED"}.get(c, str(c))
res = {"generated": datetime.datetime.now().astimezone().isoformat(), "serial": serial, "git_head": head,
       "apk": {"data-local-debug-androidTest.apk": hashlib.sha256(open(apk, "rb").read()).hexdigest()},
       "install": inst.strip(), "environment": env, "class": CLS, "cases": cases,
       "complete": "INSTRUMENTATION_CODE: -1" in raw, "wall_seconds": round(time.time() - t0, 1)}
import os; os.makedirs(out, exist_ok=True)
open(f"{out}/results.json", "w").write(json.dumps(res, indent=2, ensure_ascii=False))
open(f"{out}/instrument.txt", "w").write(raw); open(f"{out}/testrunner.txt", "w").write(runner)
print(json.dumps({"git_head": head, "cases": [(c["test"][:50], c["status"]) for c in cases], "complete": res["complete"]}, ensure_ascii=False))
sys.exit(0 if res["complete"] and cases and all(c["status"] == "PASSED" for c in cases) else 1)
