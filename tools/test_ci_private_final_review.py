"""Synthetic counterexamples for the real private-delivery admission failure."""
import copy
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest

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


if __name__ == '__main__':
    unittest.main()
