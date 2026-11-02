# B5 canonical configuration reader — qualified targeted component

Base: 9e6ee5bbb8a311322e3c3619c4c0fa5cb2e8418a. Exact dependencies from C3: field grammar 02d3baaf7 (local 2e4bcd3d6), pure draft validation dcf539979 (local cdd9619fc), Journal validation 73bc8b163 (local 008d29cd3). Reader production source: 26c0b00f0. Test-only fixture correction: 367ce0a3a.

Admission adds only the metadata kind `ambition_configuration`, carrying the existing AmbitionConfiguration v1. A profile has exactly one choice with closed D35 fields, no test protocol/version or declaration reference, current pack version/fingerprint, and exact current canonical source id/revision/date. Legacy Goal sources are retained. A shared entity across both source kinds is ambiguous and refused. Option labels come from the profile phrase; source requirement IDs remain the actual choice IDs. Existing public options/inputsAdmitted/evaluate APIs are retained; CONFIGURATION_KIND is additive.

The four profile scopes reuse the existing solvers and the same methods. Aquatic lessons remain separate; swimming school stays ACCOMPANIED. The Goal used to call a legacy solver is an adapter-local parameter only: no Goal, test, activity or session is added to the canonical journal or global Input.goals. No automatic source selection or rebinding after edit/deletion.

## Actual qualification

All Gradle commands use strict dependency verification, one worker, one test fork, shared flock, and an atomic disk preflight requiring 1.5 GiB. Run01 was refused by preflight before any JVM/test (exit75); its log is distinct.

Run02 executed exactly D35CanonicalDeclarationsTest, twelve methods: nine green and three new fixture failures. The failures were (1) trying to serialize non-serializable SelfJournal, (2) duplicate synthetic event ID for two different source kinds, and (3) confusing SCHOOL with LEARNING in an unscoped swimming options query. The production reader was unchanged. Run03 executed only these three corrected methods: three green, zero errors/skips. Therefore twelve distinct methods are qualified (9 + 3), not fifteen. Initial XML and full logs are preserved, including the red fixture evidence; final XML covers only the three rerun methods. No general engine or Android suite ran.

The four new methods cover actual C2→C4 composition with metadata source, exact direct-solver equality, prescription and structure critics, HeldPathCodec project/baseline roundtrip, full canonical/input snapshot stability, correct source labels and identities, edited/tombstoned/stale/forged sources, legacy Goal compatibility, multi-source ambiguity/no default choice, and the four metadata scopes without fabricating an aquatic lesson. Existing eight methods preserve declaration and measured-method boundaries.

This qualifies the pure reader/admission component. Writer/P4/Room/form/UI are C3's separate scope. C7 must independently distinguish an unused profile (sporting-neutral) from a selected source that becomes stale; the reader refuses stale selection but does not qualify C7 prose/decision policy. No IA changes or paid calls.
