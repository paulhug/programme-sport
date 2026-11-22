#!/usr/bin/env python3
"""Plan/run changed Kotlin JUnit classes. A targeted receipt never attests Full.

--base is an immutable, full SHA (the acquired V1.1 baseline). With --run,
the normal bounded observer runs exact class filters with --continue. SDK XML
can be reused only with the observer receipt of this same source/run/attempt.
All original SDK XML remain untouched; evidence copies and hashes are retained.
"""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET


SHA = re.compile(r'[0-9a-f]{40}\Z')
CLASS = re.compile(r'(?P<abstract>\babstract\s+)?\bclass\s+(?P<name>[A-Za-z_]\w*)\b')


def kotlin_classes(source, inherited=(), include_abstract=False):
    """Lex comments/literals before finding top-level JUnit owners, not filenames.

    An Enclosed runner owns its nested classes. Selecting that outer class also
    supports inherited fixtures without inventing a Gradle wildcard selector.
    """
    aliases = ['Test'] + re.findall(r'import\s+org\.junit(?:\.jupiter\.api)?\.Test\s+as\s+(\w+)', source)
    text = re.sub(r'/\*.*?\*/|//[^\n]*|""".*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'',
                  lambda m: '\n' * m[0].count('\n') + ' ', source, flags=re.S)
    package = re.search(r'^\s*package\s+([\w.]+)', text, re.M)
    marker = re.compile(r'@(?:org\.junit(?:\.jupiter\.api)?\.)?(?:' + '|'.join(aliases) + r')\b')
    classes = []
    bases = {name.rsplit('.', 1)[-1] for name in inherited}
    for original, alias in re.findall(r'import\s+([\w.]+)\s+as\s+(\w+)', source):
        if original.rsplit('.', 1)[-1] in bases:
            bases.add(alias)
    depth = 0
    # Only top-level classes are Gradle selectors; nested tests belong to runner.
    cursor = 0
    for match in CLASS.finditer(text):
        depth += text[cursor:match.start()].count('{') - text[cursor:match.start()].count('}')
        cursor = match.start()
        if depth != 0:
            continue
        opening = text.find('{', match.end())
        next_class = CLASS.search(text, match.end())
        bodyless = opening < 0 or (next_class and next_class.start() < opening)
        if bodyless:
            opening = next_class.start() if next_class else len(text)
            body = ''
        else:
            level, end = 1, opening + 1
            while end < len(text) and level:
                level += (text[end] == '{') - (text[end] == '}')
                end += 1
            body = text[opening:end]
        header = text[match.end():opening]
        parents = header.split(':', 1)[1] if ':' in header else ''
        inherited_test = bool(bases.intersection(re.findall(r'\b[A-Za-z_]\w*\b', parents)))
        if (include_abstract or not match['abstract']) and (marker.search(body) or inherited_test or
                re.search(r':\s*[\w.]*TestCase\b', header)):
            if not package:
                raise ValueError('JUnit class requires an explicit package')
            classes.append(package[1] + '.' + match['name'])
    # Fail closed if source has actual tests but its grammar escaped discovery.
    if marker.search(text) and not classes and not re.search(r'\babstract\s+class\b', text):
        raise ValueError('Unrecognized Kotlin JUnit owner')
    return sorted(set(classes))


def opt_in_capture_tool(path, text):
    """Screen-tour capture tools run only on demand (env opt-in); every case would be skipped, so they are not regressions."""
    if not path.endswith('TourCaptureTest.kt'):
        return False
    tests = len(re.findall(r'@Test\b', text))
    guards = re.findall(r'assumeTrue\(System\.getenv\("[A-Z_]+"\) == "1"\)', text)
    return tests > 0 and bool(guards)


def task_for(path, read):
    parts = Path(path).parts
    if path.startswith('tools/native-durability/shared/'):
        return ':app-ui:testDebugUnitTest'
    if len(parts) < 4 or parts[1] != 'src':
        return None
    module, source = parts[0], parts[2]
    if source in ('samsungTest', 'samsungHealthTest'):
        return ':app-ui:testDebugUnitTest'
    if source != 'test':
        return None
    build = read(module + '/build.gradle.kts')
    android = re.search(r'com\.android\.(?:library|application)', build)
    return ':' + module + (':testDebugUnitTest' if android else ':test')


def discover(paths, read, universe=None):
    # Inherited JUnit cases are still executed by the concrete class. Follow the
    # test-source ancestry, including unchanged/abstract fixtures, to avoid silently
    # omitting a new subclass with no @Test declaration of its own.
    candidates = sorted(path for path in (universe if universe is not None else paths)
                        if path.endswith('.kt') and (re.search(r'/src/(test|samsungTest|samsungHealthTest)/', path)
                                                     or path.startswith('tools/native-durability/shared/')))
    texts = {path: read(path) for path in candidates}
    bases = set()
    while True:
        found = {name for source in texts.values() for name in kotlin_classes(source, bases, include_abstract=True)}
        if found <= bases:
            break
        bases.update(found)
    tasks = {}
    sources = {}
    for path in sorted(paths):
        if not path.endswith('.kt') or opt_in_capture_tool(path, texts.get(path) or read(path)):
            continue
        task = task_for(path, read)
        if not task:
            continue
        for name in kotlin_classes(texts.get(path) or read(path), bases):
            if name in sources and sources[name] != task:
                raise ValueError('Class belongs to multiple tasks: ' + name)
            sources[name] = task
            tasks.setdefault(task, set()).add(name)
    return {task: sorted(names) for task, names in sorted(tasks.items())}


def xml_suites(directory):
    """Validate both counters AND actual testcases; never accept empty/skip XML."""
    result = {}
    for path in sorted(Path(directory).rglob('TEST-*.xml')):
        root = ET.parse(path).getroot()
        suites = [root] if root.tag == 'testsuite' else list(root.iter('testsuite'))
        if not suites:
            raise ValueError('Missing testsuite: ' + str(path))
        for suite in suites:
            name = suite.get('name', '')
            cases = suite.findall('testcase')
            if not name or name in result or not cases or int(suite.get('tests', '0')) != len(cases):
                raise ValueError('Empty, duplicate or inconsistent suite: ' + name)
            if any(int(suite.get(k, '0')) != 0 for k in ('failures', 'errors', 'skipped')) or any(
                    c.find(k) is not None for c in cases for k in ('failure', 'error', 'skipped')):
                raise ValueError('Unsuccessful suite: ' + name)
            result[name] = {'tests': len(cases), 'path': str(path),
                            'sha256': hashlib.sha256(path.read_bytes()).hexdigest()}
    return result


def sdk_proof(directory, observation, identity):
    receipt = json.loads(Path(observation).read_text())
    if any(not identity.get(key) or str(receipt.get(key)) != str(identity[key])
           for key in ('sourceCommit', 'runId', 'runAttempt')):
        raise ValueError('SDK evidence must belong to this exact source/run/attempt')
    if receipt.get('scope') != 'samsung-delta' or receipt.get('exitCode') != 0 or receipt.get('cause') != 'success' or receipt.get('unfinishedTests') or receipt.get('interruption'):
        raise ValueError('SDK observation did not finish successfully')
    return xml_suites(directory)


def result_dir(output, task):
    return Path(output) / 'junit' / task.strip(':').replace(':', '/')


GROOVY_LITERAL_CHUNK = 60000  # A Groovy/JVM string constant stops at 65535 code units: split, join at run time.


def selection_chunks(encoded):
    """Base64 selection split into literals that each stay below the JVM constant limit."""
    return [encoded[i:i + GROOVY_LITERAL_CHUNK] for i in range(0, len(encoded), GROOVY_LITERAL_CHUNK)] or ['']


def decode_selection(script):
    """Reassembles the exact selection embedded by init_script (readers and tests)."""
    import re
    listed = re.search(r"decode\(\[((?:'[A-Za-z0-9+/=]*'(?:, )?)+)\]\.join\(''\)\)", script)
    if not listed:
        raise ValueError('Missing Gradle selection')
    return json.loads(base64.b64decode(''.join(re.findall(r"'([A-Za-z0-9+/=]*)'", listed[1]))))


def init_script(tasks, output, isolated=False):
    # Exact Gradle filter per task; no global --tests leakage between modules.
    spec = {task: {'classes': names, 'xml': str(result_dir(output, task).resolve())}
            for task, names in tasks.items() if names}
    return '''import groovy.json.JsonSlurper
import org.gradle.api.tasks.testing.Test
def selection = new JsonSlurper().parseText(new String(Base64.decoder.decode([%s].join('')), 'UTF-8'))
gradle.projectsEvaluated {
  gradle.rootProject.allprojects { project ->
    project.tasks.withType(Test).configureEach { task ->
      def selected = selection[task.path]
      if (selected != null) {
        filter.setIncludePatterns(selected.classes as String[])  // no spread: JVM calls stop at 255 arguments
        filter.failOnNoMatchingTests = true
        reports.junitXml.required.set(true)
        reports.junitXml.outputLocation.set(new File(selected.xml))
        reports.html.outputLocation.set(new File(selected.xml + '-html'))
        binaryResultsDirectory.set(new File(selected.xml + '-binary'))
        outputs.upToDateWhen { false }
%s      }
    }
  }
}
''' % (', '.join("'" + part + "'" for part in selection_chunks(base64.b64encode(json.dumps(spec).encode()).decode())),
       # Isolated replay: one JVM per class, so a suite left blocked by another cannot starve it.
       '        forkEvery = 1L\n' if isolated else '')


ISOLATED_RETRY_LIMIT = 12  # Beyond this, a red run is systemic breakage, never runner load.


def failed_suites(directory):
    """Suites whose XML records a failure or error (load-sensitive Compose timeouts on CI)."""
    failed = {}
    for path in sorted(Path(directory).rglob('TEST-*.xml')):
        root = ET.parse(path).getroot()
        for suite in ([root] if root.tag == 'testsuite' else list(root.iter('testsuite'))):
            if int(suite.get('failures', '0')) or int(suite.get('errors', '0')) or any(
                    c.find(k) is not None for c in suite.findall('testcase') for k in ('failure', 'error')):
                failed[suite.get('name', '')] = path
    return failed


def stalled_or_missing(tasks, output):
    """After an interrupted run: the test left running (replayed alone) and the suites never reached (rerun)."""
    observation = output / 'observer' / 'result.json'
    active = json.loads(observation.read_text()).get('unfinishedTests', []) if observation.exists() else []
    stalled, missing = {}, {}
    for task, names in tasks.items():
        present = set()
        directory = result_dir(output, task)
        for path in sorted(Path(directory).rglob('TEST-*.xml')) if directory.exists() else []:
            root = ET.parse(path).getroot()
            present.update(suite.get('name', '') for suite in ([root] if root.tag == 'testsuite' else root.iter('testsuite')))
        hung = {item['test'].split('#', 1)[0] for item in active if item.get('task') == task} & set(names)
        if hung:
            stalled[task] = sorted(hung)
        rest = [name for name in names if name not in present and name not in hung]
        if rest:
            missing[task] = rest
    return stalled, missing


def isolate_failures(tasks, output):
    """Move first-pass failing XML aside (kept as evidence) and return the exact classes to replay alone."""
    retry, kept = {}, output / 'first-attempt-failures'
    for task in tasks:
        for name, path in failed_suites(result_dir(output, task)).items():
            if not name:
                raise ValueError('Unnamed failing suite')
            target = kept / task.strip(':').replace(':', '/') / path.name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.move(str(path), str(target))
            retry.setdefault(task, []).append(name)
    return retry


def verify(tasks, output, reused, retried=None):
    evidence = {}
    for task, names in tasks.items():
        expected = set(names) - (set(reused) if task == ':app-ui:testDebugUnitTest' else set())
        actual = xml_suites(result_dir(output, task))
        for replay in ([retried] if isinstance(retried, dict) else retried or []):
            if task not in replay:
                continue
            again = xml_suites(result_dir(replay['output'], task))
            if set(again) != set(replay[task]) or set(again) & set(actual):
                raise ValueError('Isolated replay does not match first-pass failures for ' + task)
            actual.update(again)
        if set(actual) != expected:
            raise ValueError('Missing or unexpected targeted suites for ' + task + ': ' + repr(sorted(set(actual) ^ expected)))
        evidence[task] = {name: (actual.get(name) or reused[name]) for name in names}
    return evidence


def git(root, *args):
    return subprocess.check_output(['git', '-C', str(root), *args])


def include_required_sources(paths, required, universe, read):
    """Keep explicitly required, unchanged regressions in the same exact-source receipt."""
    result = set(paths)
    tracked = set(universe)
    for path in required:
        if path not in tracked or path.startswith('/') or '..' in Path(path).parts or not re.fullmatch(
                r'[A-Za-z0-9_-]+/src/test/[A-Za-z0-9_./-]+\.kt', path):
            raise ValueError('Required regression must be an exact tracked test source')
        if not kotlin_classes(read(path)):
            raise ValueError('Required regression has no concrete JUnit owner')
        result.add(path)
    return sorted(result)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base', required=True)
    parser.add_argument('--root', type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--sdk-xml', type=Path)
    parser.add_argument('--sdk-observation', type=Path)
    parser.add_argument('--include-test-source', action='append', default=[])
    parser.add_argument('--run', action='store_true')
    args = parser.parse_args(argv)
    args.root = args.root.resolve()
    if not SHA.fullmatch(args.base):
        parser.error('--base must be an immutable 40-character SHA')
    if bool(args.sdk_xml) != bool(args.sdk_observation):
        parser.error('--sdk-xml and --sdk-observation are required together')
    head = git(args.root, 'rev-parse', 'HEAD').decode().strip()
    if not SHA.fullmatch(head) or os.environ.get('GITHUB_SHA', head) != head:
        raise ValueError('Checked out source differs from run SHA')
    subprocess.run(['git', '-C', str(args.root), 'merge-base', '--is-ancestor', args.base, head], check=True)
    paths = git(args.root, 'diff', '--name-only', '-z', '--diff-filter=ACMR', args.base, head).decode().split('\0')
    universe = git(args.root, 'ls-tree', '-r', '--name-only', '-z', head).decode().split('\0')
    read = lambda path: git(args.root, 'show', head + ':' + path).decode()
    paths = include_required_sources(paths, args.include_test_source, universe, read)
    tasks = discover(paths, read, universe)
    identity = dict(sourceCommit=head, runId=os.environ.get('GITHUB_RUN_ID'), runAttempt=os.environ.get('GITHUB_RUN_ATTEMPT'))
    reused = sdk_proof(args.sdk_xml, args.sdk_observation, identity) if args.sdk_xml else {}
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=False)  # Fresh evidence only; never accept stale XML.
    if reused:
        shutil.copytree(args.sdk_xml, output / 'sdk-evidence')
        shutil.copy2(args.sdk_observation, output / 'sdk-observation.json')
        reused = xml_suites(output / 'sdk-evidence')
    remaining = {task: [n for n in names if task != ':app-ui:testDebugUnitTest' or n not in reused]
                 for task, names in tasks.items()}
    remaining = {t: names for t, names in remaining.items() if names}
    script = output / 'selection.gradle'
    script.write_text(init_script(remaining, output))
    command = [sys.executable, str(args.root / 'tools/ci_gradle_watch.py'), '--mode', 'targeted',
               '--output', str(output / 'observer'), '--', str(args.root / 'gradlew'), *remaining,
               '-I', str(args.root / 'tools/ci-test-observer.gradle'), '-I', str(script),
               '-PrequireSamsungSdk=true', '--continue', '--dependency-verification=strict',
               '--no-daemon', '--no-build-cache', '--console=plain']
    report = dict(scope='v11-targeted', gateComplete=False, base=args.base, **identity,
                  requiredTestSources=sorted(set(args.include_test_source)),
                  tasks=tasks, remaining=remaining, reused={n: reused[n] for n in reused if n in tasks.get(':app-ui:testDebugUnitTest', [])},
                  command=command if remaining else [], status='planned')
    receipt = output / 'result.json'
    receipt.write_text(json.dumps(report, indent=2) + '\n')
    if args.run:
        try:
            retried = None
            if remaining and subprocess.run(command, cwd=args.root).returncode != 0:
                # Same assertions, replayed once alone in a fresh Gradle/JVM: a real defect fails twice.
                retry = isolate_failures(remaining, output)
                stalled, missing = stalled_or_missing(remaining, output)
                for task, names in stalled.items():
                    retry.setdefault(task, []).extend(name for name in names if name not in retry.get(task, []))
                # A failing suite moved aside is replayed alone, never also counted as unreached.
                missing = {task: rest for task, names in missing.items()
                           if (rest := [n for n in names if n not in retry.get(task, [])])}
                count = sum(len(v) for v in retry.values())
                if count > ISOLATED_RETRY_LIMIT or not (count or missing):
                    raise RuntimeError('Targeted regressions failed without isolatable suites or beyond the retry limit: %d' % count)
                report['firstAttemptFailures'] = retry
                if missing:
                    report['interruptedBeforeSuites'] = missing
                receipt.write_text(json.dumps(report, indent=2) + '\n')
                retried = []
                for label, selection, isolated in (('isolated-retry', retry, True), ('interrupted-rest', missing, False)):
                    if not selection:
                        continue
                    again = output / label
                    again.mkdir()
                    (again / 'selection.gradle').write_text(init_script(selection, again, isolated=isolated))
                    replay = [str(again / 'observer') if part == str(output / 'observer') else
                              str(again / 'selection.gradle') if part == str(script) else part for part in command]
                    replay[replay.index('--') + 2:replay.index('--') + 2 + len(remaining)] = list(selection)
                    subprocess.run(replay, cwd=args.root, check=True)
                    retried.append(dict(selection, output=again))
            report['evidence'] = verify(tasks, output, reused, retried)
            report['status'] = 'success'
        except Exception:
            report['status'] = 'failed'
            raise
        finally:
            receipt.write_text(json.dumps(report, indent=2) + '\n')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
