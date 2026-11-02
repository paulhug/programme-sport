#!/usr/bin/env python3
"""Real SportApplication/Activity/service proof on an explicitly disposable debug install.

The entry point avoids 'platform.py', which shadows Python's standard platform module
in exception hooks and dependencies when this directory is on sys.path.
"""
import argparse, hashlib, importlib.util, json, math, pathlib, re, subprocess
from phase_costs import collect as collect_phase_costs, collect_fine_history, collect_read_profile, collect_process_read
from platform_progress import collect as collect_platform_progress
from external_ui import ExternalUiMonitor

ROOT=pathlib.Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('durability',pathlib.Path(__file__).with_name('run.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
PACKAGE='com.programmesport.adaptive.debug'
RUNNER=PACKAGE+'.test/androidx.test.runner.AndroidJUnitRunner'

def outdoor_metrics(raw, camera=False):
    """Only bounded numeric observations from the synthetic raster fixture, no coordinates."""
    try:data=json.loads(raw)
    except (ValueError,TypeError):return None
    numbers=({'state_to_queried_marker_ms','resume_to_queried_marker_ms','frames'} if camera else
             {'first_frame_ms','first_neutral_pixels_ms','first_red_pixels_ms','blue_pixels_after_retry_ms','network_calls','complete_frames','pss_kib'})
    flags={'synthetic_only','camera_stayed_free'} if camera else {'synthetic_only'}
    if not isinstance(data,dict) or set(data)!=numbers|flags or any(data[k] is not True for k in flags):return None
    if any(type(data[k]) is not int or not 0<=data[k]<=10_000_000 for k in numbers):return None
    return data

def p6_metrics(raw):
    """Strict numeric metadata from our synthetic case; never arbitrary app text."""
    try:data=json.loads(raw)
    except (ValueError,TypeError):return None
    numbers={'activities','hypotheses','horizon_days','compute_ms','request_to_visible_ms','font_scale','screen_width_dp'}
    flags={'selection_preserved','journal_read_only','source_invalidated'}
    if not isinstance(data,dict) or set(data)!=numbers|flags:return None
    if any(type(data[k]) not in (int,float) or not math.isfinite(data[k]) or not 0<=data[k]<=3600000 for k in numbers):return None
    if any(type(data[k]) is not bool for k in flags):return None
    if (data['activities'],data['hypotheses'],data['horizon_days'])!=(36,3,2000):return None
    return data

def termination_diagnostics(log):
    """Only fixed signals and code identities; discard every exception message."""
    return dict(process_crashed=bool(re.search(r'(?i)process (?:crashed|has died)',log)),
        runner_failed='INSTRUMENTATION_FAILED' in log,
        fatal_exception='FATAL EXCEPTION:' in log,
        native_signal=sorted(set(re.findall(r'\bFatal signal (\d{1,2})\b',log))),
        exception_classes=sorted(set(re.findall(r'\b((?:java|android|androidx|com\.programmesport)\.[A-Za-z0-9_.$]*(?:Error|Exception))\b',log)))[:12],
        source_frames=[dict(method=m,file=f,line=int(n)) for m,f,n in re.findall(
            r'\bat ((?:com\.programmesport|androidx|android|java|kotlin)\.[A-Za-z0-9_.$-]+)\(([A-Za-z0-9_.]+\.(?:kt|java)):([0-9]{1,6})\)',log)[:30]])

def thread_samples(raw):
    try:data=json.loads(raw)
    except (ValueError,TypeError):return None
    if not isinstance(data,dict) or not isinstance(data.get('samples'),list):return None
    result=[]
    for sample in data.get('samples',[])[:3]:
        if not isinstance(sample,dict):continue
        test=sample.get('test');phase=sample.get('last_phase');elapsed=sample.get('elapsed_ms')
        if not isinstance(test,str) or not re.fullmatch(r'[A-Za-z0-9_]{1,150}',test):continue
        if phase is not None and (not isinstance(phase,str) or not re.fullmatch(r'[A-Z_]{1,80}',phase)):continue
        if type(elapsed) is not int or not 0<=elapsed<=3600000:continue
        threads=[]
        if not isinstance(sample.get('threads'),list):continue
        for thread in sample['threads'][:4]:
            if not isinstance(thread,dict) or not isinstance(thread.get('frames'),list):continue
            if thread.get('role') not in {'MAIN','TEST_RUNNER'} or thread.get('state') not in {'NEW','RUNNABLE','BLOCKED','WAITING','TIMED_WAITING','TERMINATED'}:continue
            frames=[]
            for frame in thread.get('frames',[])[:40]:
                if not isinstance(frame,dict):continue
                method=frame.get('method');line=frame.get('line')
                if isinstance(method,str) and re.fullmatch(r'[A-Za-z0-9_.$]{1,300}',method) and type(line) is int and -2<=line<=100000:
                    frames.append(dict(method=method,line=line))
            threads.append(dict(role=thread['role'],state=thread['state'],frames=frames))
        result.append(dict(test=test,last_phase=phase,elapsed_ms=elapsed,threads=threads))
    return dict(samples=result) if result else None

def safe_source_frames(frames):
    if not isinstance(frames,list):return []
    safe=[]
    for frame in frames[:20]:
        if not isinstance(frame,dict):continue
        method,file,line=frame.get('method'),frame.get('file'),frame.get('line')
        if (isinstance(method,str) and re.fullmatch(r'(?:com\.programmesport|androidx|android\.app|android\.view|org\.junit)\.[A-Za-z0-9_.$]+',method)
                and isinstance(file,str) and re.fullmatch(r'[A-Za-z0-9_]+\.(?:kt|java)',file)
                and type(line) is int and 0<line<=100000):
            safe.append(dict(method=method,file=file,line=line))
    return safe


def copilot_geometry(raw):
    """Only bounded layout numbers and a fixed phase; never text from the conversation."""
    if isinstance(raw,str):
        try:raw=json.loads(raw)
        except (ValueError,TypeError):return None
    numbers={'orientation','font_scale','decor_height_px','display_height_px','visible_bottom_px','decor_top_on_screen_px',
             'ime_bottom_px','soft_input_mode','root_top_px','thread_height_dp','input_bottom_px','send_bottom_px'}
    booleans={'ime_visible','input_displayed','send_displayed'}
    if not isinstance(raw,dict) or set(raw)!=numbers|booleans|{'phase'}:return None
    if raw['phase'] not in {'copilot-ime-long','copilot-ime-font-200','copilot-ime-landscape-200','copilot-ime-recreated','copilot-ime-portrait'}:return None
    if any(type(raw[k]) is not bool for k in booleans):return None
    if any(type(raw[k]) not in (int,float) or not math.isfinite(raw[k]) or abs(raw[k])>100000 for k in numbers):return None
    return raw


def context_window(raw):
    """Fixed focus/IME states only; never package names, editor text or window titles."""
    if isinstance(raw,str):
        try:raw=json.loads(raw)
        except (ValueError,TypeError):return None
    booleans={'ime_visible','window_focused','decor_attached','activity_destroyed','insets_present','editor_focused','input_displayed'}
    extra={'keyguard_locked','device_locked','interactive'}
    if not isinstance(raw,dict) or set(raw) not in (booleans|{'phase','active_owner','semantic_roots','ime_bottom_px'},booleans|extra|{'phase','active_owner','semantic_roots','ime_bottom_px'}):return None
    if not isinstance(raw['phase'],str) or raw['phase'] not in {'context-before-ime','context-await-ime','context-after-ime-back','context-before-review-back','critical-before-send'}:return None
    if not isinstance(raw['active_owner'],str) or raw['active_owner'] not in {'APP','IME','OTHER','NONE','SYSTEM_UI','LAUNCHER','PERMISSION_CONTROLLER','ANDROID_PLATFORM'}:return None
    if any(type(raw[key]) is not bool for key in booleans):return None
    if any(type(raw[key]) is not bool for key in extra if key in raw):return None
    if type(raw['semantic_roots']) is not int or not 0<=raw['semantic_roots']<=32:return None
    if type(raw['ime_bottom_px']) is not int or not 0<=raw['ime_bottom_px']<=16384:return None
    return raw


def case_diagnostics(result, log):
    """Only technical identities/locations; never exception messages or archive values."""
    rows=[]
    for test in result.get('tests',[]):
        row={key:test.get(key) for key in ('class','test','status','failure_category','last_phase','duration_ms')}
        rows.append(row)
    failed=any(row['status'] not in ('passed',) for row in rows)
    if failed:
        # Kotlin source locations of disposable platform tests only; no arbitrary stack/payload output.
        pattern=r'\bat (com\.programmesport\.adaptive\.Native(?:PlatformDurability|FunctionalConvergence|OutsideApp|OutdoorReliability)Test(?:\$[A-Za-z0-9_$]+)?\.[A-Za-z0-9_$]+)\((Native(?:PlatformDurability|FunctionalConvergence|OutsideApp|OutdoorReliability)Test\.kt):([0-9]+)\)'
        locations=[]
        for method,file,line in re.findall(pattern,log):
            frame=dict(method=method,file=file,line=int(line))
            if frame not in locations:locations.append(frame)
        rows.append(dict(failed_test_source_locations=locations[:20]))
        outer=[]
        for encoded in re.findall(r'^INSTRUMENTATION_STATUS: native_failure_frames=(\[[^\r\n]*\])\r?$',log,re.MULTILINE):
            try:outer.extend(safe_source_frames(json.loads(encoded)))
            except (ValueError,TypeError):pass
        if outer:rows.append(dict(native_failure_frames=outer[:20]))
        hints=[name for name,pattern in (
            ('SCROLL_ANCESTOR_MISSING', r'(?:None of the parents|no parent|no scrollable ancestor).*?(?:scroll|ScrollBy)'),
            ('MULTIPLE_SEMANTICS_NODES', r'Expected exactly.*?1.*?node.*?found.*?[2-9]'),
            ('SCREENSHOT_UNAVAILABLE', r'NATIVE_SCREENSHOT_UNAVAILABLE'),
        ) if re.search(pattern,log,re.IGNORECASE)]
        if hints: rows.append(dict(failure_hints=hints))
    flags=re.findall(r'^INSTRUMENTATION_STATUS: native_position_checks=([01]{8})\r?$',log,re.MULTILINE)
    if flags:
        names=('camera_matches','projection_matches','marker_matches','style_present','source_present','layer_present','source_matches','controller_matches')
        rows.append(dict(native_position_checks=[dict(zip(names,(bit=='1' for bit in value))) for value in dict.fromkeys(flags)]))
    precision=re.findall(r'^INSTRUMENTATION_STATUS: native_marker_precision=([01]{3})\r?$',log,re.MULTILINE)
    if precision:
        names=('rendered_hit','exact_1e7_degree_match','within_25cm')
        rows.append(dict(native_marker_precision=[dict(zip(names,(bit=='1' for bit in value))) for value in dict.fromkeys(precision)]))
    viewport=re.findall(r'^INSTRUMENTATION_STATUS: native_weekly_viewport=([01]{3})\r?$',log,re.MULTILINE)
    if viewport:
        names=('ime_visible','send_displayed','input_displayed')
        rows.append(dict(native_weekly_viewport=[dict(zip(names,(bit=='1' for bit in value))) for value in dict.fromkeys(viewport)]))
    copilot=re.findall(r'^INSTRUMENTATION_STATUS: native_copilot_ime=([01]{8})\r?$',log,re.MULTILINE)
    if copilot:
        names=('long_reply_ime','font_200_ime','landscape_200_ime','recreation_ime','back_keeps_thread','draft_preserved','reply_preserved','android_accessibility')
        rows.append(dict(native_copilot_ime=[dict(zip(names,(bit=='1' for bit in value))) for value in dict.fromkeys(copilot)]))
    geometries=[copilot_geometry(value) for value in re.findall(r'^INSTRUMENTATION_STATUS: native_copilot_geometry=(\{[^\r\n]+\})\r?$',log,re.MULTILINE)]
    geometries=[value for value in geometries if value is not None]
    if geometries:rows.append(dict(native_copilot_geometry=geometries))
    windows=[context_window(value) for value in re.findall(r'^INSTRUMENTATION_STATUS: native_context_window=(\{[^\r\n]+\})\r?$',log,re.MULTILINE)]
    windows=[value for value in windows if value is not None]
    if windows:rows.append(dict(native_context_windows=windows[-20:]))
    return rows


def functional_body_error(raw):
    """The existing watcher writes fixed test/tag identities; never emit arbitrary payloads."""
    try:data=json.loads(raw)
    except (ValueError,TypeError):return None
    if not isinstance(data,dict):return None
    if data.get('test') not in {'originReturnAfterLongConversationSurvivesShortLandscapeFontAndRealIme', 'healthOnlyTimelineKeepsItsOriginFreshAndDropsItWhenConsentIsRevoked', 'healthSourceReturnSurvivesARealConversationAndItsEvidenceDialog', 'journalCorrectionAfterSixMonthsRecreatesWithoutAFalseCompletedActivity', 'programCatalogDisclosureCreatesOnlyTheChosenGoalAndOpensItsExactProtocol', 'studioModelCorrectionRecreationAndPerformedWorkRemainCanonical', 'aquaticPreparationManualPoolReportAndRecreationKeepHumanEvidenceSeparate', 'sessionNavigationNotificationActivityRecreationAndActualFinish',
            'globalSearchKeyboardCanonicalExerciseReturnAndActivityRecreation', 'widgetHostAndChapterImageUseRealAndroidAndReturnWithoutSharingPrivateData',
            'weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity', 'copilotImeRotationRecreationAndDecisionKeepControlsAndJournalCanonical', 'copilotContextRecreationAndBothBackStepsRestoreReviewedSection', 'recordsOpenTheirCanonicalSourceAndBodyPeriodSurvivesShareAndThreadReturn', 'assembledExperienceCapturesForClaude', 'assembledExperienceCriticalCorrectionsForClaude'}:return None
    if not isinstance(data.get('phase'),str):return None
    valid_phase = re.fullmatch(r'(?:not started|(?:waiting for|ready) [a-z0-9_-]{1,80}|waiting for record-dist-RUN|weekly_review_ready|weekly_keyboard_hidden|recreating_session_first|recreating_session_with_result|recreating_search|search_recreated_assertions|search_opening_exercise|search_returning_from_exercise|native_widget_(?:journal|views|chooser|cleanup))',data['phase'])
    if not isinstance(data.get('category'),str) or not re.fullmatch(r'[A-Za-z][A-Za-z0-9_$]{0,99}',data['category']):return None
    result = {key:data[key] for key in ('test','phase','category')}
    if not valid_phase:result['phase']='unclassified'
    geometry=copilot_geometry(data.get('copilot_geometry'))
    if geometry is not None:result['copilot_geometry']=geometry
    window=context_window(data.get('context_window'))
    if window is not None:result['context_window']=window
    if type(data.get('scenario_intent_matches')) is bool:
        result['scenario_intent_matches'] = data['scenario_intent_matches']
    if isinstance(data.get('lifecycle_before_recreation'), str) and data['lifecycle_before_recreation'] in {'DESTROYED', 'INITIALIZED', 'CREATED', 'STARTED', 'RESUMED'}:
        result['lifecycle_before_recreation'] = data['lifecycle_before_recreation']
    frames=safe_source_frames(data.get('source_frames'))
    if frames:result['source_frames']=frames
    return result


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--serial',required=True);p.add_argument('--adb',default='adb');p.add_argument('--server-port',type=int,default=5037)
    p.add_argument('--disposable-install',required=True,action='store_true',help='Accepts only a fresh debug install or an existing native fixture; never clears user data')
    p.add_argument('--apk',type=pathlib.Path,default=ROOT/'app-ui/build/outputs/apk/debug/app-ui-debug.apk')
    p.add_argument('--test-apk',type=pathlib.Path,default=ROOT/'app-ui/build/outputs/apk/androidTest/debug/app-ui-debug-androidTest.apk')
    p.add_argument('--output',required=True,type=pathlib.Path);p.add_argument('--timeout',type=int,default=3600)
    p.add_argument('--force-stop',action='store_true')
    p.add_argument('--retain-health-fixture',action='store_true')
    p.add_argument('--headless-backend', action='store_true', help='Only the exact disposable backup method; records system UI errors without claiming UI qualification')
    p.add_argument('--classes',default='com.programmesport.adaptive.NativePlatformDurabilityTest',help='Targeted platform suite or #method')
    a=p.parse_args();a.output.mkdir(parents=True,exist_ok=True)
    if any(not re.fullmatch(r'com\.programmesport\.adaptive\.(?:NativePlatformDurabilityTest|NativeFunctionalConvergenceTest|NativeOutsideAppTest|NativeOutdoorReliabilityTest|NativeAmbitionBackupRoundTripDeviceTest)(#\w+)?',x) for x in a.classes.split(',')):
        raise ValueError('Only the disposable platform suite may run')
    if a.headless_backend and a.classes != 'com.programmesport.adaptive.NativeAmbitionBackupRoundTripDeviceTest#encryptedOver50MiBRetainsDurablePathAndRejectsBrokenArchivesWithoutPartialWrites':
        raise ValueError('Headless mode requires the exact disposable backup method')
    adb=[a.adb,'-P',str(a.server_port),'-s',a.serial]
    def call(*args,check=True,timeout=90):
        r=subprocess.run(adb+list(args),capture_output=True,text=True,timeout=timeout)
        if check and r.returncode:raise RuntimeError('adb platform-harness operation failed')
        return r.stdout
    existing=call('shell','pm','list','packages',PACKAGE)
    if 'package:'+PACKAGE+'\n' in existing:
        marker=call('shell','run-as',PACKAGE,'cat','no_backup/native-durability-disposable',check=False).strip()
        if marker!='fixture-only':raise RuntimeError('Existing application refused: native fixture marker absent')
    environment={k:call('shell','getprop',v).strip() for k,v in (
        ('api','ro.build.version.sdk'),('abi','ro.product.cpu.abi'),('model','ro.product.model'),('hardware','ro.hardware'),('emulator','ro.kernel.qemu'))}
    if a.headless_backend and (environment['emulator'] != '1' or environment['hardware'] not in {'ranchu', 'goldfish'}):
        raise ValueError('Headless backend profile requires the owned emulator')
    environment['qualification_scope'] = 'HEADLESS_BACKEND_ONLY_UI_NOT_QUALIFIED' if a.headless_backend else 'Android instrumentation'
    environment['Galaxy_physique']='NON TESTÉ' if environment['emulator']=='1' else 'explicit device; see hardware'
    environment['animation_scales']={key:call('shell','settings','get','global',key).strip()
        for key in ('animator_duration_scale','window_animation_scale','transition_animation_scale')}
    environment['notification_permission']='POST_NOTIFICATIONS granted only to disposable debug fixture'
    environment['bluetooth_setting']=call('shell','settings','get','global','bluetooth_on').strip()
    (a.output/'environment.json').write_text(json.dumps(environment,indent=2)+'\n')
    if 'package:'+PACKAGE+'\n' not in existing or module.installed_apk_hash(call,PACKAGE)!=hashlib.sha256(a.apk.read_bytes()).hexdigest():
        call('install','-r',str(a.apk),timeout=600)
    test_package=PACKAGE+'.test'
    test_installed=call('shell','pm','list','packages',test_package)
    if 'package:'+test_package+'\n' not in test_installed or module.installed_apk_hash(call,test_package)!=hashlib.sha256(a.test_apk.read_bytes()).hexdigest():
        call('install','-r',str(a.test_apk),timeout=300)
    if module.installed_apk_hash(call,PACKAGE)!=hashlib.sha256(a.apk.read_bytes()).hexdigest() or module.installed_apk_hash(call,PACKAGE+'.test')!=hashlib.sha256(a.test_apk.read_bytes()).hexdigest():
        raise RuntimeError('Installed platform APK differs from the supplied bench APK')
    # Instrumentation uses a new PID, but old task/windows and services can remain.
    # Only after refusing user data and checking both APKs, close this owned fixture;
    # retain its database/Keystore for the durability scenarios (no pm clear).
    call('shell','am','force-stop',PACKAGE)
    environment['fixture_process_reset_before_instrumentation']=True
    (a.output/'environment.json').write_text(json.dumps(environment,indent=2)+'\n')
    # MainActivity requests this permission for an active session. This suite tests service
    # durability, not that interactive permission flow; never grants Health/location access.
    call('shell','pm','grant',PACKAGE,'android.permission.POST_NOTIFICATIONS')
    if a.classes.endswith(('#assembledExperienceCriticalCorrectionsForClaude','#timelineP6ComparesThreeHypothesesAndInvalidatesWithoutWriting')):
        # Owned disposable emulator only: exactly 360 x 800 dp for the final accessibility receipt.
        call('shell','wm','size','1080x2400')
        call('shell','wm','density','480')
    extra=['-e','nativePlatformFixture','true']
    if a.retain_health_fixture:
        if a.classes!='com.programmesport.adaptive.NativePlatformDurabilityTest#nativeCipherMillionFinePointsRevisitAndReopenExactly':
            raise ValueError('Retained health fixture requires its exact disposable writer')
        extra+=['-e','nativeHealthRetainFixture','true']
    call('shell','run-as',PACKAGE,'rm','-f','files/native-platform-results.json','files/native-platform-progress.json')
    call('shell','run-as',PACKAGE,'rm','-f','files/native-health-phases.json','files/native-health-fine-metrics.json','files/native-health-read-profile.json','files/native-health-process-read.json')
    call('shell','run-as',PACKAGE,'rm','-f','files/native-functional-body-error.json','files/native-p6-metrics.json')
    if 'NativeOutdoorReliabilityTest' in a.classes:
        call('shell','run-as',PACKAGE,'rm','-f','files/native-outdoor-reliability-metrics.json','files/native-outdoor-camera-metrics.json')
    call('shell','run-as',PACKAGE,'rm','-f','files/native-platform-thread-samples.json')
    command=['shell','am','instrument','-w','-r','-e','listener','com.programmesport.adaptive.NativePlatformEvidence','-e','class',a.classes,*extra,RUNNER]
    external_ui=ExternalUiMonitor(call,environment,PACKAGE)
    external_ui.start()
    log=''
    try:
        log=module.instrument(call,a.output,PACKAGE,command,a.timeout)
    finally:
        external_ui.stop()
        environment['external_ui']=external_ui.metadata
        (a.output/'environment.json').write_text(json.dumps(environment,indent=2)+'\n')
        # A timeout still contains useful source locations from earlier failed cases.
        # Preserve only validated technical identities, never the raw exception payload.
        partial = a.output/'instrumentation.txt'
        if log:partial.write_text(log)
        if partial.is_file():
            (a.output/'case-diagnostics.json').write_text(json.dumps(
                case_diagnostics({'tests': [{'status': 'failed'}]}, partial.read_text()), indent=2)+'\n')
        collect_platform_progress(call,a.output,a.classes.split(','))
        diagnostic_log=partial.read_text() if partial.is_file() else log
        progress=a.output/'progress.json'
        if progress.is_file():
            pid=json.loads(progress.read_text()).get('process_pid')
            if type(pid) is int and pid>0:
                diagnostic_log+='\n'+call('logcat','-d','-b','crash','--pid',str(pid),check=False,timeout=15)
        termination=termination_diagnostics(diagnostic_log)
        (a.output/'termination.json').write_text(json.dumps(termination,indent=2)+'\n')
        if 'outdoor' in str(a.output).lower():print('NATIVE_OUTDOOR_TERMINATION '+json.dumps(termination),flush=True)
        samples=thread_samples(call('shell','run-as',PACKAGE,'cat','files/native-platform-thread-samples.json',check=False))
        if samples is not None:
            (a.output/'thread-samples.json').write_text(json.dumps(samples,indent=2)+'\n')
            if 'outdoor' in str(a.output).lower():print('NATIVE_OUTDOOR_THREADS '+json.dumps(samples),flush=True)
        if 'outdoor' in str(a.output).lower() and (a.output/'progress.json').is_file():
            print('NATIVE_OUTDOOR_PROGRESS '+(a.output/'progress.json').read_text().replace('\n',''),flush=True)
        collect_phase_costs(call,a.output)
        collect_fine_history(call,a.output)
        collect_read_profile(call,a.output)
        collect_process_read(call,a.output)
        if 'NativeOutdoorReliabilityTest' in a.classes:
            camera=a.classes.endswith('#aFreeNativeCameraKeepsItsTargetWhileTheActualRenderedMarkerUpdates')
            path='files/native-outdoor-camera-metrics.json' if camera else 'files/native-outdoor-reliability-metrics.json'
            metrics=outdoor_metrics(call('shell','run-as',PACKAGE,'cat',path,check=False),camera=camera)
            if metrics is not None:
                metrics['source_sha']=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip()
                (a.output/'outdoor-metrics.json').write_text(json.dumps(metrics,indent=2)+'\n')
                print('NATIVE_OUTDOOR_METRICS '+json.dumps(metrics),flush=True)
        if set(a.classes.split(',')) & {'com.programmesport.adaptive.NativeFunctionalConvergenceTest#assembledExperienceCapturesForClaude', 'com.programmesport.adaptive.NativeFunctionalConvergenceTest#assembledExperienceCriticalCorrectionsForClaude'}:
            raw=call('shell','run-as',PACKAGE,'cat','files/experience-captures/index.json',check=False)
            if raw.strip().startswith('{'):
                captures=json.loads(raw)
                destination=a.output/'captures';destination.mkdir(exist_ok=True)
                captures['source_sha']=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip()
                captures['application_apk_sha256']=hashlib.sha256(a.apk.read_bytes()).hexdigest()
                captures['png_sha256']={}
                for name in captures['views']:
                    if not re.fullmatch(r'[0-9]{2}-[a-z0-9_-]{1,70}',name):
                        raise ValueError('Unexpected capture identity')
                    png=subprocess.check_output(adb+['exec-out','run-as',PACKAGE,'cat',f'files/experience-captures/{name}.png'],timeout=30)
                    if len(png)>4*1024*1024 or not png.startswith(b'\x89PNG\r\n\x1a\n'):
                        raise ValueError('Invalid or oversized capture')
                    (destination/(name+'.png')).write_bytes(png)
                    captures['png_sha256'][name]=hashlib.sha256(png).hexdigest()
                (destination/'index.json').write_text(json.dumps(captures,ensure_ascii=False,indent=2)+'\n')
        if a.classes.endswith('#timelineP6ComparesThreeHypothesesAndInvalidatesWithoutWriting'):
            metrics=p6_metrics(call('shell','run-as',PACKAGE,'cat','files/native-p6-metrics.json',check=False))
            if metrics is not None:
                metrics['source_sha']=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip()
                (a.output/'p6-metrics.json').write_text(json.dumps(metrics,indent=2)+'\n')
        if 'NativeFunctionalConvergenceTest' in a.classes:
            body=functional_body_error(call('shell','run-as',PACKAGE,'cat','files/native-functional-body-error.json',check=False))
            if body is not None:
                (a.output/'functional-body-error.json').write_text(json.dumps(body,ensure_ascii=False,indent=2)+'\n')
                print('NATIVE_FUNCTIONAL_BODY '+json.dumps(body,ensure_ascii=False),flush=True)
    (a.output/'instrumentation.txt').write_text(log)
    result=json.loads(call('shell','run-as',PACKAGE,'cat','files/native-platform-results.json'))
    result['qualification_scope'] = environment['qualification_scope']
    result.update({'application_apk_sha256':hashlib.sha256(a.apk.read_bytes()).hexdigest(),'test_apk_sha256':hashlib.sha256(a.test_apk.read_bytes()).hexdigest()})
    (a.output/'results.json').write_text(json.dumps(result,indent=2)+'\n')
    print('NATIVE_PLATFORM_CASES '+json.dumps(case_diagnostics(result,log),ensure_ascii=False),flush=True)
    print('NATIVE_EXTERNAL_UI '+json.dumps(external_ui.metadata),flush=True)
    if external_ui.metadata['target_error_seen'] or (external_ui.metadata['other_error_seen'] and not a.headless_backend):
        raise RuntimeError('An unhandled application error dialog invalidates the native receipt')
    module.classify(result)
    if 'NativeOutdoorReliabilityTest' in a.classes and not (a.output/'outdoor-metrics.json').is_file():
        raise ValueError('Synthetic Outdoor metrics missing or invalid')
    module.validate_selection(result,a.classes.split(','))
    if a.force_stop:
        module.force_stop(adb,call,a.output,a.timeout,package=PACKAGE,runner=RUNNER,
            checkpoint_class='com.programmesport.adaptive.NativePlatformProcessCheckpointTest',
            ready='files/native-platform-checkpoint-ready.json',result_file='files/native-platform-results.json',extra=extra)
    print('VALIDÉ INSTRUMENTATION — real SportApplication, Activity, Keystore and service')

if __name__=='__main__':main()
