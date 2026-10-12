#!/usr/bin/env python3
"""Isolated platform-only patch over an immutable Claude snapshot. Never modifies the snapshot or product graph."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tempfile

SHA = '125f1e0c970a0e7105e26ba723cdece47fa11ed1'
NAMES = ('MainActivity.kt', 'Today2027.kt', 'NativeDrawOps.kt', 'EditorialPreferencesStore.kt')
PREFIX = Path('com/programmesport/adaptive')

def expected(snapshot, manifest, patch, directory):
    if manifest['commit'] != SHA:
        raise ValueError('Relay patch requires a new review for another Claude SHA')
    blobs = {row['path']: row['gitBlob'] for row in manifest['files']}
    for name in NAMES:
        path = 'app-ui/src/main/kotlin/' + str(PREFIX / name)
        data = (snapshot / path).read_bytes()
        digest = hashlib.sha1(b'blob ' + str(len(data)).encode() + b'\0' + data).hexdigest()
        if blobs.get(path) != digest:
            raise ValueError('Immutable snapshot differs: ' + name)
        target = directory / PREFIX / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
    targets = [line[6:] for line in patch.read_text().splitlines() if line.startswith('+++ b/')]
    if set(targets) != {str(PREFIX / n) for n in ('Today2027.kt', 'NativeDrawOps.kt')} or len(targets) != 2:
        raise ValueError('Unexpected platform patch target')
    subprocess.run(['git', 'apply', '--check', str(patch)], cwd=directory, check=True, capture_output=True)
    subprocess.run(['git', 'apply', str(patch)], cwd=directory, check=True, capture_output=True)

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--snapshot', required=True, type=Path)
    parser.add_argument('--manifest', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    repo = Path(__file__).resolve().parents[2]
    output = args.output.resolve()
    if output.is_relative_to(repo):
        raise ValueError('Output must be outside Work')
    patch = Path(__file__).with_name('claude-relays-125f1e0.patch').resolve()
    bindings = Path(__file__).with_name('claude-relays-main')
    manifest = json.loads(args.manifest.read_text())
    with tempfile.TemporaryDirectory(prefix='claude-platform-review-') as temporary:
        reviewed = Path(temporary)
        expected(args.snapshot, manifest, patch, reviewed)
        if args.check:
            replaced = {PREFIX / name for name in NAMES}
            work = repo / 'app-ui/src/main/kotlin'
            for source in work.rglob('*.kt'):
                relative = source.relative_to(work)
                if relative not in replaced and (output / relative).read_bytes() != source.read_bytes():
                    raise ValueError('Stale Work source in relay overlay: ' + str(relative))
            for name in NAMES:
                if (output / PREFIX / name).read_bytes() != (reviewed / PREFIX / name).read_bytes():
                    raise ValueError('Overlay differs from verified patch: ' + name)
            for source in bindings.glob('*.kt'):
                if (output / PREFIX / source.name).read_bytes() != source.read_bytes():
                    raise ValueError('Overlay binding differs: ' + source.name)
            expected_paths = {p.relative_to(work) for p in work.rglob('*.kt')} | replaced | {PREFIX / p.name for p in bindings.glob('*.kt')}
            if {p.relative_to(output) for p in output.rglob('*.kt')} != expected_paths:
                raise ValueError('Unexpected Kotlin sources in overlay')
        else:
            if output.exists():
                raise ValueError('Use a fresh overlay; existing files are never discarded')
            shutil.copytree(repo / 'app-ui/src/main/kotlin', output)
            for name in NAMES:
                shutil.copyfile(reviewed / PREFIX / name, output / PREFIX / name)
            for source in bindings.glob('*.kt'):
                shutil.copyfile(source, output / PREFIX / source.name)
    print(json.dumps({'claude': manifest['commit'], 'patchSha256': hashlib.sha256(patch.read_bytes()).hexdigest(),
        'scope': 'Reviewed platform patch and bindings; NOT exact unmodified Claude sources or product integration',
        'checked': args.check, 'overlay': str(output)}))

if __name__ == '__main__':
    main()
