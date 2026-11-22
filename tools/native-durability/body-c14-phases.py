#!/usr/bin/env python3
"""Read-only benchLocal handoff. No ADB execution, install, reset, marker or APK changes."""
import argparse
import json
from pathlib import Path
import re
import shlex

PHASES = frozenset((
    'OPEN_KNOWN_FACTS_SEMANTICS', 'OPEN_MINIMAL_HARDWARE_COMMIT',
    'OPEN_MINIMAL_DRAW_DURATION', 'OPEN_INTERACTIVE_DETAILS_SEMANTICS',
    'REGION_MINIMAL_HARDWARE_COMMIT', 'REGION_MINIMAL_DRAW_DURATION', 'REGION_HISTORY_SEMANTICS',
))
CONTRACT = 'known-facts-atlas-region-phases-v2'
SELECTOR = ('com.programmesport.adaptive.NativeDigitalBodyC14PhasesDeviceTest'
            '#identicalWarmOpenKnownReadingsAndRegionHistory')


def source(value):
    if not re.fullmatch('[0-9a-f]{40}', value) or value == '0' * 40:
        raise ValueError('SOURCE_SHA_REQUIRED')
    return value


def receipt(raw, expected_source):
    """Strict allowlist: refuse accidental health/context/text additions, duplicates and partial runs."""
    expected_source = source(expected_source)
    if not isinstance(raw, list) or len(raw) != len(PHASES):
        raise ValueError('COMPLETE_PHASES_REQUIRED')
    result = {}
    for row in raw:
        if not isinstance(row, dict) or set(row) != {'phase', 'durationNs', 'sourceSha'}:
            raise ValueError('PHASE_DURATION_SHA_ONLY')
        phase = row['phase']
        duration = row['durationNs']
        if not isinstance(phase, str) or phase not in PHASES or phase in result:
            raise ValueError('EXACT_UNIQUE_PHASES_REQUIRED')
        if type(duration) is not int or not 0 <= duration <= 120_000_000_000:
            raise ValueError('NONNEGATIVE_BOUNDED_DURATION_REQUIRED')
        if row['sourceSha'] != expected_source:
            raise ValueError('SOURCE_SHA_MISMATCH')
        result[phase] = duration
    # Semantics are observed upper bounds, not the first hardware image. Never
    # compare either draw clock's absolute anchor with elapsedRealtimeNanos.
    for first, later in (
            ('OPEN_KNOWN_FACTS_SEMANTICS', 'OPEN_INTERACTIVE_DETAILS_SEMANTICS'),
            ('OPEN_MINIMAL_HARDWARE_COMMIT', 'OPEN_INTERACTIVE_DETAILS_SEMANTICS'),
            ('OPEN_MINIMAL_DRAW_DURATION', 'OPEN_MINIMAL_HARDWARE_COMMIT'),
            ('REGION_MINIMAL_DRAW_DURATION', 'REGION_MINIMAL_HARDWARE_COMMIT'),
            ('REGION_MINIMAL_HARDWARE_COMMIT', 'REGION_HISTORY_SEMANTICS')):
        if result[first] > result[later]:
            raise ValueError('PHASE_CAUSAL_ORDER_REQUIRED')
    return result


def unique_object(pairs):
    value = {}
    for key, item in pairs:
        if key in value:
            raise ValueError("DUPLICATE_FIELD_REFUSED")
        value[key] = item
    return value


def read(path, expected):
    content = Path(path).read_text(encoding='utf-8')
    # A saved JSON receipt OR one instrumentation status; never echo surrounding log data.
    if content.lstrip().startswith('['):
        raw = json.loads(content, object_pairs_hook=unique_object)
    else:
        # A status can be printed before instrumentation later fails. Partial or
        # failed device runs must not become a successful before/after receipt.
        codes = re.findall(r'^INSTRUMENTATION_CODE:\s*(-?\d+)\s*$', content, re.M)
        if codes != ['-1'] or any(marker in content for marker in (
                'INSTRUMENTATION_FAILED:', 'INSTRUMENTATION_STATUS: stack=',
                'INSTRUMENTATION_RESULT: shortMsg=', 'FAILURES!!!')):
            raise ValueError('SUCCESSFUL_INSTRUMENTATION_REQUIRED')
        lines = [line.split('bodyC14Phases=', 1)[1].strip() for line in content.splitlines()
                 if line.startswith('INSTRUMENTATION_STATUS: bodyC14Phases=')]
        if len(lines) != 1:
            raise ValueError('ONE_SUCCESSFUL_PHASE_RECEIPT_REQUIRED')
        raw = json.loads(lines[0], object_pairs_hook=unique_object)
    return receipt(raw, expected)


def command(sha):
    return shlex.join(['adb', 'shell', 'am', 'instrument', '-w', '-r',
        '-e', 'class', SELECTOR, '-e', 'nativeBodyC14Phases', CONTRACT,
        '-e', 'nativeD20BodyC14Fixture', 'synthetic-memory-body-c14-v1',
        '-e', 'nativePlatformFixture', 'true', '-e', 'nativeD20IsolatedFixture', 'true',
        '-e', 'nativeSourceSha', source(sha),
        'com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner'])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest='mode', required=True)
    cmd = commands.add_parser('command', help='Print only; existing D20 admission required before execution')
    cmd.add_argument('--source', required=True)
    compare = commands.add_parser('compare', help='Same bench revision/fixture/settings required externally')
    compare.add_argument('--before', required=True)
    compare.add_argument('--before-source', required=True)
    compare.add_argument('--after', required=True)
    compare.add_argument('--after-source', required=True)
    args = parser.parse_args()
    try:
        if args.mode == 'command':
            print(command(args.source))
        else:
            before = read(args.before, args.before_source)
            after = read(args.after, args.after_source)
            print(json.dumps([dict(phase=phase, beforeDurationNs=before[phase], afterDurationNs=after[phase],
                                  deltaDurationNs=after[phase] - before[phase],
                                  beforeSourceSha=args.before_source, afterSourceSha=args.after_source)
                              for phase in sorted(PHASES)], separators=(',', ':')))
    except (ValueError, OSError, TypeError, KeyError):
        # Do not print raw JSON, filesystem contents or parser exception (may contain private text).
        parser.exit(2, 'C14_PHASE_RECEIPT_REFUSED\n')


if __name__ == '__main__':
    main()
