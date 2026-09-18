"""Inspect this beta's native bytes and ZIP alignment; does not execute SQLCipher."""
from pathlib import Path
import hashlib
import json
import os
import struct
import subprocess
import zipfile
import xml.etree.ElementTree as E

root = Path(__file__).resolve().parents[3]
out = Path(__file__).resolve().parent
gate = json.loads((root / 'docs/evidence/current-build/build-result.json').read_text())
assert gate['exit_code'] == 0
assert ':app-ui:assemblePreview' in gate['tasks']
apk = root / 'app-ui/build/outputs/apk/preview/app-ui-preview.apk'
prior = json.loads((root / 'docs/evidence/audit-0.27.1/binary-native-and-signature.json').read_text())
expected = {x['name']: x['sha256'] for x in prior['native_libs']}
metadata = E.parse(root / 'gradle/verification-metadata.xml').getroot()
cache = Path(gate['build_directory']) / 'gradle-home/caches/modules-2/files-2.1'
pinned = []
for group, artifact, version in [('net.zetetic', 'sqlcipher-android', '4.19.0'),
                                  ('androidx.graphics', 'graphics-path', '1.0.1')]:
    files = list((cache/group/artifact/version).rglob(f'{artifact}-{version}.aar'))
    assert len(files) == 1
    aar = files[0]
    digest = hashlib.sha256(aar.read_bytes()).hexdigest()
    component = next(x for x in metadata.findall('.//{*}component')
                     if (x.get('group'), x.get('name'), x.get('version')) == (group, artifact, version))
    record = next(x for x in component.findall('{*}artifact') if x.get('name') == aar.name)
    assert digest in [x.get('value') for x in record.findall('{*}sha256')]
    pinned.append({'coordinate': f'{group}:{artifact}:{version}', 'sha256': digest})
    with zipfile.ZipFile(aar) as z:
        for n in z.namelist():
            if n.startswith('jni/') and n.endswith('.so'):
                expected['lib/' + n.removeprefix('jni/')] = hashlib.sha256(z.read(n)).hexdigest()
libraries = []
with zipfile.ZipFile(apk) as z:
    names = sorted(n for n in z.namelist() if n.endswith('.so'))
    assert set(names) == set(expected)
    licenses = [n for n in z.namelist() if 'sqlcipher' in n.lower() and not n.endswith('.so')]
    for name in names:
        data = z.read(name)
        assert data[:4] == b'\x7fELF'
        endian = '<' if data[5] == 1 else '>'
        is64 = data[4] == 2
        offset = struct.unpack_from(endian + ('Q' if is64 else 'I'), data, 32 if is64 else 28)[0]
        size, count = struct.unpack_from(endian + 'HH', data, 54 if is64 else 42)
        loads, relro, stack = [], [], []
        for i in range(count):
            values = struct.unpack_from(endian + ('IIQQQQQQ' if is64 else 'IIIIIIII'), data, offset+i*size)
            if is64:
                kind, flags, off, virt, phys, filesz, memsz, align = values
            else:
                kind, off, virt, phys, filesz, memsz, flags, align = values
            if kind == 1:
                loads.append({'offset': off, 'virtual_address': virt, 'alignment': align,
                              'memory_size': memsz, 'writable': bool(flags & 2),
                              'aligned_16k': align >= 16384 and (virt-off) % 16384 == 0,
                              'writable_executable': flags & 3 == 3})
            if kind == 0x6474e552:
                relro.append({'virtual_address': virt, 'memory_size': memsz,
                              'end_aligned_16k': (virt+memsz) % 16384 == 0})
            if kind == 0x6474e551:
                stack.append({'executable': bool(flags & 1)})
        # Bionic protects every page touched by RELRO. A raw end not divisible by
        # 16 KiB is safe here only if rounding does not cover any writable bytes
        # outside RELRO. Check actual LOAD ranges, rather than assuming adjacency.
        for region in relro:
            start = region['virtual_address']
            end = start + region['memory_size']
            page_start = start // 16384 * 16384
            page_end = (end + 16383) // 16384 * 16384
            overlaps = []
            for segment in loads:
                if not segment['writable']:
                    continue
                a = segment['virtual_address']
                b = a + segment['memory_size']
                for lo, hi in [(a, min(b, start)), (max(a, end), b)]:
                    if lo < hi and max(lo, page_start) < min(hi, page_end):
                        overlaps.append([max(lo, page_start), min(hi, page_end)])
            region.update({'rounded_start_16k': page_start, 'rounded_end_16k': page_end,
                           'writable_non_relro_overlaps': overlaps,
                           'rounded_protection_safe_for_load_ranges': not overlaps})
        digest = hashlib.sha256(data).hexdigest()
        libraries.append({'name': name, 'sha256': digest,
                          'matches_verified_pinned_aar_bytes': digest == expected[name],
                          'load_segments': loads, 'relro_segments': relro, 'stack_segments': stack})
sdk = Path(os.environ['ANDROID_HOME']) / 'build-tools/36.0.0'
aligned = subprocess.run([str(sdk/'zipalign'), '-c', '-P', '16', '-v', '4', str(apk)], capture_output=True, text=True)
(out/'zipalign.txt').write_text(aligned.stdout + aligned.stderr)
result = {'apk_sha256': hashlib.sha256(apk.read_bytes()).hexdigest(),
          'source_sha256': gate['source_sha256'], 'native_libs': libraries,
          'license_entries': licenses, 'zipalign_exit_code': aligned.returncode,
          'pinned_aar_sha256': prior['pinned_aar_sha256'],
          'verified_native_aars': pinned,
          'native_execution': 'not rerun; historical API35 evidence remains separate'}
result['passed'] = aligned.returncode == 0 and bool(licenses) and all(
    lib['matches_verified_pinned_aar_bytes'] and lib['load_segments'] and
    all(x['aligned_16k'] and not x['writable_executable'] for x in lib['load_segments']) and
    lib['relro_segments'] and all(x['rounded_protection_safe_for_load_ranges'] for x in lib['relro_segments']) and
    lib['stack_segments'] and all(not x['executable'] for x in lib['stack_segments'])
    for lib in libraries)
(out/'binary-native.json').write_text(json.dumps(result, indent=2) + '\n')
print(json.dumps(result, indent=2))
assert result['passed']
