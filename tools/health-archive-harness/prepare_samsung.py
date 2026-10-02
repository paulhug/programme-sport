#!/usr/bin/env python3
"""Extract only the pinned user-supplied AAR. No APK execution, SDK download or license acceptance."""
import hashlib
import io
import os
from pathlib import Path
import sys
import zipfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
source = Path(os.environ['SAMSUNG_SDK_ZIP']).resolve()
out = Path(os.environ.get('SAMSUNG_HARNESS_OUT', '/tmp/programme-sport-samsung-sdk-1.1.0')).resolve()
assert not out.is_relative_to(ROOT), 'Proprietary SDK must remain outside the repository'
assert source.stat().st_size < 8 * 1024 * 1024
archive = source.read_bytes()
assert hashlib.sha256(archive).hexdigest() == '7a51440d840e099769b150c6414365bc43eecb61c01fa5bf6d0e54e09c2b663f', 'Different SDK archive: review provenance/version before use'
with zipfile.ZipFile(io.BytesIO(archive)) as z:
    entry = z.getinfo('1.1.0/libs/samsung-health-data-api-1.1.0.aar')
    assert entry.file_size < 2_000_000
    aar = z.read(entry)
assert hashlib.sha256(aar).hexdigest() == 'f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654'
out.mkdir(parents=True, exist_ok=True)
(out / 'samsung-health-data-api-1.1.0.aar').write_bytes(aar)
with zipfile.ZipFile(io.BytesIO(aar)) as z:
    assert z.getinfo('classes.jar').file_size < 4_000_000
    (out / 'classes.jar').write_bytes(z.read('classes.jar'))
tree = ET.parse(ROOT / 'gradle/verification-metadata.xml')
node = tree.find(".//v:component[@group='com.google.code.gson'][@name='gson'][@version='2.13.2']/v:artifact[@name='gson-2.13.2.jar']/v:sha256", {'v':'https://schema.gradle.org/dependency-verification'})
assert node is not None
dependencies = [
    ('com/google/code/gson/gson/2.13.2/gson-2.13.2.jar', node.attrib['value']),
    ('org/jetbrains/kotlin/kotlin-parcelize-runtime/2.4.20/kotlin-parcelize-runtime-2.4.20.jar',
     'cf8afff9e0901816fa8ba703c1ef66d8d8f1d31a9c4ee411c2f64b2fee69106c'),
]
for path, expected in dependencies:
    target = out / path.rsplit('/', 1)[1]
    if '--fetch-deps' in sys.argv and not target.exists():
        import urllib.request
        payload = urllib.request.urlopen('https://repo.maven.apache.org/maven2/' + path, timeout=30).read(2_000_001)
        assert len(payload) <= 2_000_000
        assert hashlib.sha256(payload).hexdigest() == expected
        target.write_bytes(payload)
    assert target.exists(), 'Run prepare_samsung.py --fetch-deps once to obtain pinned Maven dependencies'
    assert hashlib.sha256(target.read_bytes()).hexdigest() == expected
print('Supplied Samsung 1.1.0 archive/AAR and Maven dependencies pinned. No device claim.')
