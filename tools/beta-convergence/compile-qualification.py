#!/usr/bin/env python3
"""Compilation stricte complète ; traces techniques bornées si le compilateur s'allonge."""
from pathlib import Path
import hashlib
import os
import signal
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'build/reports/codex-beta'

def snapshot(elapsed):
    java = Path(os.environ['JAVA_HOME']) / 'bin'
    print(f'PHASE compilation en cours elapsed_s={int(elapsed)}', flush=True)
    for name in ('cpu.max', 'memory.max', 'memory.current'):
        path = Path('/sys/fs/cgroup') / name
        if path.exists():
            print(f'RESSOURCE {name}={path.read_text().strip()}', flush=True)
    try:
        processes = subprocess.run([str(java / 'jps'), '-l'], capture_output=True, text=True, timeout=10, check=True)
        for line in processes.stdout.splitlines():
            pid, _, main = line.partition(' ')
            if 'org.gradle.launcher.daemon.bootstrap.GradleDaemon' not in main or not pid.isdigit():
                continue
            path = OUT / f'compilation-threads-{int(elapsed)}-{pid}.txt'
            with path.open('w') as log:
                result = subprocess.run([str(java / 'jcmd'), pid, 'Thread.print'], stdout=log, stderr=subprocess.STDOUT, timeout=15)
            print(f'DIAGNOSTIC threads exit={result.returncode} file={path.relative_to(ROOT)} sha256={hashlib.sha256(path.read_bytes()).hexdigest()}', flush=True)
    except (OSError, subprocess.SubprocessError) as error:
        print(f'DIAGNOSTIC indisponible type={type(error).__name__}', flush=True)

def main():
    OUT.mkdir(parents=True, exist_ok=True)
    command = [str(ROOT / 'gradlew'), ':app-ui:compileDebugKotlin', ':app-ui:compileDebugUnitTestKotlin',
               ':anatomy-v2:compileTestKotlin', ':engine-core:compileTestKotlin', ':experience-2027:compileTestKotlin',
               ':exercise-visual-2027:compileTestKotlin', ':domain-model:compileTestKotlin',
               ':content:compileTestKotlin', ':data-local:compileDebugUnitTestKotlin', ':connectors:compileDebugUnitTestKotlin',
               '--dependency-verification=strict', '--no-daemon', '--console=plain']
    print('PHASE compilation stricte ; réglages JVM du dépôt conservés ; aucun assemblage APK', flush=True)
    start = time.monotonic()
    process = subprocess.Popen(command, cwd=ROOT, start_new_session=True)
    next_snapshot = 180
    while True:
        try:
            return process.wait(timeout=30)
        except subprocess.TimeoutExpired:
            elapsed = time.monotonic() - start
            if elapsed >= next_snapshot:
                snapshot(elapsed)
                next_snapshot += 180
            if elapsed >= 1200:
                print('ECHEC compilation : budget technique de 20 minutes atteint, aucune qualification déduite.', flush=True)
                try:
                    os.killpg(process.pid, signal.SIGTERM)
                    process.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    os.killpg(process.pid, signal.SIGKILL)
                    process.wait()
                except ProcessLookupError:
                    pass
                return 124

if __name__ == '__main__':
    sys.exit(main())
