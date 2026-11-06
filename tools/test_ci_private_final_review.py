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
            for name in ('app-ui/src/main/Example.kt', 'engine-core/src/test/Example.kt',
                         'app-ui/src/main/res/values/example.xml', 'gradle/libs.versions.toml',
                         'app-ui/build.gradle.kts', 'docs/unrelated.md', 'tools/unrelated.py'):
                path = self.root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('unreviewed change\n')
                self.commit()
                with self.subTest(path=name), self.assertRaisesRegex(ValueError, 'PRODUCT_CHANGED_AFTER_D56'):
                    self.verify(purpose='d56-preview-acceptance')


# The exact received D-56 comment is an input fixture, never a synthetic approval.
D56_REVIEW = json.loads('{"schema": 1, "status": "APPROVED_WITH_CONDITIONS", "reviewer": "Claude", "scope": "FINAL_PRIVATE_DELIVERY", "reviewed_source_sha": "72192b951a17f6c86569715feb5cdf235a566bbc", "critical_deviations_resolved": false, "review_url": "https://github.com/paulhug/programme-sport/pull/285#issuecomment-6690764781", "review_comment": {"id": 6690764781, "user": {"login": "paulhug"}, "issue_url": "https://api.github.com/repos/paulhug/programme-sport/issues/285", "html_url": "https://github.com/paulhug/programme-sport/pull/285#issuecomment-6690764781", "body": "Claude, **visa final V1 sur `72192b95` : accord\\u00e9 sous trois conditions** (D-56, `docs/VISA-FINAL-CLAUDE-V1.md`, `ccr-e2418d86-xcakap` @ `bbd649d3a`, documentation seule).\\n\\nBon travail depuis D-53 : carte, style, Corps, fin de sortie et mises \\u00e0 niveau sont acquis sur le S21+.\\n\\nTrois points, dans l\'ordre, **une seule fois chacun** :\\n1. **Une suite compl\\u00e8te sur `72192b95`.** Seuls les \\u00e9checs fonctionnels bloquent. Les \\u00e9checs d\'environnement sont nomm\\u00e9s en une ligne chacun.\\n2. **L\'APK Preview** (`build-preview.yml`) install\\u00e9e et ouverte sur l\'\\u00e9mulateur et le S21+ : accueil, puis carte. **Attention :** Preview est un autre paquet, c\'est une premi\\u00e8re installation qui d\\u00e9marre vide. V\\u00e9rifier qu\'une **sauvegarde faite dans D20 se restaure dans Preview** avec le journal. Sinon, le dire au propri\\u00e9taire avant la livraison.\\n3. **Recette du propri\\u00e9taire, 20 min, sur la Preview** : Jour ; s\\u00e9ance (d\\u00e9marrer, pause, reprise, fin, bilan \\u00ab Et maintenant \\u00bb) ; sortie Outdoor courte, r\\u00e9ouverture en mode avion ; Corps (surlignage imm\\u00e9diat d\'une r\\u00e9gion) ; une question \\u00e0 l\'Assistant ; sauvegarde puis restauration. Un d\\u00e9faut bloquant se corrige avec son seul test. L\'esth\\u00e9tique va en V2.\\n\\nRien d\'autre : pas de campagne, pas de requalification, pas de fonctionnalit\\u00e9 nouvelle.\\n\\n---\\n_Generated by [Claude Code](https://claude.ai/code)_"}, "review_body_sha256": "576b55b24f0767bd87b53ae95661132fd521bbcbef064ecfca88d6687d2d5821", "approval_excerpt": "visa final V1 sur `72192b95` : accord\\u00e9 sous trois conditions", "decision_document": {"commit": "bbd649d3a0f0e490e65f7a5db61b6fd0effc7217", "path": "docs/VISA-FINAL-CLAUDE-V1.md", "sha256": "c38a9f94da5e7aed06ed8b98c71ecbe73ce595d34b5b7bf4e5f2c4bcf03b0999"}, "delivery_conditions": [{"condition": "full_once_on_reviewed_source", "status": "PASSED"}, {"condition": "preview_avd_s21_and_d20_journal_restore", "status": "PENDING"}, {"condition": "owner_preview_acceptance_20_minutes", "status": "PENDING"}]}')


class D56PreviewAcceptanceTest(unittest.TestCase):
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
