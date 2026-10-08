#!/usr/bin/env python3
"""Small read-only Git boundary planner. No network, CI, merge, APK or test dispatch.

Use git fetch first, then --head SHA; if native auth is unavailable, supply exact GitHub
Git commit/tree JSON via --commit-json and --tree-json. Only --manifest-output writes.
"""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import subprocess

MODULES = ('anatomy-v2', 'exercise-visual-2027', 'editorial-2027', 'experience-2027', 'map-v2', 'navigation-v2', 'route-safety-v2')
TODAY_BOUNDARY = ('app-ui/build.gradle.kts', 'settings.gradle.kts') + tuple(
    'app-ui/src/main/kotlin/com/programmesport/adaptive/' + name + '.kt'
    for name in ('MainActivity', 'Today2027', 'NativeDrawOps', 'EditorialPreferencesStore'))
DEPENDENCIES = {
    'anatomy-v2': {'anatomy-v2', 'exercise-visual-2027'},
    'exercise-visual-2027': {'anatomy-v2', 'exercise-visual-2027'},
    'editorial-2027': {'editorial-2027'},
    'experience-2027': {'experience-2027', 'anatomy-v2', 'editorial-2027'},
    'map-v2': {'map-v2', 'navigation-v2'},
    'navigation-v2': {'map-v2', 'navigation-v2'},
    'route-safety-v2': {'route-safety-v2'},
}

def module(path):
    if path in TODAY_BOUNDARY:
        return 'experience-2027'
    name = path.split('/')[0]
    return name if name in MODULES else None

def manifest(head, tree):
    if tree.get('truncated') or not re.fullmatch('[0-9a-f]{40}', head):
        raise ValueError('Require a complete tree and exact commit SHA')
    files = []
    experience_present = any(row['path'] == 'experience-2027/build.gradle.kts' for row in tree['tree'])
    for row in tree['tree']:
        if row['type'] != 'blob':
            continue
        path = row['path']
        if path in TODAY_BOUNDARY and not experience_present:
            continue
        if '..' in PurePosixPath(path).parts or path.startswith('/'):
            raise ValueError('Unsafe Git path')
        if module(path) or (path.startswith('docs/contracts/') and path.endswith('.md')):
            files.append({'path': path, 'gitBlob': row['sha']})
    return {'commit': head, 'tree': tree['sha'], 'files': sorted(files, key=lambda f: f['path'])}

def plan(previous, current):
    old = {f['path']: f['gitBlob'] for f in previous['files']}
    new = {f['path']: f['gitBlob'] for f in current['files']}
    changed = sorted(p for p in old.keys() | new.keys() if old.get(p) != new.get(p))
    touched = sorted({module(p) for p in changed if module(p)})
    relevant = sorted(set().union(*(DEPENDENCIES[m] for m in touched))) if touched else []
    # Compile dependencies, but don't repeat their unchanged suites/benchmarks for a new screen.
    tests = set(touched)
    for m in touched:
        if m in ('anatomy-v2', 'exercise-visual-2027', 'map-v2', 'navigation-v2'):
            tests.update(DEPENDENCIES[m])
    # Contract-only commits still require reading, but don't rerun unchanged code automatically.
    return {'previous': previous['commit'], 'head': current['commit'], 'tree': current['tree'],
            'changedCodeOrResources': [p for p in changed if module(p)],
            'contractsToRead': [p for p in changed if p.startswith('docs/contracts/') and p in old],
            'contractsNewlyObserved': [p for p in changed if p.startswith('docs/contracts/') and p not in old],
            'touchedModules': touched, 'compileModules': relevant,
            'dependencyCompileTasks': [f':{m}:compileKotlin' for m in relevant],
            'moduleTasks': [f':{m}:test' for m in sorted(tests)],
            'androidFilters': (["*ClaudeEditorial*Test"] if 'editorial-2027' in touched else []) +
                (["*ClaudeTodayAndroidBoundaryProbeTest"] if 'experience-2027' in touched else []) +
                (["*ClaudeAnatomyAndroidProbeTest", "*ClaudeRendererBudgetTest", "*ClaudeExplorerAndroidBoundaryTest"]
                 if any(m in touched for m in ('anatomy-v2','exercise-visual-2027')) else []),
            'manualBoundaryReview': [m for m in relevant if m in ('map-v2', 'navigation-v2', 'route-safety-v2')],
            'androidComposeOverlayReview': 'experience-2027' in relevant,
            'excluded': ['full gate', 'CI dispatch', 'APK', 'merge', 'production graph'],
            'note': 'Only modules with probe coverage get automatic Android filters. Old manifests may have incomplete contract baselines.'}

def verify(snapshot, current):
    root = snapshot.resolve()
    for entry in current['files']:
        path = (root / entry['path']).resolve()
        if not path.is_relative_to(root):
            raise ValueError('Snapshot escapes its root')
        data = path.read_bytes()
        digest = hashlib.sha1(b'blob ' + str(len(data)).encode() + b'\0' + data).hexdigest()
        if digest != entry['gitBlob']:
            raise ValueError('Snapshot blob mismatch: ' + entry['path'])
    return len(current['files'])

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--previous', type=Path, required=True)
    parser.add_argument('--head', required=True)
    parser.add_argument('--tree-json', type=Path)
    parser.add_argument('--commit-json', type=Path)
    parser.add_argument('--manifest-output', type=Path)
    parser.add_argument('--snapshot', type=Path)
    args = parser.parse_args()
    if not re.fullmatch('[0-9a-f]{40}', args.head):
        parser.error('--head must be the verified full commit SHA')
    if args.tree_json:
        if not args.commit_json:
            parser.error('--commit-json is required with --tree-json')
        tree = json.loads(args.tree_json.read_text())
        commit = json.loads(args.commit_json.read_text())
        if commit['sha'] != args.head or commit['tree']['sha'] != tree['sha']:
            raise ValueError('Commit/tree identity mismatch')
    else:
        sha = subprocess.check_output(['git', 'rev-parse', args.head + '^{tree}'], text=True).strip()
        rows = []
        for row in subprocess.check_output(['git', 'ls-tree', '-r', '-z', args.head]).split(b'\0'):
            if not row:
                continue
            meta, path = row.split(b'\t', 1)
            _, kind, blob = meta.decode().split()
            rows.append({'path': path.decode(), 'type': kind, 'sha': blob})
        tree = {'sha': sha, 'truncated': False, 'tree': rows}
    current = manifest(args.head, tree)
    report = plan(json.loads(args.previous.read_text()), current)
    if args.snapshot:
        report['verifiedSnapshotBlobs'] = verify(args.snapshot, current)
    if args.manifest_output:
        args.manifest_output.write_text(json.dumps(current, indent=2) + '\n')
    print(json.dumps(report, indent=2, ensure_ascii=False))

if __name__ == '__main__':
    main()
