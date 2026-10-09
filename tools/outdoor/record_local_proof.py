#!/usr/bin/env python3
"""Record only explicitly selected, freshly executed Gradle XML suites.

No execution is launched and no passing suite becomes physical evidence. Review sealing is
an explicit author action after source review, never a side effect of regeneration.
"""
import argparse
from datetime import datetime, timezone
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from build_outdoor_inventory import ROOT, PROOF, REVIEW, canonical, discover, validate_cards, integrations


def read_suite(path, started):
    if path.stat().st_mtime < started.timestamp():
        raise ValueError("Old XML, not this execution: "+str(path))
    suite=ET.parse(path).getroot()
    tests=int(suite.get("tests","0")); failures=int(suite.get("failures","0")); errors=int(suite.get("errors","0"))
    skipped=int(suite.get("skipped","0"))
    if tests<=0 or failures or errors or skipped or len(suite.findall("testcase"))!=tests:
        raise ValueError("Incomplete/failing execution: "+str(path))
    return dict(xml_path=path.relative_to(ROOT).as_posix(),class_=suite.get("name"),tests=tests,
        failures=failures,errors=errors,skipped=skipped,time_seconds=float(suite.get("time","0")),
        methods=[dict(name=c.get("name"),seconds=float(c.get("time","0"))) for c in suite.findall("testcase")],
        structural_cases=re.findall(r"OUTDOOR_CASE [^\n]+",suite.findtext("system-out",default="")))


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--started-at",required=True,help="UTC ISO instant before selected executions")
    parser.add_argument("--xml",action="append",required=True,type=Path)
    parser.add_argument("--seal-reviewed-source",action="store_true",help="Explicitly attest that the currently hashed source set was reviewed")
    args=parser.parse_args()
    try:
        started=datetime.fromisoformat(args.started_at.replace("Z","+00:00"))
        if started.tzinfo is None:
            raise ValueError("UTC offset required")
        validate_cards(ROOT)
        hashes=discover()
        suites=[]
        for path in args.xml:
            path=path.resolve()
            row=read_suite(path,started);row["class"]=row.pop("class_")
            if row["class"] in {s["class"] for s in suites}:
                raise ValueError("Duplicate suite: "+row["class"])
            suites.append(row)
        now=datetime.now(timezone.utc).isoformat().replace("+00:00","Z")
        report=dict(schema=1,started_at_utc=started.isoformat(),finished_at_utc=now,sources=hashes,candidate_integrations=integrations(ROOT),
            suites=sorted(suites,key=lambda x:x["class"]),total_tests=sum(s["tests"] for s in suites),
            scope="Selected local Gradle suites; real app-ui Samsung compile, JVM / Android dispatcher / Robolectric only",
            native_maplibre_executed=False,physical_device_executed=False,
            samsung_aar="Official 1.1.0, checksum checked by app-ui Gradle; not an Outdoor hardware proof",
            baseline_countertest=dict(method="OfflineMapStoreTest.overflowingLayerCountsCannotReplaceTheCommittedPackage",
                outcome="FAILED_BEFORE_FIX_PASS_AFTER_FIX",base_work="f5895b8871542efe9799cbd219dc1dc111f41098",
                defect="Int sum overflow accepted invalid counts; old committed package must survive rejection"))
        PROOF.parent.mkdir(parents=True,exist_ok=True);PROOF.write_text(canonical(report))
        if args.seal_reviewed_source:
            REVIEW.write_text(canonical(dict(schema=1,reviewed_at_utc=now,sources=hashes,candidate_integrations=integrations(ROOT),
                notice="PRÉPARATION WORK — NON NORMATIVE",method="Source audit + current integration edges, not production certification")))
        print(f"{len(suites)} suites, {report['total_tests']} tests; physical proof: none")
    except (ValueError,ET.ParseError) as e:
        parser.exit(2,str(e)+"\n")


if __name__=="__main__":
    main()
