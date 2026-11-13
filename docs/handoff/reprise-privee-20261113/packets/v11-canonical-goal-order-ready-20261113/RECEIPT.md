# Canonical priority/deadline ordering

Six files: CoachScreen, CoachChoiceContinuity, Programs2027Host, new GoalListMetadata, two new SDK test classes. Delta is against frozen program-session-return Coach files and programs-host-canonical-read Host. No GoalProgramsScreen lease/Assistant WIP captured. No Main/AppModel/Repository/Core, schema or permission change.

The list adapter reuses GoalPrograms.resolve on the exact RAW child and current parent; it does not parse the historical phrase, cache by ID or use the training-only Input filter to hide manageable inactive children. Coach order and visible metadata now use the same effective fields. A RAW0.5 child inheriting1.5 precedes an own1.0 goal. Deadline order uses the canonical parent date, including an explicit null clear; the child's historical RAW date remains intact for CAS and never reappears as an inherited deadline.

Missing parent is evaluated per field: inherited fields are unavailable, explicit own exceptions stay known and sortable. ProgramsHost supplies effective display copies to ProgramsHub, retaining RAW objects for all navigation/CAS owners. Missing-parent children remain visible as actual Rattachement à relire cards pointing only to their exact unavailable parent; no fictitious inherited date or current level is supplied. Coach dates use the civil settings zone.

Ties use the displayed label and stable source order, not identifiers. Initial analysis consumes this same ordering; explicit analysis IDs retain the previous exact-source/no-retarget behavior. Historical priority2.0 is retained, ordered and explicitly labelled without normalization; its selector does not falsely select1.5. No reading emits a save or changes a stored Goal.

Eight SDK methods WRITTEN NOT EXECUTED: three actual Room/read/reopen/parent-change/no-write tests; two pure adapter cases under the SDK runner for label ties/legacy2 and own exceptions with missing parent; three real Coach/ProgramsHost Compose paths for inherited priority/date order, parent clear+rotation, missing-parent card exact navigation, and untouched legacy2. No prior assertion removed. No local Android, Gradle, Git or CI execution; no passing/device performance claim.

Known existing durable quick-priority action remains unchanged: it sends the original RAW Goal through the existing VM CAS path. This lot changes only its display key so out-of-choice historical values remain explicitly visible until an actual choice.
