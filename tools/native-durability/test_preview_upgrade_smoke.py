import importlib.util
import ast
import json
from pathlib import Path
import unittest
from unittest.mock import patch
from subprocess import TimeoutExpired, CalledProcessError

spec = importlib.util.spec_from_file_location('preview_upgrade_smoke', Path(__file__).with_name('preview_upgrade_smoke.py'))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class UpgradeRequestTest(unittest.TestCase):
    def good(self):
        return dict(old_artifact_id='12', new_artifact_id='34', old_apk_sha256='a'*64,
                    new_apk_sha256='b'*64, old_source='c'*40, new_source='d'*40)

    def test_exact_request_survives_without_shell_interpretation(self):
        self.assertEqual(self.good(), module.request(json.dumps(self.good())))

    def test_rejects_injection_wrong_types_unknown_duplicate_and_same_source(self):
        for key, value in [('old_artifact_id', '12;touch /tmp/unwanted'), ('new_artifact_id', 34),
                           ('old_source', 'HEAD'), ('new_source', 'c'*40), ('other', 'extra')]:
            case = self.good()
            case[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                module.request(json.dumps(case))
        with self.assertRaises(ValueError):
            module.request('{"old_source":"a","old_source":"b"}')

    def test_consent_click_stays_inside_actual_map_card(self):
        card = '<node><node text="' + module.CONSENT_PROMPT + '"/><node><node text="Autoriser" enabled="true" bounds="[20,40][100,80]"/></node></node>'
        xml = '<hierarchy><node text="Autoriser" enabled="true" bounds="[0,0][10,10]"/>' + card + '</hierarchy>'
        self.assertEqual((60, 60), module.consent_point(xml))
        self.assertIsNone(module.consent_point('<hierarchy><node text="Autoriser"/></hierarchy>'))
        for changed in (card.replace('enabled="true"', 'enabled="false"'),
                        card.replace('[20,40][100,80]', '[20,40][20,80]'),
                        card.replace('</node></node>', '<node text="Autoriser"/></node></node>')):
            with self.assertRaises(ValueError):
                module.consent_point('<hierarchy>' + changed + '</hierarchy>')

    def test_map_navigation_resolves_duplicate_labels_to_one_real_click_target(self):
        # Shape/bounds from the OLD/NEW native receipt: description and text
        # are siblings beneath one clickable dock item, not two controls.
        tree = ast.parse(Path(module.__file__).read_text())
        main = next(n for n in tree.body if isinstance(n, ast.FunctionDef) and n.name == 'main')
        capture = next(n for n in main.body if isinstance(n, ast.FunctionDef) and n.name == 'map_capture')
        attrs = f'package="{module.PACKAGE}" enabled="true"'
        item = (f'<node {attrs} clickable="true" bounds="[634,2158][833,2305]">'
                f'<node {attrs} content-desc="Explorer" clickable="false" bounds="[634,2158][833,2305]"/>'
                f'<node {attrs} text="Explorer" clickable="false" bounds="[639,2249][828,2283]"/>'
                '</node>')
        class TapReached(Exception):
            pass
        calls = []
        def device(*args):
            calls.append(args)
            raise TapReached()
        namespace = dict(module.__dict__, dump=lambda: '<hierarchy>' + item + '</hierarchy>', device=device)
        exec(compile(ast.Module(body=[capture], type_ignores=[]), module.__file__, 'exec'), namespace)
        with self.assertRaises(TapReached):
            namespace['map_capture']('old')
        self.assertEqual([('shell', 'input', 'tap', '733', '2231')], calls)
        for invalid in (item + item, item.replace('enabled="true"', 'enabled="false"'),
                        item.replace(module.PACKAGE, 'foreign.package'),
                        item.replace('[634,2158][833,2305]', '[634,2158][634,2305]'),
                        item.replace('clickable="true"', 'clickable="false"')):
            calls.clear()
            namespace['dump'] = lambda value=invalid: '<hierarchy>' + value + '</hierarchy>'
            with self.subTest(xml=invalid), self.assertRaises(module.UiPhaseFailure):
                namespace['map_capture']('old')
            self.assertEqual([], calls)

    def test_activity_identity_detects_same_process_activity_recreation(self):
        component = module.PACKAGE + '/.MainActivity'
        before = 'mResumedActivity: ActivityRecord{abc123 u0 ' + component + ' t12}'
        identity = module.resumed_identity('1234\n', before)
        duplicate = before + '\n topResumedActivity: ActivityRecord{abc123 u0 ' + component + ' t12}'
        self.assertEqual(identity, module.resumed_identity('1234', duplicate))
        self.assertNotEqual(identity, module.resumed_identity('1234', before.replace('abc123', 'def456')))
        self.assertNotEqual(identity, module.resumed_identity('1235', before))
        for pid, activity in [('1234 1235', before), ('', before), ('1234', before.replace(module.PACKAGE, 'other.package')),
                              ('1234', before + '\n' + before.replace('abc123', 'def456')),
                              ('1234', before + '\n' + before.replace('mResumedActivity', 'topResumedActivity').replace(module.PACKAGE, 'foreign.package'))]:
            with self.assertRaises(ValueError):
                module.resumed_identity(pid, activity)

    def test_all_campaigns_disable_only_boot_animation_and_use_two_virtual_cores(self):
        import inspect
        import tempfile
        from unittest.mock import Mock
        tree = ast.parse(Path(module.__file__).read_text())
        main = next(node for node in tree.body if isinstance(node, ast.FunctionDef) and node.name == 'main')
        boot = next(node for node in main.body if isinstance(node, ast.FunctionDef) and node.name == 'boot')
        shared_environment = {'SYNTHETIC_ADB_ENV': 'same-client-and-emulator'}
        process = object()
        subprocess = Mock()
        subprocess.Popen.return_value = process
        with tempfile.TemporaryDirectory() as directory:
            sdk, out = Path(directory) / 'sdk', Path(directory)
            private = out / 'private'
            avd_home = private / 'avd'
            avd_home.mkdir(parents=True)
            shared_environment['ANDROID_AVD_HOME'] = str(avd_home)
            image = sdk / 'system-images/android-35/google_apis/x86_64/userdata.img'
            image.parent.mkdir(parents=True)
            image.write_bytes(b'synthetic source')
            def create_avd(command, **kwargs):
                name = command[command.index('-n') + 1]
                fresh = avd_home / (name + '.avd')
                fresh.mkdir()
                (fresh / 'config.ini').write_text('disk.dataPartition.size=6G\n')
            subprocess.run.side_effect = create_avd
            namespace = dict(subprocess=subprocess, sdk=sdk, out=out, env=shared_environment,
                             private=private, Path=Path,
                             configure_fresh_avd=getattr(module, 'configure_fresh_avd', None))
            exec(compile(ast.Module(body=[boot], type_ignores=[]), module.__file__, 'exec'), namespace)
            for name, port in [('preview-upgrade', 5580), ('preview-first-consent', 5582),
                               ('preview-outdoor', 5584), ('preview-assistant', 5586)]:
                actual, handle = namespace['boot'](name, port)
                try:
                    self.assertIs(process, actual)
                    self.assertEqual('disk.dataPartition.size=2G\n',
                                     (avd_home / (name + '.avd/config.ini')).read_text())
                    args, kwargs = subprocess.Popen.call_args
                    self.assertEqual([str(sdk / 'emulator/emulator'), '-avd', name, '-port', str(port),
                                      '-no-window', '-no-audio', '-no-snapshot', '-no-boot-anim',
                                      '-cores', '2', '-gpu', 'swiftshader_indirect', '-feature',
                                      'Vulkan', '-accel', 'on'], args[0])
                    self.assertIs(shared_environment, kwargs['env'])
                    self.assertIs(handle, kwargs['stdout'])
                    self.assertIs(shared_environment, subprocess.run.call_args.kwargs['env'])
                    self.assertEqual('pixel_6', subprocess.run.call_args.args[0][-1])
                finally:
                    handle.close()
                prior_creates = subprocess.run.call_count
                prior_launches = subprocess.Popen.call_count
                with self.assertRaises(ValueError):
                    namespace['boot'](name, port)
                self.assertEqual(prior_creates, subprocess.run.call_count)
                self.assertEqual(prior_launches, subprocess.Popen.call_count)
        self.assertEqual(300, inspect.signature(module.wait_for_authenticated_boot).parameters['seconds'].default)

    def test_capacity_changes_only_a_fresh_private_avd_unique_setting(self):
        import tempfile
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            sdk, private = root / 'sdk', root / 'private'
            image = sdk / 'system-images/android-35/google_apis/x86_64/userdata.img'
            image.parent.mkdir(parents=True)
            image.write_bytes(b'synthetic raw image')
            avd = private / 'avd/preview-upgrade.avd'
            avd.mkdir(parents=True)
            config = avd / 'config.ini'
            original = 'hw.ramSize=2048\ndisk.dataPartition.size=6G\nhw.gpu.enabled=yes\n'
            config.write_text(original)
            env = {'ANDROID_AVD_HOME': str(private / 'avd')}
            module.configure_fresh_avd(sdk, private, env, 'preview-upgrade')
            self.assertEqual(original.replace('size=6G', 'size=2G'), config.read_text())
            for bad in ['hw.ramSize=2048\n', original + 'disk.dataPartition.size=8G\n']:
                config.write_text(bad)
                with self.assertRaises(ValueError):
                    module.configure_fresh_avd(sdk, private, env, 'preview-upgrade')
                self.assertEqual(bad, config.read_text())
            config.write_text(original)
            (avd / 'userdata-qemu.img').write_bytes(b'existing data')
            with self.assertRaises(ValueError):
                module.configure_fresh_avd(sdk, private, env, 'preview-upgrade')
            self.assertEqual(original, config.read_text())
            with self.assertRaises(ValueError):
                module.configure_fresh_avd(sdk, private, {'ANDROID_AVD_HOME': str(root)}, 'preview-upgrade')
            with self.assertRaises(ValueError):
                module.configure_fresh_avd(sdk, private, env, '../outside')

    def test_capacity_accepts_official_empty_data_layout_and_refuses_missing_or_escaped_source(self):
        import tempfile
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            sdk, private = root / 'sdk', root / 'private'
            image_root = sdk / 'system-images/android-35/google_apis/x86_64'
            marker = image_root / 'data/empty_data_disk'
            marker.parent.mkdir(parents=True)
            marker.write_text('This special file tells the host side to keep the data partition empty.\n')
            avd = private / 'avd/preview-upgrade.avd'
            avd.mkdir(parents=True)
            config = avd / 'config.ini'
            original = 'disk.dataPartition.size=6G\nhw.gpu.enabled=yes\n'
            config.write_text(original)
            env = {'ANDROID_AVD_HOME': str(private / 'avd')}
            module.configure_fresh_avd(sdk, private, env, 'preview-upgrade')
            self.assertEqual(original.replace('size=6G', 'size=2G'), config.read_text())
            self.assertTrue(marker.is_file())
            self.assertFalse((image_root / 'userdata.img').exists())
            marker.unlink()
            config.write_text(original)
            with self.assertRaisesRegex(ValueError, 'SDK userdata initialization source'):
                module.configure_fresh_avd(sdk, private, env, 'preview-upgrade')
            outside = root / 'outside'
            outside.write_text('not an SDK image')
            marker.symlink_to(outside)
            with self.assertRaises(ValueError):
                module.configure_fresh_avd(sdk, private, env, 'preview-upgrade')
            self.assertEqual(original, config.read_text())
            marker.unlink()
            (image_root / 'userdata.img').symlink_to(outside)
            with self.assertRaises(ValueError):
                module.configure_fresh_avd(sdk, private, env, 'preview-upgrade')
            self.assertEqual(original, config.read_text())

    def test_capacity_refuses_symlink_and_oversized_sparse_userdata(self):
        import tempfile
        import struct
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            sdk, private = root / 'sdk', root / 'private'
            image = sdk / 'system-images/android-35/google_apis/x86_64/userdata.img'
            image.parent.mkdir(parents=True)
            # Android sparse header: logical size 3 GiB although the file is tiny.
            image.write_bytes(struct.pack('<IHHHHIIII', 0xed26ff3a, 1, 0, 28, 12, 4096, 786432, 0, 0))
            avd = private / 'avd/preview-upgrade.avd'
            avd.mkdir(parents=True)
            config = avd / 'config.ini'
            config.write_text('disk.dataPartition.size=6G\n')
            env = {'ANDROID_AVD_HOME': str(private / 'avd')}
            with self.assertRaises(ValueError):
                module.configure_fresh_avd(sdk, private, env, 'preview-upgrade')
            image.write_bytes(b'valid raw source')
            config.unlink()
            target = root / 'untouched.ini'
            target.write_text('disk.dataPartition.size=6G\n')
            config.symlink_to(target)
            with self.assertRaises(ValueError):
                module.configure_fresh_avd(sdk, private, env, 'preview-upgrade')
            self.assertEqual('disk.dataPartition.size=6G\n', target.read_text())

    def test_device_closure_accepts_consumers_explicit_timeouts(self):
        tree = ast.parse(Path(module.__file__).read_text())
        main = next(node for node in tree.body if isinstance(node, ast.FunctionDef) and node.name == 'main')
        device = next(node for node in main.body if isinstance(node, ast.FunctionDef) and node.name == 'device')
        calls = []
        def fake_call(arguments, timeout=120):
            calls.append((arguments, timeout))
            return 'synthetic adb response'
        namespace = dict(adb=['adb', '-s', 'emulator-5580'], call=fake_call)
        exec(compile(ast.Module(body=[device], type_ignores=[]), module.__file__, 'exec'), namespace)
        self.assertEqual('synthetic adb response', namespace['device']('shell', 'uiautomator', 'dump', '/sdcard/test.xml', timeout=20))
        namespace['device']('shell', 'cat', '/sdcard/test.xml', timeout=10)
        namespace['device']('shell', 'getprop', 'sys.boot_completed')
        self.assertEqual([20, 10, 120], [timeout for _, timeout in calls])
        self.assertEqual(['adb', '-s', 'emulator-5580', 'shell', 'uiautomator', 'dump', '/sdcard/test.xml'], calls[0][0])

    def test_functional_red_does_not_skip_other_profiles_or_produce_green(self):
        report = {'phase_results': {}}
        attempted, captured = [], []
        def action(name):
            attempted.append(name)
            if name == 'backup_old':
                raise module.UiPhaseFailure('synthetic UI refusal')
            return {'complete': True}
        for name in ('backup_old', 'first_consent', 'outdoor', 'assistant'):
            module.attempt_phase(report, name, lambda name=name: action(name), captured.append, lambda: None)
        self.assertEqual(['backup_old', 'first_consent', 'outdoor', 'assistant'], attempted)
        self.assertEqual(['backup_old_failure'], captured)
        with self.assertRaises(module.UiPhaseFailure):
            module.require_all_phases(report)
        self.assertEqual('FAILED_PHASES_VISUAL_REVIEW_REQUIRED', report['status'])

    def test_artifact_identity_failure_is_never_caught_as_a_ui_red(self):
        report = {'phase_results': {}}
        captured = []
        def bad_identity():
            raise ValueError('candidate certificate differs')
        with self.assertRaises(ValueError):
            module.attempt_phase(report, 'assistant', bad_identity, captured.append, lambda: None)
        self.assertEqual({}, report['phase_results'])
        self.assertEqual([], captured)

    def test_only_known_old_map_baseline_red_is_nonblocking_and_never_pass(self):
        for phase in ('old_map', 'new_first_consent'):
            report = {'phase_results': {}}
            module.attempt_phase(report, phase, lambda: {'complete': False, 'status': 'KNOWN_BASELINE_RED'}, lambda name: None, lambda: None)
            if phase == 'old_map':
                module.require_all_phases(report)
                self.assertEqual('KNOWN_BASELINE_RED', report['phase_results'][phase]['status'])
            else:
                with self.assertRaises(module.UiPhaseFailure):
                    module.require_all_phases(report)
            self.assertFalse(report['phase_results'][phase]['complete'])

    def test_completed_assistant_with_wrong_answers_still_fails_aggregate(self):
        report = {'phase_results': {}}
        module.attempt_phase(report, 'assistant', lambda: {'complete': True, 'status': 'FAIL'}, lambda name: None, lambda: None)
        with self.assertRaises(module.UiPhaseFailure):
            module.require_all_phases(report)

    def test_backup_unreadable_admission_is_a_stop_not_a_functional_red(self):
        import preview_backup_compat as backup
        driver = object.__new__(backup.PreviewBackupCompat)
        driver.avd, driver.package, driver.certificate = 'preview-upgrade', backup.PACKAGE, backup.CERT
        def unreadable(*args):
            raise TimeoutExpired('synthetic guard read', 1)
        driver.device = unreadable
        environment = dict(GITHUB_ACTIONS='true', GITHUB_REPOSITORY='paulhug/programme-sport',
                           PUBLISH_RELEASE='false', VALIDATION_ONLY='true', DIAGNOSTIC='none')
        with patch.dict(backup.os.environ, environment), self.assertRaises(ValueError) as refused:
            driver._guard()
        self.assertIsInstance(refused.exception.__cause__, TimeoutExpired)
        self.assertNotIsInstance(refused.exception, backup.UiIncomplete)

    def test_d60_requires_product_ancestry_and_git_failure_never_means_not_applicable(self):
        commands = []
        def exists(command):
            commands.append(command)
            return ''
        self.assertTrue(module.candidate_has_d60('a'*40, exists))
        self.assertEqual(['git', 'merge-base', '--is-ancestor', module.D60_SOURCE, 'a'*40], commands[0])
        def older(command):
            raise CalledProcessError(1, command)
        self.assertFalse(module.candidate_has_d60('b'*40, older))
        def unknown(command):
            raise CalledProcessError(128, command)
        with self.assertRaises(CalledProcessError):
            module.candidate_has_d60('c'*40, unknown)
        with self.assertRaises(ValueError):
            module.candidate_has_d60('HEAD', exists)

    def test_outdoor_fixture_permissions_refuse_phone_other_profile_and_other_serial(self):
        environment = dict(GITHUB_ACTIONS='true', GITHUB_REPOSITORY='paulhug/programme-sport',
                           PUBLISH_RELEASE='false', VALIDATION_ONLY='true', DIAGNOSTIC='none')
        for qemu, avd, serial in [('0', 'preview-outdoor', 'emulator-5584'),
                                  ('1', 'preview-upgrade', 'emulator-5584'),
                                  ('1', 'preview-first-consent', 'emulator-5584'),
                                  ('1', 'preview-assistant', 'emulator-5584'),
                                  ('1', 'preview-outdoor', 'emulator-5582')]:
            commands = []
            def device(*args):
                commands.append(args)
                if args == ('shell', 'getprop', 'ro.kernel.qemu'):
                    return qemu
                if args == ('emu', 'avd', 'name'):
                    return avd + '\nOK\n'
                raise AssertionError('No grant is permitted on a refused fixture')
            with self.subTest(qemu=qemu, avd=avd, serial=serial), patch.dict(module.os.environ, environment), self.assertRaises(ValueError):
                module.prepare_outdoor_permissions(device, serial)
            self.assertFalse(any('grant' in command for command in commands))

    def test_outdoor_fixture_grants_exactly_coarse_fine_notifications_after_admission(self):
        commands = []
        def device(*args):
            commands.append(args)
            if args == ('shell', 'getprop', 'ro.kernel.qemu'):
                return '1'
            if args == ('emu', 'avd', 'name'):
                return 'preview-outdoor\nOK\n'
            return ''
        environment = dict(GITHUB_ACTIONS='true', GITHUB_REPOSITORY='paulhug/programme-sport',
                           PUBLISH_RELEASE='false', VALIDATION_ONLY='true', DIAGNOSTIC='none')
        with patch.dict(module.os.environ, environment):
            granted = module.prepare_outdoor_permissions(device, 'emulator-5584')
        expected = ['android.permission.ACCESS_COARSE_LOCATION', 'android.permission.ACCESS_FINE_LOCATION', 'android.permission.POST_NOTIFICATIONS']
        self.assertEqual(expected, granted)
        self.assertEqual([('shell', 'getprop', 'ro.kernel.qemu'), ('emu', 'avd', 'name')] +
                         [('shell', 'pm', 'grant', module.PACKAGE, permission) for permission in expected], commands)
        commands.clear()
        with patch.dict(module.os.environ, {**environment, 'GITHUB_ACTIONS': 'false'}), self.assertRaises(ValueError):
            module.prepare_outdoor_permissions(device, 'emulator-5584')
        self.assertEqual([], commands)

    def test_smoke_graph_excludes_all_normal_producer_jobs(self):
        workflow = Path(__file__).resolve().parents[2] / '.github/workflows/build-preview.yml'
        text = workflow.read_text()
        normal = "inputs.upgrade_smoke == '' && !(github.event_name == 'push' && contains(github.event.head_commit.message, '[d56-avd-smoke]'))"
        self.assertIn("preflight:\n    if: ${{ " + normal + " }}", text)
        self.assertIn("always() && " + normal, text)
        self.assertIn("needs.preflight.result == 'success'", text)
        self.assertIn("needs: [preflight, lint, tests]", text)
        smoke = text.split('\n  upgrade-smoke:', 1)[1]
        self.assertNotIn('gradlew', smoke)
        self.assertNotIn('secrets.', smoke)
        self.assertIn('actions: read', smoke)


class AdbBootstrapTest(unittest.TestCase):
    def test_ephemeral_auth_and_server_are_ready_in_one_private_environment(self):
        import tempfile
        from subprocess import CompletedProcess
        with tempfile.TemporaryDirectory(prefix='SYNTHETIC-adb-') as directory:
            root=Path(directory);private=root/'private';private.mkdir()
            calls=[]
            def fake_run(command,**options):
                calls.append((command,options))
                if command[1]=='keygen':
                    Path(command[2]).write_text('SYNTHETIC_AUTH_NOT_A_REAL_KEY')
                    Path(command[2]+'.pub').write_text('SYNTHETIC_PUBLIC_AUTH')
                return CompletedProcess(command,0,'List of devices attached\n' if command[1]=='devices' else '', '')
            environment=dict(GITHUB_ACTIONS='true',GITHUB_REPOSITORY='paulhug/programme-sport',RUNNER_TEMP=directory)
            with patch.dict(module.os.environ,environment):
                original_home=module.os.environ.get('HOME')
                env=module.prepare_adb(root/'sdk',private,run=fake_run)
            self.assertEqual(['keygen','kill-server','start-server','devices'],[command[1] for command,_ in calls])
            self.assertTrue(all(options['env'] is env for _,options in calls))
            self.assertEqual(original_home,env.get('HOME'))
            self.assertEqual(env['ANDROID_USER_HOME'],env['ANDROID_EMULATOR_HOME'])
            self.assertEqual(str(private/'android-user'/'adbkey'),env['ADB_VENDOR_KEYS'])
            self.assertEqual(str(private/'avd'),env['ANDROID_AVD_HOME'])
            self.assertEqual(0o600,(private/'android-user'/'adbkey').stat().st_mode & 0o777)
            self.assertEqual('tcp:localhost:5037',env['ADB_SERVER_SOCKET'])

    def test_canonical_local_socket_allows_adb_server_autostart(self):
        import tempfile
        from subprocess import CompletedProcess
        with tempfile.TemporaryDirectory(prefix='SYNTHETIC-adb-socket-') as directory:
            root=Path(directory);private=root/'private';private.mkdir()
            calls=[];attached=False
            def protocol(command,**options):
                calls.append(command[1])
                self.assertNotIn('-a',command)
                if command[1]=='keygen':
                    Path(command[2]).write_text('SYNTHETIC_AUTH_NOT_A_REAL_KEY')
                    Path(command[2]+'.pub').write_text('SYNTHETIC_PUBLIC_AUTH')
                # AOSP tcp_host_is_local permits empty host or literal localhost;
                # adb_client refuses autostart for any other host (real run 42460046474).
                socket=options['env']['ADB_SERVER_SOCKET'].split(':')
                self.assertEqual('tcp',socket[0])
                host=socket[1] if len(socket)==3 else ''
                self.assertEqual(options['env']['ANDROID_ADB_SERVER_PORT'],socket[-1])
                if command[1]=='start-server' and host not in ('','localhost'):
                    raise CalledProcessError(255,command,stderr='* cannot start server on remote host')
                devices='List of devices attached\n'+('SYNTHETIC-existing device\n' if attached else '')
                return CompletedProcess(command,0,devices if command[1]=='devices' else '', '')
            environment=dict(GITHUB_ACTIONS='true',GITHUB_REPOSITORY='paulhug/programme-sport',RUNNER_TEMP=directory)
            with patch.dict(module.os.environ,environment):
                env=module.prepare_adb(root/'sdk',private,run=protocol)
            self.assertEqual('tcp:localhost:5037',env['ADB_SERVER_SOCKET'])
            self.assertEqual('5037',env['ANDROID_ADB_SERVER_PORT'])
            self.assertEqual(['keygen','kill-server','start-server','devices'],calls)
            attached=True
            other=root/'refused';other.mkdir()
            with patch.dict(module.os.environ,environment), self.assertRaisesRegex(ValueError,'without attached devices'):
                module.prepare_adb(root/'sdk',other,run=protocol)

    def test_dead_process_stops_before_adb_and_unauthenticated_transport_never_counts_as_boot(self):
        from types import SimpleNamespace
        dead=SimpleNamespace(poll=lambda:9)
        with self.assertRaisesRegex(ValueError,'process exited'):
            module.wait_for_authenticated_boot(dead,lambda *a,**k:self.fail('dead emulator must not be queried'))
        tick=[0];queries=[]
        def unavailable(*args,**kwargs):
            queries.append((args,kwargs))
            raise TimeoutExpired('SYNTHETIC adb',kwargs['timeout'])
        with self.assertRaisesRegex(ValueError,'authenticated emulator boot'):
            module.wait_for_authenticated_boot(SimpleNamespace(poll=lambda:None),unavailable,seconds=4,
                clock=lambda:tick[0],pause=lambda amount:tick.__setitem__(0,tick[0]+amount))
        self.assertEqual(2,len(queries));self.assertTrue(all(0<options['timeout']<=10 for _,options in queries))
        module.wait_for_authenticated_boot(SimpleNamespace(poll=lambda:None),lambda *a,**k:'1')

    def test_emulator_sending_public_key_is_redacted_without_hiding_handshake_state(self):
        public='U1lOVEhFVElDX1BVQkxJQ19LRVk='*30
        text='INFO | Sending adb public key ['+public+' runner@unknown]\nFailed to read rsa key'
        cleaned=module.safe_boot_text(text)
        self.assertNotIn(public,cleaned)
        self.assertNotIn('runner@unknown',cleaned)
        self.assertIn('Sending adb public key [REDACTED]',cleaned)
        self.assertIn('Failed to read rsa key',cleaned)

    def test_boot_failure_prints_bounded_adb_state_and_stderr_without_key_material(self):
        import contextlib,io,tempfile
        from types import SimpleNamespace
        calls=[]
        def device(*args,**options):
            calls.append((args,options))
            if args[0]=='shell' and 'for p in' in args[1]:
                raise CalledProcessError(1,args,output='init.svc.zygote=running\nsystem_server.pid=\n',stderr='SYNTHETIC missing PID')
            if args[0]=='shell' and 'dmesg' in args[1]:
                raise CalledProcessError(1,args,stderr='dmesg: Permission denied')
            return 'SYNTHETIC state line\n'*2000
        with tempfile.TemporaryDirectory(prefix='SYNTHETIC-boot-') as directory:
            log=Path(directory)/'emulator.log'
            log.write_text('SYNTHETIC discarded beginning\n'+'stderr filler\n'*3000+
                'Failed to read rsa key\nandroidboot.qemu.adb.pubkey=SYNTHETIC_KEY_MATERIAL\n')
            output=io.StringIO()
            with contextlib.redirect_stdout(output):
                module.emit_boot_diagnostics(SimpleNamespace(poll=lambda:None),device,log)
            text=output.getvalue()
            self.assertIn('Failed to read rsa key',text)
            self.assertNotIn('SYNTHETIC_KEY_MATERIAL',text)
            self.assertNotIn('SYNTHETIC discarded beginning',text)
            self.assertLess(len(text),20000)
            commands=[args for args,_ in calls]
            self.assertEqual([('get-state',),('devices','-l')],commands[:2])
            self.assertEqual(6,len(commands))
            for prop in ('sys.boot_completed','init.svc.surfaceflinger','init.svc.zygote','init.svc.bootanim','init.svc.system_server'):
                self.assertIn(prop,commands[2][1])
            self.assertIn('pidof system_server',commands[2][1])
            self.assertEqual(('logcat','-b','crash','-d','-t','80'),commands[3])
            self.assertEqual(('logcat','-b','system','-d','-t','120'),commands[4])
            self.assertIn('init.svc.zygote=running',text)
            self.assertIn('dmesg: Permission denied',text)
            self.assertFalse(any(arg in ('root','su','remount','reboot','setprop','-c') for command in commands for arg in command))
            self.assertTrue(all(options['timeout']==5 for _,options in calls))

    def test_guest_diagnostics_stop_at_their_deadline_without_delaying_shutdown(self):
        import contextlib,io,tempfile
        from types import SimpleNamespace
        tick=[0];calls=[]
        def device(*args,**options):
            calls.append((args,options));tick[0]+=options['timeout']
            raise TimeoutExpired('SYNTHETIC unavailable guest',options['timeout'])
        with tempfile.TemporaryDirectory(prefix='SYNTHETIC-guest-') as directory:
            log=Path(directory)/'emulator.log';log.write_text('SYNTHETIC emulator still alive')
            output=io.StringIO()
            with contextlib.redirect_stdout(output):
                module.emit_boot_diagnostics(SimpleNamespace(poll=lambda:None),device,log,clock=lambda:tick[0],budget=5)
            self.assertEqual(1,len(calls));self.assertEqual(5,tick[0])
            self.assertIn('budget exhausted',output.getvalue())
            self.assertIn('SYNTHETIC emulator still alive',output.getvalue())
