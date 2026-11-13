"""Synthetic counterexamples for the real private-delivery admission failure."""
import copy
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import verify_private_final_review as gate


def received(source):
    body = 'Claude : livraison privée finale approuvée sur la source ' + source + '.'
    url = gate.PR_URL + '#issuecomment-7000000000'
    return {'schema': 1, 'status': 'APPROVED', 'reviewer': 'Claude',
            'scope': 'FINAL_PRIVATE_DELIVERY', 'reviewed_source_sha': source,
            'critical_deviations_resolved': True, 'review_url': url,
            'review_body_sha256': hashlib.sha256(body.encode('utf-8')).hexdigest(),
            'approval_excerpt': body, 'review_comment': {'id': 7000000000,
            'html_url': url, 'issue_url': gate.ISSUE_URL, 'user': {'login': 'paulhug'}, 'body': body}}


class ReceivedReviewTest(unittest.TestCase):
    def test_pending_receipt_cannot_sign(self):
        # The actual receipt will become APPROVED when Claude issues the final
        # visa. Counterexamples must never require the repository to stay pending.
        pending = received('a' * 40)
        pending.update(status='AWAITING_CLAUDE', reviewed_source_sha=None,
                       critical_deviations_resolved=False, review_comment=None,
                       review_url=None, review_body_sha256=None, approval_excerpt=None)
        with self.assertRaisesRegex(ValueError, 'FINAL_CLAUDE_VISA_NOT_RECEIVED'):
            gate.validate_received_review(pending)

    def test_received_final_comment_is_bound_to_its_bytes_and_exact_source(self):
        review = received('a' * 40)
        self.assertEqual('a' * 40, gate.validate_received_review(review))
        for key, value, reason in (
            ('review_body_sha256', 'b' * 64, 'BYTES_DIFFER'),
            ('reviewed_source_sha', 'b' * 40, 'EXACT_SOURCE'),
            ('reviewer', 'Work', 'CLAUDE_REVIEWER'),
            ('scope', 'CW069_CORRECTION', 'FINAL_DELIVERY_SCOPE'),
            ('critical_deviations_resolved', False, 'CRITICAL_DEVIATIONS'),
            ('approval_excerpt', 'not in the comment', 'EXACT_FINAL_APPROVAL')):
            with self.subTest(key=key):
                altered = copy.deepcopy(review)
                altered[key] = value
                with self.assertRaisesRegex(ValueError, reason):
                    gate.validate_received_review(altered)

    def test_old_or_other_pr_and_foreign_author_cannot_supply_final_visa(self):
        for change, reason in (
            (lambda r: r['review_comment'].update(issue_url=gate.ISSUE_URL.replace('285', '146')), 'ISSUE_DIFFERS'),
            (lambda r: r['review_comment']['user'].update(login='someone-else'), 'AUTHOR_DIFFERS'),
            (lambda r: r.update(review_url=gate.PR_URL.replace('285', '146') + '#issuecomment-7000000000'), 'PR285')):
            with self.subTest(reason=reason):
                altered = received('a' * 40)
                change(altered)
                with self.assertRaisesRegex(ValueError, reason):
                    gate.validate_received_review(altered)

    def test_known_intermediate_visas_cannot_be_relabelled_as_final(self):
        for identifier in (6599996892, 6605778181):
            with self.subTest(comment=identifier):
                altered = received('a' * 40)
                url = gate.PR_URL + '#issuecomment-' + str(identifier)
                altered.update(review_url=url)
                altered['review_comment'].update(id=identifier, html_url=url)
                with self.assertRaisesRegex(ValueError, 'NOT_FINAL_DELIVERY_VISAS'):
                    gate.validate_received_review(altered)


class SourceBindingTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory(prefix='preview-final-counterexample-')
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        historical_scope = patch.object(gate, 'D58_PATHS', frozenset())
        historical_scope.start()
        self.addCleanup(historical_scope.stop)
        self.git('init', '--quiet')
        self.git('config', 'user.name', 'Synthetic preview test')
        self.git('config', 'user.email', 'synthetic@example.invalid')
        (self.root / 'application.kt').write_text('original source\n', encoding='utf-8')
        (self.root / gate.RECEIPT).parent.mkdir(parents=True)
        (self.root / gate.RECEIPT).write_text('{}\n', encoding='utf-8')
        self.commit()
        self.reviewed = self.git('rev-parse', 'HEAD')
        self.review = received(self.reviewed)
        (self.root / gate.RECEIPT).write_text(json.dumps(self.review), encoding='utf-8')
        self.commit()

    def git(self, *args):
        return subprocess.check_output(['git', '-C', str(self.root), *args], text=True, stderr=subprocess.DEVNULL).strip()

    def commit(self):
        self.git('add', '.')
        self.git('commit', '--quiet', '-m', 'Synthetic fixture only')

    def verify(self, **changed):
        arguments = {'root': self.root, 'expected_source': self.git('rev-parse', 'HEAD'),
                     'expected_ref': gate.BRANCH, 'review': self.review}
        arguments.update(changed)
        return gate.verify_repository(**arguments)

    def test_only_the_recording_of_a_received_visa_may_follow_reviewed_source(self):
        self.assertEqual(self.reviewed, self.verify())

    def test_source_workflow_or_arbitrary_document_changed_after_visa_refuses(self):
        for path in ('application.kt', '.github/workflows/build-preview.yml', 'docs/unrelated.md'):
            with self.subTest(path=path):
                destination = self.root / path
                destination.parent.mkdir(parents=True, exist_ok=True)
                destination.write_text('changed after review\n', encoding='utf-8')
                self.commit()
                with self.assertRaisesRegex(ValueError, 'SOURCE_CHANGED_AFTER_FINAL_VISA'):
                    self.verify()

    def test_changed_checkout_and_unknown_branch_refuse(self):
        with self.assertRaisesRegex(ValueError, 'CHECKOUT_SOURCE_DIFFERS'):
            self.verify(expected_source='f' * 40)
        for branch in ('refs/heads/main', 'refs/heads/codex/studio-coach-20261020'):
            with self.subTest(branch=branch), self.assertRaisesRegex(ValueError, 'SINGLE_CONVERGENCE'):
                self.verify(expected_ref=branch)

    def test_uncommitted_receipt_or_untracked_payload_refuse(self):
        (self.root / 'untracked.txt').write_text('not reviewed\n', encoding='utf-8')
        with self.assertRaisesRegex(ValueError, 'CLEAN_COMMITTED'):
            self.verify()

    def radial_fixture(self, existing_test=False):
        shell = self.root / 'app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt'
        focused = self.root / 'app-ui/src/test/kotlin/com/programmesport/adaptive/RadialMenuFirstFrameTest.kt'
        shell.parent.mkdir(parents=True, exist_ok=True)
        shell.write_bytes(b'// SYNTHETIC original shell\n')
        if existing_test:
            focused.parent.mkdir(parents=True, exist_ok=True)
            focused.write_bytes(b'// SYNTHETIC preexisting test\n')
        self.commit()
        self.reviewed = self.git('rev-parse', 'HEAD')
        self.review = received(self.reviewed)
        original = shell.read_bytes()
        corrected = original + b'// SYNTHETIC exact radial correction\n'
        test = b'// SYNTHETIC exact focused radial test\n'
        shell.write_bytes(corrected)
        focused.parent.mkdir(parents=True, exist_ok=True)
        focused.write_bytes(test)
        self.commit()
        pins = dict(source=self.git('rev-parse', 'HEAD'),
                    base_shell_sha256=hashlib.sha256(original).hexdigest(),
                    shell_sha256=hashlib.sha256(corrected).hexdigest(),
                    test_sha256=hashlib.sha256(test).hexdigest())
        return shell, focused, original, corrected, test, pins

    def test_d56_accepts_only_the_exact_coupled_radial_correction_and_its_test(self):
        *_, pins = self.radial_fixture()
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'D56_RADIAL_FIX', pins, create=True):
            self.assertEqual(self.reviewed, self.verify(purpose=gate.D56_PURPOSE))
            with self.assertRaisesRegex(ValueError, 'SOURCE_CHANGED_AFTER_FINAL_VISA'):
                self.verify()

    def test_unqualified_radial_candidate_is_not_admitted(self):
        self.radial_fixture()
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'D56_RADIAL_FIX', None, create=True):
            with self.assertRaises(ValueError):
                self.verify(purpose=gate.D56_PURPOSE)

    def test_radial_qualified_source_must_exist_on_the_reviewed_consumer_lineage(self):
        *_, pins = self.radial_fixture()
        tree = self.git('rev-parse', 'HEAD^{tree}')
        sibling = self.git('commit-tree', tree, '-p', self.reviewed, '-m', 'SYNTHETIC sibling only')
        orphan = self.git('commit-tree', tree, '-m', 'SYNTHETIC unrelated root only')
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'D56_RADIAL_FIX', pins):
            for source in ('f' * 40, sibling, orphan):
                pins['source'] = source
                with self.subTest(source=source), self.assertRaises(ValueError):
                    self.verify(purpose=gate.D56_PURPOSE)

    def test_radial_qualified_source_blobs_and_modes_must_match_the_pins(self):
        shell, focused, _, corrected, test, pins = self.radial_fixture()
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'D56_RADIAL_FIX', pins):
            for change in ('shell-bytes', 'test-bytes', 'shell-mode', 'test-mode'):
                if change == 'shell-bytes': shell.write_bytes(corrected + b'// unqualified shell\n')
                if change == 'test-bytes': focused.write_bytes(test + b'// unqualified test\n')
                if change == 'shell-mode': shell.chmod(0o755)
                if change == 'test-mode': focused.chmod(0o755)
                self.commit()
                pins['source'] = self.git('rev-parse', 'HEAD')
                shell.write_bytes(corrected); focused.write_bytes(test)
                shell.chmod(0o644); focused.chmod(0o644)
                self.commit()
                with self.subTest(change=change), self.assertRaises(ValueError):
                    self.verify(purpose=gate.D56_PURPOSE)

    def test_radial_test_must_be_new_and_reviewed_shell_must_match(self):
        *_, pins = self.radial_fixture(existing_test=True)
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'D56_RADIAL_FIX', pins):
            with self.assertRaisesRegex(ValueError, 'D56_RADIAL_TEST_MUST_BE_NEW'):
                self.verify(purpose=gate.D56_PURPOSE)

    def test_radial_base_shell_pin_cannot_relabel_another_reviewed_blob(self):
        *_, pins = self.radial_fixture()
        pins['base_shell_sha256'] = 'b' * 64
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'D56_RADIAL_FIX', pins):
            with self.assertRaisesRegex(ValueError, 'D56_RADIAL_REVIEWED_SHELL_DIFFERS'):
                self.verify(purpose=gate.D56_PURPOSE)

    def test_radial_pair_rejects_neighbor_bytes_modes_and_other_production(self):
        shell, focused, _, corrected, test, pins = self.radial_fixture()
        application = self.root / 'application.kt'
        old_application = application.read_bytes()
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'D56_RADIAL_FIX', pins, create=True):
            for change in ('shell-bytes', 'test-bytes', 'shell-mode', 'test-mode', 'other-production'):
                shell.write_bytes(corrected); focused.write_bytes(test); application.write_bytes(old_application)
                shell.chmod(0o644); focused.chmod(0o644)
                if change == 'shell-bytes': shell.write_bytes(corrected + b'// unrelated\n')
                if change == 'test-bytes': focused.write_bytes(test + b'// unrelated\n')
                if change == 'shell-mode': shell.chmod(0o755)
                if change == 'test-mode': focused.chmod(0o755)
                if change == 'other-production': application.write_bytes(b'// unrelated production\n')
                self.commit()
                with self.subTest(change=change), self.assertRaises(ValueError):
                    self.verify(purpose=gate.D56_PURPOSE)

    def test_radial_production_and_focus_test_must_change_together(self):
        shell, focused, original, corrected, _, pins = self.radial_fixture()
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'D56_RADIAL_FIX', pins, create=True):
            shell.write_bytes(original); self.commit()
            with self.assertRaises(ValueError):
                self.verify(purpose=gate.D56_PURPOSE)
            shell.write_bytes(corrected); focused.unlink(); self.commit()
            with self.assertRaises(ValueError):
                self.verify(purpose=gate.D56_PURPOSE)

    def test_d56_allows_only_literal_admission_files_after_the_reviewed_source(self):
        path = self.root / 'tools/verify_private_final_review.py'
        path.parent.mkdir(parents=True)
        path.write_text('admission-only change\n')
        self.commit()
        # The real received-comment/document checks are exercised separately; use a
        # synthetic Git history here to test the exact production-source boundary.
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'):
            self.assertEqual(self.reviewed, self.verify(purpose='d56-preview-acceptance'))
            for name in ('tools/check_compose_imports.py', 'tools/test_check_compose_imports.py',
                         'tools/check_sealed_when.py', 'tools/test_check_sealed_when.py',
                         'tools/v2/quality/registry.json',
                         'tools/v2/quality/gate.py', 'tools/v2/quality/test_gate.py',
                         'tools/audit_apk_security.py',
                         'tools/test_merged_manifest.py'):
                path = self.root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('targeted preflight checker correction\n')
                self.commit()
                self.assertEqual(self.reviewed, self.verify(purpose='d56-preview-acceptance'))
            for name in ('app-ui/src/main/Example.kt', 'engine-core/src/test/Example.kt',
                         'app-ui/src/main/res/values/example.xml', 'gradle/libs.versions.toml',
                         'app-ui/build.gradle.kts', 'docs/unrelated.md', 'tools/unrelated.py',
                         'tools/v2/quality/other.json', 'tools/v2/quality/gate_extra.py',
                         'tools/test_check_sealed_when_extra.py'):
                path = self.root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('unreviewed change\n')
                self.commit()
                with self.subTest(path=name), self.assertRaisesRegex(ValueError, 'PRODUCT_CHANGED_AFTER_D56'):
                    self.verify(purpose='d56-preview-acceptance')

    def test_d51_allowance_checks_real_git_blobs_and_rejects_any_other_test_edit(self):
        name, method = next(iter(gate.D51_TEST_IGNORES.items()))
        path = self.root / name
        path.parent.mkdir(parents=True)
        original = ('import org.junit.Rule\n    @Test fun ' + method + '() { check(true) }\n').encode()
        path.write_bytes(original)
        self.commit()
        self.reviewed = self.git('rev-parse', 'HEAD')
        permitted = original.replace(b'import org.junit.Rule\n', b'import org.junit.Ignore\nimport org.junit.Rule\n')
        permitted = permitted.replace(b'    @Test', b'    @Ignore("D-51 bis, V2")\n    @Test')
        path.write_bytes(permitted)
        self.commit()
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'):
            self.assertEqual(self.reviewed, self.verify(purpose='d56-preview-acceptance'))
            path.write_bytes(permitted.replace(b'check(true)', b'check(false)'))
            self.commit()
            with self.assertRaisesRegex(ValueError, 'D51_ONLY_EXACT_APPROVED_IGNORE_ALLOWED'):
                self.verify(purpose='d56-preview-acceptance')


    def visit_fixture(self):
        products = {'app-ui/src/main/kotlin/com/programmesport/adaptive/' + name + '.kt'
                    for name in ('MainActivity', 'SettingsScreen', 'Shell2027', 'DigitalBody2027',
                                 'Chapters2027', 'ProductComponents', 'Screens', 'ExerciseDetails')}
        tests = {'app-ui/src/test/kotlin/com/programmesport/adaptive/' + name + '.kt'
                 for name in ('SettingsNavigationPresenceJourneyTest', 'TrainingSpaceTabsTextTest',
                              'DigitalBodyVisitTextTest', 'ChaptersCopyTest', 'ProductRowOverflowFadeTest',
                              'ExerciseEnglishNameTextTest')}
        documents = {}
        for path in products | {'docs/REVUE-CLAUDE-VISITE-V1.md', 'docs/BRIEF-SECURITE-INDEPENDANTE-V1.md'}:
            target = self.root / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(('SYNTHETIC reviewed base: ' + path + '\n').encode())
            if path.startswith('docs/'):
                documents[path] = hashlib.sha256(target.read_bytes()).hexdigest()
        self.commit()
        base = self.git('rev-parse', 'HEAD')
        self.reviewed = base
        for path in products | tests:
            target = self.root / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(('SYNTHETIC qualified visit: ' + path + '\n').encode())
        self.commit()
        qualified = self.git('rev-parse', 'HEAD')
        files = {path: {'mode': '100644', 'sha256': hashlib.sha256((self.root / path).read_bytes()).hexdigest()}
                 for path in products | tests}
        return base, documents, {'source': qualified, 'files': files}

    def visit_verify(self, base, documents, pins, **arguments):
        # Isolate this snapshot boundary; the existing radial counterexamples above
        # independently require its qualified native correction in the real entry point.
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'verify_d56_radial_correction'), \
                patch.object(gate, 'D56_VISIT_BASE_SOURCE', base, create=True), \
                patch.object(gate, 'D56_VISIT_DOCUMENT_COMMIT', base, create=True), \
                patch.object(gate, 'D56_VISIT_DOCUMENTS', documents, create=True), \
                patch.object(gate, 'D56_VISIT_FIX', pins, create=True):
            return self.verify(purpose=gate.D56_PURPOSE, **arguments)

    def test_visit_qualification_admits_only_its_exact_snapshot_and_never_final(self):
        base, documents, pins = self.visit_fixture()
        self.assertEqual(self.reviewed, self.visit_verify(base, documents, pins))
        metadata = self.root / 'tools/verify_private_final_review.py'
        metadata.parent.mkdir(parents=True, exist_ok=True)
        metadata.write_text('# SYNTHETIC metadata-only consumer\n')
        self.commit()
        self.assertEqual(self.reviewed, self.visit_verify(base, documents, pins))
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                self.assertRaisesRegex(ValueError, 'SOURCE_CHANGED_AFTER_FINAL_VISA'):
            self.verify()

    def test_visit_missing_partial_or_widened_qualification_pins_refuse(self):
        base, documents, pins = self.visit_fixture()
        missing = copy.deepcopy(pins)
        missing['files'].pop(next(iter(missing['files'])))
        extra = copy.deepcopy(pins)
        extra['files']['app-ui/src/main/Unreviewed.kt'] = {'mode': '100644', 'sha256': 'a' * 64}
        mode = copy.deepcopy(pins)
        mode['files'][next(iter(mode['files']))]['mode'] = '100755'
        digest = copy.deepcopy(pins)
        digest['files'][next(iter(digest['files']))]['sha256'] = None
        for invalid in (None, {}, {'source': None, 'files': pins['files']}, missing, extra, mode, digest):
            with self.subTest(pins=invalid), self.assertRaisesRegex(ValueError, 'VISIT_FIX_NOT_QUALIFIED'):
                self.visit_verify(base, documents, invalid)

    def test_visit_qualification_must_be_a_real_commit_on_the_base_consumer_lineage(self):
        base, documents, pins = self.visit_fixture()
        tree = self.git('rev-parse', 'HEAD^{tree}')
        sibling = self.git('commit-tree', tree, '-p', base, '-m', 'SYNTHETIC unqualified sibling')
        orphan = self.git('commit-tree', tree, '-m', 'SYNTHETIC unrelated qualification')
        for source in ('f' * 40, tree, sibling, orphan, base):
            with self.subTest(source=source), self.assertRaises(ValueError):
                self.visit_verify(base, documents, {**pins, 'source': source})
        with self.assertRaisesRegex(ValueError, 'VISIT_ONLY_EXACT_SNAPSHOT_PATHS'):
            self.visit_verify(pins['source'], documents, pins)

    def test_visit_snapshot_rejects_neighbor_files_even_if_the_consumer_restores_them(self):
        base, documents, pins = self.visit_fixture()
        for path in ('app-ui/src/main/Unreviewed.kt', 'app-ui/build.gradle.kts',
                     'app-ui/src/main/res/values/unreviewed.xml',
                     'app-ui/src/test/kotlin/com/programmesport/adaptive/OtherVisitTest.kt'):
            target = self.root / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(b'SYNTHETIC unreviewed qualification neighbor\n')
            self.commit()
            changed_source = self.git('rev-parse', 'HEAD')
            target.unlink()
            self.commit()
            with self.subTest(path=path), self.assertRaisesRegex(ValueError, 'VISIT_ONLY_EXACT_SNAPSHOT_PATHS'):
                self.visit_verify(base, documents, {**pins, 'source': changed_source})

    def test_visit_qualified_and_consumer_blobs_modes_and_complete_delta_are_bound(self):
        base, documents, pins = self.visit_fixture()
        paths = ('app-ui/src/main/kotlin/com/programmesport/adaptive/Screens.kt',
                 'app-ui/src/test/kotlin/com/programmesport/adaptive/ExerciseEnglishNameTextTest.kt')
        for path in paths:
            target = self.root / path
            original = target.read_bytes()
            base_bytes = self.git('show', base + ':' + path).encode() + b'\n' if path in gate.D56_VISIT_PRODUCT_PATHS else None
            for mutation in ('bytes', 'mode', 'missing-delta'):
                if mutation == 'bytes': target.write_bytes(original + b'SYNTHETIC later edit\n')
                elif mutation == 'mode': target.chmod(0o755)
                elif base_bytes is None: target.unlink()
                else: target.write_bytes(base_bytes)
                self.commit()
                changed = self.git('rev-parse', 'HEAD')
                with self.subTest(path=path, mutation=mutation, actor='consumer'), self.assertRaises(ValueError):
                    self.visit_verify(base, documents, pins)
                target.write_bytes(original); target.chmod(0o644); self.commit()
                with self.subTest(path=path, mutation=mutation, actor='qualification'), self.assertRaises(ValueError):
                    self.visit_verify(base, documents, {**pins, 'source': changed})

    def test_visit_both_claude_documents_remain_the_original_bytes_at_qualification_and_consumption(self):
        base, documents, pins = self.visit_fixture()
        for path in documents:
            target = self.root / path
            original = target.read_bytes()
            target.write_bytes(original + b'SYNTHETIC changed directive\n')
            self.commit()
            changed = self.git('rev-parse', 'HEAD')
            with self.subTest(path=path, actor='consumer'), self.assertRaisesRegex(ValueError, 'VISIT_ORIGINAL_DOCUMENT_BYTES'):
                self.visit_verify(base, documents, pins)
            target.write_bytes(original); self.commit()
            with self.subTest(path=path, actor='qualification'), self.assertRaisesRegex(ValueError, 'VISIT_ORIGINAL_DOCUMENT_BYTES'):
                self.visit_verify(base, documents, {**pins, 'source': changed})

    def test_visit_whole_entry_point_keeps_the_independent_radial_guard(self):
        base, documents, pins = self.visit_fixture()
        with patch.object(gate, 'verify_d56_radial_correction', side_effect=ValueError('RADIAL_UNQUALIFIED')):
            # visit_verify isolates that guard, so exercise the real repository entry here.
            with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                    patch.object(gate, 'verify_d56_document'), \
                    patch.object(gate, 'D56_VISIT_BASE_SOURCE', base), \
                    patch.object(gate, 'D56_VISIT_DOCUMENT_COMMIT', base), \
                    patch.object(gate, 'D56_VISIT_DOCUMENTS', documents), \
                    patch.object(gate, 'D56_VISIT_FIX', pins), \
                    self.assertRaisesRegex(ValueError, 'RADIAL_UNQUALIFIED'):
                self.verify(purpose=gate.D56_PURPOSE)

    def d57_fixture(self):
        for path in gate.D57_PATHS:
            target = self.root / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text('SYNTHETIC base ' + path + '\n')
        self.commit()
        base = self.git('rev-parse', 'HEAD')
        files = {}
        for path in gate.D57_PATHS:
            target = self.root / path
            target.write_text('SYNTHETIC qualified ' + path + '\n')
            files[path] = {'mode': '100644', 'sha256': hashlib.sha256(target.read_bytes()).hexdigest()}
        self.commit()
        return base, {'source': self.git('rev-parse', 'HEAD'), 'files': files}

    def d57_verify(self, base, pins):
        with patch.object(gate, 'D57_BASE_SOURCE', base), patch.object(gate, 'D57_FIX', pins):
            return gate.verify_d57_correction(self.root, self.reviewed,
                self.git('rev-parse', 'HEAD'), list(gate.D57_PATHS))

    def test_d57_admits_only_exact_qualified_ancestor_and_keeps_unqualified_closed(self):
        base, pins = self.d57_fixture()
        self.d57_verify(base, pins)
        metadata = self.root / 'tools/verify_private_final_review.py'
        metadata.parent.mkdir(parents=True, exist_ok=True)
        metadata.write_text('SYNTHETIC metadata only\n')
        self.commit()
        self.d57_verify(base, pins)
        for bad in (None, {}, {**pins, 'files': {}}):
            with self.subTest(bad=bad), self.assertRaises(ValueError): self.d57_verify(base, bad)
        with self.assertRaisesRegex(ValueError, 'SOURCE_CHANGED_AFTER_FINAL_VISA'):
            with patch.object(gate, 'validate_received_review', return_value=self.reviewed): self.verify()

    def test_d57_rejects_unknown_nonancestor_and_neighbor_paths(self):
        base, pins = self.d57_fixture()
        tree = self.git('rev-parse', 'HEAD^{tree}')
        for source in ('f' * 40, tree, self.git('commit-tree', tree, '-p', base, '-m', 'sibling'),
                       self.git('commit-tree', tree, '-m', 'orphan')):
            with self.subTest(source=source), self.assertRaises(ValueError):
                self.d57_verify(base, {**pins, 'source': source})
        neighbor = self.root / 'app-ui/src/main/Unreviewed.kt'
        neighbor.parent.mkdir(parents=True, exist_ok=True)
        neighbor.write_text('SYNTHETIC unrelated production\n')
        self.commit()
        with self.assertRaisesRegex(ValueError, 'D57_ONLY_EXACT_SNAPSHOT_PATHS'): self.d57_verify(base, pins)

    def test_d57_rejects_consumer_and_qualification_blob_or_mode_changes(self):
        base, pins = self.d57_fixture()
        for path in sorted(gate.D57_PATHS)[:1] + sorted(gate.D57_PATHS)[-1:]:
            target = self.root / path
            original = target.read_bytes()
            for mutation in ('bytes', 'mode'):
                if mutation == 'bytes': target.write_bytes(original + b'SYNTHETIC later edit\n')
                else: target.chmod(0o755)
                self.commit(); changed = self.git('rev-parse', 'HEAD')
                with self.subTest(path=path, mutation=mutation), self.assertRaises(ValueError):
                    self.d57_verify(base, pins)
                target.write_bytes(original); target.chmod(0o644); self.commit()
                with self.assertRaises(ValueError): self.d57_verify(base, {**pins, 'source': changed})

    def d58_fixture(self, guide_moves=False, guide_base_mode=0o644, front_source_suffix=b''):
        if guide_moves:
            neighbor = self.root / 'proposals/pedagogy-packaging-reserve-20261102/guides/neighbor.json'
            neighbor.parent.mkdir(parents=True, exist_ok=True)
            neighbor.write_bytes(b'SYNTHETIC neighbor must remain\n')
        visit_base, visit_docs, visit_pins = self.visit_fixture()
        d57_base, d57_pins = self.d57_fixture()
        document = 'docs/DECISION-CLAUDE-D58-TON-DE-LIVRAISON.md'
        target = self.root / document
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(b'SYNTHETIC original D58 directive\n')
        self.commit()
        if guide_moves:
            for old in gate.D58_GUIDE_MOVES:
                path = self.root / old
                path.parent.mkdir(parents=True, exist_ok=True)
                original = ('SYNTHETIC original ' + old + '\n').encode()
                if old == 'proposals/pedagogy-packaging-reserve-20261102/guides/front_plank.json':
                    original = subprocess.check_output(['git', '-C', str(Path(__file__).resolve().parents[1]),
                        'show', 'fd20d8ac26cc9d35c2f5fa39f0e4876a84eb079b:' + old]) + front_source_suffix
                path.write_bytes(original)
                path.chmod(guide_base_mode)
            self.commit()
        base = self.git('rev-parse', 'HEAD')
        scope = frozenset({
            'app-ui/src/main/kotlin/com/programmesport/adaptive/Screens.kt',
            'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSync2027.kt',
            'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSyncReadablePageTest.kt',
            'app-ui/src/main/kotlin/com/programmesport/adaptive/ToneEntry.kt',
        })
        for path in scope:
            target = self.root / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes((target.read_bytes() if target.exists() else b'') + b'SYNTHETIC D58 tone\n')
        deleted = {}
        if guide_moves:
            for old, new in gate.D58_GUIDE_MOVES.items():
                origin, destination = self.root / old, self.root / new
                deleted[old] = {'mode': 'deleted', 'sha256': hashlib.sha256(origin.read_bytes()).hexdigest()}
                destination.parent.mkdir(parents=True, exist_ok=True)
                origin.rename(destination)
                if old == 'proposals/pedagogy-packaging-reserve-20261102/guides/front_plank.json':
                    raw = destination.read_bytes()
                    before = b'        "min": 0,\n        "max": 80'
                    self.assertEqual(1, raw.count(before))
                    destination.write_bytes(raw.replace(before, b'        "min": -40,\n        "max": 80'))
                destination.chmod(0o644)
            scope |= gate.D58_GUIDE_MOVES.keys() | gate.D58_GUIDE_MOVES.values()
        self.commit()
        pins = {'source': self.git('rev-parse', 'HEAD'), 'files': {
            path: deleted[path] if path in deleted else
            {'mode': '100644', 'sha256': hashlib.sha256((self.root / path).read_bytes()).hexdigest()}
            for path in scope}}
        return dict(visit_base=visit_base, visit_docs=visit_docs, visit_pins=visit_pins,
                    d57_base=d57_base, d57_pins=d57_pins, base=base, scope=scope, pins=pins,
                    documents={document: hashlib.sha256((self.root / document).read_bytes()).hexdigest()})

    def d58_verify(self, fixture, pins='recorded', repository=False):
        pins = fixture['pins'] if pins == 'recorded' else pins
        with patch.object(gate, 'D56_VISIT_BASE_SOURCE', fixture['visit_base']), \
                patch.object(gate, 'D56_VISIT_DOCUMENT_COMMIT', fixture['visit_base']), \
                patch.object(gate, 'D56_VISIT_DOCUMENTS', fixture['visit_docs']), \
                patch.object(gate, 'D56_VISIT_FIX', fixture['visit_pins']), \
                patch.object(gate, 'D57_BASE_SOURCE', fixture['d57_base']), \
                patch.object(gate, 'D57_FIX', fixture['d57_pins']), \
                patch.object(gate, 'D58_BASE_SOURCE', fixture['base']), \
                patch.object(gate, 'D58_DOCUMENT_COMMIT', fixture['base']), \
                patch.object(gate, 'D58_DOCUMENTS', fixture['documents']), \
                patch.object(gate, 'D58_PATHS', fixture['scope']), \
                patch.object(gate, 'D58_FIX', pins):
            consumer = self.git('rev-parse', 'HEAD')
            changed = self.git('diff', '--name-only', '--no-renames', self.reviewed, consumer).splitlines()
            if repository:
                return self.verify(purpose=gate.D56_PURPOSE)
            overlay = gate.verify_d58_correction(self.root, self.reviewed, consumer, changed)
            gate.verify_d56_visit_correction(self.root, self.reviewed, consumer, changed, overlay)
            gate.verify_d57_correction(self.root, self.reviewed, consumer, changed, overlay)
            return overlay

    def test_d58_exact_twelve_guide_moves_are_accepted_and_final_stays_strict(self):
        fixture = self.d58_fixture(guide_moves=True)
        self.assertEqual(12, len(gate.D58_GUIDE_MOVES))
        self.assertEqual(fixture['pins'], self.d58_verify(fixture))
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                self.assertRaisesRegex(ValueError, 'SOURCE_CHANGED_AFTER_FINAL_VISA'):
            self.verify()

    def test_d58_guide_moves_reject_resurrection_destination_bytes_and_modes_at_each_source(self):
        fixture = self.d58_fixture(guide_moves=True)
        old, new = next(iter(gate.D58_GUIDE_MOVES.items()))
        source, destination = self.root / old, self.root / new
        original = destination.read_bytes()
        for mutation in ('resurrect', 'bytes', 'mode'):
            if mutation == 'resurrect': source.write_bytes(original)
            elif mutation == 'bytes': destination.write_bytes(original + b'changed\n')
            else: destination.chmod(0o755)
            self.commit()
            invalid = self.git('rev-parse', 'HEAD')
            with self.subTest(mutation=mutation, actor='consumer'), self.assertRaises(ValueError):
                self.d58_verify(fixture)
            if source.exists(): source.unlink()
            destination.write_bytes(original); destination.chmod(0o644); self.commit()
            with self.subTest(mutation=mutation, actor='qualification'), self.assertRaises(ValueError):
                self.d58_verify(fixture, {**fixture['pins'], 'source': invalid})

    def test_d58_guide_moves_reject_false_base_hash_and_arbitrary_deleted_paths(self):
        fixture = self.d58_fixture(guide_moves=True)
        old, new = next(iter(gate.D58_GUIDE_MOVES.items()))
        for path, mode in ((old, 'deleted'), (new, 'deleted')):
            pins = copy.deepcopy(fixture['pins'])
            pins['files'][path] = {'mode': mode, 'sha256': '0' * 64}
            with self.subTest(path=path), self.assertRaises(ValueError):
                self.d58_verify(fixture, pins)
        # A neighbor deletion is not admitted even with a matching pinned hash.
        neighbor = 'proposals/pedagogy-packaging-reserve-20261102/guides/neighbor.json'
        target = self.root / neighbor
        neighbor_hash = hashlib.sha256(target.read_bytes()).hexdigest()
        target.unlink(); self.commit()
        pins = copy.deepcopy(fixture['pins'])
        pins['files'][neighbor] = {'mode': 'deleted', 'sha256': neighbor_hash}
        fixture['scope'] |= {neighbor}
        with self.assertRaises(ValueError):
            self.d58_verify(fixture, pins)
        # A destination cannot be omitted from the exact snapshot.
        pins = copy.deepcopy(fixture['pins'])
        del pins['files'][new]
        fixture['scope'] -= {neighbor, new}
        with self.assertRaises(ValueError):
            self.d58_verify(fixture, pins)

    def test_d58_guide_moves_require_regular_base_source_and_original_bytes(self):
        fixture = self.d58_fixture(guide_moves=True, guide_base_mode=0o755)
        with self.assertRaisesRegex(ValueError, 'FILE_MODE_DIFFERS'):
            self.d58_verify(fixture)

    def test_d58_guide_moves_require_original_base_bytes_even_when_both_pins_match(self):
        fixture = self.d58_fixture(guide_moves=True)
        old, new = next(iter(gate.D58_GUIDE_MOVES.items()))
        pins = copy.deepcopy(fixture['pins'])
        pins['files'][old]['sha256'] = pins['files'][new]['sha256'] = '0' * 64
        with self.assertRaises(ValueError):
            self.d58_verify(fixture, pins)

    def test_d58_front_plank_exception_is_the_only_literal_authorized_byte_pair(self):
        old = 'proposals/pedagogy-packaging-reserve-20261102/guides/front_plank.json'
        self.assertEqual({old: (
            '552d0b772edac51c4742ed30556b4450380e4428e4ec1e48bb4f2de79f8d3367',
            '5b6cd2f2e11b7034c5c9fb00ff8364460a935bb37a433f60f2551d96a551b64b',
        )}, gate.D58_GUIDE_MOVE_EXCEPTION)
        fixture = self.d58_fixture(guide_moves=True)
        self.assertEqual(fixture['pins'], self.d58_verify(fixture))
        self.assertEqual(gate.D58_GUIDE_MOVE_EXCEPTION[old][0], fixture['pins']['files'][old]['sha256'])
        self.assertEqual(gate.D58_GUIDE_MOVE_EXCEPTION[old][1],
                         fixture['pins']['files'][gate.D58_GUIDE_MOVES[old]]['sha256'])

    def test_d58_front_plank_minus_eighty_other_field_and_neighbor_exception_refuse_even_repinned(self):
        fixture = self.d58_fixture(guide_moves=True)
        old = 'proposals/pedagogy-packaging-reserve-20261102/guides/front_plank.json'
        destination = gate.D58_GUIDE_MOVES[old]
        path = self.root / destination
        original = path.read_bytes()
        for changed in (original.replace(b'"min": -40', b'"min": -80'),
                        original.replace(b'"max": 80', b'"max": 81')):
            path.write_bytes(changed); self.commit()
            pins = copy.deepcopy(fixture['pins'])
            pins['source'] = self.git('rev-parse', 'HEAD')
            pins['files'][destination]['sha256'] = hashlib.sha256(changed).hexdigest()
            with self.assertRaises(ValueError):
                self.d58_verify(fixture, pins)
            path.write_bytes(original); self.commit()
        neighbor = gate.D58_GUIDE_MOVES['proposals/pedagogy-packaging-reserve-20261102/guides/burpee.json']
        path = self.root / neighbor
        path.write_bytes(path.read_bytes() + b'exception for a neighbor\n'); self.commit()
        pins = copy.deepcopy(fixture['pins']); pins['source'] = self.git('rev-parse', 'HEAD')
        pins['files'][neighbor]['sha256'] = hashlib.sha256(path.read_bytes()).hexdigest()
        with self.assertRaises(ValueError):
            self.d58_verify(fixture, pins)

    def test_d58_front_plank_exception_cannot_relabel_an_altered_origin(self):
        fixture = self.d58_fixture(guide_moves=True, front_source_suffix=b'altered origin\n')
        with self.assertRaises(ValueError):
            self.d58_verify(fixture)

    def test_d58_overlay_requires_qualification_and_admits_exact_higher_consumer_only(self):
        fixture = self.d58_fixture()
        self.assertEqual(fixture['pins'], self.d58_verify(fixture))
        metadata = self.root / 'tools/verify_private_final_review.py'
        metadata.parent.mkdir(parents=True, exist_ok=True)
        metadata.write_bytes(b'SYNTHETIC metadata consumer\n'); self.commit()
        self.assertEqual(fixture['pins'], self.d58_verify(fixture))
        for invalid in (None, {}, {**fixture['pins'], 'files': {}}):
            with self.subTest(pins=invalid), self.assertRaisesRegex(ValueError, 'D58_FIX_NOT_QUALIFIED'):
                self.d58_verify(fixture, invalid)
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                self.assertRaisesRegex(ValueError, 'SOURCE_CHANGED_AFTER_FINAL_VISA'):
            self.verify()

    def test_d58_repository_entry_preserves_independent_radial_and_sdk_guards(self):
        fixture = self.d58_fixture()
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'verify_d56_radial_correction') as radial, \
                patch.object(gate, 'verify_d56_health_fixture') as sdk:
            self.assertEqual(self.reviewed, self.d58_verify(fixture, repository=True))
            self.assertEqual(fixture['pins'], radial.call_args.args[-1])
            self.assertEqual(fixture['pins'], sdk.call_args.args[-1])
            radial.side_effect = ValueError('RADIAL_NOT_QUALIFIED')
            with self.assertRaisesRegex(ValueError, 'RADIAL_NOT_QUALIFIED'):
                self.d58_verify(fixture, repository=True)
            radial.side_effect = None
            sdk.side_effect = ValueError('SDK_FIX_NOT_QUALIFIED')
            with self.assertRaisesRegex(ValueError, 'SDK_FIX_NOT_QUALIFIED'):
                self.d58_verify(fixture, repository=True)

    def test_d58_cannot_relabel_original_visit_or_d57_qualification_blobs(self):
        fixture = self.d58_fixture()
        for key in ('visit_pins', 'd57_pins'):
            pins = fixture[key]
            path = sorted(set(pins['files']) & fixture['scope'])[0]
            original = pins['files'][path]['sha256']
            pins['files'][path]['sha256'] = fixture['pins']['files'][path]['sha256']
            with self.subTest(original=key), self.assertRaises(ValueError):
                self.d58_verify(fixture)
            pins['files'][path]['sha256'] = original
        # Matching bytes on another commit still cannot replace the received lineage.
        tree = self.git('rev-parse', fixture['visit_pins']['source'] + '^{tree}')
        sibling = self.git('commit-tree', tree, '-p', fixture['visit_base'], '-m', 'unqualified visit sibling')
        fixture['visit_pins']['source'] = sibling
        with self.assertRaisesRegex(ValueError, 'D58_QUALIFIED_SOURCE_LINEAGE_DIFFERS'):
            self.d58_verify(fixture)

    def test_d58_source_and_scope_cannot_admit_siblings_missing_commits_or_extra_paths(self):
        fixture = self.d58_fixture()
        tree = self.git('rev-parse', 'HEAD^{tree}')
        for source in ('f' * 40, tree, self.git('commit-tree', tree, '-p', fixture['base'], '-m', 'sibling'),
                       self.git('commit-tree', tree, '-m', 'orphan')):
            with self.subTest(source=source), self.assertRaises(ValueError):
                self.d58_verify(fixture, {**fixture['pins'], 'source': source})
        extra = copy.deepcopy(fixture['pins'])
        extra['files']['app-ui/src/main/Unreviewed.kt'] = {'mode': '100644', 'sha256': 'f' * 64}
        with self.assertRaisesRegex(ValueError, 'D58_FIX_NOT_QUALIFIED'):
            self.d58_verify(fixture, extra)
        neighbor = self.root / 'app-ui/src/main/Unreviewed.kt'
        neighbor.write_bytes(b'SYNTHETIC unexpected neighbor\n'); self.commit()
        with self.assertRaisesRegex(ValueError, 'D58_ONLY_EXACT_SNAPSHOT_PATHS'):
            self.d58_verify(fixture)
        bad_qualification = self.git('rev-parse', 'HEAD')
        neighbor.unlink(); self.commit()
        with self.assertRaisesRegex(ValueError, 'D58_ONLY_EXACT_SNAPSHOT_PATHS'):
            self.d58_verify(fixture, {**fixture['pins'], 'source': bad_qualification})

    def test_d58_qualification_and_consumer_bytes_modes_and_literal_directive_are_bound(self):
        fixture = self.d58_fixture()
        for path in sorted(fixture['scope']):
            target = self.root / path
            original = target.read_bytes()
            for mutation in ('bytes', 'mode'):
                if mutation == 'bytes': target.write_bytes(original + b'SYNTHETIC extra edit\n')
                else: target.chmod(0o755)
                self.commit(); changed = self.git('rev-parse', 'HEAD')
                with self.subTest(path=path, mutation=mutation, actor='consumer'), self.assertRaises(ValueError):
                    self.d58_verify(fixture)
                target.write_bytes(original); target.chmod(0o644); self.commit()
                with self.subTest(path=path, mutation=mutation, actor='qualified'), self.assertRaises(ValueError):
                    self.d58_verify(fixture, {**fixture['pins'], 'source': changed})
        path = next(iter(fixture['documents']))
        target = self.root / path
        original = target.read_bytes()
        target.write_bytes(original + b'altered directive\n'); self.commit()
        with self.assertRaisesRegex(ValueError, 'D58_ORIGINAL_DOCUMENT_BYTES'):
            self.d58_verify(fixture)
        changed = self.git('rev-parse', 'HEAD')
        target.write_bytes(original); self.commit()
        with self.assertRaisesRegex(ValueError, 'D58_ORIGINAL_DOCUMENT_BYTES'):
            self.d58_verify(fixture, {**fixture['pins'], 'source': changed})

    def test_qualified_visit_and_d57_snapshots_cannot_disappear_by_full_rollback(self):
        base, documents, pins = self.visit_fixture()
        for path in gate.D56_VISIT_PATHS:
            target = self.root / path
            if path in gate.D56_VISIT_PRODUCT_PATHS:
                target.write_bytes(subprocess.check_output(['git', '-C', str(self.root), 'show', base + ':' + path]))
            else:
                target.unlink()
        self.commit()
        changed = self.git('diff', '--name-only', self.reviewed, 'HEAD').splitlines()
        self.assertFalse(set(changed) & gate.D56_VISIT_PATHS)
        with patch.object(gate, 'D56_VISIT_BASE_SOURCE', base), \
                patch.object(gate, 'D56_VISIT_DOCUMENT_COMMIT', base), \
                patch.object(gate, 'D56_VISIT_DOCUMENTS', documents), \
                patch.object(gate, 'D56_VISIT_FIX', pins), self.assertRaises(ValueError):
            gate.verify_d56_visit_correction(self.root, self.reviewed, self.git('rev-parse', 'HEAD'), changed)
        base, pins = self.d57_fixture()
        for path in gate.D57_PATHS:
            (self.root / path).unlink()
        self.commit()
        changed = self.git('diff', '--name-only', self.reviewed, 'HEAD').splitlines()
        self.assertFalse(set(changed) & gate.D57_PATHS)
        with patch.object(gate, 'D57_BASE_SOURCE', base), patch.object(gate, 'D57_FIX', pins), \
                self.assertRaises(ValueError):
            gate.verify_d57_correction(self.root, self.reviewed, self.git('rev-parse', 'HEAD'), changed)

    def test_d57_synthetic_captures_are_ten_literal_metadata_paths_only(self):
        expected = {'docs/evidence/d57-readable/synthetic-jvm-d57-' + state + '-' + theme + '.png'
                    for state in ('current', 'late', 'review', 'stopped', 'page') for theme in ('light', 'dark')}
        self.assertEqual(expected, gate.D57_CAPTURE_PATHS)
        self.assertTrue(expected <= gate.D56_CHAIN_PATHS)
        for path in ('docs/evidence/d57-readable/synthetic-jvm-d57-extra-light.png',
                     'docs/evidence/d57-readable/synthetic-jvm-d57-page-native.png',
                     'docs/evidence/d57-readable/manifest.json'):
            self.assertNotIn(path, gate.D56_CHAIN_PATHS)
        base, pins = self.d57_fixture()
        target = self.root / sorted(expected)[0]
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(b'SYNTHETIC metadata boundary only, not image validation'); self.commit()
        self.d57_verify(base, pins)

    def health_fixture(self, base_mode=0o644):
        path = self.root / 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupAuthenticationJourneyTest.kt'
        path.parent.mkdir(parents=True, exist_ok=True)
        original = b'// SYNTHETIC original v1 fixture\n'
        path.write_bytes(original)
        path.chmod(base_mode)
        self.commit()
        self.reviewed = self.git('rev-parse', 'HEAD')
        path.write_bytes(b'// SYNTHETIC qualified v2 fixture\n')
        path.chmod(0o644)
        self.commit()
        pins = {'source': self.git('rev-parse', 'HEAD'),
                'test_sha256': hashlib.sha256(path.read_bytes()).hexdigest()}
        return path, hashlib.sha256(original).hexdigest(), pins

    def health_verify(self, base, pins, **arguments):
        with patch.object(gate, 'validate_received_review', return_value=self.reviewed), \
                patch.object(gate, 'verify_d56_document'), \
                patch.object(gate, 'D56_SOURCE', self.reviewed), \
                patch.object(gate, 'D56_HEALTH_BASE_SHA256', base, create=True), \
                patch.object(gate, 'D56_HEALTH_FIX', pins, create=True):
            return self.verify(purpose=gate.D56_PURPOSE, **arguments)

    def test_health_fixture_admits_only_real_qualified_ancestor_and_never_final(self):
        _, base, pins = self.health_fixture()
        self.assertEqual(self.reviewed, self.health_verify(base, pins))
        metadata = self.root / 'tools/verify_private_final_review.py'
        metadata.parent.mkdir(parents=True, exist_ok=True)
        metadata.write_text('# SYNTHETIC metadata consumer\n')
        self.commit()
        self.assertEqual(self.reviewed, self.health_verify(base, pins))
        with self.assertRaisesRegex(ValueError, 'SOURCE_CHANGED_AFTER_FINAL_VISA'):
            with patch.object(gate, 'validate_received_review', return_value=self.reviewed):
                self.verify()

    def test_health_fixture_unqualified_or_changed_base_refuses(self):
        _, base, pins = self.health_fixture()
        for invalid in (None, {}, {'source': None, 'test_sha256': pins['test_sha256']}):
            with self.subTest(pins=invalid), self.assertRaises(ValueError):
                self.health_verify(base, invalid)
        with self.assertRaises(ValueError):
            self.health_verify('0' * 64, pins)

    def test_health_fixture_commit_lineage_and_qualified_blob_are_verified(self):
        path, base, pins = self.health_fixture()
        tree = self.git('rev-parse', 'HEAD^{tree}')
        sources = ('f' * 40, self.git('rev-parse', 'HEAD^{tree}'),
                   self.git('commit-tree', tree, '-p', self.reviewed, '-m', 'SYNTHETIC sibling'),
                   self.git('commit-tree', tree, '-m', 'SYNTHETIC orphan'), self.reviewed)
        for source in sources:
            with self.subTest(source=source), self.assertRaises(ValueError):
                self.health_verify(base, {**pins, 'source': source})
        # Matching the consumer pin cannot conceal different bytes at qualification.
        path.write_bytes(b'// SYNTHETIC later different bytes\n')
        self.commit()
        with self.assertRaises(ValueError):
            self.health_verify(base, {**pins, 'test_sha256': hashlib.sha256(path.read_bytes()).hexdigest()})

    def test_health_fixture_consumer_bytes_mode_and_neighbor_edits_refuse(self):
        path, base, pins = self.health_fixture()
        original = path.read_bytes()
        path.write_bytes(original + b'// extra edit\n')
        self.commit()
        with self.assertRaises(ValueError):
            self.health_verify(base, pins)
        path.write_bytes(original)
        path.chmod(0o755)
        self.commit()
        with self.assertRaises(ValueError):
            self.health_verify(base, pins)
        path.chmod(0o644)
        neighbor = path.with_name('OtherHealthJourneyTest.kt')
        neighbor.write_bytes(b'// SYNTHETIC unqualified neighbor\n')
        self.commit()
        with self.assertRaisesRegex(ValueError, 'PRODUCT_CHANGED_AFTER_D56'):
            self.health_verify(base, pins)

    def test_health_fixture_qualified_mode_and_wrong_ref_refuse(self):
        path, base, pins = self.health_fixture()
        path.chmod(0o755)
        self.commit()
        executable_source = self.git('rev-parse', 'HEAD')
        path.chmod(0o644)
        self.commit()
        with self.assertRaises(ValueError):
            self.health_verify(base, {**pins, 'source': executable_source})
        with self.assertRaisesRegex(ValueError, 'SINGLE_CONVERGENCE'):
            self.health_verify(base, pins, expected_ref='refs/heads/main')


    def test_health_fixture_reviewed_mode_and_source_must_be_exact(self):
        _, base, pins = self.health_fixture(base_mode=0o755)
        with self.assertRaisesRegex(ValueError, 'D56_HEALTH_TEST_MODE_DIFFERS'):
            self.health_verify(base, pins)
        with patch.object(gate, 'D56_HEALTH_FIX', pins), \
                self.assertRaisesRegex(ValueError, 'D56_HEALTH_REVIEWED_SOURCE_DIFFERS'):
            gate.verify_d56_health_fixture(self.root, self.reviewed, pins['source'], [gate.D56_HEALTH_TEST])


# The exact received D-56 comment is an input fixture, never a synthetic approval.
D56_REVIEW = json.loads('{"schema": 1, "status": "APPROVED_WITH_CONDITIONS", "reviewer": "Claude", "scope": "PREVIEW_ACCEPTANCE_BUILD", "reviewed_source_sha": "72192b951a17f6c86569715feb5cdf235a566bbc", "critical_deviations_resolved": false, "review_url": "https://github.com/paulhug/programme-sport/pull/285#issuecomment-6692258360", "review_comment": {"id": 6692258360, "user": {"login": "paulhug"}, "issue_url": "https://api.github.com/repos/paulhug/programme-sport/issues/285", "html_url": "https://github.com/paulhug/programme-sport/pull/285#issuecomment-6692258360", "body": "Claude, r\\u00e9ponse \\u00e0 `6690893828` sur l\'admission de la Preview de recette (D-56, pr\\u00e9cisions). Fichier `docs/VISA-FINAL-CLAUDE-V1.md`, `ccr-e2418d86-xcakap` @ `2c467e3856f2af9f02cef788576b7c7e9081fe21`, documentation seule.\\n\\n**SHA complet vis\\u00e9 : `72192b951a17f6c86569715feb5cdf235a566bbc`.**\\n\\n1. **Construction et signature de la Preview de recette : autoris\\u00e9es** sur ce SHA, en priv\\u00e9, avec la signature historique Preview. C\'est un visa de **construction**. Le visa **d\\u00e9finitif de livraison** viendra apr\\u00e8s la recette du propri\\u00e9taire, sur ce SHA ou sur le SHA corrig\\u00e9.\\n2. **La suite compl\\u00e8te unique est acquise** (6 621 / 6 618). Les 3 \\u00e9checs `BenchmarkHealth*JourneyTest` attendent le panneau masqu\\u00e9 par D-51 bis : **non bloquants.** Les d\\u00e9sactiver en un commit, avec la mention \\u00ab D-51 bis, V2 \\u00bb, sans les supprimer. **Pas de seconde suite compl\\u00e8te** : le workflow Preview r\\u00e9utilise ce r\\u00e9sultat.\\n3. **Restauration D20 \\u2192 Preview** : le protocole de Root (#347 `6692109543`) est approuv\\u00e9. Un \\u00e9mulateur neuf s\\u00e9par\\u00e9, un code de test sur lui seul, des donn\\u00e9es synth\\u00e9tiques. Aucun appareil existant n\'est modifi\\u00e9.\\n\\nEnsuite : Preview sur l\'\\u00e9mulateur, puis sur le S21+, puis la recette de 20 min du propri\\u00e9taire.\\n\\n---\\n_Generated by [Claude Code](https://claude.ai/code)_"}, "review_body_sha256": "67b7e2a253e2e8e0f601486cc8f96f24548ea2d5dc74f33001cc2357631a3041", "approval_excerpt": "Construction et signature de la Preview de recette : autoris\\u00e9es", "decision_document": {"commit": "2c467e3856f2af9f02cef788576b7c7e9081fe21", "path": "docs/VISA-FINAL-CLAUDE-V1.md", "sha256": "5e6fc72cb0c84d41da4e9a02174dbe1462737dc069af37677001d39ba502a99d"}, "delivery_conditions": [{"condition": "full_once_on_reviewed_source", "status": "PASSED"}, {"condition": "preview_avd_s21_and_d20_journal_restore", "status": "PENDING"}, {"condition": "owner_preview_acceptance_20_minutes", "status": "PENDING"}]}')


class D56PreviewAcceptanceTest(unittest.TestCase):
    def test_health_pins_match_the_real_qualified_git_blobs_and_consumer_lineage(self):
        root = Path(__file__).resolve().parents[1]
        # Real Git objects supplement the synthetic boundary cases above.
        if not (root / '.git').exists():
            self.skipTest('Git worktree required for real qualification objects')
        consumer = subprocess.check_output(['git', '-C', str(root), 'rev-parse', 'HEAD'], text=True).strip()
        # Keep the received owner-thread fix independently pinned. D-58 later changes
        # its visible backup result; only the fully verified overlay may replace that blob.
        gate.verify_d56_health_fixture(root, gate.D56_SOURCE, gate.D56_HEALTH_FIX['source'],
                                       [gate.D56_HEALTH_TEST])
        changed = subprocess.check_output(['git', '-C', str(root), 'diff', '--name-only', '--no-renames',
                                           gate.D56_SOURCE, consumer], text=True).splitlines()
        overlay = gate.verify_d58_correction(root, gate.D56_SOURCE, consumer, changed)
        gate.verify_d56_health_fixture(root, gate.D56_SOURCE, consumer, [gate.D56_HEALTH_TEST], overlay)

    def test_real_visit_documents_are_literal_received_bytes_without_a_new_final_visa(self):
        root = Path(__file__).resolve().parents[1]
        consumer = subprocess.check_output(['git', '-C', str(root), 'rev-parse', 'HEAD'], text=True).strip()
        gate.verify_d56_visit_documents(root, consumer)
        self.assertEqual(8, len(gate.D56_VISIT_PRODUCT_PATHS))
        self.assertEqual(6, len(gate.D56_VISIT_TEST_PATHS))
        self.assertNotIn('app-ui/build.gradle.kts', gate.D56_VISIT_PATHS)
        self.assertEqual('72192b951a17f6c86569715feb5cdf235a566bbc', gate.D56_SOURCE)
        with self.assertRaisesRegex(ValueError, 'FINAL_CLAUDE_VISA_NOT_RECEIVED'):
            gate.validate_received_review(D56_REVIEW)

    def test_real_d57_pins_bind_the_received_final_fifteen_blobs_and_current_lineage(self):
        root = Path(__file__).resolve().parents[1]
        consumer = subprocess.check_output(['git', '-C', str(root), 'rev-parse', 'HEAD'], text=True).strip()
        self.assertEqual('77836ecdb947c9275d987dce882a1e0007357110', gate.D57_FIX['source'])
        self.assertEqual(15, len(gate.D57_FIX['files']))
        # Pin the original received qualification, not later D-58 consumer text.
        # The repository entry point separately requires a qualified overlay for that text.
        qualified = gate.D57_FIX['source']
        gate.verify_d57_correction(root, gate.D56_SOURCE, qualified, list(gate.D57_PATHS))
        self.assertEqual(0, subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor',
                                            qualified, consumer], stdout=subprocess.DEVNULL).returncode)

    def test_real_d58_authority_is_bound_to_the_received_s21_review(self):
        root = Path(__file__).resolve().parents[1]
        self.assertEqual('39299cf73d0cfddcd0326637108e0096bcdc9c40', gate.D58_DOCUMENT_COMMIT)
        self.assertEqual({'docs/DECISION-CLAUDE-D58-TON-DE-LIVRAISON.md'}, set(gate.D58_DOCUMENTS))
        for path, digest in gate.D58_DOCUMENTS.items():
            self.assertEqual(digest, gate.d56_visit_digest(root, gate.D58_DOCUMENT_COMMIT, path))

    def test_only_the_three_authorized_ignore_patches_are_admitted(self):
        for path, method in gate.D51_TEST_IGNORES.items():
            original = subprocess.check_output(['git', '-C', str(Path(__file__).resolve().parents[1]),
                                               'show', gate.D56_SOURCE + ':' + path])
            permitted = original.replace(b'import org.junit.Rule\n', b'import org.junit.Ignore\nimport org.junit.Rule\n', 1)
            needle = ('    @Test fun ' + method + '()').encode()
            permitted = permitted.replace(needle, b'    @Ignore("D-51 bis, V2")\n' + needle, 1)
            gate.validate_d51_test_ignore(original, permitted, method)
            for changed in (permitted + b'// unrelated edit\n',
                            permitted.replace(b'D-51 bis, V2', b'arbitrary reason'),
                            permitted.replace(needle, needle.replace(method.encode(), b'otherMethod')),
                            permitted.replace(b'    @Ignore("D-51 bis, V2")\n', b'')):
                with self.subTest(path=path), self.assertRaises(ValueError):
                    gate.validate_d51_test_ignore(original, changed, method)

    def test_old_delivery_scope_is_not_a_construction_approval(self):
        review = copy.deepcopy(D56_REVIEW)
        review['scope'] = 'FINAL_PRIVATE_DELIVERY'
        with self.assertRaisesRegex(ValueError, 'D56_REVIEWER_AND_SCOPE_REQUIRED'):
            gate.validate_received_review(review, purpose='d56-preview-acceptance')

    def test_delta_watcher_policy_paths_are_literal_and_product_paths_remain_excluded(self):
        self.assertIn('tools/ci_gradle_watch.py', gate.D56_CHAIN_PATHS)
        self.assertIn('tools/ci-test-observer.gradle', gate.D56_CHAIN_PATHS)
        self.assertNotIn('app-ui/build.gradle.kts', gate.D56_CHAIN_PATHS)
        self.assertNotIn('tools/unrelated.py', gate.D56_CHAIN_PATHS)

    def test_real_pinned_document_is_unchanged_and_identifies_full_source(self):
        root = Path(__file__).resolve().parents[1]
        gate.verify_d56_document(root)
        original = (root / D56_REVIEW['decision_document']['path']).read_bytes()
        with tempfile.TemporaryDirectory() as directory:
            changed = Path(directory) / D56_REVIEW['decision_document']['path']
            changed.parent.mkdir(parents=True)
            changed.write_bytes(original + b'changed decision\n')
            with patch.object(subprocess, 'check_output', return_value=original), \
                    self.assertRaisesRegex(ValueError, 'D56_COMMITTED_DECISION_DIFFERS'):
                gate.verify_d56_document(directory)

    def test_real_conditional_review_admits_only_explicit_preview_construction(self):
        self.assertEqual(D56_REVIEW['reviewed_source_sha'], gate.validate_received_review(
            copy.deepcopy(D56_REVIEW), purpose='d56-preview-acceptance'))
        with self.assertRaisesRegex(ValueError, 'FINAL_CLAUDE_VISA_NOT_RECEIVED'):
            gate.validate_received_review(D56_REVIEW)
        with_evidence = copy.deepcopy(D56_REVIEW)
        # The test-evidence importer independently validates this separate attestation.
        with_evidence['delivery_conditions'][0]['evidence'] = {'origin': 'local'}
        self.assertEqual(D56_REVIEW['reviewed_source_sha'], gate.validate_received_review(
            with_evidence, purpose='d56-preview-acceptance'))

    def test_pending_full_and_claimed_final_status_cannot_authorize_d56_preview(self):
        for change in ('pending-full', 'claimed-final', 'claimed-critical-resolved', 'changed-source', 'changed-document', 'changed-comment'):
            review=copy.deepcopy(D56_REVIEW)
            if change=='pending-full': review['delivery_conditions'][0]['status']='RUNNING'
            elif change=='claimed-final': review['status']='APPROVED'
            elif change=='claimed-critical-resolved': review['critical_deviations_resolved']=True
            elif change=='changed-source': review['reviewed_source_sha']='b'*40
            elif change=='changed-document': review['decision_document']['commit']='b'*40
            else:
                review['review_comment']['body']+=' Altered.'
                review['review_body_sha256']=hashlib.sha256(review['review_comment']['body'].encode()).hexdigest()
            with self.subTest(change=change), self.assertRaises(ValueError):
                gate.validate_received_review(review,purpose='d56-preview-acceptance')

    def test_changed_author_comment_id_or_condition_cannot_authorize(self):
        for field in ('author','id','condition','hash'):
            review=copy.deepcopy(D56_REVIEW)
            if field=='author': review['review_comment']['user']['login']='someone-else'
            elif field=='id': review['review_comment']['id']+=1
            elif field=='condition': review['delivery_conditions'][2]['condition']='skip-owner-recipe'
            else: review['review_body_sha256']='0'*64
            with self.subTest(field=field), self.assertRaises(ValueError):
                gate.validate_received_review(review,purpose='d56-preview-acceptance')

    def test_unknown_purpose_cannot_relax_final_review(self):
        with self.assertRaises(ValueError):
            gate.validate_received_review(D56_REVIEW,purpose='arbitrary')


if __name__ == '__main__':
    unittest.main()
