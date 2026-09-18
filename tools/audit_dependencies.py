#!/usr/bin/env python3
"""Query public OSV advisories for the locked preview runtime Maven coordinates.

Only package names and versions are sent. Empty results are not proof that a
package is vulnerability-free; OSV coverage, publication and reachability vary.
"""
import argparse
from datetime import datetime, timedelta, timezone
import hashlib
import json
from pathlib import Path
import urllib.request


def runtime_queries(root):
    lock = root / 'app-ui/gradle.lockfile'
    queries = []
    for line in lock.read_text().splitlines():
        if not line or line.startswith('#') or '=' not in line:
            continue
        coordinate, configurations = line.split('=', 1)
        if 'previewRuntimeClasspath' not in configurations.split(',') or coordinate == 'empty':
            continue
        group, name, version = coordinate.split(':', 2)
        queries.append({'package': {'name': group + ':' + name, 'ecosystem': 'Maven'}, 'version': version})
    if not queries:
        raise ValueError('No locked preview runtime coordinates')
    return queries


def inspect_response(queries, payload):
    results = payload.get('results', []) if isinstance(payload, dict) else []
    complete = (isinstance(results, list) and len(results) == len(queries) and
                all(isinstance(r, dict) and 'error' not in r and not r.get('next_page_token') and
                    isinstance(r.get('vulns', []), list) for r in results))
    if not complete:
        return False, []
    findings = [{'package': q['package']['name'], 'version': q['version'], 'advisories': r['vulns']}
                for q, r in zip(queries, results) if r.get('vulns')]
    return True, findings


def validate_report(root, path, now=None):
    """A release needs a complete, matching report no older than seven days."""
    now = now or datetime.now(timezone.utc)
    report = json.loads(path.read_text())
    checked = datetime.fromisoformat(report['checked_at'])
    if checked.tzinfo is None or not -timedelta(minutes=5) <= now - checked <= timedelta(days=7):
        raise ValueError('Runtime advisory report is older than seven days or has an invalid date')
    queries = runtime_queries(root)
    request = json.dumps({'queries': queries}).encode()
    complete, findings = inspect_response(queries, report.get('response'))
    if (report.get('status') != 'completed' or not complete or findings or
        report.get('findings') != findings or report.get('coordinates') != len(queries) or
        report.get('lock_sha256') != hashlib.sha256((root / 'app-ui/gradle.lockfile').read_bytes()).hexdigest() or
        report.get('query_sha256') != hashlib.sha256(request).hexdigest()):
        raise ValueError('Runtime advisory report is incomplete, mismatched or has findings')
    return report


def run(root, output):
    lock = root / 'app-ui/gradle.lockfile'
    queries = runtime_queries(root)
    request = {'queries': queries}
    encoded = json.dumps(request).encode()
    output.mkdir(parents=True, exist_ok=True)
    (output / 'dependencies-queries.json').write_bytes(encoded)
    req = urllib.request.Request('https://api.osv.dev/v1/querybatch', encoded, {'Content-Type': 'application/json'})
    with urllib.request.urlopen(req, timeout=60) as response:
        payload = json.load(response)
    complete, findings = inspect_response(queries, payload)
    report = {
        'checked_at': datetime.now(timezone.utc).isoformat(),
        'status': 'completed' if complete else 'incomplete',
        'lock_sha256': hashlib.sha256(lock.read_bytes()).hexdigest(),
        'query_sha256': hashlib.sha256(encoded).hexdigest(),
        'coordinates': len(queries), 'response': payload, 'findings': findings,
        'limits': 'Known advisories only; no reachability, undisclosed-vulnerability or Android-platform assessment.',
    }
    (output / 'osv-results.json').write_text(json.dumps(report, indent=2) + '\n')
    print(json.dumps({k: report[k] for k in ['status', 'coordinates', 'findings']}))
    return 0 if complete and not findings else 1


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    raise SystemExit(run(Path(__file__).resolve().parents[1], args.output))
