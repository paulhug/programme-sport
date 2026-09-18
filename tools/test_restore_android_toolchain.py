import hashlib
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET
from zipfile import ZipFile, ZipInfo

from restore_android_toolchain import extract, verify, sdk_descriptor


class ToolchainRestoreTest(unittest.TestCase):
    def test_checksum_mismatch_preserves_the_archive(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / 'tool.zip'
            path.write_bytes(b'wrong archive')
            with self.assertRaises(ValueError):
                verify(path, 'sha256', '0' * 64)
            self.assertEqual(b'wrong archive', path.read_bytes())
            verify(path, 'sha256', hashlib.sha256(path.read_bytes()).hexdigest())

    def test_path_traversal_and_symlinks_are_rejected_before_extraction(self):
        for name, mode in [('tool/../../outside', 0o100644), ('tool/link', 0o120777)]:
            with self.subTest(name=name), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                archive = root / 'tool.zip'
                info = ZipInfo(name)
                info.external_attr = mode << 16
                with ZipFile(archive, 'w') as zipped:
                    zipped.writestr(info, 'test')
                target = root / 'out'
                target.mkdir()
                with self.assertRaises(ValueError):
                    extract(archive, target)
                self.assertEqual([], list(target.iterdir()))
                self.assertFalse((root / 'outside').exists())

    def test_zip_executable_mode_is_preserved(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            archive = root / 'tool.zip'
            info = ZipInfo('tool/bin/run')
            info.external_attr = 0o100755 << 16
            with ZipFile(archive, 'w') as zipped:
                zipped.writestr(info, 'test')
            target = root / 'out'
            target.mkdir()
            tool = extract(archive, target)
            self.assertEqual('test', (tool / 'bin/run').read_text())
            self.assertEqual(0o755, (tool / 'bin/run').stat().st_mode & 0o777)

    def test_multiple_roots_cannot_be_promoted_as_a_tool(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            archive = root / 'tool.zip'
            with ZipFile(archive, 'w') as zipped:
                zipped.writestr('one/file', 'test')
                zipped.writestr('two/file', 'test')
            target = root / 'out'
            target.mkdir()
            with self.assertRaises(ValueError):
                extract(archive, target)

    def test_sdk_descriptor_keeps_revision_and_license_without_accepting_it(self):
        repository = ET.fromstring('''<repository>
            <license id="android-sdk-license">Official terms</license>
            <remotePackage path="platform-tools"><revision><major>37</major></revision>
            <uses-license ref="android-sdk-license"/><archives/><channelRef ref="channel-0"/>
            </remotePackage></repository>''')
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            sdk_descriptor(repository, 'platform-tools', root)
            result = ET.parse(root / 'package.xml').getroot()
            self.assertEqual('Official terms', result.findtext('license'))
            self.assertEqual('37', result.findtext('localPackage/revision/major'))
            self.assertIsNone(result.find('localPackage/archives'))
            self.assertFalse((root / 'licenses').exists())
            self.assertIsNotNone(repository.find('remotePackage/archives'))


if __name__ == '__main__':
    unittest.main()
