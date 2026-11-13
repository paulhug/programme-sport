Outdoor notification identity — frozen3NEWfiles + ROOT-ONLY Service patch, 2026-11-13.

No Service/RecordingRuntime/Main/application gate source was edited by this agent. Root alone applies service-root-only.patch (two notification-construction hunks; exact baseline checksum SERVICE-BASE.sha256 captured before proposal). New helper and six regression methods copied with SOURCE.sha256/new-files.patch. No compilation/test app/SDK/Android/Git/Gradle/CI/physical GPS execution.

Concrete defect: Service OPEN used getActivity(requestCode0, explicit MainActivity, same OPEN action/CATEGORY_LAUNCHER, FLAG_UPDATE_CURRENT). Extras do not distinguish Android PendingIntent tokens: after B notification, held A token now contains B's id. Runtime source guards cannot recover the original A from extras already rewritten by Android. PAUSE already included id category, but not admission ticket: if an id is retained under a new authority, UPDATE_CURRENT could replace an old token's stale ticket with the current one.

Correction: helper constructs exact existing OPEN/PAUSE intents with two full length-prefixed identity categories: recordingId and commandTicket. No hashes, public URI, new intent action/type, permission, journal/schema, persistent association or GPS fix. Null source for bootstrap is distinct from empty/literal null/sentinel strings. requestCodes0/2, immutable/update flags, launch flags, actions and extras unchanged. Exact same id+ticket still reuses one token across progress publications. Different id OR authority cannot rewrite an already issued token, including equal Java hashCodes.

Only Service.patch construction changes; existing command targetID/resetTicket/owner/actor/service guards, STOP idempotence, notification privacy/foreground protocol and confirmation UI preserved. No STOP notification action introduced. OPEN is still navigation only: old exact historical id can be refused by existing RoutePlanner source/current-outing guard while another outing is active. It never starts/resumes GPS or grants command authority. No Main ticket rejection added, which would wrongly prevent legitimate source-only reopening after process death/new runtime admission.

Six SDK regressions AUTHORED ONLY / NOT RUN:
1 real PendingIntent reproduction proves old extras-only A/B share token and rewrite A to B;
2 actual getActivity distinguishes Aa/BB equal-hash source ids, old extras retained and immutable;
3 actual getService distinguishes Aa/BB equal-hash authorities for same source, old ticket retained;
4 exact republishing reuses token with original source and PAUSE remains a distinct intent/action;
5 null/bootstrap and literal strings never alias in Intent.filterEquals;
6 actual Service/NotificationManager A STOP→new Service B: old OPEN still sends A activity intent, no GPS start; old PAUSE sends A and cannot change B's state/journal/marks/owner; B fresh PAUSE/STOP remain usable and stores contain exactly A/B. Synthetic Android provider only, no measured data invented. Real service test requires Root Service patch plus helper; baseline code should fail its oldOpen-retention assertion.

Existing confirmation/map-absent and old-command tests remain intact. No claim that any SDK/device/GPU test passed locally.
