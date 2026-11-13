#!/usr/bin/env python3
"""Read-only, offline APK preflight for the pinned S21+ D20 pair. Never invokes ADB or installs anything.

The first-install recipe is unchanged. A successful report proves local APKs only;
the existing local bench must still verify the live installed pair/UID/marker and provider owners.
"""
from __future__ import annotations

import argparse
from dataclasses import dataclass
import hashlib
import importlib.util
import json
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as E
from zipfile import ZipFile

APP = "com.programmesport.adaptive.d20"
TEST = APP + ".test"
OLD_SOURCE = "f17f51a6dfbcd10558c6a387091f1cc541a9ea7c"
OLD_APP_SHA256 = "eacee800fced7197712c27b4375a6997b5c8af4451ad02f1b48cc39f3455cbc8"
OLD_TEST_SHA256 = "e91244b4c995cd599e7485d1befd991162771bbbb49093b334c1c126f57c3f09"
C55_SOURCE = "c55d8c08fa3c24552ec1cc6873c8f28cea64dc5d"
C55_APP_SHA256 = "dfef0a3f78715477cba258666c5903199458768c00bd6b5dc161bd193682f0c2"
C55_TEST_SHA256 = "755040e467e47c4afed10029667663ca768987d7d5f4099f565cae4651a13d56"
SOURCE8_SOURCE = "aa3e0f75e6092e66c8d43332d246cd3c28e5f3c0"
SOURCE8_APP_SHA256 = "0873bbe2033446bf06cc9feeb77017032a5a561a10fd5a273c00986fa5ed958c"
SOURCE8_TEST_SHA256 = "395e6422e22918f6b96de817bde5ec8a12f84326b1041ff3f2ca47925a5b6509"
SOURCE11_SOURCE = "3f45889b255f51c0a8bb9a5b5be43a23b8641f45"
SOURCE11_APP_SHA256 = "204c1ba6336f1a0bb482a3f184cac07aac5e369994d14c7b813877a7c2774122"
SOURCE11_TEST_SHA256 = "df19411c56818ce1d557e8b4eccc9e0b3fc398373f3d814820c33c0179d78090"
SOURCE12_SOURCE = "7450307f2a78dc783652025de4e8be057cbc01ad"
SOURCE12_APP_SHA256 = "ac475427cd39dfa1a2a63b3b1c8e6176b2731e0666747affe6f0231f6b29f0b8"
SOURCE12_TEST_SHA256 = "387543ea1e3786f0b74c2fc44b42624a3cf21ed1c0474077a5506dd47bf88270"
SOURCE16_SOURCE = "9df4092461a2496aa23cfeb12f6dea148ebe00b6"
SOURCE16_APP_SHA256 = "50077d1369a2998baf578fa63c35fc170841efd2f816baa6e9ae745c7866611e"
SOURCE16_TEST_SHA256 = "047e8ab02884a1938d5376019a8c43b5c28a919c4abc06796b7094f43e89e090"
# Physically received by Codex Test Local: PR285/6624898653 and replay request6627341493.
SOURCE7A_SOURCE = "7a434f8f5808093b8e28a5d55e3da5f7b967a6f4"
SOURCE7A_APP_SHA256 = "6707ebd41bb172bdfd56f595e7753bb3c17483765f10f98fc0388058c8aa373b"
SOURCE7A_TEST_SHA256 = "8b6c9d96f9b965b2f71c019b556a8ab108e5f4c1e39508f64933015e35f2f2e3"
# Physically received session5: PR285/6629307563 and replay request6629358846.
SOURCE360_SOURCE = "360724beba80846e8218faf033e9fc95668f2eac"
SOURCE360_APP_SHA256 = "efb3b7670116e4fc1d2ed76afecbb92a138f03d8ad30ffbd58aa9178a1ca4274"
SOURCE360_TEST_SHA256 = "9d2a6697ba8f890991640f7f8528d1a87d8aeee4ab25ef6a13170a8c3bc66983"
SOURCE834_SOURCE = "83415aad58f67e2031fcca7975827b9fa2c6917f"
SOURCE834_APP_SHA256 = "8f4fda68fc184ec8ee94ab6982e085d75d941ad750e06a081e86a3e67037555c"
SOURCE834_TEST_SHA256 = "7dbc68caa19eb92ad98d17e591580c45c3f71916d11efba8b30b9e515c5524ed"
# Received physical pair: PR285/6638580731; exact restoration acquired, latency still open.
SOURCE980_SOURCE = "980fd149f591acd345a5bdc1fe7d1f59c6942fea"
SOURCE980_APP_SHA256 = "1d77a12059440e2436f022ee9e1ee08b9d845ee83f6d0af13e622c84ce4873f7"
SOURCE980_TEST_SHA256 = "e917a11bf7e88cbc7c5cf9f7fbf539e617524c33b371154f63af634a8487e29a"
SOURCE02A_SOURCE = "02a9f791cd0153d42258afa4032842a6c8d0e43a"
SOURCE02A_APP_SHA256 = "f9e207dae6dd49cc1f29b959377554aac644705755d96f3842fcde41281fed1a"
SOURCE02A_TEST_SHA256 = "ac5f33746023f1bb22dce2fe2cc30260c37b85ca81770500abdb5f380f71efd0"
SOURCEF220_SOURCE = "f220864f5f3cea81e64e2f42c48843a61ff28fa2"
SOURCEF220_APP_SHA256 = "85979957557dc97a8352bb9ce05b3bd1ec589990ed8562fd28299ca1e3852558"
SOURCEF220_TEST_SHA256 = "3256039c33f04bfe0782bbfa298cef50ec8ce2868caa3e9163ec3d0a51b3b628"
# Installed on S21+ without erasure: issue347/6668908711. The native crash is not a PASS.
SOURCEFB68_SOURCE = "fb683961fa65f377693ac7f0605faa3b1ba229dd"
SOURCEFB68_APP_SHA256 = "a04899723af624e4eabd02cadd073595cef19b602be00478c57b67041e245101"
SOURCEFB68_TEST_SHA256 = "ad4165047ba59ac09bbc701606974b552f82bb584ec510f8ebe0c7e448df7bda"
# Installed D20 pair: issue347/6670438542. Map-only receipt, not an overall delivery visa.
SOURCE6099_SOURCE = "609913023bdb20728d3e415541106bc3cd08e7ca"
SOURCE6099_APP_SHA256 = "56af2dbd995e8a276fcffa17e4cba2ddab8c82f72a38c7046abde923d3ac7382"
SOURCE6099_TEST_SHA256 = "0d3bb7f1bd5e00fb7ea917183f67a2a03de8969e94f2d93f8ea2079a6644588b"
# Installed on the retained AVD: issue347/6672217035. Preflight baseline only, not a C14 visa.
SOURCE98_SOURCE = "98a019f0a739886fc708003a2b4a88ac2f5e2917"
SOURCE98_APP_SHA256 = "aff85110e0143a366c5c2c3742a1226061389985b10d071a7337538da1d16fa2"
SOURCE98_TEST_SHA256 = "6ad66b9436a3b07c0424f229a4305d0879d7f4676f56c3af22e93b4466bb98e9"
# Retained AVD and S21+ pair: issue347/6672843356 and 6673075870. C14 remains over budget.
SOURCEE6_SOURCE = "e6a96cbc61e5b12ee108e2a9e7a8da22048c6c61"
SOURCEE6_APP_SHA256 = "c0b5971a19fb12df251fbcbd8f2884738481cc71442bcaafc16fe26a9f93d4ac"
SOURCEE6_TEST_SHA256 = "c22a15f9d7ffe3a3fe62b1a841670db7410bddd94dc96950e262a44ef2e5706d"
# Retained AVD pair received in issue347/6680478986; no physical timing inferred.
SOURCEE861_SOURCE = "e861850080f36312d0a3b1d5f19fb013956d8114"
SOURCEE861_APP_SHA256 = "c102502c5e8c017f93cd3664a02bbcde5d9b315da7a7be288c097c3ef6a7ea92"
SOURCEE861_TEST_SHA256 = "c157c44866413272fb0b5e9649ff12a33b96a89d42e485d697091787720eaa57"
# Retained AVD pair received in issue347/6681857553.
SOURCEE46_SOURCE = "e46d795a67ac259f039b5b98dd7d47118a7d816e"
SOURCEE46_APP_SHA256 = "8102cc35a6305617deb3b80fd597206c9e849bc5d378e01d39f9a908d1fb66d4"
SOURCEE46_TEST_SHA256 = "ebd3efd9b744ec3c72808af3237fb6dd45e5348eb8d6be5348018a7b66e3107d"
# Retained AVD pair received in issue347/6686005730; no physical timing inferred.
SOURCE0BB_SOURCE = "0bb2a5df990d2d384d0b9345281f32be21b43098"
SOURCE0BB_APP_SHA256 = "f963693024684eef03065e282b3aa14edcc34acebdff3547aeeb9728ab8da3f2"
SOURCE0BB_TEST_SHA256 = "15535296a0e6d41f3247aa3b28443d9df122c9bde90501a59180321bc99e666d"
# Retained AVD pair received in issue347/6687711365; no physical timing inferred.
SOURCED816_SOURCE = "d81642f4d377e90b7abae32001f9b1dddea16717"
SOURCED816_APP_SHA256 = "1b58cd867df33aab8b778f6749d3499fde903a0b01348e344cb454a99eba8e1f"
SOURCED816_TEST_SHA256 = "c083bbe6b89ba7c8ebe0427140b6fc6203bde7f3274ec17a64982a512a886978"
CERT_SHA256 = "dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd"
ANDROID = "{http://schemas.android.com/apk/res/android}"
APP_AUTHORITIES = frozenset(APP + x for x in (".partage", ".mlkitinitprovider", ".androidx-startup"))
DOCUMENT_AUTHORITY = TEST + ".native-test-documents"
DOCUMENT_CLASS = "com.programmesport.adaptive.NativeDocumentProvider"


@dataclass(frozen=True)
class Provider:
    name: str
    authorities: tuple[str, ...]
    exported: bool
    metadata: tuple[tuple[str, str], ...]
    extras: tuple[str, ...] = ()


@dataclass(frozen=True)
class Artifact:
    role: str
    sha256: str
    certificate: str
    package: str
    source: str
    build_type: str
    isolated: bool
    private_recipe: bool | None
    application_id: str | None
    installed_kind: str | None
    installed_source: str | None
    shared_uid: str | None
    allow_backup: bool | None
    debuggable: bool | None
    instrumentation: tuple[tuple[str, str], ...]
    permissions: frozenset[str]
    providers: tuple[Provider, ...]
    room_implementation: tuple[tuple[str, str], ...]
    manifest_surface: str


DOCUMENT_PROVIDER = Provider(DOCUMENT_CLASS, (DOCUMENT_AUTHORITY,), True,
    (("com.programmesport.d20.documents", "isolated-documents-v1"),))


@dataclass(frozen=True)
class KnownBaseline:
    source: str
    app_sha256: str
    test_sha256: str
    test_providers: tuple[Provider, ...]


# Only complete, independently inspected historical pairs may select an old source/provider state.
# No CLI source/hash/marker override and no mixed pair are accepted.
KNOWN_BASELINES = (
    KnownBaseline(OLD_SOURCE, OLD_APP_SHA256, OLD_TEST_SHA256, ()),
    KnownBaseline(C55_SOURCE, C55_APP_SHA256, C55_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCE8_SOURCE, SOURCE8_APP_SHA256, SOURCE8_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCE11_SOURCE, SOURCE11_APP_SHA256, SOURCE11_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCE12_SOURCE, SOURCE12_APP_SHA256, SOURCE12_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    # Inspected local candidate only: admission does not assert installation or a physical PASS.
    KnownBaseline(SOURCE16_SOURCE, SOURCE16_APP_SHA256, SOURCE16_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    # Received physical admission is not a PASS for the five red device scenarios.
    KnownBaseline(SOURCE7A_SOURCE, SOURCE7A_APP_SHA256, SOURCE7A_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    # Installed pair admission does not qualify the remaining map-reopen/C18 scenarios.
    KnownBaseline(SOURCE360_SOURCE, SOURCE360_APP_SHA256, SOURCE360_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCE834_SOURCE, SOURCE834_APP_SHA256, SOURCE834_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCE980_SOURCE, SOURCE980_APP_SHA256, SOURCE980_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCE02A_SOURCE, SOURCE02A_APP_SHA256, SOURCE02A_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCEF220_SOURCE, SOURCEF220_APP_SHA256, SOURCEF220_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCEFB68_SOURCE, SOURCEFB68_APP_SHA256, SOURCEFB68_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCE6099_SOURCE, SOURCE6099_APP_SHA256, SOURCE6099_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCE98_SOURCE, SOURCE98_APP_SHA256, SOURCE98_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCEE6_SOURCE, SOURCEE6_APP_SHA256, SOURCEE6_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCEE861_SOURCE, SOURCEE861_APP_SHA256, SOURCEE861_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCEE46_SOURCE, SOURCEE46_APP_SHA256, SOURCEE46_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCE0BB_SOURCE, SOURCE0BB_APP_SHA256, SOURCE0BB_TEST_SHA256, (DOCUMENT_PROVIDER,)),
    KnownBaseline(SOURCED816_SOURCE, SOURCED816_APP_SHA256, SOURCED816_TEST_SHA256, (DOCUMENT_PROVIDER,)),
)


def baseline_for_hashes(app_sha256: str, test_sha256: str) -> KnownBaseline:
    matches = [b for b in KNOWN_BASELINES if (app_sha256, test_sha256) == (b.app_sha256, b.test_sha256)]
    if len(matches) != 1:
        raise ValueError("PINNED_OLD_APK_BYTES_DIFFER")
    return matches[0]


def _canonical(node: E.Element, role: str) -> str:
    attributes = dict(node.attrib)
    if node.tag == "meta-data" and attributes.get(ANDROID + "name") == "com.programmesport.d20.source":
        attributes[ANDROID + "value"] = "<INDEPENDENTLY_CHECKED_SOURCE>"
    children = [_canonical(child, role) for child in node if not (
        role == "test" and child.tag == "provider" and child.get(ANDROID + "authorities") == DOCUMENT_AUTHORITY)]
    return json.dumps([node.tag, sorted(attributes.items()), sorted(children)], separators=(",", ":"))


def _metadata(node: E.Element) -> tuple[tuple[str, str], ...]:
    values = [(n.get(ANDROID + "name", ""), n.get(ANDROID + "value", "")) for n in node.findall("meta-data")]
    if any(not k for k, _ in values) or len({k for k, _ in values}) != len(values):
        raise ValueError("DUPLICATE_OR_MISSING_METADATA")
    return tuple(sorted(values))


def _boolean(value: str | None) -> bool | None:
    if value is None:
        return None
    if value not in {"true", "false"}:
        raise ValueError("BOOLEAN_NOT_RESOLVED_FROM_MANIFEST")
    return value == "true"


def constants(smali: str, class_name: str) -> dict[str, object]:
    """Read actual fields of exactly the SDK-disassembled class, never a DEX string mention."""
    descriptor = "L" + class_name.replace(".", "/") + ";"
    declared = re.findall(r"^\.class\s+[^\n]*\s+(L[^\s]+;)\s*$", smali, re.M)
    if declared != [descriptor]:
        raise ValueError("BUILD_CONFIG_DEFINITION_MISSING_OR_AMBIGUOUS")
    result: dict[str, object] = {}
    for name, kind, raw in re.findall(r"^\.field\s+[^\n]*\s+([\w]+):(Ljava/lang/String;|Z|I)\s*=\s*([^\n]+)$", smali, re.M):
        if name in result:
            raise ValueError("DUPLICATE_BUILD_CONFIG_FIELD")
        value = raw.strip()
        if kind == "Ljava/lang/String;":
            result[name] = json.loads(value)
        elif kind == "Z":
            if value not in {"true", "false", "0x0", "0x1"}:
                raise ValueError("INVALID_BUILD_CONFIG_BOOLEAN")
            result[name] = value in {"true", "0x1"}
        else:
            result[name] = int(value, 0)
    return result


def normalized_room(smali: str) -> str:
    # Keep every instruction, SQL string, hash, signature and class declaration.
    # Only debug line numbers/source labels and comments may differ between identical builds.
    lines = [s.strip() for s in smali.splitlines()]
    return "\n".join(s for s in lines if s and not s.startswith(("#", ".line ", ".source ")))


def signer(signature_output: str) -> str:
    if not re.search(r"^Verified using v2 scheme[^\n]*:\s*true\s*$", signature_output, re.M):
        raise ValueError("APK_V2_SIGNATURE_NOT_VERIFIED")
    found = re.findall(r"^(?:Signer #\d+|V2 Signer:?) certificate SHA-256 digest:\s*([0-9a-fA-F]{64})\s*$", signature_output, re.M)
    counts = re.findall(r"^Number of signers:\s*(\d+)\s*$", signature_output, re.M)
    if counts != ["1"] or len(found) != 1:
        raise ValueError("SIGNER_MISSING_OR_MULTIPLE")
    return found[0].lower()


def artifact(role: str, digest: str, certificate: str, xml: str, fields: dict[str, object],
             room: tuple[tuple[str, str], ...] = ()) -> Artifact:
    root = E.fromstring(xml)
    if root.tag != "manifest":
        raise ValueError("MANIFEST_ROOT")
    apps = root.findall("application")
    if len(apps) != 1:
        raise ValueError("APPLICATION_MISSING_OR_MULTIPLE")
    app = apps[0]
    metadata = dict(_metadata(app))
    package = root.get("package", "")
    providers = []
    for provider in app.findall("provider"):
        name = provider.get(ANDROID + "name", "")
        if name.startswith("."):
            name = package + name
        extras = [f"{key}={value}" for key, value in provider.attrib.items()
            if key not in {ANDROID + "name", ANDROID + "authorities", ANDROID + "exported"}]
        extras += [_canonical(child, role) for child in provider if child.tag != "meta-data"]
        extras += [_canonical(child, role) for child in provider if child.tag == "meta-data" and
            (set(child.attrib) != {ANDROID + "name", ANDROID + "value"} or len(child))]
        providers.append(Provider(name, tuple(sorted(provider.get(ANDROID + "authorities", "").split(";"))),
            _boolean(provider.get(ANDROID + "exported")) is True, _metadata(provider), tuple(sorted(extras))))
    return Artifact(role, digest, certificate, package,
        str(fields.get("SOURCE_REVISION" if role == "app" else "D20_SOURCE_REVISION", "")),
        str(fields.get("BUILD_TYPE", "")), fields.get("D20_ISOLATED_FIXTURE") is True,
        fields.get("PRIVATE_RECIPE"),
        fields.get("APPLICATION_ID") if isinstance(fields.get("APPLICATION_ID"), str) else None,
        metadata.get("com.programmesport.d20.kind"), metadata.get("com.programmesport.d20.source"),
        root.get(ANDROID + "sharedUserId"), _boolean(app.get(ANDROID + "allowBackup")),
        _boolean(app.get(ANDROID + "debuggable")),
        tuple((n.get(ANDROID + "name", ""), n.get(ANDROID + "targetPackage", "")) for n in root.findall("instrumentation")),
        frozenset(n.get(ANDROID + "name", "") for n in root if n.tag.startswith("uses-permission")),
        tuple(providers), room, _canonical(root, role))


def validate(old_app: Artifact, old_test: Artifact, new_app: Artifact, new_test: Artifact, source: str) -> None:
    baseline = baseline_for_hashes(old_app.sha256, old_test.sha256)
    if not re.fullmatch(r"[0-9a-f]{40}", source) or source in {"0" * 40, OLD_SOURCE, baseline.source}:
        raise ValueError("REVIEWED_NEW_SOURCE_REQUIRED")
    for app, test, expected_source in ((old_app, old_test, baseline.source), (new_app, new_test, source)):
        if (app.role, test.role, app.package, test.package) != ("app", "test", APP, TEST):
            raise ValueError("FIXED_D20_PACKAGES_REQUIRED")
        if any(a.certificate != CERT_SHA256 for a in (app, test)):
            raise ValueError("PINNED_DEBUG_CERTIFICATE_DIFFERS")
        if any(a.shared_uid is not None for a in (app, test)):
            raise ValueError("SHARED_UID_FORBIDDEN")
        if any(a.source != expected_source or a.build_type != "d20" or not a.isolated for a in (app, test)):
            raise ValueError("INDEPENDENT_COMPILED_IDENTITIES_DIFFER")
        if app.application_id != APP or test.application_id != TEST:
            raise ValueError("COMPILED_APPLICATION_ID_DIFFERS")
        if not app.private_recipe or not test.private_recipe or app.installed_kind != "isolated-v1" or app.installed_source != expected_source:
            raise ValueError("PRIVATE_MANIFEST_STAMP_DIFFERS")
        if app.allow_backup is not False or app.debuggable is not True:
            raise ValueError("APP_ISOLATION_FLAGS_DIFFER")
        if app.instrumentation or test.instrumentation != (("androidx.test.runner.AndroidJUnitRunner", APP),):
            raise ValueError("INSTRUMENTATION_TARGET_DIFFERS")
        authorities = [authority for p in app.providers for authority in p.authorities]
        if frozenset(authorities) != APP_AUTHORITIES or len(authorities) != len(APP_AUTHORITIES) or any(p.exported for p in app.providers):
            raise ValueError("APP_PROVIDER_SURFACE_DIFFERS")
    if old_test.providers != baseline.test_providers:
        raise ValueError("PINNED_OLD_RUNNER_PROVIDER_UNEXPECTED")
    if new_test.providers != (DOCUMENT_PROVIDER,):
        raise ValueError("REVIEWED_D20_DOCUMENT_PROVIDER_REQUIRED")
    if not new_app.permissions <= old_app.permissions or not new_test.permissions <= old_test.permissions:
        raise ValueError("DECLARED_PERMISSION_SURFACE_INCREASED")
    if old_app.manifest_surface != new_app.manifest_surface or old_test.manifest_surface != new_test.manifest_surface:
        raise ValueError("UNREVIEWED_MANIFEST_SURFACE_CHANGE")
    if not old_app.room_implementation or old_app.room_implementation != new_app.room_implementation:
        raise ValueError("PINNED_ROOM18_IMPLEMENTATION_DIFFERS")


class Inspector:
    def __init__(self, sdk: Path, java: Path, build_tools: str):
        self.java = java.resolve(strict=True)
        self.tools = (sdk / "cmdline-tools/latest").resolve(strict=True)
        self.signer = (sdk / "build-tools" / build_tools / "lib/apksigner.jar").resolve(strict=True)
        self.analyzer = (self.tools / "lib/apkanalyzer-classpath.jar").resolve(strict=True)
        tools_root = Path(__file__).resolve().parent.parent
        self.audit = self._load(tools_root / "audit_apk_security.py", "d20_existing_security_audit")
        self.dex = self._load(tools_root / "check_samsung_recipe_apk.py", "d20_existing_class_definitions")

    @staticmethod
    def _load(path: Path, name: str):
        spec = importlib.util.spec_from_file_location(name, path)
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        return module

    @staticmethod
    def _run(command: list[str]) -> str:
        result = subprocess.run(command, shell=False, check=True, capture_output=True,
            encoding="utf-8", errors="strict", timeout=180)
        if len(result.stdout) > 4 * 1024 * 1024:
            raise ValueError("SDK_METADATA_OUTPUT_TOO_LARGE")
        return result.stdout

    def _analyze(self, apk: Path, *command: str) -> str:
        return self._run([str(self.java), "-Xmx512m", f"-Dcom.android.sdklib.toolsdir={self.tools}",
            "-cp", str(self.analyzer), "com.android.tools.apk.analyzer.ApkAnalyzerCli", *command, str(apk)])

    def inspect(self, path: Path, role: str, expected_old_hash: str | None = None) -> Artifact:
        apk = path.resolve(strict=True)
        with apk.open("rb") as raw:
            before = hashlib.file_digest(raw, "sha256").hexdigest()
        if expected_old_hash is not None and before != expected_old_hash:
            raise ValueError("PINNED_OLD_APK_BYTES_DIFFER")
        passed, _ = self.audit.zip_layout(apk)
        if not passed:
            raise ValueError("APK_ZIP_LAYOUT_REFUSED")
        cert = signer(self._run([str(self.java), "-jar", str(self.signer), "verify", "--verbose", "--print-certs", str(apk)]))
        xml = self._analyze(apk, "manifest", "print")
        config_name = "com.programmesport.adaptive.BuildConfig" if role == "app" else "com.programmesport.adaptive.test.BuildConfig"
        fields = constants(self._analyze(apk, "dex", "code", "--class", config_name), config_name)
        if role == "test" and fields.get("SOURCE_REVISION") != fields.get("D20_SOURCE_REVISION"):
            raise ValueError("RUNNER_COMPILED_SOURCE_STAMPS_DIFFER")
        room = []
        if role == "app":
            classes = set()
            with ZipFile(apk) as archive:
                for name in archive.namelist():
                    if re.fullmatch(r"classes(?:\d+)?\.dex", name):
                        classes |= self.dex.class_definitions(archive.read(name))
            names = sorted(c for c in classes if c.startswith("Lcom/programmesport/LocalDatabase_Impl") and c.endswith(";"))
            if "Lcom/programmesport/LocalDatabase_Impl;" not in names:
                raise ValueError("ROOM_IMPLEMENTATION_DEFINITION_MISSING")
            for name in names:
                code = self._analyze(apk, "dex", "code", "--class", name[1:-1].replace("/", "."))
                room.append((name, hashlib.sha256(normalized_room(code).encode("utf-8")).hexdigest()))
        with apk.open("rb") as raw:
            after = hashlib.file_digest(raw, "sha256").hexdigest()
        if after != before:
            raise ValueError("APK_CHANGED_DURING_INSPECTION")
        return artifact(role, before, cert, xml, fields, tuple(room))


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--old-app", required=True, type=Path)
    parser.add_argument("--old-test", required=True, type=Path)
    parser.add_argument("--new-app", required=True, type=Path)
    parser.add_argument("--new-test", required=True, type=Path)
    parser.add_argument("--source", required=True, help="Reviewed source; independently checked in both DEX and the app manifest")
    parser.add_argument("--sdk", required=True, type=Path)
    parser.add_argument("--java", required=True, type=Path)
    parser.add_argument("--build-tools", default="37.0.0")
    args = parser.parse_args()
    inspector = Inspector(args.sdk, args.java, args.build_tools)
    with args.old_app.open("rb") as raw:
        app_hash = hashlib.file_digest(raw, "sha256").hexdigest()
    with args.old_test.open("rb") as raw:
        test_hash = hashlib.file_digest(raw, "sha256").hexdigest()
    baseline = baseline_for_hashes(app_hash, test_hash)
    old_app = inspector.inspect(args.old_app, "app", baseline.app_sha256)
    old_test = inspector.inspect(args.old_test, "test", baseline.test_sha256)
    new_app = inspector.inspect(args.new_app, "app")
    new_test = inspector.inspect(args.new_test, "test")
    validate(old_app, old_test, new_app, new_test, args.source)
    print(json.dumps({"classification": "OFFLINE_ARTIFACT_PREFLIGHT_ONLY", "artifacts_verified": True,
        "live_installed_pair_verified": False, "installation_performed": False,
        "old_source": baseline.source, "old_app_sha256": baseline.app_sha256, "old_test_sha256": baseline.test_sha256,
        "old_marker_expected": "d20-fixture-v1:" + baseline.source, "source": args.source,
        "app_sha256": new_app.sha256, "test_sha256": new_test.sha256, "certificate_sha256": CERT_SHA256,
        "room18_implementation_matches_pinned_old": True,
        "next": "Live bench must verify installed code hashes, signatures, unchanged UIDs, exact old marker and all provider owners before replacing D20 only."}, indent=2))


if __name__ == "__main__":
    main()
