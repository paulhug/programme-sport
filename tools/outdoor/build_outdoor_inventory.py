#!/usr/bin/env python3
"""Generate review-bound Outdoor facts from actual files. Never configures product Experience.

Source/API/URL/SavedState discovery is lexical, not an AST or a proof of runtime execution.
Code-review conclusions and test snapshots are separately fingerprinted. Drift invalidates
their currency; it never silently refreshes a maturity label or invents private routes.
"""
import argparse
import collections
import csv
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import sys

from capabilities import CARDS, ROOT, IMPLEMENTED

OUTPUT=ROOT/"docs/generated/outdoor-2027"
REVIEW=ROOT/"tools/outdoor/review.json"
PROOF=ROOT/"docs/evidence/outdoor-2027-work-preparation/local-tests.json"
CANDIDATES=("map-v2","navigation-v2","route-safety-v2","route-export-v2")
MATURITIES={"PRODUCTION READY LOCALE",IMPLEMENTED,"SIMULÉ / ROBOLECTRIC UNIQUEMENT",
    "À VALIDER GALAXY","INCOMPLET","ABSENT","SUPERSEDED"}


def canonical(value):
    return json.dumps(value,ensure_ascii=False,sort_keys=True,indent=2,allow_nan=False)+"\n"


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def discover(root=ROOT):
    tracked=subprocess.check_output(["git","ls-files","-z"],cwd=root).decode().split("\0")
    selected=set()
    name=re.compile(r"^(?:Outdoor|NativeMap|Map|Route|Gpx|Offline|Bicycle|Geo|Nearby|Terrain|SafeTile)")
    classes={t for c in CARDS for t in c["test_classes"]}
    for p in tracked:
        if not p:
            continue
        if ("/src/main/" in p and p.endswith(".kt") and
                (p.split("/")[0] in CANDIDATES or name.match(Path(p).stem))):
            selected.add(p)
        if "/src/test/" in p and p.endswith(".kt") and (p.split("/")[0] in CANDIDATES or Path(p).stem in classes):
            selected.add(p)
    # Newly added tests are real inputs before staging too. Other unrelated files are untouched.
    for module in ["engine-core","connectors","data-local","app-ui",*CANDIDATES]:
        for p in (root/module/"src/test").rglob("*.kt"):
            if p.stem in classes or module in CANDIDATES:
                selected.add(p.relative_to(root).as_posix())
        for p in (root/module/"src/main").rglob("*.kt"):
            if module in CANDIDATES or name.match(p.stem):
                selected.add(p.relative_to(root).as_posix())
    for c in CARDS:
        selected.update(s["path"] for s in c["sources"])
        selected.update(c["contracts"])
    selected.update(["app-ui/build.gradle.kts","app-ui/src/main/AndroidManifest.xml",
        "docs/PLATFORM-2027-VALIDATION.md","tools/outdoor/capabilities.py"])
    selected.update(p.relative_to(root).as_posix() for p in (root/"tools/outdoor").glob("*.py"))
    selected.update(["domain-model/build.gradle.kts","engine-core/build.gradle.kts",
        "connectors/build.gradle.kts","data-local/build.gradle.kts"])
    selected.update(p for p in tracked if p.startswith("domain-model/src/main/") and p.endswith(".kt"))
    for module in CANDIDATES:
        selected.add(module+"/build.gradle.kts")
    selected.update(p for p in tracked if p.startswith("connectors/src/test/resources/run52-public-trek/") and p.endswith(".json"))
    missing=sorted(p for p in selected if not (root/p).is_file())
    if missing:
        raise ValueError("Source/contrat absent, inventaire refusé : "+", ".join(missing))
    return {p:digest(root/p) for p in sorted(selected)}


def declarations(text):
    return sorted(set(re.findall(r"\b(?:data\s+class|enum\s+class|sealed\s+interface|class|interface|object|fun)\s+(\w+)",text)))


def lexical_facts(root, hashes):
    files=[]; saved=[]; urls=[]; constants=[]; fixtures=[]
    for path,sha in hashes.items():
        text=(root/path).read_text()
        if path.startswith("connectors/src/test/resources/run52-public-trek/") and path.endswith(".json"):
            data=json.loads(text)
            geometry=data.get("geometry",{}) if isinstance(data,dict) else {}
            coords=geometry.get("coordinates",[])
            fixtures.append(dict(path=path,sha256=sha,bytes=(root/path).stat().st_size,
                geometry_type=geometry.get("type"),points=len(coords) if geometry.get("type")=="LineString" else None,
                points_with_altitude=sum(len(p)>=3 for p in coords) if geometry.get("type")=="LineString" else None,
                evidence="PUBLIC_ARCHIVED_RESPONSE_NOT_LIVE_OR_PRIVATE_OFFLINE_PACKAGE"))
        if not path.endswith(".kt") or "/src/main/" not in path:
            continue
        files.append(dict(path=path,sha256=sha,declarations=declarations(text),
            imports=sorted(set(re.findall(r"^import\s+([\w.*]+)",text,re.M)))))
        for line,raw in enumerate(text.splitlines(),1):
            constant=re.search(r'\bconst\s+val\s+(\w+)\s*=\s*(.+)',raw)
            if constant:
                constants.append(dict(path=path,line=line,name=constant[1],expression=constant[2].strip(),scope="source_expression_not_evaluated"))
            if "rememberSaveable" in raw or re.search(r"\bremember\s*(?:\(|\{)",raw):
                variable=re.search(r"\b(?:var|val)\s+(\w+)",raw)
                if variable:
                    saved.append(dict(path=path,line=line,variable=variable[1],
                        declaration="rememberSaveable" if "rememberSaveable" in raw else "remember",
                        code=raw.strip()))
            for url in re.findall(r'https?://[^\s"<>]+',raw):
                urls.append(dict(path=path,line=line,literal=url,scope="lexical_source_literal_not_request_trace"))
    manifest=(root/"app-ui/src/main/AndroidManifest.xml").read_text()
    permissions=[dict(name=m[1],removed='tools:node="remove"' in m[0]) for m in
        re.finditer(r'<uses-permission\b[^>]*android:name="([^"]+)"[^>]*/>',manifest)]
    versions=re.findall(r'implementation\("(org\.maplibre[^"\n]+)"\)',(root/"app-ui/build.gradle.kts").read_text())
    return dict(files=files,savedstate_declarations=saved,network_literals=urls,constant_declarations=constants,public_fixtures=fixtures,
        android_permissions=permissions,maplibre_dependencies=versions,
        offline_private_zones=None,offline_private_zones_reason="Pas d'accès au stockage privé d'un appareil ; aucun paquet utilisateur inventé.")


def integrations(root):
    # Actual build/import edges, not transitive test classpaths or interfaces claiming an adapter.
    main=list((root/"app-ui/src/main").rglob("*.kt"))
    imports="\n".join(p.read_text() for p in main)
    gradle=(root/"app-ui/build.gradle.kts").read_text()
    packages={"map-v2":"map","navigation-v2":"navigation","route-safety-v2":"safety","route-export-v2":"export"}
    return [dict(module=m,app_ui_direct_dependency=bool(re.search(r'project\(":'+re.escape(m)+r'"\)',gradle)),
        app_ui_import=bool(re.search(r'^import com\.programmesport\.'+package+r'\.',imports,re.M)))
        for m,package in packages.items()]


def validate_cards(root, cards=CARDS):
    ids=[c["id"] for c in cards]
    if len(ids)!=len(set(ids)):
        raise ValueError("Duplicate capability ID")
    tests={p.stem for p in root.glob("*/src/test/**/*.kt")}
    for c in cards:
        if c["reviewed_maturity"] not in MATURITIES:
            raise ValueError("Unknown maturity: "+c["id"])
        for s in c["sources"]:
            path=root/s["path"]
            if not path.is_file() or s["anchor"] not in path.read_text():
                raise ValueError("Unknown/stale source anchor: "+c["id"]+" "+str(s))
        for p in c["contracts"]:
            if not (root/p).is_file():
                raise ValueError("Unknown contract: "+p)
        for test in c["test_classes"]:
            if test not in tests:
                raise ValueError("Unknown test locator: "+test)


def build(root=ROOT, review=None, proof=None):
    validate_cards(root)
    hashes=discover(root)
    review=review if review is not None else json.loads((root/REVIEW.relative_to(ROOT)).read_text())
    proof=proof if proof is not None else json.loads((root/PROOF.relative_to(ROOT)).read_text())
    edges=integrations(root)
    current=review.get("sources")==hashes and review.get("candidate_integrations")==edges
    changed=sorted(p for p in set(hashes)|set(review.get("sources",{})) if hashes.get(p)!=review.get("sources",{}).get(p))
    proof_current=proof.get("sources")==hashes and proof.get("candidate_integrations")==edges
    rows=[]
    for c in CARDS:
        row=dict(c)
        row["review_status"]="CURRENT_SOURCE_REVIEW" if current else "STALE_REVIEW_REAUDIT_REQUIRED"
        row["maturity"]=c["reviewed_maturity"] if current else IMPLEMENTED
        row["maturity_labels"]=[row["maturity"]]+(["À VALIDER GALAXY"] if c["galaxy_required"] else [])
        row["source_evidence"]=[]
        for s in c["sources"]:
            lines=(root/s["path"]).read_text().splitlines()
            index=next(i for i,line in enumerate(lines) if s["anchor"] in line)
            row["source_evidence"].append(dict(path=s["path"],line=index+1,sha256=hashes[s["path"]],
                code="\n".join(lines[max(0,index-1):index+3])))
        matches=[t for t in proof.get("suites",[]) if t["class"].split(".")[-1] in c["test_classes"]]
        row["local_proof"]=matches
        row["proof_status"]="CURRENT_TARGETED_LOCAL_EXECUTION" if proof_current and matches else "STALE_OR_NOT_EXECUTED_THIS_LOT"
        row["last_local_execution_utc"]=proof.get("finished_at_utc") if proof_current and matches else None
        row["historical_evidence"]="docs/PLATFORM-2027-VALIDATION.md (source refs in document; never upgraded by this inventory)"
        row["physical_proof"]="OPEN_GALAXY" if c["galaxy_required"] else "NOT_ESTABLISHED_BY_THIS_LOT"
        # Review text is displayed as review text; stale conclusions remain visible, never authoritative.
        rows.append(row)
    return dict(schema=1,notice="PRÉPARATION WORK — NON NORMATIVE",review_current=current,
        review_date=review.get("reviewed_at_utc"),changed_since_review=changed,proof_current=proof_current,
        capabilities=rows,source_manifest=hashes,lexical_facts=lexical_facts(root,hashes),
        candidate_integrations=edges,physical_evidence=None,
        private_storage_observed=False,production_ready_global_count=0)


def select(data,topic=None,maturity=None,layer=None,text=None,galaxy=False,local_proof=False):
    return [c for c in data["capabilities"] if
        (not topic or topic in c["topics"]) and (not maturity or maturity in c["maturity_labels"]) and
        (not layer or layer.casefold() in c["layer"].casefold()) and
        (not text or text.casefold() in canonical(c).casefold()) and
        (not galaxy or c["galaxy_required"]) and
        (not local_proof or c["proof_status"]=="CURRENT_TARGETED_LOCAL_EXECUTION")]


def summary(data):
    lines=["PRÉPARATION WORK — NON NORMATIVE","", "# Inventaire Outdoor généré", "",
        f"{len(data['capabilities'])} capacités ; {len(data['source_manifest'])} fichiers empreintés. Revue courante : {data['review_current']} ; preuves locales courantes : {data['proof_current']}.",
        "Aucune capacité Outdoor globale déclarée production-ready. JNI/GPU/appareil physique non exécutés. Les conclusions sont une revue de code datée, jamais un contrat Experience.","",
        "| ID / capacité | Maturité revue | Couche | Preuve exécutée dans ce lot | Galaxy |",
        "|---|---|---|---|---|"]
    for c in data["capabilities"]:
        proof=", ".join(t["class"].split(".")[-1]+":"+str(t["tests"]) for t in c["local_proof"]) or "Non rejoué"
        lines.append(f"| {c['id']} — {c['title']} | {c['maturity']} | {c['layer']} | {proof} ({c['proof_status']}) | {'Ouvert' if c['galaxy_required'] else 'Sans preuve physique'} |")
    for c in data["capabilities"]:
        lines += ["",f"## {c['id']} — {c['title']}","",c["reviewed_facts"],"",c["limits"],"",
            "Sources : "+", ".join(f"`{s['path']}:{s['line']}`" for s in c["source_evidence"]),
            "Contrats : "+", ".join(c["contracts"]),
            "Dernière exécution locale liée : "+str(c["last_local_execution_utc"])+" ; "+c["proof_status"]+" ; "+c["review_status"]+"."]
    return "\n".join(lines)+"\n"


def write(data,out):
    out.mkdir(parents=True,exist_ok=True)
    (out/"inventory.json").write_text(canonical(data))
    (out/"source-manifest.json").write_text(canonical(data["source_manifest"]))
    (out/"SUMMARY.md").write_text(summary(data))
    stream=io.StringIO(newline="")
    writer=csv.writer(stream,lineterminator="\n")
    writer.writerow(["id","title","topics","maturity","layer","review_status","proof_status","galaxy_required","sources","contracts","limits"])
    for c in data["capabilities"]:
        writer.writerow([c["id"],c["title"]," ".join(c["topics"]),c["maturity"],c["layer"],c["review_status"],
            c["proof_status"],c["galaxy_required"],";".join(s["path"] for s in c["sources"]),";".join(c["contracts"]),c["limits"]])
    (out/"capabilities.csv").write_text(stream.getvalue())


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path,default=OUTPUT)
    parser.add_argument("--query",action="store_true")
    parser.add_argument("--topic")
    parser.add_argument("--maturity",choices=sorted(MATURITIES))
    parser.add_argument("--layer")
    parser.add_argument("--text")
    parser.add_argument("--galaxy",action="store_true")
    parser.add_argument("--local-proof",action="store_true")
    args=parser.parse_args()
    try:
        data=build()
        if args.query:
            print(canonical(select(data,args.topic,args.maturity,args.layer,args.text,args.galaxy,args.local_proof)),end="")
        else:
            write(data,args.output)
            print(f"{len(data['capabilities'])} capacités ; review_current={data['review_current']} ; proof_current={data['proof_current']}")
    except (ValueError,FileNotFoundError,json.JSONDecodeError) as e:
        parser.exit(2,str(e)+"\n")


if __name__=="__main__":
    main()
