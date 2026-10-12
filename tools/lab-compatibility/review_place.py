#!/usr/bin/env python3
"""Collect isolated storage evidence; completion does not accept the candidate.

The candidate's relative-source assertion needs its module directory. A retry may
execute only previously failed JUnit methods while retaining the initial receipt.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent

def blob(data):
    return hashlib.sha1(("blob " + str(len(data)) + "\0").encode() + data).hexdigest()

def project_jar(file):
    """Source-built Work jar, separate from externally verified dependencies."""
    try:
        relative = file.resolve().relative_to(ROOT.resolve())
    except ValueError:
        return None
    parts = relative.parts
    if len(parts) != 4 or parts[0] not in {"domain-model", "engine-core", "content"} or parts[1:3] != ("build", "libs"):
        return None
    name = parts[3]
    if name != parts[0] + ".jar" and not name.startswith(parts[0] + "-"):
        return None
    return str(relative)

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--java", required=True)
    p.add_argument("--compiler-classpath", required=True)
    p.add_argument("--runtime-classpath", required=True)
    p.add_argument("--junit-classpath", required=True)
    p.add_argument("--work-compiled-sha", required=True)
    p.add_argument("--retry-failures", type=Path)
    p.add_argument("--output", required=True, type=Path)
    p.add_argument("--manifest", type=Path, default=HERE / "place-candidates.json")
    p.add_argument("--suite", action="append")
    p.add_argument("--temporary-counterexamples", action="store_true")
    a = p.parse_args()
    manifest = json.loads(a.manifest.read_text())
    records = []
    for item in manifest["candidates"]:
        data = (ROOT / item["storedPath"]).read_bytes()
        if blob(data) != item["gitBlob"]:
            raise RuntimeError("Immutable source mismatch: " + item["storedPath"])
        records.append(dict(item, sha256=hashlib.sha256(data).hexdigest()))
    allowed = {}
    for item in ET.fromstring((ROOT / "gradle/verification-metadata.xml").read_text()).iter():
        if item.tag.endswith("artifact"):
            allowed[item.attrib["name"]] = [v.attrib["value"] for v in item if v.tag.endswith("sha256")]
    tools = {}
    built_artifacts = {}
    for path in set((a.compiler_classpath + os.pathsep + a.runtime_classpath + os.pathsep + a.junit_classpath).split(os.pathsep)):
        file = Path(path)
        if file.suffix != ".jar":
            continue
        digest = hashlib.sha256(file.read_bytes()).hexdigest()
        built = project_jar(file)
        if built is not None:
            built_artifacts[built] = digest
            continue
        if digest not in allowed.get(file.name, []):
            raise RuntimeError("Unverified compiler/runtime artifact: " + file.name)
        tools[file.name] = digest
    module = ROOT / "tools/lab-compatibility/candidates/place" / manifest["sha"] / "osm-topology-lab"
    prior = json.loads(a.retry_failures.read_text()) if a.retry_failures else None
    if prior and prior["candidateSha"] != manifest["sha"]:
        raise RuntimeError("Cannot reuse results across different candidates")
    selections = a.suite or ["com.programmesport.place.GeoNamesIndexTest", "com.programmesport.place.PlaceIndexStoreTest"]
    if prior:
        selections = []
        for failed in prior["results"]["candidateJUnit"]["details"]:
            method, clazz = failed["test"].rsplit("(", 1)
            selections.append(clazz[:-1] + "#" + method)
        if not selections:
            raise RuntimeError("No failed test to retry")
    with tempfile.TemporaryDirectory(prefix="work-place-bench-") as classes:
        cp = a.runtime_classpath + os.pathsep + a.junit_classpath
        sources = [str(ROOT / x["storedPath"]) for x in records if x["path"].endswith(".kt")]
        if a.temporary_counterexamples:
            sources.append(str(HERE / "PlaceTemporaryCounterexamples.kt"))
        compiled = subprocess.run([a.java, "-Xmx768m", "-cp", a.compiler_classpath,
            "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "-no-stdlib", "-no-reflect", "-jvm-target", "17",
            "-classpath", cp, "-d", classes, *sources, str(HERE / "PlaceCounterexamples.kt"), str(HERE / "LabJUnitRunner.kt")],
            capture_output=True, text=True, timeout=180)
        if compiled.returncode:
            # Same failure boundary as SPORT: keep source provenance and the refusal
            # before raising. A failed compiler never becomes an executed candidate.
            report = dict(candidateOnly=True, notIntegrated=True, candidateSha=manifest["sha"],
                workCompiledSha=a.work_compiled_sha, sources=records, verifiedToolchain=tools,
                sourceBuiltWorkArtifacts=built_artifacts, compiled=False, executed=False,
                compilerExit=compiled.returncode, compilerDiagnostics=compiled.stderr[-3000:],
                status="COMPILE FAILED; CANDIDATE NOT ADOPTED")
            a.output.parent.mkdir(parents=True, exist_ok=True)
            a.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
            raise RuntimeError("Candidate compile: " + compiled.stderr[-3000:])
        runtime = classes + os.pathsep + cp + os.pathsep + str(module / "src/test/resources")
        def run(main, arguments=()):
            result = subprocess.run([a.java, "-cp", runtime, main, *arguments], cwd=module,
                                    capture_output=True, text=True, timeout=120)
            if result.returncode:
                raise RuntimeError(main + ": " + result.stderr[-2000:])
            # Candidate suites emit fixture diagnostics before the collector JSON.
            return json.loads(result.stdout.strip().splitlines()[-1])
        invariants = prior["results"]["invariants"] if prior else run("com.programmesport.labreview.place.PlaceCounterexamplesKt")
        temporary_checks = run("com.programmesport.labreview.temporary.PlaceTemporaryCounterexamplesKt") if a.temporary_counterexamples else None
        junit = run("com.programmesport.labreview.LabJUnitRunnerKt", selections)
    report = dict(candidateOnly=True, notIntegrated=True, candidateSha=manifest["sha"],
        workCompiledSha=a.work_compiled_sha, sources=records, verifiedToolchain=tools, sourceBuiltWorkArtifacts=built_artifacts, compiled=True,
        results=dict(invariants=invariants, temporaryWrites=temporary_checks, candidateJUnit=junit), selections=selections,
        status="COMPLETED; CANDIDATE NOT ADOPTED")
    if prior:
        first = prior["results"]["candidateJUnit"]
        report["retry"] = dict(initialReceiptSha256=hashlib.sha256(a.retry_failures.read_bytes()).hexdigest(),
            initialTests=first["tests"], initialPassed=first["tests"]-first["failures"]-first["ignored"],
            reason="Module working directory and missing public geocoding resources corrected in bench; candidate unchanged",
            invariantsReusedWithoutReexecution=True,
            distinctCandidateTestsPassed=first["tests"] if junit["tests"]==first["failures"] and junit["successful"] else None)
    a.output.parent.mkdir(parents=True, exist_ok=True)
    a.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
    print(json.dumps({k:report[k] for k in ("candidateSha", "compiled", "results", "status")} | {"retry":report.get("retry")}, ensure_ascii=False))

if __name__ == "__main__":
    main()

