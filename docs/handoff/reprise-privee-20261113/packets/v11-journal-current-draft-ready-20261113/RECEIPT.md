# Current draft addendum, independent of completion

Forms.kt starts from frozen /tmp/v11-journal-form-receipts-ready-20261113 plus ONLY causal current-draft fixes. NO PlannedActivityRealization dependency or completion-mode change. Minimal delta against four-form receipt freeze supplied. No Root files edited.

Activity save recomputes edited fields and selected course from the complete current mutable draft at invocation. Equipment save recomputes range mode and charge/band change detection at invocation. Neither trusts composition-time values after a field event before the next frame.

New SDK34/36 class, two tests WRITTEN NOT EXECUTED. Real Semantics SetText and an already captured real save OnClick execute within the same runOnIdle frame; saved activity must carry the newly entered duration and unchanged source identity/instant, equipment the new exact discrete weights without creating a range. No Gradle/SDK/Git/CI run.
