#!/usr/bin/env python3
"""Record completed local test receipts, without transcripts, health values or environment."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--phase", required=True)
    parser.add_argument("--log", type=Path, required=True)
    parser.add_argument("--samsung", action="store_true")
    parser.add_argument("--runtime", default="Local official Gradle/Android compile and JVM/Robolectric; no native instrumentation/Galaxy")
    parser.add_argument("--evidence-root", default="work-2027-20261011")
    parser.add_argument("--modules", nargs="+", default=["experience-2027", "exercise-visual-2027", "route-safety-v2", "engine-core", "app-ui"])
    parser.add_argument("--suites", nargs="+", help="Exact selected JUnit suite names; excludes retained XML of earlier runs")
    args = parser.parse_args()
    out = ROOT / "docs/evidence" / args.evidence_root / args.phase
    out.mkdir(parents=True, exist_ok=True)
    suites = []
    for module, task in [("experience-2027", "test"), ("exercise-visual-2027", "test"),
                         ("route-safety-v2", "test"), ("engine-core", "test"), ("app-ui", "testDebugUnitTest"),
                         ("connectors", "testDebugUnitTest"), ("data-local", "testDebugUnitTest")]:
        if module not in args.modules:
            continue
        for path in sorted((ROOT / module / "build/test-results" / task).glob("TEST-*.xml")):
            root = ET.parse(path).getroot()
            if args.suites is not None and root.attrib["name"] not in args.suites:
                continue
            cases = []
            for case in root.findall("testcase"):
                failure = case.find("failure")
                cases.append(dict(name=case.attrib["name"], seconds=float(case.attrib["time"]),
                                  failed=failure is not None, skipped=case.find("skipped") is not None))
            suites.append(dict(module=module, suite=root.attrib["name"],
                               tests=int(root.attrib["tests"]), failures=int(root.attrib["failures"]),
                               errors=int(root.attrib["errors"]), skipped=int(root.attrib["skipped"]), cases=cases))
    paths = subprocess.check_output(["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard"], cwd=ROOT, text=True).split("\0")
    files = {}
    for name in sorted(set(paths)):
        path = ROOT / name
        if name.startswith("docs/") or path.suffix == ".md" or not path.is_file():
            continue
        files[name] = hashlib.sha256(path.read_bytes()).hexdigest()
    digest = hashlib.sha256("".join(f"{name}\0{sha}\n" for name, sha in files.items()).encode()).hexdigest()
    log = args.log.read_text()
    result = dict(phase=args.phase, runtime=args.runtime,
                  samsungOfficialSdk=args.samsung, buildSuccessful="BUILD SUCCESSFUL" in log,
                  sourceFingerprint=digest, sourceFingerprintScope="Candidate working tree at receipt collection; see README for tested scope and earlier snapshots",
                  suites=suites,
                  totals={key: sum(s[key] for s in suites) for key in ("tests", "failures", "errors", "skipped")})
    (out / "results.json").write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")
    (out / "sources.json").write_text(json.dumps(dict(fingerprint=digest, files=files), indent=2) + "\n")
    print(json.dumps({key: result[key] for key in ("phase", "buildSuccessful", "sourceFingerprint", "totals")}))


if __name__ == "__main__":
    main()

