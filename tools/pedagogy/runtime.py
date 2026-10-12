"""Compile real JVM modules at their declared boundaries; no Android stubs or implicit network."""
from pathlib import Path
import hashlib
import os
import subprocess

MODULES = {
    "domain-model": [], "content": ["domain-model"], "engine-core": ["domain-model"],
    "anatomy-v2": ["domain-model"],
    "exercise-media-v2": ["domain-model", "anatomy-v2"],
    "exercise-visual-2027": ["domain-model", "anatomy-v2"],
}


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def run_probe(root, output):
    if 'kotlin("jvm") version "2.4.20"' not in (root / "build.gradle.kts").read_text():
        raise RuntimeError("Version Kotlin changée : aligner ce banc sur le build réel avant de régénérer")
    if 'api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")' not in (root / "domain-model/build.gradle.kts").read_text():
        raise RuntimeError("Version serialization changée : aligner ce banc sur le build réel")
    libs = root / "tools/local-jvm-harness/libs"
    versions = {
        "compiler": ["kotlin-compiler-embeddable-2.4.20.jar", "kotlin-stdlib-2.4.20.jar",
                     "kotlin-script-runtime-2.4.20.jar", "kotlin-reflect-2.4.20.jar",
                     "annotations-26.0.2.jar", "kotlinx-coroutines-core-jvm-1.10.2.jar"],
        "deps": ["kotlin-stdlib-2.4.20.jar", "kotlinx-serialization-json-jvm-1.9.0.jar",
                 "kotlinx-serialization-core-jvm-1.9.0.jar", "annotations-26.0.2.jar"],
    }
    plugin = libs / "kotlin-serialization-compiler-plugin-embeddable-2.4.20.jar"
    required = {libs / n for names in versions.values() for n in names} | {plugin}
    if any(not p.is_file() for p in required):
        raise RuntimeError("Jars absents : tools/local-jvm-harness/fetch.sh (téléchargement explicite) puis réessayer")
    java = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if os.environ.get("JAVA_HOME") else "java"
    java_version = subprocess.check_output([java, "-version"], stderr=subprocess.STDOUT).decode()
    cache = root / "build/pedagogy/classes"
    cache.mkdir(parents=True, exist_ok=True)
    compiler = os.pathsep.join(str(libs / n) for n in versions["compiler"])
    deps = [str(libs / n) for n in versions["deps"]]
    hashes = {}
    for module, dependencies in MODULES.items():
        sources = sorted((root / module / "src/main/kotlin").rglob("*.kt"))
        if not sources:
            raise RuntimeError(f"Sources du module absentes : {module}")
        # Fail on dependency drift rather than silently masking it with a permissive classpath.
        build = (root / module / "build.gradle.kts").read_text()
        import re
        declared = re.findall(r'api\(project\(":([^"]+)"\)\)', build)
        if sorted(declared) != sorted(dependencies):
            raise RuntimeError(f"Frontière {module} changée : adapter MODULES au build.gradle.kts réel")
        h = hashlib.sha256((java_version + "".join(sha(p) for p in sorted(required)) +
            "".join(str(p.relative_to(root)) + sha(p) for p in sources) +
            "".join(hashes[d] for d in dependencies)).encode()).hexdigest()
        hashes[module] = h
        target = cache / module
        stamp = target / ".source-sha256"
        if not stamp.is_file() or stamp.read_text() != h:
            import shutil
            shutil.rmtree(target, ignore_errors=True)
            target.mkdir()
            print(f"Compilation JVM réelle : {module}", flush=True)
            cp = os.pathsep.join(deps + [str(cache / d) for d in dependencies])
            subprocess.run([java, "-Xmx2g", "-cp", compiler, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
                "-no-stdlib", "-jvm-target", "17", "-Xplugin=" + str(plugin), "-module-name", module,
                "-cp", cp, "-d", str(target), *map(str, sources)], check=True)
            if not any(target.rglob("*.class")):
                raise RuntimeError(f"Aucune classe compilée : {module}")
            stamp.write_text(h)
    cp = os.pathsep.join(deps + [str(cache / m) for m in MODULES])
    target = cache / "probe"
    target.mkdir(exist_ok=True)
    subprocess.run([java, "-Xmx1g", "-cp", compiler, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
        "-no-stdlib", "-jvm-target", "17", "-cp", cp, "-d", str(target),
        str(root / "tools/pedagogy/PedagogyProbe.kt")], check=True)
    runtime_cp = os.pathsep.join([cp, str(target)] + [str(root / m / "src/main/resources") for m in MODULES])
    output.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run([java, "-Duser.language=fr", "-Duser.country=FR", "-Duser.timezone=UTC", "-cp",
        runtime_cp, "com.programmesport.pedagogy.PedagogyProbe", str(output), str(root)], check=True)
