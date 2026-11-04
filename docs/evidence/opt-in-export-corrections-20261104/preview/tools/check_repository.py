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
import struct
import zipfile
import zlib

ROOT = Path(__file__).resolve().parents[1]
RULES = {
    'private-key': rb'-----BEGIN (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----',
    'service-token': rb'(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{35,}|(?:AKIA|ASIA)[A-Z0-9]{16}|AIza[A-Za-z0-9_-]{35}|xox[baprs]-[A-Za-z0-9-]{20,})',
    'credential-literal': rb'''(?i)(?:storePassword|keyPassword|client[_-]?secret|api[_-]?key|access[_-]?token|refresh[_-]?token|password)\s*["']?\s*[:=]\s*["']([^"'\r\n]{6,})["']''',
    'credential-url': rb'https?://[^\s/:"<>]+:[^\s/@"<>]+@',
}

# Historical loss of source evidence, not permission to commit another corrupt archive.
# Only the unreadable-container finding can be waived. Raw credential rules still run.
HISTORICAL_TRUNCATED_ZIP = (
    'docs/design-v2/samsung-health-reference-originals.zip',
    '2e9bd540312c2b9fcf2af884f186275debcec298',
    '1d7f9a940a1b1ad23cb3bad937e55d92dd88b022d33a90b515d0401df1bb87d0',
)
ARCHIVE_BYTES = 100_000_000
ARCHIVE_ENTRIES = 10_000
ZIP_SUFFIXES = {'.zip', '.docx', '.xlsx', '.pptx', '.jar', '.aar'}

def git(*args, cwd=ROOT):
    return subprocess.check_output(['git', '--no-replace-objects', *args], cwd=cwd, stderr=subprocess.PIPE)

def require_complete_history(cwd):
    """Reject local mechanisms which can conceal ancestry or lazily fetch blobs."""
    if git('rev-parse', '--is-shallow-repository', cwd=cwd).strip() != b'false':
        raise ValueError('Shallow history')
    if git('for-each-ref', '--format=%(refname)', 'refs/replace/', cwd=cwd).strip():
        raise ValueError('Replacement history')
    grafts = Path(git('rev-parse', '--git-path', 'info/grafts', cwd=cwd).decode().strip())
    if not grafts.is_absolute():
        grafts = Path(cwd) / grafts
    if grafts.exists() and grafts.read_bytes().strip():
        raise ValueError('Grafted history')
    try:
        partial = git('config', '--get-regexp',
                      r'^(extensions\.partialclone|remote\..*\.(promisor|partialclonefilter))$', cwd=cwd)
    except subprocess.CalledProcessError as error:
        if error.returncode != 1:
            raise
        partial = b''
    for line in partial.decode().splitlines():
        key, _, value = line.partition(' ')
        if not (key.lower().endswith('.promisor') and value.lower() in {'false', 'no', 'off', '0'}):
            raise ValueError('Partial clone')
    # Check every reachable object, including tags pointing directly to trees/blobs.
    # Never use --missing=allow-any or --exclude-promisor-objects here.
    git('rev-list', '--objects', '--all', '--no-object-names', '--missing=error', cwd=cwd)

def scan_truncated_member(data, label, allow):
    """Scan the surviving prefix of the pinned JPEG; missing bytes remain unauditable.

    Used only after both Git blob and content SHA-256 match. Never a generic ZIP repair.
    """
    start = 78
    header = struct.unpack_from('<4s5H3I2H', data, start)
    name_len, extra_len = header[-2:]
    member = data[start + 30:start + 30 + name_len].decode('utf-8')
    compressed = data[start + 30 + name_len + extra_len:]
    prefix = zlib.decompressobj(-15).decompress(compressed, ARCHIVE_BYTES + 1)
    if len(prefix) > ARCHIVE_BYTES:
        return [{'path': label, 'rule': 'archive-too-large'}]
    return scan_content(prefix, label + '::' + member, allow)

def private_path(name):
    p = PurePosixPath(name)
    return (p.name in {'local.properties', 'signing.properties', 'keystore.properties', 'google-services.json'}
            or (p.name.startswith('.env') and p.name != '.env.example')
            or p.suffix.lower() in {'.jks', '.keystore', '.p12', '.pfx', '.pem', '.key', '.apk', '.aab', '.apks', '.psbackup', '.db', '.sqlite', '.sqlite3', '.bundle'}
            or p.name.startswith(('credentials', 'service-account', 'secrets.'))
            or any(x in {'private', 'secrets', '.gradle', '.kotlin', 'build'} for x in p.parts)
            or name.startswith('docs/handoff-support/'))

def scan_content(data, label, allow, depth=0, budget=None):
    budget = {'bytes': ARCHIVE_BYTES, 'entries': ARCHIVE_ENTRIES} if budget is None else budget
    findings = []
    for rule, expression in RULES.items():
        for match in re.finditer(expression, data):
            key = (label, rule, hashlib.sha256(match.group()).hexdigest())
            if key not in allow:
                findings.append({'path': label, 'rule': rule})
    if (data.startswith((b'PK\x03\x04', b'PK\x05\x06', b'PK\x07\x08', b'PK\x01\x02')) or
            PurePosixPath(label).suffix.lower() in ZIP_SUFFIXES or zipfile.is_zipfile(io.BytesIO(data))):
        if depth >= 3:
            return findings + [{'path': label, 'rule': 'archive-depth'}]
        try:
            with zipfile.ZipFile(io.BytesIO(data)) as archive:
                entries = archive.infolist()
                # The repository does not contain self-extracting, multi-disk or ZIP64
                # containers. Unsupported/ambiguous layouts fail rather than hide data.
                end = data.rfind(b'PK\x05\x06', max(0, len(data) - 65557))
                if end < 0 or len(data) - end < 22:
                    raise zipfile.BadZipFile()
                _, disk, central_disk, count_disk, count, central_bytes, central_offset, comment = struct.unpack_from('<4s4H2IH', data, end)
                if (disk or central_disk or count_disk != count or count != len(entries) or
                        end + 22 + comment != len(data) or central_offset != archive.start_dir or
                        central_offset + central_bytes != end or
                        (entries and (not data.startswith(b'PK\x03\x04') or min(x.header_offset for x in entries) != 0)) or
                        (not entries and central_offset != 0)):
                    findings.append({'path': label, 'rule': 'archive-layout'})
                if sum(x.file_size for x in entries) > budget['bytes']:
                    return findings + [{'path': label, 'rule': 'archive-too-large'}]
                if len(entries) > budget['entries']:
                    return findings + [{'path': label, 'rule': 'archive-too-many-entries'}]
                budget['entries'] -= len(entries)
                seen = set()
                for entry in entries:
                    parts = PurePosixPath(entry.filename.replace('\\', '/'))
                    if (parts.is_absolute() or '..' in parts.parts or '\\' in entry.filename or
                            entry.filename != entry.orig_filename or any(ord(c) < 32 for c in entry.filename) or
                            re.match(r'^[A-Za-z]:', entry.filename) or
                            (entry.external_attr >> 16) & 0o170000 == 0o120000):
                        findings.append({'path': label, 'rule': 'unsafe-archive-path'})
                    if entry.filename in seen:
                        findings.append({'path': label, 'rule': 'duplicate-archive-entry'})
                    seen.add(entry.filename)
                    if entry.is_dir():
                        continue
                    child = label + '::' + entry.filename
                    if private_path(entry.filename):
                        findings.append({'path': child, 'rule': 'private-path'})
                    with archive.open(entry) as source:
                        payload = source.read(min(entry.file_size, budget['bytes']) + 1)
                    if len(payload) != entry.file_size or len(payload) > budget['bytes']:
                        return findings + [{'path': child, 'rule': 'archive-too-large'}]
                    budget['bytes'] -= len(payload)
                    findings += scan_content(payload, child, allow, depth + 1, budget)
        except (zipfile.BadZipFile, RuntimeError, EOFError, OSError, NotImplementedError, UnicodeError, struct.error, zlib.error):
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
    require_complete_history(cwd)
    result = set()
    def add_tree(tree):
        for record in git('ls-tree', '-r', '-z', tree, cwd=cwd).split(b'\0'):
            if not record:
                continue
            meta, name = record.split(b'\t', 1)
            mode, kind, sha = meta.split()
            if kind != b'blob':
                raise ValueError('Submodules require a separate audit')
            result.add((name.decode(), sha.decode()))
    for commit in git('rev-list', '--all', cwd=cwd).decode().splitlines():
        add_tree(commit)
    # rev-list without --objects omits non-commit tags. Do not silently lose them.
    for line in git('for-each-ref', '--format=%(refname) %(objectname)', cwd=cwd).decode().splitlines():
        name, sha = line.split(' ', 1)
        peeled = git('rev-parse', sha + '^{}', cwd=cwd).decode().strip()
        kind = git('cat-file', '-t', peeled, cwd=cwd).strip()
        if kind == b'blob':
            result.add((name, peeled))  # Ref label cannot match the historical ZIP path.
        elif kind == b'tree':
            add_tree(peeled)
        elif kind != b'commit':
            raise ValueError('Unsupported reachable ref')
    return result

def audit(history=False, cwd=ROOT, allow=None):
    allow = allowed_fixtures() if allow is None else allow
    complete = True
    findings = []
    try:
        entries = inventory(history, cwd)
        if history and git('rev-parse', '--is-shallow-repository', cwd=cwd).strip() == b'true':
            complete = False
            findings.append({'path': '<repository>', 'rule': 'history-incomplete'})
    except (subprocess.CalledProcessError, ValueError):
        complete = False
        findings.append({'path': '<repository>', 'rule': 'history-incomplete' if history else 'index-incomplete'})
        entries = inventory(False, cwd)  # Still scan present data, never claim historical success.
    # Even --history must fail if the exact exceptional blob is still at HEAD or in the index.
    current = inventory(False, cwd)
    current |= {(name.decode(), meta.split()[2].decode()) for record in
                git('ls-tree', '-r', '-z', 'HEAD', cwd=cwd).split(b'\0') if record
                for meta, name in [record.split(b'\t', 1)]}
    exceptions = []
    for name, sha in sorted(entries):
        if private_path(name):
            findings.append({'path': name, 'rule': 'private-path'})
        try:
            data = git('cat-file', 'blob', sha, cwd=cwd)
        except subprocess.CalledProcessError:
            complete = False
            findings.append({'path': name, 'rule': 'blob-unavailable'})
            continue
        scanned = scan_content(data, name, allow)
        if (history and (name, sha) not in current and
                (name, sha, hashlib.sha256(data).hexdigest()) == HISTORICAL_TRUNCATED_ZIP):
            scanned = [f for f in scanned if f != {'path': name, 'rule': 'unreadable-archive'}]
            scanned += scan_truncated_member(data, name, allow)
            exceptions.append({'path': name, 'blob': sha, 'rule': 'unreadable-archive',
                               'limit': 'Raw bytes and surviving JPEG prefix scanned; missing member bytes remain unauditable.'})
        findings += scanned
    return {'scope': 'reachable-history' if history else 'index',
            'complete': complete, 'path_blob_pairs': len(entries), 'findings': findings,
            'historical_exceptions': exceptions}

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
