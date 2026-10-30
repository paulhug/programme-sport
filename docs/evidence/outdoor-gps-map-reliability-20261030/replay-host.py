#!/usr/bin/env python3
"""Rejoue exactement les classes du reçu hôte (un échec central connu est attendu)."""
import json,subprocess,os
from pathlib import Path
receipt=json.loads((Path(__file__).parent/"host/cases.json").read_text())
for module in ["domain-model","engine-core","app-ui","connectors"]:
    classes=sorted({c["classname"] for c in receipt["cases"] if c["module"]==module})
    task=":"+module+(":testDebugUnitTest" if module in ["app-ui","connectors"] else ":test")
    args=[os.environ.get("OUTDOOR_GRADLE","./gradlew"),task,"--max-workers=2","--dependency-verification=strict","--no-daemon","--console=plain"]
    for name in classes: args += ["--tests",name]
    result=subprocess.run(args)
    if result.returncode: raise SystemExit(result.returncode)
