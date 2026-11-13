#!/usr/bin/env python3
"""Closed, four distinct API35 surface-cycle trials. No calibration replay or bisection."""
import hashlib,json,os,re,subprocess,time,sys
from pathlib import Path
import native_ready_recovery_ci as engine
import native_compose_api35_ci as api35
import native_compose_ready_ci as api34
import prepare_native_ready_recovery as recovery_disk
BASELINE=engine.BASELINE
FINAL=engine.FINAL
APP=engine.APP
TEST=engine.TEST
REF='refs/heads/diagnostic/native-map-surface-cycle-v1-20261105'
CLASS='com.programmesport.adaptive.NativeMapSurfaceCycleHarnessTest'
METHODS=('sameProductionViewCyclesBeforeReadyWithZeroDelay','sameProductionViewCyclesBeforeReadyWithTwentyFiveMillisecondDelay')
DELAYS=(0,25)
OVERLAY='tools/native-durability/fixtures/native-surface-cycle-harness-1e7.patch'
PATCH_HASH='5ec0ee016443608f4689efba8ed6a6ad614e285c9225d1c1040567473338af8c'
CALIBRATION_SOURCE='188e54a134feae600f8f62a5d4db307dad67e633'
CALIBRATION_RUN=41964683975
SUMMARY='tools/native-durability/fixtures/surface-cycle-api35-required-summary.json'
PROVENANCE='tools/native-durability/fixtures/surface-cycle-api35-required-provenance.json'
run=engine.run


def verify_prerequisite(root):
    # Both mandatory files intentionally ABSENT until root authenticates the original closed run.
    prior=api35.prerequisite(root)
    raw=api35.read_tracked(root,SUMMARY)
    data=json.loads(raw)
    if not isinstance(data,dict) or data.get('source')!=CALIBRATION_SOURCE or data.get('oracle')!='COMPOSE' or data.get('status')!='NON_REPRODUCTION_NO_CULPRIT' or data.get('smokePatchSha256')!=api34.COMPOSE_HASH or data.get('prerequisite')!=prior:
        raise ValueError('ACTUAL_FOUR_PASS_API35_CALIBRATION_REQUIRED')
    rows=data.get('rows');seen=set()
    if not isinstance(rows,list) or len(rows)!=4:raise ValueError('FOUR_API35_ROWS_REQUIRED')
    for row in rows:
        if not isinstance(row,dict):raise ValueError('ROW_REQUIRED')
        key=(row.get('source'),row.get('repeat'))
        if key[0] not in (BASELINE,FINAL) or type(key[1]) is not int or key[1] not in (0,1) or key in seen:raise ValueError('EXACT_ENDPOINTS_AND_REPEATS_REQUIRED')
        seen.add(key)
        r=row.get('receipt')
        if row.get('api')!=35 or type(row.get('api')) is not int or row.get('abi')!='x86_64' or row.get('freshAvd') is not True or row.get('oracle')!='COMPOSE' or row.get('verdict')!='PASS' or row.get('smokePatchSha256')!=api34.COMPOSE_HASH or type(row.get('instrumentationExit')) is not int or row['instrumentationExit']!=0 or not isinstance(r,dict):raise ValueError('REAL_FRESH_COMPOSE35_PASS_REQUIRED')
        t=r.get('callbackElapsedNs')
        if r.get('completedWithinWait') is not True or r.get('stageAtDeadline')!='MAP_READY_CALLBACK' or type(t) is not int or not 0<=t<5_000_000_000 or r.get('failureClass') is not None or r.get('productionCallbackSeparatelyObserved') is not False or type(r.get('testPid')) is not int or r['testPid']<=0 or type(r.get('mainPid')) is not int or r['mainPid']!=r['testPid']:raise ValueError('STRICT_API35_CALLBACK_REQUIRED')
    rawp=api35.read_tracked(root,PROVENANCE);p=json.loads(rawp)
    expected=dict(repository='paulhug/programme-sport',headSha=CALIBRATION_SOURCE,headBranch='diagnostic/native-compose-ready-api35-v1-20261105',event='push',path='.github/workflows/native-compose-ready-api35-v1-diagnostic.yml',status='completed',conclusion='success',runId=CALIBRATION_RUN)
    if not isinstance(p,dict) or any(p.get(k)!=v for k,v in expected.items()) or any(type(p.get(k)) is not int or p[k]<=0 for k in ('runId','runAttempt','artifactId')) or p.get('htmlUrl')!=f'https://github.com/paulhug/programme-sport/actions/runs/{CALIBRATION_RUN}' or not isinstance(p.get('artifactSha256'),str) or not re.fullmatch('[0-9a-f]{64}',p['artifactSha256']) or p.get('summarySha256')!=hashlib.sha256(raw).hexdigest():raise ValueError('AUTHENTICATED_API35_PROVENANCE_REQUIRED')
    return dict(calibrationRun=CALIBRATION_RUN,source=CALIBRATION_SOURCE,summarySha256=hashlib.sha256(raw).hexdigest(),provenanceSha256=hashlib.sha256(rawp).hexdigest(),artifactSha256=p['artifactSha256'],api34Links=prior,independentAuthenticationClaim=False)


def classify(text, logcat='', *, expected_delay):
    """One raw custom JSON; no success from logcat, payload text, missing/retired setup."""
    if any(line.startswith(('INSTRUMENTATION_STATUS: nativeMapReadySmokeReceipt=','INSTRUMENTATION_STATUS: nativeComposeMapReadySmokeReceipt=')) for line in text.splitlines()):return 'INFRA',None
    prefix='INSTRUMENTATION_STATUS: nativeMapSurfaceCycleReceipt='
    lines=[line[len(prefix):] for line in text.splitlines() if line.startswith(prefix)]
    if len(lines)!=1 or len(lines[0])>65536:return 'INFRA',None
    mirrors=re.findall(r'(?<![A-Z_])MAP_SURFACE_CYCLE (\{[^\r\n]*\})',text)
    logged=re.findall(r'^\S+\s+\S+\s+(\d+)\s+\d+\s+[VDIWEF]\s+System\.out\s*:\s*MAP_SURFACE_CYCLE (\{[^\r\n]*\})$',logcat,re.M)
    if len(mirrors)>1 or len(logged)>1 or any(x!=lines[0] for x in mirrors) or any(x!=lines[0] for _,x in logged):return 'INFRA',None
    def unique(pairs):
        value={}
        for k,v in pairs:
            if k in value:raise ValueError('DUPLICATE_KEY')
            value[k]=v
        return value
    try:
        d=json.loads(lines[0],object_pairs_hook=unique)
        required={'classification','delayMs','cycleCount','setup','failureClass','productionCallbackSeparatelyObserved','appCallbackObservation','appCallbackElapsedNs','harnessCallbackElapsedNs','testPid','mainPid','events','createdDelta','destroyedDelta','qemuPropertyVerified','api','hardware','abi'}
        if not isinstance(d,dict) or not required.issubset(d):return 'INFRA',None
        if (type(d['testPid']) is not int or d['testPid']<=0 or type(d['mainPid']) is not int or d['mainPid']!=d['testPid'] or any(int(pid)!=d['testPid'] for pid,_ in logged) or
            type(d['delayMs']) is not int or d['delayMs']!=expected_delay or expected_delay not in DELAYS or
            d['productionCallbackSeparatelyObserved'] is not False or d['appCallbackObservation']!='UNKNOWN' or d['appCallbackElapsedNs'] is not None or
            d['qemuPropertyVerified'] is not True or type(d['api']) is not int or d['api']!=35 or d['hardware'] not in ('ranchu','goldfish') or not isinstance(d['abi'],list) or 'x86_64' not in d['abi'] or not all(isinstance(a,str) for a in d['abi'])):return 'INFRA',d
        if (d['setup'] is not None and (not isinstance(d['setup'],str) or not d['setup'])) or (d['failureClass'] is not None and (not isinstance(d['failureClass'],str) or not d['failureClass'])):return 'INFRA',d
        elapsed=d['harnessCallbackElapsedNs']
        if elapsed is not None and (type(elapsed) is not int or elapsed<0):return 'INFRA',d
        if type(d['cycleCount']) is not int or not 0<=d['cycleCount']<=2 or type(d['createdDelta']) is not int or type(d['destroyedDelta']) is not int:return 'INFRA',d
        events=d['events']
        if not isinstance(events,list) or len(events)>16:return 'INFRA',d
        for event in events:
            if (not isinstance(event,dict) or not {'stage','elapsedNs','view','parent','attached','shown','width','height','hardware','textureAvailable','lifecycle'}.issubset(event) or
                type(event['elapsedNs']) is not int or event['elapsedNs']<0 or type(event['view']) is not int or not isinstance(event['stage'],str) or
                (event['parent'] is not None and type(event['parent']) is not int) or type(event['attached']) is not bool or type(event['shown']) is not bool or type(event['width']) is not int or type(event['height']) is not int or type(event['hardware']) is not bool or (event['textureAvailable'] is not None and type(event['textureAvailable']) is not bool) or not isinstance(event['lifecycle'],str)):return 'INFRA',d
        if any(a['elapsedNs']>b['elapsedNs'] for a,b in zip(events,events[1:])):return 'INFRA',d
        ok=len(re.findall(r'^OK \(1 test\)\s*$',text,re.M))
        failed=bool(re.search(r'^FAILURES!!!\s*$|^INSTRUMENTATION_STATUS_CODE: -2\s*$',text,re.M))
        crashed=bool(re.search(r'^(?:INSTRUMENTATION_FAILED:|INSTRUMENTATION_ABORTED:|INSTRUMENTATION_RESULT: shortMsg=|INSTRUMENTATION_STATUS_CODE: -1\s*$)',text,re.M))
        if crashed or ok>1 or (ok and failed):return 'INFRA',d
        kind=d['classification']
        if kind=='INFRA' or d['failureClass'] is not None:return 'INFRA',d
        if kind=='INCONCLUSIVE':
            if failed:return 'INFRA',d
            # Even OK1 (runner assumption semantics) can NEVER turn this into a pass.
            if d['setup'] not in ('READY_BEFORE_REQUIRED_CYCLE','READY_DURING_REQUIRED_CYCLE','HARNESS_READY_BEFORE_REQUIRED_CYCLES','PARENT_ABSENT','SECOND_CYCLE_OUTSIDE_0_TO_50_MS_OR_PARENT_CHANGED','VIEW_NOT_ATTACHED','TEXTURE_HARDWARE_SETUP_ABSENT'):return 'INFRA',d
            return 'INCONCLUSIVE',d
        if d['setup'] is not None or d['cycleCount']!=2 or d['createdDelta']!=1 or d['destroyedDelta']!=0:return 'INFRA',d
        wanted=['FIRST_BEFORE_DETACH','FIRST_DETACHED','FIRST_REATTACHED','SECOND_BEFORE_DETACH','SECOND_DETACHED','SECOND_REATTACHED']
        cycle=[e for e in events if e['stage'] in wanted]
        if [e['stage'] for e in cycle]!=wanted:return 'INFRA',d
        if len({e['view'] for e in events})!=1 or not 0<=cycle[3]['elapsedNs']-cycle[0]['elapsedNs']<=50_000_000:return 'INFRA',d
        parent=cycle[0]['parent']
        if parent is None or any(e['parent']!=parent or not e['attached'] for e in (cycle[0],cycle[2],cycle[3],cycle[5])) or any(e['parent'] is not None or e['attached'] for e in (cycle[1],cycle[4])):return 'INFRA',d
        for e in (cycle[0],cycle[2],cycle[3],cycle[5]):
            if not(e['shown'] and e['hardware'] and e['width']>0 and e['height']>0 and e['lifecycle']=='RESUMED'):return 'INFRA',d
        callbacks=[e for e in events if e['stage']=='HARNESS_MAP_READY_CALLBACK']
        if kind=='NON_REPRODUCTION':
            if ok!=1 or failed or len(callbacks)!=1 or type(elapsed) is not int or not 0<=elapsed<5_000_000_000:return 'INFRA',d
            c=callbacks[0]
            if not(c['elapsedNs']>=cycle[-1]['elapsedNs'] and c['elapsedNs']<5_000_000_000 and c['parent']==parent and c['attached'] and c['shown'] and c['width']>0 and c['height']>0 and c['lifecycle']=='RESUMED'):return 'INFRA',d
            return 'NON_REPRODUCTION',d
        if kind=='CANDIDATE_RED_REQUIRES_REVIEW' and failed and not ok and not callbacks and elapsed is None:return 'CANDIDATE_RED_REQUIRES_REVIEW',d
    except (TypeError,ValueError,KeyError):pass
    return 'INFRA',None



def require_preexisting_debug_signing():
    # No admissible pre-existing signing provision has been established for this recipe.
    # An environment flag or an unpinned receipt is not evidence. Do not inspect keys or
    # let AGP generate its default debug keystore. A reviewed source change is required
    # before any future execution can be admitted; prerequisite verification stays readable.
    raise SystemExit('NON_EXECUTABLE_EXISTING_DEBUG_SIGNING_NOT_ESTABLISHED')

def execute():
    oracle='SURFACE_CYCLE_HARNESS'
    required_ref=REF
    test_class=CLASS
    overlay_specs=[(OVERLAY, PATCH_HASH)]
    prerequisite=verify_prerequisite
    output_name='native-map-surface-cycle-ci'
    reuse_build=True
    api=35
    root = Path(__file__).resolve().parents[2]
    if os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('GITHUB_REF') != required_ref:
        raise SystemExit('EXACT_DISPOSABLE_CI_REF_REQUIRED')
    recovery_disk.require_runner() # Exact GitHub-hosted ref BEFORE any build/worktree/output.
    require_preexisting_debug_signing() # Before SDK lookup, output creation or any build delegate.
    if api == 35 and not callable(prerequisite):
        raise SystemExit('API35_API34_PREREQUISITES_REQUIRED')
    sdk = Path(os.environ['SAMSUNG_SDK_AAR'])
    if sdk.stat().st_size != 501608 or hashlib.sha256(sdk.read_bytes()).hexdigest() != 'f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654':
        raise SystemExit('OFFICIAL_SAMSUNG_REQUIRED')
    prerequisite_receipt = prerequisite(root) if prerequisite is not None else None
    for relative, expected in overlay_specs:
        if hashlib.sha256((root / relative).read_bytes()).hexdigest() != expected:
            raise SystemExit('SMOKE_PIN_MISMATCH')
    out = root / 'build/reports' / output_name
    out.mkdir(parents=True, exist_ok=False)
    android = Path(os.environ['ANDROID_HOME'])
    adb = str(android / 'platform-tools/adb')
    emulator = str(android / 'emulator/emulator')
    serial = 'emulator-5580'
    avd_home = Path(os.environ['RUNNER_TEMP']) / (output_name + '-avds')
    avd_home.mkdir(exist_ok=False)
    os.environ['ANDROID_AVD_HOME'] = str(avd_home)
    rows = []
    summary = {'status': 'INCOMPLETE', 'source': os.environ['GITHUB_SHA'], 'smokePatchSha256': overlay_specs[-1][1], 'rows': rows, 'physicalDeviceClaim': False, 'oracle': oracle, 'overlays': overlay_specs, 'prerequisite': prerequisite_receipt}
    def save():
        (out / 'summary.json').write_text(json.dumps(summary, indent=2) + '\n')
    save()
    def probe(sha):
        verdicts = []
        source_work = Path(os.environ['RUNNER_TEMP']) / (output_name + '-source-' + sha[:12])
        prepared = False
        built_apks = None
        build_directory = None
        for repeat in range(2):
            name = f'{len(rows):02d}-{sha[:8]}-{repeat}'
            directory = out / name
            directory.mkdir()
            work = source_work if reuse_build else Path(os.environ['RUNNER_TEMP']) / (output_name + '-source-' + name)
            log = directory / 'commands.log'
            row = {'source': sha, 'trialIndex': repeat, 'delayMs': DELAYS[repeat], 'method': METHODS[repeat], 'verdict': 'INFRA', 'exceptionClass': None, 'api': api, 'abi': 'x86_64', 'gpu': 'swiftshader_indirect', 'freshAvd': True, 'smokePatchSha256': overlay_specs[-1][1], 'oracle': oracle, 'overlays': overlay_specs}
            row['buildReused'] = reuse_build and prepared
            row['sourceTree'] = subprocess.check_output(['git', 'rev-parse', sha + '^{tree}'], cwd=root, text=True).strip()
            rows.append(row)
            process = None
            avd = 'native-ready-' + name
            try:
                if not (reuse_build and prepared):
                    run(['git', 'worktree', 'add', '--detach', str(work), sha], root, log)
                    run(['python3', 'tools/check_ci_supply_chain.py'], work, log)
                    run(['python3', 'tools/verify_ci_checkout.py', '--expected-sha', sha, '--output', str(directory / 'checkout.json')], work, log)
                    run(['python3', 'tools/check_repository.py', '--history', '--output', str(directory / 'history.json')], work, log, 600)
                    for relative, expected in overlay_specs:
                        patch = root / relative
                        run(['git', 'apply', '--check', str(patch)], work, log)
                        run(['git', 'apply', str(patch)], work, log)
                    run(['./gradlew', ':app-ui:assembleDebug', ':app-ui:assembleDebugAndroidTest', '-PrequireSamsungSdk=true', '--dependency-verification=strict', '--no-daemon', '--no-build-cache', '--max-workers=2', '--console=plain'], work, log, 2400)
                    prepared = True
                    build_directory = name
                row['buildReceiptDirectory'] = build_directory
                apks = [work / 'app-ui/build/outputs/apk/debug/app-ui-debug.apk', work / 'app-ui/build/outputs/apk/androidTest/debug/app-ui-debug-androidTest.apk']
                row['apks'] = [{'name': p.name, 'sha256': hashlib.sha256(p.read_bytes()).hexdigest(), 'bytes': p.stat().st_size} for p in apks]
                if built_apks is None:
                    built_apks = row['apks']
                elif reuse_build and row['apks'] != built_apks:
                    raise RuntimeError('REUSED_APK_IDENTITY_CHANGED')
                # Fresh userdata and process on a fixed, CI-local emulator serial only.
                with log.open('ab') as handle:
                    created = subprocess.run([str(android / 'cmdline-tools/latest/bin/avdmanager'), 'create', 'avd', '--name', avd, '--package', f'system-images;android-{api};google_apis;x86_64', '--force'], input=b'no\n', stdout=handle, stderr=subprocess.STDOUT, timeout=60)
                if created.returncode:
                    raise RuntimeError('AVD_CREATION_FAILED')
                disk = recovery_disk.check_space(root, avd_home)
                (directory / 'post-build-disk.json').write_text(json.dumps(disk, indent=2) + '\n')
                row['postBuildFreeSpaceReady'] = disk['ready']
                print(f"CI_DISK_PREFLIGHT trial={name} ready={disk['ready']} workspace_free={disk['observed']['workspace']['freeBytes']} avd_free={disk['observed']['avdFilesystem']['freeBytes']}", flush=True)
                if not disk['ready']:
                    raise RuntimeError('RECOVERY_POSTBUILD_DISK_INSUFFICIENT_NO_BOOT')
                kvm = recovery_disk.ensure_kvm()
                (directory / 'pre-boot-kvm.json').write_text(json.dumps(kvm, indent=2) + '\n')
                row['preBootKvmReady'] = kvm['ready']
                print(f"CI_KVM_PREFLIGHT trial={name} ready={kvm['ready']} acl_repair={kvm['repairAttempted']}", flush=True)
                if not kvm['ready']:
                    raise RuntimeError('RECOVERY_KVM_UNAVAILABLE_NO_BOOT')
                emulator_log = (directory / 'emulator.log').open('wb')
                process = subprocess.Popen([emulator, '-avd', avd, '-port', '5580', '-no-window', '-no-audio', '-no-snapshot', '-wipe-data', '-gpu', 'swiftshader_indirect', '-feature', 'Vulkan', '-accel', 'on'], stdout=emulator_log, stderr=subprocess.STDOUT)
                try:
                    deadline = time.monotonic() + 180
                    while time.monotonic() < deadline:
                        if process.poll() is not None:
                            raise RuntimeError('EMULATOR_EXITED')
                        boot = subprocess.run([adb, '-s', serial, 'shell', 'getprop', 'sys.boot_completed'], capture_output=True, timeout=10)
                        if boot.stdout.strip() == b'1':
                            break
                        time.sleep(1)
                    else:
                        raise RuntimeError('EMULATOR_BOOT_TIMEOUT')
                    for key, expected in [('ro.kernel.qemu', '1'), ('ro.build.version.sdk', str(api)), ('ro.product.cpu.abi', 'x86_64')]:
                        actual = subprocess.check_output([adb, '-s', serial, 'shell', 'getprop', key], timeout=10).decode().strip()
                        if actual != expected:
                            raise RuntimeError('DISPOSABLE_EMULATOR_PROPERTY_MISMATCH')
                    features = subprocess.check_output([adb, '-s', serial, 'shell', 'pm', 'list', 'features'], timeout=10).decode(errors='replace')
                    (directory / 'emulator-features.txt').write_text(features)
                    if 'android.hardware.vulkan.version=' not in features:
                        raise RuntimeError('EMULATOR_VULKAN_NOT_ADVERTISED')
                    for apk in apks:
                        run([adb, '-s', serial, 'install', '-t', str(apk)], work, log)
                    run([adb, '-s', serial, 'shell', 'run-as', APP, 'mkdir', '-p', 'no_backup'], work, log)
                    marker = subprocess.run([adb, '-s', serial, 'shell', 'run-as', APP, 'sh', '-c', '"printf fixture-only > no_backup/native-durability-disposable"'], capture_output=True, timeout=10)
                    if marker.returncode:
                        raise RuntimeError('DISPOSABLE_MARKER_FAILED')
                    run([adb, '-s', serial, 'logcat', '-c'], work, log)
                    capture = subprocess.run([adb, '-s', serial, 'shell', 'am', 'instrument', '-w', '-r', '-e', 'class', test_class+'#'+METHODS[repeat], '-e', 'nativeMapSurfaceCycle', 'true', '-e', 'surfaceCycleApi35Prerequisite', 'ROOT_AUTHENTICATED_FOUR_COMPOSE_PASSES', TEST], capture_output=True, timeout=45)
                    text = capture.stdout.decode(errors='replace') + capture.stderr.decode(errors='replace')
                    (directory / 'instrumentation.txt').write_text(text)
                    row['instrumentationExit'] = capture.returncode
                    with (directory / 'logcat.txt').open('wb') as handle:
                        subprocess.run([adb, '-s', serial, 'logcat', '-d', '-t', '1000', '-v', 'threadtime'], stdout=handle, stderr=subprocess.STDOUT, timeout=15)
                    logcat = (directory / 'logcat.txt').read_text(errors='replace')
                    row['verdict'], row['receipt'] = classify(text, logcat, expected_delay=DELAYS[repeat]) if capture.returncode == 0 else ('INFRA', None)
                finally:
                    if process.poll() is None:
                        process.terminate()
                        try:
                            process.wait(timeout=15)
                        except subprocess.TimeoutExpired:
                            process.kill(); process.wait(timeout=10)
                    emulator_log.close()
            except Exception as error:
                row['exceptionClass'] = type(error).__name__
                if isinstance(error, subprocess.TimeoutExpired):
                    (directory / 'timeout-partial-output.txt').write_bytes((error.stdout or b'') + (error.stderr or b''))
            finally:
                save()
                if work.exists() and (not reuse_build or row['verdict'] == 'INFRA'):
                    subprocess.run(['git', 'worktree', 'remove', '--force', str(work)], cwd=root, capture_output=True, timeout=60)
                subprocess.run([str(android / 'cmdline-tools/latest/bin/avdmanager'), 'delete', 'avd', '--name', avd], capture_output=True, timeout=30)
            verdicts.append(row['verdict'])
            if row['verdict'] == 'INFRA':
                break
        if reuse_build and source_work.exists():
            subprocess.run(['git', 'worktree', 'remove', '--force', str(source_work)], cwd=root, capture_output=True, timeout=60)
        return verdicts
    try:
        baseline=probe(BASELINE)
        final=probe(FINAL) if 'INFRA' not in baseline else []
        verdicts=baseline+final
        summary['status']=('INFRASTRUCTURE_STOP' if len(verdicts)!=4 or 'INFRA' in verdicts else
            'INCONCLUSIVE_STOP' if 'INCONCLUSIVE' in verdicts else
            'CANDIDATE_RED_REQUIRES_REVIEW' if 'CANDIDATE_RED_REQUIRES_REVIEW' in verdicts else
            'NON_REPRODUCTION_IN_FOUR_DISTINCT_CYCLE_TRIALS')
        return 0 if summary['status']=='NON_REPRODUCTION_IN_FOUR_DISTINCT_CYCLE_TRIALS' else 1
    finally:
        save()

def main(args=None):
    args=sys.argv[1:] if args is None else args
    if args not in ([],['--verify-api35-prerequisite']):raise SystemExit('NO_ADDITIONAL_ARGUMENTS_ACCEPTED')
    root=Path(__file__).resolve().parents[2]
    proof=verify_prerequisite(root) # BEFORE Samsung, cleanup/build/AVD, even on direct invocation.
    if args:
        print(json.dumps(proof,sort_keys=True));return 0
    require_preexisting_debug_signing()
    return execute()

if __name__=='__main__':raise SystemExit(main())
