#!/usr/bin/env python3
"""Inventory observed failures, never a delivery receipt. Does not rewrite JUnit."""
import json
import os
from pathlib import Path
import xml.etree.ElementTree as ET
from check_preview_pipeline import MODULE_TASKS


def family(test, module):
    name = test.lower()
    for group, words in (
        ('Audio / Luc Léger', ('audio', 'shuttle', 'leger')),
        ('Santé / synchronisation', ('health', 'samsung', 'sync')),
        ('Éditorial / export', ('editorial', 'export')),
        ('Outdoor / Explorer', ('outdoor', 'explor', 'route', 'map')),
        ('Coach / entraînement', ('coach', 'training', 'session', 'sportjournal')),
    ):
        if any(word in name for word in words):
            return group
    return module


def collect(root):
    root = Path(root)
    output = root/'build/reports/ci/sweep'
    events = []
    issues = []
    # Merge stdout and directly flushed task journals; deduplicate identical events.
    # This recovers evidence if the supervisor was killed before draining stdout.
    journal = output/'events.jsonl'
    files = ([journal] if journal.exists() else []) + sorted((root/'build/reports/ci/events').glob('*.jsonl'))
    seen = set()
    for path in files:
        for line in path.read_text().splitlines():
            try:
                event = json.loads(line)
                identity = json.dumps(event, sort_keys=True)
                if identity not in seen:
                    events.append(event)
                    seen.add(identity)
            except ValueError:
                issues.append('Incomplete event line: ' + str(path.relative_to(root)))
    starts, ends, tasks = {}, {}, set()
    for event in events:
        task = event.get('task', '')
        if event.get('kind') == 'task-start':
            tasks.add(task)
        key = (task, event.get('test', ''))
        if event.get('kind') == 'start':
            starts[key] = event
        elif event.get('kind') == 'end':
            ends[key] = event
    failures = {}
    skipped = []
    for (task, test), event in ends.items():
        module = task.split(':')[1] if ':' in task else 'unknown'
        if event.get('result') == 'SKIPPED':
            skipped.append({'task': task, 'test': test})
        if event.get('result') == 'FAILURE':
            failures[(module, test)] = dict(module=module, test=test, family=family(test, module),
                event=event, junit=[], responsibility='À qualifier : produit ou test; aucun diagnostic automatique définitif.')
    xml_count = 0
    for task in MODULE_TASKS:
        module = task.split(':')[1]
        for path in sorted((root/module/'build/test-results').glob('**/*.xml')):
            try:
                tree = ET.parse(path)
            except (ET.ParseError, OSError) as error:
                issues.append(f'Unreadable XML {path.relative_to(root)}: {error}')
                continue
            for case in tree.iter('testcase'):
                xml_count += 1
                test = case.get('classname', '') + '#' + case.get('name', '')
                for problem in list(case.findall('failure')) + list(case.findall('error')):
                    failure = failures.setdefault((module, test), dict(module=module, test=test,
                        family=family(test, module), event=None, junit=[],
                        responsibility='À qualifier : produit ou test; examiner message et trace.'))
                    failure['junit'].append(dict(file=str(path.relative_to(root)), kind=problem.tag,
                        type=problem.get('type'), message=problem.get('message'), stack=problem.text))
    result_path = output/'result.json'
    if result_path.exists():
        try:
            observation = json.loads(result_path.read_text())
        except ValueError:
            observation = {'cause': 'invalid-observer-result'}
            issues.append('Invalid observer result')
    else:
        observation = {'cause': 'missing-observer-result'}
        issues.append('Observer result absent: setup failure or external interruption; inspect job step.')
    return dict(scope='sweep', gateComplete=False, sourceCommit=os.environ.get('GITHUB_SHA'),
        runId=os.environ.get('GITHUB_RUN_ID'), runAttempt=os.environ.get('GITHUB_RUN_ATTEMPT'),
        observedStarted=len(starts), observedFinished=len(ends),
        observedExecuted=sum(e.get('result') in ('SUCCESS', 'FAILURE') for e in ends.values()),
        junitCases=xml_count, skipped=skipped,
        failures=sorted(failures.values(), key=lambda f: (f['family'], f['test'])),
        unfinishedTests=[dict(task=k[0], test=k[1]) for k in starts.keys() - ends.keys()],
        modulesWithoutTaskStart=[t for t in MODULE_TASKS if t not in tasks],
        observation=observation, evidenceIssues=issues,
        coverage='Observed inventory only. Remaining undiscovered tests are unknown after interruption; XML and event totals overlap and must not be added.')


def main():
    report = collect(Path.cwd())
    directory = Path('build/reports/ci/sweep')
    directory.mkdir(parents=True, exist_ok=True)
    (directory/'inventory.json').write_text(json.dumps(report, ensure_ascii=True, indent=2) + '\n')
    text = ('## Sweep diagnostique — aucune validation de livraison\n\n'
            f"Tests exécutés observés : {report['observedExecuted']}; terminés : {report['observedFinished']}; "
            f"ignorés : {len(report['skipped'])}; échecs recensés : {len(report['failures'])}; "
            f"inachevés : {len(report['unfinishedTests'])}.\n\n"
            f"Cause du processus : {report['observation'].get('cause')}; interruption : "
            f"{report['observation'].get('interruption')}; étape : {report['observation'].get('lastTask')}.\n\n")
    # Escape untrusted test names as HTML text, avoid Markdown/raw HTML injection.
    from html import escape
    for group in sorted({f['family'] for f in report['failures']}):
        text += '\n### ' + escape(group) + '\n\n'
        for failure in report['failures']:
            if failure['family'] == group:
                text += '- ' + escape(failure['module'] + ': ' + failure['test']) + '\n'
    text += '\nMessages, exceptions, traces et références XML : `inventory.json`.\n'
    text += '\nModules sans début de tâche : ' + ', '.join(report['modulesWithoutTaskStart']) + '.\n'
    text += '\nAprès interruption, le nombre des tests jamais découverts est inconnu. Aucun reçu de gate, aucune APK.\n'
    for issue in report['evidenceIssues']:
        text += '\n- Preuve incomplète : ' + escape(issue) + '\n'
    (directory/'inventory.md').write_text(text)
    if os.environ.get('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'], 'a') as summary:
            summary.write(text)
    print(text)


if __name__ == '__main__':
    main()
