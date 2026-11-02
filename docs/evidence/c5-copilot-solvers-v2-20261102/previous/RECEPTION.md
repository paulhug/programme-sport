# Copilot HYROX / Brick targeted component reception

Source PRs remain drafts. HEAD/base checked through GitHub before execution:

- #324: 932cc470d07ba9c7a8e7286f8751fd22756edcdc.
- #326: d5281cd680689f6b974adc11f95996efeaa01eb1.
- Both source bases: 3d4a2450548e602199fbe088bce3edde90dbe97b.

Quarantine branch: codex/c5-copilot-solvers-qualification-20261102, from qualified reader source 367ce0a3a. Authentic source commits 1817144fd/932cc470d/328a7abaf/d5281cd68 were received as 3e33b3555/42bec069d/78ded7cbc/478cad83c. Both solver and test files are byte-identical to the source HEADs (`git diff --exit-code` checked). No owner file was edited. No source XML/log proof was published in the PR deltas/comments when checked, so the exact two authored classes were executed once locally. CoachRecovery and base-fr.json are unchanged between source base 3d4a24505 and reader base 367ce0a3a.

## Run01: thirteen authored methods, actual result

Shared flock, atomic 1.5 GiB disk preflight (passed), strict dependency verification, one worker/fork, no model call:

```
:engine-core:test --tests com.programmesport.PersonalHyroxChainTest --tests com.programmesport.BrickProgramsBudgetTest --init-script /tmp/glm-progress-test-memory.init.gradle -Dorg.gradle.jvmargs=-Xmx1536m
```

Compilation succeeded. BrickProgramsBudgetTest: 7 green/0 failure/0 error/0 skipped. PersonalHyroxChainTest: 2 green/4 failure/0 error/0 skipped. Thus the total is 9 green/4 red, not a qualified thirteen-method campaign. XML and complete log are preserved in run01.

Four exact HYROX failures:

1. `chaine personnelle burpee garde ordre doses allure et transitions`: line60, expected3 sets, actual2.
2. `chaine personnelle farmer garde ordre et convention kg par main`: charged farmer unavailable during recovery.
3. `chaine personnelle wall ball exige charge exacte et conserve son exercice`: charged wall_ball unavailable during recovery.
4. `station demandee sans materiel confirme ou charge exacte est refusee sans substitution`: line117, the recovery refusal precedes the expected equipment cause.

The fixture's goal has quality=hybrid, but its only activity has sport=run. The real pack gives run only qualities run/aerobic, so this is not a relevant hybrid exposure under the existing CoachRecovery rule. Prudence (2sets and no charged stations) is preserved. This is a source-test fixture mismatch, not authorization to weaken recovery. Reported to the owner: https://github.com/paulhug/programme-sport/pull/324#issuecomment-6582221329.

No HYROX C5 adapter change is admitted while those four tests remain red. Brick's seven green methods alone do not resolve the static question of the five-minute phase minimum after proportional allocation. A single independent reception test, BrickUnequalBudgetReceptionTest, is prepared on the unchanged source: 120min observed bike duration only, no run duration, total budget30min. It verifies both full-plan budget and the solver's stated per-phase minimum. Its result will be recorded separately; no alternative allocator or source fix is introduced here.

The metadata profile adapter's temporary Goal remains deliberately neutral (quality=null). Solver tests using a sport-specific Goal do not by themselves prove loaded HYROX availability or goal-specific recovery under that profile. No synthetic quality is inserted to improve coverage.

## Single additional Brick counterproof — actual red result

The single independent class executed in 35s, compilation successful, one test/one failure/no errors/skips. The intended last assertion failed: the complete plan was non-null, stayed within 30min, preserved bike→run, but allocated **bike=950s and run=190s**. The run phase violates the owner's declared 300s minimum after proportional allocation. XML/full log are preserved separately in brick-unequal-red; the original seven green Brick methods are reused, not rerun.

Observable reported to owner #326: https://github.com/paulhug/programme-sport/pull/326#issuecomment-6582347642. The owner must preserve phases and caps and either satisfy its minimum after allocation or refuse when infeasible. No solver/allocator fix was made here. Both component receptions remain blocked, and no C5 exact-sequence/budget adapter change was implemented on these unqualified source HEADs.
