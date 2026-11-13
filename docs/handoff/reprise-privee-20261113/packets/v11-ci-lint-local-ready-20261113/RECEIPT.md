CI Lint local report — frozen2tool delta + ROOT-ONLY workflow patch, 2026-11-13.

25 HOST Python tests PASS (0.662s):15 original artifact/parser tests preserved +10 local build/provenance/ledger/console/CLI tests. validation/python-tests.log included. No app compile/test, SDK/Android/Git/CI/network/build run. Working .github/workflows/build-preview.yml byte-identical to task start; only Root patch proposed.

Modes:
- artifact remains default and strict: original expected GitHub metadata/digest/source/run/attempt/id/repository checks unchanged; original CLI still accepted. No local receipt can replace artifact metadata.
- local-start explicitly binds selected report paths, source/run/attempt/repository/build-root and random nonce before Lint. Records preexisting report fingerprints and start time. Writes only the requested new local diagnostic receipt; no artifact_id/name/URL invented.
- local reads only those produced XML/SARIF paths from that same root/identity/nonce, checks file freshness and rejects unchanged preexisting reports (no retroactive binding), missing/substituted input, source/run/attempt drift, report ZIP substitution, traversal/symlinks and byte budgets. Filesystems can round mtime to seconds: same start-second accepted only for a new/changed fingerprint. Explicit report byte hashes retained.

Under GITHUB_ACTIONS=true source/run/attempt/repository must exactly match real environment. Outside CI provenance explicitly says EXPLICIT_CALLER_BUILD_IDENTITY, never independently authenticated Git/source or an artifact attestation. Optional actual ci_gradle_watch result.json must say scope=lint and exact sourceCommit/runId/runAttempt with valid time order. Nonzero Lint exitCode is retained, NOT required to be green; parser success never changes its gate or sets lint_pass_claim.

--console prints EVERY error as LINT_ERROR followed by one JSON line (including exact source/report/file/line/rule/message) and one diagnostic summary. Source/message newlines are JSON escaped so they cannot become workflow command lines. All errors remain in --output JSON; XML/SARIF duplicate rows retain report provenance, not a guessed unique total.

For the official local Lint, before invoking the actual authorized Lint command:
python3 tools/ci_lint_errors.py --mode local-start --input app-ui/build/reports/lint-results-debug.xml --build-root /CHECKOUT --build-receipt /CHECKOUT/build/reports/lint-source.json --source SHA40 --run RUNNUM --attempt ATTEMPT
After that same build finishes (including failure), same arguments with --mode local --output /CHECKOUT/build/reports/all-lint-errors.json --console. Add --gradle-result /CHECKOUT/build/reports/ci/lint/result.json only when that actual runner ledger exists. Multiple explicit --input accepts XML and SARIF from the same build. A report produced without a prior binding cannot be retroactively declared current; use its existing truthful provenance or a fresh authorized build.

workflow-root-only.patch (Root reviews/applies): additive only, NO existing workflow lines removed. Original Lint Gradle command, set-e/pipefail and all gate/test/signature/dependency flags unchanged. Before it, nonblocking diagnostic local-start; after it an always()/continue-on-error diagnostic collector prints all errors with actual ci_gradle_watch ledger validation. JSON/start receipt live in build/reports/ci/lint/** already uploaded by unchanged artifact step. No signing, device, selection, installer or trigger paths changed by this agent. static-workflow-preservation.json is only textual proof, not workflow execution.
