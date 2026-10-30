"""Read-only C0 inventory and coverage. No application import, dispatch, dose or journal access."""
from __future__ import annotations
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from collections import Counter
from jsonschema import Draft202012Validator

ROOT = Path(__file__).resolve().parents[2]
PROPOSAL = Path('proposals/le-chemin/c0-v1')
REPORT_DIR = Path('docs/le-chemin/c0')
ALLOWED = ('proposals/le-chemin/c0-v1/', 'tools/le_chemin_c0/', 'docs/le-chemin/c0/')
METHOD_ROLES = {'GENERATOR', 'SPECIALIZED_GENERATOR', 'PEDAGOGICAL_GENERATOR'}
EXPECTED = {'qualities': 10, 'exercises': 203, 'tests': 15, 'sports': 9}
UNITS = {'s','m','m_per_s','W','J','bpm','kg','kgf','N','kg_per_kg','rep','count','deg','degC','percent','ordinal'}
ANDROID_BASELINE = 'd573d71a645661e553c64b207223de9f4dc141ce'
INTEGRATION_CONTEXT = REPORT_DIR / 'INTEGRATION-CONTEXT.json'
INTEGRATION_BASELINE = '9592afcb5ed125e94dd8a72c5a078764586968d3'
C0_SOURCE = '4b9a99442e4a4a98406ca097a882d9b85ac0419f'
C1_CONTEXT = REPORT_DIR / 'C1-M6-RECEPTION-CONTEXT.json'
C1_BASELINE = '113079b5ad381051a399ffa9f5827168daf31aef'
C1_SOURCE = '02a564a877c1bf650bccaf195a3b42562f21d14b'
C5_CONTEXT = REPORT_DIR / 'C5-RECEPTION-CONTEXT.json'
C5_BASELINE = '70d70d494f3f51ae64fab1155ff69f67597ba556'
C5_SOURCE = '64fc1b4bdee965bd9f3afdf8c0ff5397bc3f15e3'
FUNCTIONAL_CONTEXT = REPORT_DIR / 'FUNCTIONAL-CONVERGENCE-CONTEXT.json'
FUNCTIONAL_BASELINE = '95cfb4d37dc90b779d91297971fcefbfca2d8d2e'
FUNCTIONAL_EVIDENCE = 'docs/evidence/functional-convergence-20261029/'
FUNCTIONAL_FILES = {
    'tools/le_chemin_c0/test_functional_reception.py',
    'data-local/src/main/kotlin/com/programmesport/LocalStore.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantScreen.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/FunctionalConvergenceRepositoryTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/FunctionalConvergencePrivacyTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthContentionConvergenceTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthDenseConvergenceBenchmarkTest.kt',
    'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFunctionalConvergenceTest.kt',
    '.github/workflows/codex-convergence-candidate.yml',
    'tools/native-durability/accelerated.py', 'tools/native-durability/ui_platform.py',
    'tools/native-durability/shared/FunctionalConvergenceFixture.kt',
}
C5_PREFIXES = ('docs/chemin/c5/', 'tools/assistant-bench/corpus/chemin-c5-preuves/',
               'docs/evidence/chemin-c5-20261028/', 'docs/evidence/chemin-c5-preuves-20261029/',
               'docs/evidence/c5-reception-20261029/')
BACKUP_SOURCE = 'b84738e372ca1f64a667f64a17612f98c031dd11'
RECEPTION_DOCS = 'docs/evidence/convergence-c0-backup-20261029/'
PROTOCOL_UNITS = {'secondes':'s', 'répétitions':'rep', 'mètres':'m', 'navettes':'count'}
REQUIRED_OWNERS = {'Engine','Coach','RunningPrograms','RunSessionsOnDemand','GripPrograms',
    'HyroxPrograms','HyroxChain','BrickPrograms','LongDistanceCalibration','SessionOnDemand',
    'SwimSchool','CombatTraining','MultisportContract','WorkoutStudio','PrescriptionPlanning',
    'SportPlanner','AdaptiveRoadmapEngine','RaceFeasibility','TrajectorySimulator',
    'BenchmarkPlanning','AssessmentBatteryEngine','FirstAssessment','AquaticLearning'}

class InvalidProposal(ValueError):
    pass

def require(condition, message):
    if not condition:
        raise InvalidProposal(message)

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def git(root, *args):
    env = dict(os.environ)
    for key in ('GIT_DIR', 'GIT_WORK_TREE', 'GIT_INDEX_FILE'):
        env.pop(key, None)
    env['GIT_OPTIONAL_LOCKS'] = '0'
    return subprocess.check_output(['git', '-C', str(root), *args], env=env, text=True).strip()

def unique(rows, key, label):
    ids = [r[key] for r in rows]
    require(len(ids) == len(set(ids)), f'{label}: duplicate identifier')
    return {r[key]: r for r in rows}

def load(root=ROOT):
    read = lambda name: json.loads((root / PROPOSAL / name).read_text())
    baseline = read('baseline-android.json')
    require(baseline['source_sha'] == ANDROID_BASELINE, 'The qualified Android baseline cannot be replaced by C0')
    require(baseline['pack_path'] == 'content/src/main/resources/base-fr.json', 'Unexpected pack path')
    require(baseline['knowledge_path'] == 'content/src/main/resources/knowledge-fr.json', 'Unexpected knowledge path')
    pack = json.loads((root / baseline['pack_path']).read_text())
    return {'baseline': baseline, 'pack': pack, 'ontology': read('ontology.proposal.json'),
            'bindings': read('bindings.proposal.json'), 'registry': read('solver-registry.proposal.json'),
            'schema': read('proposal.schema.json'), 'scopes': read('scopes.proposal.json'), 'audit': read('qualification-audit.proposal.json'), 'c1': read('c1-scope-mapping.proposal.json'), 'aliases':read('scope-aliases.proposal.json'), 'c1_source':read('c1-scope-candidates.source.json')}

def unchanged_runtime(root, baseline):
    """All changes must stay in three non-runtime C0 directories, including untracked files."""
    git(root, 'cat-file', '-e', baseline + '^{commit}')
    changed = git(root, 'diff', '--no-ext-diff', '--name-only', baseline).splitlines()
    untracked = git(root, 'ls-files', '--others', '--exclude-standard').splitlines()
    unexpected = sorted(n for n in set(changed + untracked) if not n.startswith(ALLOWED))
    require(not unexpected, 'Protected Android/runtime or existing file changed: ' + ', '.join(unexpected))
    return {'baseline_sha': baseline, 'protected_changes': unexpected,
            'policy': 'Only proposals/le-chemin/c0-v1, tools/le_chemin_c0 and docs/le-chemin/c0 may differ.'}

def integration_runtime(root, context):
    """C0 is neutral against the actual receiving base; the backup delta is pinned separately."""
    baseline, overlay = context['receiving_baseline_sha'], context['backup_source_sha']
    require(git(root, 'merge-base', baseline, overlay) == baseline, 'Backup source is not based on receiving HEAD')
    expected = context['backup_files_sha256']
    require(set(expected) == set(git(root, 'diff', '--name-only', baseline, overlay).splitlines()),
            'Backup allowlist differs from the reviewed source delta')
    for path, fingerprint in expected.items():
        source = subprocess.check_output(['git', '-C', str(root), 'show', overlay + ':' + path])
        require(hashlib.sha256(source).hexdigest() == fingerprint, 'Backup source fingerprint mismatch: ' + path)
        require((root/path).is_file() and digest(root/path) == fingerprint, 'Received backup fingerprint mismatch: ' + path)
    additional = context.get('additional_test_files_sha256', {})
    require(set(additional) <= {'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthRestoreCleanupTest.kt'},
            'Unreviewed additional test path')
    for path, fingerprint in additional.items():
        require((root/path).is_file() and digest(root/path) == fingerprint, 'Additional test fingerprint mismatch: ' + path)
    tooling = context.get('additional_tool_files_sha256', {})
    require(set(tooling) <= {'tools/secret-test-fixtures.json'}, 'Unreviewed additional tooling path')
    for path, fingerprint in tooling.items():
        require((root/path).is_file() and digest(root/path) == fingerprint, 'Additional tooling fingerprint mismatch: ' + path)
    changed = set(git(root, 'diff', '--name-only', baseline).splitlines())
    changed.update(git(root, 'ls-files', '--others', '--exclude-standard').splitlines())
    unexpected = sorted(p for p in changed if p not in expected and p not in additional and p not in tooling and p != 'HANDOFF.md'
                        and not p.startswith(ALLOWED + (RECEPTION_DOCS,)))
    require(not unexpected, 'Protected Android/runtime or existing file changed: ' + ', '.join(unexpected))
    return {'historical_baseline_sha': ANDROID_BASELINE, 'baseline_sha': baseline,
            'backup_source_sha': overlay, 'backup_files_sha256': expected,
            'additional_test_files_sha256': additional,
            'additional_tool_files_sha256': tooling,
            'protected_changes': unexpected,
            'policy': 'C0 runtime neutral against receiving HEAD; only the exact reviewed backup delta is allowed.'}

HEALTH_CONTEXT = REPORT_DIR / 'HEALTH-PERFORMANCE-C5-CONTEXT.json'
HEALTH_BASELINE = '7e16754f53dbec0553b657b971c4ae4d49272d9e'
C5_PROTOCOL_SOURCE = '2bfdcee8a0522ccd9ccb3bf8516f326178372eaa'
HEALTH_FILES = {
    'tools/native-durability/test_platform_case_diagnostics.py',
    'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt',
    'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthFineReadSession.kt',
    'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthReadProfile.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthHistoryHost2027.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricReading.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricPersistentCache.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthDenseConvergenceBenchmarkTest.kt',
    'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFineHistoryFixture.kt',
    'tools/native-durability/shared/HealthReadPlans.kt',
    'tools/native-durability/phase_costs.py', 'tools/native-durability/test_phases.py',
    'tools/native-durability/ui_platform.py',
    'tools/le_chemin_c0/test_functional_reception.py',
    '.github/workflows/codex-convergence-candidate.yml',
    'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativePlatformDurabilityTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthProjectionReliabilityTest.kt',
    'data-local/src/main/kotlin/com/programmesport/healtharchive/ArchiveCodec.kt',
    'data-local/src/test/kotlin/com/programmesport/healtharchive/ArchiveFingerprintEquivalenceTest.kt',
    'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthCorrections.kt',
    'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthEpisodes.kt',
    'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthMetricAggregates.kt',
    'domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthMetricExplorer.kt',
    'domain-model/src/main/kotlin/com/programmesport/healtharchive/presentation/TrustedHealthDisplay.kt',
    'domain-model/src/test/kotlin/com/programmesport/healtharchive/HealthNumericStreamingTest.kt',
    'tools/native-durability/accelerated.py',
    'tools/native-durability/compare_health.py',
    'tools/native-durability/prepare_health_baseline.py',
    'tools/native-durability/test_health_comparison.py',
    'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFunctionalConvergenceTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/HealthPageOrderConvergenceTest.kt',
}

P5_CONTEXT = REPORT_DIR / 'P5-RECEPTION-CONTEXT.json'
P5_BASELINE = '1c5c8d429a2cf3338a528d8d8c6e7c2735119e45'
P5_FILES = {
    'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthSeries.kt',
    'experience-2027/src/test/kotlin/com/programmesport/experience/health/HealthAxesDurationTest.kt',
    'experience-2027/src/main/kotlin/com/programmesport/experience/health/HealthDaily.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthSummaryReading.kt',
    'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataFiles.kt',
    '.github/workflows/codex-convergence-candidate.yml',
    'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFunctionalConvergenceTest.kt',
    'tools/native-durability/accelerated.py',
    'tools/native-durability/p5_host_receipt.py',
    'tools/native-durability/test_p5_plan.py',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/TimelineHealthBand.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/Timeline2027.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/SportPlanningBinding.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricReading.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricPersistentCache.kt',
    'data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt',
    'experience-2027/src/main/kotlin/com/programmesport/experience/timeline/LifeTimeline.kt',
    'experience-2027/src/test/kotlin/com/programmesport/experience/timeline/LifeTimelineTest.kt',
    'engine-core/src/test/kotlin/com/programmesport/SportPlannerP5CommitmentsTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/TimelineP5ContinuityTest.kt',
    'tools/le_chemin_c0/report.py', 'tools/le_chemin_c0/test_p5_reception.py',
}


P6_CONTEXT = REPORT_DIR / 'P6-RECEPTION-CONTEXT.json'
P6_BASELINE = '9ae7b0b984a6a0432fc5ff32d46d32361fac8cb7'
P6_FILES = {
    'app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/ConvergenceBindings.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/SimulationHypotheses.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/TrajectorySimulationController.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/TrajectorySimulationPanel.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/SportPlanningScreen.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/Timeline2027.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/Surfaces2027.kt',
    'app-ui/src/main/kotlin/com/programmesport/adaptive/WeeklyBudget2027.kt',
    'engine-core/src/main/kotlin/com/programmesport/TrajectoryAdoption.kt',
    'engine-core/src/main/kotlin/com/programmesport/TrajectorySimulation.kt',
    'engine-core/src/main/kotlin/com/programmesport/TrajectorySimulator.kt',
    'experience-2027/src/main/kotlin/com/programmesport/experience/timeline/LifeTimeline.kt',
    'experience-2027/src/main/kotlin/com/programmesport/experience/timeline/FutureComparison.kt',
    'experience-2027/src/main/kotlin/com/programmesport/experience/timeline/SimulationFutureAdapter.kt',
    'engine-core/src/test/kotlin/com/programmesport/TrajectoryAdoptionMoveFreshnessTest.kt',
    'engine-core/src/test/kotlin/com/programmesport/TrajectoryP6PerformanceTest.kt',
    'experience-2027/src/test/kotlin/com/programmesport/experience/timeline/P6ComparisonContinuityTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/SimulationP6JourneyTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/P6FunctionalJourneyTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/TrajectorySimulationControllerTest.kt',
    'app-ui/src/test/kotlin/com/programmesport/adaptive/P6SurfaceCaptureTest.kt',
    'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeFunctionalConvergenceTest.kt',
    '.github/workflows/codex-convergence-candidate.yml',
    'tools/native-durability/accelerated.py', 'tools/native-durability/ui_platform.py',
    'tools/native-durability/p6_host_receipt.py', 'tools/native-durability/test_p6_plan.py',
    'tools/le_chemin_c0/report.py',
    'tools/le_chemin_c0/test_p6_reception.py',
}

def p6_review(root):
    if not (root/P6_CONTEXT).is_file():return {},None
    context=json.loads((root/P6_CONTEXT).read_text())
    require(context['baseline_sha']==P6_BASELINE,'Unreviewed P6 baseline')
    require(git(root,'merge-base',P6_BASELINE,'HEAD')==P6_BASELINE,'P6 baseline not preserved')
    require(context['runtime_enabled'] is False and context['dispatch_enabled'] is False and context['C2']=='CLOSED','P6 cannot activate Le Chemin')
    for old in (P5_CONTEXT,HEALTH_CONTEXT,FUNCTIONAL_CONTEXT,C5_CONTEXT,C1_CONTEXT,INTEGRATION_CONTEXT):
        require((root/old).read_bytes()==subprocess.check_output(['git','-C',str(root),'show',P6_BASELINE+':'+str(old)]),'Historical receipt changed during P6: '+str(old))
    reviewed=context['reviewed_files_sha256']
    require(set(reviewed)==P6_FILES,'Unreviewed P6 file inventory')
    for path,sha in reviewed.items():require((root/path).is_file() and digest(root/path)==sha,'P6 fingerprint mismatch: '+path)
    return reviewed,context

def before_p6_digest(root,path,p6):
    return hashlib.sha256(subprocess.check_output(['git','-C',str(root),'show',P6_BASELINE+':'+path])).hexdigest() if path in p6 else digest(root/path)

def p5_review(root,p6=None):
    if p6 is None:p6,_=p6_review(root)
    if not (root/P5_CONTEXT).is_file():return {},None
    context=json.loads((root/P5_CONTEXT).read_text())
    require(context['baseline_sha']==P5_BASELINE,'Unreviewed P5 baseline')
    require(git(root,'merge-base',P5_BASELINE,'HEAD')==P5_BASELINE,'P5 baseline not preserved')
    require(context['runtime_enabled'] is False and context['dispatch_enabled'] is False and context['C2']=='CLOSED','P5 cannot activate Le Chemin')
    require((root/HEALTH_CONTEXT).read_bytes()==subprocess.check_output(['git','-C',str(root),'show',P5_BASELINE+':'+str(HEALTH_CONTEXT)]),'Historical health receipt changed')
    reviewed=context['reviewed_files_sha256']
    require(set(reviewed)==P5_FILES,'Unreviewed P5 file inventory')
    for path,sha in reviewed.items():require((root/path).is_file() and before_p6_digest(root,path,p6)==sha,'P5 fingerprint mismatch: '+path)
    return reviewed,context

def health_runtime_protection(root, historical):
    context=json.loads((root/HEALTH_CONTEXT).read_text())
    require(context['receiving_baseline_sha']==HEALTH_BASELINE and historical==ANDROID_BASELINE,
            'Unreviewed health receiving baseline')
    require(context['runtime_enabled'] is False and context['dispatch_enabled'] is False and context['C2']=='CLOSED',
            'Health performance cannot activate Le Chemin')
    require(git(root,'merge-base',HEALTH_BASELINE,'HEAD')==HEALTH_BASELINE,'Health receiving baseline not preserved')
    for old in (INTEGRATION_CONTEXT,C1_CONTEXT,C5_CONTEXT,FUNCTIONAL_CONTEXT):
        require((root/old).read_bytes()==subprocess.check_output(['git','-C',str(root),'show',HEALTH_BASELINE+':'+str(old)]),
                'Historical receipt changed: '+str(old))
    reviewed=context['reviewed_files_sha256']
    require(set(reviewed)==HEALTH_FILES,'Unreviewed health file inventory')
    p6,p6_context=p6_review(root)
    p5,p5_context=p5_review(root,p6)
    for p,h in reviewed.items():
        actual=hashlib.sha256(subprocess.check_output(['git','-C',str(root),'show',P5_BASELINE+':'+p])).hexdigest() if p in p5 else before_p6_digest(root,p,p6)
        require((root/p).is_file() and actual==h,'Health fingerprint mismatch: '+p)
    prior=json.loads((root/FUNCTIONAL_CONTEXT).read_text())
    for p,h in prior['reviewed_files_sha256'].items():
        if p not in reviewed:require(before_p6_digest(root,p,p6)==h,'Functional fingerprint mismatch: '+p)
        else:require(hashlib.sha256(subprocess.check_output(['git','-C',str(root),'show',HEALTH_BASELINE+':'+p])).hexdigest()==h,'Prior functional source changed')
    received=context['c5_protocol_files_sha256']
    require(context['c5_protocol_source_sha']==C5_PROTOCOL_SOURCE and context['c5_status']=='CANDIDATE_NON_QUALIFIEE','Unreviewed C5 protocol source/status')
    expected=set(git(root,'diff','--name-only',C5_SOURCE,C5_PROTOCOL_SOURCE).splitlines())
    require(set(received)==expected and len(expected)==58,'Unexpected C5 protocol inventory')
    for p,h in received.items():
        source=subprocess.check_output(['git','-C',str(root),'show',C5_PROTOCOL_SOURCE+':'+p])
        require((root/p).read_bytes()==source and digest(root/p)==h,'C5 protocol fingerprint mismatch: '+p)
    allowed=set(reviewed)|set(received)|set(p5)|set(p6)|({str(P6_CONTEXT)} if p6 else set())|({str(P5_CONTEXT)} if p5 else set())|{str(HEALTH_CONTEXT),'docs/le-chemin/c0/COVERAGE.json','tools/le_chemin_c0/report.py','HANDOFF.md'}
    # Retain the older C5 boundary as an independent check. The historical delta
    # is immutable; new exceptions are only the exact reviewed health/protocol files.
    historical_c5=set(git(root,'diff','--name-only',C5_BASELINE,HEALTH_BASELINE).splitlines())
    current_c5=set(git(root,'diff','--name-only',C5_BASELINE).splitlines())
    extra_c5=current_c5-historical_c5-set(reviewed)-set(received)-set(p5)-set(p6)-({str(P6_CONTEXT)} if p6 else set())-({str(P5_CONTEXT)} if p5 else set())-{
        str(HEALTH_CONTEXT),'docs/le-chemin/c0/COVERAGE.json','docs/le-chemin/c0/COVERAGE.md',
        'tools/le_chemin_c0/report.py','HANDOFF.md'}
    unexpected_c5=sorted(p for p in extra_c5 if not p.startswith(('docs/evidence/health-performance-c5-20261029/','docs/evidence/p5-continuity-20261029/','docs/evidence/p6-functional-20261030/')))
    require(not unexpected_c5,'Protected Android/runtime or existing C0/C1 file changed: '+', '.join(unexpected_c5))
    changed=set(git(root,'diff','--name-only',HEALTH_BASELINE).splitlines())|set(git(root,'ls-files','--others','--exclude-standard').splitlines())
    unexpected=sorted(p for p in changed if p not in allowed and not p.startswith(('docs/evidence/health-performance-c5-20261029/','docs/evidence/p5-continuity-20261029/','docs/evidence/p6-functional-20261030/')))
    require(not unexpected,'Protected Android/runtime or existing file changed: '+', '.join(unexpected))
    return {'baseline_sha':HEALTH_BASELINE,'historical_baseline_sha':historical,'protected_changes':unexpected,
            'health_performance':context,'p5_reception':p5_context,'p6_reception':p6_context,'policy':'Exact reviewed health/P5/P6 deltas and 58 candidate C5 additions only; no C0/C1/C5 activation.'}

def runtime_protection(root, historical):
    if (root/HEALTH_CONTEXT).is_file():return health_runtime_protection(root,historical)
    path = root / INTEGRATION_CONTEXT
    if not path.is_file():
        return unchanged_runtime(root, historical)
    context = json.loads(path.read_text())
    require(context['historical_baseline_sha'] == historical == ANDROID_BASELINE, 'Historical provenance changed')
    require(context['receiving_baseline_sha'] == INTEGRATION_BASELINE and context['c0_source_sha'] == C0_SOURCE
            and context['backup_source_sha'] == BACKUP_SOURCE, 'Unreviewed integration context')
    require(git(root, 'merge-base', historical, INTEGRATION_BASELINE) == historical, 'Historical baseline is not an ancestor')
    originals = git(root, 'ls-tree', '-r', '--name-only', C0_SOURCE, str(PROPOSAL)).splitlines()
    require(set(originals) == {str(p.relative_to(root)) for p in (root/PROPOSAL).iterdir() if p.is_file()},
            'Received C0 proposal inventory changed')
    for name in originals:
        source = subprocess.check_output(['git', '-C', str(root), 'show', C0_SOURCE + ':' + name])
        require((root/name).read_bytes() == source, 'Received C0 proposal changed: ' + name)
    if (root/C1_CONTEXT).is_file():
        receipt = json.loads((root/C1_CONTEXT).read_text())
        require(receipt['receiving_baseline_sha']==C1_BASELINE and receipt['source_sha']==C1_SOURCE,
                'Unreviewed C1 reception context')
        require(receipt['status']=='CANDIDAT NON APPROUVE', 'C1 cannot be approved by reception')
        require(git(root,'merge-base',INTEGRATION_BASELINE,C1_BASELINE)==INTEGRATION_BASELINE,
                'C1 receiving base does not preserve previous reception')
        prefixes=ALLOWED+('tools/assistant-bench/corpus/chemin-c1/',
            'docs/evidence/chemin-c1-20261028/', 'docs/evidence/chemin-c1-20261029-convergence-c0/',
            'docs/evidence/c1-m6-reception-20261029/')
        if (root/C5_CONTEXT).is_file():
            c5 = json.loads((root/C5_CONTEXT).read_text())
            require(c5 == {'receiving_baseline_sha': C5_BASELINE, 'source_sha': C5_SOURCE,
                           'status': 'CANDIDATE_NON_QUALIFIEE', 'runtime_enabled': False,
                           'dispatch_enabled': False}, 'Unreviewed C5 reception context')
            require(git(root, 'merge-base', C1_BASELINE, C5_BASELINE) == C1_BASELINE,
                    'C5 base does not preserve C1 reception')
            c5_changed = set(git(root, 'diff', '--name-only', C5_BASELINE).splitlines())
            c5_changed.update(git(root, 'ls-files', '--others', '--exclude-standard').splitlines())
            c5_files = {'HANDOFF.md', 'tools/le_chemin_c0/report.py', str(C5_CONTEXT),
                        'docs/le-chemin/c0/COVERAGE.json', 'docs/le-chemin/c0/COVERAGE.md'}
            functional = None
            functional_files = set()
            if (root/FUNCTIONAL_CONTEXT).is_file():
                functional = json.loads((root/FUNCTIONAL_CONTEXT).read_text())
                require(functional['receiving_baseline_sha'] == FUNCTIONAL_BASELINE and
                        functional['c0_runtime_enabled'] is False and functional['c2'] == 'CLOSED',
                        'Unreviewed functional convergence context')
                require(git(root, 'merge-base', C5_BASELINE, FUNCTIONAL_BASELINE) == C5_BASELINE,
                        'Functional convergence must preserve C5 reception')
                hashes = functional['reviewed_files_sha256']
                require(set(hashes) == FUNCTIONAL_FILES, 'Unreviewed functional file inventory')
                for p, h in hashes.items():
                    require((root/p).is_file() and digest(root/p) == h, 'Functional fingerprint mismatch: '+p)
                functional_files = set(hashes)
                c5_files.add(str(FUNCTIONAL_CONTEXT))
            extra_prefixes = (FUNCTIONAL_EVIDENCE,) if functional is not None else ()
            unexpected = sorted(p for p in c5_changed if p not in c5_files and p not in functional_files
                                and not p.startswith(C5_PREFIXES + extra_prefixes))
            require(not unexpected, 'Protected Android/runtime or existing C0/C1 file changed: '+', '.join(unexpected))
            prefixes += C5_PREFIXES + extra_prefixes
        tests=receipt['additional_test_files_sha256']
        require(set(tests)=={'engine-core/src/test/kotlin/com/programmesport/CheminC1CorpusReplayTest.kt',
                            'engine-core/src/test/kotlin/com/programmesport/M6ExistingSolversEvidenceTest.kt'},
                'Unreviewed C1/M6 test files')
        for p,h in tests.items():require((root/p).is_file() and digest(root/p)==h,'C1/M6 test fingerprint mismatch: '+p)
        builds=receipt.get('test_build_files_sha256',{})
        require(set(builds)=={'engine-core/build.gradle.kts'}, 'Unreviewed C1 test build files')
        for p,h in builds.items():
            source=subprocess.check_output(['git','-C',str(root),'show',C1_SOURCE+':'+p])
            require((root/p).read_bytes()==source and digest(root/p)==h,'C1 test build fingerprint mismatch')
        for name in ('ambitions.jsonl','adverses.jsonl','manifest.json'):
            p='tools/assistant-bench/corpus/chemin-c1/'+name
            source=subprocess.check_output(['git','-C',str(root),'show',C1_SOURCE+':'+p])
            require((root/p).read_bytes()==source,'C1 corpus cannot be migrated by reception: '+p)
        changed=set(git(root,'diff','--name-only',C1_BASELINE).splitlines())
        changed.update(git(root,'ls-files','--others','--exclude-standard').splitlines())
        unexpected=sorted(p for p in changed if not p.startswith(prefixes) and p not in tests and p not in builds
                          and p not in (functional_files if (root/C5_CONTEXT).is_file() else set()) and p!='HANDOFF.md')
        require(not unexpected,'Protected Android/runtime or existing file changed: '+', '.join(unexpected))
        return {'baseline_sha':C1_BASELINE,'historical_baseline_sha':historical,'c1_source_sha':C1_SOURCE,
                'protected_changes':unexpected,'additional_test_files_sha256':tests,'test_build_files_sha256':builds,
                **({'c5_reception': c5, 'c5_protected_changes': []} if (root/C5_CONTEXT).is_file() else {}),
                **({'functional_convergence': functional} if (root/FUNCTIONAL_CONTEXT).is_file() else {}),
                'policy': ('C0/C1/C5 documentary data preserved; only the explicitly fingerprinted functional delta is allowed.'
                           if (root/FUNCTIONAL_CONTEXT).is_file() else
                           'C1/M6 documentary reception only; all runtime and original C0 proposal bytes preserved.')}
    proof = integration_runtime(root, context)
    proof['preexisting_changes_since_historical'] = git(root, 'diff', '--name-only', historical, INTEGRATION_BASELINE).splitlines()
    return proof

def sport_ids(data):
    catalogue=data['ontology']['sport_catalogue']
    return set(catalogue['base_ids']) | set(catalogue['extensions'])

def resolve_capacity(data, ident):
    for cap in data['ontology']['capacities']:
        if cap['id']==ident:return cap
    if ident.startswith('skill.unmapped:') and ident.removeprefix('skill.unmapped:').strip():
        return {'id':ident,'family_id':'skill','facets':{},'unqualified':True}
    if ident.startswith('skill.') and ident[6:] in sport_ids(data):
        canonical=next((cid for cid,sport in data['ontology']['skill_namespace']['legacy_aliases'].items() if sport==ident[6:]),None)
        if canonical:return next(c for c in data['ontology']['capacities'] if c['id']==canonical)
        return {'id':ident,'family_id':'skill','facets':{},'sport_id':ident[6:],'indicator_unit_ids':['ordinal']}
    return None

def validate_scopes(data, root, capacity_link):
    catalogue=data['ontology']['sport_catalogue']
    require(set(catalogue['base_ids'])=={x['id'] for x in data['pack']['sports']}, 'Catalogue sports differ from baseline')
    require(len(sport_ids(data))==len(catalogue['base_ids'])+len(catalogue['extensions']), 'Duplicate sport extension')
    for sport in sport_ids(data):require(re.fullmatch(r'[a-z][a-z0-9_]*',sport), 'Invalid sport identifier')
    aliases=data['ontology']['skill_namespace']['legacy_aliases']
    for cap in data['ontology']['capacities']:
        if cap['id'] in aliases:require(cap.get('sport_id')==aliases[cap['id']], 'Legacy skill sport changed')
        if cap['family_id']=='energy':require('modality' in cap['facets'], 'Energy modality missing')
    scopes=unique(data['scopes']['scopes'],'id','scopes')
    protocols={t['test_id']:t for t in data['bindings']['tests']}
    for sc in scopes.values():
        capacity_link(sc)
        require(sc['status']=='PROPOSED','No explicit Claude approval for this scope')
        require(sc['conditions']['modality']==sc['facets'].get('modality'), 'Scope modality disagrees with facets')
        require(set(sc['associated_protocol_ids'])<=protocols.keys(), 'Unknown scope protocol')
        require(set(sc['protocol_ids'])<=set(sc['associated_protocol_ids']), 'Qualified protocol not associated')
        for kind in ('contains','adapts_to'):
            for relation in sc[kind]:
                require(relation['scope_id'] in scopes and relation['scope_id']!=sc['id'], 'Dangling or reflexive scope relation')
                target=scopes[relation['scope_id']]
                require(target['capacity_id']==sc['capacity_id'], 'Relation changes capacity')
                require(relation['status']=='PROPOSED', 'Unreviewed relation cannot be approved')
                if kind=='contains':require(target['facets']==sc['facets'], 'Contains cannot change modality/facets')
    def visit(ident, trail):
        require(ident not in trail, 'Cyclic contains relation')
        for rel in scopes[ident]['contains']:visit(rel['scope_id'], trail|{ident})
    for ident in scopes:visit(ident,set())
    expected_aliases={}
    for sc in scopes.values():
        for old in sc['legacy_scope_ids']:expected_aliases.setdefault(old,[]).append(sc['id'])
    require(data['aliases']['legacy_scope_candidates']=={k:sorted(v) for k,v in expected_aliases.items()}, 'Stale legacy scope aliases')
    qualified=data['audit']['technical_qualifications']
    require(not qualified, 'No audited named scope test in this revision; do not invent technical qualification')
    for solver in data['registry']['solvers']:
        for edge in solver['supports']:
            sc=scopes.get(edge['scope_id']);require(sc is not None,'Unknown registered scope')
            require((sc['capacity_id'],sc['facets'])==(edge['capacity_id'],edge.get('facets',{})), 'Method scope capability/facet mismatch')
            if edge['support_kind']=='QUALIFIED_SCOPED':
                require(edge['qualification_tests'], 'QUALIFIED_SCOPED needs named scope test')
                require(all(t in qualified for t in edge['qualification_tests']), 'No audited named scope test for this support')
            for test in edge['qualification_tests']:
                require((test['capacity_id'],test['facets'],test['scope_id'])==(edge['capacity_id'],edge['facets'],edge['scope_id']), 'Named test scope/facet mismatch')
                require(set(test['protocol_ids'])<=set(sc['protocol_ids']), 'Named test protocol mismatch')
                require(test['path'] in solver['qualification_test_paths'], 'Named test outside owner qualification files')
                text=(root/test['path']).read_text()
                matches=list(re.finditer(r'@Test(?:\([^)]*\))?\s+fun\s+(?:`([^`]+)`|([A-Za-z_][A-Za-z0-9_]*))\s*\(',text))
                at=next((i for i,m in enumerate(matches) if (m[1] or m[2])==test['name']),None)
                require(at is not None,'Named @Test does not exist')
                body=text[matches[at].start():matches[at+1].start() if at+1<len(matches) else len(text)]
                require(hashlib.sha256(body.encode()).hexdigest()==test['body_sha256'],'Named test body fingerprint mismatch')
                require(solver['owner']['symbol'] in body and body.count('assert')>=2,'Named test does not directly exercise owner assertions')
                require(test in qualified,'Unreviewed qualification test')
    for test in data['bindings']['tests']:
        for edge in test['capacity_links']:
            sc=scopes.get(edge['scope_id']);require(sc is not None,'Unknown registered scope')
            require((sc['capacity_id'],sc['facets'])==(edge['capacity_id'],edge.get('facets',{})), 'Protocol scope capability/facet mismatch')
            require(test['test_id'] in sc['associated_protocol_ids'], 'Protocol missing from scope registry')
            if edge['assessment_kind']=='QUALIFIED_PROTOCOL':require(test['test_id'] in sc['protocol_ids'], 'Qualified protocol missing from registry')
    for sc in scopes.values():
        for pid in sc['associated_protocol_ids']:
            require(any(e['scope_id']==sc['id'] for e in protocols[pid]['capacity_links']), 'Scope claims unrelated protocol')
        for pid in sc['protocol_ids']:
            require(any(e['scope_id']==sc['id'] and e['assessment_kind']=='QUALIFIED_PROTOCOL' for e in protocols[pid]['capacity_links']), 'Scope claims unqualified protocol')
    require(data['c1']['source_sha']=='e917de9b16e2d56d6c8bacb8cc1b5991f5c06984','C1 source revision changed')
    source_path='docs/evidence/chemin-c1-20261028/RECEPTION-FINALE-D06-D07/M4-SCOPE-CANDIDATES.json'
    raw=git(root,'show',data['c1']['source_sha']+':'+source_path)
    require(json.loads(raw)==data['c1_source'],'C1 source snapshot changed')
    require(digest(root/PROPOSAL/'c1-scope-candidates.source.json')==data['c1']['source_sha256'], 'C1 snapshot fingerprint mismatch')
    require(len(data['c1']['candidates'])==202,'C1 candidate inventory changed')
    require(len({c['candidateScopeId'] for c in data['c1']['candidates']})==202,'Duplicate C1 candidate')
    originals={c['candidateScopeId']:c for c in data['c1_source']['candidates']}
    require(set(originals)=={c['candidateScopeId'] for c in data['c1']['candidates']},'C1 candidate identifier changed')
    for c in data['c1']['candidates']:
        original=originals[c['candidateScopeId']]
        canonical=[resolve_capacity(data,cid) for cid in c['capacityIds']]
        require(c['canonical_capacity_ids']==[v['id'] if v else cid for v,cid in zip(canonical,c['capacityIds'])], 'C1 canonical capacity mismatch')
        require(all(c[k]==original[k] for k in ('occurrences','capacityIds','exampleCaseIds')), 'C1 candidate source altered')
        modality=re.search(r'modality=([a-z0-9_]+)',c['candidateScopeId'])
        if any(cid.startswith('energy.') for cid in c['capacityIds']):
            disc=c['candidateScopeId'].split('__disc=',1)[-1]
            require(not c['candidate_scope_ids'] or (modality and disc==modality[1]), 'Unknown energetic modality or distinct discipline')
        for sid in c['candidate_scope_ids']:
            require(scopes[sid]['capacity_id'] in c['canonical_capacity_ids'], 'C1 capacity mismatch')
            require(not modality or scopes[sid]['facets'].get('modality')==modality[1], 'C1 modality mismatch')
        require(c['status']=='PROPOSED','C1 grouping is not a Claude approval')
        require(set(c['candidate_scope_ids'])<=scopes.keys(),'C1 dangling scope candidate')

def review_outputs(data, result):
    before=json.loads((ROOT/REPORT_DIR/'COVERAGE-BEFORE.json').read_text())
    after={r['capacity_id']:r for r in result['capacities']}
    delta={'before_source':'ab790926e31b3d79d4a2328d39203714313b7e07','before_statuses':before['statuses'],'after_statuses':result['statuses'],
           'changes':[{'capacity_id':r['capacity_id'],'before':r['status'],'after':after[r['capacity_id']]['status']} for r in before['capacities'] if r['status']!=after[r['capacity_id']]['status']]}
    text=['# M4 — périmètres et relations soumis à Claude','','Tous PROPOSED. D-04 approuve la forme sous modifications, aucune ligne ci-dessous ne reçoit une approbation inventée.','','| ID / capacité / facettes | Définition | Conditions / protocoles | Relations candidates | Limites et motif |','|---|---|---|---|---|']
    for sc in data['scopes']['scopes']:
        cells=[sc['id']+' / '+sc['capacity_id']+' / '+json.dumps(sc['facets'],ensure_ascii=False),sc['definition_fr'],json.dumps(sc['conditions'],ensure_ascii=False)+' / qualifiés='+', '.join(sc['protocol_ids'])+' / associés='+', '.join(sc['associated_protocol_ids']),json.dumps({k:sc[k] for k in ('contains','adapts_to')},ensure_ascii=False),sc['limitations_fr']+' '+sc['proposal_reason_fr']]
        text.append('| '+' | '.join(c.replace('|','\\|') for c in cells)+' |')
    c1=['# C1 — 202 regroupements candidats, aucun sceau attribué','','Source e917de9b ; rapprochements par capacité à relire. Ni égalité ni transfert automatique.','','| Candidat C1 | Capacités | Candidats M4 | État |','|---|---|---|---|']
    for c in data['c1']['candidates']:c1.append('| '+c['candidateScopeId']+' | '+', '.join(c['capacityIds'])+' | '+', '.join(c['candidate_scope_ids'])+' | '+c['mapping_kind']+' |')
    return {'BEFORE-AFTER.json':json.dumps(delta,ensure_ascii=False,indent=2)+'\n','SCOPES-SUBMISSION.md':'\n'.join(text)+'\n','C1-MAPPING.md':'\n'.join(c1)+'\n'}


def validate(data, root=ROOT, protect=True):
    schema = data['schema']
    Draft202012Validator.check_schema(schema)
    for name in ('ontology', 'bindings', 'registry', 'scopes', 'audit', 'aliases', 'c1', 'c1_source'):
        validator = Draft202012Validator({'$ref': '#/$defs/' + name, '$defs': schema['$defs']})
        errors = sorted(validator.iter_errors(data[name]), key=lambda e: str(e.path))
        require(not errors, f'{name}: ' + '; '.join(e.message for e in errors[:4]))
    base, pack, ontology, bindings, registry = (data[k] for k in ('baseline','pack','ontology','bindings','registry'))
    require(base['source_sha'] == ANDROID_BASELINE, 'The qualified Android baseline cannot be replaced by C0')
    require(ontology['baseline_android_sha'] == base['source_sha'], 'Different Android baseline')
    for field, hash_field in (('pack_path','pack_sha256'), ('knowledge_path','knowledge_sha256')):
        require(digest(root / base[field]) == base[hash_field], 'Source content changed: ' + base[field])
    for collection, count in EXPECTED.items():
        require(len(pack[collection]) == count, f'Unexpected source inventory {collection}; explicitly review the new source')
    capacities = unique(ontology['capacities'], 'id', 'capacities')
    families = unique(ontology['families'], 'id', 'families')
    initial = json.loads(git(root, 'show', 'ab790926e31b3d79d4a2328d39203714313b7e07:' + str(PROPOSAL/'ontology.proposal.json')))
    require({c['id'] for c in initial['capacities']} <= capacities.keys(), 'Stable capacity identifier removed')
    require(len(capacities) >= 42, 'Historical capacities omitted')
    historical=json.loads(git(root,'show','ab790926e31b3d79d4a2328d39203714313b7e07:docs/le-chemin/c0/COVERAGE.json'))
    require(json.loads((root/REPORT_DIR/'COVERAGE-BEFORE.json').read_text())==historical,'Historical coverage was altered')
    zones = {z for e in pack['exercises'] for z in e['zones']}
    for cap in capacities.values():
        require(cap['family_id'] in families, 'Unknown family: ' + cap['id'])
        require(set(cap['indicator_unit_ids']) <= UNITS, 'Unknown indicator unit: ' + cap['id'])
        require(set(cap['body_location_ids']) <= zones, 'Unknown body location: ' + cap['id'])
    def capacity_link(link):
        cap = resolve_capacity(data, link['capacity_id'])
        require(cap is not None, 'Dangling capacity: ' + link['capacity_id'])
        for key, value in link.get('facets', {}).items():
            allowed = sport_ids(data) if key == 'modality' and cap['family_id']=='energy' else cap['facets'].get(key, [])
            require(value in allowed, 'Undeclared facet: ' + link['capacity_id'] + '/' + key)
        if link.get('support_kind')=='QUALIFIED_SCOPED' or link.get('assessment_kind')=='QUALIFIED_PROTOCOL':
            require(not cap.get('unqualified'), 'Unknown discipline is unqualified')
            require(cap['family_id']!='energy' or 'modality' in link.get('facets',{}), 'Qualified energy evidence needs modality')
    collections = [('quality_compatibility','qualities','quality_id'), ('exercises','exercises','exercise_id'),
                   ('tests','tests','test_id'), ('sports','sports','sport_id')]
    for target, source, key in collections:
        actual = unique(bindings[target], key, target)
        expected = unique(pack[source], 'id', source)
        require(actual.keys() == expected.keys(), f'{target}: missing={sorted(expected.keys()-actual.keys())}, extra={sorted(actual.keys()-expected.keys())}')
        for ident, binding in actual.items():
            original = expected[ident]
            if target == 'quality_compatibility':
                require(binding['capacity_ids'], 'Unattached quality: ' + ident)
                require(set(binding['capacity_ids']) <= capacities.keys(), 'Dangling quality compatibility')
                require(binding['legacy_parameters'] == {k:original[k] for k in ('hc','hf','softDays','hardHours')}, 'Legacy recovery parameters changed')
            else:
                require(binding['capacity_links'], 'Unattached source: ' + ident)
                for link in binding['capacity_links']:
                    capacity_link(link)
                if target in ('exercises','sports'):
                    require(binding['source_direct'] == original['direct'], 'Changed legacy direct attachment: ' + ident)
                    require(binding['source_fatigue'] == original['fatigue'], 'Changed legacy fatigue weights: ' + ident)
                if target == 'exercises':
                    require(binding['source_transfers'] == original['transfers'], 'Invented transfer weight: ' + ident)
                    require(binding['source_zones'] == original['zones'] and binding['source_type'] == original['type'], 'Changed exercise source: ' + ident)
                elif target == 'tests':
                    require((binding['source_metric'],binding['source_unit'],binding['source_version'],binding['guided']) ==
                            (original['metric'],original['unit'],original.get('version'),bool(original.get('guided'))), 'Changed test protocol: ' + ident)
                    for link in binding['capacity_links']:
                        if link['assessment_kind'] == 'QUALIFIED_PROTOCOL':
                            require(binding['guided'] and bool(original.get('instruction')), 'No identified guided protocol: ' + ident)
                            cap = resolve_capacity(data,link['capacity_id'])
                            require(PROTOCOL_UNITS[original['unit']] in cap['indicator_unit_ids'], 'Protocol unit cannot directly measure this indicator: ' + ident)
                            exercise_id = original['guided']['exercise']
                            exercise = next(e for e in bindings['exercises'] if e['exercise_id'] == exercise_id)
                            require(any(e['capacity_id']==cap['id'] for e in exercise['capacity_links']), 'Protocol exercise is not attached to the claimed capacity')
                elif target == 'sports':
                    require(binding['source_qualities'] == original['qualities'], 'Changed sport weights: ' + ident)
    owners = unique(registry['solvers'], 'id', 'solvers')
    require(REQUIRED_OWNERS <= {s['owner']['symbol'] for s in owners.values()}, 'Existing owner omitted from C0 inventory')
    builders = {p.stem for p in (root/'engine-core/src/main/kotlin/com/programmesport').glob('*Programs.kt')
                if re.search(r'\bfun\s+build\s*\(', p.read_text())}
    require(builders <= {s['owner']['symbol'] for s in owners.values()}, 'Existing specialized programme builder omitted')
    # Documentary owner pins remain historical; reviewed P6 metadata is separately sealed, never a qualification transfer.
    p6,_ = p6_review(root)
    for item in owners.values():
        owner = item['owner']; path = root / owner['path']
        require(re.fullmatch(r'engine-core/src/main/kotlin/com/programmesport/[A-Za-z0-9_/]+\.kt',owner['path']), 'Owner must reference existing core')
        require(path.is_file() and before_p6_digest(root,owner['path'],p6) == owner['sha256'], 'Owner fingerprint mismatch: ' + item['id'])
        text = path.read_text()
        require(re.search(r'\b(?:class|object)\s+' + re.escape(owner['symbol']) + r'\b', text), 'Unknown owner symbol')
        require(re.search(r'\bfun\s+' + re.escape(owner['entry_point']) + r'\s*\(', text), 'Unknown owner entry point')
        require(item['source_revision'] == base['source_sha'], 'Unpinned owner revision')
        require(item['counts_as_method'] == (item['role'] in METHOD_ROLES), 'A reader/gate/container cannot count as a method')
        require(item['supports'] or item['applies_to_all_capacities'], 'Unattached solver')
        require(item['qualification_test_paths'], 'No technical qualification anchor')
        for test in item['qualification_test_paths']:
            require(re.fullmatch(r'engine-core/src/test/kotlin/com/programmesport/[A-Za-z0-9_/]+\.kt',test) and (root/test).is_file(), 'Missing qualification anchor: ' + test)
        for support in item['supports']:
            capacity_link(support)
    validate_scopes(data, root, capacity_link)
    protection = runtime_protection(root, base['source_sha']) if protect else None
    return protection

def coverage(data, root=ROOT):
    ontology, bindings, registry = (data[k] for k in ('ontology','bindings','registry'))
    rows = []
    for cap in sorted(ontology['capacities'], key=lambda c:c['id']):
        cid = cap['id']
        methods = [dict(solver_id=s['id'], **edge) for s in registry['solvers'] if s['counts_as_method']
                   for edge in s['supports'] if edge['capacity_id'] == cid and edge['support_kind'] != 'STRUCTURAL']
        qualified_methods = [m for m in methods if m['support_kind'] == 'QUALIFIED_SCOPED' and m['qualification_tests']]
        tests = [dict(test_id=t['test_id'], **edge) for t in bindings['tests']
                 for edge in t['capacity_links'] if edge['capacity_id'] == cid]
        qualified_tests = [t for t in tests if t['assessment_kind'] == 'QUALIFIED_PROTOCOL']
        shared = sorted({m['scope_id'] for m in qualified_methods} & {t['scope_id'] for t in qualified_tests})
        shared = [sid for sid in shared if next(sc for sc in data['scopes']['scopes'] if sc['id']==sid)['status']=='APPROVED_BY_CLAUDE']
        status = 'COUVERTE' if shared else ('PARTIELLE' if methods or tests else 'SANS_METHODE_OU_TEST_FIABLE')
        gaps = []
        if any(sc['capacity_id']==cid and sc['status']=='PROPOSED' for sc in data['scopes']['scopes']): gaps.append('SCOPE_APPROVAL_PENDING')
        if not qualified_methods: gaps.append('NO_QUALIFIED_SCOPED_METHOD')
        if not qualified_tests: gaps.append('NO_QUALIFIED_PACK_PROTOCOL')
        if qualified_methods and qualified_tests and not shared: gaps.append('METHOD_TEST_SCOPE_MISMATCH')
        exercises = sorted({e['exercise_id'] for e in bindings['exercises'] if any(x['capacity_id']==cid for x in e['capacity_links'])})
        if not exercises: gaps.append('NO_EXERCISE_ATTACHMENT')
        support_only = [{'solver_id':s['id'],'role':s['role']} for s in registry['solvers']
                        if not s['counts_as_method'] and (s['applies_to_all_capacities'] or any(x['capacity_id']==cid for x in s['supports']))]
        rows.append({'capacity_id':cid,'label_fr':cap['label_fr'],'family_id':cap['family_id'],'status':status,
                     'covered_scope_ids':shared,'method_support':methods,'assessment_support':tests,
                     'support_only_owners':support_only,'exercise_ids':exercises,'gap_codes':gaps})
    paths = {data['baseline']['pack_path'], data['baseline']['knowledge_path']}
    paths.update({'build.gradle.kts','tools/le_chemin_c0/report.py','tools/le_chemin_c0/compile_contract.py',
                  'tools/le_chemin_c0/requirements.txt',str(PROPOSAL/'SolverRegistry.proposal.kt')})
    paths.update(str(p.relative_to(root)) for p in (root/'tools/le_chemin_c0').glob('*.py'))
    paths.update({'docs/le-chemin/c0/COVERAGE-BEFORE.json','docs/le-chemin/c0/DECISION-CLAUDE-C0-C1.source.md'})
    if (root/INTEGRATION_CONTEXT).is_file(): paths.add(str(INTEGRATION_CONTEXT))
    if (root/C1_CONTEXT).is_file(): paths.add(str(C1_CONTEXT))
    if (root/C5_CONTEXT).is_file(): paths.add(str(C5_CONTEXT))
    if (root/FUNCTIONAL_CONTEXT).is_file(): paths.add(str(FUNCTIONAL_CONTEXT))
    if (root/HEALTH_CONTEXT).is_file(): paths.add(str(HEALTH_CONTEXT))
    if (root/P5_CONTEXT).is_file():paths.add(str(P5_CONTEXT))
    if (root/P6_CONTEXT).is_file():paths.add(str(P6_CONTEXT))
    paths.update(str(PROPOSAL/name) for name in sorted(p.name for p in (root/PROPOSAL).glob('*.json')))
    for solver in registry['solvers']:
        paths.add(solver['owner']['path']);paths.update(solver['qualification_test_paths'])
    return {'schema_version':1,'proposal_status':'APPROVED_WITH_CHANGES_BY_CLAUDE','runtime_enabled':False,'dispatch_enabled':False,
            'baseline_android_sha':data['baseline']['source_sha'],
            'inventory':{**{k:len(data['pack'][k]) for k in EXPECTED},'capacities':len(rows),'registered_existing_owners':len(registry['solvers']),'proposed_scopes':len(data['scopes']['scopes']),'c1_grouping_candidates':len(data['c1']['candidates']),'new_versioned_method_records':0},
            'statuses':{k:sum(r['status']==k for r in rows) for k in ('COUVERTE','PARTIELLE','SANS_METHODE_OU_TEST_FIABLE')},
            'reliability_definition_fr':'Fiabilité opérationnelle bornée : protocole du pack identifié et chaîne logicielle existante. Aucune certification clinique, efficacité scientifique générale ou mesure réelle de la personne n’est affirmée.',
            'coverage_rule_fr':'Un périmètre PROPOSED ne prouve jamais CONSTRUIT. COUVERTE exige une méthode existante qualifiée et un protocole qualifié partageant exactement un périmètre. PARTIELLE indique seulement un support incomplet ou indirect. Un exercice, une lecture, un placeur ou une garde seuls ne couvrent jamais une capacité.',
            'source_sha256':{p:digest(root/p) for p in sorted(paths)},'capacities':rows}

def markdown(report):
    counts = report['inventory']; text = ['# C0 — rapport de couverture reproductible (proposition)', '',
        'Statut : **APPROVED_WITH_CHANGES_BY_CLAUDE**. Données documentaires, aucun branchement dans l’application.', '',
        f"Provenance Android historique de C0 : `{report['baseline_android_sha']}`. Ce SHA ne qualifie pas la convergence ultérieure ; voir INTEGRATION-CONTEXT.json et le reçu de convergence lorsqu’ils sont présents.", '',
        f"Inventaire : {counts['capacities']} capacités ; {counts['qualities']}/{counts['qualities']} qualités, {counts['exercises']}/{counts['exercises']} exercices, {counts['tests']}/{counts['tests']} tests, {counts['sports']}/{counts['sports']} sports rattachés ; {counts['registered_existing_owners']} propriétaires existants référencés ; **0 nouveau programme, 0 méthode de dose ajoutée**.", '',
        report['coverage_rule_fr'], '', report['reliability_definition_fr'], '',
        'Les méthodes existantes restent dans leur code actuel. Aucun enregistrement `Method` versionné au sens de C5 n’est inventé par C0 ; le registre proposé les distingue des solveurs historiques.', '',
        '| État | Capacités |','|---|---:|']
    text += [f'| {key} | {value} |' for key,value in report['statuses'].items()]
    text += ['', '| Capacité | État | Périmètres couverts | Exercices liés | Lacunes démontrées |', '|---|---|---|---:|---|']
    for row in report['capacities']:
        text.append(f"| `{row['capacity_id']}` · {row['label_fr']} | {row['status']} | {', '.join(row['covered_scope_ids']) or '—'} | {len(row['exercise_ids'])} | {', '.join(row['gap_codes']) or '—'} |")
    text += ['', '## Lecture des lacunes', '',
        '- `NO_QUALIFIED_SCOPED_METHOD` : aucun solveur prescriptif qualifié pour ce périmètre dans l’inventaire versionné ; les proxys restent visibles dans le JSON.',
        '- `NO_QUALIFIED_PACK_PROTOCOL` : aucun des 15 tests du pack ne mesure un indicateur comparable de cette capacité dans le périmètre demandé.',
        '- `METHOD_TEST_SCOPE_MISMATCH` : méthode et test existent mais leurs périmètres ne correspondent pas ; aucune couverture n’est fusionnée artificiellement.',
        '- `NO_EXERCISE_ATTACHMENT` : absence de rattachement proposé, distincte d’une preuve d’impossibilité physiologique.', '',
        'Les champs `method_support`, `assessment_support` et `exercise_ids` du JSON donnent les identifiants exhaustifs, la nature directe/indirecte, les limites et les empreintes des sources. Les 203 lignes d’exercice conservent intégralement leurs anciens transferts : aucun poids fin n’est fabriqué.', '',
        'Reproduire : `python tools/le_chemin_c0/report.py --check` ; régénérer : `python tools/le_chemin_c0/report.py --write`.', '']
    return '\n'.join(text)

def rendered(data, root=ROOT):
    result = coverage(data, root)
    return {'COVERAGE.json':json.dumps(result,ensure_ascii=False,indent=2)+'\n',
            'COVERAGE.md':markdown(result),'ATTACHMENTS.md':attachments_markdown(data), **review_outputs(data, result)}

def attachments_markdown(data):
    def cell(text):return str(text).replace('|','\\|').replace('\n',' ')
    def targets(links):
        combined = {}
        for edge in links:combined.setdefault(edge['capacity_id'],set()).add(edge.get('relation',edge.get('assessment_kind')))
        return '; '.join('`'+cid+'` ('+', '.join(sorted(kinds))+')' for cid,kinds in sorted(combined.items()))
    pack,bindings=data['pack'],data['bindings']
    out=['# C0 — rattachement exhaustif proposé','',
         '**APPROVED_WITH_CHANGES_BY_CLAUDE.** Tous les liens ci-dessous sont documentaires. Les liens hérités sont des proxys ; les liens curatés restent non relus. Aucun score ou poids fin n’est déduit. Les paramètres exacts sont conservés dans `bindings.proposal.json`.','',
         '## Qualités','', '| Qualité existante | Compatibilité proposée (aucune conversion) |','|---|---|']
    names={q['id']:q['name'] for q in pack['qualities']}
    for row in sorted(bindings['quality_compatibility'],key=lambda r:r['quality_id']):
        out.append('| `'+row['quality_id']+'` · '+cell(names[row['quality_id']])+' | '+', '.join('`'+c+'`' for c in row['capacity_ids'])+' |')
    out+=['','## Exercices — 203/203','', '| Exercice du pack | Liens proposés |','|---|---|']
    names={e['id']:e['fr'] for e in pack['exercises']}
    for row in sorted(bindings['exercises'],key=lambda r:r['exercise_id']):
        out.append('| `'+row['exercise_id']+'` · '+cell(names[row['exercise_id']])+' | '+targets(row['capacity_links'])+' |')
    out+=['','## Tests — 15/15','', '| Protocole | Unité source | Liens et nature |','|---|---|---|']
    for row in sorted(bindings['tests'],key=lambda r:r['test_id']):
        out.append('| `'+row['test_id']+'` | '+cell(row['source_unit'])+' | '+targets(row['capacity_links'])+' |')
    out+=['','## Sports — 9/9','', '| Sport du pack | Liens proposés |','|---|---|']
    for row in sorted(bindings['sports'],key=lambda r:r['sport_id']):out.append('| `'+row['sport_id']+'` | '+targets(row['capacity_links'])+' |')
    out+=['','## Propriétaires existants — 23','', '| Identifiant documentaire | Rôle actuel | Point d’entrée | Compte comme méthode |','|---|---|---|---|']
    for row in sorted(data['registry']['solvers'],key=lambda r:r['id']):
        owner=row['owner'];out.append('| `'+row['id']+'` | '+row['role']+' | `'+owner['symbol']+'.'+owner['entry_point']+'` | '+('oui, selon périmètre et nature du support' if row['counts_as_method'] else 'non')+' |')
    return '\n'.join(out)+'\n'

def main(argv=None):
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write',action='store_true');parser.add_argument('--check',action='store_true')
    parser.add_argument('--report-dir',type=Path,default=ROOT/REPORT_DIR)
    args=parser.parse_args(argv)
    data=load();protection=validate(data)
    outputs=rendered(data)
    if args.write:
        args.report_dir.mkdir(parents=True,exist_ok=True)
        for name,text in outputs.items():(args.report_dir/name).write_text(text)
    if args.check:
        for name,text in outputs.items():
            path=args.report_dir/name
            require(path.is_file() and path.read_text()==text,'Stale generated report: '+str(path))
    report=json.loads(outputs['COVERAGE.json'])
    print(json.dumps({'inventory':report['inventory'],'statuses':report['statuses'],
                     'protected_runtime':('C0_DOCUMENTARY_PRESERVED_WITH_REVIEWED_FUNCTIONAL_DELTA' if (ROOT/FUNCTIONAL_CONTEXT).is_file() else
                         'C0_UNCHANGED_AGAINST_RECEIVING_BASE' if (ROOT/INTEGRATION_CONTEXT).is_file() else 'UNCHANGED'),
                     'runtime_protection':protection},ensure_ascii=False))
    return 0

if __name__=='__main__':
    try:sys.exit(main())
    except InvalidProposal as error:
        print(str(error),file=sys.stderr);sys.exit(2)
