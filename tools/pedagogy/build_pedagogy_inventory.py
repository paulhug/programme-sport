#!/usr/bin/env python3
"""Regenerate non-normative facts from the repository and real engines. Never writes product data."""
from pathlib import Path
import argparse
import collections
import csv
import hashlib
import io
import json
import re
import subprocess
import sys
import unicodedata

from runtime import run_probe, sha, MODULES
from validate import validate

ROOT = Path(__file__).resolve().parents[2]
DEFAULT_OUTPUT = ROOT / "docs/generated/pedagogy-2027"
PACK = "content/src/main/resources/base-fr.json"
GUIDES = "exercise-visual-2027/src/main/resources/guides"
MEDIA = "exercise-media-v2/src/main/resources/media/exercise-media-v2.json"
ESSENTIALS = "experience-2027/src/main/resources/pedagogy"


def canonical_json(data):
    return json.dumps(data, ensure_ascii=False, sort_keys=True, indent=2, allow_nan=False) + "\n"


def compact_json(data):
    return json.dumps(data, ensure_ascii=False, sort_keys=True, separators=(",", ":"), allow_nan=False) + "\n"


def normalize(text):
    # Conservative exact spelling/diacritic/apostrophe comparison. Never collapse grip, gear,
    # singular/plural or movement variants into one identity.
    text = unicodedata.normalize("NFKD", text.casefold().replace("’", "'"))
    return " ".join("".join(c for c in text if not unicodedata.combining(c)).split())


def kotlin_strings(text):
    """Quote tokens with offsets; skip nested comments, chars and interpolated literals.

    This is a lexical reference inventory, NOT a Kotlin AST/control-flow proof. All computed
    selectors remain explicit open/generic routes; reference counts never become frequency.
    """
    i, n = 0, len(text)
    while i < n:
        if text.startswith("//", i):
            end = text.find("\n", i)
            i = n if end < 0 else end
        elif text.startswith("/*", i):
            depth = 1
            i += 2
            while i < n and depth:
                if text.startswith("/*", i):
                    depth += 1; i += 2
                elif text.startswith("*/", i):
                    depth -= 1; i += 2
                else:
                    i += 1
        elif text[i] == "'":
            i += 1
            while i < n:
                if text[i] == "\\":
                    i += 2
                elif text[i] == "'":
                    i += 1; break
                else:
                    i += 1
        elif text[i] == '"':
            start = i
            triple = text.startswith('"""', i)
            delimiter = '"""' if triple else '"'
            i += len(delimiter)
            value_start = i
            while i < n:
                if not triple and text[i] == "\\":
                    i += 2
                elif text.startswith(delimiter, i):
                    raw = text[value_start:i]
                    if "$" not in raw:
                        try:
                            value = raw if triple else json.loads('"' + raw + '"')
                        except json.JSONDecodeError:
                            value = raw
                        yield value, start, i + len(delimiter)
                    i += len(delimiter)
                    break
                else:
                    i += 1
        else:
            i += 1


def source_files(root):
    tracked = subprocess.check_output(["git", "ls-files", "-z"], cwd=root).decode().split("\0")
    paths = sorted(p for p in tracked if p and "/src/main/" in p and p.endswith((".kt", ".json", ".txt")))
    for p in paths:
        if not (root / p).is_file():
            raise RuntimeError(f"Source suivie absente : {p} (pas d'inventaire silencieusement partiel)")
    return paths


def graph_sources(root, ids, paths):
    references = []
    for path in paths:
        if not path.endswith(".kt"):
            continue
        text = (root / path).read_text()
        for value, offset, end in kotlin_strings(text):
            words = value.split()
            keys = [value] if value in ids else words if len(words) > 1 and all(w in ids for w in words) else []
            for eid in keys:
                references.append(dict(exercise_id=eid, kind="source_literal", source=path,
                    line=text.count("\n", 0, offset) + 1,
                    evidence="exact_id_literal" if value == eid else "explicit_id_list",
                    module=path.split("/")[0]))
    # Original pack generators are source locations too, not programme frequencies.
    import ast
    for path in ["tools/build_pack.py", "tools/exercise_guides.py", "tools/extended_guides.py", "tools/catalogue_v04.py"]:
        text = (root / path).read_text()
        for node in ast.walk(ast.parse(text)):
            if isinstance(node, ast.Constant) and isinstance(node.value, str) and node.value in ids:
                references.append(dict(exercise_id=node.value, kind="generator_literal", source=path,
                    line=node.lineno, evidence="exact_id_literal", module="tools"))
    return sorted(references, key=lambda r: (r["exercise_id"], r["source"], r["line"], r["kind"]))


def source_selectors(root, paths):
    rows, unknown = [], []
    ids = {e["id"] for e in json.loads((root / PACK).read_text())["exercises"]}
    for path in paths:
        if not path.endswith(".kt"):
            continue
        text = (root/path).read_text()
        tokens = list(kotlin_strings(text))
        quoted = {start for _,start,_ in tokens}
        # Known positional constructors; a Kotlin lexical token proves the second string is
        # real code rather than a commented example or a string containing an example.
        pattern = r'\b(Step|BenchmarkWarmup)\s*\(\s*"(?:[^"\\]|\\.)*"\s*,\s*("(?:[^"\\]|\\.)*")'
        for m in re.finditer(pattern,text):
            if m.start(2) in quoted:
                value=json.loads(m.group(2))
                if value not in ids:
                    unknown.append(dict(code="UNKNOWN_SOURCE_EXERCISE",location=path,line=text.count("\n",0,m.start(2))+1,id=value))
        # Dynamic selectors are an index of review locations, not resolved per-ID prescriptions.
        # No inference that every ID is acceptable in every runtime constraint/context.
        for line_no,line in enumerate(text.splitlines(),1):
            expressions=re.findall(r'\b(?:[A-Za-z_][A-Za-z_0-9]*\.)+(?:exercises|exercise|exerciseTarget)\b',line)
            if expressions:
                rows.append(dict(source=path,line=line_no,expressions=sorted(set(expressions)),scope="runtime_selector_not_frequency"))
    return rows, unknown


def aliases(exercises, anatomy):
    labels = collections.defaultdict(set)
    for e in exercises:
        for value in [e["fr"], e["en"], *e["aliases"]]:
            labels[normalize(value)].add(e["id"])
    certain = []
    for e in exercises:
        declared = list(dict.fromkeys([e["fr"], e["en"], *e["aliases"]]))
        certain.append(dict(exercise_id=e["id"], classification="ALIAS CERTAIN",
            declared_labels=[value for value in declared if labels[normalize(value)] == {e["id"]}],
            declared_ambiguous_labels=[value for value in declared if len(labels[normalize(value)]) > 1],
            evidence=PACK + "#/exercises/" + e["id"], scope="Explicit names/aliases resolving to this single canonical ID"))
    ambiguous = [dict(classification="AMBIGU — CLAUDE À ARBITRER", normalized_label=label,
        exercise_ids=sorted(keys), reason="A declared label resolves to several canonical IDs; no merge proposed")
        for label, keys in sorted(labels.items()) if len(keys) > 1]
    groups = collections.defaultdict(list)
    for e in exercises:
        if anatomy[e["id"]].get("pattern"):
            groups[anatomy[e["id"]]["pattern"]].append(e)
    distinct = []
    for pattern, rows in sorted(groups.items()):
        signatures = {(tuple(e["equipment"]), e["unilateral"], e["impact"], e["overhead"]) for e in rows}
        if len(rows) > 1 and len(signatures) > 1:
            distinct.append(dict(classification="EXERCICES DISTINCTS", pattern=pattern,
                evidence="Different canonical records and explicit equipment/laterality/impact/overhead fields; a shared pattern is not an alias",
                exercises=[dict(exercise_id=e["id"], equipment_ids=e["equipment"], unilateral=e["unilateral"], impact=e["impact"], overhead=e["overhead"]) for e in sorted(rows, key=lambda e:e["id"])]))
    return dict(certain=certain, distinct=distinct, ambiguous=ambiguous)


def build_facts(root, pack, guides, probe, platform=None):
    ids = {e["id"] for e in pack["exercises"]}
    anatomy = {e["exercise_id"]: e for e in probe["anatomy"]}
    guide_by_id = {g["exerciseId"]: g for g in guides}
    essential_by_id = {json.loads(p.read_text())["exerciseId"]: json.loads(p.read_text())
        for p in sorted((root / ESSENTIALS).glob("*.json"))}
    gear = {e["id"]: e for e in pack["equipment"]}
    platform_by_id = {e["exercise_id"]: e for e in platform["exercises"]} if platform else {}
    paths = sorted(set(source_files(root) + [str(p.relative_to(root)) for p in (root / ESSENTIALS).glob("*") if p.is_file()]))
    usages = graph_sources(root, ids, paths)
    for template in pack["templates"]:
        for i, s in enumerate(template["steps"]):
            usages.append(dict(exercise_id=s["exercise"], kind="template_step", family="reference-template",
                container=template["id"], sport=template["sport"], step_id=s["id"], block=s["block"],
                sets=s["sets"], source=PACK, pointer=f"/templates/{pack['templates'].index(template)}/steps/{i}"))
    for t in pack["tests"]:
        if t.get("guided"):
            usages.append(dict(exercise_id=t["guided"]["exercise"], kind="test", family="benchmark",
                container=t["id"], mode=t["guided"]["mode"], source=PACK))
    usages.extend(probe["generated_usages"] + probe["benchmark_warmups"])
    for g in guides:
        for i, v in enumerate(g.get("variants", [])):
            if v.get("catalogId"):
                usages.append(dict(exercise_id=v["catalogId"], kind="guide_variant", family="variant",
                    container=g["exerciseId"], variant_kind=v["kind"], source=GUIDES+"/"+g["exerciseId"]+".json", pointer=f"/variants/{i}"))
    # Typed glossary links are discoverability, never a prescription or frequency.
    for term in pack.get("glossary", []):
        for eid in term.get("exercises", []):
            usages.append(dict(exercise_id=eid, kind="glossary_reference", container=term["id"], source=PACK))
    usages.sort(key=lambda u: (u["exercise_id"], u["kind"], u["source"], str(u.get("container", "")), str(u.get("scenario", "")), str(u.get("step_id", "")), u.get("line", 0)))
    by_id = collections.defaultdict(list)
    for u in usages:
        by_id[u["exercise_id"]].append(u)
    identity = aliases(pack["exercises"], anatomy)
    ambiguous_ids = {i for a in identity["ambiguous"] for i in a["exercise_ids"]}
    media = json.loads((root / MEDIA).read_text())
    rows = []
    for e in sorted(pack["exercises"], key=lambda e:e["id"]):
        eid, g, a, t = e["id"], guide_by_id.get(e["id"]), anatomy[e["id"]], e["technique"]
        uses = by_id[eid]
        templates = [u for u in uses if u["kind"] == "template_step"]
        generated = [u for u in uses if u["kind"] == "generated_step"]
        tests = [u for u in uses if u["kind"] == "test"]
        variants = [u for u in uses if u["kind"] == "guide_variant"]
        # Dynamic fixtures count once per family/container/exercise/block. Repeated scenarios,
        # engine selection and Coach wrapping never inflate fixed programme frequency.
        dynamic_membership = sorted({(u["family"], u["container"], u["block"]) for u in generated})
        template_ids = sorted({u["container"] for u in templates})
        blocks = sorted({u["block"] for u in templates + generated + [u for u in uses if u["kind"] == "benchmark_warmup"]})
        if len(template_ids) >= 3 or tests:
            priority, why = "P1", "At least 3 of the reference templates, or an explicit guided-test target"
        elif templates or generated:
            priority, why = "P2", "At least 1 reference template or a real generated fixture step"
        elif variants:
            priority, why = "P3", "Declared structured variant; no fixed/generated/test prescription observed"
        else:
            priority, why = "P4", "No fixed/generated/test/structured-variant use observed; manual and history paths remain possible"
        machine_ids = [x for x in e["equipment"] if gear.get(x, {}).get("kind") in {"MACHINE", "ADDED_UNKNOWN_TARE"}]
        load_kinds = sorted({gear[x]["kind"] for x in e["equipment"] if x in gear and gear[x]["kind"] != "BODYWEIGHT"})
        sketch = platform_by_id.get(eid, {})
        assets = [x for x in media["assets"] if eid in x["exerciseIds"]]
        coverage = dict(
            catalogue_technique_fields={k:bool(t.get(k)) for k in ["setup", "execution", "breathing", "errors", "safety", "progression", "easier", "steps", "checks", "counting", "sources"]},
            pedagogy_tier="FULL" if g else "ESSENTIAL" if eid in essential_by_id else "CATALOGUE",
            essential_sheet=eid in essential_by_id,
            essential_source=ESSENTIALS+"/"+eid+".json" if eid in essential_by_id else None,
            coached=essential_by_id.get(eid, {}).get("coached", False) or "accompagné" in t["progression"] or "accompagné" in t["easier"],
            guide_2027=g is not None, guide_registered=eid in probe["guide_registry_ids"], renderer_2027=eid in probe["renderer_ids"],
            legacy_visual=sketch.get("legacy_sketch"), legacy_visual_evidence="actual_android_registry" if sketch else "not_executed",
            legacy_frame_count=sketch.get("frame_count"), visual_2027_synthetic_provenance="ExerciseScene.synthetic=true" if eid in probe["renderer_ids"] else None,
            legacy_media_provenance="Original code-authored synthetic storyboard; no motion capture or professional review proof" if sketch else None,
            anatomy_mapping=a["mapped"], primary=[sid for sid,r in a.get("muscles", {}).items() if r == "PRIMARY"],
            secondary=[sid for sid,r in a.get("muscles", {}).items() if r == "SECONDARY"], stabilizers=[sid for sid,r in a.get("muscles", {}).items() if r == "STABILIZER"],
            anatomy_joints=a.get("joints", []), anatomy_drawability_ids=sorted(set(a.get("muscles", {})) | set(a.get("joints", []))),
            restriction_zone_discrepancies=[d for d in probe["catalogue_zone_discrepancies"] if d["exercise_id"]==eid],
            equipment_ids=e["equipment"], guide_equipment_text=bool(g and g["equipmentFr"]),
            media_asset_ids=[x["id"] for x in assets], media_kinds=sorted({x["kind"] for x in assets}),
            media_provenance_present=all(bool(x.get("provenance")) for x in assets) if assets else None,
            external_reference_urls=[s["url"] for s in t.get("sources", [])], external_reference_is_embedded_media=False,
            phase_count=len(g["phases"]) if g else 0, structured_setup=bool(g and g["setup"]),
            structured_cues=bool(g and g["cues"]), structured_errors=bool(g and g["errors"]),
            structured_corrections=bool(g and any(x.get("fixFr") for x in g["errors"])),
            structured_safety=bool(g and g["safety"]), structured_variants=bool(g and g["variants"]),
            structured_regressions=bool(g and any(v["kind"] == "EASIER" for v in g["variants"])),
            structured_breathing=bool(g and (any(p.get("breathing") for p in g["phases"]) or any(c["topic"] == "BREATHING" for c in g["setup"]+g["cues"]))),
            structured_bracing=bool(g and any(c["topic"] == "BRACING" for c in g["setup"]+g["cues"])),
            structured_machine_settings=False, tempo_storage=True, tempo_guide=g is not None,
            guide_provenance=g.get("provenance") if g else None)
        tags = []
        if g: tags.append("GUIDE EXISTANT")
        elif eid in essential_by_id: tags.append("FICHE ESSENTIELLE EXISTANTE")
        elif a["mapped"] and all(x in gear for x in e["equipment"]): tags.append("PRÊT À ÊTRE GUIDÉ")
        if not a["mapped"]: tags.append("MAPPING À COMPLÉTER")
        if eid in ambiguous_ids: tags.append("ALIASES À ARBITRER")
        if any(x not in gear for x in e["equipment"]): tags.append("MATÉRIEL À RÉSOUDRE")
        if eid not in probe["renderer_ids"]: tags.append("VISUEL 2027 MANQUANT")
        rows.append(dict(exercise_id=eid, fr=e["fr"], en=e["en"], aliases=e["aliases"], type=e["type"], families=sorted(e["families"]),
            pattern=a.get("pattern"), unilateral=e["unilateral"], impact=e["impact"], overhead=e["overhead"],
            load_kinds=load_kinds, external_load_possible=bool(load_kinds), no_external_load_equipment=not load_kinds,
            equipment_ids=e["equipment"], machine_or_unknown_tare_equipment_ids=machine_ids,
            priority=priority, priority_reason=why, readiness=tags,
            usage=dict(template_ids=template_ids, template_count=len(template_ids), template_step_occurrences=len(templates),
                template_set_occurrences=sum(u["sets"] for u in templates), guided_test_ids=sorted({u["container"] for u in tests}),
                dynamic_membership=[dict(family=f, container=c, block=b) for f,c,b in dynamic_membership],
                generated_fixture_occurrences=len(generated), blocks=blocks,
                incoming_guide_variants=[dict(guide_id=u["container"], kind=u["variant_kind"]) for u in variants],
                source_reference_count=sum(u["kind"] in {"source_literal", "generator_literal"} for u in uses),
                observed_active_session=None, observed_private_history=None,
                generic_capabilities=["manual-composer", "live-add-replace-subject-to-safety-and-reference", "exercise-goal", "recorded-history-and-capacities"]),
            coverage=coverage))
    equipment_rows = []
    for eq in sorted(pack["equipment"], key=lambda x:x["id"]):
        linked = [e for e in rows if eq["id"] in e["equipment_ids"]]
        equipment_rows.append(dict(equipment_id=eq["id"], name=eq["name"], load_kind=eq["kind"], source=eq.get("source"),
            confirmed_in_default_pack=eq.get("confirmed", False), source_is_a_specific_manufacturer_inventory=False,
            exercise_ids=[e["exercise_id"] for e in linked], guide_2027_ids=[e["exercise_id"] for e in linked if e["coverage"]["guide_2027"]],
            anatomy_missing_ids=[e["exercise_id"] for e in linked if not e["coverage"]["anatomy_mapping"]],
            legacy_visual_missing_ids=[e["exercise_id"] for e in linked if e["coverage"]["legacy_visual"] is False],
            legacy_visual_unknown_ids=[e["exercise_id"] for e in linked if e["coverage"]["legacy_visual"] is None],
            apparatus_codes=sorted({code for e in linked for code in platform_by_id.get(e["exercise_id"], {}).get("apparatus", [])}),
            structured_settings_in_equipment_model=False))
    totals = dict(exercises=len(rows), equipment=len(gear), templates=len(pack["templates"]), template_steps=sum(len(t["steps"]) for t in pack["templates"]),
        protocols=len(pack["tests"]), guided_protocols=sum(bool(t.get("guided")) for t in pack["tests"]),
        used_in_reference_templates=sum(bool(r["usage"]["template_ids"]) for r in rows),
        used_in_templates_or_generated_or_tests=sum(bool(r["usage"]["template_ids"] or r["usage"]["dynamic_membership"] or r["usage"]["guided_test_ids"]) for r in rows),
        essential_sheets=len(essential_by_id), pedagogy_covered=sum(r["coverage"]["pedagogy_tier"] != "CATALOGUE" for r in rows),
        coached=sum(r["coverage"]["coached"] for r in rows),
        anatomy_mapped=sum(r["coverage"]["anatomy_mapping"] for r in rows), guides_2027=len(guides), renderer_2027=len(probe["renderer_ids"]),
        legacy_visuals=sum(r["coverage"]["legacy_visual"] is True for r in rows), media_assets=len(media["assets"]),
        priorities=dict(sorted(collections.Counter(r["priority"] for r in rows).items())), graph_edges=len(usages),
        catalogue_only_p4=sum(r["priority"] == "P4" for r in rows))
    out = dict(schema=1, status="PRÉPARATION WORK — NON NORMATIVE", source_pack=dict(path=PACK, id=pack["id"], version=pack["version"], sha256=sha(root/PACK)),
        totals=totals, methodology=dict(frequency="Fixed template step/sets and distinct template IDs only; runtime fixture counts separate; source references are not prescriptions",
            priority_rules={"P1":"template_count >= 3 OR at least one explicit guided-test target", "P2":"other fixed template or generated fixture step", "P3":"incoming structured guide variant only", "P4":"none observed in fixed/generated/test/structured variant graph"},
            private_state="Not available in repository: no asserted active session, active programme or personal exercise frequency",
            dynamic_scope="Bounded explicit synthetic scenarios, not exhaustive over every private journal or constraint; generic selectors recorded separately",
            no_pedagogical_quality_score=True, no_identity_merge=True),
        exercises=rows, unlinked_protocols=[dict(protocol_id=t["id"], reason="No structured guided.exercise; prose is not an exercise-ID edge") for t in pack["tests"] if not t.get("guided")],
        fixture_scenarios=probe["scenarios"], tempo_compatibility=probe["tempo_compatibility"],
        structure_drawability=probe["structure_drawability"], selector_capabilities=probe["selector_capabilities"], prescription_shape=probe["prescription_shape"])
    return out, usages, identity, equipment_rows, paths


def read_platform(root, path):
    if not path:
        return None
    data = json.loads(path.read_text())
    for source, digest in data["source_sha256"].items():
        if sha(root/source) != digest:
            raise RuntimeError(f"Preuve Android périmée : {source}; rejouer PedagogyInventoryPlatformTest")
    return data


def outputs(root, probe_path, platform_path):
    pack = json.loads((root / PACK).read_text())
    guides = [json.loads(p.read_text()) for p in sorted((root / GUIDES).glob("*.json"))]
    probe = json.loads(probe_path.read_text())
    platform = read_platform(root, platform_path)
    data, graph, identity, equipment, paths = build_facts(root, pack, guides, probe, platform)
    if probe["pack_count"] != len(pack["exercises"]):
        raise RuntimeError("Probe incohérent avec le catalogue courant")
    if platform and {r["exercise_id"] for r in platform["exercises"]} != {e["id"] for e in pack["exercises"]}:
        raise RuntimeError("ID perdu dans la preuve Android")
    issues = validate(pack, guides, probe, json.loads((root / MEDIA).read_text()), root)
    issues.extend(dict(code=i["code"], location="media:"+i["asset_id"], severity=i["severity"]) for i in probe["media_issues"])
    selectors, source_issues = source_selectors(root, paths)
    issues.extend(source_issues)
    tool_paths = [str(p.relative_to(root)) for p in sorted((root/"tools/pedagogy").glob("*.py"))] + ["tools/pedagogy/PedagogyProbe.kt", "build.gradle.kts"] + [m+"/build.gradle.kts" for m in MODULES]
    manifest = {path:sha(root/path) for path in sorted(set(paths + tool_paths + ["tools/build_pack.py", "tools/exercise_guides.py", "tools/extended_guides.py", "tools/catalogue_v04.py"]))}
    data["source_manifest_sha256"] = hashlib.sha256(canonical_json(manifest).encode()).hexdigest()
    data["validation_issues"] = issues
    table = io.StringIO()
    writer = csv.writer(table, lineterminator="\n")
    writer.writerow(["exercise_id","fr","priority","template_count","template_steps","template_sets","guided_tests","guide_2027","pedagogy_tier","essential_sheet","coached","renderer_2027","legacy_visual","anatomy","equipment_ids","load_kinds","unilateral","blocks","readiness"])
    for r in data["exercises"]:
        u,c=r["usage"],r["coverage"]
        writer.writerow([r["exercise_id"],r["fr"],r["priority"],u["template_count"],u["template_step_occurrences"],u["template_set_occurrences"],
            "|".join(u["guided_test_ids"]),c["guide_2027"],c["pedagogy_tier"],c["essential_sheet"],c["coached"],c["renderer_2027"],c["legacy_visual"],c["anatomy_mapping"],"|".join(r["equipment_ids"]),
            "|".join(r["load_kinds"]),r["unilateral"],"|".join(u["blocks"]),"|".join(r["readiness"])])
    files = {"inventory.json":compact_json(data), "usage-graph.jsonl":"".join(json.dumps(u,ensure_ascii=False,sort_keys=True,allow_nan=False)+"\n" for u in graph),
        "coverage.csv":table.getvalue(), "identities.json":canonical_json(identity), "equipment.json":canonical_json(equipment),
        "runtime-facts.json":compact_json(probe), "source-manifest.json":canonical_json(manifest)}
    files["runtime-selectors.json"]=canonical_json(selectors)
    if platform:
        files["android-sketches.json"] = canonical_json(platform)
    totals=data["totals"]
    md=["PRÉPARATION WORK — NON NORMATIVE", "", "Faits générés ; présence ≠ qualité pédagogique. Voir inventory.json pour les limites de portée.", "",
        "| Fait | Nombre |", "| --- | ---: |"]
    md.extend(f"| {k} | {v} |" for k,v in totals.items() if not isinstance(v,dict))
    md += ["", "| Priorité factuelle | Exercices |", "| --- | ---: |"]
    md.extend(f"| {k} | {v} |" for k,v in totals["priorities"].items())
    md += ["", "P1 sans guide 2027 — ordre par nombre de modèles fixes, puis ID ; aucun score :", "",
        "| ID | Modèles fixes | Tests guidés |", "| --- | --- | --- |"]
    p1=sorted((r for r in data["exercises"] if r["priority"]=="P1" and not r["coverage"]["guide_2027"]),key=lambda r:(-r["usage"]["template_count"],r["exercise_id"]))
    md.extend(f"| {r['exercise_id']} | {', '.join(r['usage']['template_ids']) or '—'} | {', '.join(r['usage']['guided_test_ids']) or '—'} |" for r in p1)
    md += ["", "Les occurrences des fixtures générées sont séparées des fréquences des modèles fixes. Aucun programme actif, réalisé ou état privé n'est déduit.", ""]
    files["SUMMARY.md"]="\n".join(md)
    return files, data


def query(args):
    data = json.loads((args.output / "inventory.json").read_text())
    equipment = {e["equipment_id"]: e for e in json.loads((args.output/"equipment.json").read_text())}
    if args.machines_without_guide:
        rows=[e for e in equipment.values() if (e["load_kind"]=="MACHINE" or e["equipment_id"]=="smith") and not e["guide_2027_ids"]]
        print(canonical_json(rows[:args.limit] if args.limit else rows), end=""); return
    rows = data["exercises"]
    if args.priority: rows=[r for r in rows if r["priority"]==args.priority]
    if args.without_guide: rows=[r for r in rows if not r["coverage"]["guide_2027"]]
    if args.without_visual: rows=[r for r in rows if not r["coverage"]["renderer_2027"]]
    if args.equipment: rows=[r for r in rows if args.equipment in r["equipment_ids"]]
    if args.load_kind: rows=[r for r in rows if args.load_kind in r["load_kinds"]]
    if args.family: rows=[r for r in rows if any(m["family"]==args.family for m in r["usage"]["dynamic_membership"])]
    if args.anatomy_complete: rows=[r for r in rows if r["coverage"]["anatomy_mapping"] and all(any(v["shape_count"]>0 for v in data["structure_drawability"][sid].values()) for sid in r["coverage"]["anatomy_drawability_ids"])]
    rows.sort(key=lambda r:(r["priority"],-r["usage"]["template_count"],-len(r["usage"]["guided_test_ids"]),r["exercise_id"]))
    if args.limit: rows=rows[:args.limit]
    print(canonical_json(rows if args.full else [dict(exercise_id=r["exercise_id"],fr=r["fr"],priority=r["priority"],templates=r["usage"]["template_ids"],tests=r["usage"]["guided_test_ids"],readiness=r["readiness"]) for r in rows]),end="")


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command",choices=["build","check","validate","query"],nargs="?",default="build")
    parser.add_argument("--output",type=Path,default=DEFAULT_OUTPUT)
    parser.add_argument("--platform-facts",type=Path,help="Fresh Android registry export from PedagogyInventoryPlatformTest")
    parser.add_argument("--priority",choices=["P1","P2","P3","P4"])
    parser.add_argument("--without-guide",action="store_true")
    parser.add_argument("--without-visual",action="store_true",help="Without the 2027 renderer (legacy sketch tracked separately)")
    parser.add_argument("--equipment");parser.add_argument("--load-kind");parser.add_argument("--family")
    parser.add_argument("--anatomy-complete",action="store_true");parser.add_argument("--machines-without-guide",action="store_true")
    parser.add_argument("--limit",type=int,default=0);parser.add_argument("--full",action="store_true")
    args=parser.parse_args()
    if args.command=="query":
        query(args);return
    # A cache never supplies old facts: compile fingerprint covers source, transitive modules,
    # compiler jars and Java; actual runtime/resource decoding is executed every build/check.
    probe=ROOT/"build/pedagogy/probe.json"
    run_probe(ROOT,probe)
    files,data=outputs(ROOT,probe,args.platform_facts)
    if args.command=="check":
        mismatches=[name for name,text in files.items() if not (args.output/name).is_file() or (args.output/name).read_text()!=text]
        # Prevent a stale Android file in an otherwise regenerated pure-only output.
        if not args.platform_facts and (args.output/"android-sketches.json").exists():
            raise RuntimeError("Préciser --platform-facts pour vérifier l'export Android existant, ou employer un dossier pure-only distinct")
        if mismatches: raise RuntimeError("Artefacts périmés : "+", ".join(mismatches))
    elif args.command=="build":
        args.output.mkdir(parents=True,exist_ok=True)
        if not args.platform_facts and (args.output/"android-sketches.json").exists():
            raise RuntimeError("Export Android présent : préciser --platform-facts ou employer un autre dossier; aucun fichier effacé")
        for name,text in files.items(): (args.output/name).write_text(text)
    print(canonical_json(dict(totals=data["totals"],issues=data["validation_issues"])),end="")
    if any(i.get("severity")!="REVIEW" for i in data["validation_issues"]):
        raise RuntimeError("Incohérences de données détectées; aucun contenu corrigé automatiquement")


if __name__=="__main__":
    try: main()
    except (RuntimeError,subprocess.CalledProcessError) as error:
        sys.exit(str(error))
