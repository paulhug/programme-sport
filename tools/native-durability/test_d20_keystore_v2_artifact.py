"""Synthetic parser refusals only; positive fixture is not an APK qualification."""
from collections import Counter
import importlib.util
from pathlib import Path
import sys
from types import SimpleNamespace
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parent


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    value = importlib.util.module_from_spec(spec)
    sys.modules[name] = value
    spec.loader.exec_module(value)
    return value


gate = load('keyinfo_artifact_gate', ROOT / 'verify-d20-keystore-v2-artifact.py')
d20 = load('keyinfo_test_d20', ROOT / 'd20_upgrade.py')


class KeyInfoPackagingPolicyTest(unittest.TestCase):
    def setUp(self):
        self.counts = Counter({gate.descriptor(name): 1 for name in gate.REQUIRED})
        self.codes = {name: '.class public final ' + gate.descriptor(name) + '\n' for name in gate.REQUIRED}
        fields = {'SUITE': gate.SUITE, 'METHOD': gate.METHOD,
                  'OPT_IN': 'nativeD20KeystoreSecurityFixture', 'CONTRACT': gate.CONTRACT,
                  'RUN_ARGUMENT': 'nativeKeystoreSecurityRun'}
        self.codes[gate.POLICY] += ''.join('.field public static final ' + k +
            ':Ljava/lang/String; = "' + v + '"\n' for k, v in fields.items())
        self.codes[gate.SUITE] += '.method public final ' + gate.METHOD + '()V\n' + \
            '    .annotation runtime Lorg/junit/Test;\n    .end annotation\n' + \
            '    invoke-static {v0, v1, v2}, Lcom/programmesport/adaptive/NativeD20FixtureKt;->requireNativeD20Fixture$default(ZILjava/lang/Object;)V\n' + \
            ''.join('    const-string v1, "' + value + '"\n' for value in
                    ('native_keystore_security', gate.CONTRACT, 'observation_completed', 'levels', 'details')) + \
            '    return-void\n.end method\n'
        self.codes[gate.POLICY + '$Detail'] += ''.join('.field public static final ' + name + ':' +
            gate.descriptor(gate.POLICY + '$Detail') + '\n' for name in
            ('SECURITY_LEVEL_TRUSTED_ENVIRONMENT', 'SECURITY_LEVEL_STRONGBOX',
             'SECURITY_LEVEL_UNKNOWN_SECURE', 'SECURITY_LEVEL_SOFTWARE', 'SECURITY_LEVEL_UNKNOWN',
             'LEGACY_INSIDE_SECURE_HARDWARE_TRUE', 'LEGACY_INSIDE_SECURE_HARDWARE_FALSE',
             'ALIAS_ABSENT', 'KEYINFO_ALIAS_MISMATCH'))

    def verify(self):
        return gate.verify_keyinfo_code(self.counts, self.codes, d20.constants)

    def test_synthetic_v2_shape_accepted_without_claiming_an_apk_or_hardware(self):
        self.verify()

    def test_names_only_in_strings_cannot_replace_class_definitions(self):
        self.counts.clear()
        with self.assertRaisesRegex(ValueError, 'CLASS_DEFINITIONS'):
            self.verify()

    def test_duplicate_policy_across_dex_refused(self):
        self.counts[gate.descriptor(gate.POLICY)] = 2
        with self.assertRaisesRegex(ValueError, 'CLASS_DEFINITIONS'):
            self.verify()

    def test_unrelated_disassembled_class_refused(self):
        self.codes[gate.SUITE] = self.codes[gate.SUITE].replace(gate.descriptor(gate.SUITE), 'Lother/Class;')
        with self.assertRaisesRegex(ValueError, 'CLASS_DEFINITION_MISSING'):
            self.verify()

    def test_v1_policy_refused_even_when_class_exists(self):
        self.codes[gate.POLICY] = self.codes[gate.POLICY].replace(gate.CONTRACT, 'existing-production-keyinfo-v1')
        with self.assertRaisesRegex(ValueError, 'POLICY_CONSTANTS'):
            self.verify()

    def test_renamed_method_refused(self):
        self.codes[gate.SUITE] = self.codes[gate.SUITE].replace(gate.METHOD + '()V', 'unrelated()V')
        with self.assertRaisesRegex(ValueError, 'METHOD_MISSING'):
            self.verify()

    def test_missing_junit_annotation_refused(self):
        self.codes[gate.SUITE] = self.codes[gate.SUITE].replace('Lorg/junit/Test;', 'Lother/Annotation;')
        with self.assertRaisesRegex(ValueError, 'NOT_JUNIT'):
            self.verify()

    def test_junit_name_as_string_is_not_annotation(self):
        self.codes[gate.SUITE] = self.codes[gate.SUITE].replace(
            '.annotation runtime Lorg/junit/Test;\n    .end annotation',
            'const-string v1, "Lorg/junit/Test;"')
        with self.assertRaisesRegex(ValueError, 'NOT_JUNIT'):
            self.verify()

    def test_missing_native_admission_refused(self):
        self.codes[gate.SUITE] = self.codes[gate.SUITE].replace('requireNativeD20Fixture$default', 'unrelated')
        with self.assertRaisesRegex(ValueError, 'GUARD_MISSING'):
            self.verify()

    def test_native_guard_homonym_in_another_package_refused(self):
        self.codes[gate.SUITE] = self.codes[gate.SUITE].replace(
            'Lcom/programmesport/adaptive/NativeD20FixtureKt;', 'Lunrelated/NativeD20FixtureKt;')
        with self.assertRaisesRegex(ValueError, 'GUARD_MISSING'):
            self.verify()

    def test_v1_receipt_without_details_refused(self):
        self.codes[gate.SUITE] = self.codes[gate.SUITE].replace('"details"', '"unrelated"')
        with self.assertRaisesRegex(ValueError, 'RECEIPT_FIELD'):
            self.verify()

    def test_missing_unknown_secure_detail_refused(self):
        self.codes[gate.POLICY + '$Detail'] = self.codes[gate.POLICY + '$Detail'].replace(
            'SECURITY_LEVEL_UNKNOWN_SECURE:', 'UNRELATED:')
        with self.assertRaisesRegex(ValueError, 'ENUM_INCOMPLETE'):
            self.verify()


class NativeCollectorsPackagingTest(unittest.TestCase):
    """Synthetic smali shapes only. No generated or inspected real APK."""
    def setUp(self):
        self.counts = Counter({gate.descriptor(row[0]): 1 for row in gate.COLLECTORS})
        self.codes = {}
        for name, method, setup, opt_in, contract, run, receipt in gate.COLLECTORS:
            def body(method_name, annotation, guarded):
                text = '.method public final ' + method_name + '()V\n' + \
                    '    .annotation runtime Lorg/junit/' + annotation + ';\n    .end annotation\n'
                if guarded:
                    text += '    invoke-static {v0}, Lcom/programmesport/adaptive/NativeD20FixtureKt;->requireNativeD20Fixture(Z)V\n'
                    text += ''.join('    const-string v1, "' + x + '"\n' for x in (opt_in, contract, run))
                if method_name == method:
                    text += '    const-string v1, "' + receipt + '"\n'
                return text + '    return-void\n.end method\n'
            self.codes[name] = '.class public final ' + gate.descriptor(name) + '\n' + body(method, 'Test', not setup)
            if setup:
                self.codes[name] += body(setup, 'Before', True)

    def verify(self):
        return gate.verify_native_collectors(self.counts, self.codes)

    def test_three_synthetic_definitions_do_not_claim_device_admission(self):
        self.assertEqual([x[0] + '#' + x[1] for x in gate.COLLECTORS], self.verify())

    def test_name_reference_and_duplicate_definition_rejected_for_each_collector(self):
        for name, *_ in gate.COLLECTORS:
            for count in (0, 2):
                with self.subTest(name=name, count=count):
                    self.counts[gate.descriptor(name)] = count
                    with self.assertRaisesRegex(ValueError, 'CLASS_DEFINITIONS'):
                        self.verify()
                    self.counts[gate.descriptor(name)] = 1

    def test_renamed_method_or_junit_annotation_cannot_pass(self):
        for name, method, *_ in gate.COLLECTORS:
            original = self.codes[name]
            for old, new in [(method + '()V', 'renamed()V'), ('Lorg/junit/Test;', 'Lother/Test;'),
                             ('.method public final', '.method private final')]:
                with self.subTest(name=name, change=old):
                    self.codes[name] = original.replace(old, new)
                    with self.assertRaises(ValueError):
                        self.verify()
            self.codes[name] = original

    def test_guard_in_unannotated_setup_or_wrong_class_is_refused(self):
        for name, _, setup, *_ in gate.COLLECTORS:
            original = self.codes[name]
            substitutions = [('NativeD20FixtureKt;->requireNativeD20Fixture', 'OtherKt;->requireNativeD20Fixture')]
            if setup:
                substitutions.append(('Lorg/junit/Before;', 'Lother/Before;'))
            for old, new in substitutions:
                self.codes[name] = original.replace(old, new)
                with self.subTest(name=name, change=old), self.assertRaises(ValueError):
                    self.verify()
            self.codes[name] = original

    def test_opt_in_and_receipt_literal_must_belong_to_the_right_method(self):
        for name, _, _, _, contract, _, receipt in gate.COLLECTORS:
            original = self.codes[name]
            for literal in (contract, receipt):
                self.codes[name] = original.replace('"' + literal + '"', '"SYNTHETIC-unrelated"')
                with self.subTest(name=name, literal=literal), self.assertRaises(ValueError):
                    self.verify()
            self.codes[name] = original


class ExactD20IdentityTest(unittest.TestCase):
    def setUp(self):
        self.source = 'a' * 40
        self.fields = dict(SOURCE_REVISION=self.source, D20_SOURCE_REVISION=self.source,
            BUILD_TYPE='d20', APPLICATION_ID=d20.TEST, D20_ISOLATED_FIXTURE=True,
            PRIVATE_RECIPE=True, SAMSUNG_HEALTH_SDK=True)
        self.xml = ('<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
            'package="' + d20.TEST + '"><application/><instrumentation '
            'android:name="androidx.test.runner.AndroidJUnitRunner" android:targetPackage="' +
            d20.APP + '"/></manifest>')
        self.signature = ('Verified using v2 scheme (APK Signature Scheme v2): true\n'
            'Number of signers: 1\nSigner #1 certificate SHA-256 digest: ' + d20.CERT_SHA256 + '\n')
        self.inspector = SimpleNamespace(java=Path('java'), signer=Path('signer'),
            audit=SimpleNamespace(zip_layout=lambda path: (True, None)),
            _run=lambda args: self.signature, _analyze=self.analyze)

    def analyze(self, path, *args):
        if args[:2] == ('manifest', 'print'):
            return self.xml
        code = '.class public final ' + gate.descriptor(gate.PREFIX + 'test.BuildConfig') + '\n'
        for key, value in self.fields.items():
            raw = ('true' if value else 'false') if isinstance(value, bool) else '"' + value + '"'
            kind = 'Z' if isinstance(value, bool) else 'Ljava/lang/String;'
            code += '.field public static final ' + key + ':' + kind + ' = ' + raw + '\n'
        return code

    def verify(self):
        with patch.object(gate, 'digest', return_value='d' * 64):
            return gate.inspect_identity(d20, self.inspector, Path('synthetic.apk'), 'test', self.source)

    def test_exact_d20_test_identity_shape(self):
        self.assertEqual(self.source, self.verify()['source'])

    def test_generic_source_mismatch_refused_even_when_d20_stamp_matches(self):
        self.fields['SOURCE_REVISION'] = 'b' * 40
        with self.assertRaisesRegex(ValueError, 'COMPILED_SOURCE'):
            self.verify()

    def test_d20_source_mismatch_refused_even_when_generic_stamp_matches(self):
        self.fields['D20_SOURCE_REVISION'] = 'b' * 40
        with self.assertRaisesRegex(ValueError, 'COMPILED_SOURCE'):
            self.verify()

    def test_debug_cannot_be_used_as_d20(self):
        self.fields['BUILD_TYPE'] = 'debug'
        with self.assertRaisesRegex(ValueError, 'D20_PROFILE'):
            self.verify()

    def test_nonprivate_profile_refused(self):
        self.fields['PRIVATE_RECIPE'] = False
        with self.assertRaisesRegex(ValueError, 'D20_PROFILE'):
            self.verify()

    def test_wrong_target_uid_package_refused(self):
        self.xml = self.xml.replace('targetPackage="' + d20.APP + '"', 'targetPackage="personal.package"')
        with self.assertRaisesRegex(ValueError, 'D20_RUNNER'):
            self.verify()

    def test_wrong_certificate_refused(self):
        self.signature = self.signature.replace(d20.CERT_SHA256, '1' * 64)
        with self.assertRaisesRegex(ValueError, 'SIGNER_DIFFERS'):
            self.verify()

    def test_shared_uid_refused(self):
        self.xml = self.xml.replace('package="' + d20.TEST + '"',
            'package="' + d20.TEST + '" android:sharedUserId="shared"')
        with self.assertRaisesRegex(ValueError, 'SHARED_UID'):
            self.verify()


if __name__ == '__main__':
    unittest.main()
