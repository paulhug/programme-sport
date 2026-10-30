"""Metadata-only evidence of an unfinished native case; never a qualification receipt."""
import json
import math
import re

PHASES = set("FIXTURE_RESET_REQUESTED FIXTURE_READY ACTIVITY_LAUNCH_REQUESTED ACTIVITY_READY NOTIFICATION_CLEARED ACTIVITY_CLOSED MAP_LAUNCH_REQUESTED MAP_ACTIVITY_READY MAP_CONTENT_READY MAP_OBJECT_READY MAP_STYLE_READY MAP_IDLE_READY MAP_CAMERA_MOVED MAP_TRANSFERS_CHECKED SERVICE_START_REQUESTED SERVICE_START_RUNNING SERVICE_REPEAT_START_REQUESTED SERVICE_REPEAT_START_RUNNING SERVICE_PAUSE_REQUESTED SERVICE_PAUSED SERVICE_STALE_NOTIFICATION_SENT SERVICE_STALE_NOTIFICATION_REJECTED SERVICE_ABORT_REQUESTED SERVICE_STOPPED RASTER_FIRST_REQUEST RASTER_CAMERA_MOVED RASTER_NETWORK_REVOKED RASTER_NETWORK_REENABLED RASTER_REQUEST_RESUMED RASTER_PIXELS_VISIBLE MAP_FIRST_FRAME MAP_FIRST_FIX MAP_FIRST_POSITION MAP_UPDATED_FIX MAP_UPDATED_POSITION MAP_RESUME_FRAME MAP_RESUMED_FIX MAP_RESUMED_POSITION".split())
CLASSES = {"com.programmesport.adaptive.NativePlatformDurabilityTest", "com.programmesport.adaptive.NativeFunctionalConvergenceTest", "com.programmesport.adaptive.NativeOutsideAppTest", "com.programmesport.adaptive.NativeOutdoorReliabilityTest"}


def validate(data, selection):
    required = {"level", "api", "abi", "process_pid", "device_model", "hardware", "complete", "run_count", "failure_count", "ignored_count", "tests"}
    if not isinstance(data, dict) or not required <= set(data) or set(data) - required - {"active_case"}:
        raise ValueError("Unexpected progress fields")
    if data["level"] != "Android instrumentation" or data["complete"] is not False:
        raise ValueError("Progress must be incomplete native metadata")
    for key in ("api", "process_pid", "run_count", "failure_count", "ignored_count"):
        if type(data[key]) is not int or data[key] < 0:
            raise ValueError("Invalid native metadata count")
    for key in ("abi", "device_model", "hardware"):
        if not isinstance(data[key], str) or not re.fullmatch(r"[A-Za-z0-9 ._+-]{1,120}", data[key]):
            raise ValueError("Invalid hardware metadata")
    if not isinstance(data["tests"], list) or len(data["tests"]) > 100 or data["run_count"] != len(data["tests"]):
        raise ValueError("Invalid completed case count")
    if data["failure_count"] != sum(row.get("status") == "failed" for row in data["tests"] if isinstance(row, dict)):
        raise ValueError("Inconsistent failure count")
    requested = [choice.split("#", 1) for choice in selection]
    identities = set()
    rows = [(row, False) for row in data["tests"]]
    if "active_case" in data:
        rows.append((data["active_case"], True))
    for row, active in rows:
        fields = {"class", "test", "status", "duration_ms"}
        if not isinstance(row, dict) or not fields <= set(row) or set(row) - fields - {"failure_category", "last_phase"}:
            raise ValueError("Unexpected case fields")
        if row["class"] not in CLASSES or not isinstance(row["test"], str) or not re.fullmatch(r"[A-Za-z]\w{0,159}", row["test"]):
            raise ValueError("Invalid native case identity")
        identity = (row["class"], row["test"])
        if identity in identities or not any(identity[0] == choice[0] and (len(choice) == 1 or identity[1] == choice[1]) for choice in requested):
            raise ValueError("Progress belongs to another selection")
        identities.add(identity)
        if row["status"] not in ({"running", "failed", "skipped"} if active else {"passed", "failed", "skipped"}):
            raise ValueError("Invalid unfinished case status")
        duration = row["duration_ms"]
        if type(duration) not in (int, float) or not math.isfinite(duration) or not 0 <= duration <= 86_400_000:
            raise ValueError("Invalid elapsed duration")
        category = row.get("failure_category")
        if category is not None and (not isinstance(category, str) or not re.fullmatch(r"[A-Za-z_$][A-Za-z0-9_$]{0,119}", category)):
            raise ValueError("Exception messages are forbidden")
        if row.get("last_phase") is not None and row["last_phase"] not in PHASES:
            raise ValueError("Unrecognised platform phase")
    return data


def collect(call, output, selection):
    """Collect even after timeout; never mask the original failure or retain unvalidated bytes."""
    try:
        raw = call("shell", "run-as", "com.programmesport.adaptive.debug", "cat", "files/native-platform-progress.json", check=False, timeout=15)
        if not raw.strip():
            return
        data = validate(json.loads(raw), selection)
        (output / "progress.json").write_text(json.dumps(data, indent=2) + "\n")
    except Exception:
        (output / "progress-unavailable.json").write_text('{"complete":false,"platform_metadata_available":false}\n')
