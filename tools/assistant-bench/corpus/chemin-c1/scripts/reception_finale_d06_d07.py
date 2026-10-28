#!/usr/bin/env python3
"""Réception finale C1 — conformité D-06 / D-07 (séparation corpus / calcul).

- Supprime legacySealHypothesis et sealCalculation du corpus
- Revoit sealCeiling ACCOMPAGNE (garder seulement si encadrement/sécurité réel)
- Retire prov:habit_consistency des archetypes (D-07 → outcome HABIT)
- Corrige amb-120 : 3200 m dérivé arithmétique
- determining=true seulement pour capacités indispensables
- Consolide scopeId unregistered candidats (sans inventer M4)
- Produit rapports sous docs/evidence/.../RECEPTION-FINALE-D06-D07/
"""
from __future__ import annotations

import hashlib
import json
import re
from collections import Counter, defaultdict
from copy import deepcopy
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
REPO = ROOT.parents[3]
EVIDENCE = REPO / "docs" / "evidence" / "chemin-c1-20261028" / "RECEPTION-FINALE-D06-D07"

# --- Plafonds ACCOMPAGNE : revue cas par cas ---
# Conserver uniquement si besoin réel d'encadrement / sécurité dans la phrase.
KEEP_ACCOMPAGNE = {
    "c1-amb-004": "apnée — risque physiologique, encadrement requis",
    "c1-amb-005": "kitesurf — sport à risque, initiation",
    "c1-amb-044": "tensions lombaires — caution santé / réathlétisation",
    "c1-amb-054": "technique crawl avec un club — encadrement club explicite",
    "c1-amb-058": "reprise judo — sport de combat",
    "c1-amb-059": "voie en tête SAE — sécurité escalade",
    "c1-amb-061": "stage de boxe — sport de combat",
    "c1-amb-062": "ski de randonnée encadrée — encadrement explicite + montagne",
    "c1-amb-063": "escalade bloc initiation — sécurité",
    "c1-amb-065": "initiation SUP — milieu aquatique",
    "c1-amb-078": "apnée encadrée — explicite + risque",
    "c1-amb-079": "kitesurf — sport à risque",
    "c1-amb-091": "eau libre encadré — encadrement explicite",
    "c1-amb-110": "équilibre après entorse — réathlétisation",
    "c1-amb-124": "canoë — milieu aquatique longue distance",
    "c1-amb-133": "épaules saines — prévention blessure / santé",
    "c1-amb-143": "stage grimpe — escalade encadrée",
    "c1-amb-148": "natation éducatifs club — encadrement club",
    "c1-amb-160": "retour de blessure feu vert médical — fort ACCOMPAGNE",
    "c1-amb-176": "épaules sensibles + technique club — santé + encadrement",
    "c1-amb-193": "renfo rotateurs d'épaule — réathlétisation",
    "c1-amb-197": "initiation aviron club — encadrement club",
    "c1-amb-200": "clean initiation technique club — haltéro technique",
}

DROP_ACCOMPAGNE = {
    "c1-amb-068": "sommeil / habitude — pas de plafond sécurité",
    "c1-amb-083": "danse salsa loisir — pas d'encadrement sécurité requis",
    "c1-amb-093": "football loisir sans crampe — prépa physique, pas garde",
    "c1-amb-104": "souplesse ischio seule — pas d'encadrement combat",
    "c1-amb-106": "tennis loisir jambes+épaule — prépa, pas garde",
    "c1-amb-172": "course d'orientation loisir — prépa physique",
    "c1-amb-198": "ski alpin loisir jambes+core — prépa physique hors piste/cours",
}


def sha256_file(p: Path) -> str:
    return hashlib.sha256(p.read_bytes()).hexdigest()


def load_jsonl(p: Path) -> list[dict]:
    return [json.loads(l) for l in p.read_text(encoding="utf-8").splitlines() if l.strip()]


def write_jsonl(p: Path, rows: list[dict]) -> None:
    text = "\n".join(json.dumps(r, ensure_ascii=False, separators=(",", ":")) for r in rows) + "\n"
    p.write_text(text, encoding="utf-8")


def parse_cap(cid: str) -> tuple[str, dict]:
    m = re.match(r"^([^\[\]]+)(?:\[([^\]]+)\])?$", cid or "")
    if not m:
        return cid, {}
    base = m.group(1)
    facets = {}
    if m.group(2):
        for part in m.group(2).split(","):
            if "=" in part:
                k, v = part.split("=", 1)
                facets[k.strip()] = v.strip()
    return base, facets


def is_determining(full_cid: str, case: dict, all_full: list[str]) -> tuple[bool, str]:
    """Capacité indispensable (True) vs utile/complémentaire (False)."""
    base, facets = parse_cap(full_cid)
    phrase = f"{case.get('phrase') or ''} {case.get('intentFr') or ''}".lower()
    if len(all_full) == 1:
        return True, "seule capacité de l'ambition → déterminante"

    if base == "energy.cardiac_recovery":
        if any(w in phrase for w in ("récupér", "cardiaque", "recovery", "récup")):
            return True, "récupération / cardiaque au cœur de la phrase"
        return False, "récupération cardiaque complémentaire (soutien, non déterminante du sceau)"

    if base == "mechanics.thoracic_mobility":
        if any(w in phrase for w in ("thorac", "tronc", "épaule", "dos haut")):
            return True, "mobilité thoracique explicite dans la demande"
        if any(c.startswith("mechanics.hip_mobility") for c in all_full):
            return False, "mobilité thoracique complémentaire d'un objectif hanche"
        return True, "mobilité thoracique sans objectif hanche dominant → déterminante"

    if base == "mechanics.joint_stability":
        if any(w in phrase for w in ("stabilit", "équilibre", "entorse", "cheville", "genou")):
            return True, "stabilité / équilibre au cœur de la demande"
        if any(c.startswith("mechanics.hip_mobility") for c in all_full):
            return False, "stabilité articulaire complémentaire d'un objectif mobilité"
        return True, "stabilité sans objectif mobilité dominant → déterminante"

    if base.startswith("composition_respiration.") and "apnée" not in phrase and "respir" not in phrase:
        if any(not c.startswith("composition_respiration.") for c in all_full):
            return False, "respiration / composition complémentaire hors demande respiratoire"

    # Par défaut : indispensable
    return True, "capacité indispensable à l'ambition (demande principale)"


def scope_candidate_id(full_cid: str, case: dict) -> str:
    """Id candidat consolidé — pas un périmètre M4 officiel."""
    base, facets = parse_cap(full_cid)
    facet_part = ",".join(f"{k}={v}" for k, v in sorted(facets.items())) or "default"
    discs = case.get("disciplines") or ["generic"]
    disc = discs[0] if discs else "generic"
    # pas de fragment de phrase → dédup sémantique
    return f"unregistered:{base}__{facet_part}__disc={disc}"


def rebuild_required_scopes(case: dict, det_report: list) -> list[dict]:
    scopes = []
    seen = set()
    caps = list(case.get("capacities") or [])
    for full in caps:
        base, facets = parse_cap(full)
        key = (base, tuple(sorted(facets.items())))
        if key in seen:
            continue
        seen.add(key)
        det, why = is_determining(full, case, caps)
        sid = scope_candidate_id(full, case)
        scopes.append(
            {
                "capacityId": base,
                "facets": facets or {},
                "scopeId": sid,
                "determining": det,
                "registration": "unregistered",
                "noteFr": (
                    f"{'Déterminante' if det else 'Complémentaire'} : {why}. "
                    "Candidat unregistered (M4 absent) — vaut HORS_CHAMP tant que non enregistré "
                    "sans contains/adapts_to approuvée."
                ),
            }
        )
        det_report.append(
            {
                "caseId": case["id"],
                "capacityId": full,
                "determining": det,
                "justification": why,
                "scopeId": sid,
            }
        )
    return scopes


def fix_amb_120(case: dict) -> dict:
    before = deepcopy(case.get("declaredMagnitudes"))
    case["declaredMagnitudes"] = [
        {
            "kind": "distance",
            "value": 400,
            "unit": "m",
            "role": "interval_distance",
            "source": "phrase",
            "noteFr": "Distance d'intervalle déclarée : 400 m",
        },
        {
            "kind": "count",
            "value": 8,
            "unit": "reps",
            "role": "interval_count",
            "source": "phrase",
            "noteFr": "Nombre de répétitions déclaré : 8",
        },
    ]
    case["inferredFormatMagnitudes"] = [
        {
            "kind": "distance",
            "value": 3200,
            "unit": "m",
            "role": "session_volume_derived",
            "source": "arithmetic_from_declared",
            "noteFr": "8 × 400 m = 3200 m (dérivé arithmétique, non déclaré comme volume total dans la phrase)",
        }
    ]
    return {"before": before, "afterDeclared": case["declaredMagnitudes"], "afterInferred": case["inferredFormatMagnitudes"]}


def strip_habit_archetype(case: dict) -> dict:
    arts = list(case.get("archetypes") or [])
    removed = [a for a in arts if a == "prov:habit_consistency"]
    kept = [a for a in arts if a != "prov:habit_consistency"]
    case["archetypes"] = kept  # peut être []
    return {"removed": removed, "kept": kept, "outcome": case.get("outcome")}


def review_ceiling(case: dict) -> dict:
    cid = case["id"]
    old = case.get("sealCeiling")
    legacy = None  # already may be removed
    change = {"id": cid, "before": old, "after": old, "action": "unchanged", "why": ""}
    if old == "ACCOMPAGNE":
        if cid in KEEP_ACCOMPAGNE:
            case["ceilingJustification"] = (
                f"Plafond humain ACCOMPAGNE conservé : {KEEP_ACCOMPAGNE[cid]} "
                f"(phrase : « {case.get('phrase')} »). Indépendant de la couverture technique."
            )
            case["sealJustification"] = case["ceilingJustification"]
            change.update(action="kept", why=KEEP_ACCOMPAGNE[cid], after="ACCOMPAGNE")
        elif cid in DROP_ACCOMPAGNE:
            case["sealCeiling"] = None
            case["ceilingJustification"] = (
                f"Pas de plafond humain de sécurité/encadrement. "
                f"Ancien ACCOMPAGNE retiré : {DROP_ACCOMPAGNE[cid]}. "
                "Le sceau affiché devra égaler le sceau calculé (M4 absent → HORS_CHAMP au rejeu)."
            )
            case["sealJustification"] = case["ceilingJustification"]
            change.update(action="dropped_to_null", why=DROP_ACCOMPAGNE[cid], after=None)
        else:
            # sécurité : si non listé, conserver et signaler
            change.update(action="kept_unlisted", why="non classé dans la revue — conservé par prudence")
    return change


def migrate() -> dict:
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    amb_path = ROOT / "ambitions.jsonl"
    cases = load_jsonl(amb_path)

    # Snapshot historique (traçabilité — PAS des attentes évaluateur)
    legacy_snap = []
    for c in cases:
        legacy_snap.append(
            {
                "id": c["id"],
                "legacySealHypothesis": c.get("legacySealHypothesis"),
                "sealCalculation": c.get("sealCalculation"),
                "sealCeiling_before": c.get("sealCeiling"),
            }
        )
    (EVIDENCE / "LEGACY-SEAL-SNAPSHOT.json").write_text(
        json.dumps(legacy_snap, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    ceiling_changes = []
    habit_changes = []
    det_report = []
    amb120_fix = None
    removed_fields_count = {"legacySealHypothesis": 0, "sealCalculation": 0}

    for c in cases:
        if "legacySealHypothesis" in c:
            del c["legacySealHypothesis"]
            removed_fields_count["legacySealHypothesis"] += 1
        if "sealCalculation" in c:
            del c["sealCalculation"]
            removed_fields_count["sealCalculation"] += 1

        ceiling_changes.append(review_ceiling(c))
        habit_changes.append({"id": c["id"], **strip_habit_archetype(c)})

        if c["id"] == "c1-amb-120":
            amb120_fix = fix_amb_120(c)

        c["requiredScopes"] = rebuild_required_scopes(c, det_report)

    write_jsonl(amb_path, cases)

    # Inventaire candidats M4 (dédupliqués)
    candidates = defaultdict(lambda: {"count": 0, "capacityIds": set(), "caseIds": []})
    for c in cases:
        for s in c.get("requiredScopes") or []:
            sid = s["scopeId"]
            candidates[sid]["count"] += 1
            candidates[sid]["capacityIds"].add(s["capacityId"])
            if len(candidates[sid]["caseIds"]) < 8:
                candidates[sid]["caseIds"].append(c["id"])

    cand_rows = []
    for sid, meta in sorted(candidates.items(), key=lambda x: (-x[1]["count"], x[0])):
        cand_rows.append(
            {
                "candidateScopeId": sid,
                "occurrences": meta["count"],
                "capacityIds": sorted(meta["capacityIds"]),
                "exampleCaseIds": meta["caseIds"],
                "status": "unregistered_candidate_for_M4_mapping",
            }
        )

    # Stats determining
    det_true = sum(1 for r in det_report if r["determining"])
    det_false = sum(1 for r in det_report if not r["determining"])

    dropped = [x for x in ceiling_changes if x["action"] == "dropped_to_null"]
    kept = [x for x in ceiling_changes if x["action"] == "kept"]
    habit_cleared = [h for h in habit_changes if h["removed"]]

    report = {
        "kind": "chemin-c1-reception-finale-d06-d07",
        "date": "2026-10-28",
        "zone": "Europe/Paris",
        "removedFromCorpus": removed_fields_count,
        "sealCeilingReview": {
            "keptAccompagne": len(kept),
            "droppedToNull": len(dropped),
            "droppedIds": [x["id"] for x in dropped],
            "keptIds": [x["id"] for x in kept],
            "details": ceiling_changes,
        },
        "habitConsistencyRemoved": {
            "cases": len(habit_cleared),
            "ids": [h["id"] for h in habit_cleared],
        },
        "determining": {
            "true": det_true,
            "false": det_false,
            "perCase": det_report,
        },
        "scopeCandidates": {
            "uniqueBeforeApprox": 583,
            "uniqueAfter": len(cand_rows),
            "note": "Consolidados capacity+facet+discipline ; pas de périmètre M4 inventé",
        },
        "amb120": amb120_fix,
        "m4Status": "absent — load_registries() → None ; calcul au rejeu = HORS_CHAMP",
        "notice": (
            "legacySealHypothesis et sealCalculation retirés du corpus. "
            "Traçabilité dans LEGACY-SEAL-SNAPSHOT.json uniquement. "
            "Le juge ne peut plus s'appuyer sur un computedSeal préenregistré."
        ),
    }

    (EVIDENCE / "MIGRATION-REPORT.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    (EVIDENCE / "M4-SCOPE-CANDIDATES.json").write_text(
        json.dumps({"candidates": cand_rows, "count": len(cand_rows)}, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    # Markdown résumé
    md = []
    md.append("# Réception finale C1 — D-06 / D-07\n")
    md.append(f"Date : 2026-10-28 (Europe/Paris)\n")
    md.append("## 1. Corpus vs calcul\n")
    md.append(
        f"- Supprimé du corpus : `legacySealHypothesis` ×{removed_fields_count['legacySealHypothesis']}, "
        f"`sealCalculation` ×{removed_fields_count['sealCalculation']}\n"
    )
    md.append("- Conservé : `sealCeiling`, `requiredScopes`\n")
    md.append("- Snapshot historique : `LEGACY-SEAL-SNAPSHOT.json` (hors attentes évaluateur)\n")
    md.append("## 2. sealCeiling ACCOMPAGNE\n")
    md.append(f"- Conservés : {len(kept)}\n- Passés à null : {len(dropped)} → {', '.join(x['id'] for x in dropped)}\n")
    for x in dropped:
        md.append(f"  - **{x['id']}** : {x['why']}\n")
    md.append("## 3. habit_consistency\n")
    md.append(f"- Retiré des archetypes : {len(habit_cleared)} cas (archetypes=[] autorisé si HABIT)\n")
    md.append("## 4. determining\n")
    md.append(f"- determining=true : {det_true}\n- determining=false (complémentaires) : {det_false}\n")
    md.append("## 5. amb-120\n")
    md.append("- Déclarés : 400 m × 8 reps (`source: phrase`)\n")
    md.append("- Dérivé : 3200 m (`source: arithmetic_from_declared`, `inferredFormatMagnitudes`)\n")
    md.append("## 6. Candidats M4\n")
    md.append(f"- {len(cand_rows)} ids candidats consolidés (voir `M4-SCOPE-CANDIDATES.json`)\n")
    md.append("- Aucun périmètre registered inventé ; M4 toujours absent\n")
    md.append("## 7. Dépendances restantes\n")
    md.append("- Registre M4 (scopes + contains/adapts_to approuvés) — PR #226\n")
    md.append("- M5/M6 : counts_as_method dérivé + QUALIFIED_SCOPED lié à un test de périmètre\n")
    (EVIDENCE / "RECEPTION.md").write_text("".join(md), encoding="utf-8")

    # Markdown candidats (lisible)
    cmd = ["# Inventaire de candidats de périmètres (mapping futur M4)\n\n"]
    cmd.append("**Non officiels.** Préfixe `unregistered:`. À mettre en correspondance avec M4, sans création ici.\n\n")
    cmd.append(f"Total consolidé : **{len(cand_rows)}** (vs ~583 ids phrase-spécifiques avant).\n\n")
    cmd.append("| candidateScopeId | occ. | capacities |\n| --- | ---: | --- |\n")
    for r in cand_rows[:80]:
        cmd.append(
            f"| `{r['candidateScopeId']}` | {r['occurrences']} | {', '.join('`'+c+'`' for c in r['capacityIds'])} |\n"
        )
    if len(cand_rows) > 80:
        cmd.append(f"\n… et {len(cand_rows)-80} autres (voir JSON).\n")
    (EVIDENCE / "M4-SCOPE-CANDIDATES.md").write_text("".join(cmd), encoding="utf-8")

    print(json.dumps({
        "ok": True,
        "ambitions": len(cases),
        "removed": removed_fields_count,
        "uniqueScopes": len(cand_rows),
        "determiningFalse": det_false,
        "ceilingDropped": len(dropped),
        "habitCleared": len(habit_cleared),
        "evidence": str(EVIDENCE),
    }, ensure_ascii=False, indent=2))
    return report


if __name__ == "__main__":
    migrate()
