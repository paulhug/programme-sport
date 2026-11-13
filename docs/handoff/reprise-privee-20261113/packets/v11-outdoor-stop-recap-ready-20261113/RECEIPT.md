M5 STOP → P4 — frozen cumulative delta, 2026-11-13.

4 owned source/test files. Base RoutePlanner captured before this lot; no other owned packet restored. Main/VM/Service/RecordingRuntime/renderer unchanged, see UNCHANGED.sha256. No Root patch required.

Cause: RoutePlanner kept showingOuting only in remember, had no same-recording active→FINISHED report transition and dropped liveTraceId at FINISHED. P4 could disappear on recreation and its measured trace disappeared exactly at STOP. UI callbacks read unscoped latest metadata for deletion/navigation.

Fix: save only opaque navigation IDs/booleans scoped by current private draft. Source-exact active→FINISHED opens the real retained report; no GPS acquisition or command is restored. Finished measured trace stays visible only for its exact P4, with existing private-viewport consent gates. Current report reachable through Voir le bilan regardless of an unusable replacement plan/Assistant preparation. Route-only follow remains distinct from a retained old report. Fresh metadata/command target gates reject stale callbacks after replacement/purge/deletion; no target/ticket/dialog/payload saved. Prior confirmation/Service authority unchanged. On recording START retain existing matched-route follow behavior.

Executed pure JVM: extracted original navigation predicates RED 4 tests / 4 failures; exact current production helper GREEN 4 tests PASS. Evidence is a navigation predicate regression, not an Android application or native render run. Java21/Kotlin2.4.20/JUnit4; script and logs included. No Gradle/Git/CI/Android SDK execution.

Authored only: OutdoorStopRecapJourneyTest (3 SDK tests): synthetic LocationManager→real Service→visible confirmation outside P4→targeted STOP→P4 measured source→restoration→close/reopen→exact trace; restored old report/notification versus new recording; restored navigation discards pending STOP confirmation. SDK tests NOT EXECUTED. No AVD/GPU/physical GPS claim. They require parent Android CI. Existing journal, metrics, STOP idempotence, pause/delete and activity registration logic unchanged.
