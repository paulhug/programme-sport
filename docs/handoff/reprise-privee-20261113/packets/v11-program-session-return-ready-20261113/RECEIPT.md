# Programme/Coach → session preview → return

Four-file autonomous lot: CoachScreen, new CoachChoiceContinuity, two SDK test classes with four methods WRITTEN NOT EXECUTED. No Main/AppModel/Repository/Core or pinned file edited. No dependency on the deferred activity-completion lot. Existing goal receipt/source CAS changes are preserved in the full Coach source; coach-delta.patch is against the legacy-goal-receipts freeze.

Real causes corrected:
- Coach session explanations used slot index as identity. Reordering a fresh report while preview was open could attach the chosen explanation to another plan. The actual session cards now use a deep-frozen exact Plan plus goal-ID set, held in the existing volatile RAM registry. The same plan survives reorder/preview/rotation; reused Plan.id with different dose does not inherit the choice and exposes a clear source-change notice. Only an opaque owner token enters Android SavedState.
- Analysis used selected-ID lookup OR first available goal, silently analyzing another goal if the selected source disappeared. Initial selection is anchored once; a missing explicit choice stays unavailable until the user chooses a current goal. No raw ID is displayed. Unknown equipment names now say material must be checked instead of displaying a raw catalogue ID.

The six-axis binding itself already separated declared start, expressed target, actual recorded point, estimated reference and unconfirmed comparison; no artificial rewrite or score was added. New full-Coach coverage traverses search/real IME Done, six actual axes, rotation, addition of a precisely declared bar-total 50 kg × 5 set without RIR/RPE, and requires the estimate plus unconfirmed-comparison qualification while target stays 140 kg and measured set stays 50 × 5. Removed source then requires explicit selection.

Other tests traverse the actual Coach session-list component → actual TrainingPreview2027 presentation → rotation → close → reordered list at fontScale1.8; changed prescription under same ID; and activity SaveableStateRegistry privacy. The preview test exercises the production presentation, not TrainingPreviewHost admission/start CAS; starting is explicitly disabled and never invoked. No device timings, successful SDK run or new engine behavior is claimed. No local Android/Gradle/Git/CI command run and no prior assertion removed.

GoalProgramsScreen was not edited; its optional Assistant-context addition is leased separately to agent1, who was informed. No central integration patch is necessary for this lot: CoachScreen calls the new actual component.
