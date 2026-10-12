#!/usr/bin/env python3
"""Prepare an isolated main-source overlay for a reviewed Claude Today snapshot. No repo mutation."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil

NAMES = ('MainActivity.kt', 'Today2027.kt', 'NativeDrawOps.kt', 'EditorialPreferencesStore.kt')

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--snapshot', type=Path, required=True)
    parser.add_argument('--manifest', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    repo = Path(__file__).resolve().parents[2]
    output = args.output.resolve()
    if output == repo or output.is_relative_to(repo) or output.exists():
        raise ValueError('Use a new directory outside the Work checkout')
    blobs = {f['path']: f['gitBlob'] for f in json.loads(args.manifest.read_text())['files']}
    inputs = {}
    for name in NAMES:
        path = 'app-ui/src/main/kotlin/com/programmesport/adaptive/' + name
        data = (args.snapshot / path).read_bytes()
        blob = hashlib.sha1(b'blob ' + str(len(data)).encode() + b'\0' + data).hexdigest()
        if blobs.get(path) != blob:
            raise ValueError('Unverified Android boundary input: ' + path)
        inputs[name] = data
    shutil.copytree(repo / 'app-ui/src/main/kotlin', output)
    for name, data in inputs.items():
        (output / 'com/programmesport/adaptive' / name).write_bytes(data)
    print(json.dumps({'overlay': str(output), 'scope': 'Work main sources plus four exact Claude Today inputs; no product integration',
                      'files': len(list(output.rglob('*.kt')))}, indent=2))

if __name__ == '__main__':
    main()
