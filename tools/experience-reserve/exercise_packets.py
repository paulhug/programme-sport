#!/usr/bin/env python3
"""Export selected production packets from existing sources. No content or geometry generation."""
import argparse
import hashlib
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[2]
PACK = 'content/src/main/resources/base-fr.json'
FACTS = 'docs/generated/experience-reserve/anatomy-links.json'
MANIFEST = 'docs/generated/experience-reserve/source-manifest.json'
RECEIPT = 'docs/generated/experience-reserve/export-receipt.json'


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def encoded(data):
    return json.dumps(data, ensure_ascii=False, sort_keys=True, indent=2, allow_nan=False) + '\n'


def packet(root, exercise_id):
    if not re.fullmatch(r'[a-z0-9_]+', exercise_id):
        raise ValueError('Invalid canonical exercise ID')
    pack = json.loads((root / PACK).read_text())
    rows = [e for e in pack['exercises'] if e['id'] == exercise_id]
    if len(rows) != 1:
        raise ValueError('Unknown or duplicate canonical exercise ID')
    exercise = rows[0]
    facts = json.loads((root / FACTS).read_text())
    manifest = json.loads((root / MANIFEST).read_text())
    receipt = json.loads((root / RECEIPT).read_text())
    for path in (FACTS, MANIFEST):
        if digest(root/path) != receipt['artifacts'][Path(path).name]:
            raise ValueError('Changed exported facts; regenerate the reserve')
    # Only the fact scope actually consumed here. Other Work/GPS/Health changes do not stale anatomy.
    scope = sorted(p for p in manifest if p.startswith('anatomy-v2/') or p in {
        PACK, 'domain-model/src/main/kotlin/com/programmesport/Model.kt',
        'tools/experience-reserve/kotlin/ProductionReserveExport.kt'})
    if not any(p.startswith('anatomy-v2/src/main/kotlin/') for p in scope) or PACK not in scope:
        raise ValueError('Missing anatomical fact provenance')
    for path in scope:
        if not (root/path).is_file() or digest(root/path) != manifest[path]:
            raise ValueError('Stale anatomical facts: ' + path + '; regenerate the existing pedagogy kit')
    anatomy = [e for e in facts['exercises'] if e['exercise_id'] == exercise_id]
    if len(anatomy) != 1:
        raise ValueError('Missing or duplicate anatomical fact')
    equipment = {e['id']: e for e in pack['equipment']}
    if any(e not in equipment for e in exercise['equipment']):
        raise ValueError('Unknown equipment reference')
    essential = f'experience-2027/src/main/resources/pedagogy/{exercise_id}.json'
    full = f'exercise-visual-2027/src/main/resources/guides/{exercise_id}.json'
    available = [p for p in (essential, full) if (root/p).is_file()]
    if len(available) != 1:
        raise ValueError('Expected exactly one existing pedagogical source')
    sheet_path = available[0]
    sheet = json.loads((root/sheet_path).read_text())
    if sheet['exerciseId'] != exercise_id:
        raise ValueError('Sheet identity mismatch')
    variants = sheet.get('variants') if sheet_path == full else None
    # Preserve prose variants verbatim; only validate structured canonical IDs actually supplied.
    for variant in variants or []:
        target = variant.get('catalogId')
        if target is not None and not any(e['id'] == target for e in pack['exercises']):
            raise ValueError('Unknown canonical variant')
    sources = sorted(set(scope + [sheet_path, FACTS, MANIFEST, RECEIPT, 'tools/experience-reserve/exercise_packets.py']))
    return {
        'schema': 1, 'status': 'PREPARATION_WORK_NON_NORMATIVE', 'exerciseId': exercise_id,
        'catalogue': {'source': PACK, 'pointer': '/exercises/' + str(pack['exercises'].index(exercise)), 'data': exercise},
        'equipment': [equipment[e] for e in exercise['equipment']],
        'pedagogy': {'source': sheet_path, 'tier': 'FULL' if sheet_path == full else 'ESSENTIAL', 'data': sheet},
        'anatomy': {'source': FACTS, 'data': anatomy[0]},
        'structuredVariants': variants,
        'technicalReferences': exercise.get('technique', {}).get('sources', []),
        'gaps': {
            'technicalReferencesAbsent': not exercise.get('technique', {}).get('sources'),
            'rigPhasesNotProvidedByEssentialSheet': sheet_path == essential,
            'canonicalVariantsNotProvidedByEssentialSheet': sheet_path == essential,
            'professionalReviewEstablishedByThisTool': False,
            'equipmentGeometryEstablishedByThisTool': False,
        },
        'sourceSha256': {p: digest(root/p) for p in sources},
    }


def validate_packet(root, data):
    # Compare with the source-derived packet, not merely a loose shape. Reject invented facts,
    # changed IDs/review, stale hashes and missing fields. This is not a pedagogy approval gate.
    if data != packet(root, data.get('exerciseId', '')):
        raise ValueError('Packet differs from current source facts')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest='command', required=True)
    export = sub.add_parser('export')
    selection = export.add_mutually_exclusive_group(required=True)
    selection.add_argument('--exercise', nargs='+')
    selection.add_argument('--all', action='store_true', help='Export all existing canonical exercise IDs')
    export.add_argument('--output', required=True, type=Path)
    check = sub.add_parser('check')
    check.add_argument('packets', nargs='+', type=Path)
    args = parser.parse_args()
    if args.command == 'export':
        if args.all:
            args.exercise = [e['id'] for e in json.loads((ROOT/PACK).read_text())['exercises']]
        if len(set(args.exercise)) != len(args.exercise):
            raise ValueError('Duplicate selection')
        packets = [packet(ROOT, e) for e in args.exercise] # Validate the entire batch before writing.
        if args.output.resolve() == ROOT or ROOT in args.output.resolve().parents and '/src/main/' in str(args.output.resolve()) + '/':
            raise ValueError('Product resource output refused')
        args.output.mkdir(parents=True, exist_ok=True)
        for data in packets:
            (args.output/(data['exerciseId']+'.json')).write_text(encoded(data))
        print(json.dumps({'packets': len(packets), 'status': 'PREPARATION_WORK_NON_NORMATIVE'}))
    else:
        for path in args.packets:
            validate_packet(ROOT, json.loads(path.read_text()))
        print(json.dumps({'checked': len(args.packets), 'pedagogical_approval': False}))


if __name__ == '__main__': main()
