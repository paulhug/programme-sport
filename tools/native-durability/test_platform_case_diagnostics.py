import importlib.util
from pathlib import Path
import unittest

spec=importlib.util.spec_from_file_location('ui_platform_diagnostics',Path(__file__).with_name('ui_platform.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class PlatformCaseDiagnosticsTest(unittest.TestCase):
    def test_outer_rule_failure_keeps_code_locations_without_payloads(self):
        import json
        frames=[dict(method='androidx.test.core.app.ActivityScenario.close',file='ActivityScenario.java',line=400,message='PRIVATE'),
            dict(method='android.view.WindowManagerGlobal.updateViewLayout',file='WindowManagerGlobal.java',line=250)]
        rows=module.case_diagnostics({'tests':[dict(status='failed')]},
            'INSTRUMENTATION_STATUS: native_failure_frames='+json.dumps(frames)+'\n')
        outer=next(row['native_failure_frames'] for row in rows if 'native_failure_frames' in row)
        self.assertEqual(2,len(outer))
        self.assertNotIn('PRIVATE',str(outer))

    def test_copilot_geometry_contains_only_fixed_layout_metadata(self):
        import json
        row=dict(phase='copilot-ime-landscape-200',ime_visible=True,input_displayed=True,send_displayed=True,
            orientation=2,font_scale=2.0,decor_height_px=411,display_height_px=411,visible_bottom_px=201,
            decor_top_on_screen_px=0,ime_bottom_px=210,soft_input_mode=48,root_top_px=0,thread_height_dp=40,
            input_bottom_px=200,send_bottom_px=198)
        self.assertEqual(row,module.copilot_geometry(json.dumps(row)))
        rows=module.case_diagnostics({},'INSTRUMENTATION_STATUS: native_copilot_geometry='+json.dumps(row)+'\n')
        self.assertEqual(row,rows[0]['native_copilot_geometry'][0])
        self.assertIsNone(module.copilot_geometry(dict(row,private='PRIVATE')))
        self.assertIsNone(module.copilot_geometry(dict(row,font_scale=float('nan'))))

    def test_focused_copilot_watcher_keeps_its_fixed_phase(self):
        import json
        row=dict(test='copilotImeRotationRecreationAndDecisionKeepControlsAndJournalCanonical',
            phase='waiting for copilot-ime-font-200',category='AssertionError',message='PRIVATE')
        result=module.functional_body_error(json.dumps(row))
        self.assertEqual(row['test'],result['test'])
        self.assertNotIn('PRIVATE',str(result))

    def test_copilot_transition_keeps_safe_framework_frames_without_payloads(self):
        import json
        row=dict(test='weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity',
            phase='waiting for copilot-ime-landscape-200',category='IllegalArgumentException',message='PRIVATE',
            source_frames=[dict(method='androidx.compose.foundation.layout.Node.measure',file='Size.kt',line=40),
                dict(method='android.app.Activity.onCreate',file='Activity.java',line=50)])
        result=module.functional_body_error(json.dumps(row))
        self.assertEqual(2,len(result['source_frames']))
        self.assertNotIn('PRIVATE',str(result))

    def test_copilot_ime_receipt_accepts_only_fixed_flags(self):
        result=module.case_diagnostics({},'INSTRUMENTATION_STATUS: native_copilot_ime=11111111\n')
        flags=result[0]['native_copilot_ime'][0]
        self.assertEqual(8,len(flags))
        self.assertTrue(all(flags.values()))
        self.assertTrue(flags['landscape_200_ime'])
        self.assertEqual([],module.case_diagnostics({},'INSTRUMENTATION_STATUS: native_copilot_ime=11111111PRIVATE\n'))

    def test_process_death_exports_codes_and_frames_without_crash_message(self):
        log='INSTRUMENTATION_RESULT: shortMsg=Process crashed.\nFATAL EXCEPTION: PRIVATE\njava.lang.OutOfMemoryError: PRIVATE value\n at com.programmesport.adaptive.MainActivity.onCreate(MainActivity.kt:50)\n at androidx.compose.ui.platform.Delegate.create-node(Delegate.android.kt:70)\n'
        result=module.termination_diagnostics(log)
        self.assertTrue(result['process_crashed']);self.assertTrue(result['fatal_exception'])
        self.assertEqual(['java.lang.OutOfMemoryError'],result['exception_classes'])
        self.assertEqual(50,result['source_frames'][0]['line'])
        self.assertEqual('Delegate.android.kt',result['source_frames'][1]['file'])
        self.assertNotIn('PRIVATE',str(result))

    def test_thread_snapshot_rejects_values_and_keeps_only_bounded_code_identities(self):
        import json
        data=dict(samples=[dict(test='nativeMapMovesBetweenPlannerAndOutingWithoutRecreationOrCameraLoss',
            last_phase='MAP_LAUNCH_REQUESTED',elapsed_ms=30000,private='PRIVATE',threads=[
                dict(role='MAIN',state='WAITING',name='PRIVATE',frames=[dict(method='android.app.Instrumentation.waitForIdleSync',line=5,private='PRIVATE'),dict(method='PRIVATE value',line=5)]),
                dict(role='PRIVATE',state='WAITING',frames=[])])])
        result=module.thread_samples(json.dumps(data))
        self.assertEqual(1,len(result['samples'][0]['threads']))
        self.assertEqual(1,len(result['samples'][0]['threads'][0]['frames']))
        self.assertNotIn('PRIVATE',str(result))
        for raw in ('[]','{}','null','{"samples":[null]}'):
            self.assertIsNone(module.thread_samples(raw))

    def test_widget_failure_keeps_only_fixed_phase_and_source_locations(self):
        import json
        row = dict(test='widgetHostAndChapterImageUseRealAndroidAndReturnWithoutSharingPrivateData', phase='native_widget_views', category='ComposeTimeoutException')
        self.assertEqual(row, module.functional_body_error(json.dumps(row)))
        row['phase'] = 'native_widget_PRIVATE'
        redacted=module.functional_body_error(json.dumps(row))
        self.assertEqual('unclassified',redacted['phase'])
        self.assertNotIn('PRIVATE',str(redacted))
        self.assertNotIn('@',str(redacted))

    def test_failure_keeps_the_exact_case_phase_and_source_line_without_any_message(self):
        row=dict(class_='unused',test='nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation',
            status='failed',failure_category='AssertionError',last_phase='RASTER_PIXELS_VISIBLE',duration_ms=42,
            message='PRIVATE fixture value',payload='PRIVATE archive')
        row['class']='com.programmesport.adaptive.NativePlatformDurabilityTest'
        log='PRIVATE exception message\n at com.programmesport.adaptive.NativePlatformDurabilityTest.nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation(NativePlatformDurabilityTest.kt:123)\n'
        result=module.case_diagnostics({'tests':[row]},log)
        self.assertEqual(row['test'],result[0]['test']);self.assertEqual(42,result[0]['duration_ms'])
        self.assertEqual(123,result[1]['failed_test_source_locations'][0]['line'])
        self.assertNotIn('PRIVATE',str(result));self.assertNotIn('message',result[0]);self.assertNotIn('payload',result[0])
    def test_known_failure_hints_do_not_export_the_exception_payload(self):
        rows=module.case_diagnostics({'tests':[{'status':'failed'}]},'None of the parents contains ScrollBy PRIVATE archive value')
        self.assertEqual(['SCROLL_ANCESTOR_MISSING'],rows[-1]['failure_hints'])
        self.assertNotIn('PRIVATE',str(rows))

    def test_weekly_watcher_accepts_the_fixed_ready_phase_without_messages(self):
        import json
        row=dict(test='weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity',phase='ready assistant-action-review',category='AssertionError',message='PRIVATE')
        self.assertEqual({'test','phase','category'},set(module.functional_body_error(json.dumps(row))))
        row['phase']='ready private@owner.test'
        redacted=module.functional_body_error(json.dumps(row))
        self.assertEqual('unclassified',redacted['phase'])
        self.assertNotIn('PRIVATE',str(redacted))
        self.assertNotIn('@',str(redacted))

    def test_success_does_not_emit_a_previous_failures_stack(self):
        result=module.case_diagnostics({'tests':[{'status':'passed','test':'case'}]},' at com.programmesport.adaptive.NativePlatformDurabilityTest.old(NativePlatformDurabilityTest.kt:999)')
        self.assertEqual(1,len(result))
    def test_foreign_frames_and_duplicate_locations_are_omitted(self):
        frame=' at com.programmesport.adaptive.NativePlatformDurabilityTest.probe(NativePlatformDurabilityTest.kt:9)'
        result=module.case_diagnostics({'tests':[{'status':'failed'}]},frame+'\n'+frame+'\n at private.Person.value(Personal.kt:7)')
        self.assertEqual(1,len(result[1]['failed_test_source_locations']))
        self.assertNotIn('private',str(result));self.assertNotIn('Personal',str(result))

    def test_boolean_position_markers_and_coroutine_source_frames_are_metadata_only(self):
        log='INSTRUMENTATION_STATUS: native_position_checks=01111110\n'+(' at com.programmesport.adaptive.NativePlatformDurabilityTest$nativeMap$1.invokeSuspend(NativePlatformDurabilityTest.kt:243)\n')
        result=module.case_diagnostics({'tests':[{'status':'failed'}]},log)
        self.assertEqual(243,result[1]['failed_test_source_locations'][0]['line'])
        flags=result[2]['native_position_checks'][0]
        self.assertFalse(flags['camera_matches']);self.assertTrue(flags['marker_matches']);self.assertEqual(8,len(flags));self.assertTrue(flags['source_matches']);self.assertFalse(flags['controller_matches'])
    def test_precision_reports_a_real_hit_without_publishing_the_geometry(self):
        result=module.case_diagnostics({},'INSTRUMENTATION_STATUS: native_marker_precision=101\n')
        self.assertEqual([dict(native_marker_precision=[dict(rendered_hit=True,exact_1e7_degree_match=False,within_25cm=True)])],result)
        self.assertEqual([],module.case_diagnostics({},'INSTRUMENTATION_STATUS: native_marker_precision=101PRIVATE\n'))

    def test_existing_functional_watcher_keeps_only_technical_test_tag_and_category(self):
        import json
        row=dict(test='sessionNavigationNotificationActivityRecreationAndActualFinish',phase='waiting for training-live',category='AssertionError',message='PRIVATE',coordinates='PRIVATE')
        result=module.functional_body_error(json.dumps(row))
        self.assertEqual({'test','phase','category'},set(result));self.assertNotIn('PRIVATE',str(result))
    def test_recreation_is_an_explicit_fixed_phase_without_an_arbitrary_message(self):
        import json
        row=dict(test='sessionNavigationNotificationActivityRecreationAndActualFinish',phase='recreating_session_first',category='AssertionError')
        self.assertEqual(row,module.functional_body_error(json.dumps(row)))
        row['phase']='recreating_session_PRIVATE@example.test'
        redacted=module.functional_body_error(json.dumps(row))
        self.assertEqual('unclassified',redacted['phase'])
        self.assertNotIn('PRIVATE',str(redacted))
        self.assertNotIn('@',str(redacted))

    def test_search_recreation_frames_are_bounded_and_do_not_emit_messages(self):
        import json
        good = dict(method='androidx.test.core.app.ActivityScenario.recreate', file='ActivityScenario.java', line=900)
        row = dict(test='globalSearchKeyboardCanonicalExerciseReturnAndActivityRecreation',
            phase='recreating_search', category='IllegalStateException', message='PRIVATE',
            scenario_intent_matches=False, lifecycle_before_recreation='RESUMED',
            source_frames=[dict(good, payload='PRIVATE'),
                dict(method='private.Person.name', file='Personal.kt', line=3),
                dict(good, file='/private/Person.kt'), dict(good, line=True), dict(good, method='PRIVATE@example.test')])
        result = module.functional_body_error(json.dumps(row))
        self.assertEqual([good], result['source_frames'])
        self.assertFalse(result['scenario_intent_matches']); self.assertEqual('RESUMED', result['lifecycle_before_recreation'])
        self.assertNotIn('PRIVATE', str(result)); self.assertNotIn('payload', str(result))
        row['scenario_intent_matches'] = 'PRIVATE'; row['lifecycle_before_recreation'] = 'PRIVATE'
        self.assertNotIn('PRIVATE', str(module.functional_body_error(json.dumps(row))))
        row['lifecycle_before_recreation'] = ['PRIVATE']
        self.assertNotIn('PRIVATE', str(module.functional_body_error(json.dumps(row))))
        row['source_frames'] = [good] * 25
        self.assertEqual(20, len(module.functional_body_error(json.dumps(row))['source_frames']))
    def test_malformed_values_are_refused_and_private_phases_are_redacted(self):
        import json
        row=dict(test='globalSearchKeyboardCanonicalExerciseReturnAndActivityRecreation',phase='waiting for private@owner.test',category='AssertionError')
        redacted=module.functional_body_error(json.dumps(row))
        self.assertEqual('unclassified',redacted['phase'])
        self.assertNotIn('PRIVATE',str(redacted))
        self.assertNotIn('@',str(redacted))
        self.assertIsNone(module.functional_body_error('PRIVATE non-JSON log'))
        self.assertIsNone(module.functional_body_error('[]'))

    def test_malformed_or_coordinate_like_markers_are_not_retained(self):
        log='INSTRUMENTATION_STATUS: native_position_checks=45.0,6.0\nINSTRUMENTATION_STATUS: native_position_checks=11111111PRIVATE\n'
        self.assertEqual([],module.case_diagnostics({},log))

    def test_context_window_is_bounded_metadata_without_editor_or_package_payloads(self):
        import json
        window=dict(phase='context-await-ime',active_owner='APP',semantic_roots=2,ime_bottom_px=872,
            ime_visible=True,window_focused=False,decor_attached=True,activity_destroyed=False,
            insets_present=True,editor_focused=True,input_displayed=True)
        row=dict(test='copilotContextRecreationAndBothBackStepsRestoreReviewedSection',
            phase='waiting for review-context-ime-visible',category='AssertionError',context_window=window)
        self.assertEqual(window,module.functional_body_error(json.dumps(row))['context_window'])
        self.assertEqual(window,module.case_diagnostics({},'INSTRUMENTATION_STATUS: native_context_window='+json.dumps(window)+'\n')[0]['native_context_windows'][0])
        for owner in ('SYSTEM_UI','LAUNCHER','PERMISSION_CONTROLLER','ANDROID_PLATFORM'):
            classified=dict(window,active_owner=owner,keyguard_locked=True,device_locked=False,interactive=True)
            self.assertEqual(classified,module.context_window(classified))
            self.assertIsNone(module.context_window(dict(classified,interactive='PRIVATE')))
            self.assertIsNone(module.context_window(dict(classified,window_title='PRIVATE')))
        for changes in ({'active_owner':'PRIVATE@owner.test'},{'phase':'PRIVATE'},{'semantic_roots':True},
                        {'ime_bottom_px':-1},{'editor_focused':'PRIVATE'},{'text':'PRIVATE'},
                        {'active_owner':['PRIVATE']},{'phase':{'PRIVATE':True}}):
            self.assertIsNone(module.context_window(dict(window,**changes)))

if __name__=='__main__':unittest.main()
