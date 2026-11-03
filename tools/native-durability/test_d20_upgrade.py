"""Offline policy counterexamples. No device, package manager, ADB, installation or keys."""
from dataclasses import replace
import unittest

import d20_upgrade as d

SOURCE = "a" * 40


def xml(role, source, document=False, extra=""):
    package = d.APP if role == "app" else d.TEST
    stamp = (f'<meta-data android:name="com.programmesport.d20.kind" android:value="isolated-v1"/>'
        f'<meta-data android:name="com.programmesport.d20.source" android:value="{source}"/>') if role == "app" else ""
    providers = "".join(f'<provider android:name="Provider{i}" android:authorities="{authority}" android:exported="false"/>'
        for i, authority in enumerate(sorted(d.APP_AUTHORITIES))) if role == "app" else ""
    if document:
        providers += f'<provider android:name="{d.DOCUMENT_CLASS}" android:authorities="{d.DOCUMENT_AUTHORITY}" android:exported="true"><meta-data android:name="com.programmesport.d20.documents" android:value="isolated-documents-v1"/></provider>'
    instrumentation = f'<instrumentation android:name="androidx.test.runner.AndroidJUnitRunner" android:targetPackage="{d.APP}"/>' if role == "test" else ""
    return f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{package}"><uses-permission android:name="android.permission.INTERNET"/><application android:allowBackup="false" android:debuggable="true">{stamp}{providers}{extra}</application>{instrumentation}</manifest>'


def pair(source, old=False):
    result = []
    for role in ("app", "test"):
        fields = {"SOURCE_REVISION": source, "D20_SOURCE_REVISION": source, "PRIVATE_RECIPE": True,
            "APPLICATION_ID": d.APP if role == "app" else d.TEST, "BUILD_TYPE": "d20", "D20_ISOLATED_FIXTURE": True}
        digest = (d.OLD_APP_SHA256 if role == "app" else d.OLD_TEST_SHA256) if old else ("a" if role == "app" else "b") * 64
        result.append(d.artifact(role, digest, d.CERT_SHA256, xml(role, source, document=role == "test" and not old), fields,
            (("Lcom/programmesport/LocalDatabase_Impl;", "c" * 64),) if role == "app" else ()))
    return result


class UpgradePolicyTest(unittest.TestCase):
    def setUp(self):
        self.artifacts = pair(d.OLD_SOURCE, old=True) + pair(SOURCE)

    def reject(self, index, expected, **changes):
        artifacts = self.artifacts.copy()
        artifacts[index] = replace(artifacts[index], **changes)
        with self.assertRaisesRegex(ValueError, expected):
            d.validate(*artifacts, SOURCE)

    def test_reviewed_provider_addition_is_admitted(self):
        d.validate(*self.artifacts, SOURCE)

    def test_old_app_bytes_are_pinned_in_code(self):
        self.reject(0, "PINNED_OLD_APK_BYTES_DIFFER", sha256="1" * 64)

    def test_old_runner_bytes_are_pinned_in_code(self):
        self.reject(1, "PINNED_OLD_APK_BYTES_DIFFER", sha256="1" * 64)

    def test_unchanged_old_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*self.artifacts, d.OLD_SOURCE)

    def test_personal_package_cannot_be_targeted(self):
        self.reject(2, "FIXED_D20_PACKAGES_REQUIRED", package="com.programmesport.adaptive.debug")

    def test_personal_runner_cannot_be_targeted(self):
        self.reject(3, "FIXED_D20_PACKAGES_REQUIRED", package="com.programmesport.adaptive.debug.test")

    def test_new_certificate_refused(self):
        self.reject(2, "PINNED_DEBUG_CERTIFICATE_DIFFERS", certificate="d" * 64)

    def test_shared_uid_refused(self):
        self.reject(3, "SHARED_UID_FORBIDDEN", shared_uid="android.uid.shared")

    def test_runner_source_must_match_app_and_reviewed_source(self):
        self.reject(3, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source="f" * 40)

    def test_instrumentation_argument_cannot_substitute_isolation(self):
        self.reject(2, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", isolated=False)

    def test_compiled_runner_application_id_required(self):
        self.reject(3, "COMPILED_APPLICATION_ID_DIFFERS", application_id=None)

    def test_runner_private_recipe_required(self):
        self.reject(3, "PRIVATE_MANIFEST_STAMP_DIFFERS", private_recipe=False)

    def test_manifest_source_must_match_actual_dex(self):
        self.reject(2, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source="f" * 40)

    def test_android_backup_cannot_be_enabled(self):
        self.reject(2, "APP_ISOLATION_FLAGS_DIFFER", allow_backup=True)

    def test_instrumentation_personal_target_refused(self):
        self.reject(3, "INSTRUMENTATION_TARGET_DIFFERS", instrumentation=(("androidx.test.runner.AndroidJUnitRunner", "com.programmesport.adaptive.debug"),))

    def test_main_provider_authority_collision_refused(self):
        self.reject(2, "APP_PROVIDER_SURFACE_DIFFERS", providers=self.artifacts[2].providers + (self.artifacts[2].providers[0],))

    def test_historical_debug_documents_authority_refused(self):
        provider = replace(self.artifacts[3].providers[0], authorities=("com.programmesport.adaptive.native-test-documents",))
        self.reject(3, "REVIEWED_D20_DOCUMENT_PROVIDER_REQUIRED", providers=(provider,))

    def test_test_provider_different_class_refused(self):
        self.reject(3, "REVIEWED_D20_DOCUMENT_PROVIDER_REQUIRED", providers=(replace(self.artifacts[3].providers[0], name="OtherProvider"),))

    def test_test_provider_unreviewed_extra_attribute_refused(self):
        self.reject(3, "REVIEWED_D20_DOCUMENT_PROVIDER_REQUIRED", providers=(replace(self.artifacts[3].providers[0], extras=("grantUriPermissions=true",)),))

    def test_new_health_permission_refused(self):
        self.reject(2, "DECLARED_PERMISSION_SURFACE_INCREASED", permissions=self.artifacts[2].permissions | {"android.permission.health.READ_HEART_RATE"})

    def test_hidden_service_change_refused(self):
        self.reject(3, "UNREVIEWED_MANIFEST_SURFACE_CHANGE", manifest_surface="changed")

    def test_room_schema_or_implementation_change_refused(self):
        self.reject(2, "PINNED_ROOM18_IMPLEMENTATION_DIFFERS", room_implementation=(("Lcom/programmesport/LocalDatabase_Impl;", "d" * 64),))

    def test_missing_room_definition_refused(self):
        self.reject(2, "PINNED_ROOM18_IMPLEMENTATION_DIFFERS", room_implementation=())

    def test_metadata_duplicate_refused(self):
        data = xml("app", SOURCE, extra='<meta-data android:name="com.programmesport.d20.source" android:value="another"/>')
        with self.assertRaisesRegex(ValueError, "DUPLICATE_OR_MISSING_METADATA"):
            d.artifact("app", "a" * 64, d.CERT_SHA256, data, {})

    def test_smali_reads_actual_definition_and_ignores_other_string_mentions(self):
        name = "com.programmesport.adaptive.BuildConfig"
        smali = '.class public final Lcom/programmesport/adaptive/BuildConfig;\n.field public static final SOURCE_REVISION:Ljava/lang/String; = "' + SOURCE + '"\n.field public static final D20_ISOLATED_FIXTURE:Z = true\n'
        self.assertEqual(d.constants(smali, name)["SOURCE_REVISION"], SOURCE)
        self.assertTrue(d.constants(smali, name)["D20_ISOLATED_FIXTURE"])
        with self.assertRaisesRegex(ValueError, "BUILD_CONFIG_DEFINITION_MISSING_OR_AMBIGUOUS"):
            d.constants(smali.replace(".class public final", ".class mention"), "other.BuildConfig")

    def test_duplicate_compiled_field_refused(self):
        smali = '.class public final LX;\n.field public static final A:Z = true\n.field public static final A:Z = false\n'
        with self.assertRaisesRegex(ValueError, "DUPLICATE_BUILD_CONFIG_FIELD"):
            d.constants(smali, "X")

    def test_signature_verification_and_single_signer_required(self):
        good = "Verified using v2 scheme (APK Signature Scheme v2): true\nNumber of signers: 1\nV2 Signer: certificate SHA-256 digest: " + d.CERT_SHA256 + "\n"
        self.assertEqual(d.signer(good), d.CERT_SHA256)
        for text in (good.replace(": true", ": false"), good.replace("Number of signers: 1", "Number of signers: 2"), good + "Signer #2 certificate SHA-256 digest: " + "a" * 64 + "\n"):
            with self.assertRaises(ValueError):
                d.signer(text)

    def test_room_debug_lines_can_differ_but_sql_cannot(self):
        before = '.class LX;\n.source "A.kt"\n.line 12\n const-string v0, "CREATE TABLE events"\n'
        self.assertEqual(d.normalized_room(before), d.normalized_room(before.replace(".line 12", ".line 44")))
        self.assertNotEqual(d.normalized_room(before), d.normalized_room(before.replace("events", "other")))


if __name__ == "__main__":
    unittest.main()
