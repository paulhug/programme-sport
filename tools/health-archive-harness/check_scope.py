#!/usr/bin/env python3
"""Read-only scope/matrix gate: forbids modifications outside dedicated Samsung paths."""
import json
import pathlib
import subprocess

ROOT = pathlib.Path(__file__).resolve().parents[2]
BASE = 'a96e800df55c3ae28f437be2c013b7134ced2408'
allowed = (
    'domain-model/src/main/kotlin/com/programmesport/healtharchive/',
    'connectors/src/main/kotlin/com/programmesport/healtharchive/',
    'connectors/src/test/kotlin/com/programmesport/healtharchive/',
    'data-local/src/main/kotlin/com/programmesport/healtharchive/',
    'data-local/src/test/kotlin/com/programmesport/healtharchive/',
    'tools/health-archive-harness/', 'docs/samsung-health/',
    'docs/HANDOFF-SAMSUNG-HEALTH-WIP.md',
)
changed = subprocess.check_output(['git', 'diff', '--name-only', BASE], cwd=ROOT, text=True).splitlines()
changed += subprocess.check_output(['git', 'ls-files', '--others', '--exclude-standard'], cwd=ROOT, text=True).splitlines()
outside = [p for p in changed if not p.startswith(allowed)]
assert not outside, f'Modification outside isolated Samsung scope: {outside}'
rows = json.loads((ROOT/'docs/samsung-health/DATA-MATRIX.json').read_text())['rows']
required = {'name','source','api','permission','type','unit','granularity','timestamp','history',
            'seriesOrAggregate','provenance','quality','viaHealthConnect','directSamsung','redundancy',
            'galaxy','license','implementation','verification','sources'}
assert all(required <= r.keys() for r in rows)
assert all(r['verification']['deviceTested'] is False for r in rows)
assert len({(r['source'], r['name']) for r in rows}) == len(rows)
assert sum(r['source'].startswith('Samsung') for r in rows) == 25
assert sum(r['verification']['codeCompiled'] for r in rows) == 40
assert next(r for r in rows if r['name']=='MindfulnessSession')['permission'].endswith('READ_MINDFULNESS')
print(f'Isolated scope OK; {len(rows)} inventory rows; 40 compiled HC mappings; 0 device claims')
