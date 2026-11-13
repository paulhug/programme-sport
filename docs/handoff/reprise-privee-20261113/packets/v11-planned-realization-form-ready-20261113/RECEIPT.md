# Planned activity realization — additive to journal receipts

Two sources, one new Compose SDK34/36 class with two methods WRITTEN NOT EXECUTED. No Gradle/Android/Git/CI execution. Requires agent1 Core PlannedActivityRealization helper and the Root strict saveActivity(expected,value) CAS/calendar API.

ActivityFormWithReceipt detects an explicit RAW PLANNED source plus COMPLETED display. It shows « Saisir la réalisation », allows status confirmation with unknown measurements, keeps the planned prescription in targets/planned, emits manual « réalisation saisie » without a false correction flag, and never imports prescribed sets/duration/distance into measured fields. Source state changing away from PLANNED becomes unavailable, never a second realization.

Explicit reload keeps latest RAW source for CAS while reconstructing a clean display via PlannedActivityRealization.prepare(latest, initial.at, initial.zone). Generic JournalFormHost gains an identity reloadDisplay default; ordinary four form paths retain their behavior. Both snapshot source and delta from the previous journal receipt freeze are supplied; do not reapply MainActivity integration. Root/Main/AppModel/Repository were not edited.

Tests exercise rotation then status-only save with null measured data and preserved prescription/raw IDs, and a concurrent changed prescription followed by explicit reload and strict current-source submission. No measured performance or source is fabricated.
