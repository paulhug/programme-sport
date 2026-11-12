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
D58_PATHS = frozenset(['app-ui/build.gradle.kts',
 'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFunctionalConvergenceTest.kt',
 'app-ui/src/main/AndroidManifest.xml',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ActivityFileImportScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AmbitionAtelier2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AmbitionAtelierController.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AmbitionDetail2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AppLock.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AquaticImportedMeasures.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Ask2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantContextPicker.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantHealthArchive.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantResponderChoice.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantSettingsScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/BackupPasswordDialog.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/BenchmarkScreens.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/BenchmarkSound.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/BodyFigureRaster.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/BodyMap.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Brief2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/CalculatedPlanningActions.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/CapacitiesScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/CatalogueSketches.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Chapters2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/CloudAssistant.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/CoachScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/DataManagementScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Diagnostics.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/DigitalBody2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/EditorialLibrary2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/EffortFields.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/EntityLifecycle.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/EquipmentLoadField.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseExplorer2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseGoalForm.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/FeatureNavigation.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/FirstPullupAssessment.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Forms.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/GlobalSearch2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/GlobalSearchHost.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/GoalProgramComposer.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Health2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAnalysisViews.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveBackfill.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveNavigation.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveOverview.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAutoController.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAutoSettings.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBackupPanel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBackupScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBrief2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthCatchUp2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthCharts2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthClosedImportDiagnostics.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataEntry.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataImport.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDurableImport.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthDashboardReading.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthDataCoverageScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthDataWorkspace.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthEpisodeCorrections.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthEpisodeViews.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthFactsReading.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthHistory2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthHistoryHost2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthImportDiagnosticPanel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthManualImportWork.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricReading.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthOpeningFacts.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthPendingImport.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthPeriodStatus.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthReading2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthRecordViews.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSync2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSyncResultHost.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthTimelineViews.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/LiveSessionEditor.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/LocalChain.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/LongRoutes2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/MapBackgroundPreference.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreCameraUpdates.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLoadStatus.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Movement3D2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/NextSportSession2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ObservationProgressPanel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorLocationControls.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorMap2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingPanel.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingRuntime.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRoute2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorSearchPlaceNotice2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/OutingCommandBar2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Pedagogy2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/PlaceSearch2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/PlaceSearchPresentation.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductActivityVisuals.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductComponents.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductHomeScreens.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/ProgressRhythm2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/RegionalMapController.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/RouteSimplePanel2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/RouteTerrainDetails.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/RouteWaypointsEditor.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/RunningOpponentPreparation.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SamsungManualImportState.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Screens.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SessionCorrections.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SessionScore2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SettingsScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SportPlanningScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/States2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SyncHubScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/SystemAppAuthentication.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Timeline2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Today2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/Training2027Host.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/TrainingHome2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/TrainingPages2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/TrajectorySimulationController.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/UnifiedBackupAuthentication.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/UnifiedBackupHandoff.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/UnifiedBackupScreen.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/UnifiedBackupService.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/WeekReview2027.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/WeeklyBudgetPersistence.kt',
 'app-ui/src/main/kotlin/com/programmesport/adaptive/WorkoutStudioGuided.kt',
 'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungDataImport.kt',
 'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungDurableImport.kt',
 'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthDataEntry.kt',
 'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt',
 'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungManualChoice.kt',
 'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungManualImportWork.kt',
 'app-ui/src/samsungAndroidTest/kotlin/com/programmesport/adaptive/NativeSamsungUpgradeUiTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/Health2027JourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthArchiveOverviewTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthAutomaticPauseJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupAuthenticationJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDailyAggregationJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDailyFaultDiagnosticJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDailyTotalsPresentationTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDataImportTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectFailedUpgradeResumeJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectHistoryRevocationTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectPermissionReturnJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectReadBoundaryTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConvergenceReadingTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthCoverageJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthFreshnessCatchUpTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthHomeRestorationTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthLongHistoryRecipeTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthManualClosedFaultCodeTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthManualDurableImportTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthMixedSourceStatusRegressionTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthMultiSourceJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthPointCorrectionJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthPortableStoreTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthSearchCompletionTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthSessionContextTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungDiagnosticJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungDurableImportTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungEpisodesJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungHealthScreenTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungNavigationJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungPendingImportTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungTestHealthConnectDailyTotalsTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungUpgradeJourneyTest.kt',
 'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/UnifiedBackupServiceTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/AmbitionAdoptionTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/AmbitionConfigurationTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/AmbitionDeclarationCreationApplicationJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/AmbitionPlacementControllerTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/AquaticCaptureTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/AquaticLearningJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/CloudAssistantTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/CoachBodyAfterActivityJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/CoachCycleJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/CoachJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/DataManagementJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/DiagnosticsSurfaceTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodyFirstUsefulStateTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodyJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodySilhouetteTouchJourneyTest.kt',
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
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthClosedDiagnosticJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistory2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistoryCatchUpJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistoryPlatform2027Test.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistorySelectionRefreshJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthOpeningFactsTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthPendingFamilyEligibilityTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthPlatformStoreTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSourceRevisionFailureJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSync2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSyncReadablePageTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSyncVisibleFamiliesTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapAttributionContrastTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapBackgroundPolicyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapFundDiagnosticsTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLayersTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreSearchCameraUpdatesTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreTransportTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreVectorContentCacheTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreVectorRendererTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLoadStatusTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/NanoPreparationJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/NavigationRoutesTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/ObservationProgressJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OrbMoodComposeTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorDepartureRetentionTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorEditedRouteJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorFreeRecordedPageJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorJournalJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorJournalUiTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorLocationUiTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorMap2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorMapLocationTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorPlannerTestEntry.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingOpenJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingWithoutNativeMapJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorUserJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/PedagogyResources2027Test.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/PhantomSessionJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/ProductNavigation.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/RadialMenuFirstFrameTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/RecetteGalaxyRegressionTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/RouteItineraryJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/RoutePlaceChainJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/RouteServiceTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/RouteWaypointsDragTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/SessionScore2027JourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/SettingsPreferenceSnapshotContinuityTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/StartupNavigationJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/StudioCaptureTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/TraceDeletionReceptionJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/UnifiedBackupAuthenticationOwnershipTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/UnifiedBackupEntryJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/UnifiedBackupLifecycleJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/UsabilityControlSheetTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/UsabilityControlUiTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioAdvancedJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioJourneyTest.kt',
 'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioSportJourneysTest.kt',
 'app-ui/src/test/kotlin/org/maplibre/android/maps/SdkCameraHarness.kt',
 'app-ui/src/withoutSamsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt',
 'app-ui/src/withoutSamsung/kotlin/com/programmesport/adaptive/SamsungManualChoice.kt',
 'connectors/build.gradle.kts',
 'connectors/src/main/kotlin/com/programmesport/HealthAutoReader.kt',
 'connectors/src/main/kotlin/com/programmesport/RouteController.kt',
 'connectors/src/main/kotlin/com/programmesport/RouteService.kt',
 'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectArchiveMapping.kt',
 'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectArchiveReader.kt',
 'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectArchiveTransport.kt',
 'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectDailyAggregateReader.kt',
 'connectors/src/test/kotlin/com/programmesport/HealthAutoReaderTest.kt',
 'connectors/src/test/kotlin/com/programmesport/PhotonFallbackTest.kt',
 'content/src/main/resources/assistant-chat-fr.txt',
 'data-local/src/main/kotlin/com/programmesport/EncryptedOutingPersistence.kt',
 'data-local/src/main/kotlin/com/programmesport/JournalRestoreBackups.kt',
 'data-local/src/main/kotlin/com/programmesport/LocalStore.kt',
 'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDashboardProjection.kt',
 'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDashboardProjectionStore.kt',
 'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt',
 'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthPortableStore.kt',
 'docs/RECETTE-PROPRIETAIRE-V1.md',
 'docs/REVUE-CLAUDE-NUIT-20261108.md',
 'docs/REVUE-CLAUDE-VISITE-FINALE-CI110.md',
 'docs/carte/DECISION-CLAUDE-D60-ITINERAIRE-SIMPLE.md',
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
 'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthConnectDailyTotal.kt',
 'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthImportDiagnostics.kt',
 'domain-model/src/main/kotlin/com/programmesport/healtharchive/presentation/SamsungPresentation.kt',
 'domain-model/src/test/kotlin/com/programmesport/healtharchive/HealthImportFaultMetadataTest.kt',
 'engine-core/src/main/kotlin/com/programmesport/AdaptiveRoadmapEngine.kt',
 'engine-core/src/main/kotlin/com/programmesport/AppDestinations.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantBrevity.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantConversationPrompt.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantHealth.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantIntake.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantModelPrivacy.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantOnDemand.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantRouting.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantSignals.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantTurnPlanner.kt',
 'engine-core/src/main/kotlin/com/programmesport/AssistantTurnRunner.kt',
 'engine-core/src/main/kotlin/com/programmesport/BackupBundle.kt',
 'engine-core/src/main/kotlin/com/programmesport/ConnectorRegistry.kt',
 'engine-core/src/main/kotlin/com/programmesport/DayWeather.kt',
 'engine-core/src/main/kotlin/com/programmesport/FactNarrator.kt',
 'engine-core/src/main/kotlin/com/programmesport/GoalProgress.kt',
 'engine-core/src/main/kotlin/com/programmesport/RouteGeography.kt',
 'engine-core/src/main/kotlin/com/programmesport/RouteItinerary.kt',
 'engine-core/src/main/kotlin/com/programmesport/RouteMath.kt',
 'engine-core/src/main/kotlin/com/programmesport/RunningPrograms.kt',
 'engine-core/src/main/kotlin/com/programmesport/SelfCompute.kt',
 'engine-core/src/main/kotlin/com/programmesport/SessionTitlePresentation.kt',
 'engine-core/src/main/kotlin/com/programmesport/chemin/AmbitionGuard.kt',
 'engine-core/src/main/kotlin/com/programmesport/chemin/AmbitionUnderstanding.kt',
 'engine-core/src/main/kotlin/com/programmesport/chemin/c4/CheminProjector.kt',
 'engine-core/src/main/kotlin/com/programmesport/chemin/c4/CheminVoice.kt',
 'engine-core/src/main/kotlin/com/programmesport/chemin/c4/methods/PathMethods.kt',
 'engine-core/src/main/kotlin/com/programmesport/chemin/c5/V11GeneralMethods.kt',
 'engine-core/src/main/kotlin/com/programmesport/chemin/c6/AmbitionAdoption.kt',
 'engine-core/src/main/kotlin/com/programmesport/chemin/c6/AmbitionProtocols.kt',
 'engine-core/src/main/kotlin/com/programmesport/experience/search/GlobalSearch.kt',
 'engine-core/src/main/kotlin/com/programmesport/programme/CatalogMatch.kt',
 'engine-core/src/main/kotlin/com/programmesport/programme/ProgramReferences.kt',
 'engine-core/src/main/kotlin/com/programmesport/programme/ProgramSheet.kt',
 'engine-core/src/main/kotlin/com/programmesport/programme/ProgramSheetAi.kt',
 'engine-core/src/test/kotlin/com/programmesport/AppDestinationsTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/AssistantConversationPromptTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/AssistantModelPrivacyTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/AssistantOtherProgramTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/AssistantRoutingTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/AssistantTurnPlannerTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/AssistantTurnRunnerTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/BackupBundleTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/DayWeatherTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/HealthAutoScheduleTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/chemin/c5/V11GeneralMethodsTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/programme/ProgramReferencesTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/programme/ProgramSheetAiTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/programme/ProgramSheetCorpusTest.kt',
 'engine-core/src/test/kotlin/com/programmesport/programme/ProgramSheetTest.kt',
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
 'experience-2027/src/main/kotlin/com/programmesport/experience/ambition/AmbitionAtelierScene.kt',
 'experience-2027/src/main/kotlin/com/programmesport/experience/ambition/AmbitionDisplayText.kt',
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
 'experience-2027/src/main/kotlin/com/programmesport/experience/programs/BatteryForm.kt',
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
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthHistoryTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthMeasureNatureTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSources2027Test.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncReadableTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthSyncTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthUniverseTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/pedagogy/PedagogyTest.kt',
 'experience-2027/src/test/kotlin/com/programmesport/experience/training/LivePresenceTest.kt',
 'gradle/verification-metadata.xml',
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
 'tools/bootstrap_gradle_distribution.py',
 'tools/check_ci_supply_chain.py',
 'tools/native-durability/d60_itinerary_ui.py',
 'tools/native-durability/fixtures/SYNTHETIC-HEALTH-v1.pshealth',
 'tools/native-durability/preview_assistant_ui.py',
 'tools/native-durability/preview_backup_compat.py',
 'tools/native-durability/preview_outdoor_ui.py',
 'tools/native-durability/preview_push_smoke.py',
 'tools/native-durability/preview_upgrade_smoke.py',
 'tools/native-durability/test_d60_itinerary_ui.py',
 'tools/native-durability/test_preview_assistant_ui.py',
 'tools/native-durability/test_preview_backup_compat.py',
 'tools/native-durability/test_preview_outdoor_ui.py',
 'tools/native-durability/test_preview_push_smoke.py',
 'tools/native-durability/test_preview_upgrade_smoke.py',
 'tools/test_bootstrap_gradle_distribution.py',
 'tools/test_ci_supply_chain.py',
 'tools/test_pedagogy_packaging_reserve.py'])
D58_FIX = {'files': {'app-ui/build.gradle.kts': {'mode': '100644',
                                       'sha256': 'b4713ebd6a59aa9f1357bdf5e3c1e561ba6a03ec256bb1a07d1ee1f6856fa80d'},
           'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFunctionalConvergenceTest.kt': {'mode': '100644',
                                                                                                            'sha256': '5c03c89c9f2c795a04b119260582e1662d589c564b7cb766db1cc62c1d2b931c'},
           'app-ui/src/main/AndroidManifest.xml': {'mode': '100644',
                                                   'sha256': 'f7097eec0cfc0b82ae2ba50abcecd6384086902bff9351a99ab06f8fb496a6ef'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ActivityFileImportScreen.kt': {'mode': '100644',
                                                                                              'sha256': 'cf09931640b0e6903a092a694c812cf4fde44cf280ae201b5016aca6312404df'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AmbitionAtelier2027.kt': {'mode': '100644',
                                                                                         'sha256': 'd1f745765648fac3e213a25fd07bdf45b111a7ef00886fd90d1117cad0a211c7'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AmbitionAtelierController.kt': {'mode': '100644',
                                                                                               'sha256': '39da14b3edfb10365381006bae34efa7b628922969a9128716718ae83f9fe519'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AmbitionDetail2027.kt': {'mode': '100644',
                                                                                        'sha256': 'bca76003caf739a0188a6e0ff96de502cdc7e09cf08e5ecf26d17f0e6c79f379'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AppLock.kt': {'mode': '100644',
                                                                             'sha256': 'd281d8b5df4f78522a10f66b0fa7337900b883f7ed2cbe4b76534bfa1a0853d0'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt': {'mode': '100644',
                                                                              'sha256': '7ecd4564f6fef6d2d03a21d193bb140ca90e053bbb915708c80af0cfa74b46d0'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AquaticImportedMeasures.kt': {'mode': '100644',
                                                                                             'sha256': 'b1f6fb05468bb3daa609f1adf540cdc89baf03f9b93868e22e0deb110cd2c98c'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Ask2027.kt': {'mode': '100644',
                                                                             'sha256': '1f708083eb2c3238791c7f36fa9a5690685df43c4c6afd588aedf4245feb2d30'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantContextPicker.kt': {'mode': '100644',
                                                                                            'sha256': 'ebd2d29bef3e063f274acb0fb7f75164a0935f907d5dcd4534c534c3ea0c4209'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantHealthArchive.kt': {'mode': '100644',
                                                                                            'sha256': '56c5cbaa1cb98a3dd85354a96c5c82f597942129fcece2a565b9f29311017900'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantResponderChoice.kt': {'mode': '100644',
                                                                                              'sha256': 'a5bb34c79f5692b8dde57e07877cb1b12ce81d929489bd4bfa8d1996d65d6eb2'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantScreen.kt': {'mode': '100644',
                                                                                     'sha256': 'ab1ebdf2417d6540f1cb8a843a28d962349ce5ce1fbfc6630e5b9f4f40b7ec93'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantSettingsScreen.kt': {'mode': '100644',
                                                                                             'sha256': '834ad3390c82f54879f99aa6baa978fa01e07228e1065f569cf159e3d443e975'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/BackupPasswordDialog.kt': {'mode': '100644',
                                                                                          'sha256': 'd30a3653f19017fde3533d9d411225ce94a640d252eb91cc77748e6ad271f902'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/BenchmarkScreens.kt': {'mode': '100644',
                                                                                      'sha256': 'bac1cd9b7a09c27f240c7293b4045d331df857a42ff1c5edb6d78b02caebc6fc'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/BenchmarkSound.kt': {'mode': '100644',
                                                                                    'sha256': '64cee77481da2bfb83e61131076c398b80d2cf18d67ef6a408bc814aed322639'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/BodyFigureRaster.kt': {'mode': '100644',
                                                                                      'sha256': '5e6820ba6c829fa32c959767c702013c7fe1bf92587e77441e6321f12c92e505'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/BodyMap.kt': {'mode': '100644',
                                                                             'sha256': '1014bdb749f1172b24e350cd5a9f184fb681390ac8d554e13e020691aadf7eec'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Brief2027.kt': {'mode': '100644',
                                                                               'sha256': '525084784cbaad60e7696080bb5f5c4e35717438dba168f6c149aba8b906cd13'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/CalculatedPlanningActions.kt': {'mode': '100644',
                                                                                               'sha256': '45ddf2442b1ba7648c2a78cdbf0e6f4c8cee844ebf04da97ef3dc60cf913187e'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/CapacitiesScreen.kt': {'mode': '100644',
                                                                                      'sha256': '6609108023e2322ef92bd333616860d8a8de0af9253734b0648aed9312ab2dac'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/CatalogueSketches.kt': {'mode': '100644',
                                                                                       'sha256': '42bdc173a8e54cf2c5265c5b943041b56bea91bcb523ed51dd7bd989341ecc28'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Chapters2027.kt': {'mode': '100644',
                                                                                  'sha256': 'd24f62d1faac93cd19d3ebefe63b9da2b78d5921e2b1c7c59555043de4b3b0c6'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/CloudAssistant.kt': {'mode': '100644',
                                                                                    'sha256': '78f8413a1bd6217b5535637c62f7e6c99eda2a79a3188311e5a830fdf2e23375'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/CoachScreen.kt': {'mode': '100644',
                                                                                 'sha256': '2eb7d71ef14caa85c8ffee820bdfcf4a94c86568bc241db07ad3ff4f5af78a4e'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/DataManagementScreen.kt': {'mode': '100644',
                                                                                          'sha256': 'dfd97389a687781216d15eadd106c37523c177f3fe2cd9a428a4a19468211278'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Diagnostics.kt': {'mode': '100644',
                                                                                 'sha256': '41c376ffe63dd4801fa3305b4887f2c15e7aad3eabb09d580667cec2e6aacbbf'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/DigitalBody2027.kt': {'mode': '100644',
                                                                                     'sha256': 'fee52edeb17359485c458d49e114d4d210a4a610fc707cfc7b80b50c2c155fcb'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/EditorialLibrary2027.kt': {'mode': '100644',
                                                                                          'sha256': 'a47cd62dbaf529f178dc095ebab0826cfdac1116ecb0b32a280fee6cfa31a3f7'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/EffortFields.kt': {'mode': '100644',
                                                                                  'sha256': '33850c5493d718b459e9af38555447e64b4b97cc163581d7095d0cd66fa60040'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/EntityLifecycle.kt': {'mode': '100644',
                                                                                     'sha256': '9a690bba5187cebbeff4e02f05364649fd8f1b6ec6055cbc111109e5e0505200'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/EquipmentLoadField.kt': {'mode': '100644',
                                                                                        'sha256': '6977c5fcdf5e7c0c1c9fdf7c2eb9dec8835b5d39ed0c3df200268ec6c8a7f588'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseExplorer2027.kt': {'mode': '100644',
                                                                                          'sha256': 'eaa6a157ccb372a622b260d6fd320defba83530e1d23271b8c05254c9feb97f2'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseGoalForm.kt': {'mode': '100644',
                                                                                      'sha256': '94ea50c5c91dd0e78f4bf9719de450c0e1d10f9eabeae87bf677603ad672cea9'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/FeatureNavigation.kt': {'mode': '100644',
                                                                                       'sha256': '66f117388350ca4492a2a944611e21ed6c227da9516f055d3cc5cb282153e1bd'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/FirstPullupAssessment.kt': {'mode': '100644',
                                                                                           'sha256': '2eb1e7a2fc5cae79e41e9d1fafe6e9dedf7702c1bfb9ac71e96798e11ea2a930'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Forms.kt': {'mode': '100644',
                                                                           'sha256': '348b44a81880a32b4a8fef6165e7ae994d7b939ae4fcd7a56339042666f2759e'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/GlobalSearch2027.kt': {'mode': '100644',
                                                                                      'sha256': '32743493ef077a967d91ae9b8ad33cfba5e554d862401be20c4f419e38403e7f'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/GlobalSearchHost.kt': {'mode': '100644',
                                                                                      'sha256': '93c539608fb19d7c4dd19fb57b7646352eea1c499a15c6321fed13783fa154af'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/GoalProgramComposer.kt': {'mode': '100644',
                                                                                         'sha256': '1fff92a45569a02ac928de82fa998bb31fdc73825c1853b270ab47793ca1f2b5'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Health2027.kt': {'mode': '100644',
                                                                                'sha256': '2ef7e37d8dc036cd7025350467c5f14431b88f9d7362d17f2d1dd2301d5357b6'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAnalysisViews.kt': {'mode': '100644',
                                                                                         'sha256': 'a83bda68e8c2399f446d04a81180e7c8cbebbd7b4f66caacb925d6be154d59b1'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveBackfill.kt': {'mode': '100644',
                                                                                           'sha256': '3970489dfcbe58e922252ec9588552daa0aac3ef5862778ddfcdc6d43829cf91'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveNavigation.kt': {'mode': '100644',
                                                                                             'sha256': 'eb127e54de832d33239f6ff81bef8182a9a0272ef309b61028a9880bee4a48df'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthArchiveOverview.kt': {'mode': '100644',
                                                                                           'sha256': 'a70ef138e088c76584113d137d03c54199f97f1e0f1937ee3adf0cdeaf52023b'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAutoController.kt': {'mode': '100644',
                                                                                          'sha256': '09cba361413af764fbe02e48a3475408591f9deaa7b57b16b389e1e97f11856c'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthAutoSettings.kt': {'mode': '100644',
                                                                                        'sha256': '131f1ce7ecdf131df643da540e9edabf1064a7e39bcaccf8e8927cd802d46bf2'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBackupPanel.kt': {'mode': '100644',
                                                                                       'sha256': 'd06fe8970c88a86a8743112f33747db0e7156a219e508417cccb9c113254d013'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBackupScreen.kt': {'mode': '100644',
                                                                                        'sha256': 'e366347605d802964bfeb48006908d3abff832bd13142d4a10415c14d0d76231'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthBrief2027.kt': {'mode': '100644',
                                                                                     'sha256': 'dd3042828b4ab17215cab1054ef568e2feed955aa5f4ad1ffa9d405bf84fc363'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthCatchUp2027.kt': {'mode': '100644',
                                                                                       'sha256': 'b8a29f51acf701a88b42f434a527501c849f878a8d485c936ca6e61683531c91'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthCharts2027.kt': {'mode': '100644',
                                                                                      'sha256': '37c163c81d3c5320a90e25f59ed940fab8b360978cc3eb0f7249a7ee6601b9d9'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthClosedImportDiagnostics.kt': {'mode': '100644',
                                                                                                   'sha256': '5765debe928ebebe989a7cc66e185de511baf8e199fd324c931d51b67f7cb32e'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataEntry.kt': {'mode': '100644',
                                                                                            'sha256': '6f13b54f9d1cee58c55ab4f258c94c589bc074d0b76161f6674a6bc29a5e20d9'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDataImport.kt': {'mode': '100644',
                                                                                             'sha256': 'a5cd92a89dda3d3e94a12f9a1849cb0890c666fb6f6df5db157bab9ba8f9c15a'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDurableImport.kt': {'mode': '100644',
                                                                                                'sha256': '426e6d0d1a35d0c4f6ee2bfad8e7fa2c97423f40094b89494b4966916e7a0162'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectScreen.kt': {'mode': '100644',
                                                                                         'sha256': '310d1a8cd9e07b2b38922168100d8cc9174c376e7272c2ec945cdc05faded2e2'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthDashboardReading.kt': {'mode': '100644',
                                                                                            'sha256': '900c5089aad17a923bbf7140947608f658685b1766cb2a8f0d7af168338f0496'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthDataCoverageScreen.kt': {'mode': '100644',
                                                                                              'sha256': '2d0ec3f9a025c5cad91f66efaf264b17acd0445dfa4cb94b640382b05b7302b4'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthDataWorkspace.kt': {'mode': '100644',
                                                                                         'sha256': '5f4035454d410141afc32fb2921e5b25ede89983980e63699037d2c5aff42227'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthEpisodeCorrections.kt': {'mode': '100644',
                                                                                              'sha256': 'c3692b0c995dffe0d50ca97bece0ea9c213ab86d69bace7baeb91abb3edb97bc'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthEpisodeViews.kt': {'mode': '100644',
                                                                                        'sha256': '0d3f83e96ad23a494b75a7775a8049a354b02d1f50a2568272ce68d9fc6e7b98'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthFactsReading.kt': {'mode': '100644',
                                                                                        'sha256': '00ece6c63608855d5c8bf8fc435d084a0fdffc6e1533280064508cf716a68bf7'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthHistory2027.kt': {'mode': '100644',
                                                                                       'sha256': 'afec5d3b24954a5eb3c664ff5b12277d48e8f4de9ad468ef75ea5933bfc68875'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthHistoryHost2027.kt': {'mode': '100644',
                                                                                           'sha256': '24b12337c195643e85c955985353e1c5e04ddd47d891f9760f2073831036587a'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthImportDiagnosticPanel.kt': {'mode': '100644',
                                                                                                 'sha256': '4758ac56c2f7d8864ae829072eb0174913d27ac703b9b62495384aab9907973c'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthManualImportWork.kt': {'mode': '100644',
                                                                                            'sha256': '0d32bedcab459851a681f4acd3a8fc108680c9755f1254cacd78281b3cc64f46'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricReading.kt': {'mode': '100644',
                                                                                         'sha256': '0224dcafd9b62a064c0da75128d3ba97c0875302529e92c824d3904a330ce9ed'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthOpeningFacts.kt': {'mode': '100644',
                                                                                        'sha256': '8e2f120763efcc3999243a57db9cb794e5e6740c3e709bfc0f73afce702f07c1'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthPendingImport.kt': {'mode': '100644',
                                                                                         'sha256': '445de856082ab2ed0ee607d2c50556aab27bf5dd6a18cd46c54866b0a8682bf5'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthPeriodStatus.kt': {'mode': '100644',
                                                                                        'sha256': '1b7bcb8c97eb0ef7af01d010ce858418a8bc3b5ef62a48c038567ddbded57750'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthReading2027.kt': {'mode': '100644',
                                                                                       'sha256': 'f98c9e40f8676e43d68989219a642009335af0a81a7731692e7052b085776627'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthRecordViews.kt': {'mode': '100644',
                                                                                       'sha256': '6c68c1a627409020f7f161e66da9341f3c8663e21c8f76240c20637c24b4a9da'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSync2027.kt': {'mode': '100644',
                                                                                    'sha256': '3766ba0cfc983e42bbb249859b629d7e618c450eb9985a9148d1a73bfe580a67'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSyncResultHost.kt': {'mode': '100644',
                                                                                          'sha256': 'e834b347a5882c4f47e564e46bb3ff81a2285ff53093a8d17a6c43253365b03d'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthTimelineViews.kt': {'mode': '100644',
                                                                                         'sha256': '95373976ffcd341b0e8e71a0d4b8b0d4b4925b12f75ff74f098369d493015553'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/LiveSessionEditor.kt': {'mode': '100644',
                                                                                       'sha256': '649612a88f66b26ad2e68ab4fa1834d7260c07295a1268e5ecb6731238c59985'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/LocalChain.kt': {'mode': '100644',
                                                                                'sha256': '71ce6ad480a8657398ea6596ceb904acc240bda07baac29123060f18d9f82f21'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/LongRoutes2027.kt': {'mode': '100644',
                                                                                    'sha256': '1281fc57666605997137c87222acce6c6aae490610c77aef856bfe4d2b680847'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt': {'mode': '100644',
                                                                                  'sha256': '0cb8f9e79466494eba08e8a458ccb2ec9b7ee9f3cfecd46a17f99f7ebed3da22'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MapBackgroundPreference.kt': {'mode': '100644',
                                                                                             'sha256': 'aa5b75f4b247d3943cf961b4025fc74af44f61f9de66f2b48d2f7d64625e34eb'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreCameraUpdates.kt': {'mode': '100644',
                                                                                           'sha256': 'f7b50d22f60dd2a0f8d4d96f7fd2db9d029f4cfa4c9ebf1fcc4515d023c838c5'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLibreRouteRenderer.kt': {'mode': '100644',
                                                                                           'sha256': '56661e3883a6342d50d8d9a75952f3ce77b1c3b43680ebf4925fa3c670face9f'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/MapLoadStatus.kt': {'mode': '100644',
                                                                                   'sha256': 'c3c9f0f697f6c075836d95df5c4699e5b0c35cc43c78e11a36fb715e9a5de6bd'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Movement3D2027.kt': {'mode': '100644',
                                                                                    'sha256': 'c4736b812a65775b2903d21c0698589c558c325f578bc9201bdf7f94a2505907'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/NativeMap.kt': {'mode': '100644',
                                                                               'sha256': 'c13186c6932faa8f33177ee669241ce34332457b582ff0a77fa819838b050604'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/NextSportSession2027.kt': {'mode': '100644',
                                                                                          'sha256': 'a5be8616afce2d23c57c82fc09a8185f2b0f2894511e7aa17b9425b021d7be98'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ObservationProgressPanel.kt': {'mode': '100644',
                                                                                              'sha256': 'ee96a9b07cf0447c1ec685a335aff8f5c78fbb1bd46bd1607073203487a687af'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorLocationControls.kt': {'mode': '100644',
                                                                                             'sha256': '0821c5a741d07c36c5dca3d0b396845bb0a5af9a4aa132898b20fe665e102bcf'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorMap2027.kt': {'mode': '100644',
                                                                                    'sha256': '57023f6c8bb19e5a196637619e2fa4ed06b911b87d2bc81acdc1ecd30936514d'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingPanel.kt': {'mode': '100644',
                                                                                           'sha256': 'd9a97bcbd4b60e246030f82802b9ecceec70c00912d8697eceacfb0cbab6fda2'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingRuntime.kt': {'mode': '100644',
                                                                                             'sha256': 'b19b79557329f5ec6c4b719988da14a38d93ffd0ff4abd8c2c498ec3c435862e'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRoute2027.kt': {'mode': '100644',
                                                                                      'sha256': 'd68284a46d6e9eef89c03c15bcd0ff5efc4ebb347772693d7eb02de730df963b'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorSearchPlaceNotice2027.kt': {'mode': '100644',
                                                                                                  'sha256': '3db2e46ee908bbf10b14ea69a14e9012e1b48fdb7ed2739ab82b6ddd57e14138'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/OutingCommandBar2027.kt': {'mode': '100644',
                                                                                          'sha256': 'ff2180126d6047b0367996744a72600e41b9cbc44805a5853db4abe3027d7de7'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Pedagogy2027.kt': {'mode': '100644',
                                                                                  'sha256': '5b31b9db3aa78e30a3df3ce1950594cbafeef705b4b027250fae9eb31d030dc0'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/PlaceSearch2027.kt': {'mode': '100644',
                                                                                     'sha256': '7829513a179c5da3737b7ff9ed9f123394b4e1a086252208ba330db92ab103e4'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/PlaceSearchPresentation.kt': {'mode': '100644',
                                                                                             'sha256': '89a57d246f6cf6c033800b88e691fb83b8b07b0bb31e809f6bc8c80754a14a02'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductActivityVisuals.kt': {'mode': '100644',
                                                                                            'sha256': '6f17f7ade468208708b8cf4cdf4f333dd1dc11f6241a739da6a43c7fd8f41196'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductComponents.kt': {'mode': '100644',
                                                                                       'sha256': 'abe6bce2cf5f4f4da4c048ab31a3beb070089ac8df085a50f648d6105065f9b6'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ProductHomeScreens.kt': {'mode': '100644',
                                                                                        'sha256': '7af82ce378acfad78a60f1b3b290bd4bf2043a935c99b51ee760e0d9aa893d17'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/ProgressRhythm2027.kt': {'mode': '100644',
                                                                                        'sha256': '3ea268b2884256cd74624f046d4a7478f690b5f94e84f054dfeb75d576042c08'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/RegionalMapController.kt': {'mode': '100644',
                                                                                           'sha256': '0e39354ddd896c72202c0ad3f66146b8fefdaa38ed2758e282d4be3c4b14f527'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt': {'mode': '100644',
                                                                                  'sha256': 'c5f9cd2d812fedc38bd0a975700f8feadfa697ed60a3a802cc6c71705023c73a'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/RouteSimplePanel2027.kt': {'mode': '100644',
                                                                                          'sha256': '2bdf5bda9b5e65800b99780bdd70ad3461cc5484b6abb7235118975634a0005d'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/RouteTerrainDetails.kt': {'mode': '100644',
                                                                                         'sha256': 'b452b67ddabce1d6eb1c1b1e205daab5e192cba1f69fde98725c52f0c840c5c8'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/RouteWaypointsEditor.kt': {'mode': '100644',
                                                                                          'sha256': 'b1254eb76bb6754b219fd1f7cf8a952e31002d3fa015adff500591f036e7fb7c'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/RunningOpponentPreparation.kt': {'mode': '100644',
                                                                                                'sha256': '45b050d72bf2533d7e648c59bbca55a17441f152a50cd1099050ff6dbe2a0d4c'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SamsungManualImportState.kt': {'mode': '100644',
                                                                                              'sha256': 'b75ebf507a749e948959348eeab2f1aad81a7d46b88f84d3c48b55bf0fc47b36'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Screens.kt': {'mode': '100644',
                                                                             'sha256': 'b9107e6c00fe6e32a3d49709aba8022e35d0b7fd19c3d1fa5ee4f8e9470626c7'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SessionCorrections.kt': {'mode': '100644',
                                                                                        'sha256': 'b691981dada3f29251c65920c64820ec837886a42eb860da9736e62b523b827d'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SessionScore2027.kt': {'mode': '100644',
                                                                                      'sha256': '9290a83e880852cd82edf6fbf958d801a289cb6104db930378cb2ee80bf1bf4c'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SettingsScreen.kt': {'mode': '100644',
                                                                                    'sha256': '3fef47b634d5d8c857e871acb77da620881a80f4f5caccce8bceca9968017f22'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Shell2027.kt': {'mode': '100644',
                                                                               'sha256': '5a9b06f3952cd6cb3719c150cf891d9fe933c1a4ee1c5ec4cf1f32b0d643ccd5'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SportPlanningScreen.kt': {'mode': '100644',
                                                                                         'sha256': 'bb38ed6f1fb7891c7ec55ef674aff8262faa20d708d6e62e5b777c389bb77bc0'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/States2027.kt': {'mode': '100644',
                                                                                'sha256': '46908fa02eb6c62fb4377b93c3dee33cb60f16028f0bac15ac87b356ffbc9ed6'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SyncHubScreen.kt': {'mode': '100644',
                                                                                   'sha256': '23f8fe4cf086a78e907cd94c173f7597d6d68cfde379a590317a98e61e346244'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/SystemAppAuthentication.kt': {'mode': '100644',
                                                                                             'sha256': '6abb8fb19aa4ace5444a3ff55eec85fce92dfe3323604a99ee5a1f2c5bdaa7cc'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Timeline2027.kt': {'mode': '100644',
                                                                                  'sha256': '58fcb4d10025788826abebf37bcace7670f9118a2b10293ec0c95031a9c76be2'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Today2027.kt': {'mode': '100644',
                                                                               'sha256': 'd2dbae8b7f28c1eff0a08eff2797e251ca55ceacaac62014ca9378f3318c6583'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/Training2027Host.kt': {'mode': '100644',
                                                                                      'sha256': '6e23c1beb2f8611bbd64ad37877c3f21d2d62ae8c49d4eea4b2f8ea4e1fcca83'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/TrainingHome2027.kt': {'mode': '100644',
                                                                                      'sha256': 'f7941b784f58031bca625ee842ce68ad4a380441e96462f36718f6b6ee34f277'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/TrainingPages2027.kt': {'mode': '100644',
                                                                                       'sha256': '9276d8dfb56bb633eb986ce3b765b34296372a224aa37f1fe7c81460b445ed61'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/TrajectorySimulationController.kt': {'mode': '100644',
                                                                                                    'sha256': 'c72d1bdd5fb28e391679489ca7feb073f04c945e3a42b0b681bc09d237294803'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/UnifiedBackupAuthentication.kt': {'mode': '100644',
                                                                                                 'sha256': '4a32e2686f23761f89e017bc16b88093d38570f7a3ab83eab87d3a3a66319dcf'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/UnifiedBackupHandoff.kt': {'mode': '100644',
                                                                                          'sha256': '2b5dcf06db89010eefa8150957589baed5fccf6380d96523e5765193a69435b3'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/UnifiedBackupScreen.kt': {'mode': '100644',
                                                                                         'sha256': 'e2962a7d7b9c5c93a84f5002eb9d10e642005606c09f7a53f108be34df77a5fd'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/UnifiedBackupService.kt': {'mode': '100644',
                                                                                          'sha256': 'd2cc473b7501b726dd590335fbae02e4136cbf426f889aaf8abd8ac9b6b3a0b1'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/WeekReview2027.kt': {'mode': '100644',
                                                                                    'sha256': '050f599884787b61d201793e37856ba4aa2abcbdbca6d858d932d4ea3c48d3bf'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/WeeklyBudgetPersistence.kt': {'mode': '100644',
                                                                                             'sha256': '8411886d7085ea2edbc09fe2ba8dfb59545483a63c564fa050c74765a8c034b6'},
           'app-ui/src/main/kotlin/com/programmesport/adaptive/WorkoutStudioGuided.kt': {'mode': '100644',
                                                                                         'sha256': '79a68428aa20160eccdcbce3913eadc03ed23e4e17e2dc483f3615d8628e31da'},
           'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungDataImport.kt': {'mode': '100644',
                                                                                          'sha256': '0c9bac419b9fc1bc85822509bb863561405403fe229c8a3ba73e08778214a82d'},
           'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungDurableImport.kt': {'mode': '100644',
                                                                                             'sha256': '123eb91ad598fa6083fb3100ff928be2365980491d14a6638e1c475a85f82c8d'},
           'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthDataEntry.kt': {'mode': '100644',
                                                                                               'sha256': 'cb938eeec68b907b16c43cf8393f0274575a006579dba7e6c521db60bb00494f'},
           'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt': {'mode': '100644',
                                                                                           'sha256': 'f4499cd1b28ba6deed70417eb0246a09fcf04a497156ecb25460b5ed4259b06a'},
           'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungManualChoice.kt': {'mode': '100644',
                                                                                            'sha256': '4ad5b7268b1785424a21c2a0891ada7cb42db102a23c8d2d51eabdf2724f7d66'},
           'app-ui/src/samsung/kotlin/com/programmesport/adaptive/SamsungManualImportWork.kt': {'mode': '100644',
                                                                                                'sha256': '09a195d4a23dcfbbbdad271d6eb06b313a29dd7913f87c55ac7d954d4273ee21'},
           'app-ui/src/samsungAndroidTest/kotlin/com/programmesport/adaptive/NativeSamsungUpgradeUiTest.kt': {'mode': '100644',
                                                                                                              'sha256': 'a15be618650ca77b5d37df5d9cd56aee5fafde638401031c8331503cf61cd43d'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/Health2027JourneyTest.kt': {'mode': '100644',
                                                                                                  'sha256': '13db1b5b3616653e974df05f5f67ece248c08c030987a3cfd9b958768c7ad02a'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthArchiveOverviewTest.kt': {'mode': '100644',
                                                                                                      'sha256': '89db48f88994358aecba9e0926027ccec54b1878308b065db813c4382210c2f6'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthAutomaticPauseJourneyTest.kt': {'mode': '100644',
                                                                                                            'sha256': '6277d9e96251306a206cd5281fe7bd821fa5095a3cc33ee132eac736c4f1fc7b'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupAuthenticationJourneyTest.kt': {'mode': '100644',
                                                                                                                  'sha256': '511ea511b2ce0fdf3e039f4233e3d2d9fde457792879dd1423dbeb296fb73793'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthBackupJourneyTest.kt': {'mode': '100644',
                                                                                                    'sha256': 'c161c01618e95ccdcfbba249cee1a9bc557435ffe9c106cc0f0c6ad8a97a55e3'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDailyAggregationJourneyTest.kt': {'mode': '100644',
                                                                                                                     'sha256': '63dd6fe5b8fa6512a2e3a261d561f53ce8c95a50993f9963e5767a1756adb653'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDailyFaultDiagnosticJourneyTest.kt': {'mode': '100644',
                                                                                                                         'sha256': '126d88b7cf3821c29b8d3782e2e3e6becc7c2ed7348b479b0233e69f04d6ad6c'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDailyTotalsPresentationTest.kt': {'mode': '100644',
                                                                                                                     'sha256': '8d6075b48aca57a7ca237bb44960bdb4d6ef188a4c55b6a2061cbb41bc76a5de'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectDataImportTest.kt': {'mode': '100644',
                                                                                                        'sha256': 'b31088cf2e5204e530c2a880f68552efdc23e60a1e64061f410941bd7d985e75'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectFailedUpgradeResumeJourneyTest.kt': {'mode': '100644',
                                                                                                                        'sha256': '620d905679d07deace6170a232c8052b99b93fdbb988f6753cdb614d360988f8'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectHistoryRevocationTest.kt': {'mode': '100644',
                                                                                                               'sha256': 'e9cc956e1079c907f5e5a19c37f84c38157a6fc7e2be46f72735086465ac1a04'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectPermissionReturnJourneyTest.kt': {'mode': '100644',
                                                                                                                     'sha256': 'e7f9ee64d971707e0bbe0e78bcb85048802f40311b9e060958a0cca91a0e58e0'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConnectReadBoundaryTest.kt': {'mode': '100644',
                                                                                                          'sha256': '1b54374162a38d5ec233713f52d1899a8943c299934db31e8ab647cf37e9d76a'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthConvergenceReadingTest.kt': {'mode': '100644',
                                                                                                         'sha256': 'b66e590e06043324827268c732e293d6480bd3b8b2028937e91fa298a497911c'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthCoverageJourneyTest.kt': {'mode': '100644',
                                                                                                      'sha256': '161cc21004021b22b7bb6ba62e62b74397b8e4c2395915305fe9a9b31782bd74'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthFreshnessCatchUpTest.kt': {'mode': '100644',
                                                                                                       'sha256': '646b18c04fab005d14f24dde2d4da0b624f7a9c70628fcbcfcfea573985f5348'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthHomeRestorationTest.kt': {'mode': '100644',
                                                                                                      'sha256': 'aa136999ff38292775e0e3cabbe54ba68b290b299eb9cb5bae5904b8daab0344'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthLongHistoryRecipeTest.kt': {'mode': '100644',
                                                                                                        'sha256': 'b64eff713a56d5bf3581be9948ba29c18daeb53ef3ddef5bc24ad99612786259'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthManualClosedFaultCodeTest.kt': {'mode': '100644',
                                                                                                            'sha256': '291bc9c11861bfe57361efc9c192008b5f7a3454893254a202aeb74990e5809b'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthManualDurableImportTest.kt': {'mode': '100644',
                                                                                                          'sha256': '6530c129a14303035c612d1edffb06a69019c1104e45f1e18a5f9f9aa276882e'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthMixedSourceStatusRegressionTest.kt': {'mode': '100644',
                                                                                                                  'sha256': '96d5e1d709451076207bc6683d0457caa733df38ad96bd79fa67c5e833fab546'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthMultiSourceJourneyTest.kt': {'mode': '100644',
                                                                                                         'sha256': 'bb6f97764e100c47b63d81802d1af0ec000d7270f508485764287091dfb4cf8a'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthPointCorrectionJourneyTest.kt': {'mode': '100644',
                                                                                                             'sha256': '0f5e121ba863bb6136428928899407ad62f900256248f4f9c60b0ac5d51a3bcf'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthPortableStoreTest.kt': {'mode': '100644',
                                                                                                    'sha256': '3497561aac60be0e2eace2293882b5fcb070704231e4ae46faddfb4b5d767dd6'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthSearchCompletionTest.kt': {'mode': '100644',
                                                                                                       'sha256': '474bf8a0a96da80239a89fb9618072cbcabab5839ee3f7f423adcf917c99b969'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/HealthSessionContextTest.kt': {'mode': '100644',
                                                                                                     'sha256': '6ec9b0e2907fd01e31c765149218ec5cb335715ff139c150be967f08ddb5686a'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungDiagnosticJourneyTest.kt': {'mode': '100644',
                                                                                                         'sha256': 'c6db9a9e43853ecb3d349f3ac6eaff243df79df13c86ce22da7585fb79acfab4'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungDurableImportTest.kt': {'mode': '100644',
                                                                                                     'sha256': '59e873c895cc9244f4506af95fa849da2961430aa55afc3c7679c8105ad1ea9f'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungEpisodesJourneyTest.kt': {'mode': '100644',
                                                                                                       'sha256': '5397d4ef881f8d3f98f0b4fd65df62f130d44752b5198d13f0b1f4e10c024ebb'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungHealthScreenTest.kt': {'mode': '100644',
                                                                                                    'sha256': '403297fd196cf465e695ad7abf8974771a9522da9be59c0427e6cc915fc0e0c4'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungNavigationJourneyTest.kt': {'mode': '100644',
                                                                                                         'sha256': '28c6b304f499374f881b3fd1b11d6106df74c303c26dbd5d5b012f715a5f7cb3'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungPendingImportTest.kt': {'mode': '100644',
                                                                                                     'sha256': '0f17e9616e33ae95d714b592ad3b0a896de41b147f358179be63465d0c447210'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungTestHealthConnectDailyTotalsTest.kt': {'mode': '100644',
                                                                                                                    'sha256': '15ebcf49bbfa40d005fea07a2200000d123ce37c0c5f589e8e06846e673b25e9'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/SamsungUpgradeJourneyTest.kt': {'mode': '100644',
                                                                                                      'sha256': 'b5d5d9be0f27333cda2e875570868aae75160806477fdf226514684f87ea8b48'},
           'app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/UnifiedBackupServiceTest.kt': {'mode': '100644',
                                                                                                     'sha256': '7e7011172b9a8ab88ee29c0bdbd3e6e16164f757f40f0f3f4500ab7c59919ee7'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/AmbitionAdoptionTest.kt': {'mode': '100644',
                                                                                          'sha256': 'c9ebe2651b8d136ba43b9738bd8fa560c812a62c3bbe66000b0bf08cda5e5bd7'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/AmbitionConfigurationTest.kt': {'mode': '100644',
                                                                                               'sha256': '92923e75f791e9b3937879ed288b612a83c20ac520587743d2c7d4bf2cf4a9dd'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/AmbitionDeclarationCreationApplicationJourneyTest.kt': {'mode': '100644',
                                                                                                                       'sha256': '6cbdb83abb17916eebbf7a1b3ff3efda30fcae8a885231ecafc5a2ea74f30d1b'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/AmbitionPlacementControllerTest.kt': {'mode': '100644',
                                                                                                     'sha256': '75efe005ddbc5fbf084573a195ca7caa109b4ed66a811bc021e0dc1809a9723c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/AquaticCaptureTest.kt': {'mode': '100644',
                                                                                        'sha256': '4893aad3e81a4c9e8e9db34c2153844249ba50e12b1d96b175b8588771b8ea97'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/AquaticLearningJourneyTest.kt': {'mode': '100644',
                                                                                                'sha256': 'e6e196d368ae419b13a57cabdfa323b413bdc462c8f2dbb086207089c489564a'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/BenchmarkJourneyTest.kt': {'mode': '100644',
                                                                                          'sha256': 'fc17e3b9d952883ea6352afef488b1828c84fa6ecb564052922758e96c774844'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/CloudAssistantTest.kt': {'mode': '100644',
                                                                                        'sha256': '3649a7ededcec03fcd41e5c77daf8d16029689b53dd640d8d35bc102ced39735'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/CoachBodyAfterActivityJourneyTest.kt': {'mode': '100644',
                                                                                                       'sha256': '2db6b67aadb76f7251ae4e683caf3d33655a8a54b57a8c822ee933a07ec6e77c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/CoachCycleJourneyTest.kt': {'mode': '100644',
                                                                                           'sha256': '396f74922c326370f6b96b66a074b7a125b1b126fe74b180c31b11cc76bb9064'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/CoachJourneyTest.kt': {'mode': '100644',
                                                                                      'sha256': '5a969df8cdb8d1524bdb41d3b3ca2ab1d465d3e8c1a94777275b81f2d5d4b1c6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/DataManagementJourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': '661e3fb4a6fa1d7ed96de7cbf338abd08ff734f263af0cdccc253d4fc66f7c21'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/DiagnosticsSurfaceTest.kt': {'mode': '100644',
                                                                                            'sha256': '09713c9e5e1af89aaf48e93f0ef5c2fb909ce26908044df3b4da642f1515016f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodyFirstUsefulStateTest.kt': {'mode': '100644',
                                                                                                     'sha256': '4d65c923c95e5ccb3554c5f9ce4bea8ed2a2f423f51eeb33ea7d3cd94871fcc5'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodyJourneyTest.kt': {'mode': '100644',
                                                                                            'sha256': '18356b2ecf9349202393f710f32718893715a61e2772060eecd835dbb6e3f1e3'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/DigitalBodySilhouetteTouchJourneyTest.kt': {'mode': '100644',
                                                                                                           'sha256': '19b0b360d9a3f3cb5f6ecfe8e795d31061b0ab7b7bd36ff485a32c6e21760e5d'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/EncryptedBackupIntegrationTest.kt': {'mode': '100644',
                                                                                                    'sha256': 'a64655df3fdab3af15a2c4218354f8676f576c78dac342e64279c2991187c9c8'},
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
                                                                                                        'sha256': 'a67c19335c61128cdb8b2aa8fb4155dbb97ceff4206e08c935fd05e5e4428020'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/GoalNavigationApplicationJourneyTest.kt': {'mode': '100644',
                                                                                                          'sha256': '7d8a1c3fb9afffc88766866d3034479a3652e02aa51d9600ea447625f0c94bc2'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthAutoJourneyTest.kt': {'mode': '100644',
                                                                                           'sha256': '367d6292f1759f7564d2e02be6c77a546e1b5c98687b3787d344c59a450584c5'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthBackupLaunchFailureTest.kt': {'mode': '100644',
                                                                                                   'sha256': '24f53e594ef4fa934b3491ba9d91190d87469cb6e676f54e7175375dd61c587e'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthCatchUp2027JourneyTest.kt': {'mode': '100644',
                                                                                                  'sha256': '57a0b9b3ee729c647ced2286682b633df05ad1595a6fbe0e9c610285cd7edbe2'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthClosedDiagnosticJourneyTest.kt': {'mode': '100644',
                                                                                                       'sha256': '9963e64e76a2b35193fd06a8f7845b9d71462fb763aa0d6bd2069dd4f1c3d6ca'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistory2027JourneyTest.kt': {'mode': '100644',
                                                                                                  'sha256': '29030c5de19acef9607d2a1cd85b85d1abe16d28f805e2b26dc51af2c91478f6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistoryCatchUpJourneyTest.kt': {'mode': '100644',
                                                                                                     'sha256': '47e236837f845d15d0110346b8a32b6e7988f4cc9a553a2feb287316ef019281'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistoryPlatform2027Test.kt': {'mode': '100644',
                                                                                                   'sha256': 'ae18b8e8ea99c0ce7dcd17845c2c9b798bb0d2b14b27a12ff1a7945f4c50d0a8'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthHistorySelectionRefreshJourneyTest.kt': {'mode': '100644',
                                                                                                              'sha256': 'fba6cd2042ab15c946b74e05d79c20537e273238394d23ef9ea33c12a002caf6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthOpeningFactsTest.kt': {'mode': '100644',
                                                                                            'sha256': '149e00a91e098a0e71c72ac5feaf6a309f0a16a1d31156153ab1aba636a324ea'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthPendingFamilyEligibilityTest.kt': {'mode': '100644',
                                                                                                        'sha256': '6c0e926516f61317e670210e3e44cda8f98e987a7f4bc6827fbd106d9bc1ffb2'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthPlatformStoreTest.kt': {'mode': '100644',
                                                                                             'sha256': 'baf57a0557115777398540e3e99ceeeb5bfacd4e79c71280b2f9a630e5b717c7'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSourceRevisionFailureJourneyTest.kt': {'mode': '100644',
                                                                                                            'sha256': '9ff38f3265406c1eeb8d77740251d90b3202b89d82300b2812d0c451370b024f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSync2027JourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': 'b957377facec04b2afe3c52705c9df818301e8f2cb843c631ac78f6fcbea8ce6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSyncReadablePageTest.kt': {'mode': '100644',
                                                                                                'sha256': '40f5a3d8df825e5736fd3be50f39701943a96b8560eeac2510af1846a54ad24b'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthSyncVisibleFamiliesTest.kt': {'mode': '100644',
                                                                                                   'sha256': '907e9303576519243e22186714c3bc2824f279e5c1a2fe639d538fad36ce6910'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapAttributionContrastTest.kt': {'mode': '100644',
                                                                                                'sha256': 'def385b34b3dc61c6b5e2df1d06a212f91b842adbb598ade713bd7aaca63e6c6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapBackgroundPolicyTest.kt': {'mode': '100644',
                                                                                             'sha256': '2bdc0c5ce844e0fb886240fd45be3d4f99d97eb9062efd2d0edf5b841ecd0bc6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapFundDiagnosticsTest.kt': {'mode': '100644',
                                                                                            'sha256': 'af1b188d122cf69df1b1e7d5c7bb429bb8733706c9d5e726e0228110842fb51f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLayersTest.kt': {'mode': '100644',
                                                                                   'sha256': 'ee3fc649a923408b67c5dedac060e84745d3e5eac5347c71c42830afbb66cb70'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreSearchCameraUpdatesTest.kt': {'mode': '100644',
                                                                                                     'sha256': '41829fed2be3f344f6e9968df1a1ecf736d1f46bc3c66d4f7d2f52febf2378a4'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreTransportTest.kt': {'mode': '100644',
                                                                                           'sha256': 'badcd7982cf3fe9f3a45837e092f8f3f849d4f3621591de00020b9dbcc2f69de'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreVectorContentCacheTest.kt': {'mode': '100644',
                                                                                                    'sha256': 'ee879a4d6972daa3112ce14b5c6b009e98530ec9459468d0ea333f060c0b359c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLibreVectorRendererTest.kt': {'mode': '100644',
                                                                                                'sha256': '76eeb5cb4c074c57c15f9e7903a8c7ec71ca0c0575d8547954956fbcb4148e60'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/MapLoadStatusTest.kt': {'mode': '100644',
                                                                                       'sha256': '7c61231207f92baffcc4c7d6154423dc0249dacd0a90d6cb9fa65f37ceb81af6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/NanoPreparationJourneyTest.kt': {'mode': '100644',
                                                                                                'sha256': 'fd65d2945a27c0987e6c6250dcc4e7f81d2ea521488808e4f5f4430fa2a03f1f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/NavigationRoutesTest.kt': {'mode': '100644',
                                                                                          'sha256': 'eabf7751f449f36a96950fb7527f6247279cbcfe22afb9b7a77f379fc6d30ad8'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/ObservationProgressJourneyTest.kt': {'mode': '100644',
                                                                                                    'sha256': '03cd4e3a1d507f3a90ff6341213423f386d9e759f6a39c750ed0f124763379cd'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OrbMoodComposeTest.kt': {'mode': '100644',
                                                                                        'sha256': 'be977839778eb7d13330f34777df2b5bdc243a78e4049f2c58ac6d47b36f1d1d'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorDepartureRetentionTest.kt': {'mode': '100644',
                                                                                                   'sha256': '4ce67585013b26e8d7b002294959d366af47ac2d1d6a32834c85a85e1cb4467d'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorEditedRouteJourneyTest.kt': {'mode': '100644',
                                                                                                   'sha256': 'cb02b84262926b85bc9aff05443607a0fecd097dfafb4cad4fa994718f0ea025'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorFreeRecordedPageJourneyTest.kt': {'mode': '100644',
                                                                                                        'sha256': '154bb61d42b545ca6a894cddef91be5b1e73c5b035032b82d07b7f8e5201b3a1'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorJournalJourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': 'bff23bda9e4195200fe6eeb970644d955b3fa463c58098dab7d9bd2547a46b81'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorJournalUiTest.kt': {'mode': '100644',
                                                                                          'sha256': '5964c8bddc2ab993469bbb0c0565cf98226f2ee064a4ed63657f95d19664f070'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorLocationUiTest.kt': {'mode': '100644',
                                                                                           'sha256': 'b6a17778f0c3a9c1df3a556e61f764a277322cd75489f8e342d4b180db74f676'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorMap2027JourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': 'bba1dc1670e1dccd64bb20426ce4ad9c53feb6105aeeb7758b03221e3b77540f'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorMapLocationTest.kt': {'mode': '100644',
                                                                                            'sha256': '1921ac8e2d0f4cbf8c645a928f5a2dfb754ea1f9d81327084791f5063b341d96'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorPlannerTestEntry.kt': {'mode': '100644',
                                                                                             'sha256': '143f25a03e172ada57acdf6d88dfcf5bdea50b47bc9d0655ee4c81e7c59ff470'},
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
           'app-ui/src/test/kotlin/com/programmesport/adaptive/RouteItineraryJourneyTest.kt': {'mode': '100644',
                                                                                               'sha256': '49496b0b8be0d5ff3876acfa9bf1dc8e1e5e78e32e906f043a701e8eead2f4a9'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/RoutePlaceChainJourneyTest.kt': {'mode': '100644',
                                                                                                'sha256': 'f76b402443b12b2db43a5e3c50edcea87dff3af4f76914e76a9a22b15375e72c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/RouteServiceTest.kt': {'mode': '100644',
                                                                                      'sha256': 'c35f9319dc271ce4cf799deba33f3b85756ef537a2a0a58407065dec0014b3b3'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/RouteWaypointsDragTest.kt': {'mode': '100644',
                                                                                            'sha256': '7e120ddc1964cbd757d12838b5cbcd861e2ff346e37178fc673cf59ebc10bbdc'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/SessionScore2027JourneyTest.kt': {'mode': '100644',
                                                                                                 'sha256': 'a8f0d8146d69277394d05e9d1da5acd05aebdfc0029d020492fbb41bfe79a437'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/SettingsPreferenceSnapshotContinuityTest.kt': {'mode': '100644',
                                                                                                              'sha256': '69c0a2e9b1df1a3560e6c87ae4cd79a9da818dcaa3f9f538ee6f68ad2cbf425a'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/StartupNavigationJourneyTest.kt': {'mode': '100644',
                                                                                                  'sha256': '5305ec85f96183489b2fdd1287e179d0ffad736d11f18beb1c71f949a0e26aee'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/StudioCaptureTest.kt': {'mode': '100644',
                                                                                       'sha256': '53c6b266c6ca4b9a8cd52c2032002f0c4b119984af5f77b400827b38e7d22cd6'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/TraceDeletionReceptionJourneyTest.kt': {'mode': '100644',
                                                                                                       'sha256': 'd82210cbad8510c9bd423bef43a9e63dbbe2960f849f801b5a845446c3a1ddc5'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/UnifiedBackupAuthenticationOwnershipTest.kt': {'mode': '100644',
                                                                                                              'sha256': 'a963ae63e04b822af8bae771daa2877666d9123ec8a2394594cf3f32d48ab729'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/UnifiedBackupEntryJourneyTest.kt': {'mode': '100644',
                                                                                                   'sha256': '0f1f7e89fc305a41ebc46bb8e80b9c8b2e85367d05b053db443f7f5745c694c4'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/UnifiedBackupLifecycleJourneyTest.kt': {'mode': '100644',
                                                                                                       'sha256': 'cfb68159e35bfa74fab10b9f29e189a4de69732af0a53b217f9413f8c310f80b'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/UsabilityControlSheetTest.kt': {'mode': '100644',
                                                                                               'sha256': '74e9b4b95c61a3a83cdc616c3a6a652b484299b5fcd3a3eaf40d7b7f11ee0bcf'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/UsabilityControlUiTest.kt': {'mode': '100644',
                                                                                            'sha256': '098f95765b1e1f7d1d20a859fb22221fb538b84dc25ee56fe27ad43d5300a3e4'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioAdvancedJourneyTest.kt': {'mode': '100644',
                                                                                                      'sha256': 'f0d16c83d1475c6cd9719407a9674811702700b5b868222aaa50569e9db3350c'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioJourneyTest.kt': {'mode': '100644',
                                                                                              'sha256': 'f999f331c27b5e25162c352217b31c3b4a83fdb1eafbbe2f14cce437f9dbf9bb'},
           'app-ui/src/test/kotlin/com/programmesport/adaptive/WorkoutStudioSportJourneysTest.kt': {'mode': '100644',
                                                                                                    'sha256': '82ac7c0dc3f4ff343ab25ed45e967d16db46484d7da3508d0b9e3e229a5fb7de'},
           'app-ui/src/test/kotlin/org/maplibre/android/maps/SdkCameraHarness.kt': {'mode': '100644',
                                                                                    'sha256': 'e4bb4665e0288a2aac30e763cf36d2622d2e7bdf9ab7db76c916f101a29e3fde'},
           'app-ui/src/withoutSamsung/kotlin/com/programmesport/adaptive/SamsungHealthEntry.kt': {'mode': '100644',
                                                                                                  'sha256': '2824a0ea82609b52f32eccc47a843cd53aea33a8d2c8ca06092ffaf3e7744a52'},
           'app-ui/src/withoutSamsung/kotlin/com/programmesport/adaptive/SamsungManualChoice.kt': {'mode': '100644',
                                                                                                   'sha256': 'd0b62915df1363b165c400a0fc626f129dd41e8fd59bb35ca2256663f4c92695'},
           'connectors/build.gradle.kts': {'mode': '100644',
                                           'sha256': '88b83f1223166579e42da6c9c346993afb7183a292ecc93cc8f63e2ab37a0071'},
           'connectors/src/main/kotlin/com/programmesport/HealthAutoReader.kt': {'mode': '100644',
                                                                                 'sha256': '2c41d60abbec83ff382f682593c2f89a7b637de07428c9566b8d8c9ba78d3e56'},
           'connectors/src/main/kotlin/com/programmesport/RouteController.kt': {'mode': '100644',
                                                                                'sha256': '2c6e1dcc562d1c64a7793b3622bce9906244fae9e8ac4402b45e66c67584bef6'},
           'connectors/src/main/kotlin/com/programmesport/RouteService.kt': {'mode': '100644',
                                                                             'sha256': 'e365a6f7f1e3f1b30c6262ce4f94c895c2dd3c3638a3f9da7172d271d09d40ff'},
           'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectArchiveMapping.kt': {'mode': '100644',
                                                                                                          'sha256': 'd9101a5dc3ec10ee2a5fe48ede6b86d345f4672cbb1b3366f8631074034cc797'},
           'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectArchiveReader.kt': {'mode': '100644',
                                                                                                         'sha256': 'd3e55c8aa0c19aa57c622b7989efb80242a9c9bf8bafbf061276790b58135084'},
           'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectArchiveTransport.kt': {'mode': '100644',
                                                                                                            'sha256': '0a537462b4618521596d1e88c39072a2be3515a65480fc51b8dda7e6388feaae'},
           'connectors/src/main/kotlin/com/programmesport/healtharchive/HealthConnectDailyAggregateReader.kt': {'mode': '100644',
                                                                                                                'sha256': 'cdd830e672b96c944261d32f698b46cf7266e40fe840177a3eda6ba234b3dde2'},
           'connectors/src/test/kotlin/com/programmesport/HealthAutoReaderTest.kt': {'mode': '100644',
                                                                                     'sha256': 'c54b46bd7dab95f3250b6c2a92daa93c53a520108e8c9f62df4896baa6df77fc'},
           'connectors/src/test/kotlin/com/programmesport/PhotonFallbackTest.kt': {'mode': '100644',
                                                                                   'sha256': '8f88d793b4241c75862b156752266b8fb542336c68ed275f26f51bc3d1d1b960'},
           'content/src/main/resources/assistant-chat-fr.txt': {'mode': '100644',
                                                                'sha256': '865134c50e9573daf3222e9ad7cc2133f2dc9127262a9bf4555e56ab1d49d8b2'},
           'data-local/src/main/kotlin/com/programmesport/EncryptedOutingPersistence.kt': {'mode': '100644',
                                                                                           'sha256': 'cc361cf25d785f4eba546a1998387e1a30261780f8d3df51aa426d7becf68540'},
           'data-local/src/main/kotlin/com/programmesport/JournalRestoreBackups.kt': {'mode': '100644',
                                                                                      'sha256': '34052e79c6dba70e2583852d3304897fef7eaef680c89bae4bdb427aa0354fc5'},
           'data-local/src/main/kotlin/com/programmesport/LocalStore.kt': {'mode': '100644',
                                                                           'sha256': '5422c7acb375e90f239c36a792928f4957c8de32738d561c20501480b5d9e6d8'},
           'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDashboardProjection.kt': {'mode': '100644',
                                                                                                        'sha256': '106b095325da3128c65f3ed87388b99f2128ef3963241d30dab506e6e2474609'},
           'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDashboardProjectionStore.kt': {'mode': '100644',
                                                                                                             'sha256': 'a38b68169db046af9403f44e9a8ed6d2cbe1b51c05bb0ce7bf2a95fb831c00c7'},
           'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt': {'mode': '100644',
                                                                                              'sha256': 'add9796876f41538aa48387b94a1697bb1b7453e76c51d027801564238c17314'},
           'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthPortableStore.kt': {'mode': '100644',
                                                                                                  'sha256': 'c8f82e50405a37ebc48d631bf29fb3faa22473f5aa51dbc1a51787db7dd3c61c'},
           'docs/RECETTE-PROPRIETAIRE-V1.md': {'mode': '100644',
                                               'sha256': 'c81ef9fb1e84aaf7066519cc50dba3c73c1449ee169e5b0309e520684d5ee9ad'},
           'docs/REVUE-CLAUDE-NUIT-20261108.md': {'mode': '100644',
                                                  'sha256': '870da0a19acde194476632427204014cee938ec20827f043ce9b146dd725526a'},
           'docs/REVUE-CLAUDE-VISITE-FINALE-CI110.md': {'mode': '100644',
                                                        'sha256': '5281a1f7b8d1c67489538234cbfd3110779a8705c6a1d5d54c33d3bd6f6f88cc'},
           'docs/carte/DECISION-CLAUDE-D60-ITINERAIRE-SIMPLE.md': {'mode': '100644',
                                                                   'sha256': 'c329a447906b2f77476d21be7b430262d0922618dd3f8efab64b58cfeed60854'},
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
           'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthConnectDailyTotal.kt': {'mode': '100644',
                                                                                                        'sha256': 'd2b6c1a84bba6b0a90f3086803f0585e2e16cd1d6c2d35650096c384a00e4464'},
           'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthImportDiagnostics.kt': {'mode': '100644',
                                                                                                        'sha256': '64f41d668166ee3a429367f090eda815f48719a6faa14354c0e3218b55008528'},
           'domain-model/src/main/kotlin/com/programmesport/healtharchive/presentation/SamsungPresentation.kt': {'mode': '100644',
                                                                                                                 'sha256': '41e20651ba22ab90254ecc600a51b36335cd9a1349b7a6e601aa18c1953ee559'},
           'domain-model/src/test/kotlin/com/programmesport/healtharchive/HealthImportFaultMetadataTest.kt': {'mode': '100644',
                                                                                                              'sha256': 'ab699d4bb95ce9cb497e06fc7ce70cf88d5cd5c619c45ee9ba063084d8fbcecf'},
           'engine-core/src/main/kotlin/com/programmesport/AdaptiveRoadmapEngine.kt': {'mode': '100644',
                                                                                       'sha256': 'deed14395364d6b7976437e7891188d62f7599f1726dc30f5e45567dcbec9db3'},
           'engine-core/src/main/kotlin/com/programmesport/AppDestinations.kt': {'mode': '100644',
                                                                                 'sha256': '02ff1f59b0271b57f310691b735bd534c5aaab666d1d6cfea66d38285c6314f5'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantBrevity.kt': {'mode': '100644',
                                                                                  'sha256': 'ca369b854a32a5b945ae7c4a28e0bcbd1d980f3e8722fbf80e6dd752f1cab0e0'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantConversationPrompt.kt': {'mode': '100644',
                                                                                             'sha256': '61014bda4df35ae4f2a6d9d554d85c650b4d97a43793a852c5641adf4a9e6975'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantHealth.kt': {'mode': '100644',
                                                                                 'sha256': '6f16315b3d1eae9d183176b0c775be9afbddf3fecfb1e75b126445a3ebb89926'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantIntake.kt': {'mode': '100644',
                                                                                 'sha256': '7afe1e0de0a39d2c2cffc47351fc1bce5042f0d4788d07571310a6c7c02be17e'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantModelPrivacy.kt': {'mode': '100644',
                                                                                       'sha256': '7e22a9eefee90c128f571c0e36c39a73da895e303c37a6687c901dea2758b9c4'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantOnDemand.kt': {'mode': '100644',
                                                                                   'sha256': '9ea700ceed1a323f4ce524141f83eae7b53df47c1be23ac9ca483f133aa01483'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantRouting.kt': {'mode': '100644',
                                                                                  'sha256': '3646eb2bbf5e3802c9421cbb145174f026c060404e369c7ec2e5e984c947260f'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantSignals.kt': {'mode': '100644',
                                                                                  'sha256': '2bf86d987564aa31178a18d99da7afa83e2bdec9e5c38697a97ac5a8ccaa3b71'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantTurnPlanner.kt': {'mode': '100644',
                                                                                      'sha256': '465f1336b39af978cea3a1d99ebbaf5af7c98427ed41801d52e55de4367156bb'},
           'engine-core/src/main/kotlin/com/programmesport/AssistantTurnRunner.kt': {'mode': '100644',
                                                                                     'sha256': '251a126a05ba3e731c25f51dd478e10169a1763991da5178af45da9223ab13db'},
           'engine-core/src/main/kotlin/com/programmesport/BackupBundle.kt': {'mode': '100644',
                                                                              'sha256': '0bcda769c5fe26d4048663c9c3a2aced063916a49e4f3bf30cd9ecc2194e12b0'},
           'engine-core/src/main/kotlin/com/programmesport/ConnectorRegistry.kt': {'mode': '100644',
                                                                                   'sha256': '013482d8566583504a5e2d8cb3a922b9bf224ce9cd5127e182d17d763abc6d31'},
           'engine-core/src/main/kotlin/com/programmesport/DayWeather.kt': {'mode': '100644',
                                                                            'sha256': '446c87189d4e9e44a8806baf6298ce2a097d927cdb36b065822cdb399eac61ce'},
           'engine-core/src/main/kotlin/com/programmesport/FactNarrator.kt': {'mode': '100644',
                                                                              'sha256': '1469eb11050f1f4d9f60d6d73913ce7d0f833f2adf3dcc3551e30612c9f8bebc'},
           'engine-core/src/main/kotlin/com/programmesport/GoalProgress.kt': {'mode': '100644',
                                                                              'sha256': 'e9c09fdd3183446273b61b5cd01bd8003bff0f6797d16afa80bf37b7aeb9f372'},
           'engine-core/src/main/kotlin/com/programmesport/RouteGeography.kt': {'mode': '100644',
                                                                                'sha256': '38d000fae46ec82689348b15cb9d7cb45833268079409ff839b5796f8c55cd46'},
           'engine-core/src/main/kotlin/com/programmesport/RouteItinerary.kt': {'mode': '100644',
                                                                                'sha256': '2756c343caba21396cb292d4e5d9af1bcd07be94695db740f0d16eb306536799'},
           'engine-core/src/main/kotlin/com/programmesport/RouteMath.kt': {'mode': '100644',
                                                                           'sha256': '6e00e635b60ad7cac10b7ec273526cfcc23dfde4558f34121838b8c73bc3114a'},
           'engine-core/src/main/kotlin/com/programmesport/RunningPrograms.kt': {'mode': '100644',
                                                                                 'sha256': '8e1961774c8b9e826b7561847b73867e47e7cded15aef71aa712ee53b73770ea'},
           'engine-core/src/main/kotlin/com/programmesport/SelfCompute.kt': {'mode': '100644',
                                                                             'sha256': '4a51c1b98974642b32d562c0ebd1024d2430d5d9f7c86ac4df7535d8f927de95'},
           'engine-core/src/main/kotlin/com/programmesport/SessionTitlePresentation.kt': {'mode': '100644',
                                                                                          'sha256': '7deb229f885aec645f39057edf292e27e96d9a7865c46aae28c586f72f8649ea'},
           'engine-core/src/main/kotlin/com/programmesport/chemin/AmbitionGuard.kt': {'mode': '100644',
                                                                                      'sha256': '3137eb6745058007ca93ac475c720a961cdce1b79bee9406d1b51215eb7da045'},
           'engine-core/src/main/kotlin/com/programmesport/chemin/AmbitionUnderstanding.kt': {'mode': '100644',
                                                                                              'sha256': '5083cc69d1aa227ea225a7891c6016c713bc101efdef5625adec89ba0727a963'},
           'engine-core/src/main/kotlin/com/programmesport/chemin/c4/CheminProjector.kt': {'mode': '100644',
                                                                                           'sha256': 'd66c0a5d3aa1b43b42e9e5d6ccfeff1731fb7891714ea787f8522794f7f7f96f'},
           'engine-core/src/main/kotlin/com/programmesport/chemin/c4/CheminVoice.kt': {'mode': '100644',
                                                                                       'sha256': '3035792bf63adda1a94067618c4efeb984b4a421578491d18a82ecd1199329aa'},
           'engine-core/src/main/kotlin/com/programmesport/chemin/c4/methods/PathMethods.kt': {'mode': '100644',
                                                                                               'sha256': 'b89de54dfa14f3703b12522f798c4e05214cd3047e02a398e9d16fbf8a3f8b19'},
           'engine-core/src/main/kotlin/com/programmesport/chemin/c5/V11GeneralMethods.kt': {'mode': '100644',
                                                                                             'sha256': '519cb4fef6878d75e4cef94d8c31c858502355ef1f2cb2b93f26029acee251b8'},
           'engine-core/src/main/kotlin/com/programmesport/chemin/c6/AmbitionAdoption.kt': {'mode': '100644',
                                                                                            'sha256': 'f296aecb5e69bf22e11bb22e58bcb38eeba60dad0cd6464b4be9fef82a9e70a1'},
           'engine-core/src/main/kotlin/com/programmesport/chemin/c6/AmbitionProtocols.kt': {'mode': '100644',
                                                                                             'sha256': 'f30f2ae394ee5f1a76f2455e367b21d7357a4188a28327d7a026d9e9ffc4d8d6'},
           'engine-core/src/main/kotlin/com/programmesport/experience/search/GlobalSearch.kt': {'mode': '100644',
                                                                                                'sha256': 'e2357c5ad01bcbeeddbab4f016d2dd4c4b40322f1c4ba068b56448fb659aeb60'},
           'engine-core/src/main/kotlin/com/programmesport/programme/CatalogMatch.kt': {'mode': '100644',
                                                                                        'sha256': '49206c73f1c47eb88815226c8e9bd4542c744869498c17aaa92cca8a5012b845'},
           'engine-core/src/main/kotlin/com/programmesport/programme/ProgramReferences.kt': {'mode': '100644',
                                                                                             'sha256': 'c769ceb923d17874a0ba27777af9e4a18fe786ce3901b8ea0bbb17a7249c1a92'},
           'engine-core/src/main/kotlin/com/programmesport/programme/ProgramSheet.kt': {'mode': '100644',
                                                                                        'sha256': '2f0c352f763dff0987ed2dfa84b71afd93d974f8c1e3766d39de7c68617e0e6b'},
           'engine-core/src/main/kotlin/com/programmesport/programme/ProgramSheetAi.kt': {'mode': '100644',
                                                                                          'sha256': 'e22519f3f1f8440b9ebebd9124a3cb45c5f86057bc6a25c86f49dc8b66c3c497'},
           'engine-core/src/test/kotlin/com/programmesport/AppDestinationsTest.kt': {'mode': '100644',
                                                                                     'sha256': 'fcb715ca4820f1f27799f22e4cdfd0f958af6f679660b6df230c4cf51a44d391'},
           'engine-core/src/test/kotlin/com/programmesport/AssistantConversationPromptTest.kt': {'mode': '100644',
                                                                                                 'sha256': '0ed85514f4ee4dc59c4eae77fbbce03bc587e9ad5bb120fe8970bc94a06e8ec1'},
           'engine-core/src/test/kotlin/com/programmesport/AssistantModelPrivacyTest.kt': {'mode': '100644',
                                                                                           'sha256': 'a450f41991019915524a4c1d316298bc0d24a0417e264358e91f78b3fe2be377'},
           'engine-core/src/test/kotlin/com/programmesport/AssistantOtherProgramTest.kt': {'mode': '100644',
                                                                                           'sha256': '846b0ee0ad510138499ca1eb129142a63c4f43feff9dfd9b1fe5930facf13419'},
           'engine-core/src/test/kotlin/com/programmesport/AssistantRoutingTest.kt': {'mode': '100644',
                                                                                      'sha256': 'bf4159cac475a7f3237e0ccdc2394ac460219d3a0d46e20f8427fb540a7a10e6'},
           'engine-core/src/test/kotlin/com/programmesport/AssistantTurnPlannerTest.kt': {'mode': '100644',
                                                                                          'sha256': 'a31439af4570a7d2a64fb4de217b8c47be542eee841bd009a80ce3f96503a2c4'},
           'engine-core/src/test/kotlin/com/programmesport/AssistantTurnRunnerTest.kt': {'mode': '100644',
                                                                                         'sha256': '2b091cda7929257f8d962875b8dbec5a21f51b921d51fc11079abb29e2b9dab1'},
           'engine-core/src/test/kotlin/com/programmesport/BackupBundleTest.kt': {'mode': '100644',
                                                                                  'sha256': '53ee3a4083f1fcf02f90bca5ea7765ff2839f6813fc68d5d2699e600aadbc9c3'},
           'engine-core/src/test/kotlin/com/programmesport/DayWeatherTest.kt': {'mode': '100644',
                                                                                'sha256': '2bb91a6e61cd60290c847b0bec4f6b163df2ef115a9500aabeecc37c04c8333d'},
           'engine-core/src/test/kotlin/com/programmesport/HealthAutoScheduleTest.kt': {'mode': '100644',
                                                                                        'sha256': '657dc6eb360a6d7486271a54b8f06c6c726949cc79c2a5a7ef788717e46cb333'},
           'engine-core/src/test/kotlin/com/programmesport/chemin/c5/V11GeneralMethodsTest.kt': {'mode': '100644',
                                                                                                 'sha256': 'd228ca72ac7a5e30e7297f07e6fb95e64d82b0d16fc1cbf12b796ea48f69ffa9'},
           'engine-core/src/test/kotlin/com/programmesport/programme/ProgramReferencesTest.kt': {'mode': '100644',
                                                                                                 'sha256': '50db1918cdff9b8431a2021ab9e7ca63937b94b24b9e961be0d476e55316c2aa'},
           'engine-core/src/test/kotlin/com/programmesport/programme/ProgramSheetAiTest.kt': {'mode': '100644',
                                                                                              'sha256': '9ed0af57776acd26fdfd1b56e3dfb625c45f166637329b7c26ed49f92b2a5107'},
           'engine-core/src/test/kotlin/com/programmesport/programme/ProgramSheetCorpusTest.kt': {'mode': '100644',
                                                                                                  'sha256': '1bbe40e273576cd4fad93eca1369ceb71c8ed002eb67b94d9c33e4af468e29a2'},
           'engine-core/src/test/kotlin/com/programmesport/programme/ProgramSheetTest.kt': {'mode': '100644',
                                                                                            'sha256': '1c3ba2961724d20594afeaf48d2099987726d154842f8300a1480026dc79d16c'},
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
           'experience-2027/src/main/kotlin/com/programmesport/experience/ambition/AmbitionAtelierScene.kt': {'mode': '100644',
                                                                                                              'sha256': '5b0bdcb6a463bb565a649f442552e56a90677eb457f490279cadb43e6fcc7a22'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/ambition/AmbitionDisplayText.kt': {'mode': '100644',
                                                                                                             'sha256': '9d0ec75f543efad9520f28395f36bf900f13a6af4fd76ed2cf60c18bacedc8b9'},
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
                                                                                                      'sha256': 'acd7a8532c1381cd18c5ead214c990c1cc0b1b8a779dc8e3ccec7da5d08df8dd'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthActivity.kt': {'mode': '100644',
                                                                                                      'sha256': '75f985550a63b5dc45dd7c218009829584a4f4bded2973558adbce2f140232df'},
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
                                                                                                     'sha256': '34756a9a1e2281cbe5b45b9492b0d83fc76a3c6252d71f3dd20a7f5cb6982a6f'},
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
                                                                                                  'sha256': 'af194828cf45d1eb65f68ba19b77570e6ff7c6787d839616f0a8fee17788f200'},
           'experience-2027/src/main/kotlin/com/programmesport/experience/programs/BatteryForm.kt': {'mode': '100644',
                                                                                                     'sha256': '41387aec09b4b7f125315799a26c964724ce20d0447b62aa24c01137b4adf8e2'},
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
           'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthHistoryTest.kt': {'mode': '100644',
                                                                                                         'sha256': '0b0f736edd71f961aaa156df4b871b1c95cc410a5f7f281a57e2ac291534c521'},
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
           'gradle/verification-metadata.xml': {'mode': '100644',
                                                'sha256': 'a6943176af0b23bdce32288557ed9be1b389c8bcebcf1e0a91a8fe196f95f65c'},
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
           'tools/bootstrap_gradle_distribution.py': {'mode': '100644',
                                                      'sha256': 'd448ad0883307e0c1622ec300cc710907ea76ee7a09c9676ddca9aed549c31f9'},
           'tools/check_ci_supply_chain.py': {'mode': '100644',
                                              'sha256': 'e1c09aa9727dd2548456d18bc75fe49728050f45fae2d83353e9d6c39069244a'},
           'tools/native-durability/d60_itinerary_ui.py': {'mode': '100644',
                                                           'sha256': '0c76136f4e05bc0f877f3acd7073d725536a8936bcc3813713c580084310e69e'},
           'tools/native-durability/fixtures/SYNTHETIC-HEALTH-v1.pshealth': {'mode': '100644',
                                                                             'sha256': '6209c6f2901b6f9821de0d024847e42f14f2dab0f1073ba4fa4074a316a9e6a7'},
           'tools/native-durability/preview_assistant_ui.py': {'mode': '100644',
                                                               'sha256': 'fc67881e41311163ff8327dab8214210ecfb30c3c60d63210ff8d07542e11d03'},
           'tools/native-durability/preview_backup_compat.py': {'mode': '100644',
                                                                'sha256': 'a48ad6419bec5b6d13fe1855ff3ec09fef9068b0ab916bbda7cd6cb3bce3ac72'},
           'tools/native-durability/preview_outdoor_ui.py': {'mode': '100644',
                                                             'sha256': 'ae56857550b67f78f85bc722dc49babae885a0b1b2b7e77bcd45dcc7fee08271'},
           'tools/native-durability/preview_push_smoke.py': {'mode': '100644',
                                                             'sha256': '50f4fecf818cdf4d71274c327dafa69a5e813fae9a312e12d15374d4d7bd8e6e'},
           'tools/native-durability/preview_upgrade_smoke.py': {'mode': '100644',
                                                                'sha256': '12e023f3d6731346db80ab2e217a0cb67e874255e3ecc42801724adaf4cf6b82'},
           'tools/native-durability/test_d60_itinerary_ui.py': {'mode': '100644',
                                                                'sha256': '079c67f3ce4edf42bc47104d7c67e857dde22db3c4b8bb1d0a13a4e0d7fb25d8'},
           'tools/native-durability/test_preview_assistant_ui.py': {'mode': '100644',
                                                                    'sha256': '91b7dde9c397936bb5661d8ab7fde3df5aa9746f060ddb8d6da052f32720e49e'},
           'tools/native-durability/test_preview_backup_compat.py': {'mode': '100644',
                                                                     'sha256': 'ef399aff7f2326c62cca4a8cc6997c265f29fc883192c0cbf50091223dbc0a8d'},
           'tools/native-durability/test_preview_outdoor_ui.py': {'mode': '100644',
                                                                  'sha256': 'a62ca6de77fc72b9aae3aab6fc20fc2a30a99eee1d00fd4f339deecdadec34eb'},
           'tools/native-durability/test_preview_push_smoke.py': {'mode': '100644',
                                                                  'sha256': '3d75a97a595503b90fc69f01440cba5836925009d223811d441b46c9d1973603'},
           'tools/native-durability/test_preview_upgrade_smoke.py': {'mode': '100644',
                                                                     'sha256': '3d26e98ae773b79ecfa44cef191d6788f95262bb2b369a9ee3b2be39b218df81'},
           'tools/test_bootstrap_gradle_distribution.py': {'mode': '100644',
                                                           'sha256': '2a75cc20dd2cb098ceb43c89056af3dfe87c2a4cac3e67280149529ba1f00f73'},
           'tools/test_ci_supply_chain.py': {'mode': '100644',
                                             'sha256': 'cce03fa5dc197304df1b2fd73973081f13f54595632302df245551277ecd58fc'},
           'tools/test_pedagogy_packaging_reserve.py': {'mode': '100644',
                                                        'sha256': '157a810fa89c759091f80de84d6f79d53cb5875d4e1f9afc7c934da3fce408b9'}},
 'source': '8f64ce18226fcca0c7276f653137e2e541d8975a'}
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
# Claude's received reopening is an exact successor, not a new final V1.0.1 visa.
# The historical D-56 decision must remain its unchanged prefix.
D56_DOCUMENT_SUCCESSOR = {
    "commit": "39ce7bde8dcb772dee8244e9bd5bac8fbd55be6b",
    "sha256": "fd22f647cb84e2eda86876af1991cb47ea96fc0fbcc0279a702a59ca22ba16d1",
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
    require(hashlib.sha256(original).hexdigest() == D56_DOCUMENT["sha256"] and
            D56_SOURCE.encode() in original, "D56_COMMITTED_DECISION_DIFFERS")
    if current != original:
        require(hashlib.sha256(current).hexdigest() == D56_DOCUMENT_SUCCESSOR["sha256"],
                "D56_COMMITTED_DECISION_DIFFERS")
        successor = subprocess.check_output(["git", "-C", str(root), "show",
                                             D56_DOCUMENT_SUCCESSOR["commit"] + ":" + D56_DOCUMENT["path"]])
        require(current == successor and successor.startswith(original), "D56_COMMITTED_DECISION_DIFFERS")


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
