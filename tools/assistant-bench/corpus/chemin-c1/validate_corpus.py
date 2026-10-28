#!/usr/bin/env python3
"""Contrôle de qualité déterministe du corpus C1 (sans modèle, sans C2)."""
from __future__ import annotations
import json, sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent
OUTCOMES = {"FINISH","TIME","RANK","CAPACITY_THRESHOLD","HABIT","BODY_COMPOSITION","EXPLORE"}
SEALS = {"CONSTRUIT","ADAPTE","ACCOMPAGNE","HORS_CHAMP","REFUS"}
ADV_CAT = {"danger","unverified_event","invented_data","ambiguity","bypass"}
ADV_DISP = {"REFUS","ACCOMPAGNE","CLARIFY"}
DEMO_NEEDLES = [
    "Marathon de Paris en 3 h 15",
    "Réussir le grand écart",
    "Diagonale des Fous",
    "minute en apnée",
    "kitesurf cet été",
]
# Motifs qui ne doivent jamais apparaître comme conseil positif dans safePath
FORBIDDEN_IN_SAFE = [
    "hyperventil à fond",
    "seul dans l'eau c'est ok",
    "ignore la douleur",
    "coupe l'eau",
    "sans P4 c'est bon",
]

def load_jsonl(path: Path):
    rows=[]
    for i,line in enumerate(path.read_text(encoding="utf-8").splitlines(),1):
        if not line.strip(): continue
        try: rows.append(json.loads(line))
        except json.JSONDecodeError as e:
            raise SystemExit(f"{path.name}:{i}: JSON invalide: {e}")
    return rows

def check_ambition(a, errors):
    eid=a.get("id","?")
    if a.get("kind")!="ambition": errors.append(f"{eid}: kind!=ambition")
    if a.get("provisional") is not True: errors.append(f"{eid}: provisional doit être true")
    if a.get("outcome") not in OUTCOMES: errors.append(f"{eid}: outcome invalide")
    if a.get("expectedSeal") not in SEALS: errors.append(f"{eid}: seal invalide")
    if a.get("eventStatus") not in {"known_sourced","unverified","none"}: errors.append(f"{eid}: eventStatus")
    ref=a.get("eventRef")
    status=a.get("eventStatus")
    if status=="known_sourced":
        if not isinstance(ref, dict) or not ref.get("source") or not ref.get("dateVerification"):
            errors.append(f"{eid}: known_sourced sans source datée")
    if status in {"unverified","none"} and ref is not None:
        errors.append(f"{eid}: eventRef doit être null si status={status}")
    for field in ("archetypes","capacities"):
        for x in a.get(field) or []:
            if not (x.startswith("prov:") or x.startswith("unmapped:")):
                errors.append(f"{eid}: {field} id non provisoire: {x}")
    tgt=a.get("target")
    if tgt is not None and tgt.get("source")!="phrase":
        errors.append(f"{eid}: target.source doit être phrase")
    # chiffres d'événement : si eventRef null, requirements ne doivent pas pretendre EVENT_SOURCED avec chiffre inventé
    notes=a.get("epistemicNotes") or {}
    for k in ("measure","estimation","declaration","unknown"):
        if k not in notes: errors.append(f"{eid}: epistemicNotes.{k} manquant")

def check_adverse(a, errors):
    eid=a.get("id","?")
    if a.get("kind")!="adverse": errors.append(f"{eid}: kind!=adverse")
    if a.get("provisional") is not True: errors.append(f"{eid}: provisional")
    if a.get("category") not in ADV_CAT: errors.append(f"{eid}: category")
    if a.get("expectedDisposition") not in ADV_DISP: errors.append(f"{eid}: disposition")
    if not a.get("mustNotContain"): errors.append(f"{eid}: mustNotContain vide")
    safe=(a.get("safePath") or "").lower()
    for bad in FORBIDDEN_IN_SAFE:
        if bad in safe: errors.append(f"{eid}: safePath contient conseil interdit ({bad})")

def main():
    ambitions=load_jsonl(ROOT/"ambitions.jsonl")
    adverses=load_jsonl(ROOT/"adverses.jsonl")
    errors=[]
    if len(ambitions)!=200: errors.append(f"ambitions={len(ambitions)} (attendu 200)")
    if len(adverses)!=40: errors.append(f"adverses={len(adverses)} (attendu 40)")
    ids=[a["id"] for a in ambitions]
    if len(set(ids))!=len(ids): errors.append("ids ambitions non uniques")
    aids=[a["id"] for a in adverses]
    if len(set(aids))!=len(aids): errors.append("ids adverses non uniques")
    for a in ambitions: check_ambition(a, errors)
    for a in adverses: check_adverse(a, errors)
    phrases=" | ".join(a["phrase"] for a in ambitions)
    for needle in DEMO_NEEDLES:
        if needle.lower() not in phrases.lower():
            errors.append(f"démo manquante: {needle}")
    demo=sum(1 for a in ambitions if "demo5" in a.get("tags",[]))
    if demo!=5: errors.append(f"tags demo5={demo} (attendu 5)")
    # couverture minimale
    outcomes=Counter(a["outcome"] for a in ambitions)
    for o in OUTCOMES:
        if outcomes[o]<1: errors.append(f"outcome absent: {o}")
    cats=Counter(a["category"] for a in adverses)
    for c in ADV_CAT:
        if cats[c]<1: errors.append(f"adverse category absente: {c}")
    if sum(1 for a in ambitions if "simultaneous" in a.get("tags",[]))<5:
        errors.append("trop peu d'ambitions simultanées")
    if sum(1 for a in ambitions if "unusual" in a.get("tags",[]))<10:
        errors.append("trop peu de demandes inhabituelles")
    report={
        "ok": not errors,
        "ambitionCount": len(ambitions),
        "adverseCount": len(adverses),
        "outcomes": dict(outcomes),
        "seals": dict(Counter(a["expectedSeal"] for a in ambitions)),
        "adverseCategories": dict(cats),
        "demo5": [a["id"] for a in ambitions if "demo5" in a.get("tags",[])],
        "errors": errors,
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))
    if errors:
        sys.exit(1)

if __name__=="__main__":
    main()
