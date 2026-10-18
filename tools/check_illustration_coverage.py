#!/usr/bin/env python3
"""Audit du catalogue courant, séparé du snapshot graphique L-CL-24 immuable."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def audit(historical, catalogue, declarations):
    issues = []
    if set(declarations) != {"historicalVersion", "entries"}:
        issues.append("Schéma des déclarations invalide")
    if declarations.get("historicalVersion") != historical["version"]:
        issues.append("Référence du snapshot historique incorrecte")
    entries = declarations.get("entries", {})
    current = {exercise["id"] for exercise in catalogue["exercises"]}
    reviewed = set(historical["entries"])
    issues.extend(f"{key} : couverture non déclarée" for key in sorted(current - reviewed - entries.keys()))
    issues.extend(f"{key} : déclaration superposée au snapshot historique" for key in sorted(entries.keys() & reviewed))
    issues.extend(f"{key} : déclaration absente du catalogue" for key in sorted(entries.keys() - current))
    for key, value in sorted(entries.items()):
        if set(value) != {"reasonFr", "catalogueReference"}:
            issues.append(f"{key} : une déclaration sans image ne peut porter de verdict graphique")
        if any(not isinstance(value.get(field), str) or not value[field].strip()
               for field in ("reasonFr", "catalogueReference")):
            issues.append(f"{key} : justification ou référence absente")
    return issues


def main():
    resources = ROOT / "exercise-visual-2027/src/main/resources"
    historical = json.loads((resources / "illustration-review-2027.json").read_text())
    catalogue = json.loads((ROOT / "content/src/main/resources/base-fr.json").read_text())
    declarations = json.loads((resources / "unillustrated-exercises-2027.json").read_text())
    issues = audit(historical, catalogue, declarations)
    for issue in issues:
        print(issue)
    if issues:
        raise SystemExit(1)
    print(f"Catalogue : {len(catalogue['exercises'])} exercices ; snapshot : {len(historical['entries'])} entrées ; "
          f"{len(declarations['entries'])} absence d'image explicitement déclarée. Aucun verdict ajouté au snapshot.")


if __name__ == "__main__":
    main()
