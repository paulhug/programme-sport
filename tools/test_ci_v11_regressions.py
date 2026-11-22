import json
import re
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import ci_v11_regressions as ci


SOURCE = 'package synthetic\nimport org.junit.Test\nclass Regression { @Test fun case() {} }'


def xml(directory, name='synthetic.Regression', extra='', counters=''):
    directory = Path(directory)
    directory.mkdir(parents=True, exist_ok=True)
    path = directory / ('TEST-' + name + '.xml')
    path.write_text('<testsuite name="' + name + '" tests="1" failures="0" errors="0" skipped="0" ' + counters +
                    '><testcase classname="' + name + '" name="case">' + extra + '</testcase></testsuite>')
    return path


class SelectionTests(unittest.TestCase):
    def test_required_unchanged_source_is_selected_once_and_receives_its_real_module_task(self):
        path = 'domain-model/src/test/kotlin/HealthEvidence.kt'
        files = {path: SOURCE, 'domain-model/build.gradle.kts': 'kotlin("jvm")'}
        selected = ci.include_required_sources([], [path, path], list(files), files.__getitem__)
        self.assertEqual([path], selected)
        self.assertEqual({':domain-model:test': ['synthetic.Regression']},
                         ci.discover(selected, files.__getitem__, list(files)))
        self.assertEqual([path], ci.include_required_sources([path], [path], list(files), files.__getitem__))

    def test_an_env_opt_in_screen_tour_is_not_a_regression_but_a_normal_test_still_is(self):
        tour = 'app-ui/src/test/kotlin/GridTourCaptureTest.kt'
        plain = 'app-ui/src/test/kotlin/OtherCaptureTest.kt'
        body = ('package synthetic\nimport org.junit.Test\nclass %s {\n'
                '  @Test fun light() { assumeTrue(System.getenv("GRID_TOUR") == "1") }\n}\n')
        files = {tour: body % 'GridTourCaptureTest', plain: body % 'OtherCaptureTest',
                 'app-ui/build.gradle.kts': 'id("com.android.application")'}
        self.assertEqual({':app-ui:testDebugUnitTest': ['synthetic.OtherCaptureTest']},
                         ci.discover([tour, plain], files.__getitem__, list(files)))

    def test_required_source_rejects_missing_untracked_and_non_test_paths(self):
        for path in ('domain-model/src/test/kotlin/Missing.kt', '../outside.kt', '/outside.kt',
                     'domain-model/src/main/kotlin/Production.kt'):
            with self.subTest(path=path), self.assertRaisesRegex(ValueError, 'exact tracked test source'):
                ci.include_required_sources([], [path], ['domain-model/src/main/kotlin/Production.kt'], lambda _: SOURCE)

    def test_required_source_cannot_be_an_empty_helper_or_only_abstract_fixture(self):
        path = 'domain-model/src/test/kotlin/HealthEvidence.kt'
        for source in ('package synthetic\nclass Helper {}',
                       'package synthetic\nabstract class Fixture { @Test fun case() {} }'):
            with self.subTest(source=source), self.assertRaisesRegex(ValueError, 'concrete JUnit owner'):
                ci.include_required_sources([], [path], [path], lambda _: source)

    def test_names_come_from_classes_and_comments_literals_are_not_tests(self):
        source = '''package synthetic
import org.junit.Test as Case
data class Fixture(val text:String)
// class Fake { @Test fun fake() {} }
class Real { val example = "class Fake { @Test }"; @Case fun actual() {} }
class Second { @org.junit.Test fun actual() {} }
abstract class Base { @Test fun inherited() {} }
'''
        self.assertEqual(['synthetic.Real', 'synthetic.Second'], ci.kotlin_classes(source))

    def test_nested_tests_select_the_enclosing_runner_without_wildcard(self):
        source = 'package synthetic\nclass EnclosedCases { class Nested { @Test fun case() {} } }'
        self.assertEqual(['synthetic.EnclosedCases'], ci.kotlin_classes(source))

    def test_non_test_helpers_do_not_create_empty_suites(self):
        self.assertEqual([], ci.kotlin_classes('package synthetic\nclass Helper { fun run() {} }'))
        with self.assertRaisesRegex(ValueError, 'package'):
            ci.kotlin_classes('class MissingPackage { @Test fun case() {} }')

    def test_changed_subclass_inherits_unchanged_junit_fixture(self):
        files = {'engine-core/src/test/kotlin/Base.kt': 'package synthetic\nabstract class Base { @Test fun inherited() {} }',
                 'engine-core/src/test/kotlin/Middle.kt': 'package synthetic\nabstract class Middle : Base()',
                 'engine-core/src/test/kotlin/Changed.kt': 'package synthetic\nclass ActualRegression : Middle()',
                 'engine-core/build.gradle.kts': 'kotlin("jvm")'}
        self.assertEqual({':engine-core:test': ['synthetic.ActualRegression']},
                         ci.discover(['engine-core/src/test/kotlin/Changed.kt'], files.__getitem__, list(files)))

    def test_actual_module_tasks_and_sdk_source_mapping(self):
        files = {'app-ui/src/test/kotlin/OtherFilename.kt': SOURCE,
                 'connectors/src/test/kotlin/Test.kt': SOURCE.replace('Regression', 'Connector'),
                 'experience-2027/src/test/kotlin/Test.kt': SOURCE.replace('Regression', 'Experience'),
                 'connectors/src/samsungHealthTest/kotlin/Test.kt': SOURCE.replace('Regression', 'Sdk'),
                 'engine-core/src/main/kotlin/Test.kt': SOURCE,
                 'data-local/src/androidTest/kotlin/Test.kt': SOURCE,
                 'app-ui/build.gradle.kts': 'id("com.android.application")',
                 'connectors/build.gradle.kts': 'id("com.android.library")',
                 'experience-2027/build.gradle.kts': 'kotlin("jvm")'}
        self.assertEqual({':app-ui:testDebugUnitTest': ['synthetic.Regression', 'synthetic.Sdk'],
                          ':connectors:testDebugUnitTest': ['synthetic.Connector'],
                          ':experience-2027:test': ['synthetic.Experience']}, ci.discover(list(files), files.__getitem__))

    def test_init_filters_and_outputs_are_distinct_and_escaped(self):
        text = ci.init_script({':app-ui:testDebugUnitTest': ['synthetic.Regression'], ':engine-core:test': ['synthetic.Core']}, Path("/tmp/a'''b"))
        self.assertIn('filter.setIncludePatterns(selected.classes as String[])', text)
        self.assertIn('binaryResultsDirectory', text)
        self.assertIn('outputs.upToDateWhen { false }', text)
        self.assertNotIn("/tmp/a'''b", text)
        self.assertNotIn('ignoreFailures', text)

    def test_a_selection_beyond_the_groovy_literal_limit_is_split_and_decodes_identically(self):
        # CI 45042368828 : 69072 code units in one literal, refused by Gradle (limit 65535).
        tasks = {':app-ui:testDebugUnitTest': ['synthetic.pkg.Regression%04dTest' % i for i in range(1800)],
                 ':engine-core:test': ['synthetic.core.Core%04dTest' % i for i in range(300)]}
        output = Path('/tmp/v11-selection')
        text = ci.init_script(tasks, output)
        literals = re.findall(r"'([^']*)'", text)
        self.assertGreater(sum(map(len, literals)), 65535)
        self.assertGreater(len([part for part in literals if len(part) > 1000]), 1)
        self.assertTrue(all(len(part) < 65535 for part in literals))
        decoded = ci.decode_selection(text)
        self.assertEqual(set(tasks), set(decoded))
        for task, names in tasks.items():
            self.assertEqual(names, decoded[task]['classes'])
            self.assertEqual(str(ci.result_dir(output, task).resolve()), decoded[task]['xml'])
        self.assertIn('filter.failOnNoMatchingTests = true', text)
        self.assertNotIn('forkEvery', text)
        self.assertIn('forkEvery = 1L', ci.init_script(tasks, output, isolated=True))


class ProofTests(unittest.TestCase):
    def test_missing_unexpected_empty_and_hidden_failures_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            task = ':engine-core:test'
            expected = {task: ['synthetic.Regression']}
            with self.assertRaisesRegex(ValueError, 'Missing'):
                ci.verify(expected, root, {})
            path = xml(ci.result_dir(root, task))
            self.assertEqual(1, ci.verify(expected, root, {})[task]['synthetic.Regression']['tests'])
            for payload in ('<skipped/>', '<failure/>', '<error/>'):
                xml(path.parent, extra=payload)
                with self.assertRaisesRegex(ValueError, 'Unsuccessful'):
                    ci.verify(expected, root, {})
            xml(path.parent)
            xml(path.parent, 'synthetic.Unexpected')
            with self.assertRaisesRegex(ValueError, 'unexpected'):
                ci.verify(expected, root, {})
            path.write_text('<testsuite name="synthetic.Regression" tests="0"/>')
            with self.assertRaisesRegex(ValueError, 'Empty'):
                ci.xml_suites(path.parent)

    def test_sdk_reuse_requires_same_successful_run_source_and_attempt(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            path = xml(root / 'sdk')
            identity = dict(sourceCommit='a' * 40, runId='42', runAttempt='2')
            receipt = dict(identity, scope='samsung-delta', exitCode=0, cause='success', unfinishedTests=[], interruption=None)
            observation = root / 'observation.json'
            observation.write_text(json.dumps(receipt))
            proof = ci.sdk_proof(path.parent, observation, identity)
            self.assertEqual(64, len(proof['synthetic.Regression']['sha256']))
            self.assertEqual(proof['synthetic.Regression'], ci.verify({':app-ui:testDebugUnitTest': ['synthetic.Regression']}, root / 'new', proof)[':app-ui:testDebugUnitTest']['synthetic.Regression'])
            # Matching class in another module must still execute in that module.
            with self.assertRaises(ValueError):
                ci.verify({':connectors:testDebugUnitTest': ['synthetic.Regression']}, root / 'new', proof)
            for key, value in (('sourceCommit', 'b' * 40), ('runAttempt', '1'), ('runId', '41'),
                               ('scope', 'full'), ('exitCode', 1), ('cause', 'failure'),
                               ('unfinishedTests', ['pending']), ('interruption', 'timeout')):
                observation.write_text(json.dumps(dict(receipt, **{key: value})))
                with self.subTest(key=key), self.assertRaises(ValueError):
                    ci.sdk_proof(path.parent, observation, identity)

    def test_duplicate_xml_and_counters_cannot_attest_success(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            path = xml(root)
            xml(root / 'duplicate')
            with self.assertRaisesRegex(ValueError, 'duplicate'):
                ci.xml_suites(root)
            (root / 'duplicate' / path.name).unlink()
            path.write_text(path.read_text().replace('skipped="0"', 'skipped="1"'))
            with self.assertRaises(ValueError):
                ci.xml_suites(root)


class DriverTests(unittest.TestCase):
    def fake_git(self, root, *args):
        if args == ('rev-parse', 'HEAD'):
            return ('b' * 40).encode()
        if args[0] == 'diff':
            self.assertEqual('a' * 40, args[-2])
            return b'engine-core/src/test/kotlin/File.kt\0'
        if args[0] == 'ls-tree':
            return b'engine-core/src/test/kotlin/File.kt\0'
        if args[0] == 'show':
            return (SOURCE if args[1].endswith('.kt') and '/src/' in args[1] else 'kotlin("jvm")').encode()
        raise AssertionError(args)

    def test_run_verifies_exact_xml_and_writes_targeted_receipt(self):
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary) / 'new'
            def run(command, **kwargs):
                if '--mode' in command:
                    self.assertEqual('targeted', command[command.index('--mode') + 1])
                    self.assertIn('--continue', command)
                    self.assertIn('--dependency-verification=strict', command)
                    self.assertNotIn('--tests', command)  # Selection is task-local in init.
                    xml(ci.result_dir(output, ':engine-core:test'))
                return ci.subprocess.CompletedProcess(command, 0)
            with patch.object(ci, 'git', side_effect=self.fake_git), patch.object(ci.subprocess, 'run', side_effect=run), patch.dict(os.environ, {}, clear=True):
                self.assertEqual(0, ci.main(['--base', 'a' * 40, '--output', str(output), '--run']))
            report = json.loads((output / 'result.json').read_text())
            self.assertEqual('success', report['status'])
            self.assertEqual('v11-targeted', report['scope'])
            self.assertFalse(report['gateComplete'])
            self.assertEqual(['synthetic.Regression'], report['remaining'][':engine-core:test'])

    def test_zero_gradle_exit_without_xml_is_failed_and_stale_output_refused(self):
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary) / 'new'
            with patch.object(ci, 'git', side_effect=self.fake_git), patch.object(ci.subprocess, 'run', return_value=ci.subprocess.CompletedProcess([], 0)), patch.dict(os.environ, {}, clear=True):
                with self.assertRaisesRegex(ValueError, 'Missing'):
                    ci.main(['--base', 'a' * 40, '--output', str(output), '--run'])
                self.assertEqual('failed', json.loads((output / 'result.json').read_text())['status'])
                with self.assertRaises(FileExistsError):
                    ci.main(['--base', 'a' * 40, '--output', str(output)])

    FAILED = '<failure message="ComposeTimeoutException"/>'

    def run_with(self, output, second_pass):
        calls = []
        def run(command, **kwargs):
            if '--mode' not in command:  # git merge-base ancestry check
                return ci.subprocess.CompletedProcess(command, 0)
            calls.append(command)
            if len(calls) == 1:
                path = xml(ci.result_dir(output, ':engine-core:test'), extra=self.FAILED)
                path.write_text(path.read_text().replace('failures="0"', 'failures="1"'))
                return ci.subprocess.CompletedProcess(command, 1)
            return second_pass(command, calls)
        with patch.object(ci, 'git', side_effect=self.fake_git), patch.object(ci.subprocess, 'run', side_effect=run), patch.dict(os.environ, {}, clear=True):
            return ci.main(['--base', 'a' * 40, '--output', str(output), '--run']), calls

    def test_load_failure_is_replayed_once_alone_and_must_pass_with_first_failure_kept(self):
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary) / 'new'
            def again(command, calls):
                self.assertIn(str(output / 'isolated-retry' / 'selection.gradle'), command)
                self.assertIn('forkEvery = 1L', (output / 'isolated-retry' / 'selection.gradle').read_text())
                self.assertNotIn('forkEvery', (output / 'selection.gradle').read_text())
                xml(ci.result_dir(output / 'isolated-retry', ':engine-core:test'))
                return ci.subprocess.CompletedProcess(command, 0)
            code, calls = self.run_with(output, again)
            self.assertEqual((0, 2), (code, len(calls)))
            report = json.loads((output / 'result.json').read_text())
            self.assertEqual('success', report['status'])
            self.assertEqual({':engine-core:test': ['synthetic.Regression']}, report['firstAttemptFailures'])
            self.assertTrue(list((output / 'first-attempt-failures').rglob('TEST-*.xml')))

    def test_a_stalled_suite_is_replayed_alone_from_the_observer_and_must_pass(self):
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary) / 'new'
            calls = []
            def run(command, **kwargs):
                if '--mode' not in command:
                    return ci.subprocess.CompletedProcess(command, 0)
                calls.append(command)
                if len(calls) == 1:  # killed by the watcher: no XML, one unfinished test
                    (output / 'observer').mkdir(parents=True, exist_ok=True)
                    (output / 'observer' / 'result.json').write_text(json.dumps({'unfinishedTests': [
                        {'task': ':engine-core:test', 'test': 'synthetic.Regression#hangs'}]}))
                    return ci.subprocess.CompletedProcess(command, 1)
                self.assertIn('forkEvery = 1L', (output / 'isolated-retry' / 'selection.gradle').read_text())
                xml(ci.result_dir(output / 'isolated-retry', ':engine-core:test'))
                return ci.subprocess.CompletedProcess(command, 0)
            with patch.object(ci, 'git', side_effect=self.fake_git), patch.object(ci.subprocess, 'run', side_effect=run), patch.dict(os.environ, {}, clear=True):
                self.assertEqual(0, ci.main(['--base', 'a' * 40, '--output', str(output), '--run']))
            self.assertEqual(2, len(calls))
            report = json.loads((output / 'result.json').read_text())
            self.assertEqual({':engine-core:test': ['synthetic.Regression']}, report['firstAttemptFailures'])

    def test_a_real_defect_failing_twice_stays_red(self):
        with tempfile.TemporaryDirectory() as temporary:
            output = Path(temporary) / 'new'
            def again(command, calls):
                raise ci.subprocess.CalledProcessError(1, command)
            with self.assertRaises(ci.subprocess.CalledProcessError):
                self.run_with(output, again)
            self.assertEqual('failed', json.loads((output / 'result.json').read_text())['status'])

    def test_branch_name_base_rejected_before_any_git(self):
        with patch.object(ci, 'git') as git, self.assertRaises(SystemExit):
            ci.main(['--base', 'main', '--output', 'unused'])
        git.assert_not_called()


if __name__ == '__main__':
    unittest.main()
