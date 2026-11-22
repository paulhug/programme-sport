"""SYNTHETIC JSON contract fixtures only: no device, Android execution or performance evidence."""
import copy
import json
from pathlib import Path
import tempfile
import unittest

from c14_c18_receipt import validate

SOURCE = 'a' * 40
RUN = 'synthetic-host-only'


def synthetic_c14():
    return dict(source=SOURCE, runId=RUN, synthetic=True, completed=True, cleanupComplete=True,
                lastStage='region', sceneColdStart=False, devicePerformanceVisa=False,
                clock='SystemClock.elapsedRealtimeNanos',
                boundary='action-call to Compose semantics-ready; harness overhead included', activities=74, sessions=74,
                startedUtc='2026-11-04T00:00:00Z', finishedUtc='2026-11-04T00:01:00Z',
                context=dict(model='SYNTHETIC-NOT-A-DEVICE', sdk=36, widthPx=100, heightPx=200, densityDpi=160, fontScale=1.0),
                metrics=[dict(stage=s, targetMs=t, elapsedNs=t * 1_000_000, belowTargetUpperBound=False)
                         for s, t in [('scene', 150), ('layer', 250), ('region', 100)]])


def synthetic_c18():
    profiles = []
    canonical={36:(8,1635455460000,1788776640000),2000:(402,1635305100000,1792987380000),10000:(1952,1635348240000,1793024040000)}
    for order, n in enumerate((36, 2000, 10000), 1):
        sessions,first,last=canonical[n]
        profiles.append(dict(order=order, requested_activities=n, activities=n, observed_facts=n,
                             anatomy='AnatomyV2.default.exercises', zone='Europe/Paris', generator_first_date='2021-10-27',
                             generator_span_days=1826, timing_includes_world_preparation=False,
                             read_kind='first call for this world; not process-cold', collection_complete=True,
                             sessions=sessions, closed_sessions=sessions, sets=sessions*3, facts_now_ms=1793098800000,
                             first_activity_at_ms=first, last_activity_at_ms=last,
                             year_chapters=6, month_chapters=61, first_book_read_ns=250000000,
                             first_book_under_250ms=False, repeat_book_reads_ns=[1] * (3 if n == 10000 else 5),
                             repeat_books_under_250ms=[True] * (3 if n == 10000 else 5)))
    return dict(contract='c18-native-collection-v1', source=SOURCE, run=RUN, synthetic=True,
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
                fixture_exercise_id='back_squat', fixture_exercise_fr='SYNTHETIC', gallery_fixture_reached=True,
                gesture_count=12, frame_metrics_dropped_reports=0, repository_read_time_ns=None,
                physical_display_fps=None, device_model='SYNTHETIC-NOT-A-DEVICE', android_sdk=36,
                started_at_utc='2026-11-04T00:00:00Z', finished_at_utc='2026-11-04T00:01:00Z',
                book_profile_preparation_ns=1, book_profile_order=[36, 2000, 10000], book_profiles=profiles,
                gallery_world_first_book_read_ns=1, gallery_world_first_book_under_250ms=True,
                gallery_world_repeat_book_reads_ns=[1, 2, 3],
                display_context=dict(refresh_rate_is_observed_fps=False, window_width_px=100, window_height_px=200,
                                     density_dpi=160, density=1.0, declared_display_refresh_hz=60.0),
                gesture_start_monotonic_ns=100, gesture_end_monotonic_ns=1000,
                frame_metrics=[dict(intended_vsync_ns=200, total_duration_ns=1), dict(intended_vsync_ns=300, total_duration_ns=2)],
                first_visible_signatures=['gallery-tile-SYNTHETIC-c18-0'], last_visible_signatures=['gallery-tile-SYNTHETIC-c18-299'])


class SyntheticReceiptsTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix='SYNTHETIC-c14-c18-')
        self.addCleanup(self.temp.cleanup)
        self.path = Path(self.temp.name) / 'synthetic.json'

    def receipt(self, kind, data, source=SOURCE, run=RUN):
        self.path.write_text(json.dumps(data))
        return validate(self.path, kind, source, run)

    def test_complete_synthetic_collections_never_gain_visa_even_when_budgets_fail(self):
        for kind, data in [('c14', synthetic_c14()), ('c18', synthetic_c18())]:
            with self.subTest(kind=kind):
                report = self.receipt(kind, data)
                self.assertTrue(report['collection_integrity_complete'])
                self.assertFalse(report['performance_qualified'])
                self.assertFalse(report['physical_origin_authenticated'])
                self.assertFalse(report['claude_style_visa'])
        self.assertFalse(self.receipt('c14', synthetic_c14())['details']['render_timing_measured'])

    def test_source_run_and_cleanup_must_match(self):
        for kind, data, cleanup in [('c14', synthetic_c14(), 'cleanupComplete'), ('c18', synthetic_c18(), 'cleanup_complete')]:
            with self.subTest(kind=kind):
                with self.assertRaises(ValueError):
                    self.receipt(kind, data, source='b' * 40)
                with self.assertRaises(ValueError):
                    self.receipt(kind, data, run='other-run')
                data[cleanup] = False
                with self.assertRaises(ValueError):
                    self.receipt(kind, data)

    def test_clock_type_utc_and_semantics_stages(self):
        data = synthetic_c14()
        for key, bad in [('clock', 'GPU'), ('finishedUtc', '2026-11-03T00:00:00Z'), ('activities', True)]:
            changed = copy.deepcopy(data); changed[key] = bad
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.receipt('c14', changed)
        for key, bad in [('stage', 'rendered'), ('elapsedNs', 1.5), ('belowTargetUpperBound', True)]:
            changed = copy.deepcopy(data); changed['metrics'][0][key] = bad
            with self.subTest(metric=key), self.assertRaises(ValueError):
                self.receipt('c14', changed)

    def test_canonical_profiles_and_budget_bool(self):
        data = synthetic_c18()
        for key, bad in [('requested_activities', 9999), ('sets', 5), ('first_book_under_250ms', True)]:
            changed = copy.deepcopy(data); changed['book_profiles'][2][key] = bad
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.receipt('c18', changed)
        data['book_profiles'].pop()
        with self.assertRaises(ValueError):
            self.receipt('c18', data)

    def test_gallery_requires_frames_scroll_and_zero_drops(self):
        data = synthetic_c18()
        for key, bad in [('frame_metrics', []), ('frame_metrics_dropped_reports', 1), ('signatures', 299),
                         ('last_visible_signatures', data['first_visible_signatures']), ('physical_display_fps', 60)]:
            changed = copy.deepcopy(data); changed[key] = bad
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.receipt('c18', changed)
        data['frame_metrics'][0]['intended_vsync_ns'] = 99
        with self.assertRaises(ValueError):
            self.receipt('c18', data)

    def test_utc_requires_real_instant_not_date_only(self):
        for kind,factory,start,end in [('c14',synthetic_c14,'startedUtc','finishedUtc'),
                                      ('c18',synthetic_c18,'started_at_utc','finished_at_utc')]:
            data=factory();data[start]=data[end]='2026-11-04Z'
            with self.subTest(kind=kind), self.assertRaises(ValueError):self.receipt(kind,data)

    def test_reversed_submicrosecond_instants_are_refused(self):
        data = synthetic_c14()
        data['startedUtc'] = '2026-11-04T00:00:00.000000002Z'
        data['finishedUtc'] = '2026-11-04T00:00:00.000000001Z'
        with self.assertRaises(ValueError):
            self.receipt('c14', data)

    def test_cli_rejects_huge_numeric_context_and_nested_json_without_traceback(self):
        import contextlib,io,sys
        from unittest.mock import patch
        from c14_c18_receipt import main
        data=synthetic_c14();data['context']['fontScale']=10**400
        payloads=[json.dumps(data),'['*1500+'0'+']'*1500,'[]','null',json.dumps(dict(synthetic_c14(),context=[]))]
        for raw in payloads:
            self.path.write_text(raw)
            output=io.StringIO()
            with patch.object(sys,'argv',['validator','c14',str(self.path),'--source',SOURCE,'--run',RUN]), contextlib.redirect_stderr(output):
                self.assertEqual(1,main())
            self.assertFalse(json.loads(output.getvalue())['collection_integrity_complete'])

    def test_gallery_requires_current_year_even_when_current_month_has_no_sessions(self):
        self.receipt('c18', synthetic_c18())
        for changes in [dict(years=5), dict(months=60), dict(years=5, months=60)]:
            data=synthetic_c18();data.update(changes)
            with self.subTest(changes=changes), self.assertRaises(ValueError):self.receipt('c18',data)

    def test_canonical_generator_facts_are_exact_not_merely_bounded(self):
        for changes in [dict(sessions=2,closed_sessions=2,sets=6),
                        dict(first_activity_at_ms=1635305100001),dict(month_chapters=30),
                        dict(last_activity_at_ms=1792987380001)]:
            data=synthetic_c18();data['book_profiles'][1].update(changes)
            with self.subTest(changes=changes), self.assertRaises(ValueError):self.receipt('c18',data)



if __name__ == '__main__':
    unittest.main()
