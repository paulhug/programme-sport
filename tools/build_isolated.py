#!/usr/bin/env python3
"""Build in a private directory, then copy completed evidence back atomically.

Needs JAVA_HOME (JDK 17), SPORT_TEST_JAVA_HOME (21), ANDROID_HOME, and the
preview keystore in SPORT_PREVIEW_KEYSTORE. SPORT_GRADLE_BIN may name an
already verified Gradle 9.6 binary; otherwise the checked wrapper is used.
No signing key or workstation configuration is copied into the source ZIP.
"""
from pathlib import Path
import json
import hashlib
import os
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.parse

root = Path(__file__).resolve().parents[1]
work = Path(os.environ.get('SPORT_BUILD_DIR') or tempfile.mkdtemp(prefix='sport-build-'))
project = work / root.name
work.mkdir(parents=True, exist_ok=True)
shutil.copytree(root, project, dirs_exist_ok=True, ignore=shutil.ignore_patterns(
    'build', '.gradle', '.kotlin', '.git', '__pycache__', 'evidence', 'local.properties'))
env = dict(os.environ, GRADLE_USER_HOME=str(work / 'gradle-home'))
env['JAVA_HOME'] = os.environ['JAVA_HOME']
sdk = Path(os.environ['ANDROID_HOME'])
(project / 'local.properties').write_text('sdk.dir=' + str(sdk) + '\n')
cache = Path(env['GRADLE_USER_HOME'])
cache.mkdir(exist_ok=True)
properties = []
for protocol in ['https', 'http']:
    parsed = urllib.parse.urlparse(os.environ.get(protocol.upper() + '_PROXY', ''))
    if parsed.hostname:
        properties += [f'systemProp.{protocol}.proxyHost={parsed.hostname}',
                       f'systemProp.{protocol}.proxyPort={parsed.port or 80}']
        if parsed.username or parsed.password:
            raise SystemExit('Configure proxy authentication outside this helper.')
no_proxy = os.environ.get('NO_PROXY', '').split(',')
if no_proxy:
    properties += ['systemProp.http.nonProxyHosts=' + '|'.join(
        ('*' + p if p.startswith('.') else p) for p in no_proxy if p)]
if Path('/etc/ssl/certs/java/cacerts').exists():
    properties += ['systemProp.javax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts']
properties += ['org.gradle.java.installations.paths=' + ','.join(
    os.environ[k] for k in ['JAVA_HOME', 'SPORT_TEST_JAVA_HOME'] if k in os.environ)]
(cache / 'gradle.properties').write_text('\n'.join(properties) + '\n')
tasks = sys.argv[1:] or [':engine-core:test', ':connectors:testDebugUnitTest',
                         ':app-ui:testDebugUnitTest', ':app-ui:assemblePreview', ':app-ui:lintPreview', ':toolingInventory']
binary = os.environ.get('SPORT_GRADLE_BIN', str(project / 'gradlew'))
Path(binary).chmod(0o755)
args = [binary, *tasks, '--dependency-verification=strict', '--no-daemon', '--console=plain']
start = time.monotonic()
log = work / 'build.log'
print(f'Build directory: {work}', flush=True)
with log.open('w') as output:
    process = subprocess.Popen(args, cwd=project, env=env, stdout=subprocess.PIPE,
                               stderr=subprocess.STDOUT, text=True)
    for line in process.stdout:
        output.write(line)
        output.flush()
        if line.startswith('> Task') or any(s in line for s in ['FAILURE:', 'FAILED', 'BUILD SUCCESSFUL', 'What went wrong:', 'e: file:']):
            print(line.rstrip(), flush=True)
    code = process.wait()
evidence = root / 'docs/evidence/current-build'
evidence.mkdir(parents=True, exist_ok=True)
shutil.copy2(log, evidence / 'build.log')
result = dict(exit_code=code, dependency_verification='strict', elapsed_seconds=round(time.monotonic()-start, 2),
              tasks=tasks, build_directory=str(work))
digest = hashlib.sha256()
for path in sorted(project.rglob('*')):
    relative = path.relative_to(project)
    if not path.is_file() or any(p in {'build', '.gradle', '.kotlin', '.git', 'docs'} for p in relative.parts):
        continue
    if path.name == 'local.properties': continue
    if path.suffix not in {'.kt', '.kts', '.xml', '.json', '.pro', '.lockfile', '.py', '.properties'}: continue
    digest.update(str(relative).encode() + b'\0' + path.read_bytes() + b'\0')
result['source_sha256'] = digest.hexdigest()
tooling_inventory = project / 'build/reports/tooling-coordinates.tsv'
if code == 0 and ':toolingInventory' in tasks and tooling_inventory.is_file():
    result['tooling_inventory_sha256'] = hashlib.sha256(tooling_inventory.read_bytes()).hexdigest()
(evidence / 'build-result.json').write_text(json.dumps(result, indent=2) + '\n')
for module in ['domain-model', 'engine-core', 'content', 'connectors', 'data-local', 'app-ui']:
    schema_source = project / module / 'schemas'
    if schema_source.exists():
        shutil.copytree(schema_source, root / module / 'schemas', dirs_exist_ok=True)
    for part in ['test-results', 'reports', 'outputs', 'screenshots']:
        source = project / module / 'build' / part
        target = root / module / 'build' / part
        if source.exists():
            if target.exists(): shutil.rmtree(target)
            shutil.copytree(source, target)
    lock = project / module / 'gradle.lockfile'
    if lock.exists(): shutil.copy2(lock, root / module / lock.name)
print(json.dumps(result), flush=True)
verification = project / 'gradle/verification-metadata.xml'
if verification.exists():
    (root / 'gradle').mkdir(exist_ok=True)
    shutil.copy2(verification, root / 'gradle/verification-metadata.xml')

if code == 0 and ':toolingInventory' in tasks and tooling_inventory.is_file():
    shutil.copy2(tooling_inventory, evidence / tooling_inventory.name)

raise SystemExit(code)
