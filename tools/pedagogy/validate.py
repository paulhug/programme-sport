"""Data integrity only. No required prose length, step/view count, template or pedagogy score."""
from pathlib import Path
import math


def cycles(edges):
    """Return SCCs, not every path (linear, bounded even with a dense variant graph)."""
    index, stack, on_stack, indices, low, result = 0, [], set(), {}, {}, []

    def visit(v):
        nonlocal index
        indices[v] = low[v] = index
        index += 1
        stack.append(v)
        on_stack.add(v)
        for w in sorted(edges.get(v, ())):
            if w not in indices:
                visit(w)
                low[v] = min(low[v], low[w])
            elif w in on_stack:
                low[v] = min(low[v], indices[w])
        if low[v] == indices[v]:
            component = []
            while True:
                w = stack.pop()
                on_stack.remove(w)
                component.append(w)
                if w == v:
                    break
            if len(component) > 1 or v in edges.get(v, ()):
                result.append(sorted(component))

    for v in sorted(set(edges) | {w for ws in edges.values() for w in ws}):
        if v not in indices:
            visit(v)
    return sorted(result)


def validate(pack, guides, probe, manifest, root):
    issues = []

    def issue(code, location, **detail):
        issues.append(dict(code=code, location=location, **detail))

    def unique(rows, key, location):
        seen = set()
        for row in rows:
            value = row.get(key)
            if not isinstance(value, str) or not value.strip():
                issue("EMPTY_ID", location)
            elif value in seen:
                issue("DUPLICATE_ID", location, id=value)
            seen.add(value)

    def finite(value, location):
        if isinstance(value, float) and not math.isfinite(value):
            issue("NON_FINITE", location)
        elif isinstance(value, dict):
            for k, v in value.items():
                finite(v, location + "/" + k)
        elif isinstance(value, list):
            for i, v in enumerate(value):
                finite(v, location + "/" + str(i))

    ids = {e["id"] for e in pack["exercises"]}
    eqids = {e["id"] for e in pack["equipment"]}
    anatomy_ids = set(probe["anatomy_ids"])
    for name in ("exercises", "equipment", "templates", "tests"):
        unique(pack[name], "id", name)
    unique(guides, "exerciseId", "guides")
    unique(manifest.get("assets", []), "id", "media")
    unique(probe["anatomy"], "exercise_id", "anatomy")
    for eid in set(probe.get("anatomy_mapping_ids", [])) - ids:
        issue("UNKNOWN_EXERCISE", "anatomy", id=eid)
    for e in pack["exercises"]:
        for eq in e.get("equipment", []):
            if eq not in eqids:
                issue("UNKNOWN_EQUIPMENT", "exercise:" + e["id"], id=eq)
    for t in pack["templates"]:
        unique(t["steps"], "id", "template:" + t["id"])
        for s in t["steps"]:
            if s["exercise"] not in ids:
                issue("UNKNOWN_EXERCISE", "step:" + s["id"], id=s["exercise"])
    for t in pack["tests"]:
        if (t.get("guided") or {}).get("exercise") not in ids | {None}:
            issue("UNKNOWN_EXERCISE", "test:" + t["id"], id=t["guided"]["exercise"])
    for u in probe["generated_usages"] + probe["benchmark_warmups"]:
        if u["exercise_id"] not in ids:
            issue("UNKNOWN_EXERCISE", "runtime:" + u["container"], id=u["exercise_id"])
    for e in probe["anatomy"]:
        for sid in list(e.get("muscles", {})) + e.get("joints", []):
            if sid not in anatomy_ids:
                issue("UNKNOWN_ANATOMY", "anatomy:" + e["exercise_id"], id=sid)
            views = probe.get("structure_drawability", {}).get(sid, {})
            if views and not any(v["shape_count"] > 0 for v in views.values()):
                issue("UNDRAWABLE_ANATOMY", "anatomy:" + e["exercise_id"], id=sid)
    edges = {}
    for g in guides:
        eid = g["exerciseId"]
        loc = "guide:" + eid
        if eid not in ids:
            issue("UNKNOWN_EXERCISE", loc, id=eid)
        records = g.get("setup", []) + g.get("cues", []) + g.get("errors", []) + g.get("phases", [])
        unique(records, "id", loc)
        stages = {p.get("stage") for p in g.get("phases", [])} | {"ALL"}
        for c in records:
            for stage in c.get("stages", []):
                if stage not in stages:
                    issue("ORPHAN_PHASE", loc + "/" + c["id"], stage=stage)
            if "phaseIndex" in c and (type(c["phaseIndex"]) is not int or not 0 <= c["phaseIndex"] < len(g.get("phases", []))):
                issue("INVALID_PHASE_INDEX", loc + "/" + c["id"])
        for p in g.get("phases", []):
            at = p.get("rigAt")
            # Existing renderer's SETUP sentinel is -1, including rack at the same installation.
            allowed_setup = p.get("stage") in {"SETUP", "RACK"} and at == -1
            if at is not None and (type(at) not in (int, float) or not math.isfinite(at) or not (0 <= at <= 1 or allowed_setup)):
                issue("INVALID_RIG_PHASE", loc + "/" + p["id"])
        for cue in g.get("setup", []) + g.get("cues", []):
            check = cue.get("check")
            if check:
                at, lo, hi = check.get("at"), check.get("min"), check.get("max")
                numeric = all(type(v) in (float, int) and math.isfinite(v) for v in (at, lo, hi))
                if not numeric or lo > hi or not (-1 <= at <= 1):
                    issue("INVALID_RIG_CHECK", loc + "/" + cue["id"])
                # These check kinds dereference b (and COLLINEAR c) in the actual GuideRig.
                if not check.get("b") or check.get("kind") == "COLLINEAR" and not check.get("c"):
                    issue("MISSING_CHECK_ANCHOR", loc + "/" + cue["id"])
        for key in ("eccentricS", "bottomPauseS", "topPauseS"):
            v = g.get("tempo", {}).get(key)
            if v is not None and (not isinstance(v, list) or not v or any(type(x) not in (int, float) or not math.isfinite(x) or x < 0 for x in v) or v[0] > v[-1]):
                issue("INVALID_TEMPO", loc + "/tempo/" + key)
        for sid in g.get("muscleRolesFr", {}):
            if sid not in anatomy_ids:
                issue("UNKNOWN_ANATOMY", loc, id=sid)
        for joint in g.get("joints", []):
            if "joint:" + joint["code"] not in anatomy_ids:
                issue("UNKNOWN_ANATOMY", loc, id="joint:" + joint["code"])
        # Accessible fallback can be text only; no renderer or number of views is required.
        if not g.get("summaryFr", "").strip() and not any(c.get("detailFr", "").strip() for c in g.get("setup", []) + g.get("cues", [])):
            issue("NO_ACCESSIBLE_FALLBACK", loc)
        edges[eid] = set()
        for v in g.get("variants", []):
            target = v.get("catalogId")
            if target is None:
                continue  # Explicit off-catalogue variants are supported by the actual schema.
            if target not in ids:
                issue("UNKNOWN_VARIANT", loc, id=target)
            if target == eid:
                issue("SELF_VARIANT", loc)
            edges[eid].add(target)
    for component in cycles(edges):
        # Similarity/alternative links may legitimately be reciprocal. Report, never delete or
        # prohibit product semantics; callers decide whether a traversal needs cycle prevention.
        issue("VARIANT_CYCLE", "variants", ids=component, severity="REVIEW")
    for g in probe.get("guides", []):
        for check in g.get("rig_checks", []):
            if not check["resolved"] or not check.get("finite", True) or not check.get("within_declared_range", True):
                issue("RIG_CHECK_FAILED", "guide:" + g["exercise_id"], cue_id=check["cue_id"])
    assets = manifest.get("assets", [])
    media_ids = {a["id"] for a in assets}
    for a in assets:
        loc = "media:" + a["id"]
        for eid in a.get("exerciseIds", []):
            if eid not in ids:
                issue("UNKNOWN_EXERCISE", loc, id=eid)
        for sid in a.get("anatomyOverlay", []):
            if sid not in anatomy_ids:
                issue("UNKNOWN_ANATOMY", loc, id=sid)
        if a.get("stillFallbackId") is not None and a["stillFallbackId"] not in media_ids:
            issue("MISSING_STILL_FALLBACK", loc, id=a["stillFallbackId"])
        if not a.get("provenance", {}).get("createdBy") or not a.get("provenance", {}).get("createdOn") or not a.get("license", {}).get("spdx"):
            issue("MISSING_MEDIA_PROVENANCE", loc)
        if not a.get("accessibility", {}).get("altFr", "").strip() and not a.get("accessibility", {}).get("decorative", False):
            issue("NO_ACCESSIBLE_FALLBACK", loc)
        for r in a.get("renditions", []):
            location = r.get("location", {})
            if location.get("type") == "bundled":
                path = location.get("path", "")
                if not path or Path(path).is_absolute() or ".." in Path(path).parts:
                    issue("UNSAFE_MEDIA_PATH", loc, path=path)
                elif not any((base / path).is_file() for base in sorted(root.glob("*/src/main/resources")) + [root / "app-ui/src/main/assets"]):
                    issue("MISSING_MEDIA", loc, path=path)
    for obj, loc in [(pack, "pack"), (guides, "guides"), (manifest, "media")]:
        finite(obj, loc)
    return sorted(issues, key=lambda x: (x["code"], x["location"], str(x)))
