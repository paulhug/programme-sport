#!/usr/bin/env python3
"""Contrôle statique du périmètre de ce lot ; ne constitue pas un test Kotlin."""
import json
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[4]
HERE = Path(__file__).resolve().parent
reference = json.loads((HERE / "frontiere-grok.json").read_text())
changed = subprocess.check_output(["git", "diff", "--name-only", reference["base"]], cwd=ROOT, text=True).splitlines()
changed += subprocess.check_output(["git", "ls-files", "--others", "--exclude-standard"], cwd=ROOT, text=True).splitlines()
changed = sorted(set(changed))
assert changed, "Aucun changement à contrôler"
assert not set(changed).intersection(reference["protectedFiles"]), "Fichier appartenant au lot Outdoor modifié"
assert all(path.startswith(("domain-model/", "engine-core/", "data-local/", "docs/evidence/codex/sport52-54-journal-20261018/")) for path in changed), "Hors périmètre"
assert not any(Path(path).name in ("gradle.lockfile", "verification-metadata.xml") for path in changed)
# Contrôle des nouvelles déclarations principales : ne pas recopier un second moteur.
names = ["SportDirector", "SportPlanner", "AssessmentBatteryEngine", "BikeReferences", "BrickPrograms", "LongDistanceCalibration", "SportJournalSnapshot", "SportJournalValidation", "AssessmentBattery", "SportEngagement", "BatteryResultLink"]
main_sources = [p for module in ("domain-model", "engine-core") for p in (ROOT / module / "src/main").rglob("*.kt")]
for name in names:
    declarations = [p for p in main_sources if re.search(r"^(?:(?:data|sealed|enum)\s+)?(?:class|object)\s+" + name + r"\b", p.read_text(), re.M)]
    assert len(declarations) == 1, f"Déclaration {name} : {len(declarations)}"
print(f"OK : {len(changed)} fichiers dans le périmètre, aucun chevauchement Outdoor ; {len(names)} déclarations uniques ; empreintes et verrous Gradle inchangés.")
