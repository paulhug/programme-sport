"""Strict, metadata-only collection. Partial costs never qualify an archive or a native test."""
import argparse
import csv
import json
from pathlib import Path

PHASES = set("SQLCIPHER_LIBRARY OPEN_KEY_AUTH_SCHEMA BEGIN_IMPORT BUILD_SYNTHETIC_PAGE INGEST_PAGE CONFIRM_IMPORT PREPARE_INDEX INDEX_PAGE READ_AND_AGGREGATE ORIGINAL_READ REOPEN_KEY_AUTH WARM_READ_AND_AGGREGATE VALIDATED_CACHE CONCURRENT_CORRECTION CORRECTED_READ CLEANUP".split())


def validate(data):
    if set(data) != {"schema", "synthetic", "complete", "elapsedMs", "phases"}:
        raise ValueError("Unexpected phase metadata fields")
    if type(data["schema"]) is not int or data["schema"] != 1 or data["synthetic"] is not True or type(data["complete"]) is not bool:
        raise ValueError("Invalid phase envelope")
    if type(data["elapsedMs"]) is not int or data["elapsedMs"] < 0 or not isinstance(data["phases"], list):
        raise ValueError("Invalid phase cost")
    if not 1 <= len(data["phases"]) <= 10000:
        raise ValueError("Invalid phase count")
    ordinals = {}
    for row in data["phases"]:
        if set(row) != {"phase", "ordinal", "status", "startedMs", "durationMs"} or row["phase"] not in PHASES:
            raise ValueError("Unexpected phase fields")
        phase = row["phase"]
        if type(row["ordinal"]) is not int or row["ordinal"] != ordinals.get(phase, 0):
            raise ValueError("Invalid phase ordinal")
        ordinals[phase] = row["ordinal"] + 1
        if type(row["startedMs"]) is not int or not 0 <= row["startedMs"] <= data["elapsedMs"]:
            raise ValueError("Invalid phase start")
        if row["status"] not in {"running", "passed", "failed"}:
            raise ValueError("Invalid phase status")
        duration = row["durationMs"]
        if row["status"] == "running":
            if duration is not None or data["complete"]:
                raise ValueError("Unfinished phase cannot be complete")
        elif type(duration) is not int or not 0 <= duration <= data["elapsedMs"] - row["startedMs"]:
            raise ValueError("Invalid duration")
        if data["complete"] and row["status"] != "passed":
            raise ValueError("Failed phase cannot be complete")
    return data


def collect(call, output):
    """After success/failure/timeout. No raw or unvalidated content is retained."""
    try:
        raw = call('shell', 'run-as', 'com.programmesport.adaptive.debug', 'cat', 'files/native-health-phases.json', check=False, timeout=15)
        if not raw.strip():
            return
        data = validate(json.loads(raw))
        (output / 'health-phases.json').write_text(json.dumps(data, indent=2) + '\n')
    except Exception:
        # Do not replace the original native failure; no exception text or raw adb output.
        (output / 'health-phases-unavailable.json').write_text('{"complete":false,"phase_metadata_available":false}\n')


def collect_fine_history(call, output):
    """Strict whitelist; never retain unvalidated source data from an app file."""
    try:
        raw = call('shell', 'run-as', 'com.programmesport.adaptive.debug', 'cat', 'files/native-health-fine-metrics.json', check=False, timeout=15)
        if not raw.strip():
            return
        data = json.loads(raw)
        prefixes = ('coldYear', 'warmMonth', 'reopenDay')
        if 'reopenYearsMs' in data or 'reopenNarrowYearMs' in data:
            prefixes += ('reopenYears', 'reopenNarrowYear')
        if 'afterAppendYearsMs' in data or 'afterCorrectionYearsMs' in data:
            prefixes += ('afterAppendYears', 'afterCorrectionYears')
        timing = {prefix+suffix for prefix in prefixes
                  for suffix in ('Ms', 'FirstUsefulMs', 'FirstIndexProgressMs')}
        expected = timing | {'synthetic', 'complete', 'openKeyAuthSchemaMs', 'ingestAndConfirmMs',
                             'records', 'finePoints', 'sources', 'originalExact', 'pssKbNotPeak'}
        if 'afterAppendYearsMs' in data:
            expected |= {'dailyAppendRecords', 'dailyAppendFinePoints', 'personalExcludedPoints'}
            if (data.get('dailyAppendRecords'), data.get('dailyAppendFinePoints'), data.get('personalExcludedPoints')) != (2, 600, 1):
                raise ValueError('Unexpected incremental archive size')
        if set(data) != expected or data['synthetic'] is not True or data['complete'] is not True or data['originalExact'] is not True:
            raise ValueError('Incomplete or unexpected fine fixture metadata')
        if (data['records'],data['finePoints'],data['sources']) != (3652,1095600,2):
            raise ValueError('Unexpected archive size')
        nullable = {x for x in timing if x.endswith('FirstIndexProgressMs')} | {'pssKbNotPeak'}
        for key in timing | {'openKeyAuthSchemaMs','ingestAndConfirmMs','pssKbNotPeak'}:
            if key in nullable and data[key] is None:
                continue
            if type(data[key]) is not int or data[key] < 0:
                raise ValueError('Invalid cost')
        (output/'fine-history.json').write_text(json.dumps(data,indent=2)+'\n')
    except Exception:
        (output/'fine-history-unavailable.json').write_text('{"complete":false,"validated_metrics_available":false}\n')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('input', type=Path)
    parser.add_argument('--csv', required=True, type=Path)
    args = parser.parse_args()
    data = validate(json.loads(args.input.read_text()))
    with args.csv.open('w', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=['phase', 'ordinal', 'status', 'startedMs', 'durationMs'])
        writer.writeheader()
        writer.writerows(data['phases'])
    print(json.dumps({'complete': data['complete'], 'elapsed_ms': data['elapsedMs'], 'unfinished': [r['phase'] for r in data['phases'] if r['status'] == 'running']}))


if __name__ == '__main__':
    main()
