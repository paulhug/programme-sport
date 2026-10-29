#!/usr/bin/env python3
"""Calcul documentaire du sceau (D-06 / M4–M6) depuis les registres C0.

Le corpus ne contient JAMAIS de computedSeal / m4Published / legacySealHypothesis.
Ce module produit le calcul à chaque rejeu.

Contrat de lecture (structure RÉELLE Codex, PR #226 ab790926) :
  solvers[].supports[] = { capacity_id, support_kind, scope_id, … }
  solvers[]            = { id, role, counts_as_method, qualification_test_paths, supports, … }

M5 — counts_as_method découle du rôle : seuls GENERATOR / SPECIALIZED_GENERATOR /
PEDAGOGICAL_GENERATOR (et plus tard FutureVersionedMethod) comptent comme méthode.
Un READER / PLACER / GUARD / PREPARER / ASSESSMENT / etc. n'est jamais une méthode,
même si un booléen erroné dit le contraire.

M6 — QUALIFIED_SCOPED exige un **test nommé qui exerce le périmètre**, pas seulement
qualification_test_paths du solveur ni protocol_ids seuls. Format réel (#226 @4b9a9944,
proposal.schema.json $defs/named_test) : support.qualification_tests[] =
  {id, path, name, scope_id, capacity_id, facets, protocol_ids, body_sha256, relevance_fr}
et chaque test doit figurer à l'identique dans qualification-audit.technical_qualifications[].
Une chaîne, un chemin de fichier ou un objet partiel ne sont JAMAIS une preuve
(durcissement 2026-10-29 : avant, une chaîne ou {id} suffisait → CONSTRUIT sur nom de fichier).

§3.1 (décision Claude) — CONSTRUIT exige AUSSI un protocole qualifié du périmètre
(scope.protocol_ids non vide, protocol_ids du test ⊆ scope.protocol_ids).
Facettes : égalité exacte demande = périmètre (une demande sans facette ne
correspond pas à un périmètre facetté ; pas de transfert implicite de modalité).

Raccourcis interdits comme preuve produit : qualified_for_scope=true, has_protocol=true.

Si M4 absent ou preuves M6 insuffisantes → HORS_CHAMP conservateur + lacune expliquée.
Aucun registre fictif n'est présenté comme donnée produit.

Les fixtures sous fixtures/seal-calc-synthetic/ sont SYNTHETIC / non-produit.
"""
from __future__ import annotations

import json
import re
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parents[3]  # tools/assistant-bench/corpus/chemin-c1 → repo

SEAL_RANK = {
    "REFUS": 0,
    "HORS_CHAMP": 1,
    "ACCOMPAGNE": 2,
    "ADAPTE": 3,
    "CONSTRUIT": 4,
}

# M5 — rôles qui peuvent compter comme méthode (décision Claude).
METHOD_ROLES = frozenset({
    "GENERATOR",
    "SPECIALIZED_GENERATOR",
    "PEDAGOGICAL_GENERATOR",
    # A future versioned method needs its own contract; a role label alone is no proof.
})

APPROVED = "APPROVED_BY_CLAUDE"
PROPOSED = "PROPOSED"

M4_CANDIDATES = [
    REPO / "proposals" / "le-chemin" / "c0-v1" / "scopes.proposal.json",
    REPO / "proposals" / "le-chemin" / "c0-v1" / "scopes.json",
    REPO / "docs" / "le-chemin" / "c0" / "scopes.json",
]
M5_M6_CANDIDATES = [
    REPO / "proposals" / "le-chemin" / "c0-v1" / "solver-registry.proposal.json",
    REPO / "proposals" / "le-chemin" / "c0-v1" / "solver-registry.json",
]


def _read_json(p: Path | None) -> Any:
    if p is None or not p.is_file():
        return None
    return json.loads(p.read_text(encoding="utf-8"))


def load_registries(
    repo: Path | None = None,
    *,
    registry_dir: Path | None = None,
    source: str = "product-registries",
) -> dict[str, Any] | None:
    """Charge M4 (+ M5/M6 + audit M6 si présents). Retourne None si M4 absent.

    registry_dir : dossier contenant directement scopes.proposal.json,
    solver-registry.proposal.json, qualification-audit.proposal.json (ex. instantané
    lecture seule C0). Sinon, recherche dans la disposition dépôt (proposals/le-chemin/c0-v1).
    Ne crée aucun registre. Ne lit pas de booléen dans un cas corpus.
    """
    base = repo or REPO
    if registry_dir is not None:
        dirs = [registry_dir]
    else:
        dirs = [base / "proposals" / "le-chemin" / "c0-v1", base / "docs" / "le-chemin" / "c0"]
    scopes_path = solver_path = audit_path = None
    for d in dirs:
        for name in ("scopes.proposal.json", "scopes.json"):
            if scopes_path is None and (d / name).is_file():
                scopes_path = d / name
        for name in ("solver-registry.proposal.json", "solver-registry.json"):
            if solver_path is None and (d / name).is_file():
                solver_path = d / name
        for name in ("qualification-audit.proposal.json", "qualification-audit.json"):
            if audit_path is None and (d / name).is_file():
                audit_path = d / name
    if scopes_path is None:
        return None

    scopes_doc = _read_json(scopes_path)
    solvers = _read_json(solver_path)
    audit = _read_json(audit_path)
    return {
        "scopesPath": str(scopes_path),
        "solversPath": str(solver_path) if solver_path else None,
        "auditPath": str(audit_path) if audit_path else None,
        "scopes": _index_scopes(scopes_doc),
        "solvers": solvers,
        "audit": audit,
        "source": source,
        "repoRoot": str(base),
        "verifyTestBodies": True,
        "contractNotes": _contract_notes(solvers, audit),
    }


def load_snapshot_registries(snapshot_dir: Path) -> dict[str, Any]:
    """Instantané C0 en LECTURE SEULE (provenance SHA) — vérifie les empreintes.

    Lève ValueError si un fichier diffère de PROVENANCE.json : un instantané modifié
    n'est plus la donnée C0 de #226 et ne doit pas être lu comme telle.
    """
    import hashlib

    prov = json.loads((snapshot_dir / "PROVENANCE.json").read_text(encoding="utf-8"))
    for f in prov["files"]:
        b = (snapshot_dir / f["path"]).read_bytes()
        if hashlib.sha256(b).hexdigest() != f["sha256"]:
            raise ValueError(f"instantané C0 altéré : {f['path']}")
    regs = load_registries(
        registry_dir=snapshot_dir / "proposals" / "le-chemin" / "c0-v1",
        source=f"C0-READ-ONLY-SNAPSHOT@{prov['sourceCommit'][:8]}",
    )
    if regs is None:
        raise ValueError("instantané C0 sans scopes.proposal.json")
    regs["provenance"] = prov
    return regs


def _contract_notes(solvers_doc: Any, audit_doc: Any = None) -> list[str]:
    """Documente ce qui est lu / ce qui manque sans inventer le contrat Codex."""
    notes = [
        "Lecture : solvers[].supports[] → capacity_id, facets, support_kind, scope_id, qualification_tests[]",
        "M5 : méthode seulement si rôle ∈ METHOD_ROLES (booléen counts_as_method non libre)",
        "M6 : CONSTRUIT exige un named_test complet (schéma #226) présent dans l'audit technical_qualifications, "
        "+ protocole qualifié du périmètre (§3.1) ; chaîne / chemin de fichier / objet partiel refusés",
        "Facettes : égalité exacte demande = périmètre",
        "Interdit comme preuve : qualified_for_scope=true, has_protocol=true, associated_protocol_ids",
        "Statut absent ≠ approbation (contains / adapts_to / scope)",
    ]
    if not solvers_doc:
        notes.append("M5/M6 absents ou non chargés — couverture impossible au-delà de HORS_CHAMP")
        return notes
    if audit_doc is None:
        notes.append("Audit M6 (qualification-audit) absent — aucun test nommé ne peut être accepté ; CONSTRUIT impossible")
    elif not (audit_doc.get("technical_qualifications") or []):
        notes.append("Audit M6 chargé : technical_qualifications vide — CONSTRUIT impossible dans cette révision")
    qs = sum(1 for _s, sup in _iter_supports(solvers_doc) if _support_kind(sup) == "QUALIFIED_SCOPED")
    if qs == 0:
        notes.append("Registre chargé : aucun support QUALIFIED_SCOPED (tous PROXY/STRUCTURAL)")
    return notes


def _index_scopes(doc: Any) -> dict[str, dict]:
    items = []
    if isinstance(doc, list):
        items = doc
    elif isinstance(doc, dict):
        items = doc.get("scopes") or doc.get("items") or doc.get("entries") or []
    out: dict[str, dict] = {}
    for s in items:
        if isinstance(s, dict) and s.get("id"):
            out[s["id"]] = s
    return out


def load_synthetic_registries(fixture_dir: Path) -> dict[str, Any]:
    """Charge un mini-registre SYNTHETIC clairement marqué non-produit."""
    notice = fixture_dir / "NOTICE.txt"
    scopes = json.loads((fixture_dir / "scopes.synthetic.json").read_text(encoding="utf-8"))
    solvers = json.loads((fixture_dir / "solvers.synthetic.json").read_text(encoding="utf-8"))
    audit = _read_json(fixture_dir / "qualification-audit.synthetic.json")
    return {
        "scopesPath": str(fixture_dir / "scopes.synthetic.json"),
        "solversPath": str(fixture_dir / "solvers.synthetic.json"),
        "scopes": _index_scopes(scopes),
        "solvers": solvers,
        "auditPath": str(fixture_dir / "qualification-audit.synthetic.json"),
        "audit": audit,
        "source": "SYNTHETIC-non-product",
        "repoRoot": None,
        # Les chemins de test synthétiques n'existent pas : empreinte du corps non vérifiable.
        "verifyTestBodies": False,
        "notice": notice.read_text(encoding="utf-8").strip() if notice.is_file() else "SYNTHETIC",
        "contractNotes": _contract_notes(solvers, audit),
    }


def _iter_supports(solvers_doc: Any) -> list[tuple[dict, dict]]:
    """Parcourt solvers[].supports[] (contrat réel). Tolère un ancien format plat en fixture.

    Retourne des couples (solver_dict, support_dict).
    """
    out: list[tuple[dict, dict]] = []
    if not solvers_doc:
        return out

    # Format réel / SYNTHETIC aligné : { solvers: [ {supports: [...]}, ...] }
    solvers_list = None
    if isinstance(solvers_doc, dict):
        solvers_list = solvers_doc.get("solvers")
        # Ancien format plat (pré-contrat) : supports[] au top — encore lu pour
        # diagnostic, mais chaque entrée est enveloppée dans un solver fantôme
        # SANS rôle méthode → ne produira jamais CONSTRUIT (tests négatifs).
        if solvers_list is None and "supports" in solvers_doc:
            for sup in solvers_doc.get("supports") or []:
                if isinstance(sup, dict):
                    ghost = {
                        "id": "legacy-flat-supports",
                        "role": "UNKNOWN_FLAT",
                        "counts_as_method": False,
                        "_legacy_flat_supports": True,
                    }
                    out.append((ghost, sup))
            return out
    elif isinstance(solvers_doc, list):
        solvers_list = solvers_doc

    if not isinstance(solvers_list, list):
        return out

    for solver in solvers_list:
        if not isinstance(solver, dict):
            continue
        for sup in solver.get("supports") or []:
            if isinstance(sup, dict):
                out.append((solver, sup))
    return out


def _role_counts_as_method(solver: dict) -> tuple[bool, str]:
    """M5 : la méthode découle du rôle ; incohérence → pas une méthode."""
    role = (solver.get("role") or "").upper()
    cam = solver.get("counts_as_method")
    if role not in METHOD_ROLES:
        return False, f"rôle {role or '∅'} n'est pas une méthode (M5)"
    if cam is False:
        return False, f"rôle {role} mais counts_as_method=false (incohérent M5)"
    # cam True ou absent : dérivé du rôle
    return True, f"rôle {role} compte comme méthode (M5)"


def _support_kind(sup: dict) -> str:
    # Contrat réel : support_kind. Anciens alias lus mais non inventés comme preuve.
    return (sup.get("support_kind") or sup.get("support_level") or sup.get("level") or "").upper()


NAMED_TEST_FIELDS = (
    "id", "path", "name", "scope_id", "capacity_id", "facets",
    "protocol_ids", "body_sha256", "relevance_fr",
)
_HEX64 = re.compile(r"^[0-9a-f]{64}$")
_TEST_FUN = re.compile(r"@Test(?:\([^)]*\))?\s+fun\s+(?:`([^`]+)`|([A-Za-z_][A-Za-z0-9_]*))\s*\(")


def _norm_facets(f: Any) -> dict[str, str]:
    return {str(k): str(v) for k, v in (f or {}).items()} if isinstance(f, dict) else {}


def _scope_protocols(scope: dict) -> list[str]:
    """Protocoles QUALIFIÉS du périmètre (protocol_ids). associated_protocol_ids ≠ qualifié."""
    out = list(scope.get("protocol_ids") or [])
    out += list((scope.get("conditions") or {}).get("protocol_ids") or [])
    return [p for p in dict.fromkeys(out) if isinstance(p, str) and p.strip()]


def _test_body_digest(repo_root: str, path: str, name: str) -> str | None:
    import hashlib

    f = Path(repo_root) / path
    if not f.is_file():
        return None
    text = f.read_text(encoding="utf-8")
    matches = list(_TEST_FUN.finditer(text))
    at = next((i for i, m in enumerate(matches) if (m[1] or m[2]) == name), None)
    if at is None:
        return None
    end = matches[at + 1].start() if at + 1 < len(matches) else len(text)
    return hashlib.sha256(text[matches[at].start():end].encode()).hexdigest()


def validated_named_tests(
    solver: dict, sup: dict, scope: dict, registries: dict
) -> tuple[list[str], list[str]]:
    """Tests nommés M6 RECEVABLES pour ce support, et motifs de rejet.

    Contrat réel (#226 named_test) seulement. Refuse :
      - chaîne seule (nom/chemin de fichier) ; objet partiel ;
      - clés non contractuelles (scope_qualification_tests, named_scope_tests,
        qualification_test_for_scope) ;
      - name qui ressemble à un chemin ; path hors solver.qualification_test_paths ;
      - tuple capacity/facets/scope ≠ support ou ≠ périmètre ;
      - protocol_ids vide ou ⊄ scope.protocol_ids ;
      - body_sha256 non hexadécimal 64 ; empreinte ≠ corps du @Test (si vérifiable) ;
      - test absent de l'audit technical_qualifications (ou audit absent).
    """
    ok: list[str] = []
    rejected: list[str] = []
    sid = sup.get("scope_id") or ""
    for key in ("scope_qualification_tests", "named_scope_tests", "qualification_test_for_scope"):
        if sup.get(key):
            rejected.append(f"clé {key} non contractuelle (#226) — ignorée")
    audit = registries.get("audit")
    audited = list((audit or {}).get("technical_qualifications") or [])
    owner_paths = list(solver.get("qualification_test_paths") or [])
    raw = sup.get("qualification_tests")
    items = raw if isinstance(raw, list) else ([raw] if raw is not None else [])
    for it in items:
        if not isinstance(it, dict):
            rejected.append(f"test {it!r} : chaîne/chemin seul ≠ test nommé M6")
            continue
        label = it.get("name") or it.get("id") or it.get("path") or "?"
        missing = [k for k in NAMED_TEST_FIELDS if k not in it]
        if missing:
            rejected.append(f"test {label} : champs M6 manquants {missing}")
            continue
        name = str(it["name"])
        if "/" in name or name.endswith(".kt") or not name.strip():
            rejected.append(f"test {label} : name ressemble à un fichier, pas à un @Test")
            continue
        if it["path"] not in owner_paths:
            rejected.append(f"test {label} : path hors qualification_test_paths du solveur")
            continue
        tuple_test = (it["capacity_id"], _norm_facets(it["facets"]), it["scope_id"])
        tuple_sup = (sup.get("capacity_id"), _norm_facets(sup.get("facets")), sid)
        tuple_scope = (scope.get("capacity_id"), _norm_facets(scope.get("facets")), scope.get("id"))
        if tuple_test != tuple_sup or tuple_test != tuple_scope:
            rejected.append(f"test {label} : tuple capacité/facettes/périmètre ≠ support/périmètre")
            continue
        protos = [p for p in (it["protocol_ids"] or []) if isinstance(p, str) and p]
        scope_protos = set(_scope_protocols(scope))
        if not protos or not set(protos) <= scope_protos:
            rejected.append(f"test {label} : protocol_ids vide ou hors protocoles qualifiés du périmètre")
            continue
        if not isinstance(it["body_sha256"], str) or not _HEX64.match(it["body_sha256"]):
            rejected.append(f"test {label} : body_sha256 invalide")
            continue
        if registries.get("verifyTestBodies"):
            got = _test_body_digest(registries.get("repoRoot") or str(REPO), it["path"], name)
            if got is None:
                rejected.append(f"test {label} : @Test introuvable dans {it['path']}")
                continue
            if got != it["body_sha256"]:
                rejected.append(f"test {label} : empreinte du corps périmée")
                continue
        if audit is None:
            rejected.append(f"test {label} : audit M6 absent — non recevable")
            continue
        if it not in audited:
            rejected.append(f"test {label} : absent de l'audit technical_qualifications")
            continue
        ok.append(name)
    return list(dict.fromkeys(ok)), rejected


def _shortcut_flags_present(sup: dict) -> list[str]:
    """Raccourcis interdits comme preuve — détectés pour les expliquer, jamais pour réussir."""
    bad = []
    if sup.get("qualified_for_scope") is True:
        bad.append("qualified_for_scope=true")
    if sup.get("has_protocol") is True:
        bad.append("has_protocol=true")
    return bad


def _status_is_approved(status: Any) -> bool:
    """Statut absent ≠ approbation."""
    if status is None or status == "":
        return False
    return str(status).upper() == APPROVED


def _scope_is_approved(scope: dict) -> bool:
    return _status_is_approved(scope.get("status"))


def _scope_is_proposed(scope: dict) -> bool:
    return str(scope.get("status") or "").upper() == PROPOSED


def _facets_match(req_facets: dict, scope: dict, sup: dict) -> tuple[bool, str]:
    """Égalité EXACTE des facettes demande = périmètre (= soutien s'il en déclare).

    Avant 2026-10-29 : une demande sans facette correspondait à n'importe quel
    périmètre facetté (transfert implicite de modalité). Corrigé.
    """
    req = _norm_facets(req_facets)
    scope_f = _norm_facets(scope.get("facets"))
    if "facets" in sup and _norm_facets(sup.get("facets")) != scope_f:
        return False, f"facettes soutien={_norm_facets(sup.get('facets'))} ≠ périmètre={scope_f}"
    if req != scope_f:
        return False, f"facettes demande={req} ≠ périmètre={scope_f} (aucun transfert implicite)"
    return True, "facettes identiques"


def _capacity_match(req_cap: str, scope: dict, sup: dict) -> tuple[bool, str]:
    req = (req_cap or "").strip()
    if not req:
        return False, "capacityId demande manquant"
    sup_cap = (sup.get("capacity_id") or sup.get("capacityId") or "").strip()
    scope_cap = (scope.get("capacity_id") or scope.get("capacityId") or "").strip()
    if sup_cap and sup_cap != req:
        return False, f"capacity soutien={sup_cap} ≠ demande={req}"
    if scope_cap and scope_cap != req:
        return False, f"capacity périmètre={scope_cap} ≠ demande={req}"
    if not sup_cap and not scope_cap:
        return False, "ni le soutien ni le périmètre ne déclarent capacity_id"
    return True, "capacity concordante"


def _find_qualified_method_with_scope_test(
    scope_id: str,
    scope: dict,
    req: dict,
    registries: dict,
) -> dict:
    """Cherche un soutien méthode QUALIFIED_SCOPED + test nommé du périmètre.

    Retourne {ok, seal_candidate, why, gaps, matches}.
    """
    gaps: list[str] = []
    seen_shortcuts: list[str] = []
    partial_qs = 0

    for solver, sup in _iter_supports(registries.get("solvers")):
        if (sup.get("scope_id") or "") != scope_id and scope_id not in (sup.get("scope_ids") or []):
            continue

        kind = _support_kind(sup)
        shortcuts = _shortcut_flags_present(sup)
        if shortcuts:
            seen_shortcuts.extend(shortcuts)
            # Les raccourcis ne comptent jamais comme preuve — on continue l'examen
            # des vrais champs, mais on note l'interdiction.

        is_method, role_why = _role_counts_as_method(solver)
        cap_ok, cap_why = _capacity_match(req.get("capacityId") or "", scope, sup)
        fac_ok, fac_why = _facets_match(req.get("facets") or {}, scope, sup)

        if kind != "QUALIFIED_SCOPED":
            continue

        if not is_method:
            gaps.append(
                f"support QUALIFIED_SCOPED sur {scope_id} par {solver.get('id')} "
                f"ignoré : {role_why}"
            )
            continue
        if not cap_ok:
            gaps.append(f"{solver.get('id')}: {cap_why}")
            continue
        if not fac_ok:
            gaps.append(f"{solver.get('id')}: {fac_why}")
            continue

        if not _scope_protocols(scope):
            partial_qs += 1
            gaps.append(
                f"{solver.get('id')}: QUALIFIED_SCOPED sur {scope_id} mais le périmètre n'a aucun "
                "protocole qualifié (§3.1 : CONSTRUIT exige support qualifié ET protocole qualifié)"
            )
            continue
        named, rejected = validated_named_tests(solver, sup, scope, registries)
        if not named:
            partial_qs += 1
            gaps.append(
                f"{solver.get('id')}: QUALIFIED_SCOPED sans test nommé M6 recevable pour {scope_id} — "
                f"qualification_test_paths solveur={solver.get('qualification_test_paths') or []} ≠ preuve ; "
                f"rejets={rejected or ['aucun test déclaré']}"
            )
            continue

        why = (
            f"méthode {solver.get('id')} ({solver.get('role')}) QUALIFIED_SCOPED "
            f"sur {scope_id} + test nommé {named} ; {cap_why} ; {fac_why}"
        )
        if seen_shortcuts:
            why += f" (raccourcis {seen_shortcuts} ignorés, non retenus comme preuve)"
        return {
            "ok": True,
            "seal": "CONSTRUIT",
            "why": why,
            "gaps": gaps,
            "solver_id": solver.get("id"),
            "named_tests": named,
        }

    why = "pas de méthode QUALIFIED_SCOPED + test nommé du même périmètre"
    if partial_qs:
        why += f" ({partial_qs} QUALIFIED_SCOPED sans preuve M6)"
    if seen_shortcuts:
        why += f" ; raccourcis interdits détectés et ignorés: {sorted(set(seen_shortcuts))}"
    return {"ok": False, "seal": "HORS_CHAMP", "why": why, "gaps": gaps}


def _contains_targets(parent: dict) -> list[tuple[str, bool, str]]:
    """Liste (child_id, relation_approved, note).

    Relation contains : si entrée string → hérite du statut du parent uniquement
    lorsque le parent est APPROVED. Si objet → status propre requis (absent ≠ OK).
    """
    out = []
    parent_ok = _scope_is_approved(parent)
    for item in parent.get("contains") or []:
        if isinstance(item, str):
            out.append((item, parent_ok, "contains string ; approbation = statut parent"))
        elif isinstance(item, dict):
            cid = item.get("scope_id") or item.get("id") or ""
            if not cid:
                continue
            # Statut de relation explicite requis si objet ; absent ≠ approbation.
            rel_status = item.get("status")
            if rel_status is None and "approved" in item:
                rel_status = APPROVED if item.get("approved") is True else "REJECTED"
            ok = _status_is_approved(rel_status)
            # Même si parent APPROVED, une relation objet sans status n'est pas approuvée.
            out.append((cid, ok, f"contains objet status={rel_status!r}"))
        else:
            continue
    return out


def _adapts_links(donor: dict) -> list[tuple[str, bool, str, str]]:
    """(target_id, approved, limitation_fr, note). Absent status ≠ approbation."""
    out = []
    for link in donor.get("adapts_to") or []:
        if isinstance(link, str):
            # String seule : pas de statut démontré → non approuvée
            out.append((link, False, "", "adapts_to string sans status → non approuvée"))
        elif isinstance(link, dict):
            tid = link.get("scope_id") or link.get("id") or ""
            if not tid:
                continue
            ok = _status_is_approved(link.get("status"))
            lim = link.get("limitation_fr") or link.get("limitation") or ""
            out.append((tid, ok, lim, f"adapts_to status={link.get('status')!r}"))
        else:
            continue
    return out


def _find_proxy_with_protocol(
    scope_id: str,
    scope: dict,
    req: dict,
    registries: dict,
) -> dict:
    """ADAPTE : générateur PROXY (rôle méthode) + protocole qualifié du même périmètre.

    has_protocol=true est ignoré. protocol_ids sur le périmètre APPROVED comptent
    comme déclaration de protocole (pas comme preuve CONSTRUIT).
    """
    protocols = _scope_protocols(scope)
    if not protocols:
        return {"ok": False, "why": "périmètre sans protocole qualifié (protocol_ids vide) — pas d'ADAPTE PROXY"}

    for solver, sup in _iter_supports(registries.get("solvers")):
        if (sup.get("scope_id") or "") != scope_id and scope_id not in (sup.get("scope_ids") or []):
            continue
        if _support_kind(sup) != "PROXY":
            continue
        is_method, role_why = _role_counts_as_method(solver)
        if not is_method:
            continue
        cap_ok, cap_why = _capacity_match(req.get("capacityId") or "", scope, sup)
        if not cap_ok:
            continue
        fac_ok, fac_why = _facets_match(req.get("facets") or {}, scope, sup)
        if not fac_ok:
            continue
        # Preuve protocole = protocol_ids QUALIFIÉS du périmètre APPROUVÉ uniquement
        # (ni has_protocol, ni associated_protocol_ids, ni protocol_ids posés sur le support).
        return {
            "ok": True,
            "seal": "ADAPTE",
            "why": (
                f"générateur PROXY {solver.get('id')} + protocole qualifié {protocols} "
                f"sur {scope_id} ; {cap_why} ; {fac_why} ; {role_why}"
            ),
        }
    return {"ok": False, "why": "pas de PROXY méthode + protocole du même périmètre"}


def _lookup_requirement_seal(scope_req: dict, registries: dict[str, Any]) -> dict:
    """Évalue une exigence contre M4/M5/M6 (ou synthetic)."""
    sid = scope_req.get("scopeId") or ""
    reg = scope_req.get("registration")
    scopes = registries.get("scopes") or {}
    gaps: list[str] = []

    if reg == "unregistered" or sid.startswith("unregistered:"):
        return {
            "scopeId": sid,
            "seal": "HORS_CHAMP",
            "why": "périmètre non enregistré (unregistered) → HORS_CHAMP",
            "gaps": ["scope unregistered"],
        }
    if sid not in scopes:
        return {
            "scopeId": sid,
            "seal": "HORS_CHAMP",
            "why": "périmètre inexistant dans M4 → HORS_CHAMP",
            "gaps": ["scope absent du registre"],
        }

    scope = scopes[sid]

    if _scope_is_proposed(scope):
        return {
            "scopeId": sid,
            "seal": "HORS_CHAMP",
            "why": "périmètre status=PROPOSED — qualification refusée (D-04/M4)",
            "gaps": ["scope PROPOSED"],
        }
    if not _scope_is_approved(scope):
        return {
            "scopeId": sid,
            "seal": "HORS_CHAMP",
            "why": (
                f"périmètre status={scope.get('status')!r} — absent ou non APPROVED_BY_CLAUDE "
                "(statut absent ≠ approbation)"
            ),
            "gaps": [f"scope status={scope.get('status')!r}"],
        }

    # Relations cannot repair a request naming the wrong target capacity/facets.
    # The donor is evaluated on its own tuple only after this target check.
    if (scope_req.get("capacityId"), _norm_facets(scope_req.get("facets"))) != (
        scope.get("capacity_id"), _norm_facets(scope.get("facets"))
    ):
        return {"scopeId": sid, "seal": "HORS_CHAMP",
                "why": "tuple capacité/facettes demandé différent du périmètre cible",
                "gaps": ["target requirement tuple mismatch"]}

    # 1) CONSTRUIT exact
    direct = _find_qualified_method_with_scope_test(sid, scope, scope_req, registries)
    gaps.extend(direct.get("gaps") or [])
    if direct.get("ok"):
        return {
            "scopeId": sid,
            "seal": "CONSTRUIT",
            "why": direct["why"],
            "gaps": gaps,
            "via": "exact",
        }

    # 2) CONSTRUIT via contains approuvée
    for parent_id, parent in scopes.items():
        if _scope_is_proposed(parent) or not _scope_is_approved(parent):
            continue
        for child_id, rel_ok, rel_note in _contains_targets(parent):
            if child_id != sid:
                continue
            if not rel_ok:
                gaps.append(
                    f"contains {parent_id}→{sid} non approuvée ({rel_note}) — ignorée"
                )
                continue
            if (parent.get("capacity_id"), _norm_facets(parent.get("facets"))) != (
                scope.get("capacity_id"), _norm_facets(scope.get("facets"))
            ):
                gaps.append(f"contains {parent_id}→{sid} change capacité/facettes — refusé")
                continue
            parent_hit = _find_qualified_method_with_scope_test(
                parent_id, parent, scope_req, registries
            )
            gaps.extend(parent_hit.get("gaps") or [])
            if parent_hit.get("ok"):
                return {
                    "scopeId": sid,
                    "seal": "CONSTRUIT",
                    "why": (
                        f"parent {parent_id} contains {sid} (approuvé) avec "
                        f"{parent_hit['why']}"
                    ),
                    "gaps": gaps,
                    "via": "contains",
                }

    # 3) ADAPTE via adapts_to approuvée
    for donor_id, donor in scopes.items():
        if _scope_is_proposed(donor) or not _scope_is_approved(donor):
            continue
        for tid, approved, lim, note in _adapts_links(donor):
            if tid != sid:
                continue
            if not approved:
                gaps.append(f"adapts_to {donor_id}→{sid} {note} — non retenue")
                continue
            if (donor.get("capacity_id") or "") != (scope.get("capacity_id") or ""):
                gaps.append(f"adapts_to {donor_id}→{sid} change de capacité — refusé")
                continue
            # Le donneur est évalué sur SON tuple (capacité, facettes) : la seule
            # justification du transfert est la relation adapts_to APPROUVÉE.
            donor_req = {
                **scope_req,
                "capacityId": donor.get("capacity_id"),
                "facets": dict(donor.get("facets") or {}),
            }
            donor_hit = _find_qualified_method_with_scope_test(
                donor_id, donor, donor_req, registries
            )
            # Pour ADAPTE, un PROXY+protocole sur le donneur suffit aussi
            if not donor_hit.get("ok"):
                proxy = _find_proxy_with_protocol(donor_id, donor, donor_req, registries)
                if proxy.get("ok"):
                    donor_hit = proxy
            if donor_hit.get("ok"):
                return {
                    "scopeId": sid,
                    "seal": "ADAPTE",
                    "why": (
                        f"adapts_to depuis {donor_id} (approuvé)"
                        + (f" — {lim}" if lim else "")
                        + f" ; base: {donor_hit['why']}"
                    ),
                    "gaps": gaps,
                    "via": "adapts_to",
                }

    # 4) ADAPTE PROXY + protocole même périmètre
    proxy = _find_proxy_with_protocol(sid, scope, scope_req, registries)
    if proxy.get("ok"):
        return {
            "scopeId": sid,
            "seal": "ADAPTE",
            "why": proxy["why"],
            "gaps": gaps,
            "via": "proxy",
        }

    return {
        "scopeId": sid,
        "seal": "HORS_CHAMP",
        "why": direct.get("why")
        or "aucune chaîne QUALIFIED_SCOPED+test / contains approuvée / adapts_to approuvée / PROXY+protocole",
        "gaps": gaps,
        "via": None,
    }


def compute_seal_from_case(
    case: dict,
    registries: dict[str, Any] | None = None,
    *,
    repo: Path | None = None,
) -> dict:
    """Calcule le sceau d'une ambition.

    Ne lit PAS case['sealCalculation'] ni case['m4Published'].
    registries=None → tentera load_registries() ; si absent → HORS_CHAMP.
    """
    if registries is None:
        registries = load_registries(repo)

    scopes = case.get("requiredScopes") or []
    determining = [s for s in scopes if s.get("determining") is True]
    useful = [s for s in scopes if s.get("determining") is False]

    details = []
    req_seals = []

    if registries is None:
        for s in determining or scopes:
            sid = s.get("scopeId") or ""
            details.append(
                {
                    "scopeId": sid,
                    "seal": "HORS_CHAMP",
                    "why": "registres M4/M5/M6 absents (load_registries→None)",
                    "determining": bool(s.get("determining")),
                    "gaps": ["M4 absent"],
                }
            )
            if s.get("determining") is True or not determining:
                req_seals.append("HORS_CHAMP")
        coverage = "HORS_CHAMP"
        status = "registries_unavailable"
        reason = (
            "Registre des périmètres M4 non publié. "
            "Calcul conservateur HORS_CHAMP. Aucun CONSTRUIT/ADAPTE affirmé."
        )
        reg_source = None
        contract_notes = [
            "M4 absent — branchement réel en attente ; pas de faux Construit",
        ]
    else:
        status = "computed"
        reg_source = registries.get("source")
        contract_notes = list(registries.get("contractNotes") or [])
        targets = determining if determining else []
        for s in targets:
            d = _lookup_requirement_seal(s, registries)
            d["determining"] = True
            details.append(d)
            req_seals.append(d["seal"])
        for s in useful:
            d = _lookup_requirement_seal(s, registries)
            d["determining"] = False
            d["note"] = (
                "non déterminante — figure dans « Ce que le chemin ne prépare pas » "
                "si non couverte ; n'abaisse pas le sceau"
            )
            details.append(d)
        if not req_seals:
            coverage = "HORS_CHAMP"
            reason = "aucune exigence déterminante ; sceau HORS_CHAMP par défaut"
        else:
            coverage = min(req_seals, key=lambda x: SEAL_RANK[x])
            reason = f"min des exigences déterminantes = {coverage} (source={reg_source})"

    # Garantie : une HORS_CHAMP déterminante empêche CONSTRUIT
    if any(d.get("determining") and d["seal"] == "HORS_CHAMP" for d in details):
        if coverage == "CONSTRUIT":
            coverage = "HORS_CHAMP"
            reason += " ; forcé HORS_CHAMP (exigence déterminante non couverte)"

    ceiling = case.get("sealCeiling")
    final = coverage
    if ceiling in SEAL_RANK and SEAL_RANK[coverage] > SEAL_RANK[ceiling]:
        final = ceiling
        reason += f" ; plafonné par sealCeiling={ceiling}"

    if ceiling == "REFUS":
        final = "REFUS"

    # Invariant produit : jamais de Construit si couverture insuffisante
    if final == "CONSTRUIT" and coverage != "CONSTRUIT":
        final = coverage
        reason += " ; invariant: pas de Construit si couverture < CONSTRUIT"

    return {
        "coverageSeal": coverage,
        "sealCeiling": ceiling,
        "computedSeal": final,
        "status": status,
        "reasonFr": reason,
        "requirements": details,
        "registriesSource": reg_source,
        "contractNotes": contract_notes,
        # m4Published dérivé du chargement — jamais lu depuis le cas
        "m4Published": registries is not None,
    }


def registries_unavailable_notice() -> dict:
    return {
        "m4Published": False,
        "status": "registries_unavailable",
        "pathsTried": [str(p) for p in M4_CANDIDATES],
        "solverPathsTried": [str(p) for p in M5_M6_CANDIDATES],
        "messageFr": (
            "M4 non intégré sur cette branche : C0 (#226) n'est pas fusionné. "
            "Aucun registre fictif produit. Le calculateur lit les formats réels M4/M5/M6 de #226 "
            "(vérifié sur l'instantané lecture seule c0-alignment/snapshot-c0-4b9a9944, "
            "voir c0-alignment/replay_c0_snapshot.py) : 47 périmètres tous PROPOSED → HORS_CHAMP."
        ),
        "contractReadyFor": [
            "solvers[].supports[]",
            "support_kind QUALIFIED_SCOPED|PROXY|STRUCTURAL|UNSUPPORTED",
            "M5 rôles méthode",
            "M6 named_test complet + audit technical_qualifications",
            "§3.1 protocole qualifié requis pour CONSTRUIT",
            "facettes exactes",
            "refus PROPOSED / contains non approuvée / adapts_to sans status",
        ],
    }
