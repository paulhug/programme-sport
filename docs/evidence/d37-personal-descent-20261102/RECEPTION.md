> Réception corrective : les limites des records automatiques ont été reproduites puis corrigées dans `e1dc4c582` : cinq nouvelles contre-épreuves rouges, puis sept méthodes ciblées vertes. Voir [record-safety](record-safety/README.md). Les26 résultats ci-dessous restent les preuves initiales de leur périmètre, sans prétendre couvrir les lecteurs de records.

# D37 optional personal descent timing — component reception

Base: 52611e542c00196d7af6bcae24bdc6ec49660a29. Authority: Claude D37/CW053, source 8f10204d3198dbd44be86f9f6c0814c0d6f9b445. The decision is received byte-for-byte. Before publication the actual Claude branch was checked at 90086e410aff36c5ce5ed2198d2caf0eedb282a8 (D38/CW054); the D37 decision remains the same blob 733b5f30dff8ef8e862c59133092801aa7080c5a. D38 is outside this component.

Sources: core/content/domain b722cdf76; owner C3's minimal MainActivity/appendManualTest hunk d96c8bb01 received as 4c63946ab; existing manual UI/controller/catalogue connection 08081b88c. No other C3 writer or MainActivity changes were received.

## Actual functional scope

- Optional manual protocol `descent_segment_personal_v1`, version `d37-personal-descent-v1`, metric `descent_segment_seconds`, unit seconds, no guided attempt/audio.
- Personal typed tuple: declared segmentId, segmentDirection=`forward|reverse` relative to the person's segment markers, weather=`dry`, and explicitly poles=true|false. Null/unknown is never interpreted as an absence of poles or a dry day. No condition is parsed from human prose.
- Comparable only to itself on that exact tuple and protocol/version. No speed target, level, percentile, capacity evidence link or training prescription is produced. Different segment/direction/weather/poles, unknown conditions, invalid/stale protocol, non-finite/non-positive or mismatched time, and contradictory versions of one result are not comparable.
- The existing ManualProtocolConditions gains only two trailing nullable fields, each EncodeDefault.NEVER. Exact old nine-field manual JSON roundtrips without any byte change. Old D35 manual results remain qualified under their unchanged protocol versions.
- ManualBenchmarkProtocols is a closed union for the existing measurement stream only. D35ManualProtocols and the C3 evidence mapping retain their existing six protocols. The new time is not admitted as a capacity or a practice method.
- Existing Hub → explicit personal form → review → confirmation → Repository.appendManualTest → actual Room → reopen is exercised. The user supplies value/date/time/segment/direction/poles/dry-weather and both attestations. Confirmation writes a TestResult with attempt=null, warmupDose=0, and seconds equal to the observed value; it creates no Goal, Activity, Session or BenchmarkRun. Canonical identity guards, idempotence and tombstone refusal are retained.
- Five technical cues and the four mandatory night-checklist texts are provided in content.D37PracticeTexts. There is no night measurement protocol. Runtime technical/night practices and PathMethods/registry descriptors are a separate routing lot and remain unactivated here.

Pack version is now 1.7.1-d37-personal-descent-v1 and its SHA-256 is updated. Old measurements remain readable; configurations pinned to the old pack fingerprint require explicit re-reading. No canonical data or whole project is migrated automatically.

## Qualification: twenty-six distinct methods, all green

All commands use the shared flock, an atomic 1.5 GiB disk preflight, strict dependency verification, one worker/fork, Java17 Gradle and configured Java21 tests. No broad suite, APK, device, paid model, permission or Health read is involved.

Core run01, 1m06s: domain ManualProtocolConditionsTest2 + D37ManualProtocolCompatibilityTest2; content ContentEvidenceTest1 + D37PersonalDescentContentTest2; engine D37PersonalDescentTest7. Total14, zero failures/errors/skips. Exact legacy JSON, canonical TestResult roundtrip, pack hash, owner text constraints, same-condition comparison, negative cases and absence of capacity/method promotion are covered. Full log and all five XML are preserved in core14.

App run01, 2m37s: existing ManualBenchmarkControllerTest7 + new D37ManualBenchmarkControllerTest2 + new D37ManualBenchmarkJourneyTest2 + one existing ManualBenchmark2027JourneyTest method. Total12, zero failures/errors/skips. The new UI test performs a real reviewed canonical write and reopens the named Room database, preserving the previous Entry exactly. It also proves the actual manual Hub opens the optional protocol without creating a guided attempt or implicit fact. The old controller class covers all six old protocols, civil-time ambiguity/gaps, confirmation concurrency, previous canonical facts and stale/reused identities. Full log and four XML are preserved in app12.

The fourteen core methods were not rerun for the UI hookup. These are component/unit UI proofs, not MainActivity end-to-end or physical-device evidence. Text visa remains Claude's review at reception. No unqualified Copilot solver, submaximal pushup, Cooper conversion, ultra, corpus, golden or IA source was imported.
