#!/usr/bin/env python3
"""Construit le rapport de migration sémantique C1 → C0 (M4 #226 @4b9a9944).

Sorties (déterministes) dans ce dossier :
  ALIGNMENT.json  — une ligne par exigence C1 (583), groupes Codex (202), propositions, décisions Claude
  ALIGNMENT.csv   — même contenu par exigence, à plat
  ALIGNMENT.md    — rapport lisible (français)

Ne modifie PAS le corpus (ambitions.jsonl / adverses.jsonl) : les requiredScopes restent
« unregistered » tant que Claude n'a approuvé aucun périmètre et que Codex n'a pas intégré C0.
"""
from __future__ import annotations

import collections
import csv
import hashlib
import io
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
CORPUS = HERE.parent
SNAP = HERE / "snapshot-c0-4b9a9944"
C0 = SNAP / "proposals" / "le-chemin" / "c0-v1"
sys.path.insert(0, str(HERE))
from decisions import decide, scope_nature  # noqa: E402

STATUSES = ("ALIGNE", "A_REVOIR", "NON_ENREGISTRE")
NATURES = ("CANDIDAT_SEMANTIQUE", "PERIMETRE_ABSENT", "AMBIGUITE", "CONDITIONS_INCOMPATIBLES", "FACETTE_MANQUANTE", "ARBITRAGE_CLAUDE")

PROPOSALS = [
    ("P-01", "energy.aerobic_base", {"modality": "run"}, "continuous_running_duration", "Durée de course continue à allure facile (temps tenu sans marcher), terrain déclaré ; ne mesure pas un temps sur distance."),
    ("P-02", "energy.aerobic_base", {"modality": "run"}, "trail_running_distance_elevation", "Course en terrain trail : distance ET dénivelé déclarés ; aucun transfert depuis la course plate."),
    ("P-03", "energy.threshold", {"modality": "run"}, "sustained_running_pace", "Allure soutenue mesurée sur une durée (tempo), terrain plat ; distincte des allures estimées produites par un solveur."),
    ("P-04", "energy.aerobic_base", {"modality": "swim"}, "pool_continuous_swim", "Distance nagée en continu en piscine, nage déclarée."),
    ("P-05", "energy.aerobic_base", {"modality": "swim"}, "open_water_swim", "Nage en eau libre encadrée, combinaison déclarée."),
    ("P-06", "energy.aerobic_base", {"modality": "bike"}, "steady_cycling", "Durée/distance à vélo à intensité modérée ; route et home-trainer distincts."),
    ("P-07", "energy.aerobic_base", {"modality": "walk"}, "daily_walking_volume", "Volume de marche (pas ou durée), terrain courant."),
    ("P-08", "muscle.grip_strength", {}, "dynamometric_grip", "Force de préhension maximale mesurée (dynamométrie)."),
    ("P-09", "muscle.grip_endurance", {}, "intermittent_climbing_holds", "Préhension intermittente sur prises d'escalade."),
    ("P-10", "muscle.grip_endurance", {}, "loaded_carry_grip", "Maintien de prise sous charge portée (farmer, sac, sandbag)."),
    ("P-11", "muscle.carry_strength", {}, "short_heavy_carry", "Portage lourd sur courte distance (farmer, zercher) : charge et distance déclarées."),
    ("P-12", "terrain.loaded_carry_endurance", {}, "long_loaded_walk", "Marche longue avec sac/charge : charge, distance et terrain déclarés."),
    ("P-13", "mechanics.hip_mobility", {"axis": "flexion|abduction"}, "measured_range_by_axis", "Amplitude de hanche mesurée par axe (flexion, abduction)."),
    ("P-14", "muscle.core_stability", {}, "side_plank_hold", "Maintien en planche latérale, par côté."),
    ("P-15", "muscle.strength_endurance", {}, "lower_body_repetition_endurance", "Répétitions continues du bas du corps au poids du corps (squats)."),
    ("P-17", "skill.hybrid_transitions", {"modality": "hyrox"}, "official_hyrox_format", "Format de compétition HYROX officiel, ordre et charges sourcés par l'organisateur."),
    ("P-19", "energy.anaerobic_power", {"modality": "run"}, "short_sprint", "Sprint court en course (≤ 100 m)."),
    ("P-20", "muscle.power", {}, "jump_or_explosive_gesture", "Puissance d'un geste explosif (saut, extension de hanche)."),
]
CLAUDE = [
    ("CL-01", "27 des 47 périmètres décrivent l'OFFRE d'un solveur (legacy_quality, bounded_current_session, faisabilité, allures estimées, prescriptions, expositions, échauffement). Peuvent-ils exprimer une DEMANDE ? Proposition : les marquer offre seulement et ne jamais les utiliser comme candidat C1."),
    ("CL-02", "muscle.grip_strength:bodyweight_dead_hang nie sa capacité (« ne mesure pas une force dynamométrique ») : retrait ou renommage, et création éventuelle d'un périmètre dynamométrique (P-08)."),
    ("CL-03", "composition_respiration.breath_control:autonomous_supervised_pool reprend la définition d'une pratique de natation : redéfinir ou retirer."),
    ("CL-04", "Terrain plat déduit de l'archétype route C1 (seul c1-amb-155 déclare « asphalte ») : est-ce suffisant pour aligner flat_running_performance ? {n_flat} exigences ALIGNE en dépendent."),
    ("CL-05", "Ajouter une facette modality à terrain.ascent (montée à pied ≠ à vélo ≠ ski de randonnée/raquettes)."),
    ("CL-06", "Catalogue sport : « row » est cité par M3 mais absent ; sports hors catalogue (kitesurf, SUP, judo, boxe, tennis, football, canoë…) à ajouter ou laisser non enregistrés."),
    ("CL-07", "Facette pattern (vertical/horizontal) pour muscle.pull_strength et muscle.push_strength (rameur ≠ traction)."),
    ("CL-08", "La définition ontologique de muscle.grip_endurance dit « le périmètre actuel qualifié est la suspension » alors que l'audit M6 a tout rétrogradé en PROXY."),
    ("CL-09", "adapts_to flat_running_performance → field_running_proxy (PROPOSED) : approuver ou rejeter ; tant qu'il est PROPOSED, aucun ADAPTÉ."),
    ("CL-10", "HYROX : le contexte personnel (hybrid_stations, personal_hyrox_chain) couvre-t-il les courses officielles ? Sinon P-17 ; et facette modality=hyrox sur hybrid_stations."),
    ("CL-11", "Approbation ou refus des périmètres proposés P-01…P-20 (aucun n'est approuvé)."),
    ("CL-12", "Protocoles seulement associés (cooper_720, leger_20m, pullup_max sous relative_strength) : les qualifier ou non. Sans cela, les {n_assoc} exigences ALIGNE sur ces périmètres n'ouvrent aucun sceau."),
]
C1_FOLLOWUPS = [
    ("P-C1-01", "Poser la modalité manquante sur les exigences energy.* sans facette (voir colonne facetsProposal) — migration de corpus à faire APRÈS approbation Claude, avec mise à jour du manifest et des empreintes."),
    ("P-C1-02", "c1-amb-144 (20 pompes) : requalifier push_strength → strength_endurance (pushup_max)."),
    ("P-C1-03", "Ajouter skill.hybrid_transitions aux multisports (052, 053, 055 brick, 109, 179) — exigence absente côté C1."),
    ("P-C1-04", "Archétypes discordants avec la phrase : c1-amb-099 (Cooper → prov:road_5k), c1-amb-188 (poussette 5 km → prov:road_10k), c1-amb-125 (chaleur → prov:road_10k)."),
]
DISCRIMINANTS = [
    ("D1", "Suspension vs force de préhension",
     "muscle.grip_endurance:bodyweight_dead_hang ALIGNE seulement pour c1-amb-121 (dead hang 60 s). Toutes les exigences muscle.grip_strength sont NON_ENREGISTRE : le seul périmètre de force de préhension est une suspension qui dit elle-même ne pas mesurer une force dynamométrique ; les candidats Codex (bodyweight_dead_hang) sont rejetés. Escalade, portage et judo sont incompatibles même pour grip_endurance.",
     ["muscle.grip_strength", "muscle.grip_endurance"]),
    ("D2", "Course plate vs trail",
     "flat_running_performance (terrain=flat) seulement pour des courses route à distance standard ; tout trail/course nature/montée est NON_ENREGISTRE (FACETTE_MANQUANTE + périmètre absent), aucun transfert plat→trail.",
     ["energy.aerobic_base", "terrain.ascent"]),
    ("D3", "Endurance course vs natation/vélo",
     "Aucune exigence aerobic_base modality=swim ou bike n'est alignée : M4 n'a aucun périmètre énergie natation/vélo ; flat_running_performance n'est jamais proposé hors modality=run (le calculateur exige désormais l'égalité exacte des facettes).",
     ["energy.aerobic_base"]),
    ("D4", "Puissance gestuelle vs puissance anaérobie",
     "muscle.power (saut, extension de hanche, épaulé) et energy.anaerobic_power (sprint 100 m) restent distinctes et NON_ENREGISTRE ; aucun périmètre ni équivalence (P-19 / P-20 proposés séparément).",
     ["muscle.power", "energy.anaerobic_power"]),
    ("D5", "Techniques sportives vs qualités générales",
     "Les compétences (skill.swimming, skill.combat, skill.climbing, skill.unmapped:*) ne couvrent jamais une qualité énergétique ou musculaire, et inversement : c1-amb-054/148/176 → supervised_aquatic_learning A_REVOIR alors que leur aerobic_base swim reste absente ; skill.unmapped:* = ARBITRAGE_CLAUDE.",
     ["skill.swimming", "skill.combat", "skill.climbing"]),
    ("D6", "Charge portée vs endurance de portage",
     "muscle.carry_strength (farmer 2×32 kg 40 m, zercher 40 kg 20 m, HYROX) et terrain.loaded_carry_endurance (sac 20 kg 5 km, enfant 15 kg 10 km, trek) sont distinctes et toutes NON_ENREGISTRE ; le seul périmètre de portage est une séance bornée (offre), candidat Codex rejeté.",
     ["muscle.carry_strength", "terrain.loaded_carry_endurance"]),
]


def sha256(p: Path) -> str:
    return hashlib.sha256(p.read_bytes()).hexdigest()


def load():
    amb = [json.loads(l) for l in (CORPUS / "ambitions.jsonl").read_text(encoding="utf-8").splitlines() if l.strip()]
    adv = [json.loads(l) for l in (CORPUS / "adverses.jsonl").read_text(encoding="utf-8").splitlines() if l.strip()]
    scopes = {s["id"]: s for s in json.loads((C0 / "scopes.proposal.json").read_text(encoding="utf-8"))["scopes"]}
    mapping = json.loads((C0 / "c1-scope-mapping.proposal.json").read_text(encoding="utf-8"))["candidates"]
    return amb, adv, scopes, mapping


def build() -> dict:
    amb, adv, scopes, mapping = load()
    codex = {c["candidateScopeId"]: c for c in mapping}
    natures = {sid: scope_nature(s) for sid, s in scopes.items()}
    rows = []
    for a in amb:
        for i, req in enumerate(a["requiredScopes"]):
            d = decide(a, req)
            cand = d["candidate"]
            if cand is not None and cand not in scopes:
                raise SystemExit(f"candidat inconnu {cand}")
            g = codex[req["scopeId"]]
            verdicts = []
            for cs in g["candidate_scope_ids"]:
                if cs == cand:
                    verdicts.append({"scopeId": cs, "verdict": "RETENU", "reasonFr": "Concorde avec la définition et les conditions (statut " + d["status"] + ")."})
                else:
                    nat, why = natures[cs]
                    if nat == "OFFRE_SEULEMENT":
                        reason = "Périmètre d'offre : " + why
                    elif nat == "INCOHERENT":
                        reason = why
                    else:
                        reason = "Définition/conditions ne correspondent pas à cette demande : " + scopes[cs]["definition_fr"]
                    verdicts.append({"scopeId": cs, "verdict": "REJETE", "reasonFr": reason})
            rows.append({
                "rowId": f"{a['id']}#{i}",
                "ambitionId": a["id"],
                "sourceTextFr": a["phrase"],
                "disciplines": a.get("disciplines") or [],
                "importance": "déterminante" if req.get("determining") else "importante (non déterminante)",
                "determining": bool(req.get("determining")),
                "oldRequirement": {"capacityId": req["capacityId"], "facets": req.get("facets") or {}, "scopeId": req["scopeId"], "registration": req.get("registration")},
                "retainedCapacityId": req["capacityId"],
                "retainedFacets": req.get("facets") or {},
                "facetsProposal": d.get("facetsProposal"),
                "m4Candidate": cand,
                "m4CandidateStatusInRegistry": scopes[cand]["status"] if cand else None,
                "status": d["status"],
                "nature": d["nature"],
                "secondaryNatures": d["secondary"],
                "justificationFr": d["justification"],
                "missingConditionOrProofFr": d["missing"],
                "codexGroup": {"candidateScopeId": g["candidateScopeId"], "mappingKind": g["mapping_kind"], "candidateScopeIds": g["candidate_scope_ids"]},
                "codexCandidateVerdicts": verdicts,
                "claudeDecisionRefs": d.get("claude") or [],
                "approval": "NONE",
            })
    # groupes Codex
    by_group = collections.defaultdict(list)
    for r in rows:
        by_group[r["codexGroup"]["candidateScopeId"]].append(r)
    groups = []
    for c in mapping:
        rs = by_group[c["candidateScopeId"]]
        kept = sorted({r["m4Candidate"] for r in rs if r["m4Candidate"]})
        cats = collections.Counter(r["nature"] for r in rs if r["status"] == "NON_ENREGISTRE")
        if c["mapping_kind"] == "UNREGISTERED":
            verdict = "CANDIDAT_MANQUE_PAR_CODEX" if kept else "NON_ENREGISTRE_CONFIRME"
        else:
            wrong = [x for x in c["candidate_scope_ids"] if x not in kept]
            verdict = "PARTIELLEMENT_RETENU" if kept else "CANDIDATS_TOUS_REJETES"
        groups.append({
            "candidateScopeId": c["candidateScopeId"], "mappingKind": c["mapping_kind"], "occurrences": c["occurrences"],
            "rowCount": len(rs), "codexCandidates": c["candidate_scope_ids"], "retainedCandidates": kept,
            "rejectedCodexCandidates": [x for x in c["candidate_scope_ids"] if x not in kept],
            "verdict": verdict, "statusCounts": dict(collections.Counter(r["status"] for r in rs)),
            "nonRegisteredNatureCounts": dict(cats),
            "dominantNature": (cats.most_common(1)[0][0] if cats else None),
        })
    scope_table = [{"scopeId": sid, "capacityId": s["capacity_id"], "facets": s["facets"], "status": s["status"],
                    "nature": natures[sid][0], "natureWhyFr": natures[sid][1], "definitionFr": s["definition_fr"],
                    "protocolIds": s["protocol_ids"], "associatedProtocolIds": s.get("associated_protocol_ids", []),
                    "usedAsCandidateBy": sum(1 for r in rows if r["m4Candidate"] == sid)} for sid, s in sorted(scopes.items())]
    st = collections.Counter(r["status"] for r in rows)
    nat = collections.Counter((r["status"], r["nature"]) for r in rows)
    disc = []
    for did, title, text, caps in DISCRIMINANTS:
        rr = [r for r in rows if r["retainedCapacityId"] in caps]
        disc.append({"id": did, "titleFr": title, "verdictFr": text, "capacities": caps,
                     "rowIds": [r["rowId"] for r in rr], "statusCounts": dict(collections.Counter(r["status"] for r in rr))})
    prov = json.loads((SNAP / "PROVENANCE.json").read_text(encoding="utf-8"))
    rejected_pairs = sum(len(g["rejectedCodexCandidates"]) for g in groups if g["mappingKind"] == "REVIEW_REQUIRED")
    total_pairs = sum(len(g["codexCandidates"]) for g in groups if g["mappingKind"] == "REVIEW_REQUIRED")
    gv = collections.Counter(g["verdict"] for g in groups)
    return {
        "kind": "chemin-c1-c0-semantic-alignment",
        "schemaVersion": 1,
        "approvalNoticeFr": "Aucune ligne n'est approuvée. « ALIGNE » = candidat M4 sémantiquement correct, en attente d'approbation Claude ; tous les périmètres M4 sont PROPOSED.",
        "provenance": {
            "c1Corpus": {"ambitionsSha256": sha256(CORPUS / "ambitions.jsonl"), "adversesSha256": sha256(CORPUS / "adverses.jsonl"),
                          "ambitionCount": len(amb), "adverseCount": len(adv)},
            "c0Snapshot": {"sourcePr": prov["sourcePr"], "sourceCommit": prov["sourceCommit"], "files": prov["files"]},
            "c1BasePr": 225, "c1BaseCommit": "e917de9b",
        },
        "counts": {
            "ambitions": len(amb), "adverses": len(adv), "requirements": len(rows),
            "determining": sum(r["determining"] for r in rows), "nonDetermining": sum(not r["determining"] for r in rows),
            "byStatus": {s: st.get(s, 0) for s in STATUSES},
            "byStatusAndNature": {f"{s}/{n}": c for (s, n), c in sorted(nat.items())},
            "codexGroups": len(groups), "codexGroupsByKind": dict(collections.Counter(g["mappingKind"] for g in groups)),
            "codexGroupVerdicts": dict(gv),
            "codexReviewCandidatePairs": total_pairs, "codexReviewCandidatePairsRejected": rejected_pairs,
            "unregisteredGroupsByDominantNature": dict(collections.Counter(g["dominantNature"] for g in groups if g["mappingKind"] == "UNREGISTERED")),
            "scopesByNature": dict(collections.Counter(x["nature"] for x in scope_table)),
            "energyWithoutModality": sum(1 for r in rows if r["retainedCapacityId"].startswith("energy.") and not r["retainedFacets"].get("modality")),
            "aerobicBaseWithoutModality": sum(1 for r in rows if r["retainedCapacityId"] == "energy.aerobic_base" and not r["retainedFacets"].get("modality")),
        },
        "discriminatingCases": disc,
        "scopes": scope_table,
        "codexGroups": groups,
        "scopeProposals": [{"id": i, "capacityId": c, "facets": f, "scopeSuffix": s, "definitionFr": d, "status": "PROPOSITION_GROKBOT_NON_APPROUVEE"} for i, c, f, s, d in PROPOSALS],
        "claudeDecisions": [{"id": i, "questionFr": q.format(
            n_flat=sum(1 for r in rows if r["status"] == "ALIGNE" and r["m4Candidate"] == "energy.aerobic_base:flat_running_performance:modality_run" and r["ambitionId"] != "c1-amb-155"),
            n_assoc=sum(1 for r in rows if r["status"] == "ALIGNE" and r["m4Candidate"] and not scopes[r["m4Candidate"]]["protocol_ids"] and scopes[r["m4Candidate"]].get("associated_protocol_ids")),
        )} for i, q in CLAUDE],
        "c1Followups": [{"id": i, "textFr": t} for i, t in C1_FOLLOWUPS],
        "rows": rows,
    }


CSV_FIELDS = ["rowId", "ambitionId", "sourceTextFr", "importance", "oldCapacityId", "oldFacets", "oldScopeId",
              "retainedCapacityId", "retainedFacets", "facetsProposal", "m4Candidate", "status", "nature", "secondaryNatures",
              "justificationFr", "missingConditionOrProofFr", "codexMappingKind", "codexCandidatesRejected", "claudeDecisionRefs", "approval"]


def to_csv(doc: dict) -> str:
    buf = io.StringIO()
    w = csv.DictWriter(buf, fieldnames=CSV_FIELDS, lineterminator="\n")
    w.writeheader()
    j = lambda o: json.dumps(o, ensure_ascii=False, sort_keys=True)
    for r in doc["rows"]:
        w.writerow({"rowId": r["rowId"], "ambitionId": r["ambitionId"], "sourceTextFr": r["sourceTextFr"], "importance": r["importance"],
                    "oldCapacityId": r["oldRequirement"]["capacityId"], "oldFacets": j(r["oldRequirement"]["facets"]), "oldScopeId": r["oldRequirement"]["scopeId"],
                    "retainedCapacityId": r["retainedCapacityId"], "retainedFacets": j(r["retainedFacets"]), "facetsProposal": j(r["facetsProposal"]),
                    "m4Candidate": r["m4Candidate"] or "", "status": r["status"], "nature": r["nature"], "secondaryNatures": "|".join(r["secondaryNatures"]),
                    "justificationFr": r["justificationFr"], "missingConditionOrProofFr": r["missingConditionOrProofFr"],
                    "codexMappingKind": r["codexGroup"]["mappingKind"],
                    "codexCandidatesRejected": "|".join(v["scopeId"] for v in r["codexCandidateVerdicts"] if v["verdict"] == "REJETE"),
                    "claudeDecisionRefs": "|".join(r["claudeDecisionRefs"]), "approval": r["approval"]})
    return buf.getvalue()


def cell(x) -> str:
    return str(x).replace("|", "\\|").replace("\n", " ")


def to_md(doc: dict) -> str:
    c = doc["counts"]
    L = []
    L.append("# Convergence sémantique C1 ↔ C0 (M1–M6) — rapport de migration\n")
    L.append("> " + doc["approvalNoticeFr"] + "\n")
    p = doc["provenance"]
    L.append(f"Source C0 : PR #{p['c0Snapshot']['sourcePr']} @ `{p['c0Snapshot']['sourceCommit']}` (instantané lecture seule `snapshot-c0-4b9a9944/`). "
             f"Corpus C1 : PR #225 @ `e917de9b`, ambitions sha256 `{p['c1Corpus']['ambitionsSha256'][:12]}…`, adverses `{p['c1Corpus']['adversesSha256'][:12]}…` — **inchangés**.\n")
    L.append("## Comptes\n")
    L.append(f"- Ambitions **{c['ambitions']}**, adverses **{c['adverses']}** (préservés) ; exigences **{c['requirements']}** ({c['determining']} déterminantes, {c['nonDetermining']} non déterminantes).")
    L.append(f"- Statuts : ALIGNE **{c['byStatus']['ALIGNE']}**, A_REVOIR **{c['byStatus']['A_REVOIR']}**, NON_ENREGISTRE **{c['byStatus']['NON_ENREGISTRE']}**.")
    L.append("- Par statut / nature : " + ", ".join(f"{k} = {v}" for k, v in c["byStatusAndNature"].items()) + ".")
    L.append(f"- Groupes Codex : {c['codexGroups']} ({', '.join(f'{k} {v}' for k, v in c['codexGroupsByKind'].items())}) ; verdicts : " + ", ".join(f"{k} {v}" for k, v in c["codexGroupVerdicts"].items()) + ".")
    L.append(f"- Paires (groupe REVIEW_REQUIRED × candidat Codex) : {c['codexReviewCandidatePairs']}, dont **{c['codexReviewCandidatePairsRejected']} rejetées**.")
    L.append("- 108 groupes UNREGISTERED par nature dominante : " + ", ".join(f"{k} {v}" for k, v in c["unregisteredGroupsByDominantNature"].items()) + ".")
    L.append("- 47 périmètres M4 par nature : " + ", ".join(f"{k} {v}" for k, v in c["scopesByNature"].items()) + ".")
    L.append(f"- Exigences energy.* sans modalité (contraire à M3) : {c['energyWithoutModality']}, dont energy.aerobic_base : {c['aerobicBaseWithoutModality']}.\n")
    L.append("## Cas discriminants\n")
    for d in doc["discriminatingCases"]:
        L.append(f"### {d['id']} — {d['titleFr']}\n\n{d['verdictFr']}\n\nExigences concernées : {len(d['rowIds'])} ({', '.join(f'{k} {v}' for k, v in d['statusCounts'].items())}).\n")
    L.append("## Les 47 périmètres M4 lus par leur définition\n")
    L.append("| Périmètre | Nature | Protocoles qualifiés | Candidat pour | Définition |\n|---|---|---|---|---|")
    for s in doc["scopes"]:
        L.append(f"| `{s['scopeId']}` | {s['nature']} | {', '.join(s['protocolIds']) or '—'} | {s['usedAsCandidateBy']} | {cell(s['definitionFr'])} |")
    L.append("\n## Groupes Codex revérifiés\n")
    L.append("| Groupe C1 | Codex | Verdict | Retenu | Rejeté | Nature dominante (NON) |\n|---|---|---|---|---|---|")
    for g in doc["codexGroups"]:
        short = lambda xs: ", ".join(x.split(":", 1)[1] for x in xs) or "—"
        L.append(f"| `{g['candidateScopeId'][13:]}` ({g['rowCount']}) | {g['mappingKind']} | {g['verdict']} | {short(g['retainedCandidates'])} | {short(g['rejectedCodexCandidates'])} | {g['dominantNature'] or '—'} |")
    L.append("\n## Propositions de périmètres (non approuvées)\n")
    for pr in doc["scopeProposals"]:
        L.append(f"- **{pr['id']}** `{pr['capacityId']}:{pr['scopeSuffix']}` {json.dumps(pr['facets'], ensure_ascii=False)} — {pr['definitionFr']}")
    L.append("\n## Décisions laissées à Claude\n")
    for q in doc["claudeDecisions"]:
        L.append(f"- **{q['id']}** — {q['questionFr']}")
    L.append("\n## Suites côté C1 (GrokBot, après approbation)\n")
    for q in doc["c1Followups"]:
        L.append(f"- **{q['id']}** — {q['textFr']}")
    L.append("\n## Détail par exigence\n")
    L.append("| Ligne | Texte source | Ancienne exigence | Candidat M4 | Statut | Nature | Justification | Manque |\n|---|---|---|---|---|---|---|---|")
    for r in doc["rows"]:
        o = r["oldRequirement"]
        old = o["capacityId"] + (json.dumps(o["facets"], ensure_ascii=False) if o["facets"] else "") + ("" if r["determining"] else " (non dét.)")
        L.append(f"| {r['rowId']} | {cell(r['sourceTextFr'])} | `{old}` | {('`' + r['m4Candidate'] + '`') if r['m4Candidate'] else '—'} | {r['status']} | {r['nature']}{(' + ' + ', '.join(r['secondaryNatures'])) if r['secondaryNatures'] else ''} | {cell(r['justificationFr'])} | {cell(r['missingConditionOrProofFr'])} |")
    return "\n".join(L) + "\n"


def main() -> int:
    doc = build()
    (HERE / "ALIGNMENT.json").write_text(json.dumps(doc, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    (HERE / "ALIGNMENT.csv").write_text(to_csv(doc), encoding="utf-8")
    (HERE / "ALIGNMENT.md").write_text(to_md(doc), encoding="utf-8")
    print(json.dumps(doc["counts"], ensure_ascii=False, indent=1))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
