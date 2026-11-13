#!/usr/bin/env python3
"""Raw intermediate DEX material only. Never APK/certificate/device admission."""
import argparse
from collections import Counter
import hashlib
import importlib.util
import json
from pathlib import Path
import re
import subprocess
import sys


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    sys.modules[name] = module
    spec.loader.exec_module(module)
    return module


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def sha(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--repository', type=Path, required=True)
    p.add_argument('--dexdump', type=Path, required=True)
    p.add_argument('--dex', action='append', type=Path, required=True, help='each real DEX explicitly; repeat for complete selected output set')
    p.add_argument('--source', required=True, help='expected context only, NOT authenticated by raw DEX')
    p.add_argument('--output', type=Path, required=True, help='new directory, outside DEX inputs')
    a = p.parse_args()
    require(re.fullmatch('[0-9a-f]{40}', a.source), 'EXPECTED_SOURCE_SHA40_REQUIRED')
    out = a.output.absolute(); require(not out.exists(), 'FRESH_OUTPUT_REQUIRED')
    out.mkdir(parents=True)
    result = dict(classification='RAW_INTERMEDIATE_DEX_REVIEW_MATERIAL_ONLY', expected_source=a.source,
                  source_authenticated=False, apk_admission=False, certificate_verified=False,
                  physical_observation_acquired=False, performance_qualified=False, claude_style_visa=False,
                  full_output_set_authenticated=False, selector_policies_verified=False, material_complete=False,
                  explanation='Explicit input DEX set only; not an APK, signature, device, or executed path. Review raw disassembly separately.')
    before = {}; error = None
    try:
        parser = load('existing_dex_definitions', a.repository / 'tools/check_samsung_recipe_apk.py')
        gate = load('existing_native_selector_contracts', a.repository / 'tools/native-durability/verify-d20-keystore-v2-artifact.py')
        executable = a.dexdump.resolve(strict=True)
        counts = Counter(); owners = {}
        files = []
        for supplied in a.dex:
            path = supplied.absolute()
            require(path.is_file() and not path.is_symlink() and path.suffix == '.dex', 'REAL_REGULAR_DEX_REQUIRED')
            path = path.resolve(strict=True)
            require(path not in before, 'DUPLICATE_DEX_ARGUMENT')
            require(not out.is_relative_to(path.parent), 'OUTPUT_MUST_BE_OUTSIDE_INPUT_TREE')
            require(0 < path.stat().st_size <= 256 * 1024 * 1024, 'DEX_SIZE_BOUND')
            before[path] = sha(path)
            # Existing official SDK verification, no -i/-j checksum/verification bypass.
            checked = subprocess.run([str(executable), '-c', str(path)], capture_output=True, timeout=180)
            require(checked.returncode == 0, 'SDK_DEX_CHECKSUM_REFUSED')
            definitions = parser.class_definitions(path.read_bytes())
            counts.update(definitions)
            files.append(dict(path=str(path), bytes=path.stat().st_size, sha256=before[path]))
            for name in gate.ALL_REQUIRED:
                if gate.descriptor(name) in definitions:
                    owners.setdefault(name, []).append(path)
        result['inputs'] = files
        result['required_class_definition_counts'] = {n: counts.get(gate.descriptor(n), 0) for n in gate.ALL_REQUIRED}
        require(all(counts.get(gate.descriptor(n), 0) == 1 for n in gate.ALL_REQUIRED), 'REQUIRED_DEFINITIONS_ABSENT_OR_DUPLICATED')
        # Whole owning DEX retained as plain text; no fake APK/ZIP wrapper or smali translation.
        disassembly = []
        targets = sorted(set(paths[0] for paths in owners.values()))
        for index, path in enumerate(targets):
            dest = out / ('dex-%03d-annotations-and-code.txt' % index)
            with dest.open('wb') as stream:
                done = subprocess.run([str(executable), '-a', '-d', '-f', str(path)], stdout=stream,
                                      stderr=subprocess.PIPE, timeout=180)
            require(done.returncode == 0 and dest.stat().st_size > 0, 'SDK_DISASSEMBLY_FAILED')
            disassembly.append(dict(input=str(path), text=dest.name, sha256=sha(dest)))
        result.update(disassembly=disassembly, material_complete=True,
                      selectors_for_manual_review=[gate.SUITE + '#' + gate.METHOD] + [x[0] + '#' + x[1] for x in gate.COLLECTORS],
                      remaining='Review owning-class public JUnit methods, annotations, guards, opt-ins and receipts. The existing APK supplement cannot be run on these raw DEX files.')
    except Exception as failure:
        error = str(failure) if isinstance(failure, ValueError) else type(failure).__name__
    finally:
        unchanged = all(path.is_file() and sha(path) == value for path, value in before.items())
        result['input_bytes_unchanged'] = unchanged
        if not unchanged:
            error = 'DEX_CHANGED_DURING_INSPECTION'
        if error:
            result.update(material_complete=False, refusal=error)
        (out / 'raw-dex-material-receipt.json').write_text(json.dumps(result, indent=2))
        print(json.dumps(result, indent=2))
    return 2 if error else 0


if __name__ == '__main__':
    sys.exit(main())
