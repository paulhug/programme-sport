#!/usr/bin/env python3
"""Fail closed on private paths and credential patterns in staged/reachable blobs.

Reports paths and rule names only, never matching values. Heuristics supplement
human review; a clean result cannot establish the absence of every possible secret.
"""
import argparse
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import re
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]
RULES = {
    'private-key': rb'-----BEGIN (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----',
    'service-token': rb'(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{35,}|(?:AKIA|ASIA)[A-Z0-9]{16}|AIza[A-Za-z0-9_-]{35}|xox[baprs]-[A-Za-z0-9-]{20,})',
    'credential-literal': rb'''(?i)(?:storePassword|keyPassword|client[_-]?secret|api[_-]?key|access[_-]?token|refresh[_-]?token|password)\s*["']?\s*[:=]\s*["']([^"'\r\n]{6,})["']''',
    'credential-url': rb'https?://[^\s/:"<>]+:[^\s/@"<>]+@',
}

def git(*args, cwd=ROOT):
    return subprocess.check_output(['git', *args], cwd=cwd)

def private_path(name):
    p = PurePosixPath(name)
    return (p.name in {'local.properties', 'signing.properties', 'keystore.properties', 'google-services.json'}
            or (p.name.startswith('.env') and p.name != '.env.example')
            or p.suffix.lower() in {'.jks', '.keystore', '.p12', '.pfx', '.pem', '.key', '.apk', '.aab', '.apks', '.psbackup', '.db', '.sqlite', '.sqlite3', '.bundle'}
            or p.name.startswith(('credentials', 'service-account', 'secrets.'))
            or any(x in {'private', 'secrets', '.gradle', '.kotlin', 'build'} for x in p.parts)
            or name.startswith('docs/handoff-support/'))

def scan_content(data, label, allow, depth=0):
    findings = []
    for rule, expression in RULES.items():
        for match in re.finditer(expression, data):
            key = (label, rule, hashlib.sha256(match.group()).hexdigest())
            if key not in allow:
                findings.append({'path': label, 'rule': rule})
    if data.startswith(b'PK\x03\x04'):
        if depth >= 3:
            return findings + [{'path': label, 'rule': 'archive-depth'}]
        try:
            with zipfile.ZipFile(io.BytesIO(data)) as archive:
                if sum(x.file_size for x in archive.infolist()) > 100_000_000:
                    return findings + [{'path': label, 'rule': 'archive-too-large'}]
                for entry in archive.infolist():
                    if entry.is_dir():
                        continue
                    child = label + '::' + entry.filename
                    if private_path(entry.filename):
                        findings.append({'path': child, 'rule': 'private-path'})
                    findings += scan_content(archive.read(entry), child, allow, depth + 1)
        except (zipfile.BadZipFile, RuntimeError):
            findings.append({'path': label, 'rule': 'unreadable-archive'})
    return findings

def allowed_fixtures():
    path = ROOT / 'tools/secret-test-fixtures.json'
    if not path.exists():
        return set()
    return {(x['path'], x['rule'], x['match_sha256']) for x in json.loads(path.read_text())}

def inventory(history=False, cwd=ROOT):
    if not history:
        records = git('ls-files', '--stage', '-z', cwd=cwd).split(b'\0')
        return {(r.split(b'\t', 1)[1].decode(), r.split()[1].decode()) for r in records if r}
    result = set()
    for commit in git('rev-list', '--all', cwd=cwd).decode().splitlines():
        for record in git('ls-tree', '-r', '-z', commit, cwd=cwd).split(b'\0'):
            if not record:
                continue
            meta, name = record.split(b'\t', 1)
            mode, kind, sha = meta.split()
            if kind != b'blob':
                raise ValueError('Submodules require a separate audit')
            result.add((name.decode(), sha.decode()))
    return result

def audit(history=False, cwd=ROOT, allow=None):
    allow = allowed_fixtures() if allow is None else allow
    entries = inventory(history, cwd)
    findings = []
    for name, sha in sorted(entries):
        if private_path(name):
            findings.append({'path': name, 'rule': 'private-path'})
        findings += scan_content(git('cat-file', 'blob', sha, cwd=cwd), name, allow)
    return {'scope': 'reachable-history' if history else 'index',
            'path_blob_pairs': len(entries), 'findings': findings}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--history', action='store_true')
    parser.add_argument('--output', type=Path)
    args = parser.parse_args()
    report = audit(args.history)
    output = json.dumps(report, indent=2) + '\n'
    print(output, end='')
    if args.output:
        args.output.write_text(output)
    raise SystemExit(bool(report['findings']))

if __name__ == '__main__':
    main()
