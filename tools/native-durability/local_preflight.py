"""One-shot D20 read-only preflight. No GitHub listener, runner, checkout or APK action.

Only a locally approved JSON request is accepted. This is NOT an authentication
boundary: a future transport must authenticate GitHub independently before calling.
Local policy and this file must be outside every candidate checkout, administrator
owned and read-only to any future executor. No subprocess output is logged raw.
"""
import datetime
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys


class Refused(Exception):
    pass


def read_json(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise Refused("duplicate_json_key")
            result[key] = value
        return result
    if path.stat().st_size > 8192:
        raise Refused("oversize_json")
    return json.loads(path.read_text(encoding="utf-8-sig"), object_pairs_hook=unique)


def admit(request, policy):
    if set(request) != {"repository", "issue", "scenario", "source_sha"}:
        raise Refused("unknown_or_missing_field")
    if (request["repository"] != "paulhug/programme-sport"
            or type(request["issue"]) is not int or request["issue"] != 347
            or request["scenario"] != "adb-readonly-preflight-v1"):
        raise Refused("unauthorized_scope")
    sha = request["source_sha"]
    if not isinstance(sha, str) or not re.fullmatch(r"[0-9a-f]{40}", sha):
        raise Refused("full_sha_required")
    if sha not in policy["approved_reference_shas"]:
        raise Refused("sha_not_locally_approved")
    return hashlib.sha256(json.dumps(request, sort_keys=True).encode()).hexdigest()


def run(exe, *args):
    try:
        result = subprocess.run([str(exe), *args], capture_output=True,
                                text=True, timeout=30, shell=False,
                                creationflags=subprocess.CREATE_NO_WINDOW)
    except (OSError, subprocess.TimeoutExpired):
        raise Refused("tool_unavailable_or_timeout") from None
    if result.returncode != 0:
        raise Refused("tool_failed")
    return result.stdout.strip()


def observe(policy):
    sdk = Path(policy["sdk"])
    adb = sdk / "platform-tools" / "adb.exe"
    # Serial lives in memory only. Never print it, hash it or save raw output.
    physical = []
    for line in run(adb, "devices").splitlines()[1:]:
        fields = line.split()
        if fields and not fields[0].startswith("emulator-"):
            if len(fields) < 2 or fields[1] != "device":
                raise Refused("physical_device_not_authorized")
            physical.append(fields[0])
    if len(physical) != 1:
        raise Refused("physical_device_selection_ambiguous")
    serial = physical[0]
    state = run(adb, "-s", serial, "get-state")
    model = run(adb, "-s", serial, "shell", "getprop", "ro.product.model")
    if state != "device" or model != "SM-G996B":
        raise Refused("unexpected_physical_target")
    release = run(adb, "-s", serial, "shell", "getprop", "ro.build.version.release")
    api = run(adb, "-s", serial, "shell", "getprop", "ro.build.version.sdk")
    if not re.fullmatch(r"[0-9.]{1,12}", release) or not re.fullmatch(r"[0-9]{1,3}", api):
        raise Refused("unexpected_android_version")
    abi = run(adb, "-s", serial, "shell", "getprop", "ro.product.cpu.abilist")
    if abi != "arm64-v8a,armeabi-v7a,armeabi":
        raise Refused("unexpected_abi")
    # Git is inspected only; no wrapper/build script from a candidate is run.
    head = run(policy["git"], "-C", policy["bench"], "rev-parse", "HEAD")
    if not re.fullmatch(r"[0-9a-f]{40}", head):
        raise Refused("invalid_bench_head")
    tools = {
        "android_studio": Path(policy["studio"]).is_file(),
        "java": Path(policy["java"]).is_file(),
        "gradle_cached": Path(policy["gradle"]).is_file(),
        "sdk_platform_37": (sdk / "platforms" / "android-37.0" / "android.jar").is_file(),
        "aapt2": (sdk / "build-tools" / "37.0.0" / "aapt2.exe").is_file(),
        "apksigner": (sdk / "build-tools" / "37.0.0" / "apksigner.bat").is_file(),
        "zipalign": (sdk / "build-tools" / "37.0.0" / "zipalign.exe").is_file(),
    }
    return dict(adb_state=state, model=model, android=release, api=int(api),
                abi="arm64-v8a", bench_head=head, tools=tools,
                verdict="PASS" if all(tools.values()) else "BLOCKED_TOOLS",
                source_code_executed=False, apk_installed=False,
                personal_data_read=False)


def main():
    # Paths are local invocation arguments, NEVER fields from GitHub.
    if len(sys.argv) != 4 or os.name != "nt":
        raise Refused("windows_local_invocation_required")
    request_path, policy_path, state_root = map(Path, sys.argv[1:])
    policy = read_json(policy_path)
    request = read_json(request_path)
    key = admit(request, policy)
    if not (state_root / "ENABLED").is_file():
        raise Refused("disabled")
    claim = state_root / (key + ".claim")
    try:
        # Exclusive durable claim: duplicate/crash/concurrent replay fails closed.
        with claim.open("x", encoding="ascii") as handle:
            handle.write("claimed\n")
            handle.flush()
            os.fsync(handle.fileno())
    except FileExistsError:
        raise Refused("already_claimed_or_executed") from None
    receipt = dict(request=request, key=key,
                   utc=datetime.datetime.now(datetime.timezone.utc).isoformat(),
                   transport="owner-authorized local invocation; not automatic cloud",
                   source_sha_role="reference only; no checkout/build/instrumentation")
    try:
        receipt.update(observe(policy))
    except Refused as error:
        receipt.update(verdict="BLOCKED", reason=str(error))
    target = state_root / (key + ".json")
    with target.open("x", encoding="utf-8") as handle:
        json.dump(receipt, handle, indent=2)
        handle.write("\n")
    print(json.dumps(receipt))
    return 0 if receipt["verdict"] == "PASS" else 2


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Refused as error:
        print(json.dumps(dict(verdict="REFUSED", reason=str(error))))
        sys.exit(3)
    except (ValueError, KeyError, OSError):
        # Do not leak paths, raw tool stderr, serials or user data on errors.
        print('{"verdict":"REFUSED","reason":"invalid_disabled_or_duplicate_request"}')
        sys.exit(3)
