#!/usr/bin/env python3
"""Validate the received final Claude visa for the single private convergence.

This checks a previously received GitHub comment; it does not invent a visa or
claim a new remote authentication. Source, scope and exact received bytes stay
reviewable together. Final delivery stays strict by default; the explicit D-56
purpose admits only the prerequisite Preview for acceptance, never final delivery.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess

BRANCH = "refs/heads/codex/convergence-experience-20261102"
RECEIPT = "docs/evidence/private-final/claude-review.json"
PR_URL = "https://github.com/paulhug/programme-sport/pull/285"
ISSUE_URL = "https://api.github.com/repos/paulhug/programme-sport/issues/285"
FINAL_PURPOSE = "final-private-delivery"
D56_PURPOSE = "d56-preview-acceptance"
D56_SOURCE = "72192b951a17f6c86569715feb5cdf235a566bbc"
# Genuine focused native red/green received by Root; this does not relabel the Source S Full.
D56_RADIAL_FIX = {
    'source': '4cb8b112c8f4f53aaa605d6100eb8e73a5bb6333',
    'base_shell_sha256': 'f5b607885fd0fde52a71c5dabe33aa309c5b44d7007bc00043f62f865cc53ee2',
    'shell_sha256': 'ba8904dfd8f5ef6bc9353c530f93da72c80a5af0cca41a6af02deb29c3d2638f',
    'test_sha256': 'b33b93e054f237dd75a1408e7fff3be5da20ef57e583bcc0884b28eb6a8f3b89',
}
D56_RADIAL_SHELL = "app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt"
D56_RADIAL_TEST = "app-ui/src/test/kotlin/com/programmesport/adaptive/RadialMenuFirstFrameTest.kt"
D56_RADIAL_PATHS = frozenset({D56_RADIAL_SHELL, D56_RADIAL_TEST})
# Qualified with the official Samsung SDK; CI105 supplies the original red.
# The focused local green does not relabel or rerun the Source S Full.
D56_HEALTH_FIX = {
    'source': '8e760c68260bde6bf54a18ec3634c9af7d3d7959',
    'test_sha256': 'c03a7ac62bc22b02bcb8991affd3d095aea4cbe7abae031ff46c273c1df91ef5',
}
D56_HEALTH_TEST = "app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupAuthenticationJourneyTest.kt"
D56_HEALTH_BASE_SHA256 = "b87c7421e6e38456591a05a1a9565a7e1e339cb2dc1f2abd9056b9452e30c863"
# Claude's six text/navigation corrections, separate from D-56's original Full.
# Root must supply real qualification pins only after the focused tests on Q pass.
D56_VISIT_BASE_SOURCE = "1976de8bf808932945b1608df54ca2495c1b3641"
D56_VISIT_FIX = {'files': {'app-ui/src/main/kotlin/com/programmesport/adaptive/Chapters2027.kt': {'mode': '100644',
                                                                                  'sha256': '1f53d142ace0281f4a0f01009a48a3ba8aaa518873c4109b03c989860adaf26b'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/DigitalBody2027.kt': {'mode': '100644',
                                                                                     'sha256': '0ced2ac170eefb4223295fc175e77c58159e1648439dc8c405d26747760468b3'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseDetails.kt': {'mode': '100644',
                                                                                     'sha256': 'e12a9c9e73c0b685270ff1c1951a79eb7c3eee6f218fe92c2e9e7ddb398618ec'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt': {'mode': '100644',
                                                                                  'sha256': '45d8594cb3c85517186c2114ef920901fa62239014de8c2d67d78b564fcb3ce5'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductComponents.kt': {'mode': '100644',
                                                                                       'sha256': '3188e4bfcc7dc7654328792dbbd7f87c2d0896b90a73fe381a2a3f77b7c6d982'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Screens.kt': {'mode': '100644',
                                                                             'sha256': 'bc32aa06fd897d706a5eec04dee7066d0e2f9abfda7270cc6da47c638334da2a'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SettingsScreen.kt': {'mode': '100644',
                                                                                    'sha256': '4addc8b763d29f9acab256716428eef9c5c3b8c68bfccb51d03b9d9ee6314db7'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt': {'mode': '100644',
                                                                               'sha256': 'ba8904dfd8f5ef6bc9353c530f93da72c80a5af0cca41a6af02deb29c3d2638f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/ChaptersCopyTest.kt': {'mode': '100644',
                                                                                      'sha256': '115790f21abde320c3ddc651eee585fc11682b98eecce2aa00fa920edc95f922'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodyVisitTextTest.kt': {'mode': '100644',
                                                                                              'sha256': 'a35f93139c80b24a3465d84f7b28f229515689d7fa19292713e8b6929e555f17'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/ExerciseEnglishNameTextTest.kt': {'mode': '100644',
                                                                                                 'sha256': 'b5de1585083099f1024a3f6c90d615b87ca1b2a07a942cc887b83507fb6af1e6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/ProductRowOverflowFadeTest.kt': {'mode': '100644',
                                                                                                'sha256': '6a0a24f99931d3b629e78f5436e989120567cf6a4f08e1c3b4db12a9501ec804'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/SettingsNavigationPresenceJourneyTest.kt': {'mode': '100644',
                                                                                                           'sha256': 'c6ccd8e49a8232e62edb7f94dad6a97f6288c469b2ca3724c9eba20b1d74cc79'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/TrainingSpaceTabsTextTest.kt': {'mode': '100644',
                                                                                               'sha256': '06453252fa2902d02c295daedd66d5796c7cf313d95b2fca8ebf6ed0d098fb12'}},
 'source': '4cb8b112c8f4f53aaa605d6100eb8e73a5bb6333'}
D56_VISIT_PRODUCT_PATHS = frozenset({
    "app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/SettingsScreen.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/DigitalBody2027.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/Chapters2027.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/ProductComponents.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/Screens.kt",
    "app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseDetails.kt",
})
D56_VISIT_TEST_PATHS = frozenset({
    "app-ui/src/test/kotlin/com/programmesport/adaptive/SettingsNavigationPresenceJourneyTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/TrainingSpaceTabsTextTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodyVisitTextTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/ChaptersCopyTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/ProductRowOverflowFadeTest.kt",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/ExerciseEnglishNameTextTest.kt",
})
D56_VISIT_PATHS = D56_VISIT_PRODUCT_PATHS | D56_VISIT_TEST_PATHS
D56_VISIT_DOCUMENT_COMMIT = "da609aba20e8ee2046fea8f5b4b0f73de141c17a"
D56_VISIT_DOCUMENTS = {
    "docs/REVUE-CLAUDE-VISITE-V1.md": "a7517130ac2a21200e59a9acaa82ad0e03049bdf92f593ff50a0a4fe7d10504e",
    "docs/BRIEF-SECURITE-INDEPENDANTE-V1.md": "b7c66435bd971083183ae224b041c3e9d6f6c0279bf51d3e65796dfa5fedd676",
}
D57_BASE_SOURCE = '4cb8b112c8f4f53aaa605d6100eb8e73a5bb6333'
# Root received the focused model/page/SQL qualification on this exact final D-57 source.
D57_FIX = {'files': {'app-ui/src/main/kotlin/com/programmesport/adaptive/Health2027.kt': {'mode': '100644',
                                                                                'sha256': '773cb0e41a6415d8f1181ab384a1f64b608e0f4c5b6daa1468864db02871785f'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAutoSettings.kt': {'mode': '100644',
                                                                                        'sha256': 'f6504d5f1779c4df29d1c939651bde80fb313f90cc6fcf3f4b01e919813627a7'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataEntry.kt': {'mode': '100644',
                                                                                            'sha256': '7458980c243bd42f3e9da6bf8b131bb6634e06b4c6e3ee4aba7f1cf3718729c3'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectScreen.kt': {'mode': '100644',
                                                                                         'sha256': '3644d8a0b182dc89a6011a3d99ad37480da4a4951824f0a8377541cf122321b4'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSync2027.kt': {'mode': '100644',
                                                                                    'sha256': '93249f15e563c49ef1d1ca24ea5a14dce8f0e2264f568ab10e552782aabaaec1'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSyncResultHost.kt': {'mode': '100644',
                                                                                          'sha256': 'cf8245ae39ae2d45efc12d847d924f0dde72b2049f1f89a143b31a3817aabb37'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SyncHubScreen.kt': {'mode': '100644',
                                                                                   'sha256': 'e1f81fd5856f6921d021602509606fa8abab139c3deeb773e3c4576bd008359a'},
           'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthDataEntry.kt': {'mode': '100644',
                                                                                               'sha256': '4ac0eb99a0c5f28779e1143df43dc0691618a5331fec247dbbc7d5b237e40f30'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthSyncJournalDatesTest.kt': {'mode': '100644',
                                                                                                       'sha256': 'd64e5ca0cee4eab8b28b6e2679c3282d14b01d6b33ee76e40b360543eed808ba'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSyncReadablePageTest.kt': {'mode': '100644',
                                                                                                'sha256': '9e001ecf313b1b3988331d38c4848045a6c6d5ea2b0934ba35f206e30e48efd2'},
           'app-ui/src/withoutSamsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt': {'mode': '100644',
                                                                                                  'sha256': '3c30a5fabcba77ddab28d7da21fe9a1cca914f91c67df49da7f71a306113e9aa'},
           'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt': {'mode': '100644',
                                                                                              'sha256': 'cd6016c1b91470aadd02c3d4efc0f082ae8e919c221b40754370fd6756fd717a'},
           'domain-model/src/main/kotlin/com/programmesport/HealthAutoModel.kt': {'mode': '100644',
                                                                                  'sha256': '78ff388a2a7b56f3b54341a752cb17258d395664e0191ff50f57bf6a2ba1a58c'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSync.kt': {'mode': '100644',
                                                                                                  'sha256': '6ddfa6feefe4c7782b024c0d445ec9c5cacd4143a03939ec5a104f66a1f53977'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncReadableTest.kt': {'mode': '100644',
                                                                                                              'sha256': 'fa2f52f2d26ca9c5eaa2aef3841cdaf14265aba56f31f794895d1b30cd610d57'}},
 'source': '77836ecdb947c9275d987dce882a1e0007357110'}
D57_PATHS = frozenset({
    'app-ui/src/main/kotlin/com/programmesport/adaptive/Health2027.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAutoSettings.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataEntry.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectScreen.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSync2027.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/SyncHubScreen.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSyncResultHost.kt',
    'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthDataEntry.kt',
    'app-ui/src/withoutSamsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt',
    'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt',
    'domain-model/src/main/kotlin/com/programmesport/HealthAutoModel.kt',
    'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSync.kt',
    'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncReadableTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSyncReadablePageTest.kt',
    'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthSyncJournalDatesTest.kt',
})
D57_DOCUMENT_COMMIT = '2460a1dc6b28782bdf804937f9c5d599d2c3e9fe'
D57_DOCUMENTS = {
    'docs/sante/DECISION-CLAUDE-D57-SYNCHRO-SANTE-LISIBLE.md': '874382e5ec6e83dacde36e5485f6c2eb0c48bb9b38f8d5fb5d6102e8a794abfc',
}
# Closed until the author supplies the final literal scope and Root receives its qualification.
# Only these twelve guide moves may use a deleted snapshot entry (one exact exception below).
D58_GUIDE_MOVES = {
    'proposals/pedagogy-packaging-reserve-20261102/guides/burpee.json': 'exercise-visual-2027/src/main/resources/guides/burpee.json',
    'experience-2027/src/main/resources/pedagogy/burpee.json': 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/burpee.json',
    'proposals/pedagogy-packaging-reserve-20261102/guides/box_jump.json': 'exercise-visual-2027/src/main/resources/guides/box_jump.json',
    'experience-2027/src/main/resources/pedagogy/box_jump.json': 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/box_jump.json',
    'proposals/pedagogy-packaging-reserve-20261102/guides/front_plank.json': 'exercise-visual-2027/src/main/resources/guides/front_plank.json',
    'experience-2027/src/main/resources/pedagogy/front_plank.json': 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/front_plank.json',
    'proposals/pedagogy-packaging-reserve-20261102/guides/goblet_squat.json': 'exercise-visual-2027/src/main/resources/guides/goblet_squat.json',
    'experience-2027/src/main/resources/pedagogy/goblet_squat.json': 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/goblet_squat.json',
    'proposals/pedagogy-packaging-reserve-20261102/guides/hip_thrust.json': 'exercise-visual-2027/src/main/resources/guides/hip_thrust.json',
    'experience-2027/src/main/resources/pedagogy/hip_thrust.json': 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/hip_thrust.json',
    'proposals/pedagogy-packaging-reserve-20261102/guides/reverse_lunge.json': 'exercise-visual-2027/src/main/resources/guides/reverse_lunge.json',
    'experience-2027/src/main/resources/pedagogy/reverse_lunge.json': 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/reverse_lunge.json',
}
# Claude's sole byte-exact exception: setup-hands min 0 -> -40, max 80 unchanged.
# https://github.com/paulhug/programme-sport/pull/285#issuecomment-6699635125
D58_GUIDE_MOVE_EXCEPTION = {
    'proposals/pedagogy-packaging-reserve-20261102/guides/front_plank.json': (
        '552d0b772edac51c4742ed30556b4450380e4428e4ec1e48bb4f2de79f8d3367',
        '5b6cd2f2e11b7034c5c9fb00ff8364460a935bb37a433f60f2551d96a551b64b',
    ),
}
D58_BASE_SOURCE = 'fd20d8ac26cc9d35c2f5fa39f0e4876a84eb079b'
D58_PATHS = frozenset(['app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFunctionalConvergenceTest.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ActivityFileImportScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AppLock.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Ask2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantContextPicker.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantResponderChoice.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/BackupPasswordDialog.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/BenchmarkScreens.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Brief2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/CalculatedPlanningActions.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/CapacitiesScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Chapters2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/CoachScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Diagnostics.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/DigitalBody2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/EffortFields.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/EntityLifecycle.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseExplorer2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/FeatureNavigation.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Forms.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/GlobalSearch2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/GlobalSearchHost.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Health2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAnalysisViews.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveBackfill.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveOverview.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAutoSettings.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBackupPanel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBackupScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBrief2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthCatchUp2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthCharts2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataEntry.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataImport.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthDataCoverageScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthEpisodeCorrections.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthEpisodeViews.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthHistory2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthImportDiagnosticPanel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthPendingImport.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthPeriodStatus.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthRecordViews.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSync2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSyncResultHost.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthTimelineViews.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/LiveSessionEditor.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/MapBackgroundPreference.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLoadStatus.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/NextSportSession2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ObservationProgressPanel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorLocationControls.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingPanel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingRuntime.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRoute2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutingCommandBar2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Pedagogy2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductActivityVisuals.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductHomeScreens.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Screens.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SessionCorrections.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SessionScore2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SettingsScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/States2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SyncHubScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SystemAppAuthentication.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Today2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/TrainingPages2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/WeekReview2027.kt',
 'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthDataEntry.kt',
 'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt',
 'app-ui/src/samsungAndroidTest/kotlin/com/programmesport/adaptive/NativeSamsungUpgradeUiTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/Health2027JourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthArchiveOverviewTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupAuthenticationJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDataImportTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectHistoryRevocationTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConvergenceReadingTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthCoverageJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthFreshnessCatchUpTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthHomeRestorationTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthMultiSourceJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthPointCorrectionJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungDiagnosticJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungEpisodesJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungHealthScreenTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungNavigationJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungPendingImportTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungUpgradeJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/AquaticCaptureTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/AquaticLearningJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/CloudAssistantTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/DataManagementJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/DiagnosticsSurfaceTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodyJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/EncryptedBackupIntegrationTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/EquipmentRangeJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/ExerciseIllustration2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/ExtendedRunningJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/FeatureDiscoveryJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/FeatureFinderRecipeTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/GlobalSearch2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/GlobalSearchIntegrationJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/GoalNavigationApplicationJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthAutoJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthBackupLaunchFailureTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthCatchUp2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistory2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSourceRevisionFailureJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSync2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSyncReadablePageTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapBackgroundPolicyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapFundDiagnosticsTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLayersTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreTransportTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreVectorContentCacheTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLoadStatusTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/NavigationRoutesTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/ObservationProgressJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OrbMoodComposeTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorFreeRecordedPageJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorJournalJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorJournalUiTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorLocationUiTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorMapLocationTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingOpenJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingWithoutNativeMapJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorUserJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/PedagogyResources2027Test.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/PhantomSessionJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/ProductNavigation.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/RadialMenuFirstFrameTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/RecetteGalaxyRegressionTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/SessionScore2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/StartupNavigationJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/StudioCaptureTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/TraceDeletionReceptionJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/UsabilityControlUiTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioAdvancedJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioSportJourneysTest.kt',
 'app-ui/src/withoutSamsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt',
 'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectArchiveTransport.kt',
 'data-local/src/main/kotlin/com/programmesport/LocalStore.kt',
 'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt',
 'docs/RECETTE-PROPRIETAIRE-V1.md',
 'docs/REVUE-CLAUDE-VISITE-FINALE-CI110.md',
 'docs/evidence/guides-reserve-claude-20261107/VERDICT-CLAUDE.md',
 'docs/evidence/preview-ci114-avd-20261107/README.md',
 'docs/evidence/preview-ci114-avd-20261107/accueil-upgrade.png',
 'docs/evidence/preview-ci114-avd-20261107/carte-upgrade.png',
 'docs/evidence/preview-ci114-avd-20261107/journal-final.png',
 'docs/evidence/preview-ci114-avd-20261107/orbe-clair-200.png',
 'docs/evidence/preview-ci114-avd-20261107/orbe-sombre-200-verifie.png',
 'docs/evidence/preview-ci114-avd-20261107/outdoor-fin-dialogue-verifie.png',
 'docs/evidence/preview-ci114-avd-20261107/outdoor-pause-verifiee.png',
 'docs/evidence/preview-ci114-avd-20261107/outdoor-suppression-confirmation.png',
 'docs/evidence/preview-ci114-avd-20261107/sante-40-familles.png',
 'docs/evidence/preview-ci114-avd-20261107/sante-diagnostic-40.png',
 'docs/evidence/preview-ci114-avd-20261107/sante-vide-sans-coche.png',
 'docs/evidence/preview-ci114-s21-outdoor-20261107/README.md',
 'docs/evidence/preview-ci114-s21-outdoor-20261107/accueil-apres-reouverture.png',
 'docs/evidence/preview-ci114-s21-outdoor-20261107/journal-sans-outdoor.png',
 'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-apres-suppression.png',
 'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-confirmer-suppression.png',
 'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-dialogue-fin.png',
 'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-live.png',
 'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-pause.png',
 'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthImportDiagnostics.kt',
 'domain-model/src/main/kotlin/com/programmesport/healtharchive/presentation/SamsungPresentation.kt',
 'engine-core/src/main/kotlin/com/programmesport/ConnectorRegistry.kt',
 'engine-core/src/main/kotlin/com/programmesport/DayWeather.kt',
 'engine-core/src/main/kotlin/com/programmesport/SelfCompute.kt',
 'engine-core/src/main/kotlin/com/programmesport/SessionTitlePresentation.kt',
 'engine-core/src/main/kotlin/com/programmesport/experience/search/GlobalSearch.kt',
 'engine-core/src/test/kotlin/com/programmesport/DayWeatherTest.kt',
 'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/ExerciseMotions.kt',
 'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/GuideThumbnails.kt',
 'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/IllustrationReview2027.kt',
 'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/Lcl37GuideMotions.kt',
 'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/explorer/RepTimeline.kt',
 'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/guide/Guides.kt',
 'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/rig3d/Motions3D.kt',
 'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/rig3d/MuscleZones3D.kt',
 'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/rig3d/Readings3D.kt',
 'exercise-visual-2027/src/main/resources/guides/box_jump.json',
 'exercise-visual-2027/src/main/resources/guides/burpee.json',
 'exercise-visual-2027/src/main/resources/guides/front_plank.json',
 'exercise-visual-2027/src/main/resources/guides/hip_thrust.json',
 'exercise-visual-2027/src/main/resources/guides/reverse_lunge.json',
 'exercise-visual-2027/src/main/resources/illustration-guide-admissions-claude-20261107.json',
 'exercise-visual-2027/src/test/kotlin/com/programmesport/visual/Lcl46GuidesTest.kt',
 'exercise-visual-2027/src/test/kotlin/com/programmesport/visual/ReceivedGuideCohort.kt',
 'exercise-visual-2027/src/test/kotlin/com/programmesport/visual/rig3d/FaultStudyTest.kt',
 'exercise-visual-2027/src/test/kotlin/com/programmesport/visual/rig3d/Rig3DTest.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/assistant/AssistantReadiness.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/body/DigitalBody.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/chapters/Chapters.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/chapters/RecordsWall.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/copilot/AskComposer.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/copilot/MorningBrief.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/copilot/Tomorrow.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/discovery/FirstUse.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/BackfillLedger.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthActivity.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthBrief.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthCardio.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthCatalog.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthDaily.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthFamilies.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthHistory.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthHome.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthMeasureNature.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSeries.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSleep.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSources2027.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSync.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/programs/BatteryJournalBinding.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/today/TodayComposer.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/training/LivePresence.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/training/PlanPreview.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/training/TrainingHome.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/training/TrainingReport.kt',
 'experience-2027/src/main/resources/pedagogy/box_jump.json',
 'experience-2027/src/main/resources/pedagogy/burpee.json',
 'experience-2027/src/main/resources/pedagogy/front_plank.json',
 'experience-2027/src/main/resources/pedagogy/hip_thrust.json',
 'experience-2027/src/main/resources/pedagogy/index.txt',
 'experience-2027/src/main/resources/pedagogy/reverse_lunge.json',
 'experience-2027/src/test/kotlin/com/programmesport/experience/chapters/ChaptersTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/chapters/ExperienceFinitionTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/chapters/ReferenceChapters.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/copilot/CopilotSurfacesTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthBriefTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthConvergenceFactsTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthEngineTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthHistoryReadingScopeTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthMeasureNatureTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSources2027Test.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncReadableTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthUniverseTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/pedagogy/PedagogyTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/training/LivePresenceTest.kt',
 'proposals/pedagogy-packaging-reserve-20261102/guides/box_jump.json',
 'proposals/pedagogy-packaging-reserve-20261102/guides/burpee.json',
 'proposals/pedagogy-packaging-reserve-20261102/guides/front_plank.json',
 'proposals/pedagogy-packaging-reserve-20261102/guides/hip_thrust.json',
 'proposals/pedagogy-packaging-reserve-20261102/guides/reverse_lunge.json',
 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/box_jump.json',
 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/burpee.json',
 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/front_plank.json',
 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/hip_thrust.json',
 'proposals/pedagogy-packaging-reserve-20261102/pedagogy/reverse_lunge.json',
 'tools/test_pedagogy_packaging_reserve.py'])
D58_FIX = {'files': {'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFunctionalConvergenceTest.kt': {'mode': '100644',
                                                                                                            'sha256': '5c03c89c9f2c795a04b119260582e1662d589c564b7cb766db1cc62c1d2b931c'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ActivityFileImportScreen.kt': {'mode': '100644',
                                                                                              'sha256': 'cf09931640b0e6903a092a694c812cf4fde44cf280ae201b5016aca6312404df'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AppLock.kt': {'mode': '100644',
                                                                             'sha256': '2ca3d945d4eefbf6ef53889645edf079c8927575e3d43cdca1906a4a7281b108'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt': {'mode': '100644',
                                                                              'sha256': '524a28bb0148fb97549690eebac25ccd720b89ab5e300c5dfd88fba95adf99ee'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Ask2027.kt': {'mode': '100644',
                                                                             'sha256': '1f708083eb2c3238791c7f36fa9a5690685df43c4c6afd588aedf4245feb2d30'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantContextPicker.kt': {'mode': '100644',
                                                                                            'sha256': 'ebd2d29bef3e063f274acb0fb7f75164a0935f907d5dcd4534c534c3ea0c4209'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantResponderChoice.kt': {'mode': '100644',
                                                                                              'sha256': '0490c227a59469d72b3f544000e4a2ad64f93f82b2676ee3792286bf8625f07d'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantScreen.kt': {'mode': '100644',
                                                                                     'sha256': '2ac822eb741cfb4f15a166d7390f22614224f4ea93c7e81f37e7ae55d5f15870'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/BackupPasswordDialog.kt': {'mode': '100644',
                                                                                          'sha256': 'd30a3653f19017fde3533d9d411225ce94a640d252eb91cc77748e6ad271f902'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/BenchmarkScreens.kt': {'mode': '100644',
                                                                                      'sha256': 'bac1cd9b7a09c27f240c7293b4045d331df857a42ff1c5edb6d78b02caebc6fc'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Brief2027.kt': {'mode': '100644',
                                                                               'sha256': '525084784cbaad60e7696080bb5f5c4e35717438dba168f6c149aba8b906cd13'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/CalculatedPlanningActions.kt': {'mode': '100644',
                                                                                               'sha256': '45ddf2442b1ba7648c2a78cdbf0e6f4c8cee844ebf04da97ef3dc60cf913187e'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/CapacitiesScreen.kt': {'mode': '100644',
                                                                                      'sha256': '6609108023e2322ef92bd333616860d8a8de0af9253734b0648aed9312ab2dac'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Chapters2027.kt': {'mode': '100644',
                                                                                  'sha256': 'd24f62d1faac93cd19d3ebefe63b9da2b78d5921e2b1c7c59555043de4b3b0c6'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/CoachScreen.kt': {'mode': '100644',
                                                                                 'sha256': 'efd62230faf89b499a2f88ce25fb0de3da6f9ad61217f6eb6e58f72334521735'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Diagnostics.kt': {'mode': '100644',
                                                                                 'sha256': '41c376ffe63dd4801fa3305b4887f2c15e7aad3eabb09d580667cec2e6aacbbf'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/DigitalBody2027.kt': {'mode': '100644',
                                                                                     'sha256': 'ef5c46f8bd667653a7fd7563af783a33a8806c9764c2b471a1620141a02a2654'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/EffortFields.kt': {'mode': '100644',
                                                                                  'sha256': '5f28bfe424a3e968a4768dc737c700282a3b399ef991ac1da2c7af2d35931730'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/EntityLifecycle.kt': {'mode': '100644',
                                                                                     'sha256': '9a690bba5187cebbeff4e02f05364649fd8f1b6ec6055cbc111109e5e0505200'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseExplorer2027.kt': {'mode': '100644',
                                                                                          'sha256': 'fa2748bcac491d5f15fdb734302bc78481305755c5980883da3405ca3697e99d'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/FeatureNavigation.kt': {'mode': '100644',
                                                                                       'sha256': '66f117388350ca4492a2a944611e21ed6c227da9516f055d3cc5cb282153e1bd'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Forms.kt': {'mode': '100644',
                                                                           'sha256': '348b44a81880a32b4a8fef6165e7ae994d7b939ae4fcd7a56339042666f2759e'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/GlobalSearch2027.kt': {'mode': '100644',
                                                                                      'sha256': '32743493ef077a967d91ae9b8ad33cfba5e554d862401be20c4f419e38403e7f'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/GlobalSearchHost.kt': {'mode': '100644',
                                                                                      'sha256': '93c539608fb19d7c4dd19fb57b7646352eea1c499a15c6321fed13783fa154af'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Health2027.kt': {'mode': '100644',
                                                                                'sha256': '570df90d51a6e6a0152430fce5e96374ed7289e983eda8c97a87fbd2929f814d'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAnalysisViews.kt': {'mode': '100644',
                                                                                         'sha256': 'a83bda68e8c2399f446d04a81180e7c8cbebbd7b4f66caacb925d6be154d59b1'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveBackfill.kt': {'mode': '100644',
                                                                                           'sha256': '3970489dfcbe58e922252ec9588552daa0aac3ef5862778ddfcdc6d43829cf91'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveOverview.kt': {'mode': '100644',
                                                                                           'sha256': 'a70ef138e088c76584113d137d03c54199f97f1e0f1937ee3adf0cdeaf52023b'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAutoSettings.kt': {'mode': '100644',
                                                                                        'sha256': '131f1ce7ecdf131df643da540e9edabf1064a7e39bcaccf8e8927cd802d46bf2'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBackupPanel.kt': {'mode': '100644',
                                                                                       'sha256': 'd06fe8970c88a86a8743112f33747db0e7156a219e508417cccb9c113254d013'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBackupScreen.kt': {'mode': '100644',
                                                                                        'sha256': 'e366347605d802964bfeb48006908d3abff832bd13142d4a10415c14d0d76231'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBrief2027.kt': {'mode': '100644',
                                                                                     'sha256': 'c60032d335e2d245f321518b9c852d5ef3991efa9357dec8f04304a02592f2e9'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthCatchUp2027.kt': {'mode': '100644',
                                                                                       'sha256': 'b8a29f51acf701a88b42f434a527501c849f878a8d485c936ca6e61683531c91'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthCharts2027.kt': {'mode': '100644',
                                                                                      'sha256': '37c163c81d3c5320a90e25f59ed940fab8b360978cc3eb0f7249a7ee6601b9d9'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataEntry.kt': {'mode': '100644',
                                                                                            'sha256': '2d88eb8f50f497e7982ad4ea1525cb4692e044ca0a25f1b88bac781de52332be'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataImport.kt': {'mode': '100644',
                                                                                             'sha256': '4407acb85c296520623baeaa4f0fbb709d507a0d4d8b396e2d2b4ab11b88bb30'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectScreen.kt': {'mode': '100644',
                                                                                         'sha256': '310d1a8cd9e07b2b38922168100d8cc9174c376e7272c2ec945cdc05faded2e2'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthDataCoverageScreen.kt': {'mode': '100644',
                                                                                              'sha256': '2d0ec3f9a025c5cad91f66efaf264b17acd0445dfa4cb94b640382b05b7302b4'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthEpisodeCorrections.kt': {'mode': '100644',
                                                                                              'sha256': '5a933b8f4578e2192e9e2bea7e37ae3f5921c6131da9c09f6d7c0d357512cc76'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthEpisodeViews.kt': {'mode': '100644',
                                                                                        'sha256': '0d3f83e96ad23a494b75a7775a8049a354b02d1f50a2568272ce68d9fc6e7b98'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthHistory2027.kt': {'mode': '100644',
                                                                                       'sha256': 'afec5d3b24954a5eb3c664ff5b12277d48e8f4de9ad468ef75ea5933bfc68875'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthImportDiagnosticPanel.kt': {'mode': '100644',
                                                                                                 'sha256': '5174f3425b401b08da3586f75f0afc9374148b8d71588ef03b0ccab19307b10f'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthPendingImport.kt': {'mode': '100644',
                                                                                         'sha256': 'c3572c8f2bd6ba730c2ac1a6572b4f226b92204d1e3407cd0d5aa0ef7043a95a'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthPeriodStatus.kt': {'mode': '100644',
                                                                                        'sha256': '1b7bcb8c97eb0ef7af01d010ce858418a8bc3b5ef62a48c038567ddbded57750'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthRecordViews.kt': {'mode': '100644',
                                                                                       'sha256': '6c68c1a627409020f7f161e66da9341f3c8663e21c8f76240c20637c24b4a9da'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSync2027.kt': {'mode': '100644',
                                                                                    'sha256': 'df3e09344dc33840db0d708ae6247c848ffc40d116fe3aff0bb841cc7668aeed'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSyncResultHost.kt': {'mode': '100644',
                                                                                          'sha256': 'bd35836cdd9ea65f5a20bbf2ec1473d383806d578a3a7ed40831ebd571fe1f3d'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthTimelineViews.kt': {'mode': '100644',
                                                                                         'sha256': '95373976ffcd341b0e8e71a0d4b8b0d4b4925b12f75ff74f098369d493015553'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/LiveSessionEditor.kt': {'mode': '100644',
                                                                                       'sha256': '649612a88f66b26ad2e68ab4fa1834d7260c07295a1268e5ecb6731238c59985'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt': {'mode': '100644',
                                                                                  'sha256': '589df36602b7118317e8600662849eb18a8b92ccd5769f8f646daf8be261d8e3'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MapBackgroundPreference.kt': {'mode': '100644',
                                                                                             'sha256': 'aa5b75f4b247d3943cf961b4025fc74af44f61f9de66f2b48d2f7d64625e34eb'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt': {'mode': '100644',
                                                                                           'sha256': '7f6cbe63cb33fe70ff48fb24f4e1fad0cfe751295898e7f520d95f02fd8fb188'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLoadStatus.kt': {'mode': '100644',
                                                                                   'sha256': 'c3c9f0f697f6c075836d95df5c4699e5b0c35cc43c78e11a36fb715e9a5de6bd'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt': {'mode': '100644',
                                                                               'sha256': 'be81ebe3fe9fb550bd0f8f71b802315ffea592881a49dca1ffac32d77b019e70'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/NextSportSession2027.kt': {'mode': '100644',
                                                                                          'sha256': 'a5be8616afce2d23c57c82fc09a8185f2b0f2894511e7aa17b9425b021d7be98'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ObservationProgressPanel.kt': {'mode': '100644',
                                                                                              'sha256': 'ee96a9b07cf0447c1ec685a335aff8f5c78fbb1bd46bd1607073203487a687af'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorLocationControls.kt': {'mode': '100644',
                                                                                             'sha256': '0821c5a741d07c36c5dca3d0b396845bb0a5af9a4aa132898b20fe665e102bcf'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingPanel.kt': {'mode': '100644',
                                                                                           'sha256': '8fbe175c662cdfe461e0832240cbbf8f5e363b12324aa55df0317bf8a8e80a21'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingRuntime.kt': {'mode': '100644',
                                                                                             'sha256': 'b19b79557329f5ec6c4b719988da14a38d93ffd0ff4abd8c2c498ec3c435862e'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRoute2027.kt': {'mode': '100644',
                                                                                      'sha256': 'd68284a46d6e9eef89c03c15bcd0ff5efc4ebb347772693d7eb02de730df963b'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutingCommandBar2027.kt': {'mode': '100644',
                                                                                          'sha256': 'ff2180126d6047b0367996744a72600e41b9cbc44805a5853db4abe3027d7de7'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Pedagogy2027.kt': {'mode': '100644',
                                                                                  'sha256': '5b31b9db3aa78e30a3df3ce1950594cbafeef705b4b027250fae9eb31d030dc0'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductActivityVisuals.kt': {'mode': '100644',
                                                                                            'sha256': 'a99cf2c4ccf130ea519f11e25c521db6597873b4624503297cab5a31819d1bec'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductHomeScreens.kt': {'mode': '100644',
                                                                                        'sha256': '390ab168d8073f605a8585bce0280d963ab874a33d99c786fb0792407f17c66c'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt': {'mode': '100644',
                                                                                  'sha256': 'f90068a423c1964a56f4c0c0f61d94059f20b08d900f4fe4777ff364d2767679'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Screens.kt': {'mode': '100644',
                                                                             'sha256': '802ecc8f634ae3958a15c3aa004533b31225c7e99c08fa2a2d2dc6d912ead063'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SessionCorrections.kt': {'mode': '100644',
                                                                                        'sha256': 'b691981dada3f29251c65920c64820ec837886a42eb860da9736e62b523b827d'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SessionScore2027.kt': {'mode': '100644',
                                                                                      'sha256': '9290a83e880852cd82edf6fbf958d801a289cb6104db930378cb2ee80bf1bf4c'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SettingsScreen.kt': {'mode': '100644',
                                                                                    'sha256': '0830719098fb6628115bd16950e1a914ac24de56c21d8c4d7cf103ae8cf47bcf'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt': {'mode': '100644',
                                                                               'sha256': '5a9b06f3952cd6cb3719c150cf891d9fe933c1a4ee1c5ec4cf1f32b0d643ccd5'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/States2027.kt': {'mode': '100644',
                                                                                'sha256': '46908fa02eb6c62fb4377b93c3dee33cb60f16028f0bac15ac87b356ffbc9ed6'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SyncHubScreen.kt': {'mode': '100644',
                                                                                   'sha256': '51e0792bd2a398dce62e897b74d12eb0ec89445b9f638eef2dd5262ccc9fcd67'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SystemAppAuthentication.kt': {'mode': '100644',
                                                                                             'sha256': '6abb8fb19aa4ace5444a3ff55eec85fce92dfe3323604a99ee5a1f2c5bdaa7cc'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Today2027.kt': {'mode': '100644',
                                                                               'sha256': '1f63165c2483c29e8d9f69cbe945981fd5dc87e199df3809c13e4309dbe93f55'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/TrainingPages2027.kt': {'mode': '100644',
                                                                                       'sha256': 'e3a8ff44d021d03ae1fb0787f76afa8a6631db111f89b201cfec0205c1e21a98'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/WeekReview2027.kt': {'mode': '100644',
                                                                                    'sha256': '723a3bd83c229686a2394a34a08152bc4d4de5bed713999676c19eea9212f2bf'},
           'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthDataEntry.kt': {'mode': '100644',
                                                                                               'sha256': '81aaa75c966c3480aadfd12b926b861f8181dc9b98cba1038850618afde8da3e'},
           'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt': {'mode': '100644',
                                                                                           'sha256': '788481b2a058eaf31e01f5394e63d78beaaf1b5c792601056ad1454f6cec6847'},
           'app-ui/src/samsungAndroidTest/kotlin/com/programmesport/adaptive/NativeSamsungUpgradeUiTest.kt': {'mode': '100644',
                                                                                                              'sha256': 'a15be618650ca77b5d37df5d9cd56aee5fafde638401031c8331503cf61cd43d'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/Health2027JourneyTest.kt': {'mode': '100644',
                                                                                                  'sha256': '063cd64d771c3292679cf188969150f36b894cce0696bcb4ed418620cff37fe2'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthArchiveOverviewTest.kt': {'mode': '100644',
                                                                                                      'sha256': '89db48f88994358aecba9e0926027ccec54b1878308b065db813c4382210c2f6'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupAuthenticationJourneyTest.kt': {'mode': '100644',
                                                                                                                  'sha256': '577d18fc57d9dfbbd1799c7e2c8d577667498aa4a4215afee8068d7009ad3671'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupJourneyTest.kt': {'mode': '100644',
                                                                                                    'sha256': 'c161c01618e95ccdcfbba249cee1a9bc557435ffe9c106cc0f0c6ad8a97a55e3'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDataImportTest.kt': {'mode': '100644',
                                                                                                        'sha256': '34889ab74fff29acef017753e19d7b104c5463e8c3c32f462da4503f8033697b'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectHistoryRevocationTest.kt': {'mode': '100644',
                                                                                                               'sha256': 'e9cc956e1079c907f5e5a19c37f84c38157a6fc7e2be46f72735086465ac1a04'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConvergenceReadingTest.kt': {'mode': '100644',
                                                                                                         'sha256': 'b66e590e06043324827268c732e293d6480bd3b8b2028937e91fa298a497911c'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthCoverageJourneyTest.kt': {'mode': '100644',
                                                                                                      'sha256': '161cc21004021b22b7bb6ba62e62b74397b8e4c2395915305fe9a9b31782bd74'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthFreshnessCatchUpTest.kt': {'mode': '100644',
                                                                                                       'sha256': '646b18c04fab005d14f24dde2d4da0b624f7a9c70628fcbcfcfea573985f5348'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthHomeRestorationTest.kt': {'mode': '100644',
                                                                                                      'sha256': 'aa136999ff38292775e0e3cabbe54ba68b290b299eb9cb5bae5904b8daab0344'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthMultiSourceJourneyTest.kt': {'mode': '100644',
                                                                                                         'sha256': 'b310da55e9e5a482f755a24c3aa8fe68f534f2bffdd9ca43c07f5079f9bc62a9'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthPointCorrectionJourneyTest.kt': {'mode': '100644',
                                                                                                             'sha256': '0f5e121ba863bb6136428928899407ad62f900256248f4f9c60b0ac5d51a3bcf'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungDiagnosticJourneyTest.kt': {'mode': '100644',
                                                                                                         'sha256': '1cabe1e2779ae3f7b81f0d7bb0157df219e75678129d0b74e96841400cb91bc2'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungEpisodesJourneyTest.kt': {'mode': '100644',
                                                                                                       'sha256': '25a73e53b5e207c4ae46575cce0aa429c40fad1386d21cb1ee1cf0a82c891afe'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungHealthScreenTest.kt': {'mode': '100644',
                                                                                                    'sha256': '403297fd196cf465e695ad7abf8974771a9522da9be59c0427e6cc915fc0e0c4'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungNavigationJourneyTest.kt': {'mode': '100644',
                                                                                                         'sha256': '2aba36bc1feeea0ee0a7105e5fcd5325f944e88d4c59fcaa070bba08b2394a07'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungPendingImportTest.kt': {'mode': '100644',
                                                                                                     'sha256': '2d9a18a0fa346da50a6732b3c3275f335a5e1825672c61e37ca3b1cfbade0836'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungUpgradeJourneyTest.kt': {'mode': '100644',
                                                                                                      'sha256': '7404b4c70812b4b88e7be6b49525c0392409f63a45cbe3043faaba39242e3c4c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/AquaticCaptureTest.kt': {'mode': '100644',
                                                                                        'sha256': '4893aad3e81a4c9e8e9db34c2153844249ba50e12b1d96b175b8588771b8ea97'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/AquaticLearningJourneyTest.kt': {'mode': '100644',
                                                                                                'sha256': 'e6e196d368ae419b13a57cabdfa323b413bdc462c8f2dbb086207089c489564a'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkJourneyTest.kt': {'mode': '100644',
                                                                                          'sha256': 'fc17e3b9d952883ea6352afef488b1828c84fa6ecb564052922758e96c774844'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/CloudAssistantTest.kt': {'mode': '100644',
                                                                                        'sha256': '9250c1d1b825996c4ec285bddb889be92f9088fe962e4c2180698f8007584f44'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/DataManagementJourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': '661e3fb4a6fa1d7ed96de7cbf338abd08ff734f263af0cdccc253d4fc66f7c21'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/DiagnosticsSurfaceTest.kt': {'mode': '100644',
                                                                                            'sha256': '09713c9e5e1af89aaf48e93f0ef5c2fb909ce26908044df3b4da642f1515016f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodyJourneyTest.kt': {'mode': '100644',
                                                                                            'sha256': '18356b2ecf9349202393f710f32718893715a61e2772060eecd835dbb6e3f1e3'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/EncryptedBackupIntegrationTest.kt': {'mode': '100644',
                                                                                                    'sha256': '6f6bc97f066f139168152a12acecec61886aee468157a0d292be13d8cfe71ec8'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/EquipmentRangeJourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': 'd1af46d2124dd2d47d08908c4a38f7904305cc593da2a3aa6b037ce4e6893bd3'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/ExerciseIllustration2027JourneyTest.kt': {'mode': '100644',
                                                                                                         'sha256': '4e81aa5f640532d17611dfd73460052e9d3b95cb6f86135a9cae77eb4c4d47d2'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/ExtendedRunningJourneyTest.kt': {'mode': '100644',
                                                                                                'sha256': '8300c8c0e80cfdae60b89e2c3aea5096c38e26fca1d33a3d7c4267ebe33fee43'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/FeatureDiscoveryJourneyTest.kt': {'mode': '100644',
                                                                                                 'sha256': '4ee015e8039541f95d0e6f13b713a79e30962db5528c443047c8b5277dd7c859'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/FeatureFinderRecipeTest.kt': {'mode': '100644',
                                                                                             'sha256': '45939ca979f4d57f74fdd5e8e62e922e7d1f4b5493e73ec72541fbcb9ef1cf4d'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/GlobalSearch2027JourneyTest.kt': {'mode': '100644',
                                                                                                 'sha256': 'c34f85d2eb65cdb22c51e55c752fe73e34f8f78b716efa7d7b75aa7ede62f678'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/GlobalSearchIntegrationJourneyTest.kt': {'mode': '100644',
                                                                                                        'sha256': '405954bc39766996cdf93a139e19083266f336ecf5f11546d6fec74657a8470c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/GoalNavigationApplicationJourneyTest.kt': {'mode': '100644',
                                                                                                          'sha256': '7d8a1c3fb9afffc88766866d3034479a3652e02aa51d9600ea447625f0c94bc2'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthAutoJourneyTest.kt': {'mode': '100644',
                                                                                           'sha256': '367d6292f1759f7564d2e02be6c77a546e1b5c98687b3787d344c59a450584c5'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthBackupLaunchFailureTest.kt': {'mode': '100644',
                                                                                                   'sha256': '24f53e594ef4fa934b3491ba9d91190d87469cb6e676f54e7175375dd61c587e'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthCatchUp2027JourneyTest.kt': {'mode': '100644',
                                                                                                  'sha256': '57a0b9b3ee729c647ced2286682b633df05ad1595a6fbe0e9c610285cd7edbe2'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistory2027JourneyTest.kt': {'mode': '100644',
                                                                                                  'sha256': '29030c5de19acef9607d2a1cd85b85d1abe16d28f805e2b26dc51af2c91478f6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSourceRevisionFailureJourneyTest.kt': {'mode': '100644',
                                                                                                            'sha256': '9ff38f3265406c1eeb8d77740251d90b3202b89d82300b2812d0c451370b024f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSync2027JourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': 'b957377facec04b2afe3c52705c9df818301e8f2cb843c631ac78f6fcbea8ce6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSyncReadablePageTest.kt': {'mode': '100644',
                                                                                                'sha256': '43945bc8b0629406de5c864159cd1d6ec0d070bd70cae9bb2fc966d1a6223063'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapBackgroundPolicyTest.kt': {'mode': '100644',
                                                                                             'sha256': '2bdc0c5ce844e0fb886240fd45be3d4f99d97eb9062efd2d0edf5b841ecd0bc6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapFundDiagnosticsTest.kt': {'mode': '100644',
                                                                                            'sha256': 'af1b188d122cf69df1b1e7d5c7bb429bb8733706c9d5e726e0228110842fb51f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLayersTest.kt': {'mode': '100644',
                                                                                   'sha256': 'ee3fc649a923408b67c5dedac060e84745d3e5eac5347c71c42830afbb66cb70'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreTransportTest.kt': {'mode': '100644',
                                                                                           'sha256': 'badcd7982cf3fe9f3a45837e092f8f3f849d4f3621591de00020b9dbcc2f69de'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreVectorContentCacheTest.kt': {'mode': '100644',
                                                                                                    'sha256': 'ee879a4d6972daa3112ce14b5c6b009e98530ec9459468d0ea333f060c0b359c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLoadStatusTest.kt': {'mode': '100644',
                                                                                       'sha256': '7c61231207f92baffcc4c7d6154423dc0249dacd0a90d6cb9fa65f37ceb81af6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/NavigationRoutesTest.kt': {'mode': '100644',
                                                                                          'sha256': 'eabf7751f449f36a96950fb7527f6247279cbcfe22afb9b7a77f379fc6d30ad8'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/ObservationProgressJourneyTest.kt': {'mode': '100644',
                                                                                                    'sha256': '03cd4e3a1d507f3a90ff6341213423f386d9e759f6a39c750ed0f124763379cd'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OrbMoodComposeTest.kt': {'mode': '100644',
                                                                                        'sha256': 'be977839778eb7d13330f34777df2b5bdc243a78e4049f2c58ac6d47b36f1d1d'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorFreeRecordedPageJourneyTest.kt': {'mode': '100644',
                                                                                                        'sha256': '154bb61d42b545ca6a894cddef91be5b1e73c5b035032b82d07b7f8e5201b3a1'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorJournalJourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': 'bff23bda9e4195200fe6eeb970644d955b3fa463c58098dab7d9bd2547a46b81'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorJournalUiTest.kt': {'mode': '100644',
                                                                                          'sha256': '5964c8bddc2ab993469bbb0c0565cf98226f2ee064a4ed63657f95d19664f070'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorLocationUiTest.kt': {'mode': '100644',
                                                                                           'sha256': 'b6a17778f0c3a9c1df3a556e61f764a277322cd75489f8e342d4b180db74f676'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorMapLocationTest.kt': {'mode': '100644',
                                                                                            'sha256': '1921ac8e2d0f4cbf8c645a928f5a2dfb754ea1f9d81327084791f5063b341d96'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingJourneyTest.kt': {'mode': '100644',
                                                                                                 'sha256': '81226a941c0fea3ddd84a4ffc0e463f20a6526e9c2714d3ed325ce888c80ad92'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingOpenJourneyTest.kt': {'mode': '100644',
                                                                                                     'sha256': '9f33803351d3862132a03a78c92f136a7a563c58e88d5e022b476a9675fdc64e'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingWithoutNativeMapJourneyTest.kt': {'mode': '100644',
                                                                                                                 'sha256': '16c4c7301dcd1802d63ec326a9dfa742164b39fe45d06977424c5a57e08830fc'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorUserJourneyTest.kt': {'mode': '100644',
                                                                                            'sha256': '8cc34859946d3f7d9c57d441bce618fcde7e35ac74478fcd7b36d0cf6323a699'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/PedagogyResources2027Test.kt': {'mode': '100644',
                                                                                               'sha256': '35c9d2ca98491cf670682f4a63f6ab43aaf955694a5cd0b00245e5a585dabd4c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/PhantomSessionJourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': '5f70a8a50deb5cbcc3ebb2970fdf7b1c600463b253cda0a72185c2738670f06f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/ProductNavigation.kt': {'mode': '100644',
                                                                                       'sha256': '5f7f82e9e7ad81a3caea1e810c1d4f58a02d8e2799830fd53831353613710517'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/RadialMenuFirstFrameTest.kt': {'mode': '100644',
                                                                                              'sha256': '5ba07930121735b12d37e6f00a2fa8d1974b6c12724d1d109e1c6a5ccacb78bc'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/RecetteGalaxyRegressionTest.kt': {'mode': '100644',
                                                                                                 'sha256': '4e7ce900a49c3b78e7f6e7b38448467ca5e0f3f189dcf7a091d49d3247fe616c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/SessionScore2027JourneyTest.kt': {'mode': '100644',
                                                                                                 'sha256': 'a8f0d8146d69277394d05e9d1da5acd05aebdfc0029d020492fbb41bfe79a437'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/StartupNavigationJourneyTest.kt': {'mode': '100644',
                                                                                                  'sha256': '5305ec85f96183489b2fdd1287e179d0ffad736d11f18beb1c71f949a0e26aee'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/StudioCaptureTest.kt': {'mode': '100644',
                                                                                       'sha256': '53c6b266c6ca4b9a8cd52c2032002f0c4b119984af5f77b400827b38e7d22cd6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/TraceDeletionReceptionJourneyTest.kt': {'mode': '100644',
                                                                                                       'sha256': 'd82210cbad8510c9bd423bef43a9e63dbbe2960f849f801b5a845446c3a1ddc5'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/UsabilityControlUiTest.kt': {'mode': '100644',
                                                                                            'sha256': '098f95765b1e1f7d1d20a859fb22221fb538b84dc25ee56fe27ad43d5300a3e4'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioAdvancedJourneyTest.kt': {'mode': '100644',
                                                                                                      'sha256': 'f0d16c83d1475c6cd9719407a9674811702700b5b868222aaa50569e9db3350c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioJourneyTest.kt': {'mode': '100644',
                                                                                              'sha256': 'f999f331c27b5e25162c352217b31c3b4a83fdb1eafbbe2f14cce437f9dbf9bb'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioSportJourneysTest.kt': {'mode': '100644',
                                                                                                    'sha256': '82ac7c0dc3f4ff343ab25ed45e967d16db46484d7da3508d0b9e3e229a5fb7de'},
           'app-ui/src/withoutSamsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt': {'mode': '100644',
                                                                                                  'sha256': '2824a0ea82609b52f32eccc47a843cd53aea33a8d2c8ca06092ffaf3e7744a52'},
           'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectArchiveTransport.kt': {'mode': '100644',
                                                                                                            'sha256': '679aec2c725ca3becc5854b84e576649f3644f65766a289f50ab5ab0be695d32'},
           'data-local/src/main/kotlin/com/programmesport/LocalStore.kt': {'mode': '100644',
                                                                           'sha256': '8c36a51637e58f4a8efa0ef8e4d524480398c77cf5ad7c01c4d84a8c1aa44923'},
           'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt': {'mode': '100644',
                                                                                              'sha256': '7e2c2474548232673a3bfe9906bec07d8c066ae157ef85b18f056e5d1a694bfa'},
           'docs/RECETTE-PROPRIETAIRE-V1.md': {'mode': '100644',
                                               'sha256': 'c81ef9fb1e84aaf7066519cc50dba3c73c1449ee169e5b0309e520684d5ee9ad'},
           'docs/REVUE-CLAUDE-VISITE-FINALE-CI110.md': {'mode': '100644',
                                                        'sha256': '5281a1f7b8d1c67489538234cbfd3110779a8705c6a1d5d54c33d3bd6f6f88cc'},
           'docs/evidence/guides-reserve-claude-20261107/VERDICT-CLAUDE.md': {'mode': '100644',
                                                                              'sha256': '0dd4dcfe8f747a0b93a9b552ef88328dfdf9c3f39bbbc2303355179ef451c14e'},
           'docs/evidence/preview-ci114-avd-20261107/README.md': {'mode': '100644',
                                                                  'sha256': 'caf6f305a2dac4af9dca05b511780d580d36e9b1fe161dcdd86846c1476b5518'},
           'docs/evidence/preview-ci114-avd-20261107/accueil-upgrade.png': {'mode': '100644',
                                                                            'sha256': '073ba70f2ea7c031d52bb3ee25b79f16ba0d885b56f172d98e99295e84c80636'},
           'docs/evidence/preview-ci114-avd-20261107/carte-upgrade.png': {'mode': '100644',
                                                                          'sha256': 'c579e93a07d21b91d01c7ef4cdfb7f3897f9bd9ac7e7c07ab6630a6f4712f399'},
           'docs/evidence/preview-ci114-avd-20261107/journal-final.png': {'mode': '100644',
                                                                          'sha256': '1c02444fbbd427ed06c352004f16ad597253e135b7f4f25553b23d68aa62c47f'},
           'docs/evidence/preview-ci114-avd-20261107/orbe-clair-200.png': {'mode': '100644',
                                                                           'sha256': 'ab3aa0c13ef8d8d32299fc13081f79acf23c67d9066856693e97bd09eca6f819'},
           'docs/evidence/preview-ci114-avd-20261107/orbe-sombre-200-verifie.png': {'mode': '100644',
                                                                                    'sha256': 'b79689ca5290ed32f374906e9de771b21ab8938e02348aef74a27c6e518bf8eb'},
           'docs/evidence/preview-ci114-avd-20261107/outdoor-fin-dialogue-verifie.png': {'mode': '100644',
                                                                                         'sha256': 'e53b92b6f3f6f677226aa4ecc3f95c239efca22e772ab7374dcee9f2ce84ac43'},
           'docs/evidence/preview-ci114-avd-20261107/outdoor-pause-verifiee.png': {'mode': '100644',
                                                                                   'sha256': '96adaf37a8e196c58fcab4c8e83fa4ccf9a8b08b27867682e5b8caecf96c82cd'},
           'docs/evidence/preview-ci114-avd-20261107/outdoor-suppression-confirmation.png': {'mode': '100644',
                                                                                             'sha256': '1207a4749a4b09a52f8c28bd5a82c816d9c1914716ec29d7e485ebead76cb349'},
           'docs/evidence/preview-ci114-avd-20261107/sante-40-familles.png': {'mode': '100644',
                                                                              'sha256': '2d0e208479949feebb0def37e56acad64cc76164822c541c821881350428283d'},
           'docs/evidence/preview-ci114-avd-20261107/sante-diagnostic-40.png': {'mode': '100644',
                                                                                'sha256': '3784f16d56f8ecee31dfe81cedb955df5743e7f42134173f4c094f33a1b580af'},
           'docs/evidence/preview-ci114-avd-20261107/sante-vide-sans-coche.png': {'mode': '100644',
                                                                                  'sha256': 'c5c83e6836f04cb41ba64512343057e9829ad7c410becfc33bac25f84021ef56'},
           'docs/evidence/preview-ci114-s21-outdoor-20261107/README.md': {'mode': '100644',
                                                                          'sha256': '43d03ff98541363147ee33ad0ff99510d69bd7ddc8aa2669173f80d179c1d6c2'},
           'docs/evidence/preview-ci114-s21-outdoor-20261107/accueil-apres-reouverture.png': {'mode': '100644',
                                                                                              'sha256': '3010f10a286c99df64a40a82b895ebe70bb878bb7f2b9fce5b1d10144f818885'},
           'docs/evidence/preview-ci114-s21-outdoor-20261107/journal-sans-outdoor.png': {'mode': '100644',
                                                                                         'sha256': '53453ae795bb9bf553185c4b3cf11fe44b011c04cc72a8ae2343bfdd10ab0600'},
           'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-apres-suppression.png': {'mode': '100644',
                                                                                              'sha256': '66ca00e8962d47682c5514188fe361ffbf81ce38257644ed160908b451d9a654'},
           'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-confirmer-suppression.png': {'mode': '100644',
                                                                                                  'sha256': '61907f1c0f858662c6966a968860592245001593336aadcfbedda174e6079655'},
           'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-dialogue-fin.png': {'mode': '100644',
                                                                                         'sha256': 'd342cec1b8d1108552cb8aea4de54322721673315868567b35688f7ec15216d0'},
           'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-live.png': {'mode': '100644',
                                                                                 'sha256': 'fa8d932048b8a47dd0725d3bdd610457a48800412f8026f0baa2ebf65812abb5'},
           'docs/evidence/preview-ci114-s21-outdoor-20261107/outdoor-pause.png': {'mode': '100644',
                                                                                  'sha256': '816a11c7ebce669e3f626628c318c7e9a764630eeac0ad046b50b7a973ded6cf'},
           'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthImportDiagnostics.kt': {'mode': '100644',
                                                                                                        'sha256': 'f29046b91c80abbc677ad4904580d0ed07a6357f63bb22db3bf134bf0a2f021f'},
           'domain-model/src/main/kotlin/com/programmesport/healtharchive/presentation/SamsungPresentation.kt': {'mode': '100644',
                                                                                                                 'sha256': '41e20651ba22ab90254ecc600a51b36335cd9a1349b7a6e601aa18c1953ee559'},
           'engine-core/src/main/kotlin/com/programmesport/ConnectorRegistry.kt': {'mode': '100644',
                                                                                   'sha256': '013482d8566583504a5e2d8cb3a922b9bf224ce9cd5127e182d17d763abc6d31'},
           'engine-core/src/main/kotlin/com/programmesport/DayWeather.kt': {'mode': '100644',
                                                                            'sha256': '446c87189d4e9e44a8806baf6298ce2a097d927cdb36b065822cdb399eac61ce'},
           'engine-core/src/main/kotlin/com/programmesport/SelfCompute.kt': {'mode': '100644',
                                                                             'sha256': '4a51c1b98974642b32d562c0ebd1024d2430d5d9f7c86ac4df7535d8f927de95'},
           'engine-core/src/main/kotlin/com/programmesport/SessionTitlePresentation.kt': {'mode': '100644',
                                                                                          'sha256': '7deb229f885aec645f39057edf292e27e96d9a7865c46aae28c586f72f8649ea'},
           'engine-core/src/main/kotlin/com/programmesport/experience/search/GlobalSearch.kt': {'mode': '100644',
                                                                                                'sha256': 'e2357c5ad01bcbeeddbab4f016d2dd4c4b40322f1c4ba068b56448fb659aeb60'},
           'engine-core/src/test/kotlin/com/programmesport/DayWeatherTest.kt': {'mode': '100644',
                                                                                'sha256': '2bb91a6e61cd60290c847b0bec4f6b163df2ef115a9500aabeecc37c04c8333d'},
           'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/ExerciseMotions.kt': {'mode': '100644',
                                                                                                 'sha256': '008e9647327d79af0a43c53541e06e3f5bc23fd2f9cc053c0618e72ded51e144'},
           'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/GuideThumbnails.kt': {'mode': '100644',
                                                                                                 'sha256': '3115a9b8ebe773207a7d85e018b95f343bf7911d2bfff2961fe7c908a549568a'},
           'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/IllustrationReview2027.kt': {'mode': '100644',
                                                                                                        'sha256': '1446c6f9a4bf3d40e6eb808df5fc6218df825eefb0c02d3abe47fb86af9d6ff6'},
           'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/Lcl37GuideMotions.kt': {'mode': '100644',
                                                                                                   'sha256': 'c8bce766f9f7cf3ae70d1c241ce7c9d2a5007f741d1eff339c3d3859bc893f5f'},
           'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/explorer/RepTimeline.kt': {'mode': '100644',
                                                                                                      'sha256': 'd9e14678259d84810816b9d0db2b9be8b858493874311af9610becd89c977a88'},
           'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/guide/Guides.kt': {'mode': '100644',
                                                                                              'sha256': '4ac098a1246e6bd931e9b5403f4e12ae66308a292fd90586398f76eb1adcf53a'},
           'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/rig3d/Motions3D.kt': {'mode': '100644',
                                                                                                 'sha256': '244312d3aa50693bbd693702cb1a5e8394c1df816e80e80b7469caba72412bc8'},
           'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/rig3d/MuscleZones3D.kt': {'mode': '100644',
                                                                                                     'sha256': 'c0e4f7e11c42592505bf8262d41a9c2d3da41c6727a46fa68b16e93c515999a6'},
           'exercise-visual-2027/src/main/kotlin/com/programmesport/visual/rig3d/Readings3D.kt': {'mode': '100644',
                                                                                                  'sha256': '4e420db5cb806526c8a0912a00606df1753114b3ec5e5e53c3638b4f65e7bd22'},
           'exercise-visual-2027/src/main/resources/guides/box_jump.json': {'mode': '100644',
                                                                            'sha256': '8eeabc80b6d226109f26e60a7c80f359ccd3faadd81032dbdfa6fd9c7b1e5f6e'},
           'exercise-visual-2027/src/main/resources/guides/burpee.json': {'mode': '100644',
                                                                          'sha256': '667879f6ebceead66b79f3a466fa731e6cdea1672d6fc364823e3812fa24b6bd'},
           'exercise-visual-2027/src/main/resources/guides/front_plank.json': {'mode': '100644',
                                                                               'sha256': '5b6cd2f2e11b7034c5c9fb00ff8364460a935bb37a433f60f2551d96a551b64b'},
           'exercise-visual-2027/src/main/resources/guides/hip_thrust.json': {'mode': '100644',
                                                                              'sha256': 'b552ea921182194a4c0e8002ab7578b22dbde7970e4d8e25e8c63528b18eb3fd'},
           'exercise-visual-2027/src/main/resources/guides/reverse_lunge.json': {'mode': '100644',
                                                                                 'sha256': '7290a81f6b764c2014fa04ed46d7bac173f37a4a1c4ee845deebfcf90e0c65f0'},
           'exercise-visual-2027/src/main/resources/illustration-guide-admissions-claude-20261107.json': {'mode': '100644',
                                                                                                          'sha256': 'd3771965901f9e1bc8f0623e2fd02ce242edb051d8bcd450e6a66b55dd155a70'},
           'exercise-visual-2027/src/test/kotlin/com/programmesport/visual/Lcl46GuidesTest.kt': {'mode': '100644',
                                                                                                 'sha256': '2baeecfa65b84c6f4f8e7aa7b3f5333589bc8aa1dfecf8f9b453e28b09d18ddc'},
           'exercise-visual-2027/src/test/kotlin/com/programmesport/visual/ReceivedGuideCohort.kt': {'mode': '100644',
                                                                                                     'sha256': '7c3a658aa5d0e4f6f432dbbb8d5ae00ff51ee3b6ca151c8fa480c38d2f63f663'},
           'exercise-visual-2027/src/test/kotlin/com/programmesport/visual/rig3d/FaultStudyTest.kt': {'mode': '100644',
                                                                                                      'sha256': '0f05accd9d242b41870a54082d9f0c929fafb6e41610e2437bb143d9f79b564b'},
           'exercise-visual-2027/src/test/kotlin/com/programmesport/visual/rig3d/Rig3DTest.kt': {'mode': '100644',
                                                                                                 'sha256': 'd7c776c9d05bc0c79e1d4b1ad2100525b04c5cecd5fef935bfb18d09f2eaf780'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/assistant/AssistantReadiness.kt': {'mode': '100644',
                                                                                                             'sha256': '6b9092769a81fb6cc22f4fd5ec1ce30f9c0bd7c547ee536ebc21f87237e4c16a'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/body/DigitalBody.kt': {'mode': '100644',
                                                                                                 'sha256': 'b6ad8482ceec2d79f0aeee0bc36bc07df1848db97c889e0b9811d18ef8d07ae8'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/chapters/Chapters.kt': {'mode': '100644',
                                                                                                  'sha256': '10fb5dd7aac737f730d238cd7b6c8a133511f315c30cfa307899ea8e8e2de8e5'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/chapters/RecordsWall.kt': {'mode': '100644',
                                                                                                     'sha256': 'a6ed1f8b1860ce55cfeacefe45305801379445d619a4c9df872e4ab3cb935002'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/copilot/AskComposer.kt': {'mode': '100644',
                                                                                                    'sha256': '77b67de5d00907fa0ca52cf6760d2efa639277176a32bf7b271aa59226bafabd'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/copilot/MorningBrief.kt': {'mode': '100644',
                                                                                                     'sha256': '8cca45203733c9308c38671700512fbe49a250e5e78e50eebef24c44cbe5fa6f'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/copilot/Tomorrow.kt': {'mode': '100644',
                                                                                                 'sha256': '2e19315fcd60843989ba0a28771ff620b8a4d7b4c52862aeec28f2205f5e143b'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/discovery/FirstUse.kt': {'mode': '100644',
                                                                                                   'sha256': 'f0db7cbab41c79454c54c6953a63d6fee5948dd279daaa899c2f317a3b8ae642'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/BackfillLedger.kt': {'mode': '100644',
                                                                                                      'sha256': '240afd5c562cc777998c63d7b37ce61d87e4c587f4a734e1bd6602be938cb01c'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthActivity.kt': {'mode': '100644',
                                                                                                      'sha256': '7474dc602dcf828ff9bed0e461d1d16ba94cd2533360a80ab50c6c7f4bc8494e'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthBrief.kt': {'mode': '100644',
                                                                                                   'sha256': '26c214e1aa2b09118459ba9f87674d136b7da51e820d9a75be8586df54f9afde'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthCardio.kt': {'mode': '100644',
                                                                                                    'sha256': '980d4c00af2378ec8a9e832114af05ac352f603491a438477e0acc0084e5d0c8'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthCatalog.kt': {'mode': '100644',
                                                                                                     'sha256': '295d0d5ed2ad1620dd7e12b5c2feea1c0a746d8d17dd9911d9bd426a281bb6e1'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthDaily.kt': {'mode': '100644',
                                                                                                   'sha256': 'aa1cf0a7cdbd89445cba2690a30f1f25a7cec3e4102d86d32355d38df95bc373'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthFamilies.kt': {'mode': '100644',
                                                                                                      'sha256': 'a7a21b4bc685ea16683dce49e2d47c44aa6d681d67c945c1b9200d38b6205464'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthHistory.kt': {'mode': '100644',
                                                                                                     'sha256': '677ebe9c68c1cd5ae076b5009bc7328df6eb3e97d92632d77ace043e192390f9'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthHome.kt': {'mode': '100644',
                                                                                                  'sha256': '6cd6b9637770b6fc757119e5ff4e3b9ae03df9acd267176b70c93499c5faf0e9'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthMeasureNature.kt': {'mode': '100644',
                                                                                                           'sha256': '645243ba66dde3be1c13055e8f000558dbbc9cb6baaab25326445bdad113f2a6'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSeries.kt': {'mode': '100644',
                                                                                                    'sha256': 'cd1c4278f2e256a309abb6c158cd567a782b284e552191f78a9477b297b1885d'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSleep.kt': {'mode': '100644',
                                                                                                   'sha256': 'b2f455bf1d7040c5caab21e3f4fcd0cc361a474a9c83d4ace71cd6395cebec0a'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSources2027.kt': {'mode': '100644',
                                                                                                         'sha256': '7c6d64fc7d3540a9bc19fd237bd8ca017b4cd8e29ff49d76078b9c0a8919eeae'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSync.kt': {'mode': '100644',
                                                                                                  'sha256': 'd2cf0076b95547b59d35ee32aacb3af9014b08ddd8edc12a0ab4ce4f82f0bf43'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/programs/BatteryJournalBinding.kt': {'mode': '100644',
                                                                                                               'sha256': '1d8cda96713a349cb8bf5e9a248a2dc8fbbe631d2259a78e36b78e69ee2d9c52'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/today/TodayComposer.kt': {'mode': '100644',
                                                                                                    'sha256': '6c81b16bd84a24fff945b9466cf9aa4b7c6ae0a17e6b40b06bd7fd86360e0d04'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/training/LivePresence.kt': {'mode': '100644',
                                                                                                      'sha256': 'b2cebab099694fb715829ace226d0bebb6a4ec286d51b9846d83d386b99e9523'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/training/PlanPreview.kt': {'mode': '100644',
                                                                                                     'sha256': '797161dd82f26c4de719b964e6f38612d099fd10b85bb9defbe5b50254419470'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/training/TrainingHome.kt': {'mode': '100644',
                                                                                                      'sha256': '893bfcaf0283d4da327121b754390423ba27cbd63c6f61f3ef078a7147237779'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/training/TrainingReport.kt': {'mode': '100644',
                                                                                                        'sha256': 'c0c8d8f66d72deda866bd83edc47705373a5c43a565301db8722fa7821b507eb'},
           'experience-2027/src/main/resources/pedagogy/box_jump.json': {'mode': 'deleted',
                                                                         'sha256': '50145b829c449de4c4fec45cfc4c8e2c96949fb20356b3c81a4bf77c32e3374e'},
           'experience-2027/src/main/resources/pedagogy/burpee.json': {'mode': 'deleted',
                                                                       'sha256': 'c53777882efbe48d464d390a2c7688ce5cf802771673a5676b74f2052a260a56'},
           'experience-2027/src/main/resources/pedagogy/front_plank.json': {'mode': 'deleted',
                                                                            'sha256': 'a47db65cbd4b37c483dd48ec86480103e9fe6a58f399b11bd2998ef01e989885'},
           'experience-2027/src/main/resources/pedagogy/hip_thrust.json': {'mode': 'deleted',
                                                                           'sha256': '0ca244150760c8752f42d201d39167f6cc726b504b5e97dca9cd92361a4e1277'},
           'experience-2027/src/main/resources/pedagogy/index.txt': {'mode': '100644',
                                                                     'sha256': 'd25afeaa0fda2377cf5c806b2871fd7d82bbb8501f798b6aee59fa18025b6808'},
           'experience-2027/src/main/resources/pedagogy/reverse_lunge.json': {'mode': 'deleted',
                                                                              'sha256': '0d2a71cd2868d3850e87e105b97b4629acb65229a1a2e7cc2924e20ede5649f2'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/chapters/ChaptersTest.kt': {'mode': '100644',
                                                                                                      'sha256': 'd0ae8b0334b666683f9932090bbb1c6fca3e7bc63cd372af502e77fcc72323ea'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/chapters/ExperienceFinitionTest.kt': {'mode': '100644',
                                                                                                                'sha256': 'ee0963e403b796ffec4b30900e0afbcc637adff951538cb2cc3d62ebe0c90bcf'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/chapters/ReferenceChapters.kt': {'mode': '100644',
                                                                                                           'sha256': 'e584fa67daa620c218cc3a27569028ba0411be7be932d50bacf8ef3018d4f8a4'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/copilot/CopilotSurfacesTest.kt': {'mode': '100644',
                                                                                                            'sha256': 'f25a5cf551c3ce5d169df701e4896c7aa794f8bf4d05e28672d784ca6f37acca'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthBriefTest.kt': {'mode': '100644',
                                                                                                       'sha256': '9fc9210d889fa8f005d2246dac0804e52bcbc1cda864fd90e2b14d37f03426e7'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthConvergenceFactsTest.kt': {'mode': '100644',
                                                                                                                  'sha256': '3dff2efb0641fed4f407d19c14ce4c1d88cdf9cc9fe915ba8644e5e973cfc7d8'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthEngineTest.kt': {'mode': '100644',
                                                                                                        'sha256': 'e61ca1382b2b8904c9f6068bb8fa1be5db435c81127ccc0dc325349506d22925'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthHistoryReadingScopeTest.kt': {'mode': '100644',
                                                                                                                     'sha256': '2791a8e17d8cb46415ea43cf5d5f74121e5311f9638127b2b37ce492f61b4b0e'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthMeasureNatureTest.kt': {'mode': '100644',
                                                                                                               'sha256': '1d8e651d5432f898c6bb5fb87eb3130c27d2abd7599912e2f87b17ed494523a7'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSources2027Test.kt': {'mode': '100644',
                                                                                                             'sha256': '1976feada7ceccc6d40e4faf7ef5d99d2cfc402c790adceff4b6ade6877ca931'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncReadableTest.kt': {'mode': '100644',
                                                                                                              'sha256': '1486070e079bf4a97ded881cbb908c9dc9436a5852fbaec5803c0a7c382ad74d'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncTest.kt': {'mode': '100644',
                                                                                                      'sha256': 'b620afaf15e3bb274aad5a64f0f7bed4cddfb059e8c4f3baada2ae834054fddb'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthUniverseTest.kt': {'mode': '100644',
                                                                                                          'sha256': '2bcd9f328607114ffa2f05fd86952bddc3933cc5f3d2c1392764dbc24918f33c'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/pedagogy/PedagogyTest.kt': {'mode': '100644',
                                                                                                      'sha256': 'da38f1bab0a7125fb5fe2dec7d490b68363febe2b00bcddc6c602bfa098c541f'},
           'experience-2027/src/test/kotlin/com/programmesport/experience/training/LivePresenceTest.kt': {'mode': '100644',
                                                                                                          'sha256': '52df17453ebb235c83dc67de8e7b064118ffb53fc37e038f7ea0b86b63f36668'},
           'proposals/pedagogy-packaging-reserve-20261102/guides/box_jump.json': {'mode': 'deleted',
                                                                                  'sha256': '8eeabc80b6d226109f26e60a7c80f359ccd3faadd81032dbdfa6fd9c7b1e5f6e'},
           'proposals/pedagogy-packaging-reserve-20261102/guides/burpee.json': {'mode': 'deleted',
                                                                                'sha256': '667879f6ebceead66b79f3a466fa731e6cdea1672d6fc364823e3812fa24b6bd'},
           'proposals/pedagogy-packaging-reserve-20261102/guides/front_plank.json': {'mode': 'deleted',
                                                                                     'sha256': '552d0b772edac51c4742ed30556b4450380e4428e4ec1e48bb4f2de79f8d3367'},
           'proposals/pedagogy-packaging-reserve-20261102/guides/hip_thrust.json': {'mode': 'deleted',
                                                                                    'sha256': 'b552ea921182194a4c0e8002ab7578b22dbde7970e4d8e25e8c63528b18eb3fd'},
           'proposals/pedagogy-packaging-reserve-20261102/guides/reverse_lunge.json': {'mode': 'deleted',
                                                                                       'sha256': '7290a81f6b764c2014fa04ed46d7bac173f37a4a1c4ee845deebfcf90e0c65f0'},
           'proposals/pedagogy-packaging-reserve-20261102/pedagogy/box_jump.json': {'mode': '100644',
                                                                                    'sha256': '50145b829c449de4c4fec45cfc4c8e2c96949fb20356b3c81a4bf77c32e3374e'},
           'proposals/pedagogy-packaging-reserve-20261102/pedagogy/burpee.json': {'mode': '100644',
                                                                                  'sha256': 'c53777882efbe48d464d390a2c7688ce5cf802771673a5676b74f2052a260a56'},
           'proposals/pedagogy-packaging-reserve-20261102/pedagogy/front_plank.json': {'mode': '100644',
                                                                                       'sha256': 'a47db65cbd4b37c483dd48ec86480103e9fe6a58f399b11bd2998ef01e989885'},
           'proposals/pedagogy-packaging-reserve-20261102/pedagogy/hip_thrust.json': {'mode': '100644',
                                                                                      'sha256': '0ca244150760c8752f42d201d39167f6cc726b504b5e97dca9cd92361a4e1277'},
           'proposals/pedagogy-packaging-reserve-20261102/pedagogy/reverse_lunge.json': {'mode': '100644',
                                                                                         'sha256': '0d2a71cd2868d3850e87e105b97b4629acb65229a1a2e7cc2924e20ede5649f2'},
           'tools/test_pedagogy_packaging_reserve.py': {'mode': '100644',
                                                        'sha256': '157a810fa89c759091f80de84d6f79d53cb5875d4e1f9afc7c934da3fce408b9'}},
 'source': 'f5681b6625e258bc4d937953671fcc535576828d'}
D57_CAPTURE_PATHS = frozenset({
    'docs/evidence/d57-readable/synthetic-jvm-d57-current-light.png',
    'docs/evidence/d57-readable/synthetic-jvm-d57-current-dark.png',
    'docs/evidence/d57-readable/synthetic-jvm-d57-late-light.png',
    'docs/evidence/d57-readable/synthetic-jvm-d57-late-dark.png',
    'docs/evidence/d57-readable/synthetic-jvm-d57-review-light.png',
    'docs/evidence/d57-readable/synthetic-jvm-d57-review-dark.png',
    'docs/evidence/d57-readable/synthetic-jvm-d57-stopped-light.png',
    'docs/evidence/d57-readable/synthetic-jvm-d57-stopped-dark.png',
    'docs/evidence/d57-readable/synthetic-jvm-d57-page-light.png',
    'docs/evidence/d57-readable/synthetic-jvm-d57-page-dark.png',
})
D58_DOCUMENT_COMMIT = '39299cf73d0cfddcd0326637108e0096bcdc9c40'
D58_DOCUMENTS = {'docs/DECISION-CLAUDE-D58-TON-DE-LIVRAISON.md': 'd636fda2a79f5db9d9508274661563572e70ba88e52e5fc7c5fc651613e3aee1'}
D56_BODY_SHA256 = "67b7e2a253e2e8e0f601486cc8f96f24548ea2d5dc74f33001cc2357631a3041"
D56_DOCUMENT = {
    "commit": "2c467e3856f2af9f02cef788576b7c7e9081fe21",
    "path": "docs/VISA-FINAL-CLAUDE-V1.md",
    "sha256": "5e6fc72cb0c84d41da4e9a02174dbe1462737dc069af37677001d39ba502a99d",
}
D51_TEST_IGNORES = {
    "app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkHealthAccessibilityJourneyTest.kt": "ambiguousCoursesLeaveManualResultReachableAndPreservedAtLargeDark360",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkHealthJourneyTest.kt": "lateMeasuresRequireAnExplicitUseAndNeverReplaceManualOrCorrectedInput",
    "app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkHealthPersistenceJourneyTest.kt": "explicitlyConfirmedFractionalHealthDistanceSurvivesRealJournalCloseAndReopen",
}
D56_CONDITIONS = [
    {"condition": "full_once_on_reviewed_source", "status": "PASSED"},
    {"condition": "preview_avd_s21_and_d20_journal_restore", "status": "PENDING"},
    {"condition": "owner_preview_acceptance_20_minutes", "status": "PENDING"},
]
# Literal admission changes and exactly the three D51bis test annotations approved
# by Claude. All other product/test/resource/dependency blobs remain unchanged.
D56_CHAIN_PATHS = frozenset({
    RECEIPT, D56_DOCUMENT["path"], "docs/DIRECTION-CLAUDE.md",
    "tools/verify_private_final_review.py", "tools/test_ci_private_final_review.py",
    "tools/preview_test_receipt.py", "tools/test_ci_gradle_watch.py",
    "tools/ci_gradle_watch.py", "tools/ci-test-observer.gradle",
    "tools/check_preview_pipeline.py", "tools/test_ci_preview_pipeline.py",
    "tools/test_ci_preview_syntax.py",
    "tools/check_compose_imports.py", "tools/test_check_compose_imports.py",
    "tools/check_sealed_when.py", "tools/test_check_sealed_when.py",
    "tools/v2/quality/registry.json",
    "tools/v2/quality/gate.py", "tools/v2/quality/test_gate.py",
    "tools/audit_apk_security.py", "tools/test_merged_manifest.py",
    ".github/workflows/build-preview.yml",
    *D56_VISIT_DOCUMENTS, *D57_DOCUMENTS, *D58_DOCUMENTS, *D57_CAPTURE_PATHS,
    *D51_TEST_IGNORES,
})


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def validate_received_review(review, purpose=FINAL_PURPOSE):
    if purpose == D56_PURPOSE:
        return validate_d56_preview_review(review)
    require(purpose == FINAL_PURPOSE, "UNKNOWN_REVIEW_PURPOSE")
    require(isinstance(review, dict), "FINAL_REVIEW_OBJECT_REQUIRED")
    require(review.get("schema") == 1, "FINAL_REVIEW_SCHEMA_REQUIRED")
    require(review.get("status") == "APPROVED", "FINAL_CLAUDE_VISA_NOT_RECEIVED")
    require(review.get("reviewer") == "Claude", "CLAUDE_REVIEWER_REQUIRED")
    require(review.get("scope") == "FINAL_PRIVATE_DELIVERY", "FINAL_DELIVERY_SCOPE_REQUIRED")
    require(review.get("critical_deviations_resolved") is True, "CRITICAL_DEVIATIONS_REMAIN")
    source = review.get("reviewed_source_sha")
    require(isinstance(source, str) and re.fullmatch(r"[0-9a-f]{40}", source), "EXACT_REVIEWED_SOURCE_REQUIRED")
    comment = review.get("review_comment")
    require(isinstance(comment, dict), "RECEIVED_GITHUB_COMMENT_REQUIRED")
    identifier = comment.get("id")
    require(type(identifier) is int and identifier > 0, "GITHUB_COMMENT_ID_REQUIRED")
    url = PR_URL + "#issuecomment-" + str(identifier)
    require(review.get("review_url") == url and comment.get("html_url") == url,
            "FINAL_REVIEW_MUST_BELONG_TO_PR285")
    require(comment.get("issue_url") == ISSUE_URL, "RECEIVED_COMMENT_ISSUE_DIFFERS")
    require(isinstance(comment.get("user"), dict) and comment["user"].get("login") == "paulhug",
            "RECEIVED_COMMENT_AUTHOR_DIFFERS")
    body = comment.get("body")
    require(isinstance(body, str) and 0 < len(body.encode("utf-8")) <= 65536,
            "RECEIVED_COMMENT_BODY_REQUIRED")
    require(hashlib.sha256(body.encode("utf-8")).hexdigest() == review.get("review_body_sha256"),
            "RECEIVED_COMMENT_BYTES_DIFFER")
    require(source in body, "REVIEW_COMMENT_MUST_IDENTIFY_EXACT_SOURCE")
    excerpt = review.get("approval_excerpt")
    require(isinstance(excerpt, str) and 0 < len(excerpt) <= 1000 and excerpt in body,
            "EXACT_FINAL_APPROVAL_EXCERPT_REQUIRED")
    # This is the recorded reviewer's decision, not a scope inferred from passing
    # tests or an intermediate UX visa. The full comment remains the evidence.
    require(comment.get("id") not in (6599996892, 6605778181),
            "CW068_CW069_ARE_NOT_FINAL_DELIVERY_VISAS")
    return source


def validate_d56_preview_review(review):
    """The genuine conditional decision permits its prerequisite Preview, not final delivery."""
    require(isinstance(review, dict) and review.get("schema") == 1, "D56_REVIEW_REQUIRED")
    require(review.get("status") == "APPROVED_WITH_CONDITIONS" and
            review.get("critical_deviations_resolved") is False, "D56_IS_NOT_A_FINAL_VISA")
    require(review.get("reviewer") == "Claude" and review.get("scope") == "PREVIEW_ACCEPTANCE_BUILD",
            "D56_REVIEWER_AND_SCOPE_REQUIRED")
    require(review.get("reviewed_source_sha") == D56_SOURCE, "D56_REVIEWED_SOURCE_DIFFERS")
    require(review.get("decision_document") == D56_DOCUMENT, "D56_DECISION_DOCUMENT_DIFFERS")
    conditions = review.get("delivery_conditions")
    require(isinstance(conditions, list) and len(conditions) == 3 and
            all(isinstance(c, dict) and {k: c.get(k) for k in ("condition", "status")} == expected and
                set(c) <= ({"condition", "status", "evidence"} if i == 0 else {"condition", "status"})
                for i, (c, expected) in enumerate(zip(conditions, D56_CONDITIONS))),
            "D56_FULL_NOT_PASSED_OR_CONDITIONS_CHANGED")
    comment = review.get("review_comment")
    require(isinstance(comment, dict), "D56_RECEIVED_COMMENT_REQUIRED")
    url = PR_URL + "#issuecomment-6692258360"
    require(type(comment.get("id")) is int and comment["id"] == 6692258360 and review.get("review_url") == url and
            comment.get("html_url") == url and comment.get("issue_url") == ISSUE_URL and
            isinstance(comment.get("user"), dict) and comment["user"].get("login") == "paulhug",
            "D56_COMMENT_IDENTITY_DIFFERS")
    body = comment.get("body")
    require(isinstance(body, str) and hashlib.sha256(body.encode("utf-8")).hexdigest() ==
            review.get("review_body_sha256") == D56_BODY_SHA256, "D56_ORIGINAL_COMMENT_BYTES_REQUIRED")
    require(D56_SOURCE in body, "D56_COMMENT_MUST_IDENTIFY_EXACT_SOURCE")
    excerpt = review.get("approval_excerpt")
    require(isinstance(excerpt, str) and 0 < len(excerpt) <= 1000 and excerpt in body,
            "D56_EXACT_CONDITIONAL_EXCERPT_REQUIRED")
    return D56_SOURCE


def verify_d56_document(root):
    original = subprocess.check_output(["git", "-C", str(root), "show",
                                        D56_DOCUMENT["commit"] + ":" + D56_DOCUMENT["path"]])
    current = (Path(root) / D56_DOCUMENT["path"]).read_bytes()
    require(hashlib.sha256(original).hexdigest() == D56_DOCUMENT["sha256"] and current == original and
            D56_SOURCE.encode() in original, "D56_COMMITTED_DECISION_DIFFERS")


def validate_d51_test_ignore(original, current, method):
    """Only the import and one exact Ignore annotation approved by D51bis may differ."""
    import_line = b"import org.junit.Rule\n"
    test_line = ("    @Test fun " + method + "()").encode()
    require(original.count(import_line) == 1 and original.count(test_line) == 1,
            "D51_REVIEWED_TEST_SHAPE_DIFFERS")
    permitted = original.replace(import_line, b"import org.junit.Ignore\n" + import_line, 1)
    permitted = permitted.replace(test_line, b'    @Ignore("D-51 bis, V2")\n' + test_line, 1)
    require(current == permitted, "D51_ONLY_EXACT_APPROVED_IGNORE_ALLOWED")


def verify_d51_test_ignores(root, reviewed, expected_source, changed):
    for path in set(changed) & D51_TEST_IGNORES.keys():
        contents = []
        modes = []
        for source in (reviewed, expected_source):
            contents.append(subprocess.check_output(["git", "-C", str(root), "show", source + ":" + path]))
            modes.append(subprocess.check_output(["git", "-C", str(root), "ls-tree", source, "--", path]).split()[0])
        require(modes == [b"100644", b"100644"], "D51_TEST_FILE_MODE_DIFFERS")
        validate_d51_test_ignore(*contents, D51_TEST_IGNORES[path])


def verify_d56_radial_correction(root, reviewed, expected_source, changed, overlay=None):
    paths = set(changed) & D56_RADIAL_PATHS
    if not paths:
        return
    require(paths == D56_RADIAL_PATHS, "D56_RADIAL_PRODUCTION_AND_TEST_REQUIRED")
    pins = D56_RADIAL_FIX
    require(isinstance(pins, dict) and set(pins) == {
        'source', 'base_shell_sha256', 'shell_sha256', 'test_sha256'} and
        isinstance(pins.get('source'), str) and re.fullmatch('[0-9a-f]{40}', pins['source']) and
        all(isinstance(pins.get(key), str) and re.fullmatch('[0-9a-f]{64}', pins[key])
            for key in ('base_shell_sha256', 'shell_sha256', 'test_sha256')),
        "D56_RADIAL_FIX_NOT_QUALIFIED")
    qualified = pins['source']
    kind = subprocess.run(['git', '-C', str(root), 'cat-file', '-t', qualified],
                          stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    require(kind.returncode == 0 and kind.stdout.strip() == b'commit',
            "D56_RADIAL_QUALIFIED_COMMIT_REQUIRED")
    for ancestor, descendant in ((reviewed, qualified), (qualified, expected_source)):
        lineage = subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor', ancestor, descendant],
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        require(lineage.returncode == 0, "D56_RADIAL_QUALIFIED_SOURCE_LINEAGE_DIFFERS")

    def entry(source, path):
        return subprocess.check_output(['git', '-C', str(root), 'ls-tree', source, '--', path])

    def digest(source, path):
        row = entry(source, path)
        require(bool(row), "D56_RADIAL_FILE_MISSING")
        require(row.split(b'\t', 1)[0].split()[:2] == [b'100644', b'blob'],
                "D56_RADIAL_FILE_MODE_DIFFERS")
        blob = subprocess.check_output(['git', '-C', str(root), 'show', source + ':' + path])
        return hashlib.sha256(blob).hexdigest()

    require(not entry(reviewed, D56_RADIAL_TEST), "D56_RADIAL_TEST_MUST_BE_NEW")
    require(digest(reviewed, D56_RADIAL_SHELL) == pins['base_shell_sha256'],
            "D56_RADIAL_REVIEWED_SHELL_DIFFERS")
    require(digest(qualified, D56_RADIAL_SHELL) == pins['shell_sha256'] and
            digest(qualified, D56_RADIAL_TEST) == pins['test_sha256'],
            "D56_RADIAL_QUALIFIED_BLOBS_DIFFER")
    require(digest(expected_source, D56_RADIAL_SHELL) == d58_consumer_digest(overlay, D56_RADIAL_SHELL, pins['shell_sha256']) and
            digest(expected_source, D56_RADIAL_TEST) == d58_consumer_digest(overlay, D56_RADIAL_TEST, pins['test_sha256']),
            "D56_RADIAL_ONLY_EXACT_QUALIFIED_BLOBS_ALLOWED")


def verify_d56_health_fixture(root, reviewed, expected_source, changed, overlay=None):
    """Admit one exact qualified Samsung test fixture, never a product change."""
    if D56_HEALTH_TEST not in changed:
        return
    require(reviewed == D56_SOURCE, "D56_HEALTH_REVIEWED_SOURCE_DIFFERS")
    pins = D56_HEALTH_FIX
    require(isinstance(pins, dict) and set(pins) == {'source', 'test_sha256'} and
            isinstance(pins.get('source'), str) and re.fullmatch('[0-9a-f]{40}', pins['source']) and
            isinstance(pins.get('test_sha256'), str) and re.fullmatch('[0-9a-f]{64}', pins['test_sha256']),
            "D56_HEALTH_FIX_NOT_QUALIFIED")
    qualified = pins['source']
    kind = subprocess.run(['git', '-C', str(root), 'cat-file', '-t', qualified],
                          stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    require(kind.returncode == 0 and kind.stdout.strip() == b'commit',
            "D56_HEALTH_QUALIFIED_COMMIT_REQUIRED")
    for ancestor, descendant in ((reviewed, qualified), (qualified, expected_source)):
        lineage = subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor', ancestor, descendant],
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        require(lineage.returncode == 0, "D56_HEALTH_QUALIFIED_SOURCE_LINEAGE_DIFFERS")

    def digest(source):
        row = subprocess.check_output(['git', '-C', str(root), 'ls-tree', source, '--', D56_HEALTH_TEST])
        require(bool(row), "D56_HEALTH_TEST_MISSING")
        require(row.split(b'\t', 1)[0].split()[:2] == [b'100644', b'blob'],
                "D56_HEALTH_TEST_MODE_DIFFERS")
        blob = subprocess.check_output(['git', '-C', str(root), 'show', source + ':' + D56_HEALTH_TEST])
        return hashlib.sha256(blob).hexdigest()

    require(digest(reviewed) == D56_HEALTH_BASE_SHA256, "D56_HEALTH_REVIEWED_BLOB_DIFFERS")
    require(pins['test_sha256'] != D56_HEALTH_BASE_SHA256 and digest(qualified) == pins['test_sha256'],
            "D56_HEALTH_QUALIFIED_BLOB_DIFFERS")
    require(digest(expected_source) == d58_consumer_digest(overlay, D56_HEALTH_TEST, pins['test_sha256']),
            "D56_HEALTH_ONLY_EXACT_QUALIFIED_BLOB_ALLOWED")


def d56_visit_digest(root, source, path):
    row = subprocess.check_output(['git', '-C', str(root), 'ls-tree', source, '--', path])
    require(bool(row), "D56_VISIT_FILE_MISSING")
    require(row.split(b'\t', 1)[0].split()[:2] == [b'100644', b'blob'],
            "D56_VISIT_FILE_MODE_DIFFERS")
    blob = subprocess.check_output(['git', '-C', str(root), 'show', source + ':' + path])
    return hashlib.sha256(blob).hexdigest()


def verify_d56_visit_documents(root, source):
    for path, digest in D56_VISIT_DOCUMENTS.items():
        require(d56_visit_digest(root, D56_VISIT_DOCUMENT_COMMIT, path) == digest and
                d56_visit_digest(root, source, path) == digest,
                "D56_VISIT_ORIGINAL_DOCUMENT_BYTES_REQUIRED")


def qualified_snapshot_is_ancestor(root, pins, consumer):
    # An already-qualified snapshot cannot evade its checks by rolling every path
    # back to the older reviewed source, making that source's diff empty again.
    source = pins.get('source') if isinstance(pins, dict) else None
    if not isinstance(source, str) or not re.fullmatch('[0-9a-f]{40}', source):
        return False
    return subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor', source, consumer],
                          stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode == 0


def verify_d56_visit_correction(root, reviewed, expected_source, changed, overlay=None):
    # The original radial correction remains independently guarded, including when
    # Shell is also part of the later text snapshot. No qualification is inferred here.
    if not (set(changed) & (D56_VISIT_PATHS - {D56_RADIAL_SHELL}) or
            qualified_snapshot_is_ancestor(root, D56_VISIT_FIX, expected_source)):
        return
    pins = D56_VISIT_FIX
    require(isinstance(pins, dict) and set(pins) == {'source', 'files'} and
            isinstance(pins.get('source'), str) and re.fullmatch('[0-9a-f]{40}', pins['source']) and
            isinstance(pins.get('files'), dict) and set(pins['files']) == D56_VISIT_PATHS and all(
                isinstance(value, dict) and set(value) == {'sha256', 'mode'} and
                value['mode'] == '100644' and isinstance(value['sha256'], str) and
                re.fullmatch('[0-9a-f]{64}', value['sha256']) for value in pins['files'].values()),
            "D56_VISIT_FIX_NOT_QUALIFIED")
    qualified = pins['source']
    for source in (D56_VISIT_BASE_SOURCE, qualified):
        kind = subprocess.run(['git', '-C', str(root), 'cat-file', '-t', source],
                              stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
        require(kind.returncode == 0 and kind.stdout.strip() == b'commit',
                "D56_VISIT_REAL_COMMIT_REQUIRED")
    for ancestor, descendant in ((reviewed, D56_VISIT_BASE_SOURCE),
                                 (D56_VISIT_BASE_SOURCE, qualified), (qualified, expected_source)):
        lineage = subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor', ancestor, descendant],
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        require(lineage.returncode == 0, "D56_VISIT_QUALIFIED_SOURCE_LINEAGE_DIFFERS")
    for consumer, source in ((False, qualified), (True, expected_source)):
        delta = subprocess.check_output(['git', '-C', str(root), 'diff', '--name-only', '--no-renames',
                                         D56_VISIT_BASE_SOURCE, source], text=True).splitlines()
        overlay_paths = set(overlay['files']) if overlay is not None and consumer else set()
        other_paths = D57_PATHS if consumer else set()
        require(set(delta) - D56_CHAIN_PATHS - other_paths - overlay_paths == D56_VISIT_PATHS - overlay_paths,
                "D56_VISIT_ONLY_EXACT_SNAPSHOT_PATHS_ALLOWED")
        verify_d56_visit_documents(root, source)
        for path, value in pins['files'].items():
            wanted = d58_consumer_digest(overlay, path, value['sha256']) if consumer else value['sha256']
            require(d56_visit_digest(root, source, path) == wanted,
                    "D56_VISIT_ONLY_EXACT_QUALIFIED_BLOBS_ALLOWED")


def verify_d57_correction(root, reviewed, expected_source, changed, overlay=None):
    if not (set(changed) & D57_PATHS or qualified_snapshot_is_ancestor(root, D57_FIX, expected_source)):
        return
    pins = D57_FIX
    require(isinstance(pins, dict) and set(pins) == {'source', 'files'} and
            isinstance(pins.get('source'), str) and re.fullmatch('[0-9a-f]{40}', pins['source']) and
            isinstance(pins.get('files'), dict) and set(pins['files']) == D57_PATHS and all(
                isinstance(value, dict) and set(value) == {'sha256', 'mode'} and
                value['mode'] == '100644' and isinstance(value['sha256'], str) and
                re.fullmatch('[0-9a-f]{64}', value['sha256']) for value in pins['files'].values()),
            'D57_FIX_NOT_QUALIFIED')
    qualified = pins['source']
    for source in (D57_BASE_SOURCE, qualified):
        kind = subprocess.run(['git', '-C', str(root), 'cat-file', '-t', source],
                              stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
        require(kind.returncode == 0 and kind.stdout.strip() == b'commit',
                'D57_REAL_COMMIT_REQUIRED')
    for ancestor, descendant in ((reviewed, D57_BASE_SOURCE),
                                 (D57_BASE_SOURCE, qualified), (qualified, expected_source)):
        lineage = subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor', ancestor, descendant],
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        require(lineage.returncode == 0, 'D57_QUALIFIED_SOURCE_LINEAGE_DIFFERS')
    for consumer, source in ((False, qualified), (True, expected_source)):
        delta = subprocess.check_output(['git', '-C', str(root), 'diff', '--name-only', '--no-renames',
                                         D57_BASE_SOURCE, source], text=True).splitlines()
        overlay_paths = set(overlay['files']) if overlay is not None and consumer else set()
        require(set(delta) - D56_CHAIN_PATHS - overlay_paths == D57_PATHS - overlay_paths,
                'D57_ONLY_EXACT_SNAPSHOT_PATHS_ALLOWED')
        for path, value in pins['files'].items():
            wanted = d58_consumer_digest(overlay, path, value['sha256']) if consumer else value['sha256']
            require(d56_visit_digest(root, source, path) == wanted,
                    'D57_ONLY_EXACT_QUALIFIED_BLOBS_ALLOWED')


def d58_consumer_digest(overlay, path, original):
    """Only the repository entry point supplies a fully verified D-58 overlay."""
    return overlay['files'][path]['sha256'] if overlay is not None and path in overlay['files'] else original


def verify_d58_correction(root, reviewed, expected_source, changed):
    if not (set(changed) & D58_PATHS or qualified_snapshot_is_ancestor(root, D58_FIX, expected_source)):
        return None
    delta = subprocess.check_output(['git', '-C', str(root), 'diff', '--name-only', '--no-renames',
                                    D58_BASE_SOURCE, expected_source], text=True).splitlines()
    if not (set(delta) - D56_CHAIN_PATHS):
        return None
    pins = D58_FIX
    require(bool(D58_PATHS) and isinstance(pins, dict) and set(pins) == {'source', 'files'} and
            isinstance(pins.get('source'), str) and re.fullmatch('[0-9a-f]{40}', pins['source']) and
            isinstance(pins.get('files'), dict) and set(pins['files']) == D58_PATHS and all(
                isinstance(value, dict) and set(value) == {'sha256', 'mode'} and
                (value['mode'] == '100644' or value['mode'] == 'deleted' and path in D58_GUIDE_MOVES) and
                isinstance(value['sha256'], str) and re.fullmatch('[0-9a-f]{64}', value['sha256'])
                for path, value in pins['files'].items()), 'D58_FIX_NOT_QUALIFIED')
    qualified = pins['source']
    for source in (D58_BASE_SOURCE, qualified):
        kind = subprocess.run(['git', '-C', str(root), 'cat-file', '-t', source],
                              stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
        require(kind.returncode == 0 and kind.stdout.strip() == b'commit', 'D58_REAL_COMMIT_REQUIRED')
    ancestors = [(reviewed, D58_BASE_SOURCE), (D58_BASE_SOURCE, qualified), (qualified, expected_source)]
    for original in (D56_VISIT_FIX, D57_FIX):
        require(isinstance(original, dict) and isinstance(original.get('source'), str),
                'D58_ORIGINAL_QUALIFICATION_REQUIRED')
        ancestors.append((original['source'], D58_BASE_SOURCE))
    for ancestor, descendant in ancestors:
        lineage = subprocess.run(['git', '-C', str(root), 'merge-base', '--is-ancestor', ancestor, descendant],
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        require(lineage.returncode == 0, 'D58_QUALIFIED_SOURCE_LINEAGE_DIFFERS')
    for source in (qualified, expected_source):
        delta = subprocess.check_output(['git', '-C', str(root), 'diff', '--name-only', '--no-renames',
                                        D58_BASE_SOURCE, source], text=True).splitlines()
        require(set(delta) - D56_CHAIN_PATHS == D58_PATHS, 'D58_ONLY_EXACT_SNAPSHOT_PATHS_ALLOWED')
        for path, digest in D58_DOCUMENTS.items():
            require(d56_visit_digest(root, D58_DOCUMENT_COMMIT, path) == digest and
                    d56_visit_digest(root, source, path) == digest, 'D58_ORIGINAL_DOCUMENT_BYTES_REQUIRED')
        for path, value in pins['files'].items():
            if value['mode'] == 'deleted':
                destination = D58_GUIDE_MOVES[path]
                destination_digest = value['sha256']
                if path in D58_GUIDE_MOVE_EXCEPTION:
                    original_digest, destination_digest = D58_GUIDE_MOVE_EXCEPTION[path]
                    require(value['sha256'] == original_digest, 'D58_GUIDE_EXCEPTION_ORIGIN_DIFFERS')
                require(pins['files'].get(destination) == {'mode': '100644', 'sha256': destination_digest},
                        'D58_GUIDE_EXACT_DESTINATION_REQUIRED')
                require(d56_visit_digest(root, D58_BASE_SOURCE, path) == value['sha256'],
                        'D58_GUIDE_ORIGINAL_BASE_BYTES_REQUIRED')
                row = subprocess.check_output(['git', '-C', str(root), 'ls-tree', source, '--', path])
                require(not row, 'D58_GUIDE_SOURCE_MUST_STAY_DELETED')
                require(d56_visit_digest(root, source, destination) == destination_digest,
                        'D58_GUIDE_DESTINATION_BYTES_DIFFER')
            else:
                require(d56_visit_digest(root, source, path) == value['sha256'],
                        'D58_ONLY_EXACT_QUALIFIED_BLOBS_ALLOWED')
    return pins


def verify_repository(root, expected_source, expected_ref, review, purpose=FINAL_PURPOSE):
    require(expected_ref == BRANCH, "SINGLE_CONVERGENCE_BRANCH_REQUIRED")
    require(isinstance(expected_source, str) and re.fullmatch(r"[0-9a-f]{40}", expected_source),
            "EXACT_BUILD_SOURCE_REQUIRED")
    root = Path(root).resolve()

    def git(*args):
        return subprocess.check_output(["git", "-C", str(root), *args], text=True).strip()

    require(git("rev-parse", "HEAD") == expected_source, "CHECKOUT_SOURCE_DIFFERS")
    require(not git("status", "--porcelain", "--untracked-files=normal"), "CLEAN_COMMITTED_SOURCE_REQUIRED")
    reviewed = validate_received_review(review, purpose)
    subprocess.run(["git", "-C", str(root), "merge-base", "--is-ancestor", reviewed, expected_source], check=True)
    changed = git("diff", "--name-only", "--no-renames", reviewed, expected_source).splitlines()
    if purpose == D56_PURPOSE:
        verify_d56_document(root)
        require(set(changed) <= D56_CHAIN_PATHS | D56_RADIAL_PATHS | {D56_HEALTH_TEST} | D56_VISIT_PATHS | D57_PATHS | D58_PATHS,
                "PRODUCT_CHANGED_AFTER_D56_REVIEW")
        if set(changed) & D56_VISIT_DOCUMENTS.keys():
            verify_d56_visit_documents(root, expected_source)
        if set(changed) & D57_DOCUMENTS.keys():
            for path, digest in D57_DOCUMENTS.items():
                require(d56_visit_digest(root, D57_DOCUMENT_COMMIT, path) == digest and
                        d56_visit_digest(root, expected_source, path) == digest,
                        'D57_ORIGINAL_DOCUMENT_BYTES_REQUIRED')
        if set(changed) & D58_DOCUMENTS.keys():
            for path, digest in D58_DOCUMENTS.items():
                require(d56_visit_digest(root, D58_DOCUMENT_COMMIT, path) == digest and
                        d56_visit_digest(root, expected_source, path) == digest,
                        'D58_ORIGINAL_DOCUMENT_BYTES_REQUIRED')
        overlay = verify_d58_correction(root, reviewed, expected_source, changed)
        verify_d57_correction(root, reviewed, expected_source, changed, overlay)
        verify_d56_visit_correction(root, reviewed, expected_source, changed, overlay)
        verify_d56_radial_correction(root, reviewed, expected_source, changed, overlay)
        verify_d56_health_fixture(root, reviewed, expected_source, changed, overlay)
        verify_d51_test_ignores(root, reviewed, expected_source, changed)
    else:
        # Final delivery admits only recording the genuine visa after its reviewed source.
        require(all(path == RECEIPT for path in changed), "SOURCE_CHANGED_AFTER_FINAL_VISA")
    return reviewed


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default=str(Path(__file__).resolve().parents[1]))
    parser.add_argument("--expected-sha", required=True)
    parser.add_argument("--expected-ref", required=True)
    parser.add_argument("--purpose", choices=(FINAL_PURPOSE, D56_PURPOSE), default=FINAL_PURPOSE)
    args = parser.parse_args()
    root = Path(args.root).resolve()
    review = json.loads((root / RECEIPT).read_text(encoding="utf-8"))
    source = verify_repository(root, args.expected_sha, args.expected_ref, review, args.purpose)
    if args.purpose == D56_PURPOSE:
        print("D-56 Preview construction admitted for acceptance only; final delivery remains pending: " + source)
    else:
        print("Final Claude private-delivery visa received for " + source)


if __name__ == "__main__":
    main()
