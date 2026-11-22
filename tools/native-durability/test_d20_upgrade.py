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
        baseline = next((b for b in d.KNOWN_BASELINES if b.source == source), None) if old else None
        if old and baseline is None:
            raise ValueError("Test helper requires a pinned baseline")
        digest = (baseline.app_sha256 if role == "app" else baseline.test_sha256) if old else ("a" if role == "app" else "b") * 64
        documents = role == "test" and (not old or bool(baseline.test_providers))
        result.append(d.artifact(role, digest, d.CERT_SHA256, xml(role, source, document=documents), fields,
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


class C55UpgradePolicyTest(UpgradePolicyTest):
    """Run the original refusal matrix against the second closed pair too."""
    def setUp(self):
        self.artifacts = pair(d.C55_SOURCE, old=True) + pair(SOURCE)

    def test_second_baseline_is_fixed_to_the_inspected_pair(self):
        self.assertEqual(len(d.KNOWN_BASELINES), 20)
        b = d.baseline_for_hashes(d.C55_APP_SHA256, d.C55_TEST_SHA256)
        self.assertEqual(b.source, "c55d8c08fa3c24552ec1cc6873c8f28cea64dc5d")
        self.assertEqual(b.test_providers, (d.DOCUMENT_PROVIDER,))
        self.assertEqual(d.baseline_for_hashes(d.OLD_APP_SHA256, d.OLD_TEST_SHA256).test_providers, ())

    def test_mixed_historical_pairs_are_refused(self):
        for hashes in ((d.OLD_APP_SHA256, d.C55_TEST_SHA256), (d.C55_APP_SHA256, d.OLD_TEST_SHA256)):
            with self.subTest(hashes=hashes), self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                d.baseline_for_hashes(*hashes)

    def test_same_c55_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*self.artifacts, d.C55_SOURCE)

    def test_f17_to_known_c55_remains_available(self):
        d.validate(*(pair(d.OLD_SOURCE, old=True) + pair(d.C55_SOURCE)), d.C55_SOURCE)

    def test_second_baseline_does_not_borrow_f17_compiled_source(self):
        for index in (0, 1):
            with self.subTest(index=index):
                self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=d.OLD_SOURCE)

    def test_second_baseline_debug_or_incomplete_isolation_is_refused(self):
        for index in (0, 1):
            for changes in ({"build_type": "debug"}, {"isolated": False}):
                with self.subTest(index=index, changes=changes):
                    self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", **changes)
            with self.subTest(index=index, private_recipe=False):
                self.reject(index, "PRIVATE_MANIFEST_STAMP_DIFFERS", private_recipe=False)

    def test_second_baseline_requires_its_existing_exact_document_provider(self):
        provider = self.artifacts[1].providers[0]
        for providers in ((), (replace(provider, name="OtherProvider"),),
                          (replace(provider, authorities=("other.documents",)),),
                          (replace(provider, exported=False),),
                          (replace(provider, metadata=()),),
                          (replace(provider, extras=("grantUriPermissions=true",)),),
                          (provider, provider)):
            with self.subTest(providers=providers):
                self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=providers)

    def test_second_baseline_extra_exported_app_provider_is_refused(self):
        self.reject(0, "APP_PROVIDER_SURFACE_DIFFERS", providers=self.artifacts[0].providers +
                    (d.Provider("OtherProvider", ("other.app",), True, ()),))

    def test_second_baseline_shared_uid_is_refused_on_both_artifacts(self):
        for index in (0, 1):
            with self.subTest(index=index):
                self.reject(index, "SHARED_UID_FORBIDDEN", shared_uid="android.uid.shared")

    def test_second_baseline_requires_its_exact_manifest_source_and_kind(self):
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=d.OLD_SOURCE)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=SOURCE)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_kind="debug")


class Source8UpgradePolicyTest(UpgradePolicyTest):
    """Apply every original refusal to the third independently inspected pair."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE8_SOURCE, old=True) + pair(SOURCE)

    def test_third_baseline_is_the_exact_inspected_source8_pair(self):
        self.assertEqual(len(d.KNOWN_BASELINES), 20)
        b = d.baseline_for_hashes(d.SOURCE8_APP_SHA256, d.SOURCE8_TEST_SHA256)
        self.assertEqual(b.source, "aa3e0f75e6092e66c8d43332d246cd3c28e5f3c0")
        self.assertEqual(b.app_sha256, "0873bbe2033446bf06cc9feeb77017032a5a561a10fd5a273c00986fa5ed958c")
        self.assertEqual(b.test_sha256, "395e6422e22918f6b96de817bde5ec8a12f84326b1041ff3f2ca47925a5b6509")
        self.assertEqual(b.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_all_mixed_pairs_of_the_closed_baselines_are_refused(self):
        for app in d.KNOWN_BASELINES:
            for test in d.KNOWN_BASELINES:
                with self.subTest(app=app.source, test=test.source):
                    if app is test:
                        self.assertEqual(d.baseline_for_hashes(app.app_sha256, test.test_sha256), app)
                    else:
                        with self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                            d.baseline_for_hashes(app.app_sha256, test.test_sha256)

    def test_source8_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE8_SOURCE, old=True) + pair(d.SOURCE8_SOURCE)), d.SOURCE8_SOURCE)

    def test_both_historical_baselines_can_target_the_reviewed_source8(self):
        for source in (d.OLD_SOURCE, d.C55_SOURCE):
            with self.subTest(source=source):
                d.validate(*(pair(source, old=True) + pair(d.SOURCE8_SOURCE)), d.SOURCE8_SOURCE)

    def test_third_baseline_cannot_borrow_either_historical_compiled_source(self):
        for index in (0, 1):
            for source in (d.OLD_SOURCE, d.C55_SOURCE):
                with self.subTest(index=index, source=source):
                    self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=source)

    def test_third_baseline_requires_the_exact_existing_document_provider(self):
        provider = self.artifacts[1].providers[0]
        for providers in ((), (replace(provider, name="OtherProvider"),),
                          (replace(provider, authorities=("other.documents",)),),
                          (replace(provider, exported=False),), (replace(provider, metadata=()),),
                          (replace(provider, extras=("grantUriPermissions=true",)),), (provider, provider)):
            with self.subTest(providers=providers):
                self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=providers)

    def test_third_baseline_shared_uid_is_refused_on_both_artifacts(self):
        for index in (0, 1):
            with self.subTest(index=index):
                self.reject(index, "SHARED_UID_FORBIDDEN", shared_uid="android.uid.shared")

    def test_third_baseline_requires_the_exact_manifest_source_and_kind(self):
        for source in (d.OLD_SOURCE, d.C55_SOURCE, SOURCE):
            with self.subTest(source=source):
                self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=source)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_kind="debug")

    def test_third_baseline_requires_d20_compiled_isolation(self):
        for index in (0, 1):
            for changes in ({"build_type": "debug"}, {"isolated": False}):
                with self.subTest(index=index, changes=changes):
                    self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", **changes)
            self.reject(index, "PRIVATE_MANIFEST_STAMP_DIFFERS", private_recipe=False)

    def test_third_baseline_cannot_add_an_exported_app_owner(self):
        self.reject(0, "APP_PROVIDER_SURFACE_DIFFERS", providers=self.artifacts[0].providers +
                    (d.Provider("OtherProvider", ("other.app",), True, ()),))


class Source11UpgradePolicyTest(UpgradePolicyTest):
    """Source11 was independently inspected and installed on the S21+ (6605647676)."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE11_SOURCE, old=True) + pair(SOURCE)

    def test_source11_is_the_exact_inspected_and_physically_received_pair(self):
        baseline = d.baseline_for_hashes(d.SOURCE11_APP_SHA256, d.SOURCE11_TEST_SHA256)
        self.assertEqual(baseline.source, "3f45889b255f51c0a8bb9a5b5be43a23b8641f45")
        self.assertEqual(baseline.app_sha256, "204c1ba6336f1a0bb482a3f184cac07aac5e369994d14c7b813877a7c2774122")
        self.assertEqual(baseline.test_sha256, "df19411c56818ce1d557e8b4eccc9e0b3fc398373f3d814820c33c0179d78090")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_source11_cannot_borrow_a_historical_compiled_source(self):
        for baseline in d.KNOWN_BASELINES:
            if baseline.source != d.SOURCE11_SOURCE:
                for index in (0, 1):
                    with self.subTest(source=baseline.source, index=index):
                        self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=baseline.source)

    def test_source11_requires_its_existing_document_provider(self):
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=())

    def test_source11_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE11_SOURCE, old=True) + pair(d.SOURCE11_SOURCE)), d.SOURCE11_SOURCE)


class Source12UpgradePolicyTest(UpgradePolicyTest):
    """Source12 complete pair installed and physically reported in PR285/6607546825."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE12_SOURCE, old=True) + pair(SOURCE)

    def test_source12_is_the_exact_physically_received_pair(self):
        baseline = d.baseline_for_hashes(d.SOURCE12_APP_SHA256, d.SOURCE12_TEST_SHA256)
        self.assertEqual(baseline.source, "7450307f2a78dc783652025de4e8be057cbc01ad")
        self.assertEqual(baseline.app_sha256, "ac475427cd39dfa1a2a63b3b1c8e6176b2731e0666747affe6f0231f6b29f0b8")
        self.assertEqual(baseline.test_sha256, "387543ea1e3786f0b74c2fc44b42624a3cf21ed1c0474077a5506dd47bf88270")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_source12_cannot_borrow_another_compiled_source(self):
        for baseline in d.KNOWN_BASELINES:
            if baseline.source != d.SOURCE12_SOURCE:
                for index in (0, 1):
                    with self.subTest(source=baseline.source, index=index):
                        self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=baseline.source)

    def test_source12_requires_its_existing_document_provider(self):
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=())

    def test_source12_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE12_SOURCE, old=True) + pair(d.SOURCE12_SOURCE)), d.SOURCE12_SOURCE)


class Source16UpgradePolicyTest(UpgradePolicyTest):
    """Only the inspected local pair is pinned; live installation remains a separate admission."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE16_SOURCE, old=True) + pair(SOURCE)

    def test_source16_is_the_exact_locally_inspected_pair(self):
        baseline = d.baseline_for_hashes(d.SOURCE16_APP_SHA256, d.SOURCE16_TEST_SHA256)
        self.assertEqual(baseline.source, "9df4092461a2496aa23cfeb12f6dea148ebe00b6")
        self.assertEqual(baseline.app_sha256, "50077d1369a2998baf578fa63c35fc170841efd2f816baa6e9ae745c7866611e")
        self.assertEqual(baseline.test_sha256, "047e8ab02884a1938d5376019a8c43b5c28a919c4abc06796b7094f43e89e090")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_source12_can_still_be_selected_and_upgrade_to_source16(self):
        d.validate(*(pair(d.SOURCE12_SOURCE, old=True) + pair(d.SOURCE16_SOURCE)), d.SOURCE16_SOURCE)
        self.assertEqual(d.baseline_for_hashes(d.SOURCE12_APP_SHA256, d.SOURCE12_TEST_SHA256).source,
                         d.SOURCE12_SOURCE)

    def test_source16_cannot_borrow_another_compiled_identity_or_owner(self):
        for index in (0, 1):
            for expected, changes in (
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"source": d.SOURCE12_SOURCE}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"build_type": "debug"}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"isolated": False}),
                ("PINNED_DEBUG_CERTIFICATE_DIFFERS", {"certificate": "d" * 64}),
                ("SHARED_UID_FORBIDDEN", {"shared_uid": "android.uid.shared"}),
                ("PRIVATE_MANIFEST_STAMP_DIFFERS", {"private_recipe": False}),
            ):
                with self.subTest(index=index, changes=changes):
                    self.reject(index, expected, **changes)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=d.SOURCE12_SOURCE)

    def test_source16_requires_its_existing_exact_document_provider(self):
        provider = self.artifacts[1].providers[0]
        for providers in ((), (replace(provider, name="OtherProvider"),),
                          (replace(provider, authorities=("other.documents",)),),
                          (replace(provider, exported=False),), (replace(provider, metadata=()),),
                          (replace(provider, extras=("grantUriPermissions=true",)),), (provider, provider)):
            with self.subTest(providers=providers):
                self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=providers)

    def test_source16_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE16_SOURCE, old=True) + pair(d.SOURCE16_SOURCE)), d.SOURCE16_SOURCE)


class Source7AUpgradePolicyTest(UpgradePolicyTest):
    """Synthetic policy shapes based on Test Local's received pair; no APK inspection here."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE7A_SOURCE, old=True) + pair(SOURCE)

    def test_source7a_is_exactly_the_pair_received_in_6624898653(self):
        baseline = d.baseline_for_hashes(d.SOURCE7A_APP_SHA256, d.SOURCE7A_TEST_SHA256)
        self.assertEqual(baseline.source, "7a434f8f5808093b8e28a5d55e3da5f7b967a6f4")
        self.assertEqual(baseline.app_sha256, "6707ebd41bb172bdfd56f595e7753bb3c17483765f10f98fc0388058c8aa373b")
        self.assertEqual(baseline.test_sha256, "8b6c9d96f9b965b2f71c019b556a8ab108e5f4c1e39508f64933015e35f2f2e3")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_source7a_cannot_mix_with_any_other_baseline_in_either_direction(self):
        for baseline in d.KNOWN_BASELINES:
            if baseline.source == d.SOURCE7A_SOURCE:
                continue
            for hashes in ((d.SOURCE7A_APP_SHA256, baseline.test_sha256),
                           (baseline.app_sha256, d.SOURCE7A_TEST_SHA256)):
                with self.subTest(source=baseline.source, hashes=hashes), self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                    d.baseline_for_hashes(*hashes)

    def test_source7a_still_requires_compiled_source_signer_manifest_and_isolation(self):
        for index in (0, 1):
            for expected, changes in (
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"source": d.SOURCE16_SOURCE}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"build_type": "debug"}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"isolated": False}),
                ("PINNED_DEBUG_CERTIFICATE_DIFFERS", {"certificate": "d" * 64}),
                ("SHARED_UID_FORBIDDEN", {"shared_uid": "android.uid.shared"}),
                ("PRIVATE_MANIFEST_STAMP_DIFFERS", {"private_recipe": False}),
            ):
                with self.subTest(index=index, changes=changes):
                    self.reject(index, expected, **changes)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=d.SOURCE16_SOURCE)

    def test_source7a_keeps_exact_document_provider_and_room_compatibility(self):
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=())
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED",
                    providers=(replace(d.DOCUMENT_PROVIDER, authorities=("other.documents",)),))
        self.reject(2, "PINNED_ROOM18_IMPLEMENTATION_DIFFERS",
                    room_implementation=(("Lcom/programmesport/LocalDatabase_Impl;", "d" * 64),))

    def test_source7a_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE7A_SOURCE, old=True) + pair(d.SOURCE7A_SOURCE)), d.SOURCE7A_SOURCE)


class Source360UpgradePolicyTest(UpgradePolicyTest):
    """Synthetic policy shapes based on Test Local's received pair; no APK inspection here."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE360_SOURCE, old=True) + pair(SOURCE)

    def test_source360_is_exactly_the_pair_received_in_6629307563(self):
        baseline = d.baseline_for_hashes(d.SOURCE360_APP_SHA256, d.SOURCE360_TEST_SHA256)
        self.assertEqual(baseline.source, "360724beba80846e8218faf033e9fc95668f2eac")
        self.assertEqual(baseline.app_sha256, "efb3b7670116e4fc1d2ed76afecbb92a138f03d8ad30ffbd58aa9178a1ca4274")
        self.assertEqual(baseline.test_sha256, "9d2a6697ba8f890991640f7f8528d1a87d8aeee4ab25ef6a13170a8c3bc66983")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_source360_cannot_mix_with_any_other_baseline_in_either_direction(self):
        for baseline in d.KNOWN_BASELINES:
            if baseline.source == d.SOURCE360_SOURCE:
                continue
            for hashes in ((d.SOURCE360_APP_SHA256, baseline.test_sha256),
                           (baseline.app_sha256, d.SOURCE360_TEST_SHA256)):
                with self.subTest(source=baseline.source, hashes=hashes), self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                    d.baseline_for_hashes(*hashes)

    def test_source360_still_requires_compiled_source_signer_manifest_and_isolation(self):
        for index in (0, 1):
            for expected, changes in (
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"source": d.SOURCE16_SOURCE}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"build_type": "debug"}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"isolated": False}),
                ("PINNED_DEBUG_CERTIFICATE_DIFFERS", {"certificate": "d" * 64}),
                ("SHARED_UID_FORBIDDEN", {"shared_uid": "android.uid.shared"}),
                ("PRIVATE_MANIFEST_STAMP_DIFFERS", {"private_recipe": False}),
            ):
                with self.subTest(index=index, changes=changes):
                    self.reject(index, expected, **changes)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=d.SOURCE16_SOURCE)

    def test_source360_keeps_exact_document_provider_and_room_compatibility(self):
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=())
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED",
                    providers=(replace(d.DOCUMENT_PROVIDER, authorities=("other.documents",)),))
        self.reject(2, "PINNED_ROOM18_IMPLEMENTATION_DIFFERS",
                    room_implementation=(("Lcom/programmesport/LocalDatabase_Impl;", "d" * 64),))

    def test_source360_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE360_SOURCE, old=True) + pair(d.SOURCE360_SOURCE)), d.SOURCE360_SOURCE)


class Source834UpgradePolicyTest(UpgradePolicyTest):
    """Synthetic policy shapes based on Test Local's received pair; no APK inspection here."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE834_SOURCE, old=True) + pair(SOURCE)

    def test_source834_is_exactly_the_pair_received_in_6633950724(self):
        baseline = d.baseline_for_hashes(d.SOURCE834_APP_SHA256, d.SOURCE834_TEST_SHA256)
        self.assertEqual(baseline.source, "83415aad58f67e2031fcca7975827b9fa2c6917f")
        self.assertEqual(baseline.app_sha256, "8f4fda68fc184ec8ee94ab6982e085d75d941ad750e06a081e86a3e67037555c")
        self.assertEqual(baseline.test_sha256, "7dbc68caa19eb92ad98d17e591580c45c3f71916d11efba8b30b9e515c5524ed")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_source834_cannot_mix_with_any_other_baseline_in_either_direction(self):
        for baseline in d.KNOWN_BASELINES:
            if baseline.source == d.SOURCE834_SOURCE:
                continue
            for hashes in ((d.SOURCE834_APP_SHA256, baseline.test_sha256),
                           (baseline.app_sha256, d.SOURCE834_TEST_SHA256)):
                with self.subTest(source=baseline.source, hashes=hashes), self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                    d.baseline_for_hashes(*hashes)

    def test_source834_still_requires_compiled_source_signer_manifest_and_isolation(self):
        for index in (0, 1):
            for expected, changes in (
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"source": d.SOURCE16_SOURCE}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"build_type": "debug"}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"isolated": False}),
                ("PINNED_DEBUG_CERTIFICATE_DIFFERS", {"certificate": "d" * 64}),
                ("SHARED_UID_FORBIDDEN", {"shared_uid": "android.uid.shared"}),
                ("PRIVATE_MANIFEST_STAMP_DIFFERS", {"private_recipe": False}),
            ):
                with self.subTest(index=index, changes=changes):
                    self.reject(index, expected, **changes)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=d.SOURCE16_SOURCE)

    def test_source834_keeps_exact_document_provider_and_room_compatibility(self):
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=())
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED",
                    providers=(replace(d.DOCUMENT_PROVIDER, authorities=("other.documents",)),))
        self.reject(2, "PINNED_ROOM18_IMPLEMENTATION_DIFFERS",
                    room_implementation=(("Lcom/programmesport/LocalDatabase_Impl;", "d" * 64),))

    def test_source834_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE834_SOURCE, old=True) + pair(d.SOURCE834_SOURCE)), d.SOURCE834_SOURCE)


class Source980UpgradePolicyTest(UpgradePolicyTest):
    """Synthetic policy shapes based on Test Local's received pair; no APK inspection here."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE980_SOURCE, old=True) + pair(SOURCE)

    def test_source980_is_exactly_the_pair_received_in_6638580731(self):
        baseline = d.baseline_for_hashes(d.SOURCE980_APP_SHA256, d.SOURCE980_TEST_SHA256)
        self.assertEqual(baseline.source, "980fd149f591acd345a5bdc1fe7d1f59c6942fea")
        self.assertEqual(baseline.app_sha256, "1d77a12059440e2436f022ee9e1ee08b9d845ee83f6d0af13e622c84ce4873f7")
        self.assertEqual(baseline.test_sha256, "e917a11bf7e88cbc7c5cf9f7fbf539e617524c33b371154f63af634a8487e29a")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_source980_cannot_mix_with_any_other_baseline_in_either_direction(self):
        for baseline in d.KNOWN_BASELINES:
            if baseline.source == d.SOURCE980_SOURCE:
                continue
            for hashes in ((d.SOURCE980_APP_SHA256, baseline.test_sha256),
                           (baseline.app_sha256, d.SOURCE980_TEST_SHA256)):
                with self.subTest(source=baseline.source, hashes=hashes), self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                    d.baseline_for_hashes(*hashes)

    def test_source980_still_requires_compiled_source_signer_manifest_and_isolation(self):
        for index in (0, 1):
            for expected, changes in (
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"source": d.SOURCE16_SOURCE}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"build_type": "debug"}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"isolated": False}),
                ("PINNED_DEBUG_CERTIFICATE_DIFFERS", {"certificate": "d" * 64}),
                ("SHARED_UID_FORBIDDEN", {"shared_uid": "android.uid.shared"}),
                ("PRIVATE_MANIFEST_STAMP_DIFFERS", {"private_recipe": False}),
            ):
                with self.subTest(index=index, changes=changes):
                    self.reject(index, expected, **changes)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=d.SOURCE16_SOURCE)

    def test_source980_keeps_exact_document_provider_and_room_compatibility(self):
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=())
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED",
                    providers=(replace(d.DOCUMENT_PROVIDER, authorities=("other.documents",)),))
        self.reject(2, "PINNED_ROOM18_IMPLEMENTATION_DIFFERS",
                    room_implementation=(("Lcom/programmesport/LocalDatabase_Impl;", "d" * 64),))

    def test_source980_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE980_SOURCE, old=True) + pair(d.SOURCE980_SOURCE)), d.SOURCE980_SOURCE)


class Source02aUpgradePolicyTest(UpgradePolicyTest):
    """Synthetic policy shapes based on Test Local's received pair; no APK inspection here."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE02A_SOURCE, old=True) + pair(SOURCE)

    def test_source02a_is_exactly_the_pair_received_in_6640275158(self):
        baseline = d.baseline_for_hashes(d.SOURCE02A_APP_SHA256, d.SOURCE02A_TEST_SHA256)
        self.assertEqual(baseline.source, "02a9f791cd0153d42258afa4032842a6c8d0e43a")
        self.assertEqual(baseline.app_sha256, "f9e207dae6dd49cc1f29b959377554aac644705755d96f3842fcde41281fed1a")
        self.assertEqual(baseline.test_sha256, "ac5f33746023f1bb22dce2fe2cc30260c37b85ca81770500abdb5f380f71efd0")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_source02a_cannot_mix_with_any_other_baseline_in_either_direction(self):
        for baseline in d.KNOWN_BASELINES:
            if baseline.source == d.SOURCE02A_SOURCE:
                continue
            for hashes in ((d.SOURCE02A_APP_SHA256, baseline.test_sha256),
                           (baseline.app_sha256, d.SOURCE02A_TEST_SHA256)):
                with self.subTest(source=baseline.source, hashes=hashes), self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                    d.baseline_for_hashes(*hashes)

    def test_source02a_still_requires_compiled_source_signer_manifest_and_isolation(self):
        for index in (0, 1):
            for expected, changes in (
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"source": d.SOURCE16_SOURCE}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"build_type": "debug"}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"isolated": False}),
                ("PINNED_DEBUG_CERTIFICATE_DIFFERS", {"certificate": "d" * 64}),
                ("SHARED_UID_FORBIDDEN", {"shared_uid": "android.uid.shared"}),
                ("PRIVATE_MANIFEST_STAMP_DIFFERS", {"private_recipe": False}),
            ):
                with self.subTest(index=index, changes=changes):
                    self.reject(index, expected, **changes)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=d.SOURCE16_SOURCE)

    def test_source02a_keeps_exact_document_provider_and_room_compatibility(self):
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=())
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED",
                    providers=(replace(d.DOCUMENT_PROVIDER, authorities=("other.documents",)),))
        self.reject(2, "PINNED_ROOM18_IMPLEMENTATION_DIFFERS",
                    room_implementation=(("Lcom/programmesport/LocalDatabase_Impl;", "d" * 64),))

    def test_source02a_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE02A_SOURCE, old=True) + pair(d.SOURCE02A_SOURCE)), d.SOURCE02A_SOURCE)


class SourceF220UpgradePolicyTest(UpgradePolicyTest):
    """Synthetic policy shapes based on Test Local's received pair; no APK inspection here."""
    def setUp(self):
        self.artifacts = pair(d.SOURCEF220_SOURCE, old=True) + pair(SOURCE)

    def test_sourcef220_is_exactly_the_pair_received_in_6643049378(self):
        baseline = d.baseline_for_hashes(d.SOURCEF220_APP_SHA256, d.SOURCEF220_TEST_SHA256)
        self.assertEqual(baseline.source, "f220864f5f3cea81e64e2f42c48843a61ff28fa2")
        self.assertEqual(baseline.app_sha256, "85979957557dc97a8352bb9ce05b3bd1ec589990ed8562fd28299ca1e3852558")
        self.assertEqual(baseline.test_sha256, "3256039c33f04bfe0782bbfa298cef50ec8ce2868caa3e9163ec3d0a51b3b628")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))

    def test_sourcef220_cannot_mix_with_any_other_baseline_in_either_direction(self):
        for baseline in d.KNOWN_BASELINES:
            if baseline.source == d.SOURCEF220_SOURCE:
                continue
            for hashes in ((d.SOURCEF220_APP_SHA256, baseline.test_sha256),
                           (baseline.app_sha256, d.SOURCEF220_TEST_SHA256)):
                with self.subTest(source=baseline.source, hashes=hashes), self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                    d.baseline_for_hashes(*hashes)

    def test_sourcef220_still_requires_compiled_source_signer_manifest_and_isolation(self):
        for index in (0, 1):
            for expected, changes in (
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"source": d.SOURCE16_SOURCE}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"build_type": "debug"}),
                ("INDEPENDENT_COMPILED_IDENTITIES_DIFFER", {"isolated": False}),
                ("PINNED_DEBUG_CERTIFICATE_DIFFERS", {"certificate": "d" * 64}),
                ("SHARED_UID_FORBIDDEN", {"shared_uid": "android.uid.shared"}),
                ("PRIVATE_MANIFEST_STAMP_DIFFERS", {"private_recipe": False}),
            ):
                with self.subTest(index=index, changes=changes):
                    self.reject(index, expected, **changes)
        self.reject(0, "PRIVATE_MANIFEST_STAMP_DIFFERS", installed_source=d.SOURCE16_SOURCE)

    def test_sourcef220_keeps_exact_document_provider_and_room_compatibility(self):
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED", providers=())
        self.reject(1, "PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED",
                    providers=(replace(d.DOCUMENT_PROVIDER, authorities=("other.documents",)),))
        self.reject(2, "PINNED_ROOM18_IMPLEMENTATION_DIFFERS",
                    room_implementation=(("Lcom/programmesport/LocalDatabase_Impl;", "d" * 64),))

    def test_sourcef220_to_itself_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCEF220_SOURCE, old=True) + pair(d.SOURCEF220_SOURCE)), d.SOURCEF220_SOURCE)


class SourceFB68UpgradePolicyTest(UpgradePolicyTest):
    """Retain every upgrade guard for the installed pair whose native writer crashed."""
    def setUp(self):
        self.artifacts = pair(d.SOURCEFB68_SOURCE, old=True) + pair(SOURCE)

    def test_received_pair_remains_an_exact_indivisible_baseline(self):
        baseline = d.baseline_for_hashes(
            "a04899723af624e4eabd02cadd073595cef19b602be00478c57b67041e245101",
            "ad4165047ba59ac09bbc701606974b552f82bb584ec510f8ebe0c7e448df7bda")
        self.assertEqual(baseline.source, "fb683961fa65f377693ac7f0605faa3b1ba229dd")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))
        for other in d.KNOWN_BASELINES:
            if other == baseline:
                continue
            for mixed in ((baseline.app_sha256, other.test_sha256),
                          (other.app_sha256, baseline.test_sha256)):
                with self.subTest(other=other.source, mixed=mixed):
                    with self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                        d.baseline_for_hashes(*mixed)

    def test_same_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCEFB68_SOURCE, old=True) + pair(d.SOURCEFB68_SOURCE)), d.SOURCEFB68_SOURCE)


class Source6099UpgradePolicyTest(UpgradePolicyTest):
    """The installed map-qualified pair remains indivisible for the next controlled upgrade."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE6099_SOURCE, old=True) + pair(SOURCE)

    def test_received_pair_cannot_mix_with_another_source(self):
        baseline = d.baseline_for_hashes(
            "56af2dbd995e8a276fcffa17e4cba2ddab8c82f72a38c7046abde923d3ac7382",
            "0d3bb7f1bd5e00fb7ea917183f67a2a03de8969e94f2d93f8ea2079a6644588b")
        self.assertEqual(baseline.source, "609913023bdb20728d3e415541106bc3cd08e7ca")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))
        for other in d.KNOWN_BASELINES:
            if other == baseline:
                continue
            for mixed in ((baseline.app_sha256, other.test_sha256),
                          (other.app_sha256, baseline.test_sha256)):
                with self.subTest(other=other.source, mixed=mixed):
                    with self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                        d.baseline_for_hashes(*mixed)

    def test_same_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE6099_SOURCE, old=True) + pair(d.SOURCE6099_SOURCE)), d.SOURCE6099_SOURCE)


class Source98UpgradePolicyTest(UpgradePolicyTest):
    """The retained AVD pair permits a controlled upgrade without erasing its baseline."""
    def setUp(self):
        self.artifacts = pair(d.SOURCE98_SOURCE, old=True) + pair(SOURCE)

    def test_received_pair_cannot_mix_with_another_source(self):
        baseline = d.baseline_for_hashes(
            "aff85110e0143a366c5c2c3742a1226061389985b10d071a7337538da1d16fa2",
            "6ad66b9436a3b07c0424f229a4305d0879d7f4676f56c3af22e93b4466bb98e9")
        self.assertEqual(baseline.source, "98a019f0a739886fc708003a2b4a88ac2f5e2917")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))
        for other in d.KNOWN_BASELINES:
            if other == baseline:
                continue
            for mixed in ((baseline.app_sha256, other.test_sha256),
                          (other.app_sha256, baseline.test_sha256)):
                with self.subTest(other=other.source, mixed=mixed):
                    with self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                        d.baseline_for_hashes(*mixed)

    def test_received_pair_cannot_borrow_another_compiled_source(self):
        for other in d.KNOWN_BASELINES:
            if other.source != d.SOURCE98_SOURCE:
                for index in (0, 1):
                    with self.subTest(other=other.source, index=index):
                        self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=other.source)

    def test_same_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCE98_SOURCE, old=True) + pair(d.SOURCE98_SOURCE)), d.SOURCE98_SOURCE)


class SourceE6UpgradePolicyTest(UpgradePolicyTest):
    """The retained AVD pair permits a controlled upgrade without erasing its baseline."""
    def setUp(self):
        self.artifacts = pair(d.SOURCEE6_SOURCE, old=True) + pair(SOURCE)

    def test_received_pair_cannot_mix_with_another_source(self):
        baseline = d.baseline_for_hashes(
            "c0b5971a19fb12df251fbcbd8f2884738481cc71442bcaafc16fe26a9f93d4ac",
            "c22a15f9d7ffe3a3fe62b1a841670db7410bddd94dc96950e262a44ef2e5706d")
        self.assertEqual(baseline.source, "e6a96cbc61e5b12ee108e2a9e7a8da22048c6c61")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))
        for other in d.KNOWN_BASELINES:
            if other == baseline:
                continue
            for mixed in ((baseline.app_sha256, other.test_sha256),
                          (other.app_sha256, baseline.test_sha256)):
                with self.subTest(other=other.source, mixed=mixed):
                    with self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                        d.baseline_for_hashes(*mixed)

    def test_received_pair_cannot_borrow_another_compiled_source(self):
        for other in d.KNOWN_BASELINES:
            if other.source != d.SOURCEE6_SOURCE:
                for index in (0, 1):
                    with self.subTest(other=other.source, index=index):
                        self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=other.source)

    def test_same_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCEE6_SOURCE, old=True) + pair(d.SOURCEE6_SOURCE)), d.SOURCEE6_SOURCE)


class SourceE861UpgradePolicyTest(UpgradePolicyTest):
    """The retained AVD pair permits a controlled upgrade without erasing its baseline."""
    def setUp(self):
        self.artifacts = pair(d.SOURCEE861_SOURCE, old=True) + pair(SOURCE)

    def test_received_pair_cannot_mix_with_another_source(self):
        baseline = d.baseline_for_hashes(
            "c102502c5e8c017f93cd3664a02bbcde5d9b315da7a7be288c097c3ef6a7ea92",
            "c157c44866413272fb0b5e9649ff12a33b96a89d42e485d697091787720eaa57")
        self.assertEqual(baseline.source, "e861850080f36312d0a3b1d5f19fb013956d8114")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))
        for other in d.KNOWN_BASELINES:
            if other == baseline:
                continue
            for mixed in ((baseline.app_sha256, other.test_sha256),
                          (other.app_sha256, baseline.test_sha256)):
                with self.subTest(other=other.source, mixed=mixed):
                    with self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                        d.baseline_for_hashes(*mixed)

    def test_received_pair_cannot_borrow_another_compiled_source(self):
        for other in d.KNOWN_BASELINES:
            if other.source != d.SOURCEE861_SOURCE:
                for index in (0, 1):
                    with self.subTest(other=other.source, index=index):
                        self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=other.source)

    def test_same_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCEE861_SOURCE, old=True) + pair(d.SOURCEE861_SOURCE)), d.SOURCEE861_SOURCE)


class SourceE46UpgradePolicyTest(UpgradePolicyTest):
    """The retained AVD pair permits a controlled upgrade without erasing its baseline."""
    def setUp(self):
        self.artifacts = pair(d.SOURCEE46_SOURCE, old=True) + pair(SOURCE)

    def test_received_pair_cannot_mix_with_another_source(self):
        baseline = d.baseline_for_hashes(
            "8102cc35a6305617deb3b80fd597206c9e849bc5d378e01d39f9a908d1fb66d4",
            "ebd3efd9b744ec3c72808af3237fb6dd45e5348eb8d6be5348018a7b66e3107d")
        self.assertEqual(baseline.source, "e46d795a67ac259f039b5b98dd7d47118a7d816e")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))
        for other in d.KNOWN_BASELINES:
            if other == baseline:
                continue
            for mixed in ((baseline.app_sha256, other.test_sha256),
                          (other.app_sha256, baseline.test_sha256)):
                with self.subTest(other=other.source, mixed=mixed):
                    with self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                        d.baseline_for_hashes(*mixed)

    def test_received_pair_cannot_borrow_another_compiled_source(self):
        for other in d.KNOWN_BASELINES:
            if other.source != d.SOURCEE46_SOURCE:
                for index in (0, 1):
                    with self.subTest(other=other.source, index=index):
                        self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=other.source)

    def test_same_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair(d.SOURCEE46_SOURCE, old=True) + pair(d.SOURCEE46_SOURCE)), d.SOURCEE46_SOURCE)


class Source0BBUpgradePolicyTest(UpgradePolicyTest):
    """The retained AVD pair permits a controlled upgrade without erasing its baseline."""
    def setUp(self):
        baseline = d.baseline_for_hashes(
            "f963693024684eef03065e282b3aa14edcc34acebdff3547aeeb9728ab8da3f2",
            "15535296a0e6d41f3247aa3b28443d9df122c9bde90501a59180321bc99e666d")
        self.artifacts = pair(baseline.source, old=True) + pair(SOURCE)

    def test_received_pair_cannot_mix_with_another_source(self):
        baseline = d.baseline_for_hashes(
            "f963693024684eef03065e282b3aa14edcc34acebdff3547aeeb9728ab8da3f2",
            "15535296a0e6d41f3247aa3b28443d9df122c9bde90501a59180321bc99e666d")
        self.assertEqual(baseline.source, "0bb2a5df990d2d384d0b9345281f32be21b43098")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))
        for other in d.KNOWN_BASELINES:
            if other == baseline:
                continue
            for mixed in ((baseline.app_sha256, other.test_sha256),
                          (other.app_sha256, baseline.test_sha256)):
                with self.subTest(other=other.source, mixed=mixed):
                    with self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                        d.baseline_for_hashes(*mixed)

    def test_received_pair_cannot_borrow_another_compiled_source(self):
        for other in d.KNOWN_BASELINES:
            if other.source != "0bb2a5df990d2d384d0b9345281f32be21b43098":
                for index in (0, 1):
                    with self.subTest(other=other.source, index=index):
                        self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=other.source)

    def test_same_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair("0bb2a5df990d2d384d0b9345281f32be21b43098", old=True) + pair("0bb2a5df990d2d384d0b9345281f32be21b43098")), "0bb2a5df990d2d384d0b9345281f32be21b43098")


class SourceD816UpgradePolicyTest(UpgradePolicyTest):
    """The retained AVD pair permits a controlled upgrade without erasing its baseline."""
    def setUp(self):
        baseline = d.baseline_for_hashes(
            "1b58cd867df33aab8b778f6749d3499fde903a0b01348e344cb454a99eba8e1f",
            "c083bbe6b89ba7c8ebe0427140b6fc6203bde7f3274ec17a64982a512a886978")
        self.artifacts = pair(baseline.source, old=True) + pair(SOURCE)

    def test_received_pair_cannot_mix_with_another_source(self):
        baseline = d.baseline_for_hashes(
            "1b58cd867df33aab8b778f6749d3499fde903a0b01348e344cb454a99eba8e1f",
            "c083bbe6b89ba7c8ebe0427140b6fc6203bde7f3274ec17a64982a512a886978")
        self.assertEqual(baseline.source, "d81642f4d377e90b7abae32001f9b1dddea16717")
        self.assertEqual(baseline.test_providers, (d.DOCUMENT_PROVIDER,))
        for other in d.KNOWN_BASELINES:
            if other == baseline:
                continue
            for mixed in ((baseline.app_sha256, other.test_sha256),
                          (other.app_sha256, baseline.test_sha256)):
                with self.subTest(other=other.source, mixed=mixed):
                    with self.assertRaisesRegex(ValueError, "PINNED_OLD_APK_BYTES_DIFFER"):
                        d.baseline_for_hashes(*mixed)

    def test_received_pair_cannot_borrow_another_compiled_source(self):
        for other in d.KNOWN_BASELINES:
            if other.source != "d81642f4d377e90b7abae32001f9b1dddea16717":
                for index in (0, 1):
                    with self.subTest(other=other.source, index=index):
                        self.reject(index, "INDEPENDENT_COMPILED_IDENTITIES_DIFFER", source=other.source)

    def test_same_source_is_not_an_upgrade(self):
        with self.assertRaisesRegex(ValueError, "REVIEWED_NEW_SOURCE_REQUIRED"):
            d.validate(*(pair("d81642f4d377e90b7abae32001f9b1dddea16717", old=True) + pair("d81642f4d377e90b7abae32001f9b1dddea16717")), "d81642f4d377e90b7abae32001f9b1dddea16717")


if __name__ == "__main__":
    unittest.main()
