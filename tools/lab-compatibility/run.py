#!/usr/bin/env python3
"""Compile candidate pure sources in isolation with explicitly supplied verified Kotlin/JVM tools."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile

ROOT=Path(__file__).resolve().parents[2]
SOURCES=(
    "engine-core/src/main/kotlin/com/programmesport/RouteFreshness.kt",
    "engine-core/src/main/kotlin/com/programmesport/OfflineCoverage.kt",
    "engine-core/src/main/kotlin/com/programmesport/SunlightWindows.kt",
    "osm-topology-lab/src/main/kotlin/com/programmesport/track/GpxReceivedTimes.kt",
)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--candidate-root",type=Path,required=True)
    p.add_argument("--candidate-sha",required=True)
    p.add_argument("--java",required=True)
    p.add_argument("--compiler-classpath",required=True)
    p.add_argument("--runtime-classpath",required=True)
    p.add_argument("--mistral-root",type=Path)
    p.add_argument("--mistral-sha")
    p.add_argument("--work-remote-sha",required=True)
    p.add_argument("--output",type=Path,required=True)
    a=p.parse_args()
    if a.mistral_root and not a.mistral_sha:
        p.error("--mistral-sha required with --mistral-root")
    sources=[a.candidate_root/s for s in SOURCES]
    if a.mistral_root:
        sources += [a.mistral_root/"engine-core/src/main/kotlin/com/programmesport"/(n+".kt") for n in ("GripPrograms","HyroxPrograms")]
    hashes={str(s.relative_to(a.candidate_root)) if s.is_relative_to(a.candidate_root) else "mistral/"+s.name:
            hashlib.sha256(s.read_bytes()).hexdigest() for s in sources}
    with tempfile.TemporaryDirectory(prefix="candidate-compile-") as temporary:
        subprocess.run([a.java,"-cp",a.compiler_classpath,"org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
            "-no-stdlib","-no-reflect","-jvm-target","17","-classpath",a.runtime_classpath,"-d",temporary,
            *map(str,sources),str(Path(__file__).with_name("OutdoorCounterexamples.kt"))],check=True,timeout=120)
        result=subprocess.run([a.java,"-cp",temporary+":"+a.runtime_classpath,
            "com.programmesport.labreview.OutdoorCounterexamplesKt"],capture_output=True,text=True,timeout=30)
        if result.returncode:
            raise RuntimeError("Isolated fixture failed: " + result.stderr[-900:])
    report=dict(candidate_sha=a.candidate_sha,mistral_sha=a.mistral_sha,work_remote_sha=a.work_remote_sha,
        local_snapshot_sha=subprocess.check_output(["git","rev-parse","HEAD"],cwd=ROOT,text=True).strip(),
        runtime="Isolated JVM, candidate files plus current compiled Work engine/domain; not Android or adoption",
        sources_sha256=hashes,mistralProgramSourcesCompile=a.mistral_root is not None,counterexamples=json.loads(result.stdout))
    a.output.parent.mkdir(parents=True,exist_ok=True)
    a.output.write_text(json.dumps(report,indent=2)+"\n")
    print(json.dumps(report["counterexamples"]))

if __name__=="__main__":main()
