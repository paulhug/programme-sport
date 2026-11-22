#!/usr/bin/env python3
"""Validate exported C14/C18 JSON declarations; never device authentication or a performance visa."""
import argparse
import datetime as dt
import hashlib
import json
import math
from pathlib import Path
import re
import stat
import sys


def check(ok, message):
    if not ok:
        raise ValueError(message)


def integer(value, minimum=0):
    check(type(value) is int and minimum <= value <= 2**63 - 1, 'invalid integer')
    return value


def finite(value, minimum=0):
    try:
        valid = type(value) in (int, float) and math.isfinite(value) and value > minimum
    except OverflowError:
        valid = False
    check(valid, 'invalid finite value')
    return value


def fixed(record, **expected):
    for key, value in expected.items():
        actual = record[key]
        check(type(actual) is type(value) and actual == value, 'contract field mismatch: ' + key)


def times(record, start_key, end_key):
    values = []
    for key in (start_key, end_key):
        raw = record[key]
        check(type(raw) is str and re.fullmatch(r'\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?Z', raw),
              'UTC instant required: ' + key)
        # Preserve all nine Instant fraction digits when checking chronology.
        fraction = raw[20:-1] if raw[19] == '.' else ''
        values.append((dt.datetime.fromisoformat(raw[:19] + '+00:00'), int(fraction.ljust(9, '0') or '0')))
    check(values[0] <= values[1], 'reversed UTC interval')


def array(value, size=None):
    check(type(value) is list and (size is None or len(value) == size), 'array size/type mismatch')
    return value


def budget(ns, under, limit):
    integer(ns)
    check(type(under) is bool and under == (ns < limit * 1_000_000), 'inconsistent budget boolean')


def model(value):
    check(isinstance(value, str) and bool(value.strip()), 'missing model context')


def c14(m, source, run):
    check(re.fullmatch('[A-Za-z0-9][A-Za-z0-9_-]{0,63}', run), 'invalid C14 run')
    fixed(m, source=source, runId=run, synthetic=True, completed=True, cleanupComplete=True,
          lastStage='region', sceneColdStart=False, devicePerformanceVisa=False,
          clock='SystemClock.elapsedRealtimeNanos',
          boundary='action-call to Compose semantics-ready; harness overhead included', activities=74, sessions=74)
    times(m, 'startedUtc', 'finishedUtc')
    context = m['context']; model(context['model'])
    for key in ('sdk', 'widthPx', 'heightPx', 'densityDpi'):
        integer(context[key], 1)
    finite(context['fontScale'])
    metrics = array(m['metrics'], 3)
    for metric, (stage, target) in zip(metrics, [('scene', 150), ('layer', 250), ('region', 100)]):
        fixed(metric, stage=stage, targetMs=target)
        budget(metric['elapsedNs'], metric['belowTargetUpperBound'], target)
    return {'collected_stages': 3, 'boundary': m['boundary'], 'clock': m['clock'],
            'over_target_upper_bounds': sum(not x['belowTargetUpperBound'] for x in metrics),
            'render_timing_measured': False}


def c18(m, source, run):
    check(re.fullmatch('[a-z0-9][a-z0-9-]{7,39}', run), 'invalid C18 run')
    fixed(m, contract='c18-native-collection-v1', source=source, run=run, synthetic=True,
          repository_modified=False, performance_qualified=False, collection_complete=True,
          cleanup_complete=True, stage='collected_requires_performance_review',
          facts_source='in_memory_synthetic_not_Room', read_budget_ms=250, gallery_target_hz=60,
          read_kind='first_read_of_this_fixture_in_existing_instrumentation_process',
          book_generator='ChaptersBenchmarkTest.denseWorld',
          book_generator_source='experience-2027/src/test/kotlin/com/programmesport/experience/chapters/ChaptersBenchmarkTest.kt',
          book_generator_source_revision='d3defdcf29b347bed92b2243aee7c6474d0901da',
          book_generator_function_sha256='9c32b43eda0372af74e552a65e672175d1890e0d49bd225117f7b536a60c2d8b',
          jit_scope='single instrumentation process; earlier profiles and repetitions may warm later profiles',
          oracle_measured=False, before_after_comparison=False, years=6, months=61, signatures=300,
          fixture_exercise_id='back_squat', gallery_fixture_reached=True, gesture_count=12,
          frame_metrics_dropped_reports=0)
    check('failure_class' not in m, 'failed collection')
    check(m['repository_read_time_ns'] is None and m['physical_display_fps'] is None, 'unmeasured value fabricated')
    model(m['device_model']); integer(m['android_sdk'], 1)
    times(m, 'started_at_utc', 'finished_at_utc')
    integer(m['book_profile_preparation_ns'])
    check(m['book_profile_order'] == [36, 2000, 10000]
          and all(type(x) is int for x in m['book_profile_order']), 'canonical profile order mismatch')
    # Fixed java.util.Random generator/function hash declared above; these are fixture facts,
    # not measured timings or authenticated device provenance. Reproduced with Java21 Random.
    canonical = {
        36: (8, 1635455460000, 1788776640000),
        2000: (402, 1635305100000, 1792987380000),
        10000: (1952, 1635348240000, 1793024040000),
    }
    over = 0
    for order, (p, count) in enumerate(zip(array(m['book_profiles'], 3), (36, 2000, 10000)), 1):
        fixed(p, order=order, requested_activities=count, activities=count, observed_facts=count,
              anatomy='AnatomyV2.default.exercises', zone='Europe/Paris', generator_first_date='2021-10-27',
              generator_span_days=1826, timing_includes_world_preparation=False,
              read_kind='first call for this world; not process-cold', collection_complete=True)
        sessions = integer(p['sessions'])
        check(sessions == canonical[count][0] and integer(p['closed_sessions']) == sessions
              and integer(p['sets']) == sessions * 3, 'canonical profile facts inconsistent')
        now = integer(p['facts_now_ms'], 1)
        check(now == 1793098800000, 'canonical profile now mismatch')
        first, last = integer(p['first_activity_at_ms'], 1), integer(p['last_activity_at_ms'], 1)
        check((first, last) == canonical[count][1:], 'canonical profile activity interval')
        years, months = integer(p['year_chapters'], 1), integer(p['month_chapters'], 1)
        check((years, months) == (6, 61), 'canonical profile chapter counts inconsistent')
        budget(p['first_book_read_ns'], p['first_book_under_250ms'], 250)
        reads = array(p['repeat_book_reads_ns'], 3 if count == 10000 else 5)
        flags = array(p['repeat_books_under_250ms'], len(reads))
        for ns, under in zip(reads, flags):
            budget(ns, under, 250)
        over += int(not p['first_book_under_250ms']) + sum(not x for x in flags)
    budget(m['gallery_world_first_book_read_ns'], m['gallery_world_first_book_under_250ms'], 250)
    for ns in array(m['gallery_world_repeat_book_reads_ns'], 3):
        integer(ns)
    check(isinstance(m['fixture_exercise_fr'], str) and bool(m['fixture_exercise_fr']), 'exercise label absent')
    display = m['display_context']
    fixed(display, refresh_rate_is_observed_fps=False)
    for key in ('window_width_px', 'window_height_px', 'density_dpi'):
        integer(display[key], 1)
    finite(display['density'])
    if display['declared_display_refresh_hz'] is not None:
        finite(display['declared_display_refresh_hz'])
    begin, end = integer(m['gesture_start_monotonic_ns'], 1), integer(m['gesture_end_monotonic_ns'], 1)
    check(begin < end, 'invalid gesture interval')
    frames = array(m['frame_metrics'])
    check(len(frames) >= 2, 'native frames missing')
    for frame in frames:
        check(begin <= integer(frame['intended_vsync_ns'], 1) <= end, 'frame outside gesture interval')
        integer(frame['total_duration_ns'], 1)
    visible = []
    for key in ('first_visible_signatures', 'last_visible_signatures'):
        ids = array(m[key]); check(bool(ids), 'gallery not visibly reached')
        check(all(isinstance(x, str) and re.fullmatch(r'gallery-tile-SYNTHETIC-c18-(?:[0-9]|[1-9][0-9]|[12][0-9]{2})', x) for x in ids),
              'unexpected gallery signature')
        check(len(ids) == len(set(ids)), 'duplicate visible signature')
        visible.append(set(ids))
    check(visible[0] != visible[1], 'no declared gallery scroll')
    return {'book_profiles': 3, 'gallery_signatures': 300, 'native_frame_reports': len(frames),
            'dropped_reports': 0, 'over_250ms_book_reads': over + int(not m['gallery_world_first_book_under_250ms']),
            'book_clock': 'SystemClock.elapsedRealtimeNanos', 'gesture_clock': 'System.nanoTime',
            'frame_clock': 'FrameMetrics.INTENDED_VSYNC_TIMESTAMP (collector gesture interval)'}


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        check(key not in result, 'duplicate JSON key')
        result[key] = value
    return result


def validate(path, kind, source, run):
    check(re.fullmatch('[0-9a-f]{40}', source), 'expected source must be SHA40')
    path = Path(path).absolute()
    for component in (path, *path.parents):
        check(not component.is_symlink(), 'symlink refused')
    info = path.stat()
    check(stat.S_ISREG(info.st_mode) and info.st_size <= 4 * 1024 * 1024, 'regular bounded JSON file required')
    with path.open('rb') as stream:
        raw = stream.read(4 * 1024 * 1024 + 1)
    check(len(raw) <= 4 * 1024 * 1024, 'JSON grew beyond bound')
    m = json.loads(raw, object_pairs_hook=unique_object)
    check(type(m) is dict, 'JSON object required')
    details = {'c14': c14, 'c18': c18}[kind](m, source, run)
    return dict(kind=kind, source=source, run=run, receipt_sha256=hashlib.sha256(raw).hexdigest(),
                collection_integrity_complete=True, physical_origin_authenticated=False,
                performance_qualified=False, claude_style_visa=False, details=details)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('kind', choices=('c14', 'c18'))
    p.add_argument('receipt', help='JSON value exported from nativeBodyC14Receipt / native_chapters_c18')
    p.add_argument('--source', required=True)
    p.add_argument('--run', required=True)
    a = p.parse_args()
    try:
        result = validate(a.receipt, a.kind, a.source, a.run)
    except (ValueError, KeyError, TypeError, OSError, OverflowError, RecursionError) as error:
        print(json.dumps(dict(collection_integrity_complete=False, performance_qualified=False,
                              physical_origin_authenticated=False, claude_style_visa=False, error=str(error))), file=sys.stderr)
        return 1
    print(json.dumps(result, indent=2, ensure_ascii=False))
    return 0


if __name__ == '__main__':
    sys.exit(main())
