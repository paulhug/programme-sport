#!/usr/bin/env python3
"""Contrôles statiques du lot ; aucune compilation ni exécution Kotlin implicite."""
import hashlib
import json
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[4]
HERE = Path(__file__).resolve().parent
BASE = "7552d2ec61b8ba851105f6d80755614846ae4bc5"
def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)
def original(path):
    return git("show", f"{BASE}:{path}")
protected = ["exercise-visual-2027/src/main/resources/illustration-review-2027.json",
             "exercise-visual-2027/src/test/resources/authored-render-lock.json",
             "app-ui/src/main/AndroidManifest.xml", "settings.gradle.kts", "gradle/verification-metadata.xml"]
for path in protected:
    assert (ROOT / path).read_bytes() == original(path), path
historical = json.loads((ROOT / protected[0]).read_text())
extra = json.loads((ROOT / "exercise-visual-2027/src/main/resources/illustration-admissions-lcl25.json").read_text())
assert hashlib.sha256((ROOT / protected[0]).read_bytes()).hexdigest() == extra["historicalRegisterSha256"]
assert extra["sourceSha"] == "abb08de0f36db288fe294b619f183f30ed66c3e2"
assert len(extra["entries"]) == 54
assert all(item["show"] == "AUTHORED" and historical["entries"][id]["show"] != "AUTHORED" for id, item in extra["entries"].items())
current = historical["entries"] | extra["entries"]
assert {kind: sum(v["show"] == kind for v in current.values()) for kind in ("AUTHORED", "GUIDE", "LEGACY", "NONE")} == dict(AUTHORED=134, GUIDE=5, LEGACY=21, NONE=41)
proof = json.loads((HERE / "admissions-provenance.json").read_text())
assert len(proof["poses"]) == 54
for item in proof["poses"]:
    data = (ROOT / item["path"]).read_bytes()
    assert hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest() == item["gitBlobSha"], item["path"]
old_admitted = {id for id, value in historical["entries"].items() if value["show"] == "AUTHORED"}
for id in old_admitted:
    path = f"exercise-visual-2027/src/main/resources/poses2027/{id}.json"
    assert (ROOT / path).read_bytes() == original(path), id
model = (ROOT / "domain-model/src/main/kotlin/com/programmesport/Model.kt").read_text()
assert "val guidanceVibration: Boolean = true" in model and "val timeZoneId: String? = null" in model
for field in ("guidanceVoice", "guidanceTurns", "guidanceWaypoints"):
    assert f"val {field}: Boolean = true" in model
for path in ("app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt", "app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingPanel.kt"):
    assert "OutdoorGuidancePanel(" not in (ROOT / path).read_text(), "Ancien banc de guidage monté dans le produit"
changed = git("diff", BASE, "--name-only").decode().splitlines()
assert all(p.startswith(("domain-model/", "engine-core/", "data-local/", "app-ui/", "experience-2027/", "exercise-visual-2027/", "docs/evidence/codex/convergence-android-20261018/")) for p in changed)
assert not any(p.endswith(("gradle.lockfile", "verification-metadata.xml")) for p in changed)
print("OK : 54 poses identiques à la source admise ; registre, verrou et 80 poses historiques inchangés ; 134/5/21/41 ; réglages compatibles ; manifeste et vérification stricte inchangés ; ancien panneau de banc absent des raccords produit.")
