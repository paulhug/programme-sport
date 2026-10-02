#!/usr/bin/env python3
"""Read-only scope/matrix gate: forbids modifications outside dedicated Samsung paths."""
import json
import argparse
import pathlib
import subprocess

ROOT = pathlib.Path(__file__).resolve().parents[2]
BASE = 'a96e800df55c3ae28f437be2c013b7134ced2408'
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--integration', action='store_true', help='Post-0.43 scope against final Claude HEAD')
integration = parser.parse_args().integration
allowed = (
    'domain-model/src/main/kotlin/com/programmesport/healtharchive/',
    'connectors/src/main/kotlin/com/programmesport/healtharchive/',
    'connectors/src/test/kotlin/com/programmesport/healtharchive/',
    'connectors/src/samsungHealth/kotlin/com/programmesport/healtharchive/samsung/',
    'connectors/src/samsungHealthTest/kotlin/com/programmesport/healtharchive/samsung/',
    'data-local/src/main/kotlin/com/programmesport/healtharchive/',
    'data-local/src/test/kotlin/com/programmesport/healtharchive/',
    'tools/health-archive-harness/', 'docs/samsung-health/',
    'docs/HANDOFF-SAMSUNG-HEALTH-WIP.md',
)
if integration:
    BASE = '26a8d167c2d416a89e544161857ec3213e5279d4'
    allowed += (
        'HANDOFF.md', 'app-ui/build.gradle.kts', 'app-ui/gradle.lockfile',
        'gradle/verification-metadata.xml',
        'app-ui/src/samsung/', 'app-ui/src/withoutSamsung/', 'app-ui/src/samsungTest/',
        'app-ui/src/main/kotlin/com/programmesport/adaptive/SamsungArchiveFiles.kt',
        'app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt',
        'app-ui/src/main/kotlin/com/programmesport/adaptive/Diagnostics.kt',
        'app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt',
        'app-ui/src/main/kotlin/com/programmesport/adaptive/SyncHubScreen.kt',
        'app-ui/src/test/kotlin/com/programmesport/adaptive/DiagnosticsSurfaceTest.kt',
        'app-ui/src/test/kotlin/com/programmesport/adaptive/NavigationRoutesTest.kt',
        'engine-core/src/main/kotlin/com/programmesport/ConnectorRegistry.kt',
    )
changed = subprocess.check_output(['git', 'diff', '--name-only', BASE], cwd=ROOT, text=True).splitlines()
changed += subprocess.check_output(['git', 'ls-files', '--others', '--exclude-standard'], cwd=ROOT, text=True).splitlines()
outside = [p for p in changed if not any(p.startswith(a) if a.endswith('/') else p == a for a in allowed)]
assert not outside, f'Modification outside isolated Samsung scope: {outside}'
assert not any(pathlib.Path(p).suffix.lower() in {'.aar','.jar','.apk','.zip','.dex','.class'} for p in changed), 'No proprietary SDK or binary in this branch diff'
rows = json.loads((ROOT/'docs/samsung-health/DATA-MATRIX.json').read_text())['rows']
required = {'name','source','api','permission','type','unit','granularity','timestamp','history',
            'seriesOrAggregate','provenance','quality','viaHealthConnect','directSamsung','redundancy',
            'galaxy','license','implementation','verification','sources'}
assert all(required <= r.keys() for r in rows)
assert all(r['verification']['deviceTested'] is False for r in rows)
assert len({(r['source'], r['name']) for r in rows}) == len(rows)
assert sum(r['source'].startswith('Samsung') for r in rows) == 25
assert sum(r['verification']['codeCompiled'] for r in rows if not r['source'].startswith('Samsung')) == 40
assert sum(r['verification']['codeCompiled'] for r in rows if r['source'].startswith('Samsung')) == 25
assert next(r for r in rows if r['name']=='MindfulnessSession')['permission'].endswith('READ_MINDFULNESS')
print(f'{"Post-0.43 integration" if integration else "Isolated"} scope OK against {BASE}; {len(rows)} inventory rows; 40 compiled HC mappings + 25 Samsung API entries; 0 device claims')
