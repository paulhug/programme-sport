# Journal forms — stable receipt lot

Sources: Forms.kt and JournalFormContinuity.kt. MainActivity.integration.patch is integration only; MainActivity/AppModel/LocalStore were not edited.

Real typed save receipts freeze the exact canonical source, preserve private editable state and stable creation IDs across rotation, block duplicate pending submissions, expose refusal without clearing input, and close the current resumed composition only after acknowledgement. Editing a changed/deleted source requires explicit review; no silent canonical rebase. Equipment pack display and nullable canonical source remain distinct. UI submit/leave/reload/keep controls use lifecycle plus JournalGesture leases; acknowledgements already in flight remain accepted while paused and close only on RESUMED.

Preservation fixes: observation Source metadata and source zone/instant retained when unchanged; metric switch does not transplant a number into another unit; pain source/review instants retained precisely; discrete equipment values are not rounded or reinterpreted as an inferred range; explicit separate activity save uses the strict CAS API, never automatic fusion.

Tests written, NOT EXECUTED: 12 SDK test methods in three new classes (5 real Room atomic/CAS/rollback/undo, 6 Compose field/rotation/privacy paths, 1 captured old callback pause/resume and paused receipt). SDK34/36 Compose, Room SDK34. No Gradle, SDK, Git or CI command run.

Requires Root implemented VM typed saveObservation/savePain/saveEquipment/saveActivity(expected,value,onError,onSaved), repository strict CAS and current calendar guard. Existing legacy APIs remain available. This snapshot excludes planned-to-completed projection/mode and Assistant completion changes; those require a separate additive lot. No schema/permissions/storage/backup/delete changes. Further stale parsed-field callbacks will be audited separately without delaying this stable snapshot.
