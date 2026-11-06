#!/usr/bin/env python3
"""Validate the received final Claude visa for the single private convergence.

This checks a previously received GitHub comment; it does not invent a visa or
claim a new remote authentication. Source, scope and exact received bytes stay
reviewable together. Final delivery stays strict by default; the explicit D-56
purpose admits only the prerequisite Preview for acceptance, never final delivery.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess

BRANCH = "refs/heads/codex/convergence-experience-20261102"
RECEIPT = "docs/evidence/private-final/claude-review.json"
PR_URL = "https://github.com/paulhug/programme-sport/pull/285"
ISSUE_URL = "https://api.github.com/repos/paulhug/programme-sport/issues/285"
FINAL_PURPOSE = "final-private-delivery"
D56_PURPOSE = "d56-preview-acceptance"
D56_SOURCE = "72192b951a17f6c86569715feb5cdf235a566bbc"
# Genuine focused native red/green received by Root; this does not relabel the Source S Full.
D56_RADIAL_FIX = {
    'source': '91869fcc0abfa6620825205153e533d3e7e67ee0',
    'base_shell_sha256': 'f5b607885fd0fde52a71c5dabe33aa309c5b44d7007bc00043f62f865cc53ee2',
    'shell_sha256': '17a99dc80eb9b795bc212e3cea9eda82cb4f8993566c963de120c81dbcc8c0db',
    'test_sha256': 'b33b93e054f237dd75a1408e7fff3be5da20ef57e583bcc0884b28eb6a8f3b89',
}
D56_RADIAL_SHELL = "app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt"
D56_RADIAL_TEST = "app-ui/src/test/kotlin/com/programmesport/adaptive/RadialMenuFirstFrameTest.kt"
D56_RADIAL_PATHS = frozenset({D56_RADIAL_SHELL, D56_RADIAL_TEST})
# Qualified with the official Samsung SDK; CI105 supplies the original red.
# The focused local green does not relabel or rerun the Source S Full.
D56_HEALTH_FIX = {
    'source': '8e760c68260bde6bf54a18ec3634c9af7d3d7959',
    'test_sha256': 'c03a7ac62bc22b02bcb8991affd3d095aea4cbe7abae031ff46c273c1df91ef5',
}
D56_HEALTH_TEST = "app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupAuthenticationJourneyTest.kt"
D56_HEALTH_BASE_SHA256 = "b87c7421e6e38456591a05a1a9565a7e1e339cb2dc1f2abd9056b9452e30c863"
# Claude's six text/navigation corrections, separate from D-56's original Full.
# Root must supply real qualification pins only after the focused tests on Q pass.
D56_VISIT_BASE_SOURCE = "1976de8bf808932945b1608df54ca2495c1b3641"
D56_VISIT_FIX = None
D56_VISIT_PRODUCT_PATHS = frozenset({
    "app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/SettingsScreen.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/DigitalBody2027.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/Chapters2027.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/ProductComponents.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/Screens.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseDetails.kt",
})
D56_VISIT_TEST_PATHS = frozenset({
    "app-ui/src/test/kotlin/com/programmesport/adaptive/SettingsNavigationPresenceJourneyTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/TrainingSpaceTabsTextTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodyVisitTextTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/ChaptersCopyTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/ProductRowOverflowFadeTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/ExerciseEnglishNameTextTest.kt",
})
D56_VISIT_PATHS = D56_VISIT_PRODUCT_PATHS | D56_VISIT_TEST_PATHS
D56_VISIT_DOCUMENT_COMMIT = "da609aba20e8ee2046fea8f5b4b0f73de141c17a"
D56_VISIT_DOCUMENTS = {
    "docs/REVUE-CLAUDE-VISITE-V1.md": "a7517130ac2a21200e59a9acaa82ad0e03049bdf92f593ff50a0a4fe7d10504e",
    "docs/BRIEF-SECURITE-INDEPENDANTE-V1.md": "b7c66435bd971083183ae224b041c3e9d6f6c0279bf51d3e65796dfa5fedd676",
}
D56_BODY_SHA256 = "67b7e2a253e2e8e0f601486cc8f96f24548ea2d5dc74f33001cc2357631a3041"
D56_DOCUMENT = {
    "commit": "2c467e3856f2af9f02cef788576b7c7e9081fe21",
    "path": "docs/VISA-FINAL-CLAUDE-V1.md",
    "sha256": "5e6fc72cb0c84d41da4e9a02174dbe1462737dc069af37677001d39ba502a99d",
}
D51_TEST_IGNORES = {
    "app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkHealthAccessibilityJourneyTest.kt": "ambiguousCoursesLeaveManualResultReachableAndPreservedAtLargeDark360",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkHealthJourneyTest.kt": "lateMeasuresRequireAnExplicitUseAndNeverReplaceManualOrCorrectedInput",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkHealthPersistenceJourneyTest.kt": "explicitlyConfirmedFractionalHealthDistanceSurvivesRealJournalCloseAndReopen",
}
D56_CONDITIONS = [
    {"condition": "full_once_on_reviewed_source", "status": "PASSED"},
    {"condition": "preview_avd_s21_and_d20_journal_restore", "status": "PENDING"},
    {"condition": "owner_preview_acceptance_20_minutes", "status": "PENDING"},
]
# Literal admission changes and exactly the three D51bis test annotations approved
# by Claude. All other product/test/resource/dependency blobs remain unchanged.
D56_CHAIN_PATHS = frozenset({
    RECEIPT, D56_DOCUMENT["path"], "docs/DIRECTION-CLAUDE.md",
    "tools/verify_private_final_review.py", "tools/test_ci_private_final_review.py",
    "tools/preview_test_receipt.py", "tools/test_ci_gradle_watch.py",
    "tools/ci_gradle_watch.py", "tools/ci-test-observer.gradle",
    "tools/check_preview_pipeline.py", "tools/test_ci_preview_pipeline.py",
    "tools/test_ci_preview_syntax.py",
    "tools/check_compose_imports.py", "tools/test_check_compose_imports.py",
    "tools/check_sealed_when.py", "tools/test_check_sealed_when.py",
    "tools/v2/quality/registry.json",
    "tools/v2/quality/gate.py", "tools/v2/quality/test_gate.py",
    "tools/audit_apk_security.py", "tools/test_merged_manifest.py",
    ".github/workflows/build-preview.yml",
    *D56_VISIT_DOCUMENTS,
    *D51_TEST_IGNORES,
})


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def validate_received_review(review, purpose=FINAL_PURPOSE):
    if purpose == D56_PURPOSE:
        return validate_d56_preview_review(review)
    require(purpose == FINAL_PURPOSE, "UNKNOWN_REVIEW_PURPOSE")
    require(isinstance(review, dict), "FINAL_REVIEW_OBJECT_REQUIRED")
    require(review.get("schema") == 1, "FINAL_REVIEW_SCHEMA_REQUIRED")
    require(review.get("status") == "APPROVED", "FINAL_CLAUDE_VISA_NOT_RECEIVED")
    require(review.get("reviewer") == "Claude", "CLAUDE_REVIEWER_REQUIRED")
    require(review.get("scope") == "FINAL_PRIVATE_DELIVERY", "FINAL_DELIVERY_SCOPE_REQUIRED")
    require(review.get("critical_deviations_resolved") is True, "CRITICAL_DEVIATIONS_REMAIN")
    source = review.get("reviewed_source_sha")
    require(isinstance(source, str) and re.fullmatch(r"[0-9a-f]{40}", source), "EXACT_REVIEWED_SOURCE_REQUIRED")
    comment = review.get("review_comment")
    require(isinstance(comment, dict), "RECEIVED_GITHUB_COMMENT_REQUIRED")
    identifier = comment.get("id")
    require(type(identifier) is int and identifier > 0, "GITHUB_COMMENT_ID_REQUIRED")
    url = PR_URL + "#issuecomment-" + str(identifier)
    require(review.get("review_url") == url and comment.get("html_url") == url,
            "FINAL_REVIEW_MUST_BELONG_TO_PR285")
    require(comment.get("issue_url") == ISSUE_URL, "RECEIVED_COMMENT_ISSUE_DIFFERS")
    require(isinstance(comment.get("user"), dict) and comment["user"].get("login") == "paulhug",
            "RECEIVED_COMMENT_AUTHOR_DIFFERS")
    body = comment.get("body")
    require(isinstance(body, str) and 0 < len(body.encode("utf-8")) <= 65536,
            "RECEIVED_COMMENT_BODY_REQUIRED")
    require(hashlib.sha256(body.encode("utf-8")).hexdigest() == review.get("review_body_sha256"),
            "RECEIVED_COMMENT_BYTES_DIFFER")
    require(source in body, "REVIEW_COMMENT_MUST_IDENTIFY_EXACT_SOURCE")
    excerpt = review.get("approval_excerpt")
    require(isinstance(excerpt, str) and 0 < len(excerpt) <= 1000 and excerpt in body,
            "EXACT_FINAL_APPROVAL_EXCERPT_REQUIRED")
    # This is the recorded reviewer's decision, not a scope inferred from passing
    # tests or an intermediate UX visa. The full comment remains the evidence.
    require(comment.get("id") not in (6599996892, 6605778181),
            "CW068_CW069_ARE_NOT_FINAL_DELIVERY_VISAS")
    return source


def validate_d56_preview_review(review):
    """The genuine conditional decision permits its prerequisite Preview, not final delivery."""
    require(isinstance(review, dict) and review.get("schema") == 1, "D56_REVIEW_REQUIRED")
    require(review.get("status") == "APPROVED_WITH_CONDITIONS" and
            review.get("critical_deviations_resolved") is False, "D56_IS_NOT_A_FINAL_VISA")
    require(review.get("reviewer") == "Claude" and review.get("scope") == "PREVIEW_ACCEPTANCE_BUILD",
            "D56_REVIEWER_AND_SCOPE_REQUIRED")
    require(review.get("reviewed_source_sha") == D56_SOURCE, "D56_REVIEWED_SOURCE_DIFFERS")
    require(review.get("decision_document") == D56_DOCUMENT, "D56_DECISION_DOCUMENT_DIFFERS")
    conditions = review.get("delivery_conditions")
    require(isinstance(conditions, list) and len(conditions) == 3 and
            all(isinstance(c, dict) and {k: c.get(k) for k in ("condition", "status")} == expected and
                set(c) <= ({"condition", "status", "evidence"} if i == 0 else {"condition", "status"})
                for i, (c, expected) in enumerate(zip(conditions, D56_CONDITIONS))),
            "D56_FULL_NOT_PASSED_OR_CONDITIONS_CHANGED")
    comment = review.get("review_comment")
    require(isinstance(comment, dict), "D56_RECEIVED_COMMENT_REQUIRED")
    url = PR_URL + "#issuecomment-6692258360"
    require(type(comment.get("id")) is int and comment["id"] == 6692258360 and review.get("review_url") == url and
            comment.get("html_url") == url and comment.get("issue_url") == ISSUE_URL and
            isinstance(comment.get("user"), dict) and comment["user"].get("login") == "paulhug",
            "D56_COMMENT_IDENTITY_DIFFERS")
    body = comment.get("body")
    require(isinstance(body, str) and hashlib.sha256(body.encode("utf-8")).hexdigest() ==
            review.get("review_body_sha256") == D56_BODY_SHA256, "D56_ORIGINAL_COMMENT_BYTES_REQUIRED")
    require(D56_SOURCE in body, "D56_COMMENT_MUST_IDENTIFY_EXACT_SOURCE")
    excerpt = review.get("approval_excerpt")
    require(isinstance(excerpt, str) and 0 < len(excerpt) <= 1000 and excerpt in body,
            "D56_EXACT_CONDITIONAL_EXCERPT_REQUIRED")
    return D56_SOURCE


def verify_d56_document(root):
    original = subprocess.check_output(["git", "-C", str(root), "show",
                                        D56_DOCUMENT["commit"] + ":" + D56_DOCUMENT["path"]])
    current = (Path(root) / D56_DOCUMENT["path"]).read_bytes()
    require(hashlib.sha256(original).hexdigest() == D56_DOCUMENT["sha256"] and current == original and
            D56_SOURCE.encode() in original, "D56_COMMITTED_DECISION_DIFFERS")


def validate_d51_test_ignore(original, current, method):
    """Only the import and one exact Ignore annotation approved by D51bis may differ."""
    import_line = b"import org.junit.Rule\n"
    test_line = ("    @Test fun " + method + "()").encode()
    require(original.count(import_line) == 1 and original.count(test_line) == 1,
            "D51_REVIEWED_TEST_SHAPE_DIFFERS")
    permitted = original.replace(import_line, b"import org.junit.Ignore\n" + import_line, 1)
    permitted = permitted.replace(test_line, b'    @Ignore("D-51 bis, V2")\n' + test_line, 1)
    require(current == permitted, "D51_ONLY_EXACT_APPROVED_IGNORE_ALLOWED")


def verify_d51_test_ignores(root, reviewed, expected_source, changed):
    for path in set(changed) & D51_TEST_IGNORES.keys():
        contents = []
        modes = []
        for source in (reviewed, expected_source):
            contents.append(subprocess.check_output(["git", "-C", str(root), "show", source + ":" + path]))
            modes.append(subprocess.check_output(["git", "-C", str(root), "ls-tree", source, "--", path]).split()[0])
        require(modes == [b"100644", b"100644"], "D51_TEST_FILE_MODE_DIFFERS")
        validate_d51_test_ignore(*contents, D51_TEST_IGNORES[path])


def verify_d56_radial_correction(root, reviewed, expected_source, changed):
    paths = set(changed) & D56_RADIAL_PATHS
    if not paths:
        return
    require(paths == D56_RADIAL_PATHS, "D56_RADIAL_PRODUCTION_AND_TEST_REQUIRED")
    pins = D56_RADIAL_FIX
    require(isinstance(pins, dict) and set(pins) == {
        'source', 'base_shell_sha256', 'shell_sha256', 'test_sha256'} and
        isinstance(pins.get('source'), str) and re.fullmatch('[0-9a-f]{40}', pins['source']) and
        all(isinstance(pins.get(key), str) and re.fullmatch('[0-9a-f]{64}', pins[key])
            for key in ('base_shell_sha256', 'shell_sha256', 'test_sha256')),
        "D56_RADIAL_FIX_NOT_QUALIFIED")
    qualified = pins['source']
    kind = subprocess.run(['git', '-C', str(root), 'cat-file', '-t', qualified],
                          stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    require(kind.returncode == 0 and kind.stdout.strip() == b'commit',
            "D56_RADIAL_QUALIFIED_COMMIT_REQUIRED")
    for ancestor, descendant in ((reviewed, qualified), (qualified, expected_source)):
        lineage = subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor', ancestor, descendant],
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        require(lineage.returncode == 0, "D56_RADIAL_QUALIFIED_SOURCE_LINEAGE_DIFFERS")

    def entry(source, path):
        return subprocess.check_output(['git', '-C', str(root), 'ls-tree', source, '--', path])

    def digest(source, path):
        row = entry(source, path)
        require(bool(row), "D56_RADIAL_FILE_MISSING")
        require(row.split(b'\t', 1)[0].split()[:2] == [b'100644', b'blob'],
                "D56_RADIAL_FILE_MODE_DIFFERS")
        blob = subprocess.check_output(['git', '-C', str(root), 'show', source + ':' + path])
        return hashlib.sha256(blob).hexdigest()

    require(not entry(reviewed, D56_RADIAL_TEST), "D56_RADIAL_TEST_MUST_BE_NEW")
    require(digest(reviewed, D56_RADIAL_SHELL) == pins['base_shell_sha256'],
            "D56_RADIAL_REVIEWED_SHELL_DIFFERS")
    require(digest(qualified, D56_RADIAL_SHELL) == pins['shell_sha256'] and
            digest(qualified, D56_RADIAL_TEST) == pins['test_sha256'],
            "D56_RADIAL_QUALIFIED_BLOBS_DIFFER")
    require(digest(expected_source, D56_RADIAL_SHELL) == pins['shell_sha256'] and
            digest(expected_source, D56_RADIAL_TEST) == pins['test_sha256'],
            "D56_RADIAL_ONLY_EXACT_QUALIFIED_BLOBS_ALLOWED")


def verify_d56_health_fixture(root, reviewed, expected_source, changed):
    """Admit one exact qualified Samsung test fixture, never a product change."""
    if D56_HEALTH_TEST not in changed:
        return
    require(reviewed == D56_SOURCE, "D56_HEALTH_REVIEWED_SOURCE_DIFFERS")
    pins = D56_HEALTH_FIX
    require(isinstance(pins, dict) and set(pins) == {'source', 'test_sha256'} and
            isinstance(pins.get('source'), str) and re.fullmatch('[0-9a-f]{40}', pins['source']) and
            isinstance(pins.get('test_sha256'), str) and re.fullmatch('[0-9a-f]{64}', pins['test_sha256']),
            "D56_HEALTH_FIX_NOT_QUALIFIED")
    qualified = pins['source']
    kind = subprocess.run(['git', '-C', str(root), 'cat-file', '-t', qualified],
                          stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    require(kind.returncode == 0 and kind.stdout.strip() == b'commit',
            "D56_HEALTH_QUALIFIED_COMMIT_REQUIRED")
    for ancestor, descendant in ((reviewed, qualified), (qualified, expected_source)):
        lineage = subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor', ancestor, descendant],
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        require(lineage.returncode == 0, "D56_HEALTH_QUALIFIED_SOURCE_LINEAGE_DIFFERS")

    def digest(source):
        row = subprocess.check_output(['git', '-C', str(root), 'ls-tree', source, '--', D56_HEALTH_TEST])
        require(bool(row), "D56_HEALTH_TEST_MISSING")
        require(row.split(b'\t', 1)[0].split()[:2] == [b'100644', b'blob'],
                "D56_HEALTH_TEST_MODE_DIFFERS")
        blob = subprocess.check_output(['git', '-C', str(root), 'show', source + ':' + D56_HEALTH_TEST])
        return hashlib.sha256(blob).hexdigest()

    require(digest(reviewed) == D56_HEALTH_BASE_SHA256, "D56_HEALTH_REVIEWED_BLOB_DIFFERS")
    require(pins['test_sha256'] != D56_HEALTH_BASE_SHA256 and digest(qualified) == pins['test_sha256'],
            "D56_HEALTH_QUALIFIED_BLOB_DIFFERS")
    require(digest(expected_source) == pins['test_sha256'], "D56_HEALTH_ONLY_EXACT_QUALIFIED_BLOB_ALLOWED")


def d56_visit_digest(root, source, path):
    row = subprocess.check_output(['git', '-C', str(root), 'ls-tree', source, '--', path])
    require(bool(row), "D56_VISIT_FILE_MISSING")
    require(row.split(b'\t', 1)[0].split()[:2] == [b'100644', b'blob'],
            "D56_VISIT_FILE_MODE_DIFFERS")
    blob = subprocess.check_output(['git', '-C', str(root), 'show', source + ':' + path])
    return hashlib.sha256(blob).hexdigest()


def verify_d56_visit_documents(root, source):
    for path, digest in D56_VISIT_DOCUMENTS.items():
        require(d56_visit_digest(root, D56_VISIT_DOCUMENT_COMMIT, path) == digest and
                d56_visit_digest(root, source, path) == digest,
                "D56_VISIT_ORIGINAL_DOCUMENT_BYTES_REQUIRED")


def verify_d56_visit_correction(root, reviewed, expected_source, changed):
    # The original radial correction remains independently guarded, including when
    # Shell is also part of the later text snapshot. No qualification is inferred here.
    if not (set(changed) & (D56_VISIT_PATHS - {D56_RADIAL_SHELL})):
        return
    pins = D56_VISIT_FIX
    require(isinstance(pins, dict) and set(pins) == {'source', 'files'} and
            isinstance(pins.get('source'), str) and re.fullmatch('[0-9a-f]{40}', pins['source']) and
            isinstance(pins.get('files'), dict) and set(pins['files']) == D56_VISIT_PATHS and all(
                isinstance(value, dict) and set(value) == {'sha256', 'mode'} and
                value['mode'] == '100644' and isinstance(value['sha256'], str) and
                re.fullmatch('[0-9a-f]{64}', value['sha256']) for value in pins['files'].values()),
            "D56_VISIT_FIX_NOT_QUALIFIED")
    qualified = pins['source']
    for source in (D56_VISIT_BASE_SOURCE, qualified):
        kind = subprocess.run(['git', '-C', str(root), 'cat-file', '-t', source],
                              stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
        require(kind.returncode == 0 and kind.stdout.strip() == b'commit',
                "D56_VISIT_REAL_COMMIT_REQUIRED")
    for ancestor, descendant in ((reviewed, D56_VISIT_BASE_SOURCE),
                                 (D56_VISIT_BASE_SOURCE, qualified), (qualified, expected_source)):
        lineage = subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor', ancestor, descendant],
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        require(lineage.returncode == 0, "D56_VISIT_QUALIFIED_SOURCE_LINEAGE_DIFFERS")
    for source in (qualified, expected_source):
        delta = subprocess.check_output(['git', '-C', str(root), 'diff', '--name-only', '--no-renames',
                                         D56_VISIT_BASE_SOURCE, source], text=True).splitlines()
        require(set(delta) - D56_CHAIN_PATHS == D56_VISIT_PATHS,
                "D56_VISIT_ONLY_EXACT_SNAPSHOT_PATHS_ALLOWED")
        verify_d56_visit_documents(root, source)
        for path, value in pins['files'].items():
            require(d56_visit_digest(root, source, path) == value['sha256'],
                    "D56_VISIT_ONLY_EXACT_QUALIFIED_BLOBS_ALLOWED")


def verify_repository(root, expected_source, expected_ref, review, purpose=FINAL_PURPOSE):
    require(expected_ref == BRANCH, "SINGLE_CONVERGENCE_BRANCH_REQUIRED")
    require(isinstance(expected_source, str) and re.fullmatch(r"[0-9a-f]{40}", expected_source),
            "EXACT_BUILD_SOURCE_REQUIRED")
    root = Path(root).resolve()

    def git(*args):
        return subprocess.check_output(["git", "-C", str(root), *args], text=True).strip()

    require(git("rev-parse", "HEAD") == expected_source, "CHECKOUT_SOURCE_DIFFERS")
    require(not git("status", "--porcelain", "--untracked-files=normal"), "CLEAN_COMMITTED_SOURCE_REQUIRED")
    reviewed = validate_received_review(review, purpose)
    subprocess.run(["git", "-C", str(root), "merge-base", "--is-ancestor", reviewed, expected_source], check=True)
    changed = git("diff", "--name-only", "--no-renames", reviewed, expected_source).splitlines()
    if purpose == D56_PURPOSE:
        verify_d56_document(root)
        require(set(changed) <= D56_CHAIN_PATHS | D56_RADIAL_PATHS | {D56_HEALTH_TEST} | D56_VISIT_PATHS,
                "PRODUCT_CHANGED_AFTER_D56_REVIEW")
        if set(changed) & D56_VISIT_DOCUMENTS.keys():
            verify_d56_visit_documents(root, expected_source)
        verify_d56_visit_correction(root, reviewed, expected_source, changed)
        verify_d56_radial_correction(root, reviewed, expected_source, changed)
        verify_d56_health_fixture(root, reviewed, expected_source, changed)
        verify_d51_test_ignores(root, reviewed, expected_source, changed)
    else:
        # Final delivery admits only recording the genuine visa after its reviewed source.
        require(all(path == RECEIPT for path in changed), "SOURCE_CHANGED_AFTER_FINAL_VISA")
    return reviewed


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default=str(Path(__file__).resolve().parents[1]))
    parser.add_argument("--expected-sha", required=True)
    parser.add_argument("--expected-ref", required=True)
    parser.add_argument("--purpose", choices=(FINAL_PURPOSE, D56_PURPOSE), default=FINAL_PURPOSE)
    args = parser.parse_args()
    root = Path(args.root).resolve()
    review = json.loads((root / RECEIPT).read_text(encoding="utf-8"))
    source = verify_repository(root, args.expected_sha, args.expected_ref, review, args.purpose)
    if args.purpose == D56_PURPOSE:
        print("D-56 Preview construction admitted for acceptance only; final delivery remains pending: " + source)
    else:
        print("Final Claude private-delivery visa received for " + source)


if __name__ == "__main__":
    main()
