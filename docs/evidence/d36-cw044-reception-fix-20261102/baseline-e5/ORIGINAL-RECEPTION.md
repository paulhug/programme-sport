# CW044 reception counterproofs — 2026-11-02

Status: NOT QUALIFIED for production reception. Claude remains the IA owner; no alternative implementation or production fix was introduced.

Source: Claude a0fba249eb252e9b224667cfffa4e44e26769e28, declared base 3478dd0b20a63b5e904339363135039acb3888ae. Source checkpoint 7d45e122b; owner AppModel hunk 17513c5449 received as d054a013b; independent tests 5d7e35748. The integral owner patch passes `git apply --reverse --check /tmp/d36-cw044-source-a0.patch`. Both prior CW043 countertest files remain byte-identical to remote checkpoint 3192e978e.

Before execution the actual Claude branch `ccr-2063f853-zxv9rl` was checked through GitHub: HEAD 73f274c53245fa3356356d74be810e41d6e9eccd. Its only delta after 0e42f4da is relay CW046 naming that branch; no new functional patch.

## Execution and scope

The initial run failed before any tests: the fileHashes directory could not be created during disk exhaustion. `pre-test/gradle-run01.log` is an infrastructure pre-test failure, with no XML/test result.

After root resolved disk exhaustion, one identical targeted run completed under `flock /tmp/experience2027-gradle.lock`, dependency verification strict, one worker, no parallel forks, no paid/model/network inference call. Dependencies were permitted to use network. Command arguments:

```
:engine-core:test --tests com.programmesport.chemin.c4.CheminVoiceTest --tests com.programmesport.chemin.c4.CheminVoiceContractTest :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.CheminToolContractTest --tests com.programmesport.adaptive.PourquoiCheminToolContractTest --continue --init-script /tmp/glm-progress-test-memory.init.gradle -Dorg.gradle.jvmargs=-Xmx1536m
```

Twelve distinct methods executed: six green, six red, zero errors/skips. Build failure is the expected aggregate result of red reception contracts, not a compile failure. Both engine and app tasks executed (`--continue`). XML and complete log are in `run02/`. Author's 64 tests/XML are separate supplied evidence, not rerun or counted here; no MainActivity/device qualification is claimed.

## Demonstrated blockers and boundaries

- `deniedModelWorldDoesNotAllowOpeningRawHealthFactsThroughComposer` RED: existing model privacy filtering removes the HEALTH-origin activity from the model world, but composer still opens the raw facts callback through the actual toolbox. This demonstrates a raw-source access bypass, not a paid cloud call or proof of transmission of a particular Health value.
- `cloudWithoutAToolRequestDoesNotEagerlyReadRawFactsForItsOfflineFallback` RED: fake cloud backend was called once and requested no tool; facts callback was nevertheless read once before that request. This fixture proves eager timing; it contains no Health value.
- `moreThanSixteenActiveAmbitionsAreNotSilentlyClaimedAsOneCompleteProject` RED: 17 active canonical ambition heads, last with a distinct hip requirement; output omits the last requirement and any explicit truncation limit.
- `aRealHeldPathWithStaleConfigurationIsNotReportedAsNeverAdopted` RED: real Room + actual P4 adoption establish held/current/before. The configuration is then stale, direct selections reject it, yet the owner tool reports “pas encore de chemin adopté, donc rien à réviser.” The journal remains unchanged. Exception-to-null conflates unavailable assessment with nonexistent adoption.
- `summaryDoesNotForwardDatesLoadsAndPacesThroughFreeTextFields` RED: actual ordinary project leaks lower-case protocol/version IDs. Separate legal free-text-field probes also retain an appointment date/time, kilograms and pace. Those appointment/load strings were injected into project free fields for this boundary test; they are not claimed to be emitted naturally by the current projector. This violates the provided “jamais date/charge/allure/identifiant” output contract.
- `accompaniedAloneDoesNotAssertThatMeasurementsAreMissing` RED: an ACCOMPANIED seal alone says measurements are missing even when the stated reason is human supervision. The phrase is imposed by the current Claude implementation: resolution is an owner wording/semantic arbitration, not permission for Codex to redesign IA.

## Green controls and limits

The three original Voice methods are green. `ordinaryReadOnlyCompositionReturnsNoActionAndDoesNotMutateTheSnapshot` is green for its immutable snapshot, not a DB end-to-end claim. `revisionAndKeepAreReadExactlyWithoutWritingOrReplacingTheHeldPath` is green on actual Room/P4 KEEP: output equals direct assessment with current refused proposal IDs and the entire journal/read result remains identical.

`staleNonNullConfigurationDoesNotFallBackToAnInferredRunningProtocol` is also green. Its direct selections guard throws as expected, but its final assertion only checks that no session count was emitted. It lacks a positive baseline proving that this fixture would yield sessions when defaulted. Therefore this green is NOT evidence that `runCatching(...).getOrDefault(emptyMap())` preserves an explicit stale configuration: that source-level fallback remains a static concern. The real Room C7 stale counterproof above is independently red. No extra run was added to inflate or repair this evidence.

Static concerns retained, not advertised as additional executed tests: PourquoiCheminTool also reads raw repo facts and truncates at 16; both tools pass human goal names into their output. KEEP assessment equality does not establish that its prose explicitly acknowledges the previously refused proposal.

No IA fixes, consent relaxation, invented grant, TestResult, new solver, AppModel rewrite or production activation was made. No C5 unit delta is included in this source tree.
