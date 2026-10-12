#!/usr/bin/env python3
"""Run isolated lab quality fixtures; a completed bench never means candidate acceptance."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]

def git_blob(data):
    return hashlib.sha1(("blob " + str(len(data)) + "\0").encode() + data).hexdigest()

def run(java, cp, main, arguments=()):
    result = subprocess.run([java, "-cp", cp, main, *arguments], capture_output=True, text=True, timeout=120)
    if result.returncode:
        raise RuntimeError(main + " failed: " + result.stderr[-1600:])
    return json.loads(result.stdout)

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
    p.add_argument("--work-remote-sha", required=True)
    p.add_argument("--output", type=Path, required=True)
    p.add_argument("--manifest", type=Path, default=Path(__file__).with_name("candidates.json"))
    p.add_argument("--owner", action="append", choices=("sport", "outdoor"))
    p.add_argument("--include-multisport", action="store_true")
    p.add_argument("--additional-counterexamples", action="store_true")
    a = p.parse_args()
    manifest = json.loads(a.manifest.read_text())
    records = []
    for item in manifest["candidates"]:
        data = (ROOT / item["storedPath"]).read_bytes()
        if git_blob(data) != item["gitBlob"]:
            raise RuntimeError("Candidate Git blob mismatch: " + item["storedPath"])
        records.append(dict(item, sha256=hashlib.sha256(data).hexdigest()))
    toolchains = {}
    built_artifacts = {}
    allowed = {}
    import xml.etree.ElementTree as ET
    metadata = ET.fromstring((ROOT / "gradle/verification-metadata.xml").read_text())
    for artifact in metadata.iter():
        if artifact.tag.endswith("artifact"):
            allowed[artifact.attrib["name"]] = [value.attrib["value"] for value in artifact if value.tag.endswith("sha256")]
    for path in set(a.compiler_classpath.split(os.pathsep) + a.runtime_classpath.split(os.pathsep) + a.junit_classpath.split(os.pathsep)):
        file = Path(path)
        if file.suffix != ".jar":
            continue
        digest = hashlib.sha256(file.read_bytes()).hexdigest()
        built = project_jar(file)
        if built is not None:
            built_artifacts[built] = digest
            continue
        if digest not in allowed.get(file.name, []):
            raise RuntimeError("Unverified toolchain artifact: " + file.name)
        toolchains[file.name] = digest
    groups = {
        "sport": dict(fixture="SportCounterexamples.kt", main="com.programmesport.labreview.sport.SportCounterexamplesKt",
                      suites=["com.programmesport.SportDecisionsTest", "com.programmesport.ProgressionStatesTest"]),
        "outdoor": dict(fixture="OutdoorCounterexamples.kt", main="com.programmesport.labreview.OutdoorCounterexamplesKt",
                        suites=["com.programmesport.review.SunlightNightDepartureTest"]),
    }
    if a.include_multisport:
        groups["sport"]["suites"].append("com.programmesport.MultisportContractTest")
    report = dict(format=1, candidateOnly=True, notIntegrated=True, workRemoteSha=a.work_remote_sha,
                  candidateSources=records, verifiedToolchain=toolchains, sourceBuiltWorkArtifacts=built_artifacts, groups={})
    for owner, group in groups.items():
        if a.owner and owner not in a.owner:
            continue
        selected = [item for item in records if item["owner"] == owner and item["path"].endswith(".kt")
                    and ("/src/main/" in item["path"] or
                         owner == "outdoor" or item["path"].endswith(("SportDecisionsTest.kt", "ProgressionStatesTest.kt")) or
                         a.include_multisport and item["path"].endswith("MultisportContractTest.kt"))]
        sources = [ROOT / item["storedPath"] for item in selected]
        if owner == "sport" and a.additional_counterexamples:
            sources.append(Path(__file__).with_name("SportAdditionalCounterexamples.kt"))
        with tempfile.TemporaryDirectory(prefix="lab-" + owner + "-") as temporary:
            cp = a.runtime_classpath + os.pathsep + a.junit_classpath
            command = [a.java, "-Xmx768m", "-cp", a.compiler_classpath, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
                       "-no-stdlib", "-no-reflect", "-jvm-target", "17", "-classpath", cp, "-d", temporary,
                       *map(str, sources), str(Path(__file__).with_name(group["fixture"])),
                       str(Path(__file__).with_name("LabJUnitRunner.kt"))]
            compiled = subprocess.run(command, capture_output=True, text=True, timeout=180)
            if compiled.returncode:
                report["groups"][owner] = dict(compiled=False, executed=False,
                    compilerExit=compiled.returncode, compilerDiagnostics=compiled.stderr[-3000:])
                report["status"] = "COMPILE FAILED; NO CANDIDATE ADOPTED"
                a.output.parent.mkdir(parents=True, exist_ok=True)
                a.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
                raise RuntimeError(owner + " compile failed: " + compiled.stderr[-3000:])
            runtime = temporary + os.pathsep + cp
            measured = run(a.java, runtime, group["main"])
            if measured.get("candidateOnly") is not True or measured.get("notIntegrated") is not True:
                raise RuntimeError("Fixture must declare isolated status")
            additional = run(a.java, runtime, "com.programmesport.labreview.additional.SportAdditionalCounterexamplesKt") if owner == "sport" and a.additional_counterexamples else None
            tests = run(a.java, runtime, "com.programmesport.labreview.LabJUnitRunnerKt", group["suites"])
        report["groups"][owner] = dict(compiled=True, fixture=measured, additional=additional, candidateTests=tests)
        a.output.parent.mkdir(parents=True, exist_ok=True)
        a.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
        print(json.dumps(dict(owner=owner, fixture=measured, additional=additional, candidateTests=tests), ensure_ascii=False), flush=True)
    report["status"] = "COMPLETED; CANDIDATES NOT ADOPTED"
    a.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")

if __name__ == "__main__":
    main()
