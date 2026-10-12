#!/usr/bin/env python3
"""Compact JUnit evidence for the cycle; no test payload, SDK output or personal data."""
import argparse
import json
import subprocess
from pathlib import Path
import xml.etree.ElementTree as ET

MODULES = ('domain-model', 'engine-core', 'content', 'experience-2027',
           'exercise-visual-2027', 'editorial-2027', 'connectors', 'data-local', 'app-ui')


def report(root, results=None):
    modules = {}
    for module in MODULES:
        suites = []
        for path in sorted(((results or root) / module / 'build/test-results').glob('*/TEST-*.xml')):
            item = ET.parse(path).getroot()
            suites.append({'suite': item.attrib['name'], **{
                key: int(item.get(key, '0')) for key in ('tests', 'failures', 'errors', 'skipped')
            }})
        if not suites:
            raise ValueError(f'Missing JUnit evidence: {module}')
        modules[module] = {'suites': suites, **{
            key: sum(s[key] for s in suites) for key in ('tests', 'failures', 'errors', 'skipped')
        }}
    if any(m['failures'] or m['errors'] or m['skipped'] for m in modules.values()):
        raise ValueError('JUnit evidence contains failure/error/skipped; not a complete passed gate')
    return {
        'sourceCommit': subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip(),
        'sourceDirty': bool(subprocess.check_output(['git', 'status', '--porcelain'], cwd=root, text=True).strip()),
        'evidence': 'JUnit on JVM/Robolectric; synthetic fixtures, not Galaxy or real provider IPC',
        'tests': sum(m['tests'] for m in modules.values()), 'modules': modules,
    }


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', required=True, type=Path)
    parser.add_argument('--results-dir', type=Path, help='Merged local JUnit evidence; CI uses current build outputs')
    args = parser.parse_args()
    data = report(Path(__file__).resolve().parent.parent, args.results_dir)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n')
    print(f"JUnit: {data['tests']} successful tests; no physical validation claimed")
