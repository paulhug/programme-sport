#!/usr/bin/env python3
"""Validate the received final Claude visa for the single private convergence.

This checks a previously received GitHub comment; it does not invent a visa or
claim a new remote authentication. Source, scope and exact received bytes stay
reviewable together. The pending receipt intentionally refuses delivery.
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


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def validate_received_review(review):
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


def verify_repository(root, expected_source, expected_ref, review):
    require(expected_ref == BRANCH, "SINGLE_CONVERGENCE_BRANCH_REQUIRED")
    require(isinstance(expected_source, str) and re.fullmatch(r"[0-9a-f]{40}", expected_source),
            "EXACT_BUILD_SOURCE_REQUIRED")
    root = Path(root).resolve()

    def git(*args):
        return subprocess.check_output(["git", "-C", str(root), *args], text=True).strip()

    require(git("rev-parse", "HEAD") == expected_source, "CHECKOUT_SOURCE_DIFFERS")
    require(not git("status", "--porcelain", "--untracked-files=normal"), "CLEAN_COMMITTED_SOURCE_REQUIRED")
    reviewed = validate_received_review(review)
    subprocess.run(["git", "-C", str(root), "merge-base", "--is-ancestor", reviewed, expected_source], check=True)
    changed = git("diff", "--name-only", "--no-renames", reviewed, expected_source).splitlines()
    # Any code, workflow, policy or other document change needs a new genuine visa.
    # Only recording that visa itself may follow the source Claude examined.
    require(all(path == RECEIPT for path in changed), "SOURCE_CHANGED_AFTER_FINAL_VISA")
    return reviewed


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default=str(Path(__file__).resolve().parents[1]))
    parser.add_argument("--expected-sha", required=True)
    parser.add_argument("--expected-ref", required=True)
    args = parser.parse_args()
    root = Path(args.root).resolve()
    review = json.loads((root / RECEIPT).read_text(encoding="utf-8"))
    source = verify_repository(root, args.expected_sha, args.expected_ref, review)
    print("Final Claude private-delivery visa received for " + source)


if __name__ == "__main__":
    main()
